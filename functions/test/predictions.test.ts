import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, Timestamp, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { getMyPredictionsHandler, savePredictionHandler } from "../src/predictions.js";

const projectId = "demo-urja-functions";
const UID = "athlete-1";
const OTHER = "athlete-2";
const MINUTE = 60_000;
/** 20 Feb 2027, 10:00 IST. */
const KICKOFF = Date.UTC(2027, 1, 20, 4, 30);

let app: App;
let firestore: Firestore;
let idToken: string;
let tokenUid: string;

function matchFixture(overrides: Record<string, unknown> = {}) {
  return {
    sport: "Hockey",
    stage: "Semi-final",
    dayNumber: 1,
    dayLabel: "Day 1",
    startTimeLabel: "10:00 AM IST",
    countdownLabel: "",
    clockOrDetail: "",
    venueId: "v_track",
    venueName: "Turf",
    teamA: "TIET Patiala",
    teamAShort: "TIET",
    teamB: "GNDU Amritsar",
    teamBShort: "GNDU",
    scoreA: "0",
    scoreB: "0",
    status: "UPCOMING",
    isStreamed: false,
    streamChannel: "",
    streamViewers: 0,
    kickoffAt: Timestamp.fromMillis(KICKOFF),
    bonusQuestions: [
      { id: "q_margin", kind: "WINNING_MARGIN", prompt: "Margin", pointsReward: 150, options: ["1 Goal", "2 Goals"] },
      { id: "q_top", kind: "TOP_PERFORMER", prompt: "Top", pointsReward: 200, options: ["A", "B"] },
    ],
    ...overrides,
  };
}

function save(data: unknown, at: number, uid: string | null = UID) {
  return savePredictionHandler({ data, auth: uid ? { uid } : null }, firestore, () => at);
}

function rejectsWith(promise: Promise<unknown>, code: string, field?: string) {
  return assert.rejects(promise, (error: unknown) => {
    assert.ok(error instanceof HttpsError, `expected HttpsError, got ${String(error)}`);
    assert.equal(error.code, code);
    if (field) assert.equal((error.details as { field?: string } | undefined)?.field, field);
    return true;
  });
}

async function stored(uid = UID, matchId = "m1") {
  return (await firestore.collection("predictions").doc(uid).collection("matches").doc(matchId).get()).data();
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore and Auth emulators.");
  }
  const response = await fetch(
    `http://${process.env.FIREBASE_AUTH_EMULATOR_HOST}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake-api-key`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: "predictions-tests@example.test", password: "test-password", returnSecureToken: true }),
    },
  );
  const body = (await response.json()) as { idToken?: unknown; localId?: unknown };
  assert.ok(response.ok && typeof body.idToken === "string" && typeof body.localId === "string");
  idToken = body.idToken as string;
  tokenUid = body.localId as string;
  app = initializeApp({ projectId }, "predictions-tests");
  firestore = getFirestore(app);
});

beforeEach(async () => {
  for (const uid of [UID, OTHER, tokenUid]) {
    const existing = await firestore.collection("predictions").doc(uid).collection("matches").get();
    await Promise.all(existing.docs.map((document) => document.ref.delete()));
  }
  const matches = await firestore.collection("matches").get();
  await Promise.all(matches.docs.map((document) => document.ref.delete()));
  await firestore.collection("matches").doc("m1").set(matchFixture());
});

after(async () => {
  await deleteApp(app);
});

