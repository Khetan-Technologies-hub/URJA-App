import {
  FieldPath,
  FieldValue,
  Timestamp,
  type DocumentSnapshot,
  type Firestore,
  type Transaction,
} from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";

type MatchStatus = "UPCOMING" | "LIVE" | "COMPLETED";

const CLOCK_OR_DETAIL_MAX_LENGTH = 80;

type BonusQuestionKind = "WINNING_MARGIN" | "TOP_PERFORMER";

type BonusQuestion = {
  id: string;
  kind: BonusQuestionKind;
  prompt: string;
  pointsReward: number;
  options: string[];
  officialAnswer?: string | null;
};

type MatchRecord = {
  id: string;
  sport: string;
  stage: string;
  dayNumber: number;
  dayLabel: string;
  startTimeLabel: string;
  countdownLabel: string;
  clockOrDetail: string;
  venueId: string;
  venueName: string;
  teamA: string;
  teamAShort: string;
  teamB: string;
  teamBShort: string;
  scoreA: string;
  scoreB: string;
  status: MatchStatus;
  isStreamed: boolean;
  streamChannel: string;
  streamViewers: number;
  lockedAtLabel?: string | null;
  /** Kickoff time in epoch milliseconds. Omitted when the fixture has no `kickoffAt`. */
  kickoffAt?: number;
  officialWinner?: string | null;
  bonusQuestions: BonusQuestion[];
  officialBonusAnswers?: Record<string, string>;
  /**
   * Stable sport ID, e.g. `athletics_400m`, keying `checkInSites/{sportId}` (#85). Stored on the
   * match document and validated when present, but never returned by `getMatches`.
   */
  sportId?: string;
};

const SPORT_ID_PATTERN = /^[a-z0-9_]{1,64}$/;

/** A sport ID is lowercase letters, digits and underscores, 1–64 characters. */
export function isValidSportId(value: unknown): value is string {
  return typeof value === "string" && SPORT_ID_PATTERN.test(value);
}

type HandlerRequest<T> = {
  data: T;
  auth: {
    uid: string;
    isOrganizer: boolean;
    /** The `role` claim (#95). Not trusted for access: `publishMatchUpdate` reads the caller's stored record (#156). */
    role?: string | null;
    sportIds?: string[];
  } | null;
};

type PublishMatchUpdate =
  | {
      matchId: string;
      status: "LIVE";
      scoreA?: string;
      scoreB?: string;
      clockOrDetail?: string;
      /** Ask for a live-update push. Throttled per match by `deliverMatchNotifications`. */
      notify: boolean;
    }
  | {
      matchId: string;
      status: "COMPLETED";
      scoreA: string;
      scoreB: string;
      officialWinner: string;
      officialBonusAnswers: Record<string, string>;
    };

function isMatchStatus(value: unknown): value is MatchStatus {
  return value === "UPCOMING" || value === "LIVE" || value === "COMPLETED";
}

function requiredString(value: unknown, matchId: string, field: string): string {
  if (typeof value !== "string") {
    throw new HttpsError("data-loss", `Match ${matchId} has an invalid ${field}.`);
  }
  return value;
}

function requiredInteger(value: unknown, matchId: string, field: string): number {
  if (typeof value !== "number" || !Number.isInteger(value)) {
    throw new HttpsError("data-loss", `Match ${matchId} has an invalid ${field}.`);
  }
  return value;
}

function optionalNullableString(
  value: unknown,
  matchId: string,
  field: string,
): string | null | undefined {
  if (value === undefined || value === null) return value;
  return requiredString(value, matchId, field);
}

/**
 * `kickoffAt` is stored as a Firestore Timestamp (the reminder job queries it). Older or
 * hand-written fixtures may hold epoch milliseconds instead. Anything else is corrupt data.
 */
function optionalKickoffMillis(value: unknown, matchId: string): number | undefined {
  if (value === undefined || value === null) return undefined;
  const millis = value instanceof Timestamp ? value.toMillis() : value;
  if (typeof millis !== "number" || !Number.isSafeInteger(millis) || millis <= 0) {
    throw new HttpsError("data-loss", `Match ${matchId} has an invalid kickoff time.`);
  }
  return millis;
}

function isStringRecord(value: unknown): value is Record<string, string> {
  return (
    typeof value === "object" &&
    value !== null &&
    !Array.isArray(value) &&
    Object.values(value).every((answer) => typeof answer === "string")
  );
}

