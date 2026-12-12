import {
  FieldPath,
  FieldValue,
  Timestamp,
  type DocumentReference,
  type Firestore,
  type Transaction,
} from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { requireStaff } from "./assignments.js";
import { type AdminRequest, type AdminRole } from "./roles.js";

export const AUDIT_COLLECTION = "adminAuditLog";

export const CLIENT_PLATFORMS = ["android", "ios", "desktop"] as const;

export type ClientPlatform = (typeof CLIENT_PLATFORMS)[number];

/** `script` marks changes made by the Manager's Admin SDK scripts, such as the owner bootstrap. */
export type AuditPlatform = ClientPlatform | "script";

export type AuditActor = {
  uid: string;
  email: string | null;
  role: AdminRole | null;
};

export type AuditEntryInput = {
  actor: AuditActor;
  platform: AuditPlatform;
  action: string;
  target: string;
  before: Record<string, unknown> | null;
  after: Record<string, unknown> | null;
  reason?: string;
};

/** Fields holding personal data. Their values are masked before they reach the audit log. */
const PII_FIELDS: ReadonlySet<string> = new Set(["email", "phone", "phoneNumber", "rollNumber"]);

export function redactEmail(email: string): string {
  const at = email.lastIndexOf("@");
  if (at <= 0) return "***";
  return `${email[0]}***${email.slice(at)}`;
}

function redactValue(field: string, value: unknown): unknown {
  if (typeof value !== "string") return value === null || value === undefined ? value : "***";
  if (field === "email") return redactEmail(value);
  return value.length <= 2 ? "***" : `***${value.slice(-2)}`;
}

/** Returns a copy of a before/after snapshot with personal data masked, at any depth. */
export function redact(value: Record<string, unknown> | null): Record<string, unknown> | null {
  if (value === null) return null;
  const result: Record<string, unknown> = {};
  for (const [field, fieldValue] of Object.entries(value)) {
    if (PII_FIELDS.has(field)) {
      result[field] = redactValue(field, fieldValue);
    } else if (
      typeof fieldValue === "object" &&
      fieldValue !== null &&
      !Array.isArray(fieldValue) &&
      !(fieldValue instanceof Timestamp)
    ) {
      result[field] = redact(fieldValue as Record<string, unknown>);
    } else {
      result[field] = fieldValue;
    }
  }
  return result;
}

export function parsePlatform(value: unknown): ClientPlatform {
  if (typeof value !== "string" || !(CLIENT_PLATFORMS as readonly string[]).includes(value)) {
    throw new HttpsError("invalid-argument", "Provide the platform: android, ios or desktop.");
  }
  return value as ClientPlatform;
}

export function parseReason(value: unknown): string | undefined {
  if (value === undefined || value === null) return undefined;
  if (typeof value !== "string" || value.length > 500) {
    throw new HttpsError("invalid-argument", "A reason must be text of up to 500 characters.");
  }
  const trimmed = value.trim();
  return trimmed.length > 0 ? trimmed : undefined;
}

/**
 * Writes one audit entry inside the caller's transaction, so the change and its entry commit
 * together or not at all. `before` and `after` are redacted here.
 */
export function writeAuditEntry(
  transaction: Transaction,
  firestore: Firestore,
  entry: AuditEntryInput,
): DocumentReference {
  const ref = firestore.collection(AUDIT_COLLECTION).doc();
  transaction.create(ref, {
    actorUid: entry.actor.uid,
    actorEmail: entry.actor.email,
    role: entry.actor.role,
    platform: entry.platform,
    action: entry.action,
    target: entry.target,
    before: redact(entry.before),
    after: redact(entry.after),
    ...(entry.reason !== undefined ? { reason: entry.reason } : {}),
    at: FieldValue.serverTimestamp(),
  });
  return ref;
}

export type AuditLogEntry = {
  id: string;
  actorUid: string;
  actorEmail: string | null;
  role: AdminRole | null;
  platform: AuditPlatform;
  action: string;
  target: string;
  before: Record<string, unknown> | null;
  after: Record<string, unknown> | null;
  reason: string | null;
  at: string;
};

export const AUDIT_PAGE_SIZE_DEFAULT = 50;
export const AUDIT_PAGE_SIZE_MAX = 100;

function serialise(value: unknown): unknown {
  if (value instanceof Timestamp) return value.toDate().toISOString();
  if (Array.isArray(value)) return value.map(serialise);
  if (typeof value === "object" && value !== null) {
    return Object.fromEntries(
      Object.entries(value).map(([key, inner]) => [key, serialise(inner)]),
    );
  }
  return value;
}

function parsePageRequest(value: unknown): { pageSize: number; pageToken: string | null } {
  const data =
    typeof value === "object" && value !== null && !Array.isArray(value)
      ? (value as Record<string, unknown>)
      : {};
  const pageSize = data.pageSize ?? AUDIT_PAGE_SIZE_DEFAULT;
  if (
    typeof pageSize !== "number" ||
    !Number.isInteger(pageSize) ||
    pageSize < 1 ||
    pageSize > AUDIT_PAGE_SIZE_MAX
  ) {
    throw new HttpsError(
      "invalid-argument",
      `Page size must be a whole number from 1 to ${AUDIT_PAGE_SIZE_MAX}.`,
    );
  }
  const pageToken = data.pageToken ?? null;
  if (pageToken !== null && (typeof pageToken !== "string" || !/^[A-Za-z0-9]{1,128}$/.test(pageToken))) {
    throw new HttpsError("invalid-argument", "Provide a valid page token.");
  }
  return { pageSize, pageToken };
}

/** Owner-only, newest first. `nextPageToken` is null on the last page. */
export async function getAuditLogHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<{ entries: AuditLogEntry[]; nextPageToken: string | null }> {
  await requireStaff(request, firestore, "owner");
  const { pageSize, pageToken } = parsePageRequest(request.data);

  const collection = firestore.collection(AUDIT_COLLECTION);
  let query = collection.orderBy("at", "desc").orderBy(FieldPath.documentId(), "desc");
  if (pageToken !== null) {
    const cursor = await collection.doc(pageToken).get();
    if (!cursor.exists) {
      throw new HttpsError("invalid-argument", "Provide a valid page token.");
    }
    query = query.startAfter(cursor);
  }

  const snapshot = await query.limit(pageSize + 1).get();
  const docs = snapshot.docs.slice(0, pageSize);
  const entries = docs.map((document) => {
    const data = document.data();
    return {
      id: document.id,
      actorUid: data.actorUid,
      actorEmail: data.actorEmail ?? null,
      role: data.role ?? null,
      platform: data.platform,
      action: data.action,
      target: data.target,
      before: serialise(data.before ?? null) as Record<string, unknown> | null,
      after: serialise(data.after ?? null) as Record<string, unknown> | null,
      reason: data.reason ?? null,
      at: serialise(data.at) as string,
    };
  });
  return {
    entries,
    nextPageToken: snapshot.docs.length > pageSize ? docs[docs.length - 1].id : null,
  };
}
