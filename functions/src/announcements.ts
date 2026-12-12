import { FieldValue, Timestamp, type DocumentSnapshot, type Firestore } from "firebase-admin/firestore";
import { logger } from "firebase-functions";
import { HttpsError } from "firebase-functions/v2/https";
import { parsePlatform, parseReason, writeAuditEntry } from "./audit.js";
import { deliverPush, type NotificationCategory, type PushSender } from "./notifications.js";
import { requireStaff } from "./assignments.js";
import { type AdminRequest } from "./roles.js";

/**
 * Organiser announcements (#108, spec §5.14). An organiser saves a draft (`saveAnnouncement`),
 * optionally builds match copy on the server (`previewMatchAnnouncement`), then sends it
 * (`sendAnnouncement`): now, or at `sendAt` through `sendDueAnnouncements`. Pushes go only to
 * devices that enabled the announcement's category; delivery is idempotent per announcement.
 */
export const ANNOUNCEMENT_KINDS = ["MATCH", "GENERAL", "SCHEDULE_CHANGE", "STREAM_LIVE", "VENUE", "EMERGENCY"] as const;
export type AnnouncementKind = (typeof ANNOUNCEMENT_KINDS)[number];
export type AnnouncementStatus = "DRAFT" | "SCHEDULED" | "SENDING" | "SENT" | "CANCELLED";

/** The device category each kind needs; an emergency reaches every device. */
export const KIND_CATEGORY: Record<AnnouncementKind, NotificationCategory | null> = {
  MATCH: "matchStarting",
  STREAM_LIVE: "liveStreams",
  GENERAL: "announcements",
  SCHEDULE_CHANGE: "announcements",
  VENUE: "announcements",
  EMERGENCY: null,
};

type Audience = { all: true } | { uids: string[] } | { collegeIds: string[] };

const ROUTE = /^(Schedule|Rewards|VenueDetail:[A-Za-z0-9_-]{1,128}|SportDetail:[A-Za-z0-9_-]{1,128})$/;
const DOCUMENT_ID = /^[A-Za-z0-9_-]{1,128}$/;
const IST = "Asia/Kolkata";

function invalid(field: string, message: string): never {
  throw new HttpsError("invalid-argument", message, { field });
}

function text(value: unknown, field: string, min: number, max: number): string {
  if (typeof value !== "string" || value.trim().length < min || value.trim().length > max) {
    invalid(field, `${field} must be ${min} to ${max} characters.`);
  }
  return value.trim();
}

function optionalId(value: unknown, field: string): string | null {
  if (value === undefined || value === null) return null;
  if (typeof value !== "string" || !DOCUMENT_ID.test(value)) invalid(field, `${field} must be a document id.`);
  return value;
}

function idList(value: unknown, field: string): string[] {
  if (!Array.isArray(value) || value.length < 1 || value.length > 500 || !value.every((id) => typeof id === "string" && DOCUMENT_ID.test(id))) {
    invalid(field, `${field} must list 1 to 500 ids.`);
  }
  return [...new Set(value as string[])];
}

function parseAudience(value: unknown): Audience {
  const audience = (value ?? { all: true }) as Record<string, unknown>;
  if (typeof audience !== "object" || audience === null) invalid("audience", "audience must be an object.");
  const keys = Object.keys(audience);
  if (keys.length !== 1) invalid("audience", "audience must be one of { all }, { uids } or { collegeIds }.");
  if (audience.all === true) return { all: true };
  if (keys[0] === "uids") return { uids: idList(audience.uids, "audience.uids") };
  if (keys[0] === "collegeIds") return { collegeIds: idList(audience.collegeIds, "audience.collegeIds") };
  if (keys[0] === "eventIds") invalid("audience", "Event audiences aren't supported yet.");
  return invalid("audience", "audience must be one of { all }, { uids } or { collegeIds }.");
}

function parseSendAt(value: unknown): Timestamp | null {
  if (value === undefined || value === null) return null;
  const millis = typeof value === "number" ? value : typeof value === "string" ? Date.parse(value) : NaN;
  if (!Number.isFinite(millis)) invalid("sendAt", "sendAt must be an ISO-8601 time or epoch milliseconds.");
  return Timestamp.fromMillis(millis);
}

function dataOf(request: AdminRequest<unknown>): Record<string, unknown> {
  return typeof request.data === "object" && request.data !== null ? (request.data as Record<string, unknown>) : {};
}

