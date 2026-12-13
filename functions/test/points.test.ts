import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getAuth, type Auth } from "firebase-admin/auth";
import { Timestamp, getFirestore, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { bootstrapOwner } from "../src/admin.js";
import { gradeCompletedMatch, gradePick, isCompletion } from "../src/grading.js";
import {
  DEFAULT_POINTS_CONFIG,
  adjustPointsHandler,
  awardWelcomeBonusHandler,
  getLeaderboardsHandler,
  getMyPointLedgerHandler,
  getMyRankHandler,
  getPointsConfigHandler,
  listedCollegeId,
  rebuildLeaderboards,
  updatePointsConfigHandler,
} from "../src/points.js";
import { getMyPredictionsHandler, savePredictionHandler } from "../src/predictions.js";
import { toAdminRequest, type AdminRequest } from "../src/roles.js";

const projectId = "demo-urja-functions";
const password = "test-password";
const OWNER = "owner@example.test";
const KICKOFF = Date.UTC(2027, 1, 20, 4, 30);

let app: App;
let firestore: Firestore;
let auth: Auth;
let authHost: string;

const fan = (uid: string) => ({ data: {}, auth: { uid } });

async function ownerRequest(data: unknown): Promise<AdminRequest<unknown>> {
  const response = await fetch(
    `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key`,
    { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ email: OWNER, password, returnSecureToken: true }) },
  );
  const body = (await response.json()) as { idToken: string; localId: string };
  const claims = JSON.parse(Buffer.from(body.idToken.split(".")[1], "base64url").toString("utf8"));
  return toAdminRequest(data, { uid: body.localId, token: claims });
}

function rejectsWith(code: string, reason?: string) {
  return (error: unknown) => {
    assert.ok(error instanceof HttpsError, String(error));
    assert.equal(error.code, code, error.message);
    if (reason) assert.equal((error.details as { reason?: string; field?: string })?.reason ?? (error.details as { field?: string })?.field, reason);
    return true;
  };
}

const match = {
  sport: "Hockey", stage: "Final", dayNumber: 1, dayLabel: "Day 1", startTimeLabel: "10:00 AM IST", countdownLabel: "",
  clockOrDetail: "", venueId: "v", venueName: "Turf", teamA: "TIET Patiala", teamAShort: "TIET", teamB: "GNDU Amritsar",
  teamBShort: "GNDU", scoreA: "0", scoreB: "0", status: "UPCOMING", isStreamed: false, streamChannel: "", streamViewers: 0,
  kickoffAt: Timestamp.fromMillis(KICKOFF),
  bonusQuestions: [
    { id: "q_margin", kind: "WINNING_MARGIN", prompt: "Margin", pointsReward: 150, options: ["1 Goal", "2 Goals"] },
    { id: "q_top", kind: "TOP_PERFORMER", prompt: "Top", pointsReward: 200, options: ["A", "B"] },
  ],
};

async function pick(uid: string, pickedWinner: string, bonusAnswers: Record<string, string> = {}) {
  await savePredictionHandler({ data: { matchId: "m1", pickedWinner, bonusAnswers }, auth: { uid } }, firestore, () => KICKOFF - 60_000);
}

async function complete(officialWinner = "TIET Patiala", answers = { q_margin: "2 Goals", q_top: "A" }) {
  await firestore.collection("matches").doc("m1").update({ status: "COMPLETED", officialWinner, officialBonusAnswers: answers });
}

async function ledgerSum(uid: string) {
  const entries = await firestore.collection("pointLedgers").doc(uid).collection("transactions").get();
  return entries.docs.reduce((sum, document) => sum + Number(document.get("pointsDelta")), 0);
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) throw new Error("Run with the emulators.");
  authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
  app = initializeApp({ projectId }, "points-tests");
  firestore = getFirestore(app);
  auth = getAuth(app);
});

