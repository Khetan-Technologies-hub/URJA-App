import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { after, before, beforeEach, test } from "node:test";
import { fileURLToPath } from "node:url";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, Timestamp, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import {
  claimVenueCheckInHandler,
  distanceMeters,
  getVenueCheckInHandler,
  istDayStartMillis,
  startVenueCheckInHandler,
} from "../src/checkins.js";
import { listMatchesHandler } from "../src/matches.js";

const projectId = "demo-urja-functions";
const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const UID = "athlete-1";
const SITE = { lat: 30.3398, lng: 76.3869 };
/** Roughly 1.1 km north of the site. */
const FAR = { lat: 30.3498, lng: 76.3869 };
/** 20 Feb 2027, 12:00 IST. */
const T0 = Date.UTC(2027, 1, 20, 6, 30);

let app: App;
let firestore: Firestore;
let idToken: string;
let tokenUid: string;

type Handler = typeof startVenueCheckInHandler;

const auth = (uid = UID) => ({ uid });

function fix(at: number, overrides: Record<string, unknown> = {}, point = SITE) {
  return { ...point, accuracyMeters: 15, takenAtMillis: at, isMock: false, ...overrides };
}

function call(handler: Handler, at: number, data: unknown, uid: string | null = UID) {
  return handler({ data, auth: uid ? auth(uid) : null }, firestore, () => at);
}

function start(at: number, matchId = "m_live", point = SITE, uid = UID) {
  return call(startVenueCheckInHandler, at, { matchId, fix: fix(at, {}, point) }, uid);
}

function claim(at: number, matchId = "m_live", point = SITE, uid = UID) {
  return call(claimVenueCheckInHandler, at, { matchId, fix: fix(at, {}, point) }, uid);
}

function getState(at: number, matchId = "m_live", uid = UID) {
  return call(getVenueCheckInHandler, at, { matchId }, uid);
}

function rejectsWith(promise: Promise<unknown>, code: string, reason?: string) {
  return assert.rejects(promise, (error: unknown) => {
    assert.ok(error instanceof HttpsError, `expected HttpsError, got ${String(error)}`);
    assert.equal(error.code, code);
    if (reason) assert.equal((error.details as { reason?: string } | undefined)?.reason, reason);
    return true;
  });
}

async function seedMatch(id: string, fields: Record<string, unknown> = {}) {
  await firestore
    .collection("matches")
    .doc(id)
    .set({ sport: "Cricket", status: "LIVE", sportId: "cricket", ...fields });
}

async function seedSite(sportId = "cricket", fields: Record<string, unknown> = {}) {
  await firestore
    .collection("checkInSites")
    .doc(sportId)
    .set({ ...SITE, radiusMeters: 200, minStayMinutes: 30, updatedAt: Timestamp.now(), ...fields });
}

function recordRef(matchId = "m_live", uid = UID) {
  return firestore.collection("checkIns").doc(uid).collection("matches").doc(matchId);
}

function ledger(uid = UID) {
  return firestore.collection("pointLedgers").doc(uid).collection("transactions");
}

/** The account must always equal the ledger's sum (#101): check-ins credit through applyCredit. */
async function assertAccountMatchesLedger(expected: number, uid = UID) {
  const entries = await ledger(uid).get();
  const sum = entries.docs.reduce((total, doc) => total + Number(doc.get("pointsDelta")), 0);
  const account = (await firestore.collection("pointsAccounts").doc(uid).get()).data();
  assert.equal(sum, expected);
  assert.equal(account?.availablePoints, expected);
  // Check-ins are wallet points only, never leaderboard points.
  assert.equal(account?.totalPoints, 0);
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore emulator.");
  }
  const authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST ?? "127.0.0.1:9099";
  const response = await fetch(
    `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake-api-key`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        email: "checkins-tests@example.test",
        password: "test-password",
        returnSecureToken: true,
      }),
    },
  );
  const body = (await response.json()) as { idToken?: unknown; localId?: unknown };
  if (!response.ok || typeof body.idToken !== "string" || typeof body.localId !== "string") {
    throw new Error("Could not create an authenticated emulator test user.");
  }
  idToken = body.idToken;
  tokenUid = body.localId;
  app = initializeApp({ projectId }, "checkins-tests");
  firestore = getFirestore(app);
});

