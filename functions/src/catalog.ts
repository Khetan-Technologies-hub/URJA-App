import { parseScoring } from "./scoring.js";
import {
  FieldValue,
  Timestamp,
  type DocumentData,
  type DocumentReference,
  type Firestore,
  type Transaction,
} from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { parsePlatform, parseReason, writeAuditEntry } from "./audit.js";
import { coordinatedSports, isStoredOwner, requireCoordinated, requireStaff } from "./assignments.js";
import { type AdminRequest, type AdminRole } from "./roles.js";

/**
 * The fest catalogue (#96): sports, events, colleges, teams and venues. URJA Admin writes it only
 * through the upsert callables here; the Users app reads published documents under the rules.
 */

export const CATALOG_COLLECTIONS = ["sports", "events", "colleges", "teams", "venues"] as const;

export type CatalogCollection = (typeof CATALOG_COLLECTIONS)[number];

/** Roles that may change content documents written through `upsertCatalogDocument` (#106). */
export const CATALOG_ROLES: readonly AdminRole[] = ["owner", "organiser"];

/** Roles that may list the catalogue: coordinators need it to edit their events and teams (#156). */
export const CATALOG_LIST_ROLES: readonly AdminRole[] = ["owner", "organiser", "coordinator"];

/** Sports, colleges and venues are the owner's alone (#156). */
const OWNER_ONLY: readonly AdminRole[] = ["owner"];

/** Events and teams: the owner, or a coordinator for their sports (#156). */
const SPORT_SCOPED: readonly AdminRole[] = ["owner", "coordinator"];

export const SPORT_CATEGORIES = ["TRADITIONAL", "MODERN"] as const;
export const ERAS = ["AADI", "VIRASAT", "UDAAN", "VIJAY"] as const;
export const ELIGIBILITY_GENDERS = ["MEN", "WOMEN", "MIXED"] as const;

const ID_PATTERN = /^[a-z0-9_-]{1,128}$/;

// ----- Field validation -------------------------------------------------------------------------

/** A refusal that names the field, in the message and in `details.field`. */
export function invalidField(field: string, message: string): HttpsError {
  return new HttpsError("invalid-argument", message, { field });
}

export type Parser = (value: unknown, field: string) => unknown;

export function text(min: number, max: number, pattern?: RegExp, patternHint?: string): Parser {
  return (value, field) => {
    if (typeof value !== "string") {
      throw invalidField(field, `${field} must be text of ${min} to ${max} characters.`);
    }
    const trimmed = value.trim();
    if (trimmed.length < min || trimmed.length > max) {
      throw invalidField(field, `${field} must be ${min} to ${max} characters.`);
    }
    if (pattern && !pattern.test(trimmed)) {
      throw invalidField(field, `${field} ${patternHint}.`);
    }
    return trimmed;
  };
}

export function wholeNumber(min: number, max: number): Parser {
  return (value, field) => {
    if (typeof value !== "number" || !Number.isInteger(value) || value < min || value > max) {
      throw invalidField(field, `${field} must be a whole number from ${min} to ${max}.`);
    }
    return value;
  };
}

export function decimal(min: number, max: number): Parser {
  return (value, field) => {
    if (typeof value !== "number" || !Number.isFinite(value) || value < min || value > max) {
      throw invalidField(field, `${field} must be a number from ${min} to ${max}.`);
    }
    return value;
  };
}

export const bool: Parser = (value, field) => {
  if (typeof value !== "boolean") throw invalidField(field, `${field} must be true or false.`);
  return value;
};

export function oneOf(values: readonly string[]): Parser {
  return (value, field) => {
    if (typeof value !== "string" || !values.includes(value)) {
      throw invalidField(field, `${field} must be one of ${values.join(", ")}.`);
    }
    return value;
  };
}

export const documentId: Parser = (value, field) => {
  if (typeof value !== "string" || !ID_PATTERN.test(value)) {
    throw invalidField(
      field,
      `${field} must be 1 to 128 characters of lowercase letters, digits, _ or -.`,
    );
  }
  return value;
};

