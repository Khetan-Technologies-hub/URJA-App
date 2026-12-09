import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getAuth, type Auth } from "firebase-admin/auth";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { bootstrapOwner, setAdminRoleHandler } from "../src/admin.js";
import { upsertSportHandler } from "../src/catalog.js";
import { publishMatchUpdateHandler, toHandlerRequest } from "../src/matches.js";
import { toAdminRequest, type AdminRequest } from "../src/roles.js";
import {
  applyPendingScorer,
  assignSportScorerHandler,
  getMyAdminProfileHandler,
  getScoringDefinitionsHandler,
  listScorersHandler,
  pendingId,
} from "../src/scorers.js";
import { parseScoring, renderScore } from "../src/scoring.js";
import { STARTER_PRESETS } from "../src/scoringPresets.js";

const projectId = "demo-urja-functions";
const password = "test-password";
const OWNER = "owner@example.test";
const ORGANISER = "organiser@example.test";
const SCORER = "scorer@example.test";
const LATER = "later@example.test";

let app: App;
let firestore: Firestore;
let auth: Auth;
let authHost: string;

type SignedIn = { uid: string; claims: Record<string, unknown> };

async function signIn(email: string): Promise<SignedIn> {
  const response = await fetch(
    `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key`,
    { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ email, password, returnSecureToken: true }) },
  );
  const body = (await response.json()) as { idToken?: string; localId?: string };
  assert.ok(response.ok && body.idToken && body.localId);
  const claims = JSON.parse(Buffer.from(body.idToken.split(".")[1], "base64url").toString("utf8")) as Record<string, unknown>;
  return { uid: body.localId, claims };
}

/** Signs in and returns the refresh token, to check whether a change revoked it. */
async function refreshTokenFor(email: string): Promise<string> {
  const response = await fetch(
    `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key`,
    { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ email, password, returnSecureToken: true }) },
  );
  const body = (await response.json()) as { refreshToken?: string };
  assert.ok(response.ok && body.refreshToken);
  return body.refreshToken;
}

/** Exchanges a refresh token for a new ID token's claims, or null when the refresh fails. */
async function refresh(refreshToken: string): Promise<Record<string, unknown> | null> {
  const response = await fetch(`http://${authHost}/securetoken.googleapis.com/v1/token?key=fake-api-key`, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "refresh_token", refresh_token: refreshToken }).toString(),
  });
  if (!response.ok) return null;
  const body = (await response.json()) as { id_token: string };
  return JSON.parse(Buffer.from(body.id_token.split(".")[1], "base64url").toString("utf8")) as Record<string, unknown>;
}

/** Revocation has one-second resolution, so wait past it before a change that might revoke. */
const nextSecond = () => new Promise((resolve) => setTimeout(resolve, 1100));

/**
 * When the account's refresh tokens were last revoked. The Auth emulator records revocations here
 * but still accepts the old refresh token, so tests check this instead of a refused refresh.
 */
async function revokedAt(email: string): Promise<string | undefined> {
  return (await auth.getUserByEmail(email)).tokensValidAfterTime;
}

async function requestAs(email: string, data: unknown): Promise<AdminRequest<unknown>> {
  const session = await signIn(email);
  return toAdminRequest(data, { uid: session.uid, token: session.claims });
}

/** A `publishMatchUpdate` request built from a fresh token, as the deployed callable does. */
async function publishAs(email: string, data: unknown) {
  const { uid, claims } = await signIn(email);
  return publishMatchUpdateHandler(
    toHandlerRequest(data, { uid, organizerClaim: claims.organizer, roleClaim: claims.role, sportIdsClaim: claims.sportIds }),
    firestore,
  );
}

function rejectsWith(code: string, reason?: string) {
  return (error: unknown) => {
    assert.ok(error instanceof HttpsError, `expected HttpsError, got ${String(error)}`);
    assert.equal(error.code, code);
    if (reason) assert.equal((error.details as { reason?: string } | undefined)?.reason, reason);
    return true;
  };
}

function sport(id: string, extra: Record<string, unknown> = {}) {
  return { id, platform: "desktop", name: id, category: "MODERN", eraLink: "UDAAN", iconKey: id, ...extra };
}

