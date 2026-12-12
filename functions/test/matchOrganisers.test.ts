import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getAuth, type Auth } from "firebase-admin/auth";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { bootstrapOwner, setAdminRoleHandler } from "../src/admin.js";
import { applyPendingAssignments } from "../src/assignments.js";
import { upsertSportHandler } from "../src/catalog.js";
import { assignSportCoordinatorHandler, getMyAdminProfileHandler, getScoringDefinitionsHandler } from "../src/coordinators.js";
import { assignMatchOrganiserHandler, listMatchOrganisersHandler } from "../src/matchOrganisers.js";
import { nextSecond, password, projectId, rejectsWith, sport, staffHelpers } from "./staffHelpers.js";

/** Per-match organisers (#156): who may pick them, pending by email, roles and match updates. */
const OWNER = "owner@example.test";
const COACH = "coach@example.test"; // coordinator of cricket
const FOOTBALL_COACH = "fb-coach@example.test"; // coordinator of football
const HELPER = "helper@example.test";
const DESK = "desk@example.test";
const LATER = "later@example.test";

let app: App;
let firestore: Firestore;
let auth: Auth;
let authHost: string;
const h = staffHelpers({ authHost: () => authHost, auth: () => auth, firestore: () => firestore });

function pick(matchId: string, email: string, yes = true) {
  return { matchId, email, assign: yes, platform: "ios" };
}

async function assignAs(caller: string, matchId: string, email: string, yes = true) {
  return assignMatchOrganiserHandler(await h.requestAs(caller, pick(matchId, email, yes)), firestore, auth);
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore and Auth emulators.");
  }
  authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
  app = initializeApp({ projectId }, "match-organisers-tests");
  firestore = getFirestore(app);
  auth = getAuth(app);
});

beforeEach(async () => {
  await h.clear(["sports", "matches", "liveMatchFeed", "adminUsers", "adminAuditLog", "pendingCoordinators"]);
  for (const email of [OWNER, COACH, FOOTBALL_COACH, HELPER, DESK]) await auth.createUser({ email, password });
  await bootstrapOwner(firestore, auth, { email: OWNER, isSample: true });
  await setAdminRoleHandler(await h.requestAs(OWNER, { email: DESK, role: "desk", platform: "desktop" }), firestore, auth);
  await upsertSportHandler(await h.requestAs(OWNER, sport("cricket")), firestore);
  await upsertSportHandler(await h.requestAs(OWNER, sport("football")), firestore);
  for (const [email, sportId] of [[COACH, "cricket"], [FOOTBALL_COACH, "football"]]) {
    await assignSportCoordinatorHandler(await h.requestAs(OWNER, { sportId, email, assign: true, platform: "desktop" }), firestore, auth);
  }
  await h.match("m_cricket", "cricket");
  await h.match("m_cricket2", "cricket");
  await h.match("m_football", "football");
  await h.match("m_none", null);
});

after(async () => {
  await deleteApp(app);
});

test("an organiser added to a match gets the Match organiser role, and loses it with the last match", async () => {
  const added = await assignAs(OWNER, "m_cricket", HELPER);
  assert.deepEqual([added.role, added.matchIds, added.changed], ["scorer", ["m_cricket"], true]);
  const helper = await h.signIn(HELPER);
  assert.deepEqual(await h.organisers("m_cricket"), [helper.uid]);
  assert.deepEqual([helper.claims.role, helper.claims.organizer, helper.claims.sportIds], ["scorer", true, undefined]);
  assert.equal((await assignAs(OWNER, "m_cricket", HELPER)).changed, false);

  await assignAs(COACH, "m_cricket2", HELPER);
  assert.equal((await assignAs(OWNER, "m_cricket", HELPER, false)).role, "scorer");
  const removed = await assignAs(COACH, "m_cricket2", HELPER, false);
  assert.deepEqual([removed.role, removed.matchIds], [null, []]);
  assert.equal((await h.signIn(HELPER)).claims.role, undefined);
  assert.deepEqual(await h.organisers("m_cricket2"), []);

  const entries = await h.auditActions("assignMatchOrganiser");
  assert.equal(entries.length, 4);
  assert.ok(entries.every((entry) => entry.target.startsWith("matches/m_cricket")));
  const first = entries.find((entry) => entry.before === null);
  assert.deepEqual(first?.after, { email: "h***@example.test", role: "scorer", sportIds: [], matchIds: ["m_cricket"] });
});