export const httpsUrl: Parser = (value, field) => {
  if (typeof value !== "string" || value.length > 500) {
    throw invalidField(field, `${field} must be an https link of up to 500 characters.`);
  }
  let url: URL;
  try {
    url = new URL(value.trim());
  } catch {
    throw invalidField(field, `${field} must be an https link.`);
  }
  if (url.protocol !== "https:") throw invalidField(field, `${field} must be an https link.`);
  return url.toString();
};

/** Accepts null to clear an optional field. */
export function nullable(parser: Parser): Parser {
  return (value, field) => (value === null ? null : parser(value, field));
}

export function list(parser: Parser, maxItems: number, unique = false): Parser {
  return (value, field) => {
    if (!Array.isArray(value) || value.length > maxItems) {
      throw invalidField(field, `${field} must be a list of up to ${maxItems} items.`);
    }
    const items = value.map((item, index) => parser(item, `${field}[${index}]`));
    if (unique && new Set(items.map((item) => JSON.stringify(item))).size !== items.length) {
      throw invalidField(field, `${field} must not repeat an item.`);
    }
    return items;
  };
}

/** An ISO-8601 date-time with a zone, stored as a Timestamp. */
export const instant: Parser = (value, field) => {
  if (
    typeof value !== "string" ||
    !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(:\d{2}(\.\d{1,3})?)?(Z|[+-]\d{2}:\d{2})$/.test(value) ||
    Number.isNaN(Date.parse(value))
  ) {
    throw invalidField(
      field,
      `${field} must be an ISO-8601 date and time with a zone, e.g. 2027-02-19T09:00:00+05:30.`,
    );
  }
  return Timestamp.fromMillis(Date.parse(value));
};

export function object(fields: Record<string, FieldSpec>): Parser {
  return (value, field) => {
    if (typeof value !== "object" || value === null || Array.isArray(value)) {
      throw invalidField(field, `${field} must be an object.`);
    }
    const input = value as Record<string, unknown>;
    const result: Record<string, unknown> = {};
    for (const key of Object.keys(input)) {
      if (!(key in fields)) throw invalidField(`${field}.${key}`, `${field}.${key} is not a known field.`);
    }
    for (const [key, spec] of Object.entries(fields)) {
      const path = `${field}.${key}`;
      if (input[key] === undefined) {
        if (spec.required) throw invalidField(path, `${path} is required.`);
        if (spec.default !== undefined) result[key] = spec.default;
        continue;
      }
      result[key] = spec.parse(input[key], path);
    }
    return result;
  };
}

export type FieldSpec = {
  parse: Parser;
  /** Must be sent when the document is created. */
  required?: boolean;
  /** Stored when the document is created without this field. */
  default?: unknown;
};

const ID_SUFFIX_HINT = "must be 2 to 6 capital letters or digits";
const SHORT_NAME = text(2, 6, /^[A-Z0-9]+$/, ID_SUFFIX_HINT);

/** Fields on every catalogue document that the caller may set (spec §5). */
const COMMON_FIELDS: Record<string, FieldSpec> = {
  published: { parse: bool, default: false },
  isSample: { parse: bool, default: false },
  sortOrder: { parse: wholeNumber(-100000, 100000), default: 0 },
};

/** Fields only the server writes. Sending one is refused with a message naming it. */
const COMMON_SERVER_FIELDS = ["createdAt", "updatedAt", "updatedBy"];

// ----- Entities ---------------------------------------------------------------------------------

export type Doc = Record<string, unknown>;

export type LinkReader = {
  transaction: Transaction;
  firestore: Firestore;
  id: string;
  existing: Doc | null;
};