beforeEach(async () => {
  for (const name of ["matches", "checkInSites", "checkIns", "pointLedgers", "pointsAccounts"]) {
    await firestore.recursiveDelete(firestore.collection(name));
  }
  await seedMatch("m_live");
  await seedSite();
});

after(async () => {
  await deleteApp(app);
});

test("all three callables require sign-in and ignore a uid in the request", async () => {
  for (const handler of [getVenueCheckInHandler, startVenueCheckInHandler, claimVenueCheckInHandler]) {
    await rejectsWith(
      call(handler, T0, { matchId: "m_live", fix: fix(T0), uid: UID }, null),
      "unauthenticated",
    );
  }

  await call(startVenueCheckInHandler, T0, { matchId: "m_live", fix: fix(T0), uid: "someone-else" });
  assert.ok((await recordRef("m_live", UID).get()).exists);
  assert.equal((await recordRef("m_live", "someone-else").get()).exists, false);
});

test("getVenueCheckIn is NOT_OPEN unless a live match has a sport with valid settings", async () => {
  await seedMatch("m_upcoming", { status: "UPCOMING" });
  await seedMatch("m_completed", { status: "COMPLETED" });
  await firestore.collection("matches").doc("m_no_sport").set({ sport: "Chess", status: "LIVE" });
  await seedMatch("m_unconfigured", { sportId: "chess" });
  await seedMatch("m_bad_sport_id", { sportId: "Not Valid!" });

  for (const matchId of ["m_unknown", "m_upcoming", "m_completed", "m_no_sport", "m_unconfigured", "m_bad_sport_id"]) {
    assert.deepEqual(await getState(T0, matchId), { state: "NOT_OPEN" }, matchId);
  }

  const invalidSettings: Record<string, unknown>[] = [
    { lat: 91 },
    { lng: -181 },
    { radiusMeters: 24 },
    { radiusMeters: 2001 },
    { radiusMeters: 100.5 },
    { minStayMinutes: -1 },
    { minStayMinutes: 481 },
    { minStayMinutes: "30" },
  ];
  for (const fields of invalidSettings) {
    await seedSite("cricket", fields);
    assert.deepEqual(await getState(T0), { state: "NOT_OPEN" }, JSON.stringify(fields));
  }
  await firestore.collection("checkInSites").doc("cricket").set({ lat: SITE.lat, lng: SITE.lng });
  assert.deepEqual(await getState(T0), { state: "NOT_OPEN" }, "missing fields");

  await seedSite();
  assert.deepEqual(await getState(T0), { state: "AVAILABLE", minStayMinutes: 30, radiusMeters: 200 });
});

test("start inside the radius creates one PENDING record and a repeat start keeps the timer", async () => {
  const first = await start(T0);
  assert.deepEqual(first, {
    state: "PENDING",
    minStayMinutes: 30,
    radiusMeters: 200,
    startedAtMillis: T0,
    claimableAtMillis: T0 + 30 * MINUTE,
    pointsAwarded: 0,
  });
  const stored = (await recordRef().get()).data();
  assert.equal(stored?.status, "PENDING");
  assert.equal(stored?.sportId, "cricket");
  assert.equal(stored?.minStayMinutes, 30);
  assert.equal(stored?.startDistanceMeters, 0);
  assert.equal((stored?.startedAt as Timestamp).toMillis(), T0);
  assert.equal((stored?.claimableAt as Timestamp).toMillis(), T0 + 30 * MINUTE);

  // A changed stay setting affects new starts only.
  await seedSite("cricket", { minStayMinutes: 60 });
  const repeat = await start(T0 + 10 * MINUTE);
  assert.equal(repeat.startedAtMillis, T0);
  assert.equal(repeat.claimableAtMillis, T0 + 30 * MINUTE);
  assert.equal(repeat.minStayMinutes, 30);
  assert.deepEqual(await getState(T0 + 10 * MINUTE), { ...first, minStayMinutes: 30 });
});

test("start outside the radius reports the distance and writes nothing", async () => {
  await assert.rejects(start(T0, "m_live", FAR), (error: unknown) => {
    assert.ok(error instanceof HttpsError);
    assert.equal(error.code, "failed-precondition");
    const details = error.details as { reason: string; distanceMeters: number; radiusMeters: number };
    assert.equal(details.reason, "OUTSIDE_RADIUS");
    assert.equal(details.radiusMeters, 200);
    assert.equal(details.distanceMeters, Math.round(distanceMeters(FAR, SITE)));
    assert.ok(details.distanceMeters > 1000 && details.distanceMeters < 1200);
    return true;
  });
  assert.equal((await recordRef().get()).exists, false);
});

