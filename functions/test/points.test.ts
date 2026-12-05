import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { gradeCompletedMatchHandler } from "../src/grading.js";
import { listMyPredictionsHandler } from "../src/predictions.js";
import {
  getLeaderboardsHandler,
  getMyPointLedgerHandler,
} from "../src/points.js";

const projectId = "demo-urja-functions";
const matchId = "match-1";
const testUsers = ["winner-only", "partial", "perfect", "wrong", "no-points"];
let app: App;
let firestore: Firestore;

type TestRequest = {
  data: unknown;
  auth: { uid: string } | null;
};

function request(uid: string | null = "winner-only"): TestRequest {
  return { data: {}, auth: uid ? { uid } : null };
}

function matchFixture(overrides: Record<string, unknown> = {}) {
  return {
    teamA: "TIET Patiala",
    teamAShort: "TIET",
    teamB: "GNDU Amritsar",
    teamBShort: "GNDU",
    status: "COMPLETED",
    officialWinner: "TIET Patiala",
    bonusQuestions: [
      {
        id: "q_margin",
        prompt: "Winning margin",
        pointsReward: 150,
        options: ["1 Goal", "2 Goals"],
      },
      {
        id: "q_top",
        prompt: "Top performer",
        pointsReward: 200,
        options: ["Athlete A", "Athlete B"],
      },
    ],
    officialBonusAnswers: { q_margin: "1 Goal", q_top: "Athlete A" },
    ...overrides,
  };
}

async function addPrediction(
  uid: string,
  pickedWinner: string,
  bonusAnswers: Record<string, string>,
): Promise<void> {
  await firestore.collection("predictions").doc(uid).collection("matches").doc(matchId).set({
    uid,
    matchId,
    pickedWinner,
    bonusAnswers,
  });
}

async function clearTopLevelCollection(collectionName: string): Promise<void> {
  const documents = await firestore.collection(collectionName).get();
  await Promise.all(documents.docs.map((document) => document.ref.delete()));
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore emulator.");
  }
  app = initializeApp({ projectId }, "points-tests");
  firestore = getFirestore(app);
});

beforeEach(async () => {
  await Promise.all(testUsers.map(async (uid) => {
    const predictionDocs = await firestore
      .collection("predictions")
      .doc(uid)
      .collection("matches")
      .get();
    const ledgerDocs = await firestore
      .collection("pointLedgers")
      .doc(uid)
      .collection("transactions")
      .get();
    await Promise.all([
      ...predictionDocs.docs.map((document) => document.ref.delete()),
      ...ledgerDocs.docs.map((document) => document.ref.delete()),
    ]);
  }));
  await Promise.all(
    ["matches", "users", "pointsAccounts", "predictions", "pointLedgers"].map(
      clearTopLevelCollection,
    ),
  );
  await firestore.collection("matches").doc(matchId).set(matchFixture());
  await Promise.all(
    testUsers.map((uid, index) =>
      firestore.collection("users").doc(uid).set({
        name: `Athlete ${index + 1}`,
        college: index < 3 ? "TIET Patiala" : "GNDU Amritsar",
      }),
    ),
  );
});

after(async () => {
  await deleteApp(app);
});

test("grades winner-only, partial, perfect-sweep, and incorrect predictions", async () => {
  await addPrediction("winner-only", "TIET Patiala", {});
  await addPrediction("partial", "TIET Patiala", { q_margin: "1 Goal", q_top: "Athlete B" });
  await addPrediction("perfect", "TIET Patiala", { q_margin: "1 Goal", q_top: "Athlete A" });
  await addPrediction("wrong", "GNDU Amritsar", { q_margin: "2 Goals", q_top: "Athlete B" });

  const result = await gradeCompletedMatchHandler(matchId, firestore);

  assert.deepEqual(result, { matchId, processedCount: 4 });
  const expectedPoints: Record<string, number> = {
    "winner-only": 100,
    partial: 250,
    perfect: 550,
    wrong: 0,
  };
  for (const [uid, points] of Object.entries(expectedPoints)) {
    const prediction = await firestore
      .collection("predictions")
      .doc(uid)
      .collection("matches")
      .doc(matchId)
      .get();
    assert.equal(prediction.get("isGraded"), true);
    assert.equal(prediction.get("pointsAwarded"), points);
    assert.equal(prediction.get("perfectSweepEarned"), uid === "perfect");

    const ledger = await firestore
      .collection("pointLedgers")
      .doc(uid)
      .collection("transactions")
      .get();
    assert.equal(
      ledger.docs.reduce((sum, document) => sum + document.get("pointsDelta"), 0),
      points,
    );
    const account = await firestore.collection("pointsAccounts").doc(uid).get();
    assert.equal(account.get("totalPoints"), points);
    assert.equal(account.get("availablePoints"), points);
  }

  const predictions = await listMyPredictionsHandler(request("perfect"), firestore);
  assert.equal(predictions.predictions[0].isGraded, true);
  assert.equal(predictions.predictions[0].pointsAwarded, 550);
  assert.equal(predictions.predictions[0].perfectSweepEarned, true);
});

