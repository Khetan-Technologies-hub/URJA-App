import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getAuth, type Auth } from "firebase-admin/auth";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { bootstrapOwner, setAdminRoleHandler } from "../src/admin.js";
import { upsertCollegeHandler } from "../src/catalog.js";
import {
  CONTENT_COLLECTIONS,
  factCheckContentHandler,
  listContentHandler,
  upsertEraContentHandler,
  upsertFestConfigHandler,
  upsertFutureChampionHandler,
  upsertHeritageSportHandler,
  upsertLegendHandler,
  upsertPastEditionHandler,
  upsertUdaanMilestoneHandler,
} from "../src/content.js";
import { toAdminRequest, type AdminRequest } from "../src/roles.js";

const projectId = "demo-urja-functions";
const password = "test-password";
const OWNER = "owner@example.test";
const EDITOR = "editor@example.test";
const CHECKER = "checker@example.test";
const SCORER = "scorer@example.test";
const READER = "reader@example.test";

let app: App;
let firestore: Firestore;
let auth: Auth;
let authHost: string;

async function signIn(email: string) {
  const response = await fetch(
    `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key`,
    { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ email, password, returnSecureToken: true }) },
  );
  const body = (await response.json()) as { idToken?: string; localId?: string };
  assert.ok(response.ok && body.idToken && body.localId);
  const claims = JSON.parse(Buffer.from(body.idToken.split(".")[1], "base64url").toString("utf8")) as Record<string, unknown>;
  return { uid: body.localId, idToken: body.idToken, claims };
}

async function requestAs(email: string, data: unknown): Promise<AdminRequest<unknown>> {
  const session = await signIn(email);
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

const legend = (extra: Record<string, unknown> = {}) => ({
  id: "leg_dhyanchand",
  platform: "desktop",
  name: "Major Dhyan Chand",
  sport: "Hockey",
  headline: "The Wizard of Hockey",
  story: "Three Olympic golds.",
  keyStats: ["3× Olympic Gold"],
  imageDescription: "Monogram DC",
  ...extra,
});

const fest = (extra: Record<string, unknown> = {}) => ({
  id: "current",
  platform: "desktop",
  editionLabel: "11TH EDITION • TIET",
  hostInstitution: "TIET Patiala",
  festStartAt: "2027-02-18T18:00:00+05:30",
  festEndAt: "2027-02-22T23:59:59+05:30",
  days: [
    { dayNumber: 1, date: "2027-02-18", era: "AADI" },
    { dayNumber: 2, date: "2027-02-19", era: "VIRASAT" },
  ],
  ...extra,
});

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore and Auth emulators.");
  }
  authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
  app = initializeApp({ projectId }, "content-tests");
  firestore = getFirestore(app);
  auth = getAuth(app);
});

beforeEach(async () => {
  for (const name of [...CONTENT_COLLECTIONS, "colleges", "sports", "adminUsers", "adminAuditLog"]) {
    const existing = await firestore.collection(name).get();
    await Promise.all(existing.docs.map((document) => document.ref.delete()));
  }
  assert.ok((await fetch(`http://${authHost}/emulator/v1/projects/${projectId}/accounts`, { method: "DELETE" })).ok);
  for (const email of [OWNER, EDITOR, CHECKER, SCORER, READER]) await auth.createUser({ email, password });
  await bootstrapOwner(firestore, auth, { email: OWNER, isSample: true });
  // Organisers are retired (#156), so the editor and checker are two owners; SCORER has no role.
  for (const [email, role] of [[EDITOR, "owner"], [CHECKER, "owner"]]) {
    await setAdminRoleHandler(await requestAs(OWNER, { email, role, platform: "desktop" }), firestore, auth);
  }
});

after(async () => {
  await deleteApp(app);
});

