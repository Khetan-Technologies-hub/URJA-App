import { FieldPath, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";

type MatchStatus = "UPCOMING" | "LIVE" | "COMPLETED";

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
  officialWinner?: string | null;
  bonusQuestions: BonusQuestion[];
  officialBonusAnswers?: Record<string, string>;
};

type HandlerRequest<T> = {
  data: T;
  auth: { uid: string; isOrganizer: boolean } | null;
};

type PublishMatchUpdate = {
  matchId: string;
  status: "LIVE" | "COMPLETED";
  scoreA?: string;
  scoreB?: string;
  officialWinner?: string;
  officialBonusAnswers?: Record<string, string>;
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

function readMatch(id: string, value: Record<string, unknown>): MatchRecord {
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

export async function listMatchesHandler(
  request: HandlerRequest<unknown>,
  firestore: Firestore,
): Promise<{ matches: MatchRecord[] }> {
  requireAuthenticated(request);
  const snapshot = await firestore.collection("matches").orderBy(FieldPath.documentId()).get();
  return {
    matches: snapshot.docs.map((document) =>
      readMatch(document.id, document.data() as Record<string, unknown>),
    ),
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
    return { matchId: data.matchId, status: "LIVE" };
  }

  if (
    typeof data.scoreA !== "string" ||
    data.scoreA.trim().length === 0 ||
    data.scoreA.length > 32 ||
    typeof data.scoreB !== "string" ||
    data.scoreB.trim().length === 0 ||
    data.scoreB.length > 32 ||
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
    scoreA: data.scoreA,
    scoreB: data.scoreB,
    officialWinner: data.officialWinner,
    officialBonusAnswers: data.officialBonusAnswers as Record<string, string>,
  };
}

function validateFinalResult(match: MatchRecord, update: PublishMatchUpdate): void {
  if (
    update.scoreA === undefined ||
    update.scoreB === undefined ||
    update.officialWinner === undefined ||
    update.officialBonusAnswers === undefined
  ) {
    throw new HttpsError("invalid-argument", "Final result fields are required.");
  }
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

export async function publishMatchUpdateHandler(
  request: HandlerRequest<unknown>,
  firestore: Firestore,
): Promise<{ matchId: string; status: MatchStatus }> {
  const auth = request.auth;
  if (!auth) {
    throw new HttpsError("unauthenticated", "Sign in to publish match updates.");
  }
  if (!auth.isOrganizer) {
    throw new HttpsError("permission-denied", "Only an organizer can publish match updates.");
  }

  const update = parseUpdate(request.data);
  const matchRef = firestore.collection("matches").doc(update.matchId);
  return firestore.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(matchRef);
    if (!snapshot.exists) {
      throw new HttpsError("not-found", "Match not found.");
    }

    const match = readMatch(snapshot.id, snapshot.data() as Record<string, unknown>);
    if (update.status === "LIVE" && match.status === "UPCOMING") {
      transaction.update(matchRef, {
        status: "LIVE",
        updatedAt: new Date().toISOString(),
      });
      return { matchId: match.id, status: "LIVE" };
    }

    if (update.status === "COMPLETED" && match.status === "LIVE") {
      validateFinalResult(match, update);
      transaction.update(matchRef, {
        status: "COMPLETED",
        scoreA: update.scoreA,
        scoreB: update.scoreB,
        officialWinner: update.officialWinner,
        officialBonusAnswers: update.officialBonusAnswers,
        resultPostedAt: new Date().toISOString(),
        updatedAt: new Date().toISOString(),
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
  auth: { uid: string; organizerClaim: unknown } | null,
): HandlerRequest<T> {
  return {
    data,
    auth: auth
      ? {
          uid: auth.uid,
          isOrganizer: auth.organizerClaim === true,
        }
      : null,
  };
}
