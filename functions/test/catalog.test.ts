import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getAuth, type Auth } from "firebase-admin/auth";
import { Timestamp, getFirestore, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { bootstrapOwner, setAdminRoleHandler } from "../src/admin.js";
import {
  CATALOG_COLLECTIONS,
  listCatalogHandler,
  upsertCollegeHandler,
  upsertEventHandler,
  upsertSportHandler,
  upsertTeamHandler,
  upsertVenueHandler,
  type CatalogCollection,
} from "../src/catalog.js";
import { assignSportCoordinatorHandler } from "../src/coordinators.js";
import { toAdminRequest, type AdminRequest } from "../src/roles.js";

const projectId = "demo-urja-functions";
const password = "test-password";
const OWNER = "owner@example.test";
/** A second owner: since #156 only owners write sports, colleges and venues. */
const EDITOR = "editor@example.test";
const COORDINATOR = "coordinator@example.test";
const DESK = "desk@example.test";
const VIEWER = "viewer@example.test";
const NOBODY = "nobody@example.test";

let app: App;
let firestore: Firestore;
let auth: Auth;
let authHost: string;

type SignedIn = { uid: string; idToken: string; claims: Record<string, unknown> };

async function signIn(email: string): Promise<SignedIn> {
  const response = await fetch(
    `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email, password, returnSecureToken: true }),
    },
  );
  const body = (await response.json()) as { idToken?: unknown; localId?: unknown };
  assert.ok(response.ok && typeof body.idToken === "string" && typeof body.localId === "string");
  const payload = (body.idToken as string).split(".")[1];
  const claims = JSON.parse(Buffer.from(payload, "base64url").toString("utf8")) as Record<
    string,
    unknown
  >;
  return { uid: body.localId as string, idToken: body.idToken as string, claims };
}

const sessions = new Map<string, SignedIn>();

/** A callable request built from an issued ID token, as the deployed callable does. */
async function requestAs(email: string, data: unknown): Promise<AdminRequest<unknown>> {
  let session = sessions.get(email);
  if (!session) {
    session = await signIn(email);
    sessions.set(email, session);
  }
  return toAdminRequest(data, { uid: session.uid, token: session.claims });
}

function rejectsWith(code: string, field?: string) {
  return (error: unknown) => {
    assert.ok(error instanceof HttpsError, `expected an HttpsError, got ${String(error)}`);
    assert.equal(error.code, code, error.message);
    if (field !== undefined) {
      assert.deepEqual(error.details, { field }, error.message);
      assert.ok(error.message.includes(field), `message names ${field}: ${error.message}`);
    }
    return true;
  };
}

async function auditEntries() {
  const snapshot = await firestore.collection("adminAuditLog").orderBy("at").get();
  return snapshot.docs.map((document) => document.data());
}

async function stored(collection: CatalogCollection, id: string) {
  return (await firestore.collection(collection).doc(id).get()).data();
}

const sport = (extra: Record<string, unknown> = {}) => ({
  id: "cricket",
  platform: "android",
  name: "Cricket",
  category: "MODERN",
  eraLink: "UDAAN",
  iconKey: "cricket",
  ...extra,
});

const venue = (extra: Record<string, unknown> = {}) => ({
  id: "v_main",
  platform: "desktop",
  name: "Main Ground",
  campusZone: "North",
  lat: 30.3564,
  lng: 76.3647,
  addressText: "North Sports Complex, campus",
  capacity: 4500,
  ...extra,
});

const college = (extra: Record<string, unknown> = {}) => ({
  id: "col_tiet",
  platform: "ios",
  name: "TIET Patiala",
  shortName: "TIET",
  city: "Patiala",
  ...extra,
});

const event = (extra: Record<string, unknown> = {}) => ({
  id: "ev_t20",
  platform: "android",
  name: "T20 Cup",
  sportId: "cricket",
  category: "MODERN",
  eraLink: "UDAAN",
  minTeamSize: 11,
  maxTeamSize: 15,
  venueId: "v_main",
  maxSlots: 16,
  ...extra,
});

const team = (extra: Record<string, unknown> = {}) => ({
  id: "team_t20_tiet",
  platform: "android",
  eventId: "ev_t20",
  collegeId: "col_tiet",
  name: "TIET Patiala",
  shortName: "TIET",
  players: [{ name: "A. Batter", jerseyNo: 7, role: "Captain" }, { name: "B. Bowler" }],
  ...extra,
});

/** Creates one of each entity as the second owner. */
async function seedOneOfEach() {
  await upsertSportHandler(await requestAs(EDITOR, sport()), firestore);
  await upsertVenueHandler(await requestAs(EDITOR, venue()), firestore);
  await upsertCollegeHandler(await requestAs(EDITOR, college()), firestore);
  await upsertEventHandler(await requestAs(EDITOR, event()), firestore);
  await upsertTeamHandler(await requestAs(EDITOR, team()), firestore);
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore and Auth emulators.");
  }
  authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
  app = initializeApp({ projectId }, "catalog-tests");
  firestore = getFirestore(app);
  auth = getAuth(app);
});

beforeEach(async () => {
  for (const collectionName of [...CATALOG_COLLECTIONS, "adminUsers", "adminAuditLog"]) {
    const existing = await firestore.collection(collectionName).get();
    await Promise.all(existing.docs.map((document) => document.ref.delete()));
  }
  const cleared = await fetch(
    `http://${authHost}/emulator/v1/projects/${projectId}/accounts`,
    { method: "DELETE" },
  );
  assert.ok(cleared.ok);
  sessions.clear();
  for (const email of [OWNER, EDITOR, COORDINATOR, DESK, VIEWER, NOBODY]) {
    await auth.createUser({ email, password });
  }
  await bootstrapOwner(firestore, auth, { email: OWNER, isSample: true });
  for (const [email, role] of [
    [EDITOR, "owner"],
    [DESK, "desk"],
    [VIEWER, "viewer"],
  ]) {
    await setAdminRoleHandler(
      await requestAs(OWNER, { email, role, platform: "desktop" }),
      firestore,
      auth,
    );
  }
  // Role changes above were audited; start each test with an empty log and fresh tokens.
  const log = await firestore.collection("adminAuditLog").get();
  await Promise.all(log.docs.map((document) => document.ref.delete()));
  sessions.clear();
});

