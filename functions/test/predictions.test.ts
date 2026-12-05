import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import {
  listMyPredictionsHandler,
  savePredictionHandler,
} from "../src/predictions.js";

const projectId = "demo-urja-functions";
const testUsers = ["athlete-1", "athlete-2"];
let app: App;
let firestore: Firestore;

type TestRequest = {
  data: unknown;
  auth: { uid: string } | null;
};

function request(data: unknown, uid: string | null = "athlete-1"): TestRequest {
  return { data, auth: uid ? { uid } : null };
}

function matchFixture(overrides: Record<string, unknown> = {}) {
  return {
    teamA: "TIET Patiala",
    teamB: "GNDU Amritsar",
    status: "UPCOMING",
    bonusQuestions: [
      { id: "q_margin", options: ["1 Goal", "2 Goals"] },
      { id: "q_top", options: ["Athlete A", "Athlete B"] },
    ],
    ...overrides,
  };
}

const validPrediction = {
  matchId: "match-1",
  pickedWinner: "TIET Patiala",
  bonusAnswers: { q_margin: "1 Goal" },
};

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore emulator.");
  }
  app = initializeApp({ projectId }, "predictions-tests");
  firestore = getFirestore(app);
});

beforeEach(async () => {
  const matches = await firestore.collection("matches").get();
  await Promise.all(matches.docs.map((document) => document.ref.delete()));
  await Promise.all(
    testUsers.map(async (uid) => {
      const predictions = await firestore
        .collection("predictions")
        .doc(uid)
        .collection("matches")
        .get();
      await Promise.all(predictions.docs.map((document) => document.ref.delete()));
    }),
  );
});

after(async () => {
  await deleteApp(app);
});

test("prediction reads and writes require authentication", async () => {
  await assert.rejects(
    savePredictionHandler(request(validPrediction, null), firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "unauthenticated",
  );
  await assert.rejects(
    listMyPredictionsHandler(request({}, null), firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "unauthenticated",
  );
});

test("saves one server-owned record per athlete and match and permits revisions", async () => {
  await firestore.collection("matches").doc("match-1").set(matchFixture());

  const created = await savePredictionHandler(
    request({ ...validPrediction, uid: "athlete-2" }),
    firestore,
  );
  assert.deepEqual(created.prediction, { ...validPrediction, savedAtLabel: "Saved" });

  const ref = firestore.collection("predictions").doc("athlete-1").collection("matches").doc("match-1");
  const original = await ref.get();
  assert.equal(original.get("uid"), "athlete-1");
  assert.ok(original.get("createdAt").toDate() instanceof Date);
  assert.ok(original.get("updatedAt").toDate() instanceof Date);

  const revised = await savePredictionHandler(
    request({
      ...validPrediction,
      pickedWinner: "GNDU Amritsar",
      bonusAnswers: { q_top: "Athlete B" },
    }),
    firestore,
  );
  assert.equal(revised.prediction.pickedWinner, "GNDU Amritsar");

  const updated = await ref.get();
  assert.equal(updated.get("pickedWinner"), "GNDU Amritsar");
  assert.equal(updated.get("createdAt").toMillis(), original.get("createdAt").toMillis());
  assert.ok(updated.get("updatedAt").toDate() instanceof Date);
  assert.equal(
    (await firestore.collection("predictions").doc("athlete-1").collection("matches").get()).size,
    1,
  );
  assert.equal(
    (await firestore.collection("predictions").doc("athlete-2").collection("matches").get()).size,
    0,
  );
});

test("each athlete has an isolated prediction list", async () => {
  await firestore.collection("matches").doc("match-1").set(matchFixture());
  await savePredictionHandler(request(validPrediction), firestore);
  await savePredictionHandler(
    request({ ...validPrediction, pickedWinner: "GNDU Amritsar" }, "athlete-2"),
    firestore,
  );

  const result = await listMyPredictionsHandler(request({ uid: "athlete-2" }), firestore);
  assert.deepEqual(result.predictions, [{ ...validPrediction, savedAtLabel: "Saved" }]);
});

test("rejects malformed, missing, locked, and invalid-answer predictions", async () => {
  await assert.rejects(
    savePredictionHandler(request(validPrediction), firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "not-found",
  );

  await firestore.collection("matches").doc("match-1").set(matchFixture());
  await savePredictionHandler(request(validPrediction), firestore);
  const predictionRef = firestore
    .collection("predictions")
    .doc("athlete-1")
    .collection("matches")
    .doc("match-1");
  const original = await predictionRef.get();

  await assert.rejects(
    savePredictionHandler(
      request({ ...validPrediction, matchId: "../other" }),
      firestore,
    ),
    (error: unknown) => error instanceof HttpsError && error.code === "invalid-argument",
  );
  assert.equal((await predictionRef.get()).get("pickedWinner"), original.get("pickedWinner"));

  await assert.rejects(
    savePredictionHandler(
      request({ ...validPrediction, pickedWinner: "Unknown team" }),
      firestore,
    ),
    (error: unknown) => error instanceof HttpsError && error.code === "invalid-argument",
  );
  assert.equal((await predictionRef.get()).get("pickedWinner"), original.get("pickedWinner"));

  await assert.rejects(
    savePredictionHandler(
      request({ ...validPrediction, bonusAnswers: { unknown: "1 Goal" } }),
      firestore,
    ),
    (error: unknown) => error instanceof HttpsError && error.code === "invalid-argument",
  );
  await assert.rejects(
    savePredictionHandler(
      request({ ...validPrediction, bonusAnswers: { q_margin: "Athlete A" } }),
      firestore,
    ),
    (error: unknown) => error instanceof HttpsError && error.code === "invalid-argument",
  );
  assert.equal((await predictionRef.get()).get("bonusAnswers").q_margin, "1 Goal");

  await firestore.collection("matches").doc("match-1").update({ status: "LIVE" });
  await assert.rejects(
    savePredictionHandler(request(validPrediction), firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "failed-precondition",
  );
  await firestore.collection("matches").doc("match-1").update({ status: "COMPLETED" });
  await assert.rejects(
    savePredictionHandler(request(validPrediction), firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "failed-precondition",
  );
  assert.equal((await predictionRef.get()).get("pickedWinner"), original.get("pickedWinner"));
});

test("clients cannot directly access prediction records", async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  assert.ok(host);
  const endpoint =
    `http://${host}/v1/projects/${projectId}/databases/(default)/documents/predictions/athlete-1/matches/match-1`;

  const read = await fetch(endpoint);
  assert.equal(read.status, 403);

  const write = await fetch(endpoint, {
    method: "PATCH",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ fields: { pickedWinner: { stringValue: "Forged" } } }),
  });
  assert.equal(write.status, 403);
});