beforeEach(async () => {
  for (const name of ["matches", "predictions", "pointLedgers", "pointsAccounts", "leaderboards", "config", "users", "adminUsers", "adminAuditLog"]) {
    // listDocuments also finds parents that exist only through subcollections (ledgers, picks).
    const existing = await firestore.collection(name).listDocuments();
    await Promise.all(existing.map((document) => firestore.recursiveDelete(document)));
  }
  assert.ok((await fetch(`http://${authHost}/emulator/v1/projects/${projectId}/accounts`, { method: "DELETE" })).ok);
  await auth.createUser({ email: OWNER, password });
  await bootstrapOwner(firestore, auth, { email: OWNER, isSample: true });
  await firestore.collection("matches").doc("m1").set(match);
  for (const [uid, name, collegeId] of [["sweep", "Sweep", "col_tiet"], ["winner", "Winner", "col_tiet"], ["partial", "Partial", "col_pec"], ["wrong", "Wrong", "col_pec"]]) {
    await firestore.collection("users").doc(uid).set({ name, collegeId, college: collegeId.replace("col_", "").toUpperCase() });
  }
});

after(async () => {
  await deleteApp(app);
});

test("welcome bonus does nothing without a profile, so a deleted account can't be recreated", async () => {
  assert.deepEqual(await awardWelcomeBonusHandler(fan("ghost"), firestore), { awarded: false, points: 0 });
  assert.equal((await firestore.collection("pointsAccounts").doc("ghost").get()).exists, false);
  assert.equal((await firestore.collection("pointLedgers").doc("ghost").collection("transactions").get()).size, 0);
});

test("grading rules: winner-only, partial, perfect sweep and wrong", () => {
  const completed = { id: "m1", teamAShort: "TIET", teamBShort: "GNDU", officialWinner: "TIET Patiala", questions: [{ id: "q1", prompt: "Margin", pointsReward: 150 }, { id: "q2", prompt: "Top", pointsReward: 200 }], answers: { q1: "2", q2: "A" } };
  const rules = { winnerPoints: 100, perfectSweepBonus: 100 };
  assert.equal(gradePick(completed, { pickedWinner: "TIET Patiala", bonusAnswers: {} }, rules).pointsAwarded, 100);
  assert.equal(gradePick(completed, { pickedWinner: "TIET Patiala", bonusAnswers: { q1: "2", q2: "B" } }, rules).pointsAwarded, 250);
  const sweep = gradePick(completed, { pickedWinner: "TIET Patiala", bonusAnswers: { q1: "2", q2: "A" } }, rules);
  assert.deepEqual([sweep.pointsAwarded, sweep.perfectSweepEarned], [550, true]);
  const wrongWinner = gradePick(completed, { pickedWinner: "GNDU Amritsar", bonusAnswers: { q1: "2", q2: "A" } }, rules);
  assert.deepEqual([wrongWinner.pointsAwarded, wrongWinner.perfectSweepEarned, wrongWinner.won], [350, false, false]);
  assert.equal(gradePick({ ...completed, questions: [] }, { pickedWinner: "TIET Patiala", bonusAnswers: {} }, rules).perfectSweepEarned, false);
  assert.ok(isCompletion({ status: "LIVE" }, { status: "COMPLETED" }));
  assert.ok(!isCompletion({ status: "COMPLETED" }, { status: "COMPLETED" }));
});