after(async () => {
  await deleteApp(app);
});

test("an owner creates each entity as an unpublished draft with server fields set", async () => {
  const editor = await signIn(EDITOR);
  const results = [
    await upsertSportHandler(await requestAs(EDITOR, sport()), firestore),
    await upsertVenueHandler(await requestAs(EDITOR, venue()), firestore),
    await upsertCollegeHandler(await requestAs(EDITOR, college()), firestore),
    await upsertEventHandler(await requestAs(EDITOR, event()), firestore),
    await upsertTeamHandler(await requestAs(EDITOR, team()), firestore),
  ];
  for (const result of results) {
    assert.equal(result.created, true);
    assert.equal(result.changed, true);
  }

  const storedSport = await stored("sports", "cricket");
  assert.equal(storedSport?.predictionsEnabled, true);
  assert.equal(storedSport?.checkInEnabled, true);

  const storedEvent = await stored("events", "ev_t20");
  assert.equal(storedEvent?.slotsTaken, 0);
  assert.equal(storedEvent?.venueName, "Main Ground");
  assert.equal(storedEvent?.registrationOpen, false);
  assert.equal(storedEvent?.rulesSummary, "");

  const storedVenue = await stored("venues", "v_main");
  assert.equal(storedVenue?.coordinatesLabel, "30.3564° N, 76.3647° E");
  assert.equal(storedVenue?.mapsUrl, null);

  const storedTeam = await stored("teams", "team_t20_tiet");
  assert.deepEqual(storedTeam?.players, [
    { name: "A. Batter", jerseyNo: 7, role: "Captain" },
    { name: "B. Bowler" },
  ]);

  for (const [collection, id] of [
    ["sports", "cricket"],
    ["venues", "v_main"],
    ["colleges", "col_tiet"],
    ["events", "ev_t20"],
    ["teams", "team_t20_tiet"],
  ] as const) {
    const document = await stored(collection, id);
    assert.equal(document?.published, false, `${collection} starts as a draft`);
    assert.equal(document?.isSample, false);
    assert.equal(document?.sortOrder, 0);
    assert.equal(document?.updatedBy, editor.uid);
    assert.ok(document?.createdAt instanceof Timestamp);
    assert.ok(document?.updatedAt instanceof Timestamp);
  }
});

