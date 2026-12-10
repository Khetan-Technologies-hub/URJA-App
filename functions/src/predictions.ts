import { FieldPath, Timestamp, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";

/** Callers are signed-in athletes. The uid comes only from Firebase Auth, never from request data. */
type PredictionRequest = {
  data: unknown;
  auth: { uid: string } | null;
};

const MATCH_ID_PATTERN = /^[A-Za-z0-9_-]{1,128}$/;

export const PREDICTIONS_COLLECTION = "predictions";

type PredictionInput = {
  matchId: string;
  pickedWinner: string;
  bonusAnswers: Record<string, string>;
};

/** What the callables return for one saved prediction. */
export type SavedPrediction = PredictionInput & {
  /** When the server first saved this pick, ISO-8601. */
  createdAt: string;
  /** When the server last saved it, ISO-8601. */
  savedAt: string;
  /** Set once the match is graded (#101). */
  isGraded?: boolean;
  pointsAwarded?: number;
  perfectSweepEarned?: boolean;
  gradingBreakdown?: string[];
};

type MatchPredictionView = {
  status: string;
  teamA: string;
  teamB: string;
  bonusOptions: Map<string, string[]>;
  /** Server time after which no pick is accepted; `null` when the fixture has no kickoff time. */
  lockAtMillis: number | null;
};

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function requireAthlete(request: PredictionRequest): string {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in to save or read predictions.");
  }
  return request.auth.uid;
}

/**
 * Reads `{ matchId, pickedWinner, bonusAnswers? }`. Any other field, including a `uid`, is ignored:
 * the prediction always belongs to the caller.
 */
function parsePredictionInput(value: unknown): PredictionInput {
  if (!isRecord(value)) {
    throw new HttpsError("invalid-argument", "Provide a prediction.", { field: "matchId" });
  }
  if (typeof value.matchId !== "string" || !MATCH_ID_PATTERN.test(value.matchId)) {
    throw new HttpsError("invalid-argument", "Provide a valid match.", { field: "matchId" });
  }
  if (typeof value.pickedWinner !== "string" || value.pickedWinner.length === 0) {
    throw new HttpsError("invalid-argument", "Pick the winning team.", { field: "pickedWinner" });
  }
  const answers = value.bonusAnswers ?? {};
  if (!isRecord(answers) || !Object.values(answers).every((answer) => typeof answer === "string")) {
    throw new HttpsError("invalid-argument", "Bonus answers must map question IDs to options.", {
      field: "bonusAnswers",
    });
  }
  return {
    matchId: value.matchId,
    pickedWinner: value.pickedWinner,
    bonusAnswers: answers as Record<string, string>,
  };
}

/**
 * A lock time as epoch milliseconds: a Timestamp, or epoch milliseconds in older fixtures. Absent
 * or `null` means "not set". Anything else is corrupt data and refuses the save (`data-loss`), so a
 * bad time can never switch the lock off.
 */
function lockTimeMillis(value: unknown, matchId: string, field: string): number | null {
  if (value === undefined || value === null) return null;
  const millis = value instanceof Timestamp ? value.toMillis() : value;
  if (typeof millis !== "number" || !Number.isSafeInteger(millis) || millis <= 0) {
    throw new HttpsError("data-loss", `Match ${matchId} has an invalid ${field}.`);
  }
  return millis;
}

/**
 * The parts of a match a prediction depends on. `lockAt` wins over `kickoffAt` (spec §5.11).
 * A malformed match is `data-loss`, as in `getMatches`.
 */
function readMatchForPrediction(matchId: string, value: Record<string, unknown>): MatchPredictionView {
  if (
    typeof value.status !== "string" ||
    typeof value.teamA !== "string" ||
    typeof value.teamB !== "string" ||
    !Array.isArray(value.bonusQuestions)
  ) {
    throw new HttpsError("data-loss", `Match ${matchId} has an invalid prediction schema.`);
  }
  const bonusOptions = new Map<string, string[]>();
  for (const question of value.bonusQuestions as unknown[]) {
    if (
      !isRecord(question) ||
      typeof question.id !== "string" ||
      !Array.isArray(question.options) ||
      !question.options.every((option) => typeof option === "string") ||
      bonusOptions.has(question.id)
    ) {
      throw new HttpsError("data-loss", `Match ${matchId} has an invalid bonus question.`);
    }
    bonusOptions.set(question.id, question.options as string[]);
  }
  // Both are checked, so a bad kickoffAt is caught even when lockAt is set.
  const lockAt = lockTimeMillis(value.lockAt, matchId, "lockAt");
  const kickoffAt = lockTimeMillis(value.kickoffAt, matchId, "kickoffAt");
  return {
    status: value.status,
    teamA: value.teamA,
    teamB: value.teamB,
    bonusOptions,
    lockAtMillis: lockAt ?? kickoffAt,
  };
}