export type Entity = {
  /** Firestore collection; the catalogue's five, or a content collection (#106). */
  collection: string;
  action: string;
  fields: Record<string, FieldSpec>;
  serverFields: string[];
  /** Checks that span fields, on the merged document. */
  validate?: (doc: Doc, existing: Doc | null) => void;
  /**
   * Reads linked documents (all reads happen before any write) and returns server-derived
   * fields, plus any extra writes to make after the main write.
   */
  resolve?: (
    doc: Doc,
    reader: LinkReader,
  ) => Promise<{ derived?: Doc; afterWrite?: (transaction: Transaction) => void }>;
  /** Fields set only on create, such as `slotsTaken`. */
  onCreate?: Doc;
  /**
   * Content that a second person must fact-check before it's published (#106). The server then
   * tracks `contentEditedBy`, clears `factCheckedBy`/`factCheckedAt` whenever an entity field
   * changes, and refuses `published: true` unless someone other than the last content editor has
   * fact-checked it.
   */
  factChecked?: boolean;
  /** When set, the only ID this collection accepts, e.g. `current` for `festConfig` (#106). */
  fixedId?: string;
  /** Who may write this collection; `CATALOG_ROLES` when unset. */
  roles?: readonly AdminRole[];
  /**
   * The sport a document belongs to, for coordinators (#156): a coordinator may write it only when
   * both the current and the new document's sport are theirs.
   */
  sportOf?: (doc: Doc, reader: LinkReader) => Promise<unknown>;
  /**
   * Fields of fact-checked content that aren't facts, such as `festConfig.minAppVersion`: changing
   * one keeps the current fact check, so published content stays live (#106).
   */
  uncheckedFields?: string[];
};

/** Server-owned fields of fact-checked content (#106). */
export const FACT_CHECK_FIELDS = ["contentEditedBy", "contentVersion", "factCheckedBy", "factCheckedAt"];

export async function requireLinked(
  reader: LinkReader,
  collection: string,
  id: string,
  field: string,
): Promise<DocumentData> {
  const snapshot = await reader.transaction.get(reader.firestore.collection(collection).doc(id));
  if (!snapshot.exists) {
    throw invalidField(field, `${field} "${id}" does not match any document in ${collection}.`);
  }
  return snapshot.data() as DocumentData;
}

const SPORT: Entity = {
  collection: "sports",
  action: "upsertSport",
  roles: OWNER_ONLY,
  serverFields: [],
  fields: {
    name: { parse: text(2, 60), required: true },
    category: { parse: oneOf(SPORT_CATEGORIES), required: true },
    eraLink: { parse: oneOf(ERAS), required: true },
    iconKey: {
      parse: text(1, 40, /^[a-z0-9_-]+$/, "must be lowercase letters, digits, _ or -"),
      required: true,
    },
    predictionsEnabled: { parse: bool, default: true },
    checkInEnabled: { parse: bool, default: true },
    // How scorers score this sport in URJA Admin (#114). `null` means not set up yet.
    scoring: { parse: nullable((value, field) => parseScoring(value, field)), default: null },
  },
  resolve: async (doc, reader) => {
    // Scorers would see buttons change mid-match, so scoring is frozen while any match of this
    // sport is LIVE. Other sport fields can still change.
    const changesScoring =
      reader.existing !== null &&
      JSON.stringify(toJson(reader.existing.scoring ?? null)) !== JSON.stringify(toJson(doc.scoring ?? null));
    if (changesScoring) {
      const live = await reader.transaction.get(
        reader.firestore
          .collection("matches")
          .where("sportId", "==", reader.id)
          .where("status", "==", "LIVE")
          .limit(1),
      );
      if (!live.empty) {
        throw new HttpsError(
          "failed-precondition",
          "A match of this sport is live, so its scoring can't change until it ends.",
          { field: "scoring", reason: "SPORT_LIVE" },
        );
      }
    }
    return {};
  },
};