test("edits merge the sent fields, unpublish works, and a repeat edit writes nothing", async () => {
  await seedOneOfEach();
  const owner = await signIn(OWNER);

  await upsertEventHandler(
    await requestAs(EDITOR, { id: "ev_t20", platform: "android", published: true }),
    firestore,
  );
  const edited = await upsertEventHandler(
    await requestAs(OWNER, {
      id: "ev_t20",
      platform: "desktop",
      maxSlots: 20,
      registrationOpensAt: "2027-02-01T09:00:00+05:30",
      registrationClosesAt: "2027-02-15T18:00:00+05:30",
      eligibility: { collegeIds: ["col_tiet"], gender: "MIXED" },
    }),
    firestore,
  );
  assert.deepEqual(edited, { id: "ev_t20", created: false, changed: true });
  let document = await stored("events", "ev_t20");
  assert.equal(document?.name, "T20 Cup", "fields not sent are kept");
  assert.equal(document?.published, true);
  assert.equal(document?.maxSlots, 20);
  assert.equal(document?.updatedBy, owner.uid);
  assert.equal(
    (document?.registrationOpensAt as Timestamp).toDate().toISOString(),
    "2027-02-01T03:30:00.000Z",
  );

  await upsertEventHandler(
    await requestAs(EDITOR, { id: "ev_t20", platform: "android", published: false }),
    firestore,
  );
  document = await stored("events", "ev_t20");
  assert.equal(document?.published, false);

  const auditCount = (await auditEntries()).length;
  const repeat = await upsertEventHandler(
    await requestAs(EDITOR, { id: "ev_t20", platform: "android", published: false, maxSlots: 20 }),
    firestore,
  );
  assert.deepEqual(repeat, { id: "ev_t20", created: false, changed: false });
  assert.equal((await auditEntries()).length, auditCount);

  // Unpublishing works the same way for every entity.
  for (const [handler, id, collection] of [
    [upsertSportHandler, "cricket", "sports"],
    [upsertVenueHandler, "v_main", "venues"],
    [upsertCollegeHandler, "col_tiet", "colleges"],
    [upsertTeamHandler, "team_t20_tiet", "teams"],
  ] as const) {
    await handler(await requestAs(EDITOR, { id, platform: "ios", published: true }), firestore);
    assert.equal((await stored(collection, id))?.published, true);
    await handler(await requestAs(EDITOR, { id, platform: "ios", published: false }), firestore);
    assert.equal((await stored(collection, id))?.published, false);
  }
});

test("every write is audited in the same transaction, with before and after", async () => {
  await upsertSportHandler(await requestAs(EDITOR, sport({ reason: "Day one setup" })), firestore);
  await upsertSportHandler(
    await requestAs(OWNER, { id: "cricket", platform: "desktop", published: true }),
    firestore,
  );

  const entries = await auditEntries();
  assert.equal(entries.length, 2);
  const [created, edited] = entries;
  assert.equal(created.action, "upsertSport");
  assert.equal(created.target, "sports/cricket");
  assert.equal(created.platform, "android");
  assert.equal(created.role, "owner");
  assert.equal(created.reason, "Day one setup");
  assert.equal(created.before, null);
  assert.equal(created.after.name, "Cricket");
  assert.equal(created.after.published, false);

  assert.equal(edited.role, "owner");
  assert.equal(edited.platform, "desktop");
  assert.equal(edited.before.published, false);
  assert.equal(edited.after.published, true);

  for (const [handler, data, action, target] of [
    [upsertVenueHandler, venue(), "upsertVenue", "venues/v_main"],
    [upsertCollegeHandler, college(), "upsertCollege", "colleges/col_tiet"],
    [upsertEventHandler, event(), "upsertEvent", "events/ev_t20"],
    [upsertTeamHandler, team(), "upsertTeam", "teams/team_t20_tiet"],
  ] as const) {
    const countBefore = (await auditEntries()).length;
    await handler(await requestAs(EDITOR, data), firestore);
    const all = await auditEntries();
    assert.equal(all.length, countBefore + 1, `${action} writes one entry`);
    assert.equal(all[all.length - 1].action, action);
    assert.equal(all[all.length - 1].target, target);
  }
});