/**
 * `saveAnnouncement({ id?, title, body, kind, matchId?, route?, audience?, sendAt?, push?, platform, reason? })`,
 * owner or organiser. Creates or replaces a DRAFT (a SCHEDULED one goes back to DRAFT until it's
 * sent again). SENT and CANCELLED announcements can't change. Audited.
 */
export async function saveAnnouncementHandler(request: AdminRequest<unknown>, firestore: Firestore) {
  const caller = await requireStaff(request, firestore, "owner", "organiser");
  const data = dataOf(request);
  const platform = parsePlatform(data.platform);
  const reason = parseReason(data.reason);
  const kind = data.kind;
  if (typeof kind !== "string" || !(ANNOUNCEMENT_KINDS as readonly string[]).includes(kind)) {
    invalid("kind", `kind must be one of ${ANNOUNCEMENT_KINDS.join(", ")}.`);
  }
  const matchId = optionalId(data.matchId, "matchId");
  if (kind === "MATCH" && !matchId) invalid("matchId", "A match announcement needs its matchId.");
  let route: string | null = null;
  if (data.route !== undefined && data.route !== null) {
    if (typeof data.route !== "string" || !ROUTE.test(data.route)) invalid("route", "route must be Schedule, Rewards, VenueDetail:{id} or SportDetail:{id}.");
    route = data.route;
  }
  if (data.push !== undefined && typeof data.push !== "boolean") invalid("push", "push must be true or false.");
  const fields = {
    title: text(data.title, "title", 3, 65),
    body: text(data.body, "body", 3, 240),
    kind: kind as AnnouncementKind,
    matchId,
    route,
    audience: parseAudience(data.audience),
    sendAt: parseSendAt(data.sendAt),
    push: data.push !== false,
  };
  const id = data.id === undefined ? firestore.collection("announcements").doc().id : optionalId(data.id, "id")!;
  const ref = firestore.collection("announcements").doc(id);
  return firestore.runTransaction(async (transaction) => {
    const existing = await transaction.get(ref);
    const status = existing.get("status") as AnnouncementStatus | undefined;
    if (status === "SENT" || status === "CANCELLED" || status === "SENDING") {
      const state = status === "SENDING" ? "being sent" : status.toLowerCase();
      throw new HttpsError("failed-precondition", `This announcement is ${state} and can't change.`, { reason: status });
    }
    if (matchId && !(await transaction.get(firestore.collection("matches").doc(matchId))).exists) {
      invalid("matchId", `matchId "${matchId}" does not match any match.`);
    }
    const after = {
      ...fields,
      status: "DRAFT" as AnnouncementStatus,
      sentCount: 0,
      failedCount: 0,
      createdBy: existing.get("createdBy") ?? caller.uid,
      approvedBy: null,
      updatedAt: FieldValue.serverTimestamp(),
      ...(existing.exists ? {} : { createdAt: FieldValue.serverTimestamp() }),
    };
    transaction.set(ref, after, { merge: true });
    writeAuditEntry(transaction, firestore, {
      actor: caller, platform, action: "saveAnnouncement", target: ref.path,
      before: existing.data() ?? null, after: { ...fields, status: "DRAFT" }, reason,
    });
    return { id, status: "DRAFT" as AnnouncementStatus };
  });
}

/** "Fri 19 Feb, 4:30 PM IST" — the fest's timezone, never the device's or the server's. */
export function istLabel(millis: number): string {
  const parts = new Intl.DateTimeFormat("en-IN", {
    timeZone: IST, weekday: "short", day: "numeric", month: "short", hour: "numeric", minute: "2-digit", hour12: true,
  }).formatToParts(new Date(millis));
  const get = (type: string) => parts.find((part) => part.type === type)?.value ?? "";
  return `${get("weekday")} ${get("day")} ${get("month")}, ${get("hour")}:${get("minute")} ${get("dayPeriod").toUpperCase()} IST`;
}

function clip(value: string, max: number): string {
  return value.length <= max ? value : `${value.slice(0, max - 1).trimEnd()}…`;
}

/**
 * `previewMatchAnnouncement({ matchId })`, owner or organiser. Builds the copy from trusted match
 * and venue data (teams, stage, kickoff in IST, venue and its location). Refuses a match whose
 * venue has no verified location (`NO_VENUE_LOCATION`) or no kickoff time (`NO_KICKOFF`).
 * Nothing is saved; the organiser reviews it and saves it with `saveAnnouncement`.
 */