test("publishing needs a fact check by someone other than the last editor", async () => {
  await upsertLegendHandler(await requestAs(EDITOR, legend()), firestore);
  const publish = { id: "leg_dhyanchand", platform: "desktop", published: true };
  await assert.rejects(upsertLegendHandler(await requestAs(EDITOR, publish), firestore), rejectsWith("failed-precondition", "NOT_FACT_CHECKED"));
  // The editor can't check their own work.
  await assert.rejects(
    factCheckContentHandler(await requestAs(EDITOR, { collection: "legends", id: "leg_dhyanchand", contentVersion: 1, platform: "desktop" }), firestore),
    rejectsWith("failed-precondition", "SAME_PERSON"),
  );
  const checker = await signIn(CHECKER);
  const checked = await factCheckContentHandler(await requestAs(CHECKER, { collection: "legends", id: "leg_dhyanchand", contentVersion: 1, platform: "desktop" }), firestore);
  assert.equal(checked.factCheckedBy, checker.uid);
  // Now either of them may publish.
  const published = await upsertLegendHandler(await requestAs(EDITOR, publish), firestore);
  assert.equal(published.changed, true);
  const stored = (await firestore.collection("legends").doc("leg_dhyanchand").get()).data();
  assert.equal(stored?.published, true);
  assert.equal(stored?.factCheckedBy, checker.uid);

  // Editing the content again clears the check, so it can't stay published unchecked.
  await assert.rejects(
    upsertLegendHandler(await requestAs(EDITOR, { id: "leg_dhyanchand", platform: "desktop", headline: "Changed" }), firestore),
    rejectsWith("failed-precondition", "NOT_FACT_CHECKED"),
  );
  const unpublishAndEdit = await upsertLegendHandler(
    await requestAs(EDITOR, { id: "leg_dhyanchand", platform: "desktop", headline: "Changed", published: false }),
    firestore,
  );
  assert.equal(unpublishAndEdit.changed, true);
  const edited = await firestore.collection("legends").doc("leg_dhyanchand").get();
  assert.equal(edited.get("factCheckedBy"), null);
  assert.equal(edited.get("contentVersion"), 2);

  const actions = (await firestore.collection("adminAuditLog").where("target", "==", "legends/leg_dhyanchand").get()).docs.map((d) => d.get("action")).sort();
  assert.deepEqual(actions, ["factCheckContent", "upsertLegend", "upsertLegend", "upsertLegend"]);
});

test("a fact check applies only to the version the checker read", async () => {
  await upsertLegendHandler(await requestAs(EDITOR, legend()), firestore);
  const read = await listContentHandler(await requestAs(CHECKER, { collection: "legends" }), firestore);
  const versionRead = read.legends?.[0].contentVersion;
  assert.equal(versionRead, 1);
  // The editor changes the text while the checker is reading the old version.
  await upsertLegendHandler(await requestAs(EDITOR, { id: "leg_dhyanchand", platform: "desktop", headline: "Changed" }), firestore);
  await assert.rejects(
    factCheckContentHandler(await requestAs(CHECKER, { collection: "legends", id: "leg_dhyanchand", contentVersion: versionRead, platform: "desktop" }), firestore),
    rejectsWith("failed-precondition", "STALE"),
  );
  await assert.rejects(
    factCheckContentHandler(await requestAs(CHECKER, { collection: "legends", id: "leg_dhyanchand", platform: "desktop" }), firestore),
    rejectsWith("invalid-argument", "contentVersion"),
  );
  // Publishing and reordering don't change the version.
  await factCheckContentHandler(await requestAs(CHECKER, { collection: "legends", id: "leg_dhyanchand", contentVersion: 2, platform: "desktop" }), firestore);
  await upsertLegendHandler(await requestAs(EDITOR, { id: "leg_dhyanchand", platform: "desktop", published: true, sortOrder: 5 }), firestore);
  assert.equal((await firestore.collection("legends").doc("leg_dhyanchand").get()).get("contentVersion"), 2);
});

test("marking published content as real or sample needs a new check", async () => {
  await upsertLegendHandler(await requestAs(EDITOR, legend({ isSample: true })), firestore);
  await factCheckContentHandler(await requestAs(CHECKER, { collection: "legends", id: "leg_dhyanchand", contentVersion: 1, platform: "desktop" }), firestore);
  await upsertLegendHandler(await requestAs(EDITOR, { id: "leg_dhyanchand", platform: "desktop", published: true }), firestore);
  await assert.rejects(
    upsertLegendHandler(await requestAs(EDITOR, { id: "leg_dhyanchand", platform: "desktop", isSample: false }), firestore),
    rejectsWith("failed-precondition", "NOT_FACT_CHECKED"),
  );
});

test("changing the minimum app version keeps published fest settings live", async () => {
  await upsertFestConfigHandler(await requestAs(EDITOR, fest()), firestore);
  await factCheckContentHandler(await requestAs(CHECKER, { collection: "festConfig", id: "current", contentVersion: 1, platform: "desktop" }), firestore);
  await upsertFestConfigHandler(await requestAs(EDITOR, { id: "current", platform: "desktop", published: true }), firestore);
  const bumped = await upsertFestConfigHandler(
    await requestAs(EDITOR, { id: "current", platform: "desktop", minAppVersion: { android: "1.2.0", ios: "1.2.0" } }),
    firestore,
  );
  assert.equal(bumped.changed, true);
  const stored = await firestore.collection("festConfig").doc("current").get();
  assert.equal(stored.get("published"), true);
  assert.equal(stored.get("contentVersion"), 1);
  assert.equal(stored.get("factCheckedBy"), (await signIn(CHECKER)).uid);
  // The fest dates are facts: changing them still needs a new check.
  await assert.rejects(
    upsertFestConfigHandler(await requestAs(EDITOR, { id: "current", platform: "desktop", editionLabel: "12TH EDITION" }), firestore),
    rejectsWith("failed-precondition", "NOT_FACT_CHECKED"),
  );
});