test("invalid input is rejected with a field-specific message, and nothing is written", async () => {
  await seedOneOfEach();
  const auditCount = (await auditEntries()).length;

  const cases: Array<[(request: AdminRequest<unknown>, firestore: Firestore) => Promise<unknown>, unknown, string]> = [
    [upsertSportHandler, sport({ id: "Cricket!" }), "id"],
    [upsertSportHandler, sport({ id: "new_sport", name: "X" }), "name"],
    [upsertSportHandler, sport({ category: "ALL" }), "category"],
    [upsertSportHandler, sport({ eraLink: "FUTURE" }), "eraLink"],
    [upsertSportHandler, sport({ iconKey: "Bat Icon" }), "iconKey"],
    [upsertSportHandler, sport({ predictionsEnabled: "yes" }), "predictionsEnabled"],
    [upsertSportHandler, sport({ published: 1 }), "published"],
    [upsertSportHandler, sport({ sortOrder: 1.5 }), "sortOrder"],
    [upsertSportHandler, sport({ colour: "red" }), "colour"],
    [upsertSportHandler, { id: "new_sport", platform: "android", name: "Golf" }, "category"],
    [upsertEventHandler, event({ name: "T2" }), "name"],
    [upsertEventHandler, event({ minTeamSize: 0 }), "minTeamSize"],
    [upsertEventHandler, event({ maxTeamSize: 51 }), "maxTeamSize"],
    [upsertEventHandler, event({ minTeamSize: 12, maxTeamSize: 11 }), "maxTeamSize"],
    [upsertEventHandler, event({ maxSlots: 0 }), "maxSlots"],
    [upsertEventHandler, event({ rulesSummary: "x".repeat(301) }), "rulesSummary"],
    [upsertEventHandler, event({ registrationOpensAt: "next Monday" }), "registrationOpensAt"],
    [
      upsertEventHandler,
      event({
        registrationOpensAt: "2027-02-10T09:00:00Z",
        registrationClosesAt: "2027-02-01T09:00:00Z",
      }),
      "registrationClosesAt",
    ],
    [upsertEventHandler, event({ eligibility: { gender: "ANY" } }), "eligibility.gender"],
    [upsertEventHandler, event({ eligibility: { level: "UG" } }), "eligibility.level"],
    [upsertEventHandler, event({ eligibility: { collegeIds: ["col_tiet", "col_tiet"] } }), "eligibility.collegeIds"],
    [upsertCollegeHandler, college({ shortName: "tiet" }), "shortName"],
    [upsertCollegeHandler, college({ shortName: "TOOLONG" }), "shortName"],
    [upsertCollegeHandler, college({ emailDomains: ["not a domain"] }), "emailDomains[0]"],
    [upsertCollegeHandler, college({ logoUrl: "http://example.test/logo.png" }), "logoUrl"],
    [upsertTeamHandler, team({ shortName: "T" }), "shortName"],
    [upsertTeamHandler, team({ players: [{ name: "" }] }), "players[0].name"],
    [upsertTeamHandler, team({ players: [{ name: "A", jerseyNo: 1000 }] }), "players[0].jerseyNo"],
    [upsertTeamHandler, team({ players: Array.from({ length: 51 }, () => ({ name: "A" })) }), "players"],
    [upsertVenueHandler, venue({ lat: 91 }), "lat"],
    [upsertVenueHandler, venue({ lng: -180.5 }), "lng"],
    [upsertVenueHandler, venue({ capacity: -1 }), "capacity"],
    [upsertVenueHandler, venue({ addressText: "" }), "addressText"],
    [upsertVenueHandler, venue({ mapsUrl: "javascript:alert(1)" }), "mapsUrl"],
  ];

  const before = await stored("events", "ev_t20");
  for (const [handler, data, field] of cases) {
    await assert.rejects(
      handler(await requestAs(EDITOR, data), firestore),
      rejectsWith("invalid-argument", field),
      `expected ${field} to be refused`,
    );
  }
  assert.deepEqual(await stored("events", "ev_t20"), before);
  assert.equal((await firestore.collection("sports").doc("new_sport").get()).exists, false);
  assert.equal((await auditEntries()).length, auditCount);
});

