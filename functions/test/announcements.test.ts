import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, Timestamp, type Firestore } from "firebase-admin/firestore";
import type { BatchResponse, MulticastMessage } from "firebase-admin/messaging";
import { HttpsError } from "firebase-functions/v2/https";
import {
  cancelAnnouncementHandler,
  istLabel,
  previewMatchAnnouncementHandler,
  saveAnnouncementHandler,
  sendAnnouncementHandler,
  sendDueAnnouncements,
} from "../src/announcements.js";
import { deviceWantsCategory, sendMatchNotification, type PushSender } from "../src/notifications.js";
import { toAdminRequest } from "../src/roles.js";

const projectId = "demo-urja-functions";
let app: App;
let firestore: Firestore;
let idToken: string;
let tokenUid: string;

/** A fake FCM that records every message it was asked to send. */
const sent: MulticastMessage[] = [];
const sender: PushSender = {
  async sendEachForMulticast(message: MulticastMessage) {
    sent.push(message);
    const responses = message.tokens.map((token) => ({ success: true, messageId: `sent-${token}` }));
    return { responses, successCount: responses.length, failureCount: 0 } satisfies BatchResponse;
  },
};
const sentTokens = () => sent.flatMap((message) => message.tokens).sort();

const organiser = (data: unknown) => toAdminRequest(data, { uid: "org-1", token: { role: "organiser", email: "org@example.test" } });
const scorer = (data: unknown) => toAdminRequest(data, { uid: "sc-1", token: { role: "scorer" } });
const T0 = Timestamp.fromMillis(Date.UTC(2027, 1, 19, 6, 0));

function rejects(code: string, field?: string) {
  return (error: unknown) => {
    assert.ok(error instanceof HttpsError, String(error));
    assert.equal(error.code, code, error.message);
    const details = error.details as { field?: string; reason?: string } | undefined;
    if (field) assert.equal(details?.field ?? details?.reason, field);
    return true;
  };
}

/** A device registered before T0, wanting [categories] (or every category when undefined). */
async function device(uid: string, token: string, categories?: string[], collegeId?: string) {
  await firestore.collection("users").doc(uid).set({ profileComplete: true, ...(collegeId ? { collegeId } : {}) }, { merge: true });
  await firestore.collection("users").doc(uid).collection("notificationDevices").doc(token).set({
    token, platform: "android", profileComplete: true, ...(categories ? { categories } : {}),
  });
}

async function save(fields: Record<string, unknown>) {
  return saveAnnouncementHandler(organiser({ platform: "desktop", title: "Gates open", body: "Gates open at 9 AM.", kind: "GENERAL", ...fields }), firestore);
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST) throw new Error("Run these tests with the Firestore emulator.");
  const authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST ?? "127.0.0.1:9099";
  const response = await fetch(`http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake-api-key`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email: `announcements-${Date.now()}@example.test`, password: "test-password", returnSecureToken: true }),
  });
  const body = (await response.json()) as { idToken: string; localId: string };
  idToken = body.idToken;
  tokenUid = body.localId;
  app = initializeApp({ projectId }, "announcement-tests");
  firestore = getFirestore(app);
});

beforeEach(async () => {
  sent.length = 0;
  for (const name of ["announcements", "announcementInbox", "notificationDeliveries", "users", "matches", "venues", "adminAuditLog"]) {
    const documents = await firestore.collection(name).listDocuments();
    await Promise.all(documents.map((document) => firestore.recursiveDelete(document)));
  }
});

after(async () => {
  await deleteApp(app);
});

test("devices without categories get everything; with categories only what they enabled", () => {
  assert.ok(deviceWantsCategory(undefined, "announcements"));
  assert.ok(deviceWantsCategory(["announcements"], "announcements"));
  assert.ok(!deviceWantsCategory(["matchStarting"], "announcements"));
  assert.ok(deviceWantsCategory([], null), "an emergency ignores preferences");
});