test("fact-check fields can't be sent, and only owners and organisers write content", async () => {
  await assert.rejects(upsertLegendHandler(await requestAs(EDITOR, legend({ factCheckedBy: "me" })), firestore), rejectsWith("invalid-argument", "factCheckedBy"));
  await assert.rejects(upsertLegendHandler(await requestAs(EDITOR, legend({ contentVersion: 9 })), firestore), rejectsWith("invalid-argument", "contentVersion"));
  await assert.rejects(upsertLegendHandler(await requestAs(SCORER, legend()), firestore), rejectsWith("permission-denied"));
  await assert.rejects(factCheckContentHandler(await requestAs(SCORER, { collection: "legends", id: "x", contentVersion: 1, platform: "desktop" }), firestore), rejectsWith("permission-denied"));
  await assert.rejects(listContentHandler(await requestAs(READER, {}), firestore), rejectsWith("permission-denied"));
});

test("fest settings are one document with a valid window and consecutive days", async () => {
  await upsertFestConfigHandler(await requestAs(EDITOR, fest()), firestore);
  await assert.rejects(upsertFestConfigHandler(await requestAs(EDITOR, fest({ id: "next" })), firestore), rejectsWith("invalid-argument", "id"));
  await assert.rejects(upsertFestConfigHandler(await requestAs(EDITOR, { id: "current", platform: "desktop", festEndAt: "2027-02-17T00:00:00+05:30" }), firestore), rejectsWith("invalid-argument", "festEndAt"));
  await assert.rejects(
    upsertFestConfigHandler(await requestAs(EDITOR, { id: "current", platform: "desktop", days: [{ dayNumber: 2, date: "2027-02-18", era: "AADI" }] }), firestore),
    rejectsWith("invalid-argument", "days[0].dayNumber"),
  );
  await assert.rejects(
    upsertFestConfigHandler(await requestAs(EDITOR, { id: "current", platform: "desktop", days: [{ dayNumber: 1, date: "2027-03-01", era: "AADI" }] }), firestore),
    rejectsWith("invalid-argument", "days[0].date"),
  );
  await assert.rejects(
    upsertFestConfigHandler(
      await requestAs(EDITOR, {
        id: "current",
        platform: "desktop",
        days: [{ dayNumber: 1, date: "2027-02-18", era: "AADI" }, { dayNumber: 2, date: "2027-02-20", era: "VIRASAT" }],
      }),
      firestore,
    ),
    rejectsWith("invalid-argument", "days[1].date"),
  );
  const stored = (await firestore.collection("festConfig").doc("current").get()).data();
  assert.equal(stored?.timezone, "Asia/Kolkata");
  assert.equal(stored?.days.length, 2);
});

test("era content, heritage, editions, milestones and champions validate their fields", async () => {
  await upsertEraContentHandler(await requestAs(EDITOR, { id: "aadi", platform: "desktop", heroTitle: "Opening Ceremony", primaryCta: "TICKET", rewardText: "+150 Check-In" }), firestore);
  await assert.rejects(upsertEraContentHandler(await requestAs(EDITOR, { id: "modern", platform: "desktop", heroTitle: "X", primaryCta: "NONE" }), firestore), rejectsWith("invalid-argument", "id"));
  await assert.rejects(
    upsertEraContentHandler(await requestAs(EDITOR, { id: "vijay", platform: "desktop", heroTitle: "X", primaryCta: "NONE", heroMatchId: "m1", heroVenueText: "Ground" }), firestore),
    rejectsWith("invalid-argument", "heroVenueText"),
  );
  await assert.rejects(
    upsertEraContentHandler(await requestAs(EDITOR, { id: "vijay", platform: "desktop", heroTitle: "X", primaryCta: "NONE", heroMatchId: "missing" }), firestore),
    rejectsWith("invalid-argument", "heroMatchId"),
  );
  await assert.rejects(
    upsertHeritageSportHandler(await requestAs(EDITOR, { id: "h1", platform: "desktop", era: "UDAAN", name: "Kho", summary: "S", urjaFormatAndRules: ["R"], iconKey: "khokho" }), firestore),
    rejectsWith("invalid-argument", "era"),
  );
  await assert.rejects(
    upsertHeritageSportHandler(await requestAs(EDITOR, { id: "h1", platform: "desktop", era: "AADI", name: "Kho", summary: "S", urjaFormatAndRules: ["R"], iconKey: "khokho", linkedSportId: "missing" }), firestore),
    rejectsWith("invalid-argument", "linkedSportId"),
  );
  await assert.rejects(upsertPastEditionHandler(await requestAs(EDITOR, { id: "2026", platform: "desktop", year: 2025 }), firestore), rejectsWith("invalid-argument", "year"));
  await upsertCollegeHandler(await requestAs(EDITOR, { id: "col_tiet", platform: "desktop", name: "TIET Patiala", shortName: "TIET", city: "Patiala" }), firestore);
  await upsertPastEditionHandler(await requestAs(EDITOR, { id: "2026", platform: "desktop", year: 2026, championCollegeId: "col_tiet" }), firestore);
  await upsertUdaanMilestoneHandler(await requestAs(EDITOR, { id: "ms1", platform: "desktop", year: "2019", title: "Floodlights", detail: "First night games." }), firestore);
  await upsertFutureChampionHandler(await requestAs(EDITOR, { id: "fc1", platform: "desktop", name: "Asha", discipline: "Athletics", achievement: "State 400m record." }), firestore);

  const all = await listContentHandler(await requestAs(CHECKER, {}), firestore);
  assert.deepEqual(Object.keys(all).sort(), [...CONTENT_COLLECTIONS].sort());
  assert.equal(all.pastEditions?.[0].id, "2026");
  assert.equal(all.eraContent?.[0].published, false);
});

