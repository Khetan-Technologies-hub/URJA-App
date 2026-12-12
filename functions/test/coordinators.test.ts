import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getAuth, type Auth } from "firebase-admin/auth";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { bootstrapOwner, setAdminRoleHandler } from "../src/admin.js";
import { applyPendingAssignments, pendingId } from "../src/assignments.js";
import { upsertSportHandler } from "../src/catalog.js";
import {
  assignSportCoordinatorHandler,
  getMyAdminProfileHandler,
  getScoringDefinitionsHandler,
  listCoordinatorsHandler,
} from "../src/coordinators.js";
import { toAdminRequest } from "../src/roles.js";
import { SCORING_FIXTURES } from "./fixtures/scoring.js";
import { nextSecond, password, projectId, rejectsWith, sport, staffHelpers } from "./staffHelpers.js";

/** Sports coordinators (#156): assignment, pending by email, token revocation and match updates. */
const OWNER = "owner@example.test";
const COACH = "coach@example.test";
const DESK = "desk@example.test";
const LATER = "later@example.test";

let app: App;
let firestore: Firestore;
let auth: Auth;
let authHost: string;
const h = staffHelpers({ authHost: () => authHost, auth: () => auth, firestore: () => firestore });

function assign(sportId: string, email: string, yes = true) {
  return { sportId, email, assign: yes, platform: "android" };
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore and Auth emulators.");
  }
  authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
  app = initializeApp({ projectId }, "coordinators-tests");
  firestore = getFirestore(app);
  auth = getAuth(app);
});

beforeEach(async () => {
  await h.clear(["sports", "matches", "liveMatchFeed", "adminUsers", "adminAuditLog", "pendingCoordinators"]);
  for (const email of [OWNER, COACH, DESK]) await auth.createUser({ email, password });
  await bootstrapOwner(firestore, auth, { email: OWNER, isSample: true });
  await setAdminRoleHandler(await h.requestAs(OWNER, { email: DESK, role: "desk", platform: "desktop" }), firestore, auth);
  await upsertSportHandler(await h.requestAs(OWNER, sport("cricket", { scoring: SCORING_FIXTURES.cricket })), firestore);
  await upsertSportHandler(await h.requestAs(OWNER, sport("football")), firestore);
});

after(async () => {
  await deleteApp(app);
});

test("assigning and removing sports updates the record, claims and audit log", async () => {
  const added = await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", COACH)), firestore, auth);
  assert.deepEqual([added.role, added.sportIds, added.pending, added.changed], ["coordinator", ["cricket"], false, true]);
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("football", COACH)), firestore, auth);

  const coach = await h.signIn(COACH);
  assert.deepEqual([coach.claims.role, coach.claims.organizer, coach.claims.sportIds], ["coordinator", true, ["cricket", "football"]]);
  const record = await h.record(COACH);
  assert.deepEqual([record?.role, record?.sportIds, record?.active], ["coordinator", ["cricket", "football"], true]);

  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", COACH, false)), firestore, auth);
  const last = await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("football", COACH, false)), firestore, auth);
  assert.deepEqual([last.role, last.sportIds], [null, []]);
  const after = await h.signIn(COACH);
  assert.deepEqual([after.claims.role, after.claims.sportIds, after.claims.organizer], [undefined, undefined, undefined]);

  const entries = await h.auditActions("assignSportCoordinator");
  assert.equal(entries.length, 4);
  const first = entries.find((entry) => entry.before === null);
  assert.deepEqual(first?.after, { email: "c***@example.test", role: "coordinator", sportIds: ["cricket"], matchIds: [] });
});

test("assigning a sport never lowers an owner, raises desk, and repeating it changes nothing", async () => {
  const owner = await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", OWNER)), firestore, auth);
  assert.equal(owner.role, "owner");
  assert.equal((await h.signIn(OWNER)).claims.role, "owner");
  const desk = await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", DESK)), firestore, auth);
  assert.equal(desk.role, "coordinator");
  const again = await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", DESK)), firestore, auth);
  assert.equal(again.changed, false);
  // Losing the last sport gives the desk role back: an assignment never takes away a role it raised.
  const removed = await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", DESK, false)), firestore, auth);
  assert.equal(removed.role, "desk");
  const record = (await firestore.collection("adminUsers").doc((await auth.getUserByEmail(DESK)).uid).get()).data();
  assert.deepEqual([record?.role, record?.active, record?.baseRole], ["desk", true, undefined]);
  const desk2 = await h.signIn(DESK);
  assert.deepEqual([desk2.claims.role, desk2.claims.sportIds], ["desk", undefined]);
});

