import { FieldPath, FieldValue, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";

type HandlerRequest<T> = {
  data: T;
  auth: { uid: string } | null;
};

type PredictionInput = {
  matchId: string;
  pickedWinner: string;
  bonusAnswers: Record<string, string>;
};

type PredictionRecord = PredictionInput & {
  savedAtLabel: string;
  isGraded?: boolean;
  pointsAwarded?: number;
  perfectSweepEarned?: boolean;
  gradingBreakdown?: string[];
};

type MatchPredictionOptions = {
  status: string;
  teamA: string;
  teamB: string;
  bonusOptions: Map<string, string[]>;
};

function requireAuthenticated(request: HandlerRequest<unknown>): { uid: string } {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in to save or read predictions.");
  }
  return request.auth;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function parsePredictionInput(value: unknown): PredictionInput {
  if (!isRecord(value)) {
    throw new HttpsError("invalid-argument", "Provide a prediction.");
  }

  if (
    typeof value.matchId !== "string" ||
    !/^[A-Za-z0-9_-]{1,128}$/.test(value.matchId) ||
    typeof value.pickedWinner !== "string" ||
    value.pickedWinner.trim().length === 0 ||
    !isRecord(value.bonusAnswers) ||
    !Object.values(value.bonusAnswers).every((answer) => typeof answer === "string")
  ) {
    throw new HttpsError("invalid-argument", "Provide a valid match, winner, and bonus answers.");
  }

  return {
    matchId: value.matchId,
    pickedWinner: value.pickedWinner,
    bonusAnswers: value.bonusAnswers as Record<string, string>,
  };
}

function readMatchPredictionOptions(
  matchId: string,
  value: Record<string, unknown>,
): MatchPredictionOptions {
  if (
    typeof value.status !== "string" ||
    typeof value.teamA !== "string" ||
    typeof value.teamB !== "string" ||
    !Array.isArray(value.bonusQuestions)
  ) {
    throw new HttpsError("data-loss", `Match ${matchId} has an invalid prediction schema.`);
  }

  const bonusOptions = new Map<string, string[]>();
  for (const rawQuestion of value.bonusQuestions) {
    if (!isRecord(rawQuestion) || typeof rawQuestion.id !== "string" || !Array.isArray(rawQuestion.options)) {
      throw new HttpsError("data-loss", `Match ${matchId} has an invalid bonus question.`);
    }
    if (!rawQuestion.options.every((option) => typeof option === "string")) {
      throw new HttpsError("data-loss", `Match ${matchId} has invalid bonus question options.`);
    }
    if (bonusOptions.has(rawQuestion.id)) {
      throw new HttpsError("data-loss", `Match ${matchId} has duplicate bonus question IDs.`);
    }
    bonusOptions.set(rawQuestion.id, rawQuestion.options);
  }

  return {
    status: value.status,
    teamA: value.teamA,
    teamB: value.teamB,
    bonusOptions,
  };
}

function validatePrediction(
  prediction: PredictionInput,
  match: MatchPredictionOptions,
): void {
  if (prediction.pickedWinner !== match.teamA && prediction.pickedWinner !== match.teamB) {
    throw new HttpsError("invalid-argument", "Winner must be one of the match teams.");
  }

  if (
    Object.entries(prediction.bonusAnswers).some(
      ([questionId, answer]) => !match.bonusOptions.get(questionId)?.includes(answer),
    )
  ) {
    throw new HttpsError("invalid-argument", "Provide valid bonus question IDs and options.");
  }
}

function readPredictionRecord(
  uid: string,
  documentId: string,
  value: Record<string, unknown>,
): PredictionRecord {
  if (
    value.uid !== uid ||
    value.matchId !== documentId ||
    typeof value.pickedWinner !== "string" ||
    !isRecord(value.bonusAnswers) ||
    !Object.values(value.bonusAnswers).every((answer) => typeof answer === "string")
  ) {
    throw new HttpsError("data-loss", `Prediction ${documentId} has an invalid stored schema.`);
  }

  const record: PredictionRecord = {
    matchId: documentId,
    pickedWinner: value.pickedWinner,
    bonusAnswers: value.bonusAnswers as Record<string, string>,
    savedAtLabel: "Saved",
  };
  if (value.isGraded !== undefined && typeof value.isGraded !== "boolean") {
    throw new HttpsError("data-loss", `Prediction ${documentId} has an invalid grading state.`);
  }
  if (value.isGraded === true) {
    if (
      typeof value.pointsAwarded !== "number" ||
      !Number.isInteger(value.pointsAwarded) ||
      value.pointsAwarded < 0 ||
      typeof value.perfectSweepEarned !== "boolean" ||
      !Array.isArray(value.gradingBreakdown)
    ) {
      throw new HttpsError("data-loss", `Prediction ${documentId} has invalid grading results.`);
    }
    const gradingBreakdown = value.gradingBreakdown.filter(
      (item): item is string => typeof item === "string",
    );
    if (gradingBreakdown.length !== value.gradingBreakdown.length) {
      throw new HttpsError("data-loss", `Prediction ${documentId} has invalid grading results.`);
    }
    return {
      ...record,
      isGraded: true,
      pointsAwarded: value.pointsAwarded,
      perfectSweepEarned: value.perfectSweepEarned,
      gradingBreakdown,
    };
  }
  return record;
}

export async function savePredictionHandler(
  request: HandlerRequest<unknown>,
  firestore: Firestore,
): Promise<{ prediction: PredictionRecord }> {
  const { uid } = requireAuthenticated(request);
  const prediction = parsePredictionInput(request.data);
  const matchRef = firestore.collection("matches").doc(prediction.matchId);
  const predictionRef = firestore
    .collection("predictions")
    .doc(uid)
    .collection("matches")
    .doc(prediction.matchId);

  await firestore.runTransaction(async (transaction) => {
    const matchSnapshot = await transaction.get(matchRef);
    if (!matchSnapshot.exists) {
      throw new HttpsError("not-found", "Match not found.");
    }

    const match = readMatchPredictionOptions(
      matchSnapshot.id,
      matchSnapshot.data() as Record<string, unknown>,
    );
    if (match.status !== "UPCOMING") {
      throw new HttpsError("failed-precondition", "Predictions are locked for this match.");
    }
    validatePrediction(prediction, match);

    const existing = await transaction.get(predictionRef);
    transaction.set(predictionRef, {
      uid,
      matchId: prediction.matchId,
      pickedWinner: prediction.pickedWinner,
      bonusAnswers: prediction.bonusAnswers,
      createdAt: existing.exists
        ? existing.get("createdAt") ?? FieldValue.serverTimestamp()
        : FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
  });

  return {
    prediction: { ...prediction, savedAtLabel: "Saved" },
  };
}

export async function listMyPredictionsHandler(
  request: HandlerRequest<unknown>,
  firestore: Firestore,
): Promise<{ predictions: PredictionRecord[] }> {
  const { uid } = requireAuthenticated(request);
  const snapshot = await firestore
    .collection("predictions")
    .doc(uid)
    .collection("matches")
    .orderBy(FieldPath.documentId())
    .get();

  return {
    predictions: snapshot.docs.map((document) =>
      readPredictionRecord(uid, document.id, document.data() as Record<string, unknown>),
    ),
  };
}