test("server-owned fields can't be sent, and an existing team or event can't break its limits", async () => {
  await seedOneOfEach();
  for (const [handler, data, field] of [
    [upsertEventHandler, { id: "ev_t20", platform: "android", slotsTaken: 3 }, "slotsTaken"],
    [upsertEventHandler, { id: "ev_t20", platform: "android", venueName: "Elsewhere" }, "venueName"],
    [upsertVenueHandler, { id: "v_main", platform: "android", coordinatesLabel: "0, 0" }, "coordinatesLabel"],
    [upsertSportHandler, { id: "cricket", platform: "android", updatedBy: "someone-else" }, "updatedBy"],
    [upsertSportHandler, { id: "cricket", platform: "android", createdAt: "2020-01-01T00:00:00Z" }, "createdAt"],
  ] as const) {
    await assert.rejects(
      handler(await requestAs(EDITOR, data), firestore),
      rejectsWith("invalid-argument", field),
    );
  }

  // Edits are validated against the merged document.
  await assert.rejects(
    upsertEventHandler(
      await requestAs(EDITOR, { id: "ev_t20", platform: "android", maxTeamSize: 5 }),
      firestore,
    ),
    rejectsWith("invalid-argument", "maxTeamSize"),
  );
  await firestore.collection("events").doc("ev_t20").update({ slotsTaken: 10 });
  await assert.rejects(
    upsertEventHandler(
      await requestAs(EDITOR, { id: "ev_t20", platform: "android", maxSlots: 9 }),
      firestore,
    ),
    rejectsWith("invalid-argument", "maxSlots"),
  );
  await assert.rejects(
    upsertEventHandler(await requestAs(EDITOR, { id: "ev_t20" }), firestore),
    rejectsWith("invalid-argument"),
    "platform is required",
  );
});

test("links must point at existing documents", async () => {
  await seedOneOfEach();
  for (const [handler, data, field] of [
    [upsertEventHandler, event({ id: "ev_new", sportId: "golf" }), "sportId"],
    [upsertEventHandler, event({ id: "ev_new", venueId: "v_missing" }), "venueId"],
    [
      upsertEventHandler,
      event({ id: "ev_new", eligibility: { collegeIds: ["col_tiet", "col_missing"] } }),
      "eligibility.collegeIds[1]",
    ],
    [upsertTeamHandler, team({ id: "team_new", eventId: "ev_missing" }), "eventId"],
    [upsertTeamHandler, team({ id: "team_new", collegeId: "col_missing" }), "collegeId"],
  ] as const) {
    await assert.rejects(
      handler(await requestAs(EDITOR, data), firestore),
      rejectsWith("invalid-argument", field),
    );
  }
  assert.equal((await firestore.collection("events").doc("ev_new").get()).exists, false);
  assert.equal((await firestore.collection("teams").doc("team_new").get()).exists, false);
});

test("college names are unique ignoring case", async () => {
  await upsertCollegeHandler(await requestAs(EDITOR, college()), firestore);
  await assert.rejects(
    upsertCollegeHandler(
      await requestAs(EDITOR, college({ id: "col_other", name: "tiet patiala", shortName: "TP" })),
      firestore,
    ),
    rejectsWith("invalid-argument", "name"),
  );
  // Re-saving the same college under its own name is fine.
  await upsertCollegeHandler(
    await requestAs(EDITOR, { id: "col_tiet", platform: "ios", name: "TIET PATIALA" }),
    firestore,
  );
  const domains = await upsertCollegeHandler(
    await requestAs(EDITOR, { id: "col_tiet", platform: "ios", emailDomains: ["Thapar.EDU"] }),
    firestore,
  );
  assert.equal(domains.changed, true);
  assert.deepEqual((await stored("colleges", "col_tiet"))?.emailDomains, ["thapar.edu"]);
});