test("completing a match grades every prediction once, keeps the ledger and account in step, and ranks", async () => {
  await pick("sweep", "TIET Patiala", { q_margin: "2 Goals", q_top: "A" });
  await pick("winner", "TIET Patiala");
  await pick("partial", "GNDU Amritsar", { q_margin: "2 Goals" });
  await pick("wrong", "GNDU Amritsar", { q_top: "B" });
  await awardWelcomeBonusHandler(fan("sweep"), firestore);
  await complete();

  const first = await gradeCompletedMatch(firestore, "m1");
  assert.equal(first.graded, 4);
  // A repeated event (trigger retry) pays nothing more.
  assert.equal((await gradeCompletedMatch(firestore, "m1")).graded, 0);

  const expected: Record<string, number> = { sweep: 550, winner: 100, partial: 150, wrong: 0 };
  for (const [uid, points] of Object.entries(expected)) {
    const account = (await firestore.collection("pointsAccounts").doc(uid).get()).data();
    assert.equal(account?.totalPoints, points, uid);
    assert.equal(account?.availablePoints, await ledgerSum(uid), `${uid}: available equals the ledger`);
    assert.equal(account?.predictionsGraded, 1);
  }
  assert.equal((await firestore.collection("pointsAccounts").doc("sweep").get()).get("availablePoints"), 650, "welcome + prediction");

  const mine = await getMyPredictionsHandler(fan("sweep"), firestore);
  assert.equal(mine.predictions[0].isGraded, true);
  assert.equal(mine.predictions[0].perfectSweepEarned, true);

  const boards = await getLeaderboardsHandler(fan("partial"), firestore);
  const individual = boards.individual as Array<{ displayName: string; totalPoints: number; rank: number }>;
  assert.deepEqual(individual.map((row) => [row.rank, row.displayName, row.totalPoints]), [[1, "Sweep", 550], [2, "Partial", 150], [3, "Winner", 100], [4, "Wrong", 0]]);
  assert.ok(!JSON.stringify(individual).includes("sweep\""), "no uids on the board");
  const colleges = boards.colleges as Array<{ collegeId: string; totalPoints: number; members: number }>;
  assert.deepEqual(colleges.map((row) => [row.collegeId, row.totalPoints, row.members]), [["col_tiet", 650, 2], ["col_pec", 150, 2]]);
  assert.deepEqual(boards.me, { rank: 2, totalPoints: 150, displayName: "Partial" });
  assert.deepEqual((await getMyRankHandler(fan("wrong"), firestore)).me?.rank, 4);
  assert.equal((await getMyRankHandler(fan("nobody"), firestore)).me, null);
});

test("athletes who picked Other are grouped by their typed college, never into one row (#105)", async () => {
  assert.deepEqual([listedCollegeId("col_tiet"), listedCollegeId("other"), listedCollegeId(" "), listedCollegeId(7)], ["col_tiet", null, null, null]);
  const account = (collegeId: string | null, college: string, totalPoints: number) =>
    ({ uid: college, displayName: college, collegeId, college, totalPoints, predictionsGraded: 1, predictionsWon: 1 });
  // Accounts written before the fix still hold "other"; the rebuild must not trust it.
  await firestore.collection("pointsAccounts").doc("a").set(account("other", "Small College", 100));
  await firestore.collection("pointsAccounts").doc("b").set(account("other", "small college ", 50));
  await firestore.collection("pointsAccounts").doc("c").set(account("other", "Far College", 70));
  await firestore.collection("pointsAccounts").doc("d").set(account("col_tiet", "Thapar Institute", 30));
  await rebuildLeaderboards(firestore);
  const entries = (await firestore.collection("leaderboards").doc("colleges").get()).get("entries") as
    Array<{ collegeId: string | null; college: string; totalPoints: number; members: number }>;
  assert.deepEqual(
    entries.map((row) => [row.collegeId, row.college, row.totalPoints, row.members]),
    [[null, "Small College", 150, 2], [null, "Far College", 70, 1], ["col_tiet", "Thapar Institute", 30, 1]],
  );
});

test("a new account copies a listed collegeId and drops \"other\" (#105)", async () => {
  await firestore.collection("users").doc("unlisted").set({ name: "Unlisted", collegeId: "other", college: "Far College" });
  await awardWelcomeBonusHandler(fan("unlisted"), firestore);
  await awardWelcomeBonusHandler(fan("sweep"), firestore);
  const unlisted = (await firestore.collection("pointsAccounts").doc("unlisted").get()).data();
  assert.deepEqual([unlisted?.collegeId, unlisted?.college], [null, "Far College"]);
  assert.equal((await firestore.collection("pointsAccounts").doc("sweep").get()).get("collegeId"), "col_tiet");
});

test("the welcome bonus is paid once and the ledger reads back newest first", async () => {
  assert.deepEqual(await awardWelcomeBonusHandler(fan("winner"), firestore), { awarded: true, points: 100 });
  assert.deepEqual(await awardWelcomeBonusHandler(fan("winner"), firestore), { awarded: false, points: 0 });
  const ledger = await getMyPointLedgerHandler(fan("winner"), firestore);
  assert.equal(ledger.availablePoints, 100);
  assert.equal(ledger.totalPoints, 0, "the welcome bonus isn't leaderboard points");
  assert.deepEqual(ledger.entries.map((entry) => entry.id), ["welcome"]);
  await assert.rejects(awardWelcomeBonusHandler({ data: {}, auth: null }, firestore), rejectsWith("unauthenticated"));
});