test("a sent announcement reaches only devices with its category enabled, once", async () => {
  await device("u_all", "t_all");
  await device("u_ann", "t_ann", ["announcements"]);
  await device("u_match", "t_match", ["matchStarting"]);
  await device("u_none", "t_none", []);

  const { id } = await save({});
  const first = await sendAnnouncementHandler(organiser({ platform: "desktop", id }), firestore, sender, () => Timestamp.now());
  assert.equal(first.status, "SENT");
  assert.equal(first.delivered, 2);
  assert.deepEqual(sentTokens(), ["t_all", "t_ann"]);
  assert.equal(sent[0].data?.announcementId, id);
  assert.equal(sent[0].data?.eventId, `announcement_${id}`);

  // Sending again is idempotent: nothing more is pushed.
  const again = await sendAnnouncementHandler(organiser({ platform: "desktop", id }), firestore, sender, () => Timestamp.now());
  assert.deepEqual([again.status, again.alreadySent, again.delivered, again.failed], ["SENT", true, 2, 0]);
  assert.equal(sent.length, 1);
  const stored = (await firestore.collection("announcements").doc(id).get()).data();
  assert.deepEqual([stored?.status, stored?.sentCount, stored?.approvedBy], ["SENT", 2, "org-1"]);
  // A sent announcement can't change.
  await assert.rejects(save({ id, title: "Changed" }), rejects("failed-precondition", "SENT"));

  // Match pushes honour categories too; an emergency reaches every device.
  sent.length = 0;
  await sendMatchNotification(firestore, sender, "m1", "evt-1", { category: "matchStarting", title: "t", body: "b" }, Timestamp.now());
  assert.deepEqual(sentTokens(), ["t_all", "t_match"]);
  sent.length = 0;
  const emergency = await save({ kind: "EMERGENCY", title: "Weather alert", body: "Move indoors now." });
  await sendAnnouncementHandler(organiser({ platform: "desktop", id: emergency.id }), firestore, sender, () => Timestamp.now());
  assert.deepEqual(sentTokens(), ["t_all", "t_ann", "t_match", "t_none"]);
});

test("audiences narrow the devices; inbox-only announcements push nothing", async () => {
  await device("u_tiet", "t_tiet", undefined, "col_tiet");
  await device("u_pec", "t_pec", undefined, "col_pec");
  const college = await save({ audience: { collegeIds: ["col_tiet"] } });
  await sendAnnouncementHandler(organiser({ platform: "desktop", id: college.id }), firestore, sender, () => Timestamp.now());
  assert.deepEqual(sentTokens(), ["t_tiet"]);
  // A targeted announcement goes to its recipients' private inboxes, not the shared collection.
  const tietInbox = await firestore.doc(`announcementInbox/u_tiet/items/${college.id}`).get();
  assert.deepEqual([tietInbox.get("title"), tietInbox.get("kind")], ["Gates open", "GENERAL"]);
  assert.equal((await firestore.doc(`announcementInbox/u_pec/items/${college.id}`).get()).exists, false);

  sent.length = 0;
  const people = await save({ audience: { uids: ["u_pec"] } });
  await sendAnnouncementHandler(organiser({ platform: "desktop", id: people.id }), firestore, sender, () => Timestamp.now());
  assert.deepEqual(sentTokens(), ["t_pec"]);
  assert.ok((await firestore.doc(`announcementInbox/u_pec/items/${people.id}`).get()).exists);

  sent.length = 0;
  const inbox = await save({ push: false });
  const result = await sendAnnouncementHandler(organiser({ platform: "desktop", id: inbox.id }), firestore, sender, () => Timestamp.now());
  assert.deepEqual([result.status, result.delivered, sent.length], ["SENT", 0, 0]);
  assert.equal((await firestore.collection("announcementInbox").listDocuments()).length, 2, "everyone-audience announcements need no inbox copies");
  await assert.rejects(save({ audience: { eventIds: ["ev1"] } }), rejects("invalid-argument", "audience"));
});

test("sendAt schedules; the scheduler sends it once when due; cancel stops a schedule", async () => {
  await device("u1", "t1");
  const later = Timestamp.fromMillis(Date.now() + 3_600_000);
  const scheduled = await save({ sendAt: later.toMillis() });
  const result = await sendAnnouncementHandler(organiser({ platform: "desktop", id: scheduled.id }), firestore, sender, () => Timestamp.now());
  assert.equal(result.status, "SCHEDULED");
  assert.equal(sent.length, 0);
  assert.equal((await sendDueAnnouncements(firestore, sender, Timestamp.now())).sent, 0, "not yet due");
  assert.equal((await sendDueAnnouncements(firestore, sender, Timestamp.fromMillis(later.toMillis() + 1))).sent, 1);
  assert.equal((await sendDueAnnouncements(firestore, sender, Timestamp.fromMillis(later.toMillis() + 2))).sent, 0, "sent once");
  assert.deepEqual(sentTokens(), ["t1"]);

  const other = await save({ sendAt: later.toMillis() });
  await sendAnnouncementHandler(organiser({ platform: "desktop", id: other.id }), firestore, sender, () => Timestamp.now());
  assert.equal((await cancelAnnouncementHandler(organiser({ platform: "desktop", id: other.id }), firestore)).status, "CANCELLED");
  assert.equal((await sendDueAnnouncements(firestore, sender, Timestamp.fromMillis(later.toMillis() + 1))).sent, 0);
  await assert.rejects(sendAnnouncementHandler(organiser({ platform: "desktop", id: other.id }), firestore, sender), rejects("failed-precondition", "CANCELLED"));

  const audits = (await firestore.collection("adminAuditLog").get()).docs.map((entry) => entry.get("action"));
  for (const action of ["saveAnnouncement", "sendAnnouncement", "cancelAnnouncement"]) assert.ok(audits.includes(action), action);
});