const EVENT: Entity = {
  collection: "events",
  action: "upsertEvent",
  roles: SPORT_SCOPED,
  sportOf: async (doc) => doc.sportId,
  serverFields: ["slotsTaken", "venueName"],
  onCreate: { slotsTaken: 0 },
  fields: {
    name: { parse: text(3, 60), required: true },
    sportId: { parse: documentId, required: true },
    category: { parse: oneOf(SPORT_CATEGORIES), required: true },
    eraLink: { parse: oneOf(ERAS), required: true },
    rulesSummary: { parse: text(0, 300), default: "" },
    minTeamSize: { parse: wholeNumber(1, 50), required: true },
    maxTeamSize: { parse: wholeNumber(1, 50), required: true },
    scheduleLabel: { parse: text(0, 60), default: "" },
    venueId: { parse: documentId, required: true },
    prizePool: { parse: text(0, 60), default: "" },
    maxSlots: { parse: wholeNumber(1, 10000), required: true },
    registrationOpen: { parse: bool, default: false },
    registrationOpensAt: { parse: nullable(instant), default: null },
    registrationClosesAt: { parse: nullable(instant), default: null },
    eligibility: {
      parse: nullable(
        object({
          collegeIds: { parse: list(documentId, 200, true) },
          gender: { parse: oneOf(ELIGIBILITY_GENDERS) },
        }),
      ),
      default: null,
    },
  },
  validate: (doc) => {
    if ((doc.minTeamSize as number) > (doc.maxTeamSize as number)) {
      throw invalidField(
        "maxTeamSize",
        "maxTeamSize must be a whole number from minTeamSize to 50.",
      );
    }
    if ((doc.maxSlots as number) < ((doc.slotsTaken as number | undefined) ?? 0)) {
      throw invalidField(
        "maxSlots",
        `maxSlots can't be below the ${doc.slotsTaken} slots already taken.`,
      );
    }
    const opens = doc.registrationOpensAt as Timestamp | null;
    const closes = doc.registrationClosesAt as Timestamp | null;
    if (opens && closes && closes.toMillis() <= opens.toMillis()) {
      throw invalidField(
        "registrationClosesAt",
        "registrationClosesAt must be after registrationOpensAt.",
      );
    }
  },
  resolve: async (doc, reader) => {
    await requireLinked(reader, "sports", doc.sportId as string, "sportId");
    const venue = await requireLinked(reader, "venues", doc.venueId as string, "venueId");
    const eligibility = doc.eligibility as { collegeIds?: string[] } | null;
    for (const [index, collegeId] of (eligibility?.collegeIds ?? []).entries()) {
      await requireLinked(reader, "colleges", collegeId, `eligibility.collegeIds[${index}]`);
    }
    return { derived: { venueName: venue.name } };
  },
};

