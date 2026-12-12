import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getAuth, type Auth } from "firebase-admin/auth";
import { getFirestore, Timestamp, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { bootstrapOwner, setAdminRoleHandler } from "../src/admin.js";
import {
  upsertCollegeHandler,
  upsertEventHandler,
  upsertSportHandler,
  upsertTeamHandler,
  upsertVenueHandler,
} from "../src/catalog.js";
import { dayLabel, getAdminMatchesHandler, importFixturesHandler, startTimeLabel, upsertFixtureHandler } from "../src/fixtures.js";
import { listMatchesHandler, publishMatchUpdateHandler } from "../src/matches.js";
import { savePredictionHandler } from "../src/predictions.js";
import { assignSportCoordinatorHandler } from "../src/coordinators.js";
import { assignMatchOrganiserHandler } from "../src/matchOrganisers.js";
import { toAdminRequest, type AdminRequest } from "../src/roles.js";

const projectId = "demo-urja-functions";
const password = "test-password";
const OWNER = "owner@example.test";
/** Coordinator of cricket (#156), set up in beforeEach. */
const COORDINATOR = "coordinator@example.test";
const VIEWER = "viewer@example.test";

let app: App;
let firestore: Firestore;
let auth: Auth;
let authHost: string;
const tokens = new Map<string, { uid: string; claims: Record<string, unknown> }>();

async function requestAs(email: string, data: unknown): Promise<AdminRequest<unknown>> {
  let session = tokens.get(email);
  if (!session) {
    const response = await fetch(
      `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key`,
      { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ email, password, returnSecureToken: true }) },
    );
    const body = (await response.json()) as { idToken: string; localId: string };
    session = { uid: body.localId, claims: JSON.parse(Buffer.from(body.idToken.split(".")[1], "base64url").toString("utf8")) };
    tokens.set(email, session);
  }
  return toAdminRequest(data, { uid: session.uid, token: session.claims });
}

function rejectsWith(code: string, reasonOrField?: string) {
  return (error: unknown) => {
    assert.ok(error instanceof HttpsError, `expected HttpsError, got ${String(error)}`);
    assert.equal(error.code, code, error.message);
    if (reasonOrField) {
      const details = error.details as { reason?: string; field?: string } | undefined;
      assert.ok(details?.reason === reasonOrField || details?.field === reasonOrField, JSON.stringify(details));
    }
    return true;
  };
}

const P = { platform: "desktop" };

function fixture(id: string, extra: Record<string, unknown> = {}) {
  return {
    id,
    ...P,
    eventId: "ev_cricket",
    teamAId: "team_tiet",
    teamBId: "team_pec",
    venueId: "v_ground",
    dayNumber: 1,
    kickoffAt: "2027-02-18T19:30:00+05:30",
    stage: "Semi-final 1",
    bonusQuestions: [{ id: "q_margin", kind: "WINNING_MARGIN", prompt: "Winning margin", pointsReward: 150, options: ["1–15", "16+"] }],
    ...extra,
  };
}

async function seedCatalogue() {
  const as = (data: unknown) => requestAs(OWNER, { ...P, ...(data as object) });
  await upsertSportHandler(await as({ id: "cricket", name: "Cricket", category: "MODERN", eraLink: "UDAAN", iconKey: "cricket" }), firestore);
  for (const [id, name] of [["v_ground", "Main Ground"], ["v_oval", "Oval"]]) {
    await upsertVenueHandler(await as({ id, name, lat: 30.35, lng: 76.36, addressText: "TIET campus", capacity: 500 }), firestore);
  }
  await upsertEventHandler(await as({ id: "ev_cricket", name: "Cricket Cup", sportId: "cricket", category: "MODERN", eraLink: "UDAAN", minTeamSize: 11, maxTeamSize: 15, venueId: "v_ground", maxSlots: 8 }), firestore);
  for (const [id, name, short] of [["col_tiet", "TIET Patiala", "TIET"], ["col_pec", "PEC Chandigarh", "PEC"], ["col_nit", "NIT Jalandhar", "NITJ"]]) {
    await upsertCollegeHandler(await as({ id, name, shortName: short, city: "Punjab" }), firestore);
    await upsertTeamHandler(await as({ id: id.replace("col_", "team_"), eventId: "ev_cricket", collegeId: id, name, shortName: short }), firestore);
  }
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore and Auth emulators.");
  }
  authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
  app = initializeApp({ projectId }, "fixtures-tests");
  firestore = getFirestore(app);
  auth = getAuth(app);
});