test("reprocessing a completed result never creates a second award", async () => {
  await addPrediction("perfect", "TIET Patiala", { q_margin: "1 Goal", q_top: "Athlete A" });

  assert.deepEqual(await gradeCompletedMatchHandler(matchId, firestore), {
    matchId,
    processedCount: 1,
  });
  assert.deepEqual(await gradeCompletedMatchHandler(matchId, firestore), {
    matchId,
    processedCount: 0,
  });

  const ledger = await firestore
    .collection("pointLedgers")
    .doc("perfect")
    .collection("transactions")
    .get();
  assert.equal(ledger.size, 1);
  assert.equal(ledger.docs[0].get("pointsDelta"), 550);
  const account = await firestore.collection("pointsAccounts").doc("perfect").get();
  assert.equal(account.get("totalPoints"), 550);
  assert.equal(account.get("availablePoints"), 550);
  assert.equal(account.get("gradedPredictions"), 1);
});

test("authenticated ledger and leaderboard reads use backend-owned points", async () => {
  await addPrediction("winner-only", "TIET Patiala", {});
  await gradeCompletedMatchHandler(matchId, firestore);

  await assert.rejects(
    getMyPointLedgerHandler(request(null), firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "unauthenticated",
  );
  await assert.rejects(
    getLeaderboardsHandler(request(null), firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "unauthenticated",
  );

  const ledger = await getMyPointLedgerHandler(request(), firestore);
  assert.deepEqual(ledger.transactions.map(({ id, pointsDelta, source }) => ({
    id,
    pointsDelta,
    source,
  })), [{
    id: `prediction_${matchId}`,
    pointsDelta: 100,
    source: "PREDICTION",
  }]);

  const leaderboards = await getLeaderboardsHandler(request("no-points"), firestore);
  const currentUser = leaderboards.individuals.find((entry) => entry.isCurrentUser);
  assert.deepEqual(currentUser, {
    uid: "no-points",
    name: "Athlete 5",
    college: "GNDU Amritsar",
    points: 0,
    accuracyPercent: 0,
    isCurrentUser: true,
  });
  assert.equal(
    leaderboards.individuals.find((entry) => entry.uid === "winner-only")?.accuracyPercent,
    100,
  );
  assert.equal(
    leaderboards.colleges.find((standing) => standing.college === "TIET Patiala")?.totalPoints,
    100,
  );
  assert.equal(
    leaderboards.colleges.find((standing) => standing.isUserCollege)?.college,
    "GNDU Amritsar",
  );
});

test("clients cannot directly read or write point ledgers or point accounts", async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  assert.ok(host);
  const ledgerEndpoint =
    `http://${host}/v1/projects/${projectId}/databases/(default)/documents/pointLedgers/winner-only/transactions/forged`;
  const accountEndpoint =
    `http://${host}/v1/projects/${projectId}/databases/(default)/documents/pointsAccounts/winner-only`;

  for (const endpoint of [ledgerEndpoint, accountEndpoint]) {
    assert.equal((await fetch(endpoint)).status, 403);
    assert.equal(
      (await fetch(endpoint, {
        method: "PATCH",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ fields: { totalPoints: { integerValue: "999999" } } }),
      })).status,
      403,
    );
  }
});