function assign(sportId: string, email: string, yes = true) {
  return { sportId, email, assign: yes, platform: "android" };
}

function match(id: string, sportId: string | null, status = "UPCOMING") {
  return firestore.collection("matches").doc(id).set({
    sport: "Cricket", stage: "Final", dayNumber: 1, dayLabel: "Day 1", startTimeLabel: "10:00 AM IST",
    countdownLabel: "", clockOrDetail: "", venueId: "v_x", venueName: "Ground", teamA: "A", teamAShort: "A",
    teamB: "B", teamBShort: "B", scoreA: "0", scoreB: "0", status, isStreamed: false, streamChannel: "",
    streamViewers: 0, bonusQuestions: [], ...(sportId ? { sportId } : {}),
  });
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore and Auth emulators.");
  }
  authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
  app = initializeApp({ projectId }, "scorers-tests");
  firestore = getFirestore(app);
  auth = getAuth(app);
});

beforeEach(async () => {
  for (const name of ["sports", "matches", "liveMatchFeed", "adminUsers", "adminAuditLog", "pendingScorers"]) {
    const existing = await firestore.collection(name).get();
    await Promise.all(existing.docs.map((document) => document.ref.delete()));
  }
  assert.ok((await fetch(`http://${authHost}/emulator/v1/projects/${projectId}/accounts`, { method: "DELETE" })).ok);
  for (const email of [OWNER, ORGANISER, SCORER]) await auth.createUser({ email, password });
  await bootstrapOwner(firestore, auth, { email: OWNER, isSample: true });
  await setAdminRoleHandler(await requestAs(OWNER, { email: ORGANISER, role: "organiser", platform: "desktop" }), firestore, auth);
  await upsertSportHandler(await requestAs(OWNER, sport("cricket", { scoring: STARTER_PRESETS.cricket })), firestore);
  await upsertSportHandler(await requestAs(OWNER, sport("football")), firestore);
});

after(async () => {
  await deleteApp(app);
});

// ---- Scoring definitions ----

test("every starter preset is valid and renders within 32 characters", () => {
  for (const [id, preset] of Object.entries(STARTER_PRESETS)) {
    assert.deepEqual(parseScoring(preset), preset, id);
  }
  assert.equal(renderScore(STARTER_PRESETS.cricket.scoreTemplate, { runs: 164, wickets: 4, balls: 110 }), "164/4 (18.2)");
});

test("upsertSport stores a scoring definition and returns it unchanged", async () => {
  const stored = (await firestore.collection("sports").doc("cricket").get()).data();
  assert.deepEqual(stored?.scoring, STARTER_PRESETS.cricket);
  const football = (await firestore.collection("sports").doc("football").get()).data();
  assert.equal(football?.scoring, null);
});

test("each invalid scoring definition is refused with its own reason", async () => {
  const base = STARTER_PRESETS.cricket;
  const cases: Array<[string, unknown]> = [
    ["SCORING_INVALID", { ...base, extra: 1 }],
    ["COUNTER_COUNT", { ...base, counters: [] }],
    ["DUPLICATE_COUNTER", { ...base, counters: [...base.counters, { key: "runs", label: "Again", display: "NUMBER", main: false }] }],
    ["MAIN_COUNTER", { ...base, counters: base.counters.map((counter) => ({ ...counter, main: false })) }],
    ["BUTTON_COUNT", { ...base, buttons: [] }],
    ["BUTTON_COUNT", { ...base, buttons: Array.from({ length: 13 }, (_, index) => ({ id: `b${index}`, label: "+1", effects: [{ counter: "runs", delta: 1 }] })) }],
    ["DUPLICATE_BUTTON", { ...base, buttons: [base.buttons[0], base.buttons[0]] }],
    ["DUPLICATE_SHORTCUT", { ...base, buttons: [base.buttons[0], { ...base.buttons[1], shortcut: base.buttons[0].shortcut }] }],
    ["UNKNOWN_COUNTER", { ...base, buttons: [{ id: "x", label: "X", effects: [{ counter: "extras", delta: 1 }] }] }],
    ["TEMPLATE_UNKNOWN_COUNTER", { ...base, scoreTemplate: "{runs}/{extras}" }],
    ["TEMPLATE_TOO_LONG", { ...base, scoreTemplate: "{runs} runs for {wickets} wickets in {balls:overs} overs" }],
  ];
  for (const [reason, scoring] of cases) {
    await assert.rejects(
      upsertSportHandler(await requestAs(ORGANISER, { id: "cricket", platform: "desktop", scoring }), firestore),
      rejectsWith("invalid-argument", reason),
      reason,
    );
  }
  assert.deepEqual((await firestore.collection("sports").doc("cricket").get()).data()?.scoring, STARTER_PRESETS.cricket);
});