test("start needs a live, configured match", async () => {
  await seedMatch("m_upcoming", { status: "UPCOMING" });
  await rejectsWith(start(T0, "m_upcoming"), "failed-precondition", "NOT_LIVE");
  await rejectsWith(start(T0, "m_unknown"), "failed-precondition", "NOT_OPEN");
  await seedMatch("m_unconfigured", { sportId: "chess" });
  await rejectsWith(start(T0, "m_unconfigured"), "failed-precondition", "NOT_OPEN");
  await rejectsWith(
    call(startVenueCheckInHandler, T0, { matchId: "../bad", fix: fix(T0) }),
    "invalid-argument",
  );
});

test("every fix rejection applies to both start and claim", async () => {
  const badFixes: [string, Record<string, unknown> | null][] = [
    ["INACCURATE_FIX", { accuracyMeters: 101 }],
    ["STALE_FIX", { takenAtMillis: T0 - 2 * MINUTE - 1 }],
    ["STALE_FIX", { takenAtMillis: T0 + 2 * MINUTE + 1 }],
    ["MOCK_LOCATION", { isMock: true }],
    ["INVALID_FIX", { lat: 90.5 }],
    ["INVALID_FIX", { lng: -180.5 }],
    ["INVALID_FIX", { lat: "30.3" }],
    ["INVALID_FIX", { isMock: "no" }],
    ["INVALID_FIX", { accuracyMeters: -1 }],
    ["INVALID_FIX", null],
  ];
  // A claimable record, so only the fix can fail the claim.
  await seedSite("cricket", { minStayMinutes: 0 });
  await start(T0);

  for (const handler of [startVenueCheckInHandler, claimVenueCheckInHandler]) {
    for (const [reason, overrides] of badFixes) {
      const badFix = overrides === null ? null : fix(T0, overrides);
      await rejectsWith(
        call(handler, T0, { matchId: "m_live", fix: badFix }),
        "invalid-argument",
        reason,
      );
    }
  }
  // Exactly at the limits is accepted.
  await start(T0, "m_live");
  assert.equal(
    (
      await call(claimVenueCheckInHandler, T0, {
        matchId: "m_live",
        fix: fix(T0, { accuracyMeters: 100, takenAtMillis: T0 - 2 * MINUTE }),
      })
    ).state,
    "VERIFIED",
  );
});

test("claim timing: NO_START, TOO_EARLY and WINDOW_EXPIRED", async () => {
  await rejectsWith(claim(T0), "failed-precondition", "NO_START");

  await start(T0);
  await rejectsWith(claim(T0 + 30 * MINUTE - 1), "failed-precondition", "TOO_EARLY");
  await rejectsWith(claim(T0 + 6 * HOUR + 1), "failed-precondition", "WINDOW_EXPIRED");
  assert.equal((await getState(T0 + 6 * HOUR + 1)).state, "EXPIRED");
  assert.equal((await getState(T0 + 6 * HOUR)).state, "PENDING");
  assert.equal((await recordRef().get()).get("status"), "PENDING");
  assert.equal((await ledger().get()).size, 0);
});

test("a claim after the stay verifies once and writes one +150 ledger entry", async () => {
  await start(T0);
  const claimAt = T0 + 30 * MINUTE;
  const result = await claim(claimAt);
  assert.deepEqual(result, {
    state: "VERIFIED",
    minStayMinutes: 30,
    radiusMeters: 200,
    startedAtMillis: T0,
    claimableAtMillis: T0 + 30 * MINUTE,
    pointsAwarded: 150,
  });

  const stored = (await recordRef().get()).data();
  assert.equal(stored?.status, "VERIFIED");
  assert.equal(stored?.pointsAwarded, 150);
  assert.equal(stored?.claimDistanceMeters, 0);
  assert.equal((stored?.verifiedAt as Timestamp).toMillis(), claimAt);

  const entries = await ledger().get();
  assert.deepEqual(entries.docs.map((doc) => doc.id), ["checkin_m_live"]);
  const entry = entries.docs[0].data();
  assert.equal(entry.source, "ATTENDANCE");
  assert.equal(entry.pointsDelta, 150);
  assert.equal(entry.matchId, "m_live");
  assert.equal(entry.title, "Venue check-in · Cricket");
  assert.equal((entry.createdAt as Timestamp).toMillis(), claimAt);

  await rejectsWith(claim(claimAt + MINUTE), "failed-precondition", "ALREADY_VERIFIED");
  await rejectsWith(start(claimAt + MINUTE), "failed-precondition", "ALREADY_VERIFIED");
  assert.equal((await ledger().get()).size, 1);
  await assertAccountMatchesLedger(150);
  assert.equal((await getState(claimAt + MINUTE)).state, "VERIFIED");
});