export async function previewMatchAnnouncementHandler(request: AdminRequest<unknown>, firestore: Firestore) {
  await requireStaff(request, firestore, "owner", "organiser");
  const matchId = optionalId(dataOf(request).matchId, "matchId");
  if (!matchId) invalid("matchId", "Provide the matchId.");
  const match = (await firestore.collection("matches").doc(matchId).get()).data();
  if (!match) throw new HttpsError("not-found", "Match not found.");
  const venueId = typeof match.venueId === "string" && DOCUMENT_ID.test(match.venueId) ? match.venueId : null;
  const venue = venueId ? (await firestore.collection("venues").doc(venueId).get()).data() : undefined;
  if (!venue || typeof venue.lat !== "number" || typeof venue.lng !== "number" || venue.published !== true) {
    throw new HttpsError("failed-precondition", "This match's venue has no verified location yet.", { reason: "NO_VENUE_LOCATION" });
  }
  if (!(match.kickoffAt instanceof Timestamp)) {
    throw new HttpsError("failed-precondition", "This match has no kickoff time yet.", { reason: "NO_KICKOFF" });
  }
  const teams = `${match.teamA} vs ${match.teamB}`;
  const where = [venue.name, venue.campusZone].filter((part) => typeof part === "string" && part.trim()).join(", ");
  return {
    kind: "MATCH" as const,
    matchId,
    title: clip([match.sport, match.stage].filter(Boolean).join(" · ") + `: ${match.teamAShort ?? match.teamA} vs ${match.teamBShort ?? match.teamB}`, 65),
    body: clip(`${teams} — ${istLabel(match.kickoffAt.toMillis())} at ${where}.`, 240),
  };
}

/** The uids an audience names; `null` means everyone. */
async function audienceUids(firestore: Firestore, audience: Audience): Promise<Set<string> | null> {
  if ("all" in audience) return null;
  if ("uids" in audience) return new Set(audience.uids);
  const uids = new Set<string>();
  for (let offset = 0; offset < audience.collegeIds.length; offset += 30) {
    const chunk = audience.collegeIds.slice(offset, offset + 30);
    const users = await firestore.collection("users").where("collegeId", "in", chunk).get();
    users.docs.forEach((user) => uids.add(user.id));
  }
  return uids;
}

function deliveryRefOf(firestore: Firestore, id: string) {
  return firestore.collection("notificationDeliveries").doc(`announcement_${id}`);
}

type Counts = { delivered: number; failed: number };

/** Copies a targeted announcement into each recipient's private inbox, `announcementInbox/{uid}/items/{id}`. */
async function writeInbox(firestore: Firestore, id: string, announcement: Record<string, unknown>, uids: ReadonlySet<string>, sentAt: Timestamp) {
  const item = {
    announcementId: id,
    title: announcement.title,
    body: announcement.body,
    kind: announcement.kind,
    matchId: announcement.matchId ?? null,
    route: announcement.route ?? null,
    sentAt,
  };
  const all = [...uids];
  for (let offset = 0; offset < all.length; offset += 400) {
    const batch = firestore.batch();
    for (const uid of all.slice(offset, offset + 400)) {
      batch.set(firestore.collection("announcementInbox").doc(uid).collection("items").doc(id), item);
    }
    await batch.commit();
  }
}

/**
 * Marks the announcement SENT with its counts. A targeted one (uids or colleges) is first copied
 * into each recipient's inbox: only `{ all: true }` announcements are readable from
 * `announcements`, so a targeted one and its audience never reach anyone else. Idempotent.
 */
async function finish(
  firestore: Firestore,
  id: string,
  announcement: Record<string, unknown>,
  uids: ReadonlySet<string> | null,
  counts: Counts,
  sentAt: Timestamp,
  approvedBy: string | null,
) {
  if (uids) await writeInbox(firestore, id, announcement, uids, sentAt);
  await firestore.collection("announcements").doc(id).update({
    status: "SENT",
    sentAt,
    sentCount: counts.delivered,
    failedCount: counts.failed,
    ...(approvedBy ? { approvedBy } : {}),
    updatedAt: FieldValue.serverTimestamp(),
  });
}

/** The counts and completion time from a finished delivery record. */
function recordCounts(record: DocumentSnapshot, fallback: Timestamp): { counts: Counts; sentAt: Timestamp } {
  const completedAt = record.get("completedAt");
  return {
    counts: { delivered: Number(record.get("delivered") ?? 0), failed: Number(record.get("failed") ?? 0) },
    sentAt: completedAt instanceof Timestamp ? completedAt : fallback,
  };
}

/**
 * Pushes (unless `push` is false) and marks the announcement SENT with its counts. When the push
 * already went out (an earlier call pushed, then failed before marking SENT), it marks SENT from
 * the delivery record and pushes nothing. While another call is still pushing it, it refuses with
 * `SENDING`.
 */