test("only owners and organisers manage announcements; fields are validated", async () => {
  await assert.rejects(saveAnnouncementHandler(scorer({ platform: "desktop", title: "Hello", body: "World!", kind: "GENERAL" }), firestore), rejects("permission-denied"));
  await assert.rejects(save({ title: "Hi" }), rejects("invalid-argument", "title"));
  await assert.rejects(save({ kind: "PARTY" }), rejects("invalid-argument", "kind"));
  await assert.rejects(save({ kind: "MATCH" }), rejects("invalid-argument", "matchId"));
  await assert.rejects(save({ kind: "MATCH", matchId: "nope" }), rejects("invalid-argument", "matchId"));
  await assert.rejects(save({ route: "Admin" }), rejects("invalid-argument", "route"));
  assert.equal((await save({ route: "VenueDetail:v_turf" })).status, "DRAFT");
});

test("match copy is built on the server in IST and needs a verified venue", async () => {
  await firestore.collection("matches").doc("m1").set({
    sport: "Hockey", stage: "Final", teamA: "TIET Patiala", teamAShort: "TIET", teamB: "GNDU Amritsar", teamBShort: "GNDU",
    venueId: "v_turf", kickoffAt: Timestamp.fromMillis(Date.UTC(2027, 1, 19, 11, 0)), status: "UPCOMING",
  });
  await assert.rejects(previewMatchAnnouncementHandler(organiser({ matchId: "m1" }), firestore), rejects("failed-precondition", "NO_VENUE_LOCATION"));
  await firestore.collection("venues").doc("v_turf").set({ name: "Hockey Turf", campusZone: "South Complex", lat: 30.35, lng: 76.36, published: true });
  const preview = await previewMatchAnnouncementHandler(organiser({ matchId: "m1" }), firestore);
  assert.equal(preview.title, "Hockey · Final: TIET vs GNDU");
  assert.equal(preview.body, "TIET Patiala vs GNDU Amritsar — Fri 19 Feb, 4:30 PM IST at Hockey Turf, South Complex.");
  assert.equal(istLabel(Date.UTC(2027, 1, 18, 19, 0)), "Fri 19 Feb, 12:30 AM IST", "IST, not the server's zone");
  await assert.rejects(previewMatchAnnouncementHandler(scorer({ matchId: "m1" }), firestore), rejects("permission-denied"));
});

test("Firestore rules: sent announcements readable; device categories validated", async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  const base = `http://${host}/v1/projects/${projectId}/databases/(default)/documents`;
  const auth = { Authorization: `Bearer ${idToken}`, "Content-Type": "application/json" };
  await firestore.collection("announcements").doc("a_sent").set({ status: "SENT", title: "Hi", audience: { all: true } });
  await firestore.collection("announcements").doc("a_draft").set({ status: "DRAFT", title: "Hi", audience: { all: true } });
  await firestore.collection("announcements").doc("a_targeted").set({ status: "SENT", title: "Hi", audience: { uids: [tokenUid, "someone"] } });
  assert.equal((await fetch(`${base}/announcements/a_sent`, { headers: auth })).status, 200);
  assert.equal((await fetch(`${base}/announcements/a_sent`)).status, 403, "signed out");
  assert.equal((await fetch(`${base}/announcements/a_draft`, { headers: auth })).status, 403);
  assert.equal((await fetch(`${base}/announcements/a_targeted`, { headers: auth })).status, 403, "a targeted one, and its uid list, stay private");
  await firestore.doc(`announcementInbox/${tokenUid}/items/a_targeted`).set({ title: "Hi" });
  await firestore.doc("announcementInbox/someone/items/a_targeted").set({ title: "Hi" });
  assert.equal((await fetch(`${base}/announcementInbox/${tokenUid}/items/a_targeted`, { headers: auth })).status, 200, "own inbox");
  assert.equal((await fetch(`${base}/announcementInbox/someone/items/a_targeted`, { headers: auth })).status, 403, "someone else's inbox");
  const write = await fetch(`${base}/announcements/a_new`, { method: "PATCH", headers: auth, body: JSON.stringify({ fields: { status: { stringValue: "SENT" } } }) });
  assert.equal(write.status, 403);

  await firestore.collection("users").doc(tokenUid).set({ profileComplete: true });
  const register = (fields: Record<string, unknown>) =>
    fetch(`${base}/users/${tokenUid}/notificationDevices/d1`, { method: "PATCH", headers: auth, body: JSON.stringify({ fields }) });
  const deviceFields = {
    token: { stringValue: "tok" }, platform: { stringValue: "android" }, profileComplete: { booleanValue: true },
  };
  const list = (...values: string[]) => ({ arrayValue: { values: values.map((value) => ({ stringValue: value })) } });
  assert.equal((await register(deviceFields)).status, 200, "categories stay optional");
  assert.equal((await register({ ...deviceFields, categories: list("matchStarting", "announcements") })).status, 200);
  assert.equal((await register({ ...deviceFields, categories: list("everything") })).status, 403);
  assert.equal((await register({ ...deviceFields, categories: { stringValue: "matchStarting" } })).status, 403);
});