test("concurrent claims award the points once", async () => {
  await start(T0);
  const results = await Promise.allSettled([claim(T0 + HOUR), claim(T0 + HOUR)]);
  assert.equal(results.filter((result) => result.status === "fulfilled").length, 1);
  assert.equal((await ledger().get()).size, 1);
  await assertAccountMatchesLedger(150);
});

test("a claim outside the radius is rejected and leaves the check-in open", async () => {
  await start(T0);
  await rejectsWith(claim(T0 + HOUR, "m_live", FAR), "failed-precondition", "OUTSIDE_RADIUS");
  assert.equal((await recordRef().get()).get("status"), "PENDING");
  assert.equal((await ledger().get()).size, 0);

  assert.equal((await claim(T0 + HOUR + MINUTE)).state, "VERIFIED");
});

test("a claim succeeds after the match has completed, within the window", async () => {
  await start(T0);
  await firestore.collection("matches").doc("m_live").update({ status: "COMPLETED" });
  assert.equal((await getState(T0 + HOUR)).state, "PENDING");
  assert.equal((await claim(T0 + 5 * HOUR)).state, "VERIFIED");
});

test("a zero-minute stay can be claimed straight after the start", async () => {
  await seedSite("cricket", { minStayMinutes: 0 });
  const started = await start(T0);
  assert.equal(started.claimableAtMillis, T0);
  assert.equal((await claim(T0)).state, "VERIFIED");
});

test("the sixth verified claim on one IST day is refused and allowed the next IST day", async () => {
  await seedSite("cricket", { minStayMinutes: 0 });
  // 20 Feb 2027, 23:00 IST. The IST day ends at 18:30 UTC.
  const lateEvening = Date.UTC(2027, 1, 20, 17, 30);
  assert.equal(istDayStartMillis(lateEvening), Date.UTC(2027, 1, 19, 18, 30));

  for (let i = 1; i <= 6; i += 1) await seedMatch(`m_day_${i}`);
  for (let i = 1; i <= 5; i += 1) {
    const at = lateEvening + i * MINUTE;
    await start(at, `m_day_${i}`);
    assert.equal((await claim(at, `m_day_${i}`)).state, "VERIFIED");
  }

  await start(lateEvening + 10 * MINUTE, "m_day_6");
  await rejectsWith(
    claim(lateEvening + 10 * MINUTE, "m_day_6"),
    "resource-exhausted",
    "DAILY_LIMIT",
  );
  assert.equal((await recordRef("m_day_6").get()).get("status"), "PENDING");

  // 00:05 IST on 21 Feb is a new IST day (still 18:35 UTC on 20 Feb).
  const nextIstDay = Date.UTC(2027, 1, 20, 18, 35);
  assert.equal((await claim(nextIstDay, "m_day_6")).state, "VERIFIED");
  assert.equal((await ledger().get()).size, 6);
  await assertAccountMatchesLedger(900);
});

test("getMatches validates sportId but never returns it", async () => {
  await firestore.recursiveDelete(firestore.collection("matches"));
  const fixture = {
    sport: "Hockey",
    stage: "Semi-final",
    dayNumber: 1,
    dayLabel: "Day 1",
    startTimeLabel: "10:00 AM",
    countdownLabel: "Soon",
    clockOrDetail: "",
    venueId: "v_track",
    venueName: "Turf",
    teamA: "A",
    teamAShort: "A",
    teamB: "B",
    teamBShort: "B",
    scoreA: "0",
    scoreB: "0",
    status: "UPCOMING",
    isStreamed: false,
    streamChannel: "",
    streamViewers: 0,
    bonusQuestions: [],
  };
  await firestore.collection("matches").doc("with_sport").set({ ...fixture, sportId: "hockey" });
  await firestore.collection("matches").doc("without_sport").set(fixture);
  await firestore.collection("matches").doc("zz_null_sport").set({ ...fixture, sportId: null });
  const listed = await listMatchesHandler({ data: {}, auth: { uid: UID, isOrganizer: false } }, firestore);
  assert.deepEqual(listed.matches.map((match) => match.id), ["with_sport", "without_sport", "zz_null_sport"]);
  for (const match of listed.matches) assert.equal("sportId" in match, false);

  await firestore.collection("matches").doc("with_sport").update({ sportId: "Hockey Men" });
  await rejectsWith(
    listMatchesHandler({ data: {}, auth: { uid: UID, isOrganizer: false } }, firestore),
    "data-loss",
  );
});