beforeEach(async () => {
  for (const name of ["matches", "sports", "events", "venues", "colleges", "teams", "festConfig", "adminUsers", "adminAuditLog", "predictions", "liveMatchFeed"]) {
    // The whole collection, so subcollections under parents that were never written go too.
    await firestore.recursiveDelete(firestore.collection(name));
  }
  assert.ok((await fetch(`http://${authHost}/emulator/v1/projects/${projectId}/accounts`, { method: "DELETE" })).ok);
  tokens.clear();
  for (const email of [OWNER, COORDINATOR, VIEWER]) await auth.createUser({ email, password });
  await bootstrapOwner(firestore, auth, { email: OWNER, isSample: true });
  await setAdminRoleHandler(await requestAs(OWNER, { email: VIEWER, role: "viewer", ...P }), firestore, auth);
  await seedCatalogue();
  await assignSportCoordinatorHandler(await requestAs(OWNER, { sportId: "cricket", email: COORDINATOR, assign: true, ...P }), firestore, auth);
  tokens.clear();
});

after(async () => {
  await deleteApp(app);
});

test("labels are derived in IST", () => {
  const millis = Date.parse("2027-02-18T19:30:00+05:30");
  assert.equal(dayLabel(1, millis), "Day 1 · 18 Feb");
  assert.equal(startTimeLabel(millis), "07:30 PM IST");
  assert.equal(startTimeLabel(Date.parse("2027-02-19T00:05:00+05:30")), "12:05 AM IST");
});

test("a created fixture derives its labels, stays a draft, then appears in getMatches once published", async () => {
  const created = await upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_semi1")), firestore);
  assert.deepEqual(created, { id: "m_semi1", created: true, changed: true });
  const stored = (await firestore.collection("matches").doc("m_semi1").get()).data();
  assert.equal(stored?.sport, "Cricket");
  assert.equal(stored?.sportId, "cricket");
  assert.equal(stored?.teamA, "TIET Patiala");
  assert.equal(stored?.teamBShort, "PEC");
  assert.equal(stored?.venueName, "Main Ground");
  assert.equal(stored?.dayLabel, "Day 1 · 18 Feb");
  assert.equal(stored?.startTimeLabel, "07:30 PM IST");
  assert.equal(stored?.status, "UPCOMING");

  const athlete = { data: {}, auth: { uid: "fan", isOrganizer: false } };
  assert.equal((await listMatchesHandler(athlete, firestore)).matches.length, 0, "drafts are hidden");
  const admin = await getAdminMatchesHandler(await requestAs(VIEWER, {}), firestore);
  assert.equal(admin.matches.length, 1);
  assert.equal(admin.matches[0].published, false);
  assert.equal(admin.matches[0].sportId, "cricket");

  await upsertFixtureHandler(await requestAs(COORDINATOR, { id: "m_semi1", ...P, published: true }), firestore);
  const visible = await listMatchesHandler(athlete, firestore);
  assert.deepEqual(visible.matches.map((match) => [match.id, match.startTimeLabel]), [["m_semi1", "07:30 PM IST"]]);

  const unchanged = await upsertFixtureHandler(await requestAs(COORDINATOR, { id: "m_semi1", ...P, published: true }), firestore);
  assert.equal(unchanged.changed, false);
  const audits = await firestore.collection("adminAuditLog").where("action", "==", "upsertFixture").get();
  assert.equal(audits.size, 2);
});