function readBonusQuestion(value: unknown, matchId: string): BonusQuestion {
  if (typeof value !== "object" || value === null || Array.isArray(value)) {
    throw new HttpsError("data-loss", `Match ${matchId} has an invalid bonus question.`);
  }
  const question = value as Record<string, unknown>;
  if (!Array.isArray(question.options)) {
    throw new HttpsError("data-loss", `Match ${matchId} has invalid bonus question options.`);
  }
  const options: unknown[] = question.options;
  if (!options.every((option) => typeof option === "string")) {
    throw new HttpsError("data-loss", `Match ${matchId} has invalid bonus question options.`);
  }

  const kind = question.kind;
  if (kind !== "WINNING_MARGIN" && kind !== "TOP_PERFORMER") {
    throw new HttpsError("data-loss", `Match ${matchId} has an invalid bonus question kind.`);
  }

  const pointsReward = requiredInteger(
    question.pointsReward,
    matchId,
    "bonus question reward",
  );

  return {
    id: requiredString(question.id, matchId, "bonus question ID"),
    kind,
    prompt: requiredString(question.prompt, matchId, "bonus question prompt"),
    pointsReward,
    options,
    officialAnswer: optionalNullableString(
      question.officialAnswer,
      matchId,
      "official bonus answer",
    ),
  };
}

export function readMatch(id: string, value: Record<string, unknown>): MatchRecord {
  if (!isMatchStatus(value.status) || !Array.isArray(value.bonusQuestions)) {
    throw new HttpsError("data-loss", `Match ${id} has an invalid stored schema.`);
  }
  const rawBonusQuestions: unknown[] = value.bonusQuestions;
  const officialBonusAnswers = value.officialBonusAnswers;
  if (
    officialBonusAnswers !== undefined &&
    officialBonusAnswers !== null &&
    !isStringRecord(officialBonusAnswers)
  ) {
    throw new HttpsError("data-loss", `Match ${id} has invalid official bonus answers.`);
  }
  if (typeof value.isStreamed !== "boolean") {
    throw new HttpsError("data-loss", `Match ${id} has an invalid stream status.`);
  }
  // `null` means "no sport linked", the same as absent, so clearing the link can't break the list.
  if (value.sportId !== undefined && value.sportId !== null && !isValidSportId(value.sportId)) {
    throw new HttpsError("data-loss", `Match ${id} has an invalid sport ID.`);
  }

  const isCompleted = value.status === "COMPLETED";
  const bonusQuestions = rawBonusQuestions.map((question) => readBonusQuestion(question, id));

  return {
    id,
    sport: requiredString(value.sport, id, "sport"),
    stage: requiredString(value.stage, id, "stage"),
    dayNumber: requiredInteger(value.dayNumber, id, "day number"),
    dayLabel: requiredString(value.dayLabel, id, "day label"),
    startTimeLabel: requiredString(value.startTimeLabel, id, "start time"),
    countdownLabel: requiredString(value.countdownLabel, id, "countdown label"),
    clockOrDetail: requiredString(value.clockOrDetail, id, "match details"),
    venueId: requiredString(value.venueId, id, "venue ID"),
    venueName: requiredString(value.venueName, id, "venue name"),
    teamA: requiredString(value.teamA, id, "team A"),
    teamAShort: requiredString(value.teamAShort, id, "team A short name"),
    teamB: requiredString(value.teamB, id, "team B"),
    teamBShort: requiredString(value.teamBShort, id, "team B short name"),
    scoreA: requiredString(value.scoreA, id, "team A score"),
    scoreB: requiredString(value.scoreB, id, "team B score"),
    status: value.status,
    isStreamed: value.isStreamed,
    streamChannel: requiredString(value.streamChannel, id, "stream channel"),
    streamViewers: requiredInteger(value.streamViewers, id, "stream viewers"),
    lockedAtLabel: optionalNullableString(value.lockedAtLabel, id, "lock time"),
    kickoffAt: optionalKickoffMillis(value.kickoffAt, id),
    officialWinner: isCompleted
      ? optionalNullableString(value.officialWinner, id, "official winner")
      : undefined,
    bonusQuestions: isCompleted
      ? bonusQuestions
      : bonusQuestions.map(({ officialAnswer, ...question }) => question),
    officialBonusAnswers:
      isCompleted && officialBonusAnswers !== null ? officialBonusAnswers : undefined,
  };
}

function requireAuthenticated(request: HandlerRequest<unknown>): void {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in to access match data.");
  }
}

function parseScore(value: unknown, field: string): string {
  if (
    typeof value !== "string" ||
    value.trim().length === 0 ||
    value.length > 32
  ) {
    throw new HttpsError("invalid-argument", `Provide a valid ${field} score.`);
  }
  return value;
}

/** Live clock or situation text, e.g. "16.4 Ov" or "2nd Half 35:10". Empty clears it. */
function parseClockOrDetail(value: unknown): string {
  if (typeof value !== "string" || value.trim().length > CLOCK_OR_DETAIL_MAX_LENGTH) {
    throw new HttpsError(
      "invalid-argument",
      `Clock text must be at most ${CLOCK_OR_DETAIL_MAX_LENGTH} characters.`,
    );
  }
  return value.trim();
}