function validateAgainstMatch(prediction: PredictionInput, match: MatchPredictionView): void {
  if (prediction.pickedWinner !== match.teamA && prediction.pickedWinner !== match.teamB) {
    throw new HttpsError("invalid-argument", "The winner must be one of the two teams.", {
      field: "pickedWinner",
    });
  }
  for (const [questionId, answer] of Object.entries(prediction.bonusAnswers)) {
    const options = match.bonusOptions.get(questionId);
    if (!options) {
      throw new HttpsError("invalid-argument", "That bonus question isn't part of this match.", {
        field: `bonusAnswers.${questionId}`,
      });
    }
    if (!options.includes(answer)) {
      throw new HttpsError("invalid-argument", "Pick one of the listed answers.", {
        field: `bonusAnswers.${questionId}`,
      });
    }
  }
}

function readStoredPrediction(uid: string, id: string, value: Record<string, unknown>): SavedPrediction {
  const answers = value.bonusAnswers;
  const createdAt = value.createdAt;
  const updatedAt = value.updatedAt;
  if (
    value.uid !== uid ||
    value.matchId !== id ||
    typeof value.pickedWinner !== "string" ||
    !isRecord(answers) ||
    !Object.values(answers).every((answer) => typeof answer === "string") ||
    !(createdAt instanceof Timestamp) ||
    !(updatedAt instanceof Timestamp)
  ) {
    throw new HttpsError("data-loss", `Prediction ${id} has an invalid stored schema.`);
  }
  return {
    matchId: id,
    pickedWinner: value.pickedWinner,
    bonusAnswers: answers as Record<string, string>,
    createdAt: createdAt.toDate().toISOString(),
    savedAt: updatedAt.toDate().toISOString(),
    ...(value.isGraded === true
      ? {
          isGraded: true,
          pointsAwarded: Number(value.pointsAwarded ?? 0),
          perfectSweepEarned: value.perfectSweepEarned === true,
          gradingBreakdown: Array.isArray(value.gradingBreakdown) ? (value.gradingBreakdown as string[]) : [],
        }
      : {}),
  };
}

/**
 * `savePrediction({ matchId, pickedWinner, bonusAnswers? })`. Creates or revises the caller's one
 * prediction for a match. Accepted only while the match is `UPCOMING` and the server time is
 * before `lockAt` (default `kickoffAt`). Validation happens in the same transaction as the write,
 * so a refused call changes nothing.
 */
export async function savePredictionHandler(
  request: PredictionRequest,
  firestore: Firestore,
  now: () => number = Date.now,
): Promise<{ prediction: SavedPrediction; created: boolean }> {
  const uid = requireAthlete(request);
  const input = parsePredictionInput(request.data);
  const matchRef = firestore.collection("matches").doc(input.matchId);
  const predictionRef = firestore
    .collection(PREDICTIONS_COLLECTION)
    .doc(uid)
    .collection("matches")
    .doc(input.matchId);

  return firestore.runTransaction(async (transaction) => {
    const [matchSnapshot, existing] = await Promise.all([
      transaction.get(matchRef),
      transaction.get(predictionRef),
    ]);
    // A draft fixture (#97, `published: false`) is hidden from fans, so it can't be predicted
    // either: a prediction would freeze its teams and questions before it's announced.
    if (!matchSnapshot.exists || matchSnapshot.get("published") === false) {
      throw new HttpsError("not-found", "This match doesn't exist.");
    }
    const match = readMatchForPrediction(input.matchId, matchSnapshot.data() ?? {});
    const at = now();
    if (match.status !== "UPCOMING") {
      throw new HttpsError("failed-precondition", "Predictions are locked: this match has started.", {
        reason: "MATCH_STARTED",
      });
    }
    if (match.lockAtMillis !== null && at >= match.lockAtMillis) {
      throw new HttpsError("failed-precondition", "Predictions are locked: kickoff has passed.", {
        reason: "LOCKED",
      });
    }
    validateAgainstMatch(input, match);

    const savedAt = Timestamp.fromMillis(at);
    const createdAt = existing.exists && existing.get("createdAt") instanceof Timestamp
      ? (existing.get("createdAt") as Timestamp)
      : savedAt;
    transaction.set(predictionRef, {
      uid,
      matchId: input.matchId,
      pickedWinner: input.pickedWinner,
      bonusAnswers: input.bonusAnswers,
      createdAt,
      updatedAt: savedAt,
    });
    return {
      prediction: {
        ...input,
        createdAt: createdAt.toDate().toISOString(),
        savedAt: savedAt.toDate().toISOString(),
      },
      created: !existing.exists,
    };
  });
}

/** `getMyPredictions()`. The caller's predictions, ordered by match ID. */
export async function getMyPredictionsHandler(
  request: PredictionRequest,
  firestore: Firestore,
): Promise<{ predictions: SavedPrediction[] }> {
  const uid = requireAthlete(request);
  const snapshot = await firestore
    .collection(PREDICTIONS_COLLECTION)
    .doc(uid)
    .collection("matches")
    .orderBy(FieldPath.documentId())
    .get();
  return {
    predictions: snapshot.docs.map((document) => readStoredPrediction(uid, document.id, document.data())),
  };
}