test("only an owner can assign, and the sport must exist", async () => {
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", COACH)), firestore, auth);
  await assert.rejects(assignSportCoordinatorHandler(await h.requestAs(COACH, assign("football", DESK)), firestore, auth), rejectsWith("permission-denied"));
  await assert.rejects(assignSportCoordinatorHandler(await h.requestAs(DESK, assign("cricket", DESK)), firestore, auth), rejectsWith("permission-denied"));
  await assert.rejects(assignSportCoordinatorHandler({ data: assign("cricket", COACH), auth: null }, firestore, auth), rejectsWith("unauthenticated"));
  await assert.rejects(assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("tennis", COACH)), firestore, auth), rejectsWith("invalid-argument"));
  await assert.rejects(assignSportCoordinatorHandler(await h.requestAs(OWNER, { ...assign("cricket", COACH), assign: "yes" }), firestore, auth), rejectsWith("invalid-argument"));
  await assert.rejects(assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", "not-an-email")), firestore, auth), rejectsWith("invalid-argument"));
});

test("a never-signed-in email gets a pending assignment that applies on first sign-in", async () => {
  const pending = await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", "Later@Example.test")), firestore, auth);
  assert.deepEqual([pending.uid, pending.pending, pending.sportIds], [null, true, ["cricket"]]);
  assert.ok((await firestore.collection("pendingCoordinators").doc(pendingId(LATER)).get()).exists);
  const listed = await listCoordinatorsHandler(await h.requestAs(OWNER, {}), firestore);
  assert.deepEqual(listed.coordinators.map((entry) => [entry.email, entry.pending]), [[LATER, true]]);
  assert.equal((await h.auditActions("assignSportCoordinator")).length, 1);

  // First sign-in: the auth trigger runs applyPendingAssignments for the new account.
  const created = await auth.createUser({ email: LATER, password });
  const applied = await applyPendingAssignments(firestore, auth, created);
  assert.deepEqual([applied?.role, applied?.sportIds], ["coordinator", ["cricket"]]);
  assert.equal((await firestore.collection("pendingCoordinators").doc(pendingId(LATER)).get()).exists, false);
  assert.deepEqual((await h.signIn(LATER)).claims.sportIds, ["cricket"]);
  const now = await listCoordinatorsHandler(await h.requestAs(OWNER, {}), firestore);
  assert.deepEqual(now.coordinators.map((entry) => [entry.email, entry.pending, entry.role]), [[LATER, false, "coordinator"]]);
  assert.equal((await h.auditActions("applyPendingAssignments")).length, 1);

  // Removing a pending email's last sport deletes the pending record.
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("football", "never@example.test")), firestore, auth);
  const gone = await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("football", "never@example.test", false)), firestore, auth);
  assert.deepEqual([gone.pending, gone.sportIds], [false, []]);
  assert.equal((await firestore.collection("pendingCoordinators").doc(pendingId("never@example.test")).get()).exists, false);
});

test("getMyAdminProfile also applies a pending assignment", async () => {
  await auth.createUser({ email: LATER, password });
  // Created before the assignment: a pending one is written only for unknown emails, so add it directly.
  await firestore.collection("pendingCoordinators").doc(pendingId(LATER)).set({ email: LATER, sportIds: ["football"] });
  const profile = await getMyAdminProfileHandler(await h.requestAs(LATER, {}), firestore, auth);
  assert.deepEqual(profile, { role: "coordinator", sportIds: ["football"], matchIds: [], applied: true });
  const second = await getMyAdminProfileHandler(await h.requestAs(LATER, {}), firestore, auth);
  assert.equal(second.applied, false);
  await assert.rejects(getMyAdminProfileHandler({ data: {}, auth: null }, firestore, auth), rejectsWith("unauthenticated"));
});

test("listCoordinators is for owners only; coordinators read their own record", async () => {
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", COACH)), firestore, auth);
  await assert.rejects(listCoordinatorsHandler(await h.requestAs(COACH, {}), firestore), rejectsWith("permission-denied"));
  await assert.rejects(listCoordinatorsHandler(await h.requestAs(DESK, {}), firestore), rejectsWith("permission-denied"));
  const { coordinators } = await listCoordinatorsHandler(await h.requestAs(OWNER, {}), firestore);
  assert.deepEqual(coordinators.map((entry) => [entry.email, entry.sportIds]), [[COACH, ["cricket"]]]);
  assert.ok(coordinators[0].assignedAt);
  const own = await getMyAdminProfileHandler(await h.requestAs(COACH, {}), firestore, auth);
  assert.deepEqual([own.role, own.sportIds], ["coordinator", ["cricket"]]);
});

