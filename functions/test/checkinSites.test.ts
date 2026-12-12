import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import {
  getVenueCheckInHandler,
  listCheckInSitesHandler,
  readSite,
  sampleSitesAllowed,
  upsertCheckInSiteHandler,
} from "../src/checkins.js";
import { toAdminRequest } from "../src/roles.js";

const projectId = "demo-urja-functions";
let app: App;
let firestore: Firestore;

const as = (role: string, data: unknown) => toAdminRequest(data, { uid: `${role}-1`, token: { role, email: `${role}@example.test` } });
const site = { platform: "desktop", sportId: "hockey", lat: 30.3564, lng: 76.3647, radiusMeters: 150, minStayMinutes: 20 };

function rejects(code: string, field?: string) {
  return (error: unknown) => {
    assert.ok(error instanceof HttpsError, String(error));
    assert.equal(error.code, code, error.message);
    if (field) assert.equal((error.details as { field?: string } | undefined)?.field, field);
    return true;
  };
}

before(() => {
  if (!process.env.FIRESTORE_EMULATOR_HOST) throw new Error("Run these tests with the Firestore emulator.");
  app = initializeApp({ projectId }, "checkin-site-tests");
  firestore = getFirestore(app);
});

beforeEach(async () => {
  for (const name of ["checkInSites", "sports", "matches", "adminAuditLog", "checkIns"]) {
    const documents = await firestore.collection(name).listDocuments();
    await Promise.all(documents.map((document) => firestore.recursiveDelete(document)));
  }
  await firestore.collection("sports").doc("hockey").set({ name: "Hockey", published: true });
  await firestore.collection("matches").doc("m_live").set({ sport: "Hockey", status: "LIVE", sportId: "hockey" });
  // A token that says owner is checked against the stored record (#156).
  await firestore.collection("adminUsers").doc("owner-1").set({ role: "owner", active: true });
});

after(async () => {
  await deleteApp(app);
});

test("valid settings from an organiser open check-in for the sport's live match", async () => {
  const fan = { data: { matchId: "m_live" }, auth: { uid: "fan-1" } };
  assert.deepEqual(await getVenueCheckInHandler(fan, firestore), { state: "NOT_OPEN" });

  const saved = await upsertCheckInSiteHandler(as("organiser", site), firestore);
  assert.deepEqual(saved, { sportId: "hockey", lat: 30.3564, lng: 76.3647, radiusMeters: 150, minStayMinutes: 20, isSample: false });
  const stored = (await firestore.collection("checkInSites").doc("hockey").get()).data();
  assert.equal(stored?.isSample, false);
  assert.ok(stored?.updatedAt, "updatedAt is set");

  assert.deepEqual(await getVenueCheckInHandler(fan, firestore), { state: "AVAILABLE", minStayMinutes: 20, radiusMeters: 150 });

  const audit = (await firestore.collection("adminAuditLog").get()).docs.map((entry) => entry.data());
  assert.equal(audit.length, 1);
  assert.equal(audit[0].action, "upsertCheckInSite");
  assert.equal(audit[0].target, "checkInSites/hockey");
});

test("out-of-range values and unknown sports are rejected without a write", async () => {
  for (const [field, value] of [
    ["lat", 91], ["lng", -181], ["radiusMeters", 24], ["radiusMeters", 2001], ["radiusMeters", 100.5],
    ["minStayMinutes", -1], ["minStayMinutes", 481], ["lat", "30"],
  ] as const) {
    await assert.rejects(upsertCheckInSiteHandler(as("organiser", { ...site, [field]: value }), firestore), rejects("invalid-argument", field));
  }
  await assert.rejects(upsertCheckInSiteHandler(as("organiser", { ...site, sportId: "polo" }), firestore), rejects("invalid-argument", "sportId"));
  await assert.rejects(upsertCheckInSiteHandler(as("organiser", { ...site, platform: undefined }), firestore), rejects("invalid-argument"));
  assert.equal((await firestore.collection("checkInSites").get()).size, 0);
  assert.equal((await firestore.collection("adminAuditLog").get()).size, 0);
});

test("only owners and organisers write; every staff role lists", async () => {
  for (const role of ["scorer", "desk", "viewer"]) {
    await assert.rejects(upsertCheckInSiteHandler(as(role, site), firestore), rejects("permission-denied"));
  }
  await assert.rejects(upsertCheckInSiteHandler(toAdminRequest(site, null), firestore), rejects("unauthenticated"));
  await upsertCheckInSiteHandler(as("owner", site), firestore);
  await firestore.collection("checkInSites").doc("cricket").set({ lat: 30, lng: 76, radiusMeters: 100, minStayMinutes: 0, isSample: true });

  const listed = await listCheckInSitesHandler(as("viewer", {}), firestore);
  const bySport = Object.fromEntries(listed.sites.map((entry) => [entry.sportId, entry]));
  assert.equal(bySport.hockey.isSample, false);
  assert.equal(bySport.hockey.active, true);
  assert.equal(bySport.cricket.isSample, true);
  assert.equal(bySport.cricket.active, true, "samples open check-in in the emulator");

  await firestore.collection("checkInSites").doc("kabaddi").set({ lat: "30", lng: 76, radiusMeters: 100, minStayMinutes: 0 });
  const malformed = (await listCheckInSitesHandler(as("viewer", {}), firestore)).sites.find((entry) => entry.sportId === "kabaddi");
  assert.equal(malformed?.lat, null, "a non-number is listed as null");
  assert.equal(malformed?.lng, 76);
  assert.equal(malformed?.active, false);
  await assert.rejects(listCheckInSitesHandler(toAdminRequest({}, null), firestore), rejects("unauthenticated"));
});

test("sample sites count as not configured in a production project", () => {
  const sample = { lat: 30, lng: 76, radiusMeters: 100, minStayMinutes: 0, isSample: true };
  assert.equal(readSite(sample, false), null);
  assert.ok(readSite({ ...sample, isSample: false }, false));
  assert.ok(readSite(sample, true));
  assert.equal(sampleSitesAllowed({ GCLOUD_PROJECT: "urja-2027" }), false);
  assert.equal(sampleSitesAllowed({ GCLOUD_PROJECT: "demo-urja" }), true);
  assert.equal(sampleSitesAllowed({ GCLOUD_PROJECT: "urja-2027", FUNCTIONS_EMULATOR: "true" }), true);
});