test("an athlete creates and revises one prediction before kickoff", async () => {
  const first = await save(
    { matchId: "m1", pickedWinner: "TIET Patiala", bonusAnswers: { q_margin: "1 Goal" } },
    KICKOFF - 60 * MINUTE,
  );
  assert.equal(first.created, true);
  assert.equal(first.prediction.pickedWinner, "TIET Patiala");
  assert.equal(first.prediction.savedAt, new Date(KICKOFF - 60 * MINUTE).toISOString());

  const revised = await save(
    { matchId: "m1", pickedWinner: "GNDU Amritsar", bonusAnswers: { q_margin: "2 Goals", q_top: "B" } },
    KICKOFF - MINUTE,
  );
  assert.equal(revised.created, false);
  assert.equal(revised.prediction.createdAt, first.prediction.createdAt);
  assert.equal(revised.prediction.savedAt, new Date(KICKOFF - MINUTE).toISOString());

  const record = await stored();
  assert.equal(record?.uid, UID);
  assert.equal(record?.pickedWinner, "GNDU Amritsar");
  assert.deepEqual(record?.bonusAnswers, { q_margin: "2 Goals", q_top: "B" });

  const mine = await getMyPredictionsHandler({ data: {}, auth: { uid: UID } }, firestore);
  assert.equal(mine.predictions.length, 1);
  assert.deepEqual(mine.predictions[0], revised.prediction);
});

test("a winner-only prediction is accepted without bonus answers", async () => {
  const result = await save({ matchId: "m1", pickedWinner: "TIET Patiala" }, KICKOFF - MINUTE);
  assert.deepEqual(result.prediction.bonusAnswers, {});
});

test("predictions lock at kickoff even while the match is still UPCOMING", async () => {
  await save({ matchId: "m1", pickedWinner: "TIET Patiala" }, KICKOFF - MINUTE);
  await rejectsWith(save({ matchId: "m1", pickedWinner: "GNDU Amritsar" }, KICKOFF), "failed-precondition");
  await rejectsWith(save({ matchId: "m1", pickedWinner: "GNDU Amritsar" }, KICKOFF + MINUTE), "failed-precondition");
  assert.equal((await stored())?.pickedWinner, "TIET Patiala");
});

test("lockAt overrides kickoffAt", async () => {
  await firestore.collection("matches").doc("m1").update({ lockAt: Timestamp.fromMillis(KICKOFF - 30 * MINUTE) });
  await rejectsWith(save({ matchId: "m1", pickedWinner: "TIET Patiala" }, KICKOFF - 30 * MINUTE), "failed-precondition");
  const early = await save({ matchId: "m1", pickedWinner: "TIET Patiala" }, KICKOFF - 31 * MINUTE);
  assert.equal(early.created, true);
});

test("predictions lock once the match is LIVE or COMPLETED, whatever the clock says", async () => {
  for (const status of ["LIVE", "COMPLETED"]) {
    await firestore.collection("matches").doc("m1").update({ status });
    await rejectsWith(save({ matchId: "m1", pickedWinner: "TIET Patiala" }, KICKOFF - 60 * MINUTE), "failed-precondition");
  }
  assert.equal(await stored(), undefined);
});

test("a fixture without a kickoff time locks only on status", async () => {
  await firestore.collection("matches").doc("m2").set(matchFixture({ kickoffAt: null }));
  const result = await save({ matchId: "m2", pickedWinner: "TIET Patiala" }, KICKOFF + 600 * MINUTE);
  assert.equal(result.created, true);
});

test("a malformed kickoffAt or lockAt refuses the save instead of switching the lock off", async () => {
  const late = KICKOFF + 60 * MINUTE;
  await firestore.collection("matches").doc("m2").set(matchFixture({ kickoffAt: "2027-02-20T04:30:00Z" }));
  await rejectsWith(save({ matchId: "m2", pickedWinner: "TIET Patiala" }, late), "data-loss");

  await firestore.collection("matches").doc("m3").set(matchFixture({ lockAt: "soon" }));
  await rejectsWith(save({ matchId: "m3", pickedWinner: "TIET Patiala" }, KICKOFF - 60 * MINUTE), "data-loss");

  await firestore.collection("matches").doc("m4").set(
    matchFixture({ lockAt: Timestamp.fromMillis(KICKOFF - 30 * MINUTE), kickoffAt: -1 }),
  );
  await rejectsWith(save({ matchId: "m4", pickedWinner: "TIET Patiala" }, KICKOFF - 60 * MINUTE), "data-loss");

  for (const matchId of ["m2", "m3", "m4"]) assert.equal(await stored(UID, matchId), undefined);
});