export async function listMatchesHandler(
  request: HandlerRequest<unknown>,
  firestore: Firestore,
): Promise<{ matches: MatchRecord[] }> {
  requireAuthenticated(request);
  const snapshot = await firestore.collection("matches").orderBy(FieldPath.documentId()).get();
  return {
    // Draft fixtures (#97, `published: false`) are hidden. Fixtures written before #97 have no
    // `published` field and stay visible.
    matches: snapshot.docs
      .filter((document) => document.get("published") !== false)
      .map((document) => readMatch(document.id, document.data() as Record<string, unknown>)),
  };
}

function parseUpdate(value: unknown): PublishMatchUpdate {
  if (typeof value !== "object" || value === null || Array.isArray(value)) {
    throw new HttpsError("invalid-argument", "Provide a match update.");
  }
  const data = value as Record<string, unknown>;
  if (
    typeof data.matchId !== "string" ||
    !/^[A-Za-z0-9_-]{1,128}$/.test(data.matchId) ||
    (data.status !== "LIVE" && data.status !== "COMPLETED")
  ) {
    throw new HttpsError("invalid-argument", "Provide a valid match ID and target status.");
  }

  if (data.status === "LIVE") {
    const hasScoreA = data.scoreA !== undefined;
    const hasScoreB = data.scoreB !== undefined;
    if (hasScoreA !== hasScoreB) {
      throw new HttpsError("invalid-argument", "Provide both live scores.");
    }
    if (data.notify !== undefined && typeof data.notify !== "boolean") {
      throw new HttpsError("invalid-argument", "notify must be true or false.");
    }
    return {
      matchId: data.matchId,
      status: "LIVE",
      ...(hasScoreA
        ? {
            scoreA: parseScore(data.scoreA, "team A"),
            scoreB: parseScore(data.scoreB, "team B"),
          }
        : {}),
      ...(data.clockOrDetail !== undefined
        ? { clockOrDetail: parseClockOrDetail(data.clockOrDetail) }
        : {}),
      notify: data.notify === true,
    };
  }

  if (
    typeof data.officialWinner !== "string" ||
    typeof data.officialBonusAnswers !== "object" ||
    data.officialBonusAnswers === null ||
    Array.isArray(data.officialBonusAnswers) ||
    !Object.values(data.officialBonusAnswers).every(
      (answer: unknown): answer is string => typeof answer === "string",
    )
  ) {
    throw new HttpsError("invalid-argument", "Provide complete final scores and official answers.");
  }

  return {
    matchId: data.matchId,
    status: "COMPLETED",
    scoreA: parseScore(data.scoreA, "team A"),
    scoreB: parseScore(data.scoreB, "team B"),
    officialWinner: data.officialWinner,
    officialBonusAnswers: data.officialBonusAnswers as Record<string, string>,
  };
}

function validateFinalResult(
  match: MatchRecord,
  update: Extract<PublishMatchUpdate, { status: "COMPLETED" }>,
): void {
  if (update.officialWinner !== match.teamA && update.officialWinner !== match.teamB) {
    throw new HttpsError("invalid-argument", "Winner must be one of the match teams.");
  }

  const questions = new Map(match.bonusQuestions.map((question) => [question.id, question]));
  const answers = update.officialBonusAnswers;
  if (
    Object.keys(answers).length !== questions.size ||
    Object.entries(answers).some(
      ([questionId, answer]) => !questions.get(questionId)?.options.includes(answer),
    )
  ) {
    throw new HttpsError("invalid-argument", "Provide a valid official answer for every bonus question.");
  }
}

/**
 * Who may update a match (#156): the owner; anyone listed in the match's `organiserUids` (Match
 * organisers, and coordinators or owners who were picked too); or a coordinator whose stored
 * `sportIds` contain the match's `sportId`. Read inside the transaction from the match and the
 * caller's `adminUsers` record, so a removal takes effect at once. Checked before any write.
 */
async function requireMatchAccess(
  transaction: Transaction,
  firestore: Firestore,
  auth: NonNullable<HandlerRequest<unknown>["auth"]>,
  snapshot: DocumentSnapshot,
): Promise<void> {
  // Even the owner is read from the record: a demoted owner's token keeps the claim for up to an hour.
  const record = (await transaction.get(firestore.collection("adminUsers").doc(auth.uid))).data();
  const role = record?.active === true ? record.role : null;
  if (role === "owner") return;
  if (stringList(snapshot.get("organiserUids")).includes(auth.uid)) return;
  const sportId = snapshot.get("sportId");
  if (!isValidSportId(sportId)) {
    throw new HttpsError("permission-denied", "This match has no sport set, so only its organisers can update it.", {
      reason: "NO_SPORT",
    });
  }
  const coordinates = role === "coordinator" && stringList(record?.sportIds).includes(sportId);
  if (!coordinates) {
    throw new HttpsError("permission-denied", "You aren't an organiser of this match.", {
      reason: "NOT_MATCH_ORGANISER",
    });
  }
}

