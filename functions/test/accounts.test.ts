import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getAuth, type Auth } from "firebase-admin/auth";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { deleteAccountHandler } from "../src/accounts.js";
import { rebuildLeaderboards } from "../src/points.js";

const projectId = "demo-urja-functions";
const now = () => Math.floor(Date.now() / 1000);
const fan = (uid: string, authTime = now()) => ({ data: {}, auth: { uid, token: { auth_time: authTime } } });

let app: App;
let firestore: Firestore;
let auth: Auth;

const rejectsWith = (code: string, reason?: string) => (error: unknown) => {
  assert.ok(error instanceof HttpsError, String(error));
  assert.equal(error.code, code);
  if (reason) assert.equal((error.details as { reason?: string })?.reason, reason);
  return true;
};

const PATHS = (uid: string) => [
  `users/${uid}`, `users/${uid}/notificationDevices/d1`, `users/${uid}/state/main`, `userStates/${uid}`,
  `predictions/${uid}/matches/m1`, `pointLedgers/${uid}/transactions/t1`, `pointsAccounts/${uid}`,
  `checkIns/${uid}/matches/m1`, `announcementInbox/${uid}/items/a1`, `adminUsers/${uid}`,
];

async function seed(uid: string, name: string) {
  for (const path of PATHS(uid)) await firestore.doc(path).set({ uid, name });
  await firestore.doc(`pointsAccounts/${uid}`).set({ uid, displayName: name, totalPoints: 100, predictionsGraded: 1, predictionsWon: 1 });
  await auth.createUser({ uid, email: `${uid}@example.test` });
}

const exists = async (path: string) => (await firestore.doc(path).get()).exists;
async function remaining(uid: string) {
  const found: string[] = [];
  for (const path of PATHS(uid)) if (await exists(path)) found.push(path);
  return found;
}
const authUserExists = (uid: string) => auth.getUser(uid).then(() => true, () => false);

before(() => {
  if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) throw new Error("Run with the emulators.");
  app = initializeApp({ projectId }, "accounts-tests");
  firestore = getFirestore(app);
  auth = getAuth(app);
});

beforeEach(async () => {
  for (const name of ["matches", "users", "userStates", "predictions", "pointLedgers", "pointsAccounts", "checkIns", "announcementInbox", "adminUsers", "adminAuditLog", "leaderboards"]) {
    const existing = await firestore.collection(name).listDocuments();
    await Promise.all(existing.map((document) => firestore.recursiveDelete(document)));
  }
  assert.ok((await fetch(`http://${process.env.FIREBASE_AUTH_EMULATOR_HOST}/emulator/v1/projects/${projectId}/accounts`, { method: "DELETE" })).ok);
  await seed("a", "Athlete A");
  await seed("b", "Athlete B");
  await firestore.doc("adminUsers/a").set({ role: "coordinator", active: true });
  await firestore.doc("adminUsers/b").set({ role: "coordinator", active: true });
  await firestore.doc("matches/m1").set({ organiserUids: ["a", "b"] });
  await firestore.doc("adminAuditLog/e1").set({ actorUid: "a", action: "x" });
});

after(async () => {
  await deleteApp(app);
});

test("deletes every footprint of the caller and nothing of anyone else", async () => {
  assert.deepEqual(await deleteAccountHandler(fan("a"), firestore, auth), { deleted: true });
  assert.deepEqual(await remaining("a"), []);
  assert.equal(await authUserExists("a"), false);
  assert.equal((await remaining("b")).length, PATHS("b").length);
  assert.equal(await authUserExists("b"), true);
  assert.deepEqual((await firestore.doc("matches/m1").get()).get("organiserUids"), ["b"]);
  assert.ok(await exists("adminAuditLog/e1"));
});

test("the athlete leaves the leaderboards straight away", async () => {
  await rebuildLeaderboards(firestore);
  const before = (await firestore.doc("leaderboards/individual").get()).data()?.rows ?? (await firestore.doc("leaderboards/individual").get()).data();
  assert.match(JSON.stringify(before), /Athlete A/);
  await deleteAccountHandler(fan("a"), firestore, auth);
  const after = (await firestore.doc("leaderboards/individual").get()).data();
  assert.doesNotMatch(JSON.stringify(after), /Athlete A/);
  assert.match(JSON.stringify(after), /Athlete B/);
});