test("only the owner or the match's sport coordinator can pick organisers", async () => {
  assert.equal((await assignAs(COACH, "m_cricket", HELPER)).role, "scorer");
  await assert.rejects(assignAs(FOOTBALL_COACH, "m_cricket", DESK), rejectsWith("permission-denied", "SPORT_NOT_COORDINATED"));
  await assert.rejects(assignAs(FOOTBALL_COACH, "m_cricket", HELPER, false), rejectsWith("permission-denied", "SPORT_NOT_COORDINATED"));
  await assert.rejects(assignAs(COACH, "m_none", DESK), rejectsWith("permission-denied", "SPORT_NOT_COORDINATED"));
  await assert.rejects(assignAs(HELPER, "m_cricket", DESK), rejectsWith("permission-denied"));
  await assert.rejects(assignAs(DESK, "m_cricket", DESK), rejectsWith("permission-denied"));
  await assert.rejects(
    assignMatchOrganiserHandler({ data: pick("m_cricket", DESK), auth: null }, firestore, auth),
    rejectsWith("unauthenticated"),
  );
  await assert.rejects(assignAs(OWNER, "m_missing", DESK), rejectsWith("not-found"));
  await assert.rejects(assignAs(OWNER, "m cricket", DESK), rejectsWith("invalid-argument"));
  await assert.rejects(
    assignMatchOrganiserHandler(await h.requestAs(OWNER, { ...pick("m_cricket", DESK), assign: 1 }), firestore, auth),
    rejectsWith("invalid-argument"),
  );
  // The owner may pick organisers on any match, with or without a sport.
  assert.equal((await assignAs(OWNER, "m_none", DESK)).role, "scorer");
  // Refused calls changed nothing and wrote no audit entries.
  assert.equal((await h.organisers("m_cricket"))?.length, 1);
  assert.equal((await h.auditActions("assignMatchOrganiser")).length, 2);
});

test("roles: owners and coordinators keep theirs, desk is raised, and a coordinator falls back to organiser", async () => {
  assert.equal((await assignAs(OWNER, "m_cricket", OWNER)).role, "owner");
  assert.equal((await assignAs(OWNER, "m_football", COACH)).role, "coordinator");
  assert.equal((await assignAs(OWNER, "m_cricket", DESK)).role, "scorer");

  // COACH loses cricket but still organises the football match.
  const fallback = await assignSportCoordinatorHandler(
    await h.requestAs(OWNER, { sportId: "cricket", email: COACH, assign: false, platform: "desktop" }),
    firestore,
    auth,
  );
  assert.deepEqual([fallback.role, fallback.sportIds, fallback.matchIds], ["scorer", [], ["m_football"]]);
  const coach = await h.signIn(COACH);
  assert.deepEqual([coach.claims.role, coach.claims.sportIds], ["scorer", undefined]);

  // A coordinator who picks a desk worker and then drops them can't take the desk role away.
  await assignSportCoordinatorHandler(
    await h.requestAs(OWNER, { sportId: "cricket", email: COACH, assign: true, platform: "desktop" }),
    firestore,
    auth,
  );
  const dropped = await assignAs(COACH, "m_cricket", DESK, false);
  assert.deepEqual([dropped.role, dropped.matchIds], ["desk", []]);
  assert.equal((await h.signIn(DESK)).claims.role, "desk");
});

test("a never-signed-in email waits on the match and becomes an organiser on first sign-in", async () => {
  const pending = await assignAs(COACH, "m_cricket", "Later@Example.test");
  assert.deepEqual([pending.uid, pending.pending, pending.matchIds], [null, true, ["m_cricket"]]);
  await assignAs(OWNER, "m_football", LATER);
  const listed = await listMatchOrganisersHandler(await h.requestAs(COACH, { matchId: "m_cricket" }), firestore, auth);
  assert.deepEqual(listed.organisers, [{ uid: null, email: LATER, role: null, pending: true }]);
  assert.equal((await h.auditActions("assignMatchOrganiser")).length, 2);

  const created = await auth.createUser({ email: LATER, password });
  const applied = await applyPendingAssignments(firestore, auth, created);
  assert.deepEqual([applied?.role, applied?.matchIds], ["scorer", ["m_cricket", "m_football"]]);
  assert.deepEqual(await h.organisers("m_cricket"), [created.uid]);
  assert.deepEqual((await firestore.collection("matches").doc("m_cricket").get()).get("pendingOrganiserEmails"), []);
  assert.equal((await applyPendingAssignments(firestore, auth, created)), null);
  const profile = await getMyAdminProfileHandler(await h.requestAs(LATER, {}), firestore, auth);
  assert.deepEqual(profile, { role: "scorer", sportIds: [], matchIds: ["m_cricket", "m_football"], applied: false });
  const now = await listMatchOrganisersHandler(await h.requestAs(OWNER, { matchId: "m_cricket" }), firestore, auth);
  assert.deepEqual(now.organisers, [{ uid: created.uid, email: LATER, role: "scorer", pending: false }]);

  // Withdrawing an invitation before sign-in removes it.
  await assignAs(OWNER, "m_cricket", "never@example.test");
  const withdrawn = await assignAs(OWNER, "m_cricket", "never@example.test", false);
  assert.deepEqual([withdrawn.pending, withdrawn.changed], [false, true]);
  assert.deepEqual((await firestore.collection("matches").doc("m_cricket").get()).get("pendingOrganiserEmails"), []);
});

