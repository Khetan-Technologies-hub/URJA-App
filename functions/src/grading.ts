import { FieldValue, type DocumentReference, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { applyCredit, readCreditContext, readPointsConfig, rebuildLeaderboards, type PointsConfig } from "./points.js";

/**
 * Grades predictions when a match is completed (#101). The rules match the app's
 * `DefaultPredictionGrader`: the winner earns `winnerPoints`, each correct bonus answer its
 * question's `pointsReward`, and getting the winner and every question right adds
 * `perfectSweepBonus` (only when the match has at least one question). Each prediction is graded
 * in its own transaction with ledger entry `prediction_{matchId}`, so a repeated event never pays
 * twice.
 */
type Question = { id: string; prompt: string; pointsReward: number };
type CompletedMatch = {
  id: string;
  teamAShort: string;
  teamBShort: string;
  officialWinner: string;
  questions: Question[];
  answers: Record<string, string>;
};

export type Grade = { pointsAwarded: number; perfectSweepEarned: boolean; won: boolean; breakdown: string[] };

function readCompleted(id: string, data: Record<string, unknown>): CompletedMatch {
  if (data.status !== "COMPLETED" || typeof data.officialWinner !== "string") {
    throw new HttpsError("failed-precondition", `Match ${id} has no final result.`);
  }
  const questions = (Array.isArray(data.bonusQuestions) ? data.bonusQuestions : []).map((raw) => {
    const q = raw as Record<string, unknown>;
    return { id: String(q.id), prompt: String(q.prompt ?? q.id), pointsReward: Number(q.pointsReward ?? 0) };
  });
  return {
    id,
    teamAShort: String(data.teamAShort ?? data.teamA ?? ""),
    teamBShort: String(data.teamBShort ?? data.teamB ?? ""),
    officialWinner: data.officialWinner,
    questions,
    answers: (typeof data.officialBonusAnswers === "object" && data.officialBonusAnswers !== null ? data.officialBonusAnswers : {}) as Record<string, string>,
  };
}

/** Grades one pick against a final result. Pure, so the rules are easy to test. */
export function gradePick(
  match: CompletedMatch,
  pick: { pickedWinner: string; bonusAnswers: Record<string, string> },
  config: Pick<PointsConfig, "winnerPoints" | "perfectSweepBonus">,
): Grade {
  const breakdown: string[] = [];
  let total = 0;
  const won = pick.pickedWinner === match.officialWinner;
  if (won) {
    total += config.winnerPoints;
    breakdown.push(`Winner (${match.officialWinner}): +${config.winnerPoints} pts`);
  } else {
    breakdown.push(`Winner missed (picked ${pick.pickedWinner}, actual ${match.officialWinner}): +0 pts`);
  }
  let correct = 0;
  for (const question of match.questions) {
    const picked = pick.bonusAnswers[question.id];
    const official = match.answers[question.id];
    if (picked === undefined || official === undefined) continue;
    if (picked === official) {
      total += question.pointsReward;
      correct += 1;
      breakdown.push(`${question.prompt}: +${question.pointsReward} pts`);
    } else {
      breakdown.push(`${question.prompt} missed (actual: ${official}): +0 pts`);
    }
  }
  const perfectSweepEarned = won && match.questions.length > 0 && correct === match.questions.length;
  if (perfectSweepEarned) {
    total += config.perfectSweepBonus;
    breakdown.push(`All-Correct Perfect Sweep Bonus: +${config.perfectSweepBonus} pts`);
  }
  return { pointsAwarded: total, perfectSweepEarned, won, breakdown };
}

async function gradeOne(firestore: Firestore, match: CompletedMatch, config: PointsConfig, predictionRef: DocumentReference, uid: string): Promise<boolean> {
  return firestore.runTransaction(async (transaction) => {
    const prediction = await transaction.get(predictionRef);
    const context = await readCreditContext(transaction, firestore, uid, `prediction_${match.id}`);
    const data = prediction.data();
    if (!data || typeof data.pickedWinner !== "string") return false;
    const grade = gradePick(match, { pickedWinner: data.pickedWinner, bonusAnswers: (data.bonusAnswers ?? {}) as Record<string, string> }, config);
    const credited = applyCredit(
      transaction,
      context,
      {
        source: "PREDICTION",
        pointsDelta: grade.pointsAwarded,
        title: `${grade.perfectSweepEarned ? "Perfect Sweep" : "Prediction"} · ${match.teamAShort} vs ${match.teamBShort}`,
        detail: grade.breakdown.join(" · "),
        matchId: match.id,
      },
      { won: grade.won },
    );
    if (credited || data.isGraded !== true) {
      transaction.update(predictionRef, {
        isGraded: true,
        pointsAwarded: grade.pointsAwarded,
        perfectSweepEarned: grade.perfectSweepEarned,
        gradingBreakdown: grade.breakdown,
        gradedAt: FieldValue.serverTimestamp(),
      });
    }
    return credited;
  });
}

/**
 * Grades every prediction for [matchId], then rebuilds the leaderboards. Safe to run again: graded
 * predictions are skipped. Returns how many were credited this time.
 */
export async function gradeCompletedMatch(firestore: Firestore, matchId: string): Promise<{ matchId: string; graded: number }> {
  const snapshot = await firestore.collection("matches").doc(matchId).get();
  if (!snapshot.exists) throw new HttpsError("not-found", "Match not found.");
  const match = readCompleted(matchId, snapshot.data() as Record<string, unknown>);
  const config = await readPointsConfig(firestore);
  const predictions = await firestore.collectionGroup("matches").where("matchId", "==", matchId).get();
  let graded = 0;
  for (const prediction of predictions.docs) {
    const owner = prediction.ref.parent.parent;
    if (!owner || owner.parent.id !== "predictions") continue;
    if (await gradeOne(firestore, match, config, prediction.ref, owner.id)) graded += 1;
  }
  await rebuildLeaderboards(firestore);
  return { matchId, graded };
}

/** Whether an update of a match document is the moment it's completed. */
export function isCompletion(before: Record<string, unknown> | undefined, after: Record<string, unknown> | undefined): boolean {
  return before?.status === "LIVE" && after?.status === "COMPLETED";
}