test("gaining a sport keeps the coordinator signed in; losing one revokes their refresh token", async () => {
  const { refreshToken } = await h.signIn(COACH);
  const before = await h.revokedAt(COACH);
  await nextSecond();
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", COACH)), firestore, auth);
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("football", COACH)), firestore, auth);
  assert.equal(await h.revokedAt(COACH), before, "a grant must not revoke refresh tokens");
  const refreshed = await h.refresh(refreshToken);
  assert.ok(refreshed);
  assert.deepEqual([refreshed.role, refreshed.sportIds], ["coordinator", ["cricket", "football"]]);

  await nextSecond();
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("football", COACH, false)), firestore, auth);
  assert.notEqual(await h.revokedAt(COACH), before, "removing a sport must revoke refresh tokens");
  assert.deepEqual((await h.signIn(COACH)).claims.sportIds, ["cricket"]);
});

test("applying a pending assignment at first sign-in doesn't sign the new coordinator out", async () => {
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", LATER)), firestore, auth);
  const created = await auth.createUser({ email: LATER, password });
  const { refreshToken } = await h.signIn(LATER);
  const before = await h.revokedAt(LATER);
  await nextSecond();
  assert.ok(await applyPendingAssignments(firestore, auth, created));
  assert.equal(await h.revokedAt(LATER), before);
  assert.deepEqual((await h.refresh(refreshToken))?.sportIds, ["cricket"]);
});

test("a change to an existing account folds in and deletes its pending record", async () => {
  await auth.createUser({ email: LATER, password });
  await firestore.collection("pendingCoordinators").doc(pendingId(LATER)).set({ email: LATER, sportIds: ["cricket"] });
  const removed = await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", LATER, false)), firestore, auth);
  assert.deepEqual([removed.role, removed.sportIds], [null, []]);
  assert.equal((await firestore.collection("pendingCoordinators").doc(pendingId(LATER)).get()).exists, false);

  await firestore.collection("pendingCoordinators").doc(pendingId(LATER)).set({ email: LATER, sportIds: ["cricket"] });
  const added = await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("football", LATER)), firestore, auth);
  assert.deepEqual([added.role, added.sportIds], ["coordinator", ["cricket", "football"]]);
  const { coordinators } = await listCoordinatorsHandler(await h.requestAs(OWNER, {}), firestore);
  assert.deepEqual(coordinators.map((entry) => [entry.email, entry.pending]), [[LATER, false]]);
});

test("re-granting a coordinator clears the earlier revoke fields", async () => {
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", COACH)), firestore, auth);
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", COACH, false)), firestore, auth);
  const revoked = await h.record(COACH);
  assert.ok(revoked?.revokedBy && revoked.revokedAt);
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("football", COACH)), firestore, auth);
  const regranted = await h.record(COACH);
  assert.deepEqual([regranted?.role, regranted?.active, regranted?.revokedBy, regranted?.revokedAt], ["coordinator", true, undefined, undefined]);
});

test("setAdminRole replaces a coordinator's sports and signs them out", async () => {
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", COACH)), firestore, auth);
  const before = await h.revokedAt(COACH);
  await nextSecond();
  await setAdminRoleHandler(await h.requestAs(OWNER, { email: COACH, role: "viewer", platform: "desktop" }), firestore, auth);
  const record = await h.record(COACH);
  assert.deepEqual([record?.role, record?.sportIds], ["viewer", undefined]);
  const coach = await h.signIn(COACH);
  assert.deepEqual([coach.claims.role, coach.claims.sportIds], ["viewer", undefined]);
  assert.notEqual(await h.revokedAt(COACH), before);
});

// ---- publishMatchUpdate ----