test("scoring can't change while a match of that sport is LIVE", async () => {
  await match("m_live", "cricket", "LIVE");
  await assert.rejects(
    upsertSportHandler(await requestAs(ORGANISER, { id: "cricket", platform: "desktop", scoring: STARTER_PRESETS.basketball }), firestore),
    rejectsWith("failed-precondition", "SPORT_LIVE"),
  );
  // Other fields still change, and so does another sport's scoring.
  const renamed = await upsertSportHandler(await requestAs(ORGANISER, { id: "cricket", platform: "desktop", name: "Cricket T20" }), firestore);
  assert.equal(renamed.changed, true);
  await upsertSportHandler(await requestAs(ORGANISER, { id: "football", platform: "desktop", scoring: STARTER_PRESETS.football }), firestore);
});

// ---- Scorer assignment ----

test("assigning and removing sports updates the record, claims and audit log", async () => {
  const added = await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", SCORER)), firestore, auth);
  assert.deepEqual([added.role, added.sportIds, added.pending, added.changed], ["scorer", ["cricket"], false, true]);
  await assignSportScorerHandler(await requestAs(OWNER, assign("football", SCORER)), firestore, auth);

  const scorer = await signIn(SCORER);
  assert.equal(scorer.claims.role, "scorer");
  assert.equal(scorer.claims.organizer, true);
  assert.deepEqual(scorer.claims.sportIds, ["cricket", "football"]);
  const record = (await firestore.collection("adminUsers").doc(scorer.uid).get()).data();
  assert.deepEqual([record?.role, record?.sportIds, record?.active], ["scorer", ["cricket", "football"], true]);

  await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", SCORER, false)), firestore, auth);
  const last = await assignSportScorerHandler(await requestAs(OWNER, assign("football", SCORER, false)), firestore, auth);
  assert.deepEqual([last.role, last.sportIds], [null, []]);
  const after = await signIn(SCORER);
  assert.equal(after.claims.role, undefined);
  assert.equal(after.claims.sportIds, undefined);
  assert.equal(after.claims.organizer, undefined);

  const entries = (await firestore.collection("adminAuditLog").where("action", "==", "assignSportScorer").get()).docs;
  assert.equal(entries.length, 4);
});

test("assigning a sport never lowers a higher role, and repeating it changes nothing", async () => {
  const result = await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", ORGANISER)), firestore, auth);
  assert.equal(result.role, "organiser");
  const again = await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", ORGANISER)), firestore, auth);
  assert.equal(again.changed, false);
  assert.equal((await signIn(ORGANISER)).claims.role, "organiser");
});

test("only an owner can assign, and the sport must exist", async () => {
  await assert.rejects(assignSportScorerHandler(await requestAs(ORGANISER, assign("cricket", SCORER)), firestore, auth), rejectsWith("permission-denied"));
  await assert.rejects(assignSportScorerHandler({ data: assign("cricket", SCORER), auth: null }, firestore, auth), rejectsWith("unauthenticated"));
  await assert.rejects(assignSportScorerHandler(await requestAs(OWNER, assign("tennis", SCORER)), firestore, auth), rejectsWith("invalid-argument"));
  await assert.rejects(assignSportScorerHandler(await requestAs(OWNER, { ...assign("cricket", SCORER), assign: "yes" }), firestore, auth), rejectsWith("invalid-argument"));
});