const COLLEGE: Entity = {
  roles: OWNER_ONLY,
  collection: "colleges",
  action: "upsertCollege",
  serverFields: [],
  fields: {
    name: { parse: text(3, 80), required: true },
    shortName: { parse: SHORT_NAME, required: true },
    city: { parse: text(2, 60), required: true },
    emailDomains: {
      parse: list(
        (value, field) =>
          text(
            3,
            253,
            /^(?=.{3,253}$)([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$/,
            "must be a lowercase domain such as thapar.edu",
          )(typeof value === "string" ? value.toLowerCase() : value, field),
        10,
        true,
      ),
      default: [],
    },
    logoUrl: { parse: nullable(httpsUrl), default: null },
  },
  resolve: async (doc, reader) => {
    // Names are unique, ignoring case. The catalogue holds tens of colleges, so a full read is cheap.
    const all = await reader.transaction.get(reader.firestore.collection("colleges"));
    const name = (doc.name as string).toLowerCase();
    const clash = all.docs.find(
      (other) => other.id !== reader.id && String(other.data().name ?? "").toLowerCase() === name,
    );
    if (clash) {
      throw invalidField("name", `name is already used by college "${clash.id}".`);
    }
    return {};
  },
};

const PLAYER = object({
  name: { parse: text(1, 60), required: true },
  jerseyNo: { parse: wholeNumber(0, 999) },
  role: { parse: text(1, 30) },
});

const TEAM: Entity = {
  collection: "teams",
  action: "upsertTeam",
  roles: SPORT_SCOPED,
  // A team's sport is its event's sport.
  sportOf: async (doc, reader) =>
    typeof doc.eventId === "string"
      ? (await reader.transaction.get(reader.firestore.collection("events").doc(doc.eventId))).get("sportId")
      : undefined,
  serverFields: [],
  fields: {
    eventId: { parse: documentId, required: true },
    collegeId: { parse: documentId, required: true },
    name: { parse: text(2, 60), required: true },
    shortName: { parse: SHORT_NAME, required: true },
    players: { parse: list(PLAYER, 50), default: [] },
    registrationId: { parse: nullable(documentId), default: null },
  },
  resolve: async (doc, reader) => {
    await requireLinked(reader, "events", doc.eventId as string, "eventId");
    await requireLinked(reader, "colleges", doc.collegeId as string, "collegeId");
    return {};
  },
};

export function coordinatesLabel(lat: number, lng: number): string {
  const latitude = `${Math.abs(lat).toFixed(4)}° ${lat < 0 ? "S" : "N"}`;
  const longitude = `${Math.abs(lng).toFixed(4)}° ${lng < 0 ? "W" : "E"}`;
  return `${latitude}, ${longitude}`;
}

const VENUE: Entity = {
  roles: OWNER_ONLY,
  collection: "venues",
  action: "upsertVenue",
  serverFields: ["coordinatesLabel"],
  fields: {
    name: { parse: text(3, 60), required: true },
    campusZone: { parse: text(0, 60), default: "" },
    lat: { parse: decimal(-90, 90), required: true },
    lng: { parse: decimal(-180, 180), required: true },
    addressText: { parse: text(3, 200), required: true },
    mapsUrl: { parse: nullable(httpsUrl), default: null },
    sportsHosted: { parse: list(text(1, 60), 20, true), default: [] },
    capacity: { parse: wholeNumber(0, 1000000), required: true },
    photoUrl: { parse: nullable(httpsUrl), default: null },
  },
  resolve: async (doc, reader) => {
    // Events copy the venue's name; keep those copies current when it changes.
    const renamed = reader.existing !== null && reader.existing.name !== doc.name;
    const linked = renamed
      ? await reader.transaction.get(
          reader.firestore.collection("events").where("venueId", "==", reader.id),
        )
      : null;
    return {
      derived: { coordinatesLabel: coordinatesLabel(doc.lat as number, doc.lng as number) },
      afterWrite: (transaction) => {
        for (const event of linked?.docs ?? []) {
          transaction.update(event.ref, { venueName: doc.name });
        }
      },
    };
  },
};

export const CATALOG_ENTITIES: Record<CatalogCollection, Entity> = {
  sports: SPORT,
  events: EVENT,
  colleges: COLLEGE,
  teams: TEAM,
  venues: VENUE,
};

// ----- Upsert -----------------------------------------------------------------------------------

export type UpsertResult = {
  id: string;
  /** True when this call created the document. */
  created: boolean;
  /** False when the document already held these values; nothing was written or audited. */
  changed: boolean;
};

/** Converts stored values to plain JSON: Timestamps become ISO strings. */
export function toJson(value: unknown): unknown {
  if (value instanceof Timestamp) return value.toDate().toISOString();
  if (Array.isArray(value)) return value.map(toJson);
  if (typeof value === "object" && value !== null) {
    return Object.fromEntries(Object.entries(value).map(([key, inner]) => [key, toJson(inner)]));
  }
  return value;
}

function sameValues(a: Doc, b: Doc): boolean {
  const keys = new Set([...Object.keys(a), ...Object.keys(b)]);
  for (const key of keys) {
    if (JSON.stringify(toJson(a[key])) !== JSON.stringify(toJson(b[key]))) return false;
  }
  return true;
}

function pick(source: Doc, keys: string[]): Doc {
  return Object.fromEntries(keys.filter((key) => key in source).map((key) => [key, source[key]]));
}

type ParsedUpsert = {
  id: string;
  platform: ReturnType<typeof parsePlatform>;
  reason?: string;
  values: Doc;
};

function parseUpsert(entity: Entity, fields: Record<string, FieldSpec>, value: unknown): ParsedUpsert {
  if (typeof value !== "object" || value === null || Array.isArray(value)) {
    throw new HttpsError("invalid-argument", "Provide the document's id, platform and fields.");
  }
  const data = value as Record<string, unknown>;
  const id = documentId(data.id, "id") as string;
  const platform = parsePlatform(data.platform);
  const reason = parseReason(data.reason);

  const values: Doc = {};
  for (const [key, fieldValue] of Object.entries(data)) {
    if (key === "id" || key === "platform" || key === "reason") continue;
    if (fieldValue === undefined) continue;
    if (
      COMMON_SERVER_FIELDS.includes(key) ||
      entity.serverFields.includes(key) ||
      (entity.factChecked && FACT_CHECK_FIELDS.includes(key))
    ) {
      throw invalidField(key, `${key} is set by the server and can't be sent.`);
    }
    const spec = fields[key];
    if (!spec) throw invalidField(key, `${key} is not a field of ${entity.collection}.`);
    values[key] = spec.parse(fieldValue, key);
  }
  return { id, platform, reason, values };
}

/**
 * Creates the document when `id` is new, or merges the sent fields into it. The merged document is
 * validated as a whole, links are checked, and the write commits with its audit entry.
 */
export async function upsertCatalogDocument(
  entity: Entity,
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<UpsertResult> {
  const caller = await requireStaff(request, firestore, ...(entity.roles ?? CATALOG_ROLES));
  const fields = { ...COMMON_FIELDS, ...entity.fields };
  const editable = Object.keys(fields);
  const { id, platform, reason, values } = parseUpsert(entity, fields, request.data);
  if (entity.fixedId !== undefined && id !== entity.fixedId) {
    throw invalidField("id", `id must be "${entity.fixedId}" for ${entity.collection}.`);
  }
  const serverFields = entity.factChecked ? [...entity.serverFields, ...FACT_CHECK_FIELDS] : entity.serverFields;
  const ref: DocumentReference = firestore.collection(entity.collection).doc(id);

  return firestore.runTransaction(async (transaction) => {
    // An owner's token outlives a demotion by up to an hour; the stored record decides (#156).
    if (caller.role === "owner" && !(await isStoredOwner(firestore, caller.uid, transaction))) {
      throw new HttpsError("permission-denied", "Your account does not have access to this action.");
    }
    const snapshot = await transaction.get(ref);
    const existing = snapshot.exists ? (snapshot.data() as Doc) : null;

    let merged: Doc;
    if (existing === null) {
      for (const [key, spec] of Object.entries(fields)) {
        if (spec.required && values[key] === undefined) {
          throw invalidField(key, `${key} is required to create a document in ${entity.collection}.`);
        }
      }
      const defaults = Object.fromEntries(
        Object.entries(fields)
          .filter(([, spec]) => spec.default !== undefined)
          .map(([key, spec]) => [key, spec.default]),
      );
      merged = { ...defaults, ...entity.onCreate, ...values };
    } else {
      merged = { ...existing, ...values };
    }

    if (entity.factChecked) {
      // Any change to the content itself, or to whether it's sample, needs a fresh fact check by
      // someone else. `contentVersion` counts those changes so a check applies to the version read.
      const checkedKeys = [
        ...Object.keys(entity.fields).filter((key) => !entity.uncheckedFields?.includes(key)),
        "isSample",
      ];
      const contentChanged =
        existing === null ||
        checkedKeys.some(
          (key) => JSON.stringify(toJson(existing[key] ?? null)) !== JSON.stringify(toJson(merged[key] ?? null)),
        );
      if (contentChanged) {
        merged.contentEditedBy = caller.uid;
        merged.contentVersion = (typeof existing?.contentVersion === "number" ? existing.contentVersion : 0) + 1;
        merged.factCheckedBy = null;
        merged.factCheckedAt = null;
      }
      if (merged.published === true && (typeof merged.factCheckedBy !== "string" || merged.factCheckedBy === merged.contentEditedBy)) {
        throw new HttpsError(
          "failed-precondition",
          "This can't be published until someone other than its last editor has fact-checked it.",
          { field: "published", reason: "NOT_FACT_CHECKED" },
        );
      }
    }
    entity.validate?.(merged, existing);
    const reader = { transaction, firestore, id, existing };
    const { derived = {}, afterWrite } = (await entity.resolve?.(merged, reader)) ?? {};
    if (entity.sportOf) {
      requireCoordinated(
        await coordinatedSports(firestore, caller, transaction),
        await entity.sportOf(merged, reader),
        ...(existing ? [await entity.sportOf(existing, reader)] : []),
      );
    }

    const tracked = [...editable, ...serverFields];
    const before = existing === null ? null : pick(existing, tracked);
    const after = pick({ ...merged, ...derived }, tracked);
    if (before !== null && sameValues(before, after)) {
      return { id, created: false, changed: false };
    }

    const now = FieldValue.serverTimestamp();
    const stamp = { updatedAt: now, updatedBy: caller.uid };
    if (existing === null) {
      transaction.create(ref, { ...after, ...stamp, createdAt: now });
    } else {
      transaction.update(ref, { ...after, ...stamp });
    }
    afterWrite?.(transaction);
    writeAuditEntry(transaction, firestore, {
      actor: caller,
      platform,
      action: entity.action,
      target: ref.path,
      before,
      after,
      reason,
    });
    return { id, created: existing === null, changed: true };
  });
}

export const upsertSportHandler = (request: AdminRequest<unknown>, firestore: Firestore) =>
  upsertCatalogDocument(SPORT, request, firestore);
export const upsertEventHandler = (request: AdminRequest<unknown>, firestore: Firestore) =>
  upsertCatalogDocument(EVENT, request, firestore);
export const upsertCollegeHandler = (request: AdminRequest<unknown>, firestore: Firestore) =>
  upsertCatalogDocument(COLLEGE, request, firestore);
export const upsertTeamHandler = (request: AdminRequest<unknown>, firestore: Firestore) =>
  upsertCatalogDocument(TEAM, request, firestore);
export const upsertVenueHandler = (request: AdminRequest<unknown>, firestore: Firestore) =>
  upsertCatalogDocument(VENUE, request, firestore);

// ----- List -------------------------------------------------------------------------------------

export type CatalogListing = Partial<Record<CatalogCollection, Array<{ id: string } & Doc>>>;

/**
 * `listCatalog({ collection? })`, owner, organiser or coordinator. Returns every document, drafts included,
 * ordered by `sortOrder` then id. Without `collection` it returns all five.
 */
export async function listCatalogHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<CatalogListing> {
  await requireStaff(request, firestore, ...CATALOG_LIST_ROLES);
  const data =
    typeof request.data === "object" && request.data !== null && !Array.isArray(request.data)
      ? (request.data as Record<string, unknown>)
      : {};
  const collections =
    data.collection === undefined || data.collection === null
      ? [...CATALOG_COLLECTIONS]
      : [oneOf(CATALOG_COLLECTIONS)(data.collection, "collection") as CatalogCollection];

  const result: CatalogListing = {};
  for (const collection of collections) {
    const snapshot = await firestore.collection(collection).get();
    result[collection] = snapshot.docs
      .map((document): { id: string } & Doc => ({
        id: document.id,
        ...(toJson(document.data()) as Doc),
      }))
      .sort((a, b) => {
        const order = Number(a.sortOrder ?? 0) - Number(b.sortOrder ?? 0);
        return order !== 0 ? order : a.id.localeCompare(b.id);
      });
  }
  return result;
}
