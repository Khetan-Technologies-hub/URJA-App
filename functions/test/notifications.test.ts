import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, Timestamp, type Firestore } from "firebase-admin/firestore";
import type { BatchResponse, MulticastMessage } from "firebase-admin/messaging";
import {
  claimLiveUpdateSlot,
  DEFAULT_LIVE_UPDATE_MIN_INTERVAL_SEC,
  matchNotificationForUpdate,
  sendMatchNotification,
  sendUpcomingMatchReminders,
  type PushSender,
} from "../src/notifications.js";

const projectId = "demo-urja-functions";
let app: App;
let firestore: Firestore;

const sender: PushSender = {
  async sendEachForMulticast(message: MulticastMessage) {
    const responses = message.tokens.map((token) => ({
      success: true,
      messageId: `sent-${token}`,
    }));
    return {
      responses,
      successCount: responses.length,
      failureCount: 0,
    } satisfies BatchResponse;
  },
};

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore emulator.");
  }
  app = initializeApp({ projectId }, "notification-tests");
  firestore = getFirestore(app);
});

beforeEach(async () => {
  const devices = await firestore.collectionGroup("notificationDevices").get();
  await Promise.all(devices.docs.map((device) => device.ref.delete()));
  for (const collectionName of [
    "config",
    "matches",
    "notificationDeliveries",
    "notificationThrottle",
    "users",
  ]) {
    const existing = await firestore.collection(collectionName).get();
    await Promise.all(existing.docs.map((document) => document.ref.delete()));
  }
});

after(async () => {
  await deleteApp(app);
});

test("match transitions select live-score and result categories", () => {
  const upcoming = {
    status: "UPCOMING",
    teamA: "North",
    teamB: "South",
    scoreA: "0",
    scoreB: "0",
  };
  const live = { ...upcoming, status: "LIVE" };
  const scored = { ...live, scoreA: "1" };
  const completed = { ...scored, status: "COMPLETED" };

  const notified = { ...scored, liveNotifyRequestedAt: Timestamp.fromMillis(1_000) };

  assert.equal(matchNotificationForUpdate(upcoming, live)?.category, "liveUpdates");
  assert.equal(matchNotificationForUpdate(upcoming, live)?.throttled, false);
  // A score change without notify sends no push.
  assert.equal(matchNotificationForUpdate(live, scored), null);
  assert.equal(matchNotificationForUpdate(live, notified)?.category, "liveUpdates");
  assert.equal(matchNotificationForUpdate(live, notified)?.throttled, true);
  assert.equal(matchNotificationForUpdate(live, notified)?.body, "Score: 1 - 0");
  // The same marker on a later write is not a new request.
  assert.equal(
    matchNotificationForUpdate(notified, {
      ...notified,
      scoreB: "1",
      liveNotifyRequestedAt: Timestamp.fromMillis(1_000),
    }),
    null,
  );
  assert.equal(matchNotificationForUpdate(scored, completed)?.category, "resultsPosted");
  assert.equal(matchNotificationForUpdate(notified, { ...notified, status: "COMPLETED" })?.throttled, false);
  assert.equal(matchNotificationForUpdate(live, live), null);
});

test("live-update pushes are limited per match by the default interval", async () => {
  assert.equal(DEFAULT_LIVE_UPDATE_MIN_INTERVAL_SEC, 300);
  const start = 1_800_000_000_000;
  const at = (seconds: number) => Timestamp.fromMillis(start + seconds * 1000);

  assert.equal(await claimLiveUpdateSlot(firestore, "match-1", "e1", at(0)), true);
  assert.equal(await claimLiveUpdateSlot(firestore, "match-1", "e2", at(120)), false);
  // Another match has its own interval.
  assert.equal(await claimLiveUpdateSlot(firestore, "match-2", "e3", at(120)), true);
  assert.equal(await claimLiveUpdateSlot(firestore, "match-1", "e4", at(299)), false);
  assert.equal(await claimLiveUpdateSlot(firestore, "match-1", "e5", at(300)), true);
  // A retry of the event that holds the slot may still send.
  assert.equal(await claimLiveUpdateSlot(firestore, "match-1", "e5", at(300)), true);
  assert.equal(await claimLiveUpdateSlot(firestore, "match-1", "e6", at(301)), false);
});

test("live-update push interval comes from config/notifications", async () => {
  const start = 1_800_000_000_000;
  const at = (seconds: number) => Timestamp.fromMillis(start + seconds * 1000);
  const config = firestore.collection("config").doc("notifications");

  await config.set({ liveUpdateMinIntervalSec: 60 });
  assert.equal(await claimLiveUpdateSlot(firestore, "match-1", "e1", at(0)), true);
  assert.equal(await claimLiveUpdateSlot(firestore, "match-1", "e2", at(59)), false);
  assert.equal(await claimLiveUpdateSlot(firestore, "match-1", "e3", at(60)), true);

  // An invalid value falls back to the default.
  await config.set({ liveUpdateMinIntervalSec: "soon" });
  assert.equal(await claimLiveUpdateSlot(firestore, "match-1", "e4", at(200)), false);
  assert.equal(await claimLiveUpdateSlot(firestore, "match-1", "e5", at(360)), true);
});

test("15-minute reminders target completed profiles once", async () => {
  const completedDevice = firestore
    .collection("users")
    .doc("athlete-1")
    .collection("notificationDevices")
    .doc("enabled");
  const incompleteDevice = firestore
    .collection("users")
    .doc("athlete-2")
    .collection("notificationDevices")
    .doc("disabled");
  await completedDevice.set({
    token: "enabled-token",
    profileComplete: true,
  });
  await incompleteDevice.set({
    token: "incomplete-token",
    profileComplete: false,
  });
  const reminderTime = new Date(Date.now() + 60_000);
  await firestore.collection("matches").doc("match-1").set({
    status: "UPCOMING",
    teamA: "North",
    teamB: "South",
    kickoffAt: Timestamp.fromDate(new Date(reminderTime.getTime() + 14 * 60_000 + 30_000)),
  });

  const sent: string[] = [];
  const testSender: PushSender = {
    async sendEachForMulticast(message: MulticastMessage) {
      sent.push(...message.tokens);
      return sender.sendEachForMulticast(message);
    },
  };
  await sendUpcomingMatchReminders(firestore, testSender, reminderTime);
  await sendUpcomingMatchReminders(firestore, testSender, reminderTime);

  assert.deepEqual(sent, ["enabled-token"]);
  const delivery = await firestore.collection("notificationDeliveries")
    .doc("scheduled_start_match-1")
    .get();
  assert.equal(delivery.get("status"), "sent");
  assert.equal(delivery.get("delivered"), 1);
});

test("match events that predate a device registration are not delivered", async () => {
  const device = firestore
    .collection("users")
    .doc("athlete-1")
    .collection("notificationDevices")
    .doc("device-1");
  await device.set({ token: "new-device-token", profileComplete: true });

  const sent: string[] = [];
  const testSender: PushSender = {
    async sendEachForMulticast(message: MulticastMessage) {
      sent.push(...message.tokens);
      return sender.sendEachForMulticast(message);
    },
  };
  await sendMatchNotification(
    firestore,
    testSender,
    "match-1",
    "old-match-event",
    {
      category: "liveUpdates",
      title: "Match is live",
      body: "North vs South has started.",
    },
    Timestamp.fromDate(new Date(0)),
  );

  assert.deepEqual(sent, []);
});
