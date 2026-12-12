import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import {
  cancelAnnouncementHandler,
  previewMatchAnnouncementHandler,
  saveAnnouncementHandler,
  sendAnnouncementHandler,
} from "../src/announcements.js";
import { getAuditLogHandler } from "../src/audit.js";
import { listCatalogHandler } from "../src/catalog.js";
import { listCheckInSitesHandler, upsertCheckInSiteHandler } from "../src/checkins.js";
import { factCheckContentHandler, listContentHandler, upsertEraContentHandler } from "../src/content.js";
import { getScoringDefinitionsHandler } from "../src/coordinators.js";
import { getAdminMatchesHandler } from "../src/fixtures.js";
import { adjustPointsHandler, updatePointsConfigHandler } from "../src/points.js";
import { toAdminRequest, type AdminRequest } from "../src/roles.js";

/**
 * An ID token keeps its `owner` claim for up to an hour after the owner is demoted. Every admin
 * callable checks a token that says owner against the stored `adminUsers/{uid}` record (#156).
 */
const projectId = "demo-urja-functions";

let app: App;
let firestore: Firestore;

const ownerToken = (uid: string) => (data: unknown) => toAdminRequest(data, { uid, token: { role: "owner", email: `${uid}@example.test` } });
const stale = ownerToken("demoted");
const gone = ownerToken("revoked");
const real = ownerToken("owner");

type Call = [string, (request: AdminRequest<unknown>) => Promise<unknown>];
const noPush = { send: async () => "" } as never;

/** Callables a viewer may not use: a demoted owner (now viewer) is refused all of them. */
const ownerCalls: Call[] = [
  ["updatePointsConfig", (r) => updatePointsConfigHandler(r, firestore)],
  ["adjustPoints", (r) => adjustPointsHandler(r, firestore)],
  ["getAuditLog", (r) => getAuditLogHandler(r, firestore)],
  ["saveAnnouncement", (r) => saveAnnouncementHandler(r, firestore)],
  ["previewMatchAnnouncement", (r) => previewMatchAnnouncementHandler(r, firestore)],
  ["sendAnnouncement", (r) => sendAnnouncementHandler(r, firestore, noPush)],
  ["cancelAnnouncement", (r) => cancelAnnouncementHandler(r, firestore)],
  ["upsertCheckInSite", (r) => upsertCheckInSiteHandler(r, firestore)],
  ["upsertEraContent", (r) => upsertEraContentHandler(r, firestore)],
  ["factCheckContent", (r) => factCheckContentHandler(r, firestore)],
  ["listContent", (r) => listContentHandler(r, firestore)],
  ["listCatalog", (r) => listCatalogHandler(r, firestore)],
  ["getScoringDefinitions", (r) => getScoringDefinitionsHandler(r, firestore)],
];

/** Callables a viewer may use: the demoted owner gets them as the viewer they now are. */
const viewerCalls: Call[] = [
  ["listCheckInSites", (r) => listCheckInSitesHandler(r, firestore)],
  ["getAdminMatches", (r) => getAdminMatchesHandler(r, firestore)],
];

function isPermissionDenied(error: unknown): boolean {
  return error instanceof HttpsError && error.code === "permission-denied";
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST) throw new Error("Run with the emulators.");
  app = initializeApp({ projectId }, "owner-record-test");
  firestore = getFirestore(app);
});

beforeEach(async () => {
  await firestore.recursiveDelete(firestore.collection("adminUsers"));
  await firestore.collection("adminUsers").doc("owner").set({ role: "owner", active: true });
  await firestore.collection("adminUsers").doc("demoted").set({ role: "viewer", active: true });
  await firestore.collection("adminUsers").doc("revoked").set({ role: null, active: false });
});

after(async () => {
  await deleteApp(app);
});

test("a demoted owner's token is refused by every owner callable", async () => {
  for (const [name, call] of ownerCalls) {
    for (const request of [stale, gone]) {
      await assert.rejects(call(request({})), (error) => isPermissionDenied(error), `${name} must refuse a demoted owner`);
    }
  }
});

test("a demoted owner keeps only what their stored role allows", async () => {
  for (const [name, call] of viewerCalls) {
    await assert.doesNotReject(call(stale({})), `${name} must allow the viewer the owner became`);
    await assert.rejects(call(gone({})), (error) => isPermissionDenied(error), `${name} must refuse a revoked owner`);
  }
});

test("a stored owner still gets past the access check everywhere", async () => {
  for (const [name, call] of [...ownerCalls, ...viewerCalls]) {
    try {
      await call(real({}));
    } catch (error) {
      assert.ok(!isPermissionDenied(error), `${name} refused a stored owner: ${String(error)}`);
    }
  }
});