test("listMatchOrganisers is for the owner and the match's sport coordinator", async () => {
  await assignAs(OWNER, "m_cricket", HELPER);
  const helper = await h.signIn(HELPER);
  const listed = await listMatchOrganisersHandler(await h.requestAs(COACH, { matchId: "m_cricket" }), firestore, auth);
  assert.deepEqual(listed, { matchId: "m_cricket", organisers: [{ uid: helper.uid, email: HELPER, role: "scorer", pending: false }] });
  await assert.rejects(listMatchOrganisersHandler(await h.requestAs(FOOTBALL_COACH, { matchId: "m_cricket" }), firestore, auth), rejectsWith("permission-denied", "SPORT_NOT_COORDINATED"));
  await assert.rejects(listMatchOrganisersHandler(await h.requestAs(HELPER, { matchId: "m_cricket" }), firestore, auth), rejectsWith("permission-denied"));
  await assert.rejects(listMatchOrganisersHandler(await h.requestAs(DESK, { matchId: "m_cricket" }), firestore, auth), rejectsWith("permission-denied"));
  await assert.rejects(listMatchOrganisersHandler(await h.requestAs(OWNER, { matchId: "m_missing" }), firestore, auth), rejectsWith("not-found"));
});

test("an organiser updates only their matches, and removal stops them at once", async () => {
  await assignAs(OWNER, "m_cricket", HELPER);
  await assignAs(OWNER, "m_none", HELPER);
  const session = await h.signIn(HELPER);
  assert.equal((await h.publishWith(session, { matchId: "m_cricket", status: "LIVE" })).status, "LIVE");
  // A listed organiser may update a match with no sport.
  assert.equal((await h.publishWith(session, { matchId: "m_none", status: "LIVE" })).status, "LIVE");
  await assert.rejects(h.publishWith(session, { matchId: "m_cricket2", status: "LIVE" }), rejectsWith("permission-denied", "NOT_MATCH_ORGANISER"));
  await assert.rejects(h.publishWith(session, { matchId: "m_football", status: "LIVE" }), rejectsWith("permission-denied", "NOT_MATCH_ORGANISER"));

  // A coordinator picked on another sport's match may update that match too.
  await assignAs(OWNER, "m_football", COACH);
  assert.equal((await h.publishAs(COACH, { matchId: "m_football", status: "LIVE" })).status, "LIVE");

  await assignAs(COACH, "m_cricket", HELPER, false);
  await assert.rejects(
    h.publishWith(session, { matchId: "m_cricket", status: "LIVE", scoreA: "1", scoreB: "0" }),
    rejectsWith("permission-denied", "NOT_MATCH_ORGANISER"),
  );
  assert.equal((await firestore.collection("matches").doc("m_cricket").get()).get("scoreA"), "0");
});

test("removal from a match revokes the organiser's refresh token; being added doesn't", async () => {
  const before = await h.revokedAt(HELPER);
  await nextSecond();
  await assignAs(OWNER, "m_cricket", HELPER);
  await assignAs(OWNER, "m_cricket2", HELPER);
  assert.equal(await h.revokedAt(HELPER), before);
  await nextSecond();
  await assignAs(OWNER, "m_cricket2", HELPER, false);
  assert.notEqual(await h.revokedAt(HELPER), before);
});

test("getScoringDefinitions gives an organiser the sports of their matches", async () => {
  await assignAs(OWNER, "m_football", HELPER);
  await assignAs(OWNER, "m_none", HELPER);
  const mine = await getScoringDefinitionsHandler(await h.requestAs(HELPER, {}), firestore);
  assert.deepEqual(mine.sports.map((entry) => entry.id), ["football"]);
  // A coordinator also gets the sports of matches they were picked for.
  await assignAs(OWNER, "m_football", COACH);
  const coach = await getScoringDefinitionsHandler(await h.requestAs(COACH, {}), firestore);
  assert.deepEqual(coach.sports.map((entry) => entry.id), ["cricket", "football"]);
});

test("revoking an organiser's role with setAdminRole takes them off every match", async () => {
  await assignAs(OWNER, "m_cricket", HELPER);
  await assignAs(OWNER, "m_football", HELPER);
  await setAdminRoleHandler(await h.requestAs(OWNER, { email: HELPER, role: null, platform: "desktop" }), firestore, auth);
  assert.deepEqual(await h.organisers("m_cricket"), []);
  assert.deepEqual(await h.organisers("m_football"), []);
  const entry = (await h.auditActions("setAdminRole")).find((item) => item.after.role === null);
  assert.deepEqual(entry?.before.matchIds, ["m_cricket", "m_football"]);
});