async function deliver(firestore: Firestore, messaging: PushSender, id: string, approvedBy: string | null, now: Timestamp) {
  const ref = firestore.collection("announcements").doc(id);
  const announcement = (await ref.get()).data();
  if (!announcement) throw new HttpsError("not-found", "Announcement not found.");
  const kind = announcement.kind as AnnouncementKind;
  const uids = await audienceUids(firestore, announcement.audience as Audience);
  const result = announcement.push === false
    ? { sent: true, delivered: 0, failed: 0 }
    : await deliverPush(firestore, messaging, {
      deliveryId: `announcement_${id}`,
      category: KIND_CATEGORY[kind],
      title: announcement.title,
      body: announcement.body,
      data: {
        announcementId: id,
        ...(announcement.matchId ? { matchId: announcement.matchId } : {}),
        ...(announcement.route ? { route: announcement.route } : {}),
      },
      occurredAt: now,
      uids,
      record: { announcementId: id },
    });
  if (!result.sent) {
    const record = await deliveryRefOf(firestore, id).get();
    if (record.get("status") !== "sent") {
      throw new HttpsError("failed-precondition", "This announcement is being sent right now.", { reason: "SENDING" });
    }
    const { counts, sentAt } = recordCounts(record, now);
    await finish(firestore, id, announcement, uids, counts, sentAt, approvedBy);
    return { ...counts, alreadySent: true };
  }
  await finish(firestore, id, announcement, uids, result, now, approvedBy);
  return { delivered: result.delivered, failed: result.failed, alreadySent: false };
}

/**
 * After a failed send: back to [fallback] so it can be retried, but only if nothing was pushed.
 * Once a delivery record exists the announcement stays SENDING, so its copy can't be edited, and
 * the next send (or the scheduler's recovery) marks it SENT without pushing again.
 */
async function releaseAfterFailure(firestore: Firestore, id: string, fallback: "DRAFT" | "SCHEDULED") {
  if ((await deliveryRefOf(firestore, id).get()).exists) return;
  await firestore.collection("announcements").doc(id).update({ status: fallback, updatedAt: FieldValue.serverTimestamp() });
}

/**
 * `sendAnnouncement({ id, platform, reason? })` → `{ id, status, delivered, failed, alreadySent }`,
 * owner or organiser. Sends a DRAFT now, or
 * schedules it when its `sendAt` is in the future. Calling it again for a sent announcement
 * changes nothing and sends nothing (`alreadySent: true`). Audited.
 */
export async function sendAnnouncementHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
  messaging: PushSender,
  now: () => Timestamp = Timestamp.now,
) {
  const caller = await requireStaff(request, firestore, "owner", "organiser");
  const data = dataOf(request);
  const platform = parsePlatform(data.platform);
  const reason = parseReason(data.reason);
  const id = optionalId(data.id, "id");
  if (!id) invalid("id", "Provide the announcement id.");
  const ref = firestore.collection("announcements").doc(id);
  const at = now();
  const next = await firestore.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(ref);
    if (!snapshot.exists) throw new HttpsError("not-found", "Announcement not found.");
    const status = snapshot.get("status") as AnnouncementStatus;
    if (status === "SENT") return "SENT" as const;
    if (status === "CANCELLED") throw new HttpsError("failed-precondition", "This announcement was cancelled.", { reason: "CANCELLED" });
    const sendAt = snapshot.get("sendAt") as Timestamp | null;
    const schedule = sendAt !== null && sendAt.toMillis() > at.toMillis();
    transaction.update(ref, {
      status: schedule ? "SCHEDULED" : "SENDING",
      approvedBy: caller.uid,
      updatedAt: FieldValue.serverTimestamp(),
    });
    writeAuditEntry(transaction, firestore, {
      actor: caller, platform, action: "sendAnnouncement", target: ref.path,
      before: { status }, after: { status: schedule ? "SCHEDULED" : "SENDING", sendAt: sendAt?.toDate().toISOString() ?? null }, reason,
    });
    return schedule ? ("SCHEDULED" as const) : ("SEND" as const);
  });
  if (next === "SENT") {
    const stored = await ref.get();
    return {
      id,
      status: "SENT" as AnnouncementStatus,
      delivered: Number(stored.get("sentCount") ?? 0),
      failed: Number(stored.get("failedCount") ?? 0),
      alreadySent: true,
    };
  }
  if (next === "SCHEDULED") return { id, status: "SCHEDULED" as AnnouncementStatus, delivered: 0, failed: 0, alreadySent: false };
  try {
    const result = await deliver(firestore, messaging, id, caller.uid, at);
    return { id, status: "SENT" as AnnouncementStatus, ...result };
  } catch (error) {
    const inProgress = error instanceof HttpsError && (error.details as { reason?: string } | undefined)?.reason === "SENDING";
    if (!inProgress) await releaseAfterFailure(firestore, id, "DRAFT");
    throw error instanceof HttpsError ? error : new HttpsError("unavailable", "The announcement couldn't be sent. Try again.");
  }
}

