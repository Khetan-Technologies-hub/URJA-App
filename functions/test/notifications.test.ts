import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, Timestamp, type Firestore } from "firebase-admin/firestore";
import type { BatchResponse, MulticastMessage } from "firebase-admin/messaging";
import {
  matchNotificationForUpdate,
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
  for (const collectionName of ["matches", "notificationDeliveries", "users"]) {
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

  assert.equal(matchNotificationForUpdate(upcoming, live)?.category, "liveUpdates");
  assert.equal(matchNotificationForUpdate(live, scored)?.category, "liveUpdates");
  assert.equal(matchNotificationForUpdate(scored, completed)?.category, "resultsPosted");
  assert.equal(matchNotificationForUpdate(live, live), null);
});

test("15-minute reminders target enabled devices once", async () => {
  const now = new Date("2026-12-06T09:00:00Z");
  await firestore.collection("matches").doc("match-1").set({
    status: "UPCOMING",
    teamA: "North",
    teamB: "South",
    kickoffAt: Timestamp.fromDate(new Date(now.getTime() + 14 * 60_000 + 30_000)),
  });
  const enabledDevice = firestore
    .collection("users")
    .doc("athlete-1")
    .collection("notificationDevices")
    .doc("enabled");
  const disabledDevice = firestore
    .collection("users")
    .doc("athlete-2")
    .collection("notificationDevices")
    .doc("disabled");
  await enabledDevice.set({
    token: "enabled-token",
    categories: { matchStarting: true },
  });
  await disabledDevice.set({
    token: "disabled-token",
    categories: { matchStarting: false },
  });

  const sent: string[] = [];
  const testSender: PushSender = {
    async sendEachForMulticast(message: MulticastMessage) {
      sent.push(...message.tokens);
      return sender.sendEachForMulticast(message);
    },
  };
  await sendUpcomingMatchReminders(firestore, testSender, now);
  await sendUpcomingMatchReminders(firestore, testSender, now);

  assert.deepEqual(sent, ["enabled-token"]);
  const delivery = await firestore.collection("notificationDeliveries")
    .doc("scheduled_start_match-1")
    .get();
  assert.equal(delivery.get("status"), "sent");
  assert.equal(delivery.get("delivered"), 1);
});