test("a coordinator updates only matches of their sports; the owner updates any", async () => {
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", COACH)), firestore, auth);
  await h.match("m_cricket", "cricket");
  await h.match("m_football", "football");
  await h.match("m_none", null);

  assert.deepEqual(await h.publishAs(COACH, { matchId: "m_cricket", status: "LIVE" }), { matchId: "m_cricket", status: "LIVE" });
  await assert.rejects(h.publishAs(COACH, { matchId: "m_football", status: "LIVE" }), rejectsWith("permission-denied", "NOT_MATCH_ORGANISER"));
  await assert.rejects(h.publishAs(COACH, { matchId: "m_none", status: "LIVE" }), rejectsWith("permission-denied", "NO_SPORT"));
  await assert.rejects(h.publishAs(DESK, { matchId: "m_cricket", status: "LIVE", scoreA: "1", scoreB: "0" }), rejectsWith("permission-denied", "NOT_MATCH_ORGANISER"));
  assert.equal((await firestore.collection("matches").doc("m_football").get()).get("status"), "UPCOMING");
  assert.equal((await firestore.collection("liveMatchFeed").doc("m_football").get()).exists, false);

  assert.equal((await h.publishAs(OWNER, { matchId: "m_football", status: "LIVE" })).status, "LIVE");
  assert.equal((await h.publishAs(OWNER, { matchId: "m_none", status: "LIVE" })).status, "LIVE");
});

test("removing a coordinator's sport stops their match updates at once, even with the old token", async () => {
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", COACH)), firestore, auth);
  await h.match("m_cricket", "cricket", { status: "LIVE" });
  const session = await h.signIn(COACH);
  assert.equal((await h.publishWith(session, { matchId: "m_cricket", status: "LIVE", scoreA: "1", scoreB: "0" })).status, "LIVE");
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", COACH, false)), firestore, auth);
  await assert.rejects(
    h.publishWith(session, { matchId: "m_cricket", status: "LIVE", scoreA: "2", scoreB: "0" }),
    rejectsWith("permission-denied", "NOT_MATCH_ORGANISER"),
  );
  assert.equal((await firestore.collection("matches").doc("m_cricket").get()).get("scoreA"), "1");
});

test("getScoringDefinitions gives coordinators their sports", async () => {
  await assignSportCoordinatorHandler(await h.requestAs(OWNER, assign("cricket", COACH)), firestore, auth);
  const mine = await getScoringDefinitionsHandler(await h.requestAs(COACH, {}), firestore);
  assert.deepEqual(mine.sports.map((entry) => entry.id), ["cricket"]);
  assert.deepEqual(mine.sports[0].scoring, SCORING_FIXTURES.cricket);
  const all = await getScoringDefinitionsHandler(await h.requestAs(OWNER, {}), firestore);
  assert.deepEqual(all.sports.map((entry) => [entry.id, entry.scoring === null]), [["cricket", false], ["football", true]]);
  await assert.rejects(getScoringDefinitionsHandler(await h.requestAs(DESK, {}), firestore), rejectsWith("permission-denied"));
});

test("a demoted owner's old token is refused at once, and their refresh tokens are revoked", async () => {
  await setAdminRoleHandler(await h.requestAs(OWNER, { email: COACH, role: "owner", platform: "desktop" }), firestore, auth);
  const stale = await h.signIn(COACH);
  assert.equal(stale.claims.role, "owner");
  const asStale = (data: unknown) => toAdminRequest(data, { uid: stale.uid, token: stale.claims });
  const before = await h.revokedAt(COACH);
  await nextSecond();
  await setAdminRoleHandler(await h.requestAs(OWNER, { email: COACH, role: "viewer", platform: "desktop" }), firestore, auth);
  assert.notEqual(await h.revokedAt(COACH), before, "losing owner must revoke refresh tokens");

  // The ID token still says owner until it expires; the stored record decides.
  await assert.rejects(
    setAdminRoleHandler(asStale({ email: COACH, role: "owner", platform: "desktop" }), firestore, auth),
    rejectsWith("permission-denied"),
  );
  await assert.rejects(assignSportCoordinatorHandler(asStale(assign("cricket", DESK)), firestore, auth), rejectsWith("permission-denied"));
  await assert.rejects(listCoordinatorsHandler(asStale({}), firestore), rejectsWith("permission-denied"));
  await assert.rejects(upsertSportHandler(asStale(sport("hockey")), firestore), rejectsWith("permission-denied"));
  await h.match("m_cricket", "cricket");
  await assert.rejects(
    h.publishWith(stale, { matchId: "m_cricket", status: "LIVE" }),
    rejectsWith("permission-denied", "NOT_MATCH_ORGANISER"),
  );
  assert.equal((await h.record(COACH))?.role, "viewer");
  assert.equal((await h.auditActions("setAdminRole")).filter((entry) => entry.actorUid === stale.uid).length, 0);
});