test("invalid match, winner or answers are rejected without changes", async () => {
  await save({ matchId: "m1", pickedWinner: "TIET Patiala", bonusAnswers: { q_top: "A" } }, KICKOFF - 10 * MINUTE);
  const at = KICKOFF - 5 * MINUTE;
  await rejectsWith(save({ matchId: "nope", pickedWinner: "TIET Patiala" }, at), "not-found");
  await rejectsWith(save({ matchId: "bad id!", pickedWinner: "TIET Patiala" }, at), "invalid-argument", "matchId");
  await rejectsWith(save({ matchId: "m1", pickedWinner: "PU Chandigarh" }, at), "invalid-argument", "pickedWinner");
  await rejectsWith(save({ matchId: "m1", pickedWinner: "" }, at), "invalid-argument", "pickedWinner");
  await rejectsWith(
    save({ matchId: "m1", pickedWinner: "GNDU Amritsar", bonusAnswers: { q_margin: "5 Goals" } }, at),
    "invalid-argument",
    "bonusAnswers.q_margin",
  );
  await rejectsWith(
    save({ matchId: "m1", pickedWinner: "GNDU Amritsar", bonusAnswers: { q_unknown: "A" } }, at),
    "invalid-argument",
    "bonusAnswers.q_unknown",
  );
  await rejectsWith(
    save({ matchId: "m1", pickedWinner: "GNDU Amritsar", bonusAnswers: { q_top: 1 } }, at),
    "invalid-argument",
    "bonusAnswers",
  );
  await rejectsWith(save("not an object", at), "invalid-argument");

  const record = await stored();
  assert.equal(record?.pickedWinner, "TIET Patiala");
  assert.deepEqual(record?.bonusAnswers, { q_top: "A" });
});

test("a uid in the request is ignored and signed-out callers are refused", async () => {
  await save({ matchId: "m1", pickedWinner: "TIET Patiala", uid: OTHER }, KICKOFF - MINUTE);
  assert.equal((await stored(UID))?.uid, UID);
  assert.equal(await stored(OTHER), undefined);

  await rejectsWith(save({ matchId: "m1", pickedWinner: "TIET Patiala" }, KICKOFF - MINUTE, null), "unauthenticated");
  await rejectsWith(getMyPredictionsHandler({ data: {}, auth: null }, firestore), "unauthenticated");

  const others = await getMyPredictionsHandler({ data: { uid: UID }, auth: { uid: OTHER } }, firestore);
  assert.deepEqual(others.predictions, []);
});

test("Firestore rules let athletes read only their own predictions and write none", async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  assert.ok(host);
  await save({ matchId: "m1", pickedWinner: "TIET Patiala" }, KICKOFF - MINUTE, tokenUid);
  await save({ matchId: "m1", pickedWinner: "TIET Patiala" }, KICKOFF - MINUTE, OTHER);
  const base = `http://${host}/v1/projects/${projectId}/databases/(default)/documents/predictions`;
  const headers = { Authorization: `Bearer ${idToken}` };

  assert.equal((await fetch(`${base}/${tokenUid}/matches/m1`, { headers })).status, 200);
  assert.equal((await fetch(`${base}/${OTHER}/matches/m1`, { headers })).status, 403);
  assert.equal((await fetch(`${base}/${OTHER}/matches/m1`)).status, 403);

  const write = await fetch(`${base}/${tokenUid}/matches/m1`, {
    method: "PATCH",
    headers: { ...headers, "Content-Type": "application/json" },
    body: JSON.stringify({ fields: { pickedWinner: { stringValue: "GNDU Amritsar" } } }),
  });
  assert.equal(write.status, 403);
});