test("a send that failed after pushing is finished by the next send or the scheduler, never pushed twice", async () => {
  await device("u1", "t1");
  const pushed = async (id: string, status: string, updatedAt?: Timestamp) => {
    await firestore.doc(`notificationDeliveries/announcement_${id}`).set({ status: "sent", delivered: 3, failed: 1, completedAt: T0 });
    await firestore.doc(`announcements/${id}`).update({ status, ...(updatedAt ? { updatedAt } : {}) });
  };

  // The push went out but marking SENT failed; the announcement went back to DRAFT. A re-send marks it SENT.
  const retried = await save({});
  await pushed(retried.id, "DRAFT");
  const result = await sendAnnouncementHandler(organiser({ platform: "desktop", id: retried.id }), firestore, sender, () => Timestamp.now());
  assert.deepEqual([result.status, result.alreadySent, result.delivered, result.failed, sent.length], ["SENT", true, 3, 1, 0]);
  const stored = (await firestore.doc(`announcements/${retried.id}`).get()).data();
  assert.deepEqual([stored?.status, stored?.sentCount, stored?.failedCount, stored?.sentAt?.toMillis()], ["SENT", 3, 1, T0.toMillis()]);

  // While a push is still in progress, a second send refuses and leaves it SENDING, uneditable.
  const busy = await save({});
  await firestore.doc(`notificationDeliveries/announcement_${busy.id}`).set({ status: "sending" });
  await firestore.doc(`announcements/${busy.id}`).update({ status: "SENDING" });
  await assert.rejects(sendAnnouncementHandler(organiser({ platform: "desktop", id: busy.id }), firestore, sender), rejects("failed-precondition", "SENDING"));
  assert.equal((await firestore.doc(`announcements/${busy.id}`).get()).get("status"), "SENDING");
  await assert.rejects(save({ id: busy.id, title: "Changed" }), rejects("failed-precondition", "SENDING"));

  // The scheduler finishes a send that died: SENT if it pushed, back to SCHEDULED or DRAFT if not.
  const old = Timestamp.fromMillis(Date.now() - 60 * 60 * 1000);
  const died = await save({ audience: { uids: ["u1"] } });
  await pushed(died.id, "SENDING", old);
  const unpushed = await save({ sendAt: Date.now() + 3_600_000 });
  await firestore.doc(`announcements/${unpushed.id}`).update({ status: "SENDING", updatedAt: old });
  const recent = await save({});
  await pushed(recent.id, "SENDING", Timestamp.now());
  await firestore.doc(`announcements/${busy.id}`).update({ updatedAt: old });
  const { recovered } = await sendDueAnnouncements(firestore, sender, Timestamp.now());
  assert.equal(recovered, 2);
  assert.equal((await firestore.doc(`announcements/${died.id}`).get()).get("status"), "SENT");
  assert.ok((await firestore.doc(`announcementInbox/u1/items/${died.id}`).get()).exists, "a targeted one reaches the inbox");
  assert.equal((await firestore.doc(`announcements/${unpushed.id}`).get()).get("status"), "SCHEDULED");
  assert.equal((await firestore.doc(`announcements/${recent.id}`).get()).get("status"), "SENDING", "a send still in progress is left alone");
  assert.equal((await firestore.doc(`announcements/${busy.id}`).get()).get("status"), "SENDING", "an interrupted push waits for a person");
  assert.equal(sent.length, 0);
});
