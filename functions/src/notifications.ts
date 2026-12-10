import { FieldValue, Timestamp, type Firestore } from "firebase-admin/firestore";
import type { BatchResponse, MulticastMessage } from "firebase-admin/messaging";
import { logger } from "firebase-functions";

/**
 * Categories a device can opt into (#108). A device doc may carry `categories`, the list of
 * categories it wants; one without the field (older apps) gets every category.
 */
export const DEVICE_CATEGORIES = [
  "matchStarting",
  "liveUpdates",
  "resultsPosted",
  "liveStreams",
  "pointsAwarded",
  "announcements",
] as const;
export type NotificationCategory = (typeof DEVICE_CATEGORIES)[number];

/** Whether a device wants [category]; `null` (emergencies) reaches every device. */
export function deviceWantsCategory(categories: unknown, category: NotificationCategory | null): boolean {
  if (category === null || !Array.isArray(categories)) return true;
  return categories.includes(category);
}
export type MatchNotification = {
  category: NotificationCategory;
  title: string;
  body: string;
};
export interface PushSender {
  sendEachForMulticast(message: MulticastMessage): Promise<BatchResponse>;
}

/** A push chosen for a match write. `throttled` pushes are limited per match by `claimLiveUpdateSlot`. */
export type MatchNotificationDecision = MatchNotification & { throttled: boolean };

/** Used when `config/notifications.liveUpdateMinIntervalSec` is missing or invalid. */
export const DEFAULT_LIVE_UPDATE_MIN_INTERVAL_SEC = 300;

type MatchStatus = "UPCOMING" | "LIVE" | "COMPLETED";
type MatchSnapshot = {
  status: MatchStatus;
  teamA: string;
  teamB: string;
  scoreA: string;
  scoreB: string;
};

export function matchNotificationForUpdate(
  beforeValue: Record<string, unknown>,
  afterValue: Record<string, unknown>,
): MatchNotificationDecision | null {
  const before = readMatchSnapshot(beforeValue);
  const after = readMatchSnapshot(afterValue);
  if (!before || !after) return null;

  if (before.status === "UPCOMING" && after.status === "LIVE") {
    return {
      category: "liveUpdates",
      title: "Match is live",
      body: `${after.teamA} vs ${after.teamB} has started.`,
      throttled: false,
    };
  }
  // Live updates push only when the scorer asked: `publishMatchUpdate` writes a fresh
  // `liveNotifyRequestedAt` for each `notify: true` request.
  if (
    before.status === "LIVE" &&
    after.status === "LIVE" &&
    afterValue.liveNotifyRequestedAt !== undefined &&
    !sameMarker(beforeValue.liveNotifyRequestedAt, afterValue.liveNotifyRequestedAt)
  ) {
    const clock =
      typeof afterValue.clockOrDetail === "string" ? afterValue.clockOrDetail.trim() : "";
    return {
      category: "liveUpdates",
      title: `${after.teamA} vs ${after.teamB} — live update`,
      body: `Score: ${after.scoreA} - ${after.scoreB}${clock ? ` · ${clock}` : ""}`,
      throttled: true,
    };
  }
  if (before.status !== "COMPLETED" && after.status === "COMPLETED") {
    return {
      category: "resultsPosted",
      title: "Final result posted",
      body: `${after.teamA} ${after.scoreA} - ${after.scoreB} ${after.teamB}`,
      throttled: false,
    };
  }
  return null;
}

function sameMarker(before: unknown, after: unknown): boolean {
  if (before instanceof Timestamp && after instanceof Timestamp) return before.isEqual(after);
  return before === after;
}

/**
 * Reserves the match's live-update push slot. Returns false when the last live-update push for
 * this match was less than `config/notifications.liveUpdateMinIntervalSec` before `now`.
 * A retry of the event that already holds the slot claims it again.
 */
export async function claimLiveUpdateSlot(
  firestore: Firestore,
  matchId: string,
  eventId: string,
  now: Timestamp,
): Promise<boolean> {
  const configRef = firestore.collection("config").doc("notifications");
  const throttleRef = firestore.collection("notificationThrottle").doc(matchId);
  return firestore.runTransaction(async (transaction) => {
    const [config, throttle] = await Promise.all([
      transaction.get(configRef),
      transaction.get(throttleRef),
    ]);
    const configured = config.get("liveUpdateMinIntervalSec");
    const intervalSec =
      typeof configured === "number" && Number.isFinite(configured) && configured >= 0
        ? configured
        : DEFAULT_LIVE_UPDATE_MIN_INTERVAL_SEC;
    if (throttle.get("lastEventId") === eventId) return true;
    const last = throttle.get("lastLiveUpdatePushAt");
    if (last instanceof Timestamp && now.toMillis() - last.toMillis() < intervalSec * 1000) {
      return false;
    }
    transaction.set(throttleRef, { matchId, lastEventId: eventId, lastLiveUpdatePushAt: now });
    return true;
  });
}

function readMatchSnapshot(value: Record<string, unknown>): MatchSnapshot | null {
  if (
    (value.status !== "UPCOMING" && value.status !== "LIVE" && value.status !== "COMPLETED") ||
    typeof value.teamA !== "string" ||
    typeof value.teamB !== "string" ||
    typeof value.scoreA !== "string" ||
    typeof value.scoreB !== "string"
  ) {
    return null;
  }
  return {
    status: value.status,
    teamA: value.teamA,
    teamB: value.teamB,
    scoreA: value.scoreA,
    scoreB: value.scoreB,
  };
}