test("a never-signed-in email gets a pending assignment that applies on first sign-in", async () => {
  const pending = await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", "Later@Example.test")), firestore, auth);
  assert.deepEqual([pending.uid, pending.pending, pending.sportIds], [null, true, ["cricket"]]);
  assert.ok((await firestore.collection("pendingScorers").doc(pendingId(LATER)).get()).exists);

  const listed = await listScorersHandler(await requestAs(ORGANISER, {}), firestore);
  assert.deepEqual(listed.scorers.map((entry) => [entry.email, entry.pending]), [[LATER, true]]);

  // First sign-in: the auth trigger runs applyPendingScorer for the new account.
  const created = await auth.createUser({ email: LATER, password });
  const applied = await applyPendingScorer(firestore, auth, created);
  assert.deepEqual([applied?.role, applied?.sportIds], ["scorer", ["cricket"]]);
  assert.equal((await firestore.collection("pendingScorers").doc(pendingId(LATER)).get()).exists, false);
  assert.deepEqual((await signIn(LATER)).claims.sportIds, ["cricket"]);
  const now = await listScorersHandler(await requestAs(OWNER, {}), firestore);
  assert.deepEqual(now.scorers.map((entry) => [entry.email, entry.pending, entry.role]), [[LATER, false, "scorer"]]);
});

test("getMyAdminProfile also applies a pending assignment", async () => {
  await auth.createUser({ email: LATER, password });
  // Created before the assignment: a pending one is written only for unknown emails, so add it directly.
  await firestore.collection("pendingScorers").doc(pendingId(LATER)).set({ email: LATER, sportIds: ["football"] });
  const profile = await getMyAdminProfileHandler(await requestAs(LATER, {}), firestore, auth);
  assert.deepEqual(profile, { role: "scorer", sportIds: ["football"], applied: true });
  const second = await getMyAdminProfileHandler(await requestAs(LATER, {}), firestore, auth);
  assert.equal(second.applied, false);
  await assert.rejects(getMyAdminProfileHandler({ data: {}, auth: null }, firestore, auth), rejectsWith("unauthenticated"));
});

test("listScorers is for owners and organisers only", async () => {
  await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", SCORER)), firestore, auth);
  await assert.rejects(listScorersHandler(await requestAs(SCORER, {}), firestore), rejectsWith("permission-denied"));
  const { scorers } = await listScorersHandler(await requestAs(OWNER, {}), firestore);
  assert.equal(scorers.length, 1);
  assert.deepEqual(scorers[0].sportIds, ["cricket"]);
  assert.ok(scorers[0].assignedAt);
});

test("gaining a sport keeps the scorer signed in; losing one revokes their refresh token", async () => {
  const token = await refreshTokenFor(SCORER);
  const before = await revokedAt(SCORER);
  await nextSecond();
  await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", SCORER)), firestore, auth);
  await assignSportScorerHandler(await requestAs(OWNER, assign("football", SCORER)), firestore, auth);
  assert.equal(await revokedAt(SCORER), before, "a grant must not revoke refresh tokens");
  // The same session picks up the new claims with an ordinary token refresh.
  const refreshed = await refresh(token);
  assert.ok(refreshed);
  assert.deepEqual([refreshed.role, refreshed.sportIds], ["scorer", ["cricket", "football"]]);

  await nextSecond();
  await assignSportScorerHandler(await requestAs(OWNER, assign("football", SCORER, false)), firestore, auth);
  assert.notEqual(await revokedAt(SCORER), before, "removing a sport must revoke refresh tokens");
  assert.deepEqual((await signIn(SCORER)).claims.sportIds, ["cricket"]);
});

test("applying a pending assignment at first sign-in doesn't sign the new scorer out", async () => {
  await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", LATER)), firestore, auth);
  const created = await auth.createUser({ email: LATER, password });
  const token = await refreshTokenFor(LATER);
  const before = await revokedAt(LATER);
  await nextSecond();
  assert.ok(await applyPendingScorer(firestore, auth, created));
  assert.equal(await revokedAt(LATER), before, "applying a pending grant must not revoke refresh tokens");
  const refreshed = await refresh(token);
  assert.ok(refreshed);
  assert.deepEqual(refreshed.sportIds, ["cricket"]);
});