test("renaming a venue updates the venue name copied onto its events", async () => {
  await seedOneOfEach();
  await upsertEventHandler(
    await requestAs(EDITOR, event({ id: "ev_other", name: "Other Cup" })),
    firestore,
  );
  await upsertVenueHandler(
    await requestAs(EDITOR, { id: "v_main", platform: "android", name: "Main Stadium" }),
    firestore,
  );
  assert.equal((await stored("events", "ev_t20"))?.venueName, "Main Stadium");
  assert.equal((await stored("events", "ev_other"))?.venueName, "Main Stadium");

  await upsertVenueHandler(
    await requestAs(EDITOR, venue({ id: "v_annex", name: "Annex" })),
    firestore,
  );
  await upsertEventHandler(
    await requestAs(EDITOR, { id: "ev_other", platform: "android", venueId: "v_annex" }),
    firestore,
  );
  assert.equal((await stored("events", "ev_other"))?.venueName, "Annex");
});

test("people without a catalogue role can't change or list it", async () => {
  await seedOneOfEach();
  const auditCount = (await auditEntries()).length;
  const calls: Array<[(request: AdminRequest<unknown>, firestore: Firestore) => Promise<unknown>, unknown]> = [
    [upsertSportHandler, sport({ published: true })],
    [upsertEventHandler, event({ published: true })],
    [upsertCollegeHandler, college({ published: true })],
    [upsertTeamHandler, team({ published: true })],
    [upsertVenueHandler, venue({ published: true })],
    [listCatalogHandler, {}],
  ];
  for (const email of [COORDINATOR, DESK, VIEWER, NOBODY]) {
    for (const [handler, data] of calls) {
      await assert.rejects(
        handler(await requestAs(email, data), firestore),
        rejectsWith("permission-denied"),
        `${email} is refused`,
      );
    }
  }
  for (const [handler, data] of calls) {
    await assert.rejects(handler({ data, auth: null }, firestore), rejectsWith("unauthenticated"));
  }
  // A role or uid sent in request data is not trusted; only the ID token counts.
  await assert.rejects(
    upsertSportHandler(
      await requestAs(VIEWER, sport({ published: true, role: "owner", uid: "someone" })),
      firestore,
    ),
    rejectsWith("permission-denied"),
  );
  assert.equal((await stored("sports", "cricket"))?.published, false);
  assert.equal((await auditEntries()).length, auditCount);
});

test("listCatalog returns drafts too, ordered by sortOrder then id", async () => {
  await seedOneOfEach();
  await upsertSportHandler(
    await requestAs(EDITOR, sport({ id: "archery", name: "Archery", sortOrder: -5, published: true })),
    firestore,
  );
  await upsertSportHandler(
    await requestAs(EDITOR, sport({ id: "badminton", name: "Badminton" })),
    firestore,
  );

  const all = await listCatalogHandler(await requestAs(OWNER, {}), firestore);
  assert.deepEqual(Object.keys(all).sort(), [...CATALOG_COLLECTIONS].sort());
  assert.deepEqual(
    all.sports?.map((item) => item.id),
    ["archery", "badminton", "cricket"],
  );
  assert.equal(all.events?.[0].published, false);
  assert.equal(typeof all.events?.[0].createdAt, "string");
  assert.ok(!Number.isNaN(Date.parse(all.events?.[0].createdAt as string)));

  const venuesOnly = await listCatalogHandler(
    await requestAs(EDITOR, { collection: "venues" }),
    firestore,
  );
  assert.deepEqual(Object.keys(venuesOnly), ["venues"]);
  await assert.rejects(
    listCatalogHandler(await requestAs(EDITOR, { collection: "matches" }), firestore),
    rejectsWith("invalid-argument", "collection"),
  );
});

