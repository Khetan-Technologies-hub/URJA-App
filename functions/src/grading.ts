import { FieldValue, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";

type BonusQuestion = {
  id: string;
  prompt: string;
  pointsReward: number;
  options: string[];
};

type CompletedMatch = {
  id: string;
  teamA: string;
  teamAShort: string;
  teamB: string;
  teamBShort: string;
  officialWinner: string;
  bonusQuestions: BonusQuestion[];
  officialBonusAnswers: Record<string, string>;
};

type GradedPrediction = {
  matchId: string;
  pickedWinner: string;
  bonusAnswers: Record<string, string>;
  pointsAwarded: number;
  perfectSweepEarned: boolean;
  gradingBreakdown: string[];
};

const WINNER_POINTS = 100;
const PERFECT_SWEEP_BONUS = 100;

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function requiredString(value: unknown, matchId: string, field: string): string {
  if (typeof value !== "string" || value.trim().length === 0) {
    throw new HttpsError("data-loss", `Match ${matchId} has an invalid ${field}.`);
  }
  return value;
}

function requiredInteger(value: unknown, matchId: string, field: string): number {
  if (typeof value !== "number" || !Number.isInteger(value) || value < 0) {
    throw new HttpsError("data-loss", `Match ${matchId} has an invalid ${field}.`);
  }
  return value;
}

function readCompletedMatch(matchId: string, value: Record<string, unknown>): CompletedMatch {
  if (value.status !== "COMPLETED" || !Array.isArray(value.bonusQuestions)) {
    throw new HttpsError("failed-precondition", `Match ${matchId} is not completed.`);
  }

  const teamA = requiredString(value.teamA, matchId, "team A");
  const teamB = requiredString(value.teamB, matchId, "team B");
  const officialWinner = requiredString(value.officialWinner, matchId, "official winner");
  if (officialWinner !== teamA && officialWinner !== teamB) {
    throw new HttpsError("data-loss", `Match ${matchId} has an invalid official winner.`);
  }

  const officialAnswers = value.officialBonusAnswers;
  if (
    !isRecord(officialAnswers) ||
    !Object.values(officialAnswers).every((answer) => typeof answer === "string")
  ) {
    throw new HttpsError("data-loss", `Match ${matchId} has invalid official bonus answers.`);
  }
  const officialBonusAnswers = officialAnswers as Record<string, string>;

  const bonusQuestions = value.bonusQuestions.map((rawQuestion): BonusQuestion => {
    if (!isRecord(rawQuestion) || !Array.isArray(rawQuestion.options)) {
      throw new HttpsError("data-loss", `Match ${matchId} has an invalid bonus question.`);
    }
    if (!rawQuestion.options.every((option) => typeof option === "string")) {
      throw new HttpsError("data-loss", `Match ${matchId} has invalid bonus options.`);
    }
    return {
      id: requiredString(rawQuestion.id, matchId, "bonus question ID"),
      prompt: requiredString(rawQuestion.prompt, matchId, "bonus question prompt"),
      pointsReward: requiredInteger(rawQuestion.pointsReward, matchId, "bonus reward"),
      options: rawQuestion.options,
    };
  });

  const questionsById = new Map(bonusQuestions.map((question) => [question.id, question]));
  if (
    questionsById.size !== bonusQuestions.length ||
    Object.keys(officialBonusAnswers).length !== questionsById.size ||
    Object.entries(officialBonusAnswers).some(
      ([questionId, answer]) => !questionsById.get(questionId)?.options.includes(answer),
    )
  ) {
    throw new HttpsError("data-loss", `Match ${matchId} has invalid official bonus answers.`);
  }

  return {
    id: matchId,
    teamA,
    teamAShort: requiredString(value.teamAShort, matchId, "team A short name"),
    teamB,
    teamBShort: requiredString(value.teamBShort, matchId, "team B short name"),
    officialWinner,
    bonusQuestions,
    officialBonusAnswers,
  };
}

function gradePrediction(
  match: CompletedMatch,
  value: Record<string, unknown>,
): GradedPrediction {
  if (
    value.matchId !== match.id ||
    typeof value.pickedWinner !== "string" ||
    !isRecord(value.bonusAnswers) ||
    !Object.values(value.bonusAnswers).every((answer) => typeof answer === "string")
  ) {
    throw new HttpsError("data-loss", `Prediction for ${match.id} has an invalid stored schema.`);
  }

  const pickedWinner = value.pickedWinner;
  const bonusAnswers = value.bonusAnswers as Record<string, string>;
  const questionIds = new Set(match.bonusQuestions.map((question) => question.id));
  if (
    (pickedWinner !== match.teamA && pickedWinner !== match.teamB) ||
    Object.keys(bonusAnswers).some((questionId) => !questionIds.has(questionId))
  ) {
    throw new HttpsError("data-loss", `Prediction for ${match.id} has invalid answer IDs.`);
  }
  const winnerCorrect = pickedWinner === match.officialWinner;
  const breakdown: string[] = [];
  let total = 0;
  let bonusCorrectCount = 0;

  if (winnerCorrect) {
    total += WINNER_POINTS;
    breakdown.push(`Winner (${match.officialWinner}): +${WINNER_POINTS} pts`);
  } else {
    breakdown.push(`Winner missed (picked ${pickedWinner}, actual ${match.officialWinner}): +0 pts`);
  }

  for (const question of match.bonusQuestions) {
    const userPick = bonusAnswers[question.id];
    const officialAnswer = match.officialBonusAnswers[question.id];
    if (userPick === undefined) continue;

    if (!question.options.includes(userPick)) {
      throw new HttpsError("data-loss", `Prediction for ${match.id} has an invalid bonus answer.`);
    }
    if (userPick === officialAnswer) {
      total += question.pointsReward;
      bonusCorrectCount += 1;
      breakdown.push(`${question.prompt}: +${question.pointsReward} pts`);
    } else {
      breakdown.push(`${question.prompt} missed (actual: ${officialAnswer}): +0 pts`);
    }
  }

  const perfectSweep =
    winnerCorrect &&
    match.bonusQuestions.length > 0 &&
    bonusCorrectCount === match.bonusQuestions.length;
  if (perfectSweep) {
    total += PERFECT_SWEEP_BONUS;
    breakdown.push(`All-Correct Perfect Sweep Bonus: +${PERFECT_SWEEP_BONUS} pts`);
  }

  return {
    matchId: match.id,
    pickedWinner,
    bonusAnswers,
    pointsAwarded: total,
    perfectSweepEarned: perfectSweep,
    gradingBreakdown: breakdown,
  };
}

function readNonNegativeInteger(value: unknown, field: string): number {
  if (typeof value !== "number" || !Number.isInteger(value) || value < 0) {
    throw new HttpsError("data-loss", `Points account has an invalid ${field}.`);
  }
  return value;
}

async function gradeOnePrediction(
  match: CompletedMatch,
  predictionRef: FirebaseFirestore.DocumentReference,
  uid: string,
  firestore: Firestore,
): Promise<boolean> {
  const matchRef = firestore.collection("matches").doc(match.id);
  const ledgerId = `prediction_${match.id}`;
  const ledgerRef = firestore
    .collection("pointLedgers")
    .doc(uid)
    .collection("transactions")
    .doc(ledgerId);
  const accountRef = firestore.collection("pointsAccounts").doc(uid);
  const profileRef = firestore.collection("users").doc(uid);

  return firestore.runTransaction(async (transaction) => {
    const [matchSnapshot, predictionSnapshot, ledgerSnapshot, accountSnapshot, profileSnapshot] =
      await Promise.all([
        transaction.get(matchRef),
        transaction.get(predictionRef),
        transaction.get(ledgerRef),
        transaction.get(accountRef),
        transaction.get(profileRef),
      ]);
    if (!matchSnapshot.exists || !predictionSnapshot.exists) return false;

    const currentMatch = readCompletedMatch(
      matchSnapshot.id,
      matchSnapshot.data() as Record<string, unknown>,
    );
    const prediction = gradePrediction(
      currentMatch,
      predictionSnapshot.data() as Record<string, unknown>,
    );

    if (ledgerSnapshot.exists) {
      if (predictionSnapshot.get("isGraded") !== true) {
        transaction.update(predictionRef, {
          isGraded: true,
          pointsAwarded: prediction.pointsAwarded,
          perfectSweepEarned: prediction.perfectSweepEarned,
          gradingBreakdown: prediction.gradingBreakdown,
          gradedAt: FieldValue.serverTimestamp(),
        });
      }
      return false;
    }

    const account = accountSnapshot.data();
    const previousPoints = accountSnapshot.exists
      ? readNonNegativeInteger(account?.totalPoints, "total points")
      : 0;
    const previousAvailablePoints = accountSnapshot.exists
      ? readNonNegativeInteger(account?.availablePoints ?? previousPoints, "available point balance")
      : 0;
    const previousGraded = accountSnapshot.exists
      ? readNonNegativeInteger(account?.gradedPredictions, "graded prediction count")
      : 0;
    const previousScoring = accountSnapshot.exists
      ? readNonNegativeInteger(account?.scoringPredictions, "scoring prediction count")
      : 0;
    const profile = profileSnapshot.data();
    const name = typeof profile?.name === "string" && profile.name.trim()
      ? profile.name
      : uid;
    const college = typeof profile?.college === "string" && profile.college.trim()
      ? profile.college
      : "Unassigned";

    transaction.update(predictionRef, {
      isGraded: true,
      pointsAwarded: prediction.pointsAwarded,
      perfectSweepEarned: prediction.perfectSweepEarned,
      gradingBreakdown: prediction.gradingBreakdown,
      gradedAt: FieldValue.serverTimestamp(),
    });
    transaction.create(ledgerRef, {
      id: ledgerId,
      uid,
      matchId: match.id,
      title: prediction.perfectSweepEarned
        ? `Perfect Sweep · ${match.teamAShort} vs ${match.teamBShort}`
        : `Prediction · ${match.teamAShort} vs ${match.teamBShort}`,
      source: "PREDICTION",
      pointsDelta: prediction.pointsAwarded,
      timestampLabel: "Final result posted",
      detail: prediction.gradingBreakdown.join(" · ") || "Auto-graded on final result",
      createdAt: FieldValue.serverTimestamp(),
    });
    transaction.set(accountRef, {
      uid,
      name,
      college,
      totalPoints: previousPoints + prediction.pointsAwarded,
      availablePoints: previousAvailablePoints + prediction.pointsAwarded,
      gradedPredictions: previousGraded + 1,
      scoringPredictions: previousScoring + (prediction.pointsAwarded > 0 ? 1 : 0),
      updatedAt: FieldValue.serverTimestamp(),
      createdAt: accountSnapshot.exists
        ? account?.createdAt ?? FieldValue.serverTimestamp()
        : FieldValue.serverTimestamp(),
    });
    return true;
  });
}

export async function gradeCompletedMatchHandler(
  matchId: string,
  firestore: Firestore,
): Promise<{ matchId: string; processedCount: number }> {
  const matchSnapshot = await firestore.collection("matches").doc(matchId).get();
  if (!matchSnapshot.exists) {
    throw new HttpsError("not-found", "Match not found.");
  }
  const match = readCompletedMatch(
    matchSnapshot.id,
    matchSnapshot.data() as Record<string, unknown>,
  );
  const predictions = await firestore
    .collectionGroup("matches")
    .where("matchId", "==", match.id)
    .get();

  let processedCount = 0;
  for (const prediction of predictions.docs) {
    const userDocument = prediction.ref.parent.parent;
    if (!userDocument || prediction.ref.parent.id !== "matches") {
      throw new HttpsError("data-loss", `Prediction ${prediction.id} is stored at an invalid path.`);
    }
    if (await gradeOnePrediction(match, prediction.ref, userDocument.id, firestore)) {
      processedCount += 1;
    }
  }

  return { matchId, processedCount };
}
