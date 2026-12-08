import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore, Timestamp } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { onDocumentUpdated } from "firebase-functions/v2/firestore";
import { onCall } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { setAdminRoleHandler } from "./admin.js";
import { getAuditLogHandler } from "./audit.js";
import { listMatchesHandler, publishMatchUpdateHandler, toHandlerRequest } from "./matches.js";
import { matchNotificationForUpdate, sendMatchNotification, sendUpcomingMatchReminders } from "./notifications.js";
import { toAdminRequest } from "./roles.js";

initializeApp();

const firestore = getFirestore();

export const getMatches = onCall(async (request) =>
  listMatchesHandler(
    toHandlerRequest(
      request.data,
      request.auth
        ? { uid: request.auth.uid, organizerClaim: request.auth.token.organizer }
        : null,
    ),
    firestore,
  ),
);

export const publishMatchUpdate = onCall(async (request) =>
  publishMatchUpdateHandler(
    toHandlerRequest(
      request.data,
      request.auth
        ? { uid: request.auth.uid, organizerClaim: request.auth.token.organizer }
        : null,
    ),
    firestore,
  ),
);

export const setAdminRole = onCall(async (request) =>
  setAdminRoleHandler(toAdminRequest(request.data, request.auth), firestore, getAuth()),
);

export const getAuditLog = onCall(async (request) =>
  getAuditLogHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const deliverMatchNotifications = onDocumentUpdated(
  { document: "matches/{matchId}", retry: true },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after) return;

    const notification = matchNotificationForUpdate(before, after);
    if (!notification) return;

    await sendMatchNotification(
      firestore,
      getMessaging(),
      event.params.matchId,
      event.id,
      notification,
      Timestamp.fromDate(new Date(event.time)),
    );
  },
);

export const remindUpcomingMatches = onSchedule(
  { schedule: "every 1 minutes", retryCount: 3 },
  async () => {
    await sendUpcomingMatchReminders(firestore, getMessaging(), new Date());
  },
);