test("Firestore rules: signed-in users read only published catalogue documents; clients write none", async () => {
  await seedOneOfEach();
  const paths = {
    sports: "cricket",
    venues: "v_main",
    colleges: "col_tiet",
    events: "ev_t20",
    teams: "team_t20_tiet",
  } as const;
  // Publish one more document in each collection, next to the drafts above.
  for (const [collection, id] of Object.entries(paths)) {
    await firestore.collection(collection).doc(`${id}_pub`).set({
      ...(await stored(collection as CatalogCollection, id)),
      published: true,
    });
  }

  const host = process.env.FIRESTORE_EMULATOR_HOST;
  const viewer = await signIn(NOBODY);
  const base = `http://${host}/v1/projects/${projectId}/databases/(default)/documents`;
  const headers = { Authorization: `Bearer ${viewer.idToken}`, "Content-Type": "application/json" };
  const body = JSON.stringify({ fields: { published: { booleanValue: true } } });
  const publishedQuery = (collectionId: string) =>
    JSON.stringify({
      structuredQuery: {
        from: [{ collectionId }],
        where: {
          fieldFilter: {
            field: { fieldPath: "published" },
            op: "EQUAL",
            value: { booleanValue: true },
          },
        },
      },
    });

  for (const [collection, id] of Object.entries(paths)) {
    const published = `${collection}/${id}_pub`;
    const draft = `${collection}/${id}`;
    assert.equal((await fetch(`${base}/${published}`, { headers })).status, 200, `read ${published}`);
    assert.equal((await fetch(`${base}/${draft}`, { headers })).status, 403, `read draft ${draft}`);
    assert.equal((await fetch(`${base}/${published}`)).status, 403, `anonymous read ${published}`);

    const query = await fetch(`${base}:runQuery`, {
      method: "POST",
      headers,
      body: publishedQuery(collection),
    });
    assert.equal(query.status, 200, `published query on ${collection}`);
    const rows = (await query.json()) as Array<{ document?: { name: string } }>;
    assert.deepEqual(
      rows.filter((row) => row.document).map((row) => row.document!.name.split("/").pop()),
      [`${id}_pub`],
    );
    assert.equal(
      (await fetch(`${base}/${collection}`, { headers })).status,
      403,
      `unfiltered list of ${collection}`,
    );

    for (const path of [published, draft, `${collection}/client_made`]) {
      assert.equal(
        (await fetch(`${base}/${path}`, { method: "PATCH", headers, body })).status,
        403,
        `write ${path}`,
      );
    }
    assert.equal(
      (await fetch(`${base}/${published}`, { method: "DELETE", headers })).status,
      403,
      `delete ${published}`,
    );
  }
});

test("the catalogue seed refuses to run without the emulator and writes valid sample data", async () => {
  const script = fileURLToPath(new URL("../../scripts/seed-catalog-sample.mjs", import.meta.url));
  const { FIRESTORE_EMULATOR_HOST: _firestoreHost, ...productionEnv } = process.env;

  const noEmulator = spawnSync(process.execPath, [script], { env: productionEnv, encoding: "utf8" });
  assert.equal(noEmulator.status, 1);
  assert.match(noEmulator.stderr, /FIRESTORE_EMULATOR_HOST is not set/);

  const seeded = spawnSync(process.execPath, [script], {
    env: { ...process.env, GCLOUD_PROJECT: projectId },
    encoding: "utf8",
  });
  assert.equal(seeded.status, 0, seeded.stderr);

  const counts: Record<string, number> = {};
  const handlers = {
    sports: upsertSportHandler,
    venues: upsertVenueHandler,
    colleges: upsertCollegeHandler,
    events: upsertEventHandler,
    teams: upsertTeamHandler,
  } as const;
  for (const collection of CATALOG_COLLECTIONS) {
    const snapshot = await firestore.collection(collection).get();
    counts[collection] = snapshot.size;
    for (const document of snapshot.docs) {
      assert.equal(document.data().isSample, true, `${document.ref.path} is sample`);
      assert.equal(document.data().published, true);
      // Saving a seeded document unchanged through its callable is a no-op: it is complete and valid.
      const result = await handlers[collection](
        await requestAs(EDITOR, { id: document.id, platform: "desktop" }),
        firestore,
      );
      assert.equal(result.changed, false, `${document.ref.path} passes validation unchanged`);
    }
  }
  assert.deepEqual(counts, { sports: 11, events: 9, colleges: 10, teams: 12, venues: 6 });
  assert.equal((await stored("events", "ev_khokho"))?.sportId, "kho_kho");
  assert.equal((await stored("events", "ev_khokho"))?.venueName, "Synthetic Athletics & Turf Oval");
});