test("the demo content passes every rule", async () => {
  const demo = JSON.parse(readFileSync(fileURLToPath(new URL("../../scripts/sample-content.json", import.meta.url)), "utf8"));
  for (const sport of demo.heritageSports) {
    const { linkedSportName: _name, ...fields } = sport;
    await upsertHeritageSportHandler(await requestAs(EDITOR, { ...fields, platform: "desktop" }), firestore);
  }
  for (const item of demo.legends) await upsertLegendHandler(await requestAs(EDITOR, { ...item, platform: "desktop" }), firestore);
  for (const item of demo.udaanMilestones) await upsertUdaanMilestoneHandler(await requestAs(EDITOR, { ...item, platform: "desktop" }), firestore);
  for (const item of demo.futureChampions) await upsertFutureChampionHandler(await requestAs(EDITOR, { ...item, platform: "desktop" }), firestore);
  for (const { championCollege: _c, runnerUpCollege: _r, ...item } of demo.pastEditions) {
    await upsertPastEditionHandler(await requestAs(EDITOR, { ...item, id: String(item.year), platform: "desktop" }), firestore);
  }
  assert.equal((await firestore.collection("heritageSports").get()).size, 9);
  assert.equal((await firestore.collection("legends").get()).size, 8);
});

test("Firestore rules: signed-in users read published content, drafts are hidden, no client writes", async () => {
  await upsertLegendHandler(await requestAs(EDITOR, legend()), firestore);
  await upsertLegendHandler(await requestAs(EDITOR, legend({ id: "leg_draft" })), firestore);
  await factCheckContentHandler(await requestAs(CHECKER, { collection: "legends", id: "leg_dhyanchand", contentVersion: 1, platform: "desktop" }), firestore);
  await upsertLegendHandler(await requestAs(CHECKER, { id: "leg_dhyanchand", platform: "desktop", published: true }), firestore);

  const host = process.env.FIRESTORE_EMULATOR_HOST;
  const base = `http://${host}/v1/projects/${projectId}/databases/(default)/documents/legends`;
  const { idToken } = await signIn(READER);
  const headers = { Authorization: `Bearer ${idToken}` };
  assert.equal((await fetch(`${base}/leg_dhyanchand`, { headers })).status, 200);
  assert.equal((await fetch(`${base}/leg_draft`, { headers })).status, 403);
  assert.equal((await fetch(`${base}/leg_dhyanchand`)).status, 403);
  const write = await fetch(`${base}/leg_dhyanchand`, {
    method: "PATCH",
    headers: { ...headers, "Content-Type": "application/json" },
    body: JSON.stringify({ fields: { headline: { stringValue: "Hacked" } } }),
  });
  assert.equal(write.status, 403);
});

test("the content seed refuses to run without the emulator", () => {
  const { FIRESTORE_EMULATOR_HOST: _host, ...env } = process.env;
  const script = fileURLToPath(new URL("../../scripts/seed-content-sample.mjs", import.meta.url));
  const run = spawnSync(process.execPath, [script], { env, encoding: "utf8" });
  assert.notEqual(run.status, 0);
  assert.match(run.stderr, /FIRESTORE_EMULATOR_HOST is not set/);
});