test("rejects unauthenticated callers", async () => {
  await assert.rejects(deleteAccountHandler({ data: {}, auth: null }, firestore, auth), rejectsWith("unauthenticated"));
});

test("a stale sign-in needs re-authentication and deletes nothing", async () => {
  await assert.rejects(deleteAccountHandler(fan("a", now() - 6 * 60), firestore, auth), rejectsWith("failed-precondition", "REAUTH_REQUIRED"));
  await assert.rejects(deleteAccountHandler({ data: {}, auth: { uid: "a" } }, firestore, auth), rejectsWith("failed-precondition", "REAUTH_REQUIRED"));
  assert.equal((await remaining("a")).length, PATHS("a").length);
  assert.equal(await authUserExists("a"), true);
});

test("the active owner cannot delete the account", async () => {
  await firestore.doc("adminUsers/a").set({ role: "owner", active: true });
  await assert.rejects(deleteAccountHandler(fan("a"), firestore, auth), rejectsWith("failed-precondition", "OWNER_CANNOT_DELETE"));
  assert.equal((await remaining("a")).length, PATHS("a").length);
  assert.equal(await authUserExists("a"), true);
  assert.deepEqual((await firestore.doc("matches/m1").get()).get("organiserUids"), ["a", "b"]);
});

test("replays are safe, including after the Auth user is already gone", async () => {
  await deleteAccountHandler(fan("a"), firestore, auth);
  assert.deepEqual(await deleteAccountHandler(fan("a"), firestore, auth), { deleted: true });
  await seed("c", "Athlete C");
  await auth.deleteUser("c");
  assert.deepEqual(await deleteAccountHandler(fan("c"), firestore, auth), { deleted: true });
  assert.deepEqual(await remaining("c"), []);
});

const withData = (data: unknown, authTime = now()) => ({ data, auth: { uid: "a", token: { auth_time: authTime } } });

test("dry run: a non-owner is allowed, a stale sign-in is fine, nothing is deleted", async () => {
  assert.deepEqual(await deleteAccountHandler(withData({ dryRun: true }, now() - 3600), firestore, auth), { deleted: false, allowed: true });
  assert.deepEqual(await deleteAccountHandler({ data: { dryRun: true }, auth: { uid: "a" } }, firestore, auth), { deleted: false, allowed: true });
  assert.equal((await remaining("a")).length, PATHS("a").length);
  assert.equal(await authUserExists("a"), true);
  await assert.rejects(deleteAccountHandler({ data: { dryRun: true }, auth: null }, firestore, auth), rejectsWith("unauthenticated"));
});

test("dry run: the owner is refused", async () => {
  await firestore.doc("adminUsers/a").set({ role: "owner", active: true });
  await assert.rejects(deleteAccountHandler(withData({ dryRun: true }), firestore, auth), rejectsWith("failed-precondition", "OWNER_CANNOT_DELETE"));
});

test("a sign-in time in the future or malformed is REAUTH_REQUIRED", async () => {
  await assert.rejects(deleteAccountHandler(withData({}, now() + 120), firestore, auth), rejectsWith("failed-precondition", "REAUTH_REQUIRED"));
  await assert.rejects(deleteAccountHandler(withData({}, "yesterday" as unknown as number), firestore, auth), rejectsWith("failed-precondition", "REAUTH_REQUIRED"));
  assert.deepEqual(await deleteAccountHandler(withData({}, now() + 10), firestore, auth), { deleted: true });
});

test("if Auth deletion fails after Firestore was cleared, a retry finishes the job", async () => {
  let fail = true;
  const flaky = Object.create(auth) as Auth;
  flaky.deleteUser = async (uid: string) => {
    if (fail) { fail = false; throw new Error("boom"); }
    return auth.deleteUser(uid);
  };
  await assert.rejects(deleteAccountHandler(fan("a"), firestore, flaky), rejectsWith("internal"));
  assert.deepEqual(await remaining("a"), []);
  assert.equal(await authUserExists("a"), true);
  assert.deepEqual(await deleteAccountHandler(fan("a"), firestore, flaky), { deleted: true });
  assert.equal(await authUserExists("a"), false);
});