test("clashes and invalid fields are refused without writes", async () => {
  await upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_semi1")), firestore);
  // Same venue an hour later: overlaps the 2-hour default.
  await assert.rejects(
    upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_semi2", { teamAId: "team_nit", teamBId: "team_pec", kickoffAt: "2027-02-18T20:30:00+05:30" })), firestore),
    rejectsWith("failed-precondition", "VENUE_CLASH"),
  );
  // Another venue, but TIET is already playing.
  await assert.rejects(
    upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_semi2", { teamAId: "team_tiet", teamBId: "team_nit", venueId: "v_oval" })), firestore),
    rejectsWith("failed-precondition", "TEAM_CLASH"),
  );
  await assert.rejects(upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_x", { teamBId: "team_tiet" })), firestore), rejectsWith("invalid-argument", "teamBId"));
  await assert.rejects(upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_x", { venueId: "v_missing" })), firestore), rejectsWith("invalid-argument", "venueId"));
  await assert.rejects(upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_x", { stage: "" })), firestore), rejectsWith("invalid-argument", "stage"));
  await assert.rejects(upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_x", { sport: "Chess" })), firestore), rejectsWith("invalid-argument", "sport"));
  await assert.rejects(upsertFixtureHandler(await requestAs(COORDINATOR, { id: "m_x", ...P, stage: "Final" }), firestore), rejectsWith("invalid-argument", "eventId"));
  await assert.rejects(upsertFixtureHandler(await requestAs(VIEWER, fixture("m_x")), firestore), rejectsWith("permission-denied"));
  assert.deepEqual((await firestore.collection("matches").get()).docs.map((document) => document.id), ["m_semi1"]);

  // Fine two and a half hours later, at the other venue.
  const later = await upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_semi2", { teamAId: "team_nit", teamBId: "team_pec", kickoffAt: "2027-02-18T22:00:00+05:30" })), firestore);
  assert.equal(later.created, true);
});

test("fest days, live fixtures and predictions limit what can change", async () => {
  await firestore.collection("festConfig").doc("current").set({ days: [{ dayNumber: 1, date: "2027-02-18", era: "AADI" }] });
  await assert.rejects(upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_x", { dayNumber: 2 })), firestore), rejectsWith("invalid-argument", "dayNumber"));
  await assert.rejects(
    upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_x", { kickoffAt: "2027-02-19T10:00:00+05:30" })), firestore),
    rejectsWith("invalid-argument", "kickoffAt"),
  );
  await upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_semi1")), firestore);

  // A prediction freezes teams and questions, not the stage.
  await firestore.collection("predictions").doc("fan").collection("matches").doc("m_semi1").set({ matchId: "m_semi1", uid: "fan", pickedWinner: "TIET Patiala" });
  await assert.rejects(upsertFixtureHandler(await requestAs(COORDINATOR, { id: "m_semi1", ...P, teamBId: "team_nit" }), firestore), rejectsWith("failed-precondition", "HAS_PREDICTIONS"));
  await assert.rejects(upsertFixtureHandler(await requestAs(COORDINATOR, { id: "m_semi1", ...P, bonusQuestions: [] }), firestore), rejectsWith("failed-precondition", "HAS_PREDICTIONS"));
  assert.equal((await upsertFixtureHandler(await requestAs(COORDINATOR, { id: "m_semi1", ...P, stage: "Final" }), firestore)).changed, true);

  await firestore.collection("matches").doc("m_semi1").update({ status: "LIVE" });
  await assert.rejects(upsertFixtureHandler(await requestAs(COORDINATOR, { id: "m_semi1", ...P, stage: "Semi" }), firestore), rejectsWith("failed-precondition", "NOT_UPCOMING"));
});

test("an import dry run writes nothing, and a commit is all or nothing", async () => {
  const rows = [
    fixture("m_a"),
    fixture("m_b", { teamAId: "team_nit", teamBId: "team_pec", venueId: "v_oval", kickoffAt: "2027-02-18T22:00:00+05:30" }),
  ];
  const dry = await importFixturesHandler(await requestAs(COORDINATOR, { ...P, dryRun: true, rows }), firestore);
  assert.equal(dry.valid, true);
  assert.equal(dry.committed, false);
  assert.deepEqual(dry.rows.map((row) => [row.id, row.action]), [["m_a", "create"], ["m_b", "create"]]);
  assert.equal((await firestore.collection("matches").get()).size, 0);

  // A clash between two rows of the same import fails the whole commit.
  const clashing = [...rows, fixture("m_c", { teamAId: "team_nit", teamBId: "team_tiet", venueId: "v_oval", kickoffAt: "2027-02-18T22:30:00+05:30" })];
  const refused = await importFixturesHandler(await requestAs(COORDINATOR, { ...P, dryRun: false, rows: clashing }), firestore);
  assert.equal(refused.valid, false);
  assert.equal(refused.committed, false);
  assert.equal(refused.rows[2].error?.reason, "VENUE_CLASH");
  assert.equal((await firestore.collection("matches").get()).size, 0);

  const committed = await importFixturesHandler(await requestAs(COORDINATOR, { ...P, dryRun: false, rows }), firestore);
  assert.equal(committed.committed, true);
  assert.equal((await firestore.collection("matches").get()).size, 2);
  assert.equal((await firestore.collection("adminAuditLog").where("action", "==", "importFixtures").get()).size, 2);

  // Re-importing the same rows changes nothing.
  const again = await importFixturesHandler(await requestAs(COORDINATOR, { ...P, dryRun: true, rows }), firestore);
  assert.deepEqual(again.rows.map((row) => row.action), ["unchanged", "unchanged"]);

  await assert.rejects(importFixturesHandler(await requestAs(COORDINATOR, { ...P, dryRun: true, rows: [] }), firestore), rejectsWith("invalid-argument", "rows"));
  const duplicate = await importFixturesHandler(await requestAs(COORDINATOR, { ...P, dryRun: true, rows: [fixture("m_z"), fixture("m_z")] }), firestore);
  assert.equal(duplicate.rows[1].error?.field, "rows[1].id");
});

test("a draft can't be predicted or go live until it's published", async () => {
  await upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_semi1")), firestore);
  const pick = { data: { matchId: "m_semi1", pickedWinner: "TIET Patiala" }, auth: { uid: "fan" } };
  await assert.rejects(savePredictionHandler(pick, firestore), rejectsWith("not-found"));
  assert.equal((await firestore.collection("predictions").doc("fan").collection("matches").get()).size, 0);

  // publishMatchUpdate reads the owner from the stored record, not the claim (#156).
  await firestore.collection("adminUsers").doc("org").set({ role: "owner", active: true });
  const organizer = { data: { matchId: "m_semi1", status: "LIVE", notify: false }, auth: { uid: "org", isOrganizer: true, role: "owner" } };
  await assert.rejects(publishMatchUpdateHandler(organizer, firestore), rejectsWith("failed-precondition", "DRAFT"));
  assert.equal((await firestore.collection("matches").doc("m_semi1").get()).get("status"), "UPCOMING");
  assert.equal((await firestore.collection("liveMatchFeed").doc("m_semi1").get()).exists, false);

  await upsertFixtureHandler(await requestAs(COORDINATOR, { id: "m_semi1", ...P, published: true }), firestore);
  assert.equal((await savePredictionHandler(pick, firestore)).created, true);
});

test("an older fixture without catalogue IDs asks for them, and stays visible once linked", async () => {
  // Shaped like `seed:matches` and fixtures written before #97: no catalogue IDs, no `published`.
  await firestore.collection("matches").doc("sample_old").set({
    sport: "Cricket", stage: "Quarter-Final 1 (Sample)", dayNumber: 1, dayLabel: "Day 1 · 18 Feb",
    startTimeLabel: "07:30 PM IST", countdownLabel: "Upcoming", clockOrDetail: "", lockedAtLabel: null,
    kickoffAt: Timestamp.fromMillis(Date.parse("2027-02-18T19:30:00+05:30")), status: "UPCOMING",
    isStreamed: false, streamChannel: "", streamViewers: 0, scoreA: "—", scoreB: "—",
    venueId: "v_cricket", venueName: "Main Cricket Stadium", teamA: "Sample College A", teamAShort: "SCA",
    teamB: "Sample College B", teamBShort: "SCB", bonusQuestions: [], isSample: true,
  });
  await assert.rejects(
    upsertFixtureHandler(await requestAs(COORDINATOR, { id: "sample_old", ...P, stage: "Final" }), firestore),
    rejectsWith("invalid-argument", "eventId"),
  );
  const dry = await importFixturesHandler(await requestAs(COORDINATOR, { ...P, dryRun: true, rows: [{ id: "sample_old", stage: "Final" }] }), firestore);
  assert.equal(dry.rows[0].error?.field, "eventId");
  assert.equal((await firestore.collection("matches").doc("sample_old").get()).get("stage"), "Quarter-Final 1 (Sample)");

  // It has no sport yet, so only the owner can link it.
  await assert.rejects(
    upsertFixtureHandler(
      await requestAs(COORDINATOR, { id: "sample_old", ...P, eventId: "ev_cricket", teamAId: "team_tiet", teamBId: "team_pec", venueId: "v_ground", stage: "Final" }),
      firestore,
    ),
    rejectsWith("permission-denied", "SPORT_NOT_COORDINATED"),
  );
  const linked = await upsertFixtureHandler(
    await requestAs(OWNER, { id: "sample_old", ...P, eventId: "ev_cricket", teamAId: "team_tiet", teamBId: "team_pec", venueId: "v_ground", stage: "Final" }),
    firestore,
  );
  assert.equal(linked.changed, true);
  const stored = (await firestore.collection("matches").doc("sample_old").get()).data();
  assert.equal(stored?.published, true);
  assert.equal(stored?.teamA, "TIET Patiala");
  const athlete = { data: {}, auth: { uid: "fan", isOrganizer: false } };
  assert.deepEqual((await listMatchesHandler(athlete, firestore)).matches.map((match) => match.id), ["sample_old"]);
});

// ---- Sports coordinators and match organisers (#156) ----

const ORGANISER = "match-organiser@example.test";

async function seedFootball() {
  const as = (data: unknown) => requestAs(OWNER, { ...P, ...(data as object) });
  await upsertSportHandler(await as({ id: "football", name: "Football", category: "MODERN", eraLink: "UDAAN", iconKey: "football" }), firestore);
  await upsertEventHandler(await as({ id: "ev_football", name: "Football Cup", sportId: "football", category: "MODERN", eraLink: "UDAAN", minTeamSize: 7, maxTeamSize: 11, venueId: "v_oval", maxSlots: 8 }), firestore);
  for (const [id, name, short] of [["col_tiet", "TIET Patiala", "TIET"], ["col_pec", "PEC Chandigarh", "PEC"]]) {
    await upsertTeamHandler(await as({ id: id.replace("col_", "team_fb_"), eventId: "ev_football", collegeId: id, name, shortName: short }), firestore);
  }
}

const footballFixture = (id: string, extra: Record<string, unknown> = {}) =>
  fixture(id, { eventId: "ev_football", teamAId: "team_fb_tiet", teamBId: "team_fb_pec", venueId: "v_oval", ...extra });

test("a coordinator writes fixtures only for their sports", async () => {
  await seedFootball();
  assert.equal((await upsertFixtureHandler(await requestAs(COORDINATOR, fixture("m_cricket")), firestore)).created, true);
  await assert.rejects(
    upsertFixtureHandler(await requestAs(COORDINATOR, footballFixture("m_football")), firestore),
    rejectsWith("permission-denied", "SPORT_NOT_COORDINATED"),
  );
  // Nor edit another sport's fixture, or move theirs into another sport.
  await upsertFixtureHandler(await requestAs(OWNER, footballFixture("m_football")), firestore);
  await assert.rejects(
    upsertFixtureHandler(await requestAs(COORDINATOR, { id: "m_football", ...P, stage: "Final" }), firestore),
    rejectsWith("permission-denied", "SPORT_NOT_COORDINATED"),
  );
  await assert.rejects(
    upsertFixtureHandler(await requestAs(COORDINATOR, { id: "m_cricket", ...P, eventId: "ev_football", teamAId: "team_fb_tiet", teamBId: "team_fb_pec" }), firestore),
    rejectsWith("permission-denied", "SPORT_NOT_COORDINATED"),
  );
  assert.equal((await firestore.collection("matches").doc("m_football").get()).get("stage"), "Semi-final 1");

  // An import names the refused row and writes nothing.
  const imported = await importFixturesHandler(
    await requestAs(COORDINATOR, { ...P, dryRun: false, rows: [fixture("m_c2", { kickoffAt: "2027-02-18T10:00:00+05:30" }), footballFixture("m_f2", { kickoffAt: "2027-02-18T10:00:00+05:30" })] }),
    firestore,
  );
  assert.equal(imported.committed, false);
  assert.equal(imported.rows[0].error, undefined);
  assert.equal(imported.rows[1].error?.reason, "SPORT_NOT_COORDINATED");
  assert.equal((await firestore.collection("matches").doc("m_c2").get()).exists, false);
});

test("getAdminMatches gives a coordinator their sports' matches and an organiser only their matches", async () => {
  await seedFootball();
  await auth.createUser({ email: ORGANISER, password });
  await upsertFixtureHandler(await requestAs(OWNER, fixture("m_cricket")), firestore);
  await upsertFixtureHandler(await requestAs(OWNER, fixture("m_cricket2", { kickoffAt: "2027-02-18T10:00:00+05:30" })), firestore);
  await upsertFixtureHandler(await requestAs(OWNER, footballFixture("m_football")), firestore);
  await upsertFixtureHandler(await requestAs(OWNER, footballFixture("m_football2", { kickoffAt: "2027-02-18T10:00:00+05:30" })), firestore);
  const pick = (matchId: string, email: string) => ({ matchId, email, assign: true, ...P });
  await assignMatchOrganiserHandler(await requestAs(OWNER, pick("m_football", ORGANISER)), firestore, auth);
  await assignMatchOrganiserHandler(await requestAs(OWNER, pick("m_football2", COORDINATOR)), firestore, auth);
  tokens.clear();

  const ids = async (email: string) =>
    (await getAdminMatchesHandler(await requestAs(email, {}), firestore)).matches.map((match) => match.id);
  assert.deepEqual(await ids(OWNER), ["m_cricket", "m_cricket2", "m_football", "m_football2"]);
  assert.deepEqual(await ids(VIEWER), ["m_cricket", "m_cricket2", "m_football", "m_football2"]);
  assert.deepEqual(await ids(COORDINATOR), ["m_cricket", "m_cricket2", "m_football2"]);
  assert.deepEqual(await ids(ORGANISER), ["m_football"]);
});
