import { FieldValue, Timestamp, type Firestore } from "firebase-admin/firestore";
import type { BatchResponse, MulticastMessage } from "firebase-admin/messaging";
import { logger } from "firebase-functions";

export type NotificationCategory = "matchStarting" | "liveUpdates" | "resultsPosted";
export type MatchNotification = {
  category: NotificationCategory;
  title: string;
  body: string;
};
export interface PushSender {
  sendEachForMulticast(message: MulticastMessage): Promise<BatchResponse>;
}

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
): MatchNotification | null {
  const before = readMatchSnapshot(beforeValue);
  const after = readMatchSnapshot(afterValue);
  if (!before || !after) return null;

  if (before.status === "UPCOMING" && after.status === "LIVE") {
    return {
      category: "liveUpdates",
      title: "Match is live",
      body: `${after.teamA} vs ${after.teamB} has started.`,
    };
  }
  if (
    before.status === "LIVE" &&
    after.status === "LIVE" &&
    (before.scoreA !== after.scoreA || before.scoreB !== after.scoreB)
  ) {
    return {
      category: "liveUpdates",
      title: `${after.teamA} vs ${after.teamB} — live update`,
      body: `Score: ${after.scoreA} - ${after.scoreB}`,
    };
  }
  if (before.status !== "COMPLETED" && after.status === "COMPLETED") {
    return {
      category: "resultsPosted",
      title: "Final result posted",
      body: `${after.teamA} ${after.scoreA} - ${after.scoreB} ${after.teamB}`,
    };
  }
  return null;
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

export async function sendMatchNotification(
  firestore: Firestore,
  messaging: PushSender,
  matchId: string,
  eventId: string,
  notification: MatchNotification,
  occurredAt: Timestamp,
): Promise<void> {
  const deliveryRef = firestore.collection("notificationDeliveries").doc(eventId);
  const claimed = await firestore.runTransaction(async (transaction) => {
    const delivery = await transaction.get(deliveryRef);
    if (delivery.exists) return false;
    transaction.create(deliveryRef, {
      matchId,
      category: notification.category,
      status: "sending",
      createdAt: FieldValue.serverTimestamp(),
    });
    return true;
  });
  if (!claimed) return;

  try {
    const devices = await firestore
      .collectionGroup("notificationDevices")
      .where("profileComplete", "==", true)
      .get();
    const targets = devices.docs.flatMap((document) => {
      if (document.createTime.toMillis() > occurredAt.toMillis()) return [];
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
          title: notification.title,
          body: notification.body,
        },
        data: {
          matchId,
          eventId,
        },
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
        eventId,
        matchId,
        category: notification.category,
        delivered,
        failed,
      });
    }
    if (targets.length > 0 && delivered === 0) {
      throw new Error(`FCM did not accept any notifications for match ${matchId}.`);
    }

    await deliveryRef.update({
      status: "sent",
      delivered,
      completedAt: FieldValue.serverTimestamp(),
    });
  } catch (error) {
    await deliveryRef.delete();
    throw error;
  }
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