/** One push to many devices, de-duplicated by [deliveryId] in `notificationDeliveries`. */
export type PushDelivery = {
  deliveryId: string;
  /** `null` for an emergency, which ignores device preferences. */
  category: NotificationCategory | null;
  title: string;
  body: string;
  /** FCM data; `eventId` is always added as the delivery id. */
  data: Record<string, string>;
  /** Devices registered after this moment are skipped. */
  occurredAt: Timestamp;
  /** When set, only these users' devices. */
  uids?: ReadonlySet<string> | null;
  /** Extra fields on the delivery record. */
  record?: Record<string, unknown>;
};

export type PushResult = { sent: boolean; targets: number; delivered: number; failed: number };

/**
 * Sends [push] once: the first call claims `notificationDeliveries/{deliveryId}`, later calls
 * (retries, double sends) return `sent: false`. Sends in batches of 500, deletes tokens FCM
 * reports as gone, and releases the claim if nothing could be delivered so a retry can try again.
 */
export async function deliverPush(firestore: Firestore, messaging: PushSender, push: PushDelivery): Promise<PushResult> {
  const deliveryRef = firestore.collection("notificationDeliveries").doc(push.deliveryId);
  const claimed = await firestore.runTransaction(async (transaction) => {
    const delivery = await transaction.get(deliveryRef);
    if (delivery.exists) return false;
    transaction.create(deliveryRef, {
      ...push.record,
      category: push.category,
      status: "sending",
      createdAt: FieldValue.serverTimestamp(),
    });
    return true;
  });
  if (!claimed) return { sent: false, targets: 0, delivered: 0, failed: 0 };

  try {
    const devices = await firestore
      .collectionGroup("notificationDevices")
      .where("profileComplete", "==", true)
      .get();
    const targets = devices.docs.flatMap((document) => {
      if (document.createTime.toMillis() > push.occurredAt.toMillis()) return [];
      if (!deviceWantsCategory(document.get("categories"), push.category)) return [];
      const uid = document.ref.parent.parent?.id;
      if (push.uids && (!uid || !push.uids.has(uid))) return [];
      const token = document.get("token");
      return typeof token === "string" && token.length > 0
        ? [{ token, ref: document.ref }]
        : [];
    });

    let delivered = 0;
    let failed = 0;
    for (let offset = 0; offset < targets.length; offset += 500) {
      const batch = targets.slice(offset, offset + 500);
      const response = await messaging.sendEachForMulticast({
        tokens: batch.map(({ token }) => token),
        notification: {
          title: push.title,
          body: push.body,
        },
        data: { ...push.data, eventId: push.deliveryId },
        android: { priority: "high" },
        apns: {
          headers: { "apns-priority": "10" },
          payload: { aps: { sound: "default" } },
        },
      });
      delivered += response.successCount;
      failed += response.failureCount;
      await Promise.all(
        response.responses.flatMap((result, index) =>
          result.error?.code === "messaging/registration-token-not-registered" ||
          result.error?.code === "messaging/invalid-registration-token"
            ? [batch[index].ref.delete()]
            : [],
        ),
      );
    }

    if (failed > 0) {
      logger.warn("Some device notifications were rejected by FCM.", {
        deliveryId: push.deliveryId,
        category: push.category,
        delivered,
        failed,
      });
    }
    if (targets.length > 0 && delivered === 0) {
      throw new Error(`FCM did not accept any notifications for ${push.deliveryId}.`);
    }

    await deliveryRef.update({
      status: "sent",
      delivered,
      failed,
      completedAt: FieldValue.serverTimestamp(),
    });
    return { sent: true, targets: targets.length, delivered, failed };
  } catch (error) {
    await deliveryRef.delete();
    throw error;
  }
}

export async function sendMatchNotification(
  firestore: Firestore,
  messaging: PushSender,
  matchId: string,
  eventId: string,
  notification: MatchNotification,
  occurredAt: Timestamp,
): Promise<void> {
  await deliverPush(firestore, messaging, {
    deliveryId: eventId,
    category: notification.category,
    title: notification.title,
    body: notification.body,
    data: { matchId },
    occurredAt,
    record: { matchId },
  });
}

export async function sendUpcomingMatchReminders(
  firestore: Firestore,
  messaging: PushSender,
  now: Date,
): Promise<void> {
  const start = Timestamp.fromDate(new Date(now.getTime() + 14 * 60_000));
  const end = Timestamp.fromDate(new Date(now.getTime() + 15 * 60_000));
  const dueMatches = await firestore
    .collection("matches")
    .where("kickoffAt", ">=", start)
    .where("kickoffAt", "<", end)
    .get();

  await Promise.all(
    dueMatches.docs.flatMap((document) => {
      const match = document.data();
      if (match.status !== "UPCOMING") return [];
      const teamA = match.teamA;
      const teamB = match.teamB;
      if (typeof teamA !== "string" || typeof teamB !== "string") return [];
      return [
        sendMatchNotification(
          firestore,
          messaging,
          document.id,
          `scheduled_start_${document.id}`,
          {
            category: "matchStarting",
            title: "Match starts in 15 minutes",
            body: `${teamA} vs ${teamB} is about to begin.`,
          },
          Timestamp.fromDate(now),
        ),
      ];
    }),
  );
}