test("owners configure points and adjust balances, audited, never below zero", async () => {
  await assert.rejects(updatePointsConfigHandler(toAdminRequest({ platform: "desktop", winnerPoints: 200 }, { uid: "x", token: { role: "organiser" } }), firestore), rejectsWith("permission-denied"));
  assert.equal((await getPointsConfigHandler(fan("winner"), firestore)).winnerPoints, 100, "defaults before any save");
  await assert.rejects(getPointsConfigHandler({ data: {}, auth: null }, firestore), rejectsWith("unauthenticated"));
  const updated = await updatePointsConfigHandler(await ownerRequest({ platform: "desktop", winnerPoints: 120, reason: "Final rules" }), firestore);
  assert.equal((await getPointsConfigHandler(fan("winner"), firestore)).winnerPoints, 120, "athletes read the saved config");
  assert.equal(updated.config.winnerPoints, 120);
  assert.equal(updated.config.perfectSweepBonus, DEFAULT_POINTS_CONFIG.perfectSweepBonus);
  // A second save reads the stored document back: only settings, no updatedAt/updatedBy.
  const again = await updatePointsConfigHandler(await ownerRequest({ platform: "desktop", perfectSweepBonus: 90, reason: "Tune" }), firestore);
  assert.deepEqual(Object.keys(again.config).sort(), Object.keys(DEFAULT_POINTS_CONFIG).sort());
  assert.equal(again.config.winnerPoints, 120);
  assert.equal((await firestore.collection("config").doc("points").get()).get("updatedBy"), (await ownerRequest({})).auth?.uid);
  await assert.rejects(updatePointsConfigHandler(await ownerRequest({ platform: "desktop", winnerPoints: 5000 }), firestore), rejectsWith("invalid-argument", "winnerPoints"));
  await assert.rejects(updatePointsConfigHandler(await ownerRequest({ platform: "desktop", jackpot: 1 }), firestore), rejectsWith("invalid-argument", "jackpot"));

  // The new winner points apply to the next grading.
  await pick("winner", "TIET Patiala");
  await complete();
  await gradeCompletedMatch(firestore, "m1");
  assert.equal((await firestore.collection("pointsAccounts").doc("winner").get()).get("totalPoints"), 120);

  const adjusted = await adjustPointsHandler(await ownerRequest({ platform: "desktop", uid: "winner", delta: -20, reason: "Duplicate entry" }), firestore);
  assert.equal(adjusted.availablePoints, 100);
  assert.equal((await firestore.collection("pointsAccounts").doc("winner").get()).get("availablePoints"), await ledgerSum("winner"));
  await assert.rejects(adjustPointsHandler(await ownerRequest({ platform: "desktop", uid: "winner", delta: -500, reason: "Too much" }), firestore), rejectsWith("failed-precondition", "NEGATIVE_BALANCE"));
  await assert.rejects(adjustPointsHandler(await ownerRequest({ platform: "desktop", uid: "winner", delta: 10 }), firestore), rejectsWith("invalid-argument", "reason"));
  const audits = (await firestore.collection("adminAuditLog").get()).docs.map((document) => document.get("action"));
  assert.ok(audits.includes("updatePointsConfig") && audits.includes("adjustPoints"));
});

test("Firestore rules: athletes read only their own ledger; nobody writes points, accounts or boards", async () => {
  await awardWelcomeBonusHandler(fan("winner"), firestore);
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  const base = `http://${host}/v1/projects/${projectId}/databases/(default)/documents`;
  for (const path of ["pointsAccounts/winner", "leaderboards/individual", "config/points", "pointLedgers/winner/transactions/welcome"]) {
    const write = await fetch(`${base}/${path}`, { method: "PATCH", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ fields: { x: { integerValue: "1" } } }) });
    assert.equal(write.status, 403, path);
  }
  assert.equal((await fetch(`${base}/pointsAccounts/winner`)).status, 403);
});