/** `cancelAnnouncement({ id, platform, reason? })`, owner or organiser: a DRAFT or SCHEDULED one only. Audited. */
export async function cancelAnnouncementHandler(request: AdminRequest<unknown>, firestore: Firestore) {
  const caller = await requireStaff(request, firestore, "owner", "organiser");
  const data = dataOf(request);
  const platform = parsePlatform(data.platform);
  const reason = parseReason(data.reason);
  const id = optionalId(data.id, "id");
  if (!id) invalid("id", "Provide the announcement id.");
  const ref = firestore.collection("announcements").doc(id);
  return firestore.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(ref);
    if (!snapshot.exists) throw new HttpsError("not-found", "Announcement not found.");
    const status = snapshot.get("status") as AnnouncementStatus;
    if (status !== "DRAFT" && status !== "SCHEDULED") {
      throw new HttpsError("failed-precondition", `A ${status.toLowerCase()} announcement can't be cancelled.`, { reason: status });
    }
    transaction.update(ref, { status: "CANCELLED", updatedAt: FieldValue.serverTimestamp() });
    writeAuditEntry(transaction, firestore, {
      actor: caller, platform, action: "cancelAnnouncement", target: ref.path, before: { status }, after: { status: "CANCELLED" }, reason,
    });
    return { id, status: "CANCELLED" as AnnouncementStatus };
  });
}

/** Sends every SCHEDULED announcement whose `sendAt` has passed. Runs every minute. */
export async function sendDueAnnouncements(firestore: Firestore, messaging: PushSender, now: Timestamp = Timestamp.now()) {
  const due = await firestore.collection("announcements").where("status", "==", "SCHEDULED").where("sendAt", "<=", now).get();
  let sent = 0;
  for (const document of due.docs) {
    const claimed = await firestore.runTransaction(async (transaction) => {
      const current = await transaction.get(document.ref);
      if (current.get("status") !== "SCHEDULED") return false;
      transaction.update(document.ref, { status: "SENDING", updatedAt: FieldValue.serverTimestamp() });
      return true;
    });
    if (!claimed) continue;
    try {
      await deliver(firestore, messaging, document.id, null, now);
      sent += 1;
    } catch {
      await releaseAfterFailure(firestore, document.id, "SCHEDULED");
    }
  }
  return { sent, recovered: await recoverStuckSends(firestore, now) };
}

/** A send that hasn't finished in this long has died (callables time out long before). */
export const STUCK_SENDING_MS = 10 * 60 * 1000;

/**
 * Finishes announcements left SENDING by a send that died: SENT when the delivery record says
 * the push went out, back to SCHEDULED (or DRAFT, without `sendAt`) when nothing was pushed. One
 * whose push was interrupted mid-way stays SENDING for a person to check; it is logged.
 */
async function recoverStuckSends(firestore: Firestore, now: Timestamp): Promise<number> {
  const sending = await firestore.collection("announcements").where("status", "==", "SENDING").get();
  let recovered = 0;
  for (const document of sending.docs) {
    const updatedAt = document.get("updatedAt");
    if (!(updatedAt instanceof Timestamp) || now.toMillis() - updatedAt.toMillis() < STUCK_SENDING_MS) continue;
    const record = await deliveryRefOf(firestore, document.id).get();
    if (record.get("status") === "sent") {
      const announcement = document.data();
      const { counts, sentAt } = recordCounts(record, now);
      await finish(firestore, document.id, announcement, await audienceUids(firestore, announcement.audience as Audience), counts, sentAt, null);
      recovered += 1;
    } else if (!record.exists) {
      await document.ref.update({
        status: document.get("sendAt") instanceof Timestamp ? "SCHEDULED" : "DRAFT",
        updatedAt: FieldValue.serverTimestamp(),
      });
      recovered += 1;
    } else {
      logger.warn("Announcement push was interrupted mid-way; check it before resending.", { announcementId: document.id });
    }
  }
  return recovered;
}