test("Firestore rules: owners read their own check-ins and ledger, clients write none", async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  assert.ok(host);
  const base = `http://${host}/v1/projects/${projectId}/databases/(default)/documents`;
  const authorized = { Authorization: `Bearer ${idToken}` };
  const patch = (url: string) =>
    fetch(url, {
      method: "PATCH",
      headers: { ...authorized, "Content-Type": "application/json" },
      body: JSON.stringify({ fields: { status: { stringValue: "VERIFIED" } } }),
    });

  for (const uid of [tokenUid, "another-user"]) {
    await recordRef("m_live", uid).set({ status: "PENDING" });
    await ledger(uid).doc("checkin_m_live").set({ pointsDelta: 150 });
  }

  // checkInSites: no client reads or writes.
  assert.equal((await fetch(`${base}/checkInSites/cricket`, { headers: authorized })).status, 403);
  assert.equal((await patch(`${base}/checkInSites/cricket`)).status, 403);

  // checkIns: own read only, no writes.
  const ownCheckIn = `${base}/checkIns/${tokenUid}/matches/m_live`;
  const otherCheckIn = `${base}/checkIns/another-user/matches/m_live`;
  assert.equal((await fetch(ownCheckIn, { headers: authorized })).status, 200);
  assert.equal((await fetch(ownCheckIn)).status, 403);
  assert.equal((await fetch(otherCheckIn, { headers: authorized })).status, 403);
  assert.equal((await patch(ownCheckIn)).status, 403);
  assert.equal((await patch(`${base}/checkIns/${tokenUid}/matches/new_match`)).status, 403);

  // pointLedgers: own read only, no writes.
  const ownLedger = `${base}/pointLedgers/${tokenUid}/transactions/checkin_m_live`;
  const otherLedger = `${base}/pointLedgers/another-user/transactions/checkin_m_live`;
  assert.equal((await fetch(ownLedger, { headers: authorized })).status, 200);
  assert.equal((await fetch(otherLedger, { headers: authorized })).status, 403);
  assert.equal((await patch(ownLedger)).status, 403);
  assert.equal((await patch(`${base}/pointLedgers/${tokenUid}/transactions/forged`)).status, 403);
});

test("the check-in seed script refuses to run without the emulator", () => {
  const script = fileURLToPath(new URL("../../scripts/seed-checkin-sample.mjs", import.meta.url));
  const { FIRESTORE_EMULATOR_HOST: _host, ...productionEnv } = process.env;
  const result = spawnSync(process.execPath, [script], { env: productionEnv, encoding: "utf8" });
  assert.equal(result.status, 1);
  assert.match(result.stderr, /FIRESTORE_EMULATOR_HOST is not set/);
});

test("the check-in seed script writes sample sites and tags sample matches", async () => {
  await firestore.recursiveDelete(firestore.collection("matches"));
  await firestore.recursiveDelete(firestore.collection("checkInSites"));
  await firestore.collection("matches").doc("sample_cricket_live").set({ sport: "Cricket", status: "LIVE" });
  const script = fileURLToPath(new URL("../../scripts/seed-checkin-sample.mjs", import.meta.url));
  const result = spawnSync(process.execPath, [script], {
    env: { ...process.env, GCLOUD_PROJECT: projectId },
    encoding: "utf8",
  });
  assert.equal(result.status, 0, result.stderr);
  assert.equal((await firestore.collection("matches").doc("sample_cricket_live").get()).get("sportId"), "cricket");
  assert.equal((await firestore.collection("matches").doc("m_cric_live").get()).exists, false);
  const site = (await firestore.collection("checkInSites").doc("cricket").get()).data();
  assert.match(String(site?.note), /SAMPLE/);
  assert.equal((await getState(Date.now(), "sample_cricket_live")).state, "AVAILABLE");
});