test("a change to an existing account folds in and deletes its pending record", async () => {
  // The account exists but its pending record was never applied (e.g. the trigger didn't run).
  await auth.createUser({ email: LATER, password });
  await firestore.collection("pendingScorers").doc(pendingId(LATER)).set({ email: LATER, sportIds: ["cricket"] });

  // Removing the pending sport removes it for good.
  const removed = await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", LATER, false)), firestore, auth);
  assert.deepEqual([removed.role, removed.sportIds], [null, []]);
  assert.equal((await firestore.collection("pendingScorers").doc(pendingId(LATER)).get()).exists, false);
  const profile = await getMyAdminProfileHandler(await requestAs(LATER, {}), firestore, auth);
  assert.deepEqual(profile, { role: null, sportIds: [], applied: false });

  // Assigning another sport keeps the pending one too, and lists the email once.
  await firestore.collection("pendingScorers").doc(pendingId(LATER)).set({ email: LATER, sportIds: ["cricket"] });
  const added = await assignSportScorerHandler(await requestAs(OWNER, assign("football", LATER)), firestore, auth);
  assert.deepEqual([added.role, added.sportIds], ["scorer", ["cricket", "football"]]);
  assert.equal((await firestore.collection("pendingScorers").doc(pendingId(LATER)).get()).exists, false);
  const { scorers } = await listScorersHandler(await requestAs(OWNER, {}), firestore);
  assert.deepEqual(scorers.map((entry) => [entry.email, entry.pending]), [[LATER, false]]);
});

test("re-granting a scorer clears the earlier revoke fields", async () => {
  await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", SCORER)), firestore, auth);
  await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", SCORER, false)), firestore, auth);
  const uid = (await auth.getUserByEmail(SCORER)).uid;
  const revoked = (await firestore.collection("adminUsers").doc(uid).get()).data();
  assert.ok(revoked?.revokedBy && revoked.revokedAt);
  await assignSportScorerHandler(await requestAs(OWNER, assign("football", SCORER)), firestore, auth);
  const regranted = (await firestore.collection("adminUsers").doc(uid).get()).data();
  assert.deepEqual([regranted?.role, regranted?.active], ["scorer", true]);
  assert.equal(regranted?.revokedBy, undefined);
  assert.equal(regranted?.revokedAt, undefined);
});

// ---- publishMatchUpdate ----

test("a scorer updates only matches of an assigned sport", async () => {
  await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", SCORER)), firestore, auth);
  await match("m_cricket", "cricket");
  await match("m_football", "football");
  await match("m_none", null);

  assert.deepEqual(await publishAs(SCORER, { matchId: "m_cricket", status: "LIVE" }), { matchId: "m_cricket", status: "LIVE" });
  await assert.rejects(publishAs(SCORER, { matchId: "m_football", status: "LIVE" }), rejectsWith("permission-denied", "SPORT_NOT_ASSIGNED"));
  await assert.rejects(publishAs(SCORER, { matchId: "m_none", status: "LIVE" }), rejectsWith("permission-denied", "NO_SPORT"));
  assert.equal((await firestore.collection("matches").doc("m_football").get()).get("status"), "UPCOMING");
  assert.equal((await firestore.collection("matches").doc("m_none").get()).get("status"), "UPCOMING");
  assert.equal((await firestore.collection("liveMatchFeed").doc("m_football").get()).exists, false);
});

test("owners and organisers still update any match", async () => {
  await match("m_football", "football");
  await match("m_none", null);
  assert.equal((await publishAs(ORGANISER, { matchId: "m_football", status: "LIVE" })).status, "LIVE");
  assert.equal((await publishAs(OWNER, { matchId: "m_none", status: "LIVE" })).status, "LIVE");
});

test("getScoringDefinitions gives scorers only their sports", async () => {
  await assignSportScorerHandler(await requestAs(OWNER, assign("cricket", SCORER)), firestore, auth);
  const mine = await getScoringDefinitionsHandler(await requestAs(SCORER, {}), firestore);
  assert.deepEqual(mine.sports.map((entry) => entry.id), ["cricket"]);
  assert.deepEqual(mine.sports[0].scoring, STARTER_PRESETS.cricket);
  const all = await getScoringDefinitionsHandler(await requestAs(ORGANISER, {}), firestore);
  assert.deepEqual(all.sports.map((entry) => [entry.id, entry.scoring === null]), [["cricket", false], ["football", true]]);
  await auth.createUser({ email: LATER, password });
  await assert.rejects(getScoringDefinitionsHandler(await requestAs(LATER, {}), firestore), rejectsWith("permission-denied"));
});