function stringList(value: unknown): string[] {
  return Array.isArray(value) ? value.filter((item): item is string => typeof item === "string") : [];
}

export async function publishMatchUpdateHandler(
  request: HandlerRequest<unknown>,
  firestore: Firestore,
): Promise<{ matchId: string; status: MatchStatus }> {
  const auth = request.auth;
  if (!auth) {
    throw new HttpsError("unauthenticated", "Sign in to publish match updates.");
  }
  const update = parseUpdate(request.data);
  const matchRef = firestore.collection("matches").doc(update.matchId);
  const feedRef = firestore.collection("liveMatchFeed").doc(update.matchId);
  return firestore.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(matchRef);
    if (!snapshot.exists) {
      throw new HttpsError("not-found", "Match not found.");
    }

    const match = readMatch(snapshot.id, snapshot.data() as Record<string, unknown>);
    await requireMatchAccess(transaction, firestore, auth, snapshot);
    // A draft fixture (#97) isn't announced, so it can't go live or reach `liveMatchFeed`.
    if (snapshot.get("published") === false) {
      throw new HttpsError("failed-precondition", "Publish this fixture before it can go live.", {
        reason: "DRAFT",
      });
    }
    if (
      update.status === "LIVE" &&
      match.status === "UPCOMING" &&
      update.scoreA === undefined &&
      update.scoreB === undefined
    ) {
      // The start push is always sent, so `notify` is ignored here.
      const updatedAt = FieldValue.serverTimestamp();
      const clockOrDetail = update.clockOrDetail ?? match.clockOrDetail;
      transaction.update(matchRef, {
        status: "LIVE",
        clockOrDetail,
        updatedAt,
      });
      transaction.set(feedRef, {
        matchId: match.id,
        status: "LIVE",
        scoreA: match.scoreA,
        scoreB: match.scoreB,
        clockOrDetail,
        updatedAt,
      });
      return { matchId: match.id, status: "LIVE" };
    }

    if (
      update.status === "LIVE" &&
      match.status === "LIVE" &&
      (update.scoreA !== undefined || update.clockOrDetail !== undefined)
    ) {
      const updatedAt = FieldValue.serverTimestamp();
      const scoreA = update.scoreA ?? match.scoreA;
      const scoreB = update.scoreB ?? match.scoreB;
      const clockOrDetail = update.clockOrDetail ?? match.clockOrDetail;
      transaction.update(matchRef, {
        scoreA,
        scoreB,
        clockOrDetail,
        updatedAt,
        // A fresh marker per request: the push trigger compares it before and after the write.
        ...(update.notify ? { liveNotifyRequestedAt: updatedAt } : {}),
      });
      transaction.set(feedRef, {
        matchId: match.id,
        status: "LIVE",
        scoreA,
        scoreB,
        clockOrDetail,
        updatedAt,
      });
      return { matchId: match.id, status: "LIVE" };
    }

    if (update.status === "COMPLETED" && match.status === "LIVE") {
      validateFinalResult(match, update);
      const updatedAt = FieldValue.serverTimestamp();
      transaction.update(matchRef, {
        status: "COMPLETED",
        scoreA: update.scoreA,
        scoreB: update.scoreB,
        officialWinner: update.officialWinner,
        officialBonusAnswers: update.officialBonusAnswers,
        resultPostedAt: updatedAt,
        updatedAt,
      });
      transaction.set(feedRef, {
        matchId: match.id,
        status: "COMPLETED",
        scoreA: update.scoreA,
        scoreB: update.scoreB,
        clockOrDetail: match.clockOrDetail,
        updatedAt,
      });
      return { matchId: match.id, status: "COMPLETED" };
    }

    throw new HttpsError(
      "failed-precondition",
      `Cannot transition match from ${match.status} to ${update.status}.`,
    );
  });
}

export function toHandlerRequest<T>(
  data: T,
  auth: { uid: string; organizerClaim: unknown; roleClaim?: unknown; sportIdsClaim?: unknown } | null,
): HandlerRequest<T> {
  return {
    data,
    auth: auth
      ? {
          uid: auth.uid,
          isOrganizer: auth.organizerClaim === true,
          ...(typeof auth.roleClaim === "string" ? { role: auth.roleClaim } : {}),
          ...(Array.isArray(auth.sportIdsClaim)
            ? { sportIds: auth.sportIdsClaim.filter((id): id is string => typeof id === "string") }
            : {}),
        }
      : null,
  };
}