// ---- Sports coordinators (#156) ----

test("a coordinator edits events and teams only for their sports, and nothing else in the catalogue", async () => {
  await seedOneOfEach();
  await upsertSportHandler(await requestAs(OWNER, sport({ id: "football", name: "Football", iconKey: "football" })), firestore);
  await upsertEventHandler(
    await requestAs(OWNER, event({ id: "ev_league", name: "Football League", sportId: "football", minTeamSize: 7, maxTeamSize: 11 })),
    firestore,
  );
  await assignSportCoordinatorHandler(
    await requestAs(OWNER, { sportId: "cricket", email: COORDINATOR, assign: true, platform: "desktop" }),
    firestore,
    auth,
  );
  sessions.delete(COORDINATOR);
  const auditCount = (await auditEntries()).length;
  const notCoordinated = (error: unknown) => {
    assert.ok(error instanceof HttpsError);
    assert.equal(error.code, "permission-denied");
    assert.equal((error.details as { reason?: string }).reason, "SPORT_NOT_COORDINATED");
    return true;
  };

  // Their sport: events and teams, new and existing.
  assert.equal((await upsertEventHandler(await requestAs(COORDINATOR, { id: "ev_t20", platform: "android", name: "T20 Cup 2027" }), firestore)).changed, true);
  assert.equal((await upsertEventHandler(await requestAs(COORDINATOR, event({ id: "ev_odi", name: "ODI Cup" })), firestore)).created, true);
  assert.equal((await upsertTeamHandler(await requestAs(COORDINATOR, { id: "team_t20_tiet", platform: "android", shortName: "TPT" }), firestore)).changed, true);
  assert.equal((await upsertTeamHandler(await requestAs(COORDINATOR, team({ id: "team_odi_tiet", eventId: "ev_odi" })), firestore)).created, true);

  // Another sport: creating, editing, or moving into or out of it.
  await assert.rejects(upsertEventHandler(await requestAs(COORDINATOR, { id: "ev_league", platform: "android", name: "League" }), firestore), notCoordinated);
  await assert.rejects(upsertEventHandler(await requestAs(COORDINATOR, event({ id: "ev_cup", name: "Cup", sportId: "football" })), firestore), notCoordinated);
  await assert.rejects(upsertEventHandler(await requestAs(COORDINATOR, { id: "ev_t20", platform: "android", sportId: "football" }), firestore), notCoordinated);
  await assert.rejects(upsertTeamHandler(await requestAs(COORDINATOR, team({ id: "team_league", eventId: "ev_league" })), firestore), notCoordinated);
  await assert.rejects(upsertTeamHandler(await requestAs(COORDINATOR, { id: "team_t20_tiet", platform: "android", eventId: "ev_league" }), firestore), notCoordinated);

  // Sports (scoring included), colleges and venues stay owner-only.
  for (const [handler, data] of [
    [upsertSportHandler, sport({ name: "Cricket T20" })],
    [upsertCollegeHandler, college({ name: "TIET" })],
    [upsertVenueHandler, venue({ name: "Main" })],
  ] as const) {
    await assert.rejects(handler(await requestAs(COORDINATOR, data), firestore), rejectsWith("permission-denied"));
  }
  assert.equal((await stored("events", "ev_league"))?.name, "Football League");
  assert.equal((await stored("teams", "team_t20_tiet"))?.eventId, "ev_t20");
  assert.equal((await auditEntries()).length, auditCount + 4);

  // They can read the whole catalogue to pick sports, colleges and venues.
  const listing = await listCatalogHandler(await requestAs(COORDINATOR, { collection: "sports" }), firestore);
  assert.deepEqual(listing.sports?.map((entry) => entry.id), ["cricket", "football"]);

  // Losing the sport ends it at once, even with the old token.
  await assignSportCoordinatorHandler(
    await requestAs(OWNER, { sportId: "cricket", email: COORDINATOR, assign: false, platform: "desktop" }),
    firestore,
    auth,
  );
  await assert.rejects(upsertEventHandler(await requestAs(COORDINATOR, { id: "ev_t20", platform: "android", name: "T20" }), firestore), notCoordinated);
});
