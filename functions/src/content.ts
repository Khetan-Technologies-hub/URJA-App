import { FieldValue, Timestamp, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { parsePlatform, parseReason, writeAuditEntry } from "./audit.js";
import {
  CATALOG_ROLES,
  ERAS,
  documentId,
  httpsUrl,
  instant,
  invalidField,
  list,
  nullable,
  object,
  oneOf,
  requireLinked,
  text,
  toJson,
  upsertCatalogDocument,
  wholeNumber,
  type Doc,
  type Entity,
} from "./catalog.js";
import { requireStaff } from "./assignments.js";
import { type AdminRequest } from "./roles.js";

/**
 * Fest settings and editorial content (#106, spec §5.1–5.5), written only by these callables and
 * read by the Users app once published. Every collection is fact-checked: a second person must
 * check it (`factCheckContent`) before `published: true` is accepted.
 */
export const CONTENT_COLLECTIONS = [
  "festConfig",
  "eraContent",
  "heritageSports",
  "legends",
  "pastEditions",
  "udaanMilestones",
  "futureChampions",
] as const;
export type ContentCollection = (typeof CONTENT_COLLECTIONS)[number];

export const PRIMARY_CTAS = ["TICKET", "WATCH_LIVE", "PREDICT", "NONE"] as const;
const ICON_KEY = text(1, 40, /^[a-z0-9_-]+$/, "must be lowercase letters, digits, _ or -");
const DATE = text(10, 10, /^\d{4}-\d{2}-\d{2}$/, "must be a date like 2027-02-18");
const APP_VERSION = text(1, 20, /^\d+(\.\d+){0,3}$/, "must be a version like 1.4.0");

/** The IST calendar date (`YYYY-MM-DD`) of a moment. */
function istDate(timestamp: Timestamp): string {
  return new Date(timestamp.toMillis() + 330 * 60_000).toISOString().slice(0, 10);
}

const FEST_CONFIG: Entity = {
  collection: "festConfig",
  action: "upsertFestConfig",
  serverFields: [],
  factChecked: true,
  fixedId: "current",
  // The minimum app version is an operational switch, not a fact: changing it keeps festConfig live.
  uncheckedFields: ["minAppVersion"],
  fields: {
    editionLabel: { parse: text(1, 40), required: true },
    hostInstitution: { parse: text(1, 80), required: true },
    festStartAt: { parse: instant, required: true },
    festEndAt: { parse: instant, required: true },
    timezone: { parse: oneOf(["Asia/Kolkata"]), default: "Asia/Kolkata" },
    days: {
      parse: list(
        object({
          dayNumber: { parse: wholeNumber(1, 30), required: true },
          date: { parse: DATE, required: true },
          era: { parse: oneOf(ERAS), required: true },
        }),
        30,
      ),
      required: true,
    },
    minAppVersion: {
      parse: nullable(object({ android: { parse: APP_VERSION }, ios: { parse: APP_VERSION } })),
      default: null,
    },
  },
  validate: (doc) => {
    const start = doc.festStartAt as Timestamp;
    const end = doc.festEndAt as Timestamp;
    if (end.toMillis() <= start.toMillis()) {
      throw invalidField("festEndAt", "festEndAt must be after festStartAt.");
    }
    const days = doc.days as Array<{ dayNumber: number; date: string }>;
    if (days.length === 0) throw invalidField("days", "List at least one fest day.");
    days.forEach((day, index) => {
      if (day.dayNumber !== index + 1) {
        throw invalidField(`days[${index}].dayNumber`, "Days must be numbered 1, 2, 3… in order.");
      }
      if (day.date < istDate(start) || day.date > istDate(end)) {
        throw invalidField(`days[${index}].date`, "Each day's date must fall inside the fest window (IST).");
      }
      if (index > 0 && Date.parse(`${day.date}T00:00:00Z`) - Date.parse(`${days[index - 1].date}T00:00:00Z`) !== 86_400_000) {
        throw invalidField(`days[${index}].date`, "Each day must be the calendar day after the one before.");
      }
    });
  },
};

const ERA_CONTENT: Entity = {
  collection: "eraContent",
  action: "upsertEraContent",
  serverFields: [],
  factChecked: true,
  fields: {
    heroTitle: { parse: text(1, 60), required: true },
    heroMatchId: { parse: nullable(documentId), default: null },
    heroVenueText: { parse: nullable(text(1, 80)), default: null },
    heroKickoffText: { parse: nullable(text(1, 40)), default: null },
    primaryCta: { parse: oneOf(PRIMARY_CTAS), required: true },
    rewardText: { parse: nullable(text(1, 40)), default: null },
    keyMoments: {
      parse: list(object({ label: { parse: text(1, 16), required: true }, iconKey: { parse: ICON_KEY, required: true } }), 6),
      default: [],
    },
  },
  validate: (doc) => {
    if (doc.heroMatchId !== null && (doc.heroVenueText !== null || doc.heroKickoffText !== null)) {
      throw invalidField("heroVenueText", "Leave the venue and kickoff text empty when a hero match is set; they come from the match.");
    }
  },
  resolve: async (doc, reader) => {
    if (typeof doc.heroMatchId === "string") await requireLinked(reader, "matches", doc.heroMatchId, "heroMatchId");
    return {};
  },
};

/** `eraContent` IDs are the era in lowercase. */
function eraContentId(id: string): void {
  if (!ERAS.map((era) => era.toLowerCase()).includes(id)) {
    throw invalidField("id", `id must be one of ${ERAS.map((era) => era.toLowerCase()).join(", ")}.`);
  }
}

const HERITAGE_SPORT: Entity = {
  collection: "heritageSports",
  action: "upsertHeritageSport",
  serverFields: [],
  factChecked: true,
  fields: {
    era: { parse: oneOf(["AADI", "VIRASAT"]), required: true },
    name: { parse: text(2, 40), required: true },
    traditionalTitle: { parse: text(0, 60), default: "" },
    period: { parse: text(0, 60), default: "" },
    originRegion: { parse: text(0, 60), default: "" },
    summary: { parse: text(1, 240), required: true },
    historyStory: { parse: text(0, 1500), default: "" },
    howItIsPlayed: { parse: text(0, 1500), default: "" },
    urjaFormatAndRules: { parse: list(text(1, 200), 10), required: true },
    iconKey: { parse: ICON_KEY, required: true },
    linkedSportId: { parse: nullable(documentId), default: null },
  },
  validate: (doc) => {
    if ((doc.urjaFormatAndRules as unknown[]).length === 0) {
      throw invalidField("urjaFormatAndRules", "List at least one URJA format or rule.");
    }
  },
  resolve: async (doc, reader) => {
    if (typeof doc.linkedSportId === "string") await requireLinked(reader, "sports", doc.linkedSportId, "linkedSportId");
    return {};
  },
};

const LEGEND: Entity = {
  collection: "legends",
  action: "upsertLegend",
  serverFields: [],
  factChecked: true,
  fields: {
    name: { parse: text(2, 60), required: true },
    sport: { parse: text(2, 40), required: true },
    eraYears: { parse: text(0, 40), default: "" },
    headline: { parse: text(1, 60), required: true },
    story: { parse: text(1, 1200), required: true },
    keyStats: { parse: list(text(1, 80), 6), required: true },
    quote: { parse: nullable(text(1, 200)), default: null },
    imageDescription: { parse: text(1, 200), required: true },
    imageUrl: { parse: nullable(httpsUrl), default: null },
    era: { parse: nullable(oneOf(ERAS)), default: null },
  },
  validate: (doc) => {
    if ((doc.keyStats as unknown[]).length === 0) throw invalidField("keyStats", "List at least one key stat.");
  },
};

const PAST_EDITION: Entity = {
  collection: "pastEditions",
  action: "upsertPastEdition",
  serverFields: [],
  factChecked: true,
  fields: {
    year: { parse: wholeNumber(2000, 2100), required: true },
    tagline: { parse: text(0, 120), default: "" },
    championCollegeId: { parse: nullable(documentId), default: null },
    runnerUpCollegeId: { parse: nullable(documentId), default: null },
    collegesCount: { parse: wholeNumber(0, 1000), default: 0 },
    athletesCount: { parse: wholeNumber(0, 100000), default: 0 },
    highlights: { parse: list(text(1, 200), 10), default: [] },
  },
  resolve: async (doc, reader) => {
    if (String(doc.year) !== reader.id) throw invalidField("year", "year must match the document id, e.g. id 2026 for year 2026.");
    for (const field of ["championCollegeId", "runnerUpCollegeId"]) {
      if (typeof doc[field] === "string") await requireLinked(reader, "colleges", doc[field] as string, field);
    }
    return {};
  },
};

const UDAAN_MILESTONE: Entity = {
  collection: "udaanMilestones",
  action: "upsertUdaanMilestone",
  serverFields: [],
  factChecked: true,
  fields: {
    year: { parse: text(1, 20), required: true },
    title: { parse: text(1, 80), required: true },
    detail: { parse: text(1, 400), required: true },
  },
};

const FUTURE_CHAMPION: Entity = {
  collection: "futureChampions",
  action: "upsertFutureChampion",
  serverFields: [],
  factChecked: true,
  fields: {
    name: { parse: text(1, 60), required: true },
    discipline: { parse: text(1, 40), required: true },
    badge: { parse: text(0, 30), default: "" },
    achievement: { parse: text(1, 300), required: true },
  },
};

export const CONTENT_ENTITIES: Record<ContentCollection, Entity> = {
  festConfig: FEST_CONFIG,
  eraContent: ERA_CONTENT,
  heritageSports: HERITAGE_SPORT,
  legends: LEGEND,
  pastEditions: PAST_EDITION,
  udaanMilestones: UDAAN_MILESTONE,
  futureChampions: FUTURE_CHAMPION,
};

function idOf(request: AdminRequest<unknown>): unknown {
  return typeof request.data === "object" && request.data !== null ? (request.data as Doc).id : undefined;
}

export const upsertFestConfigHandler = (request: AdminRequest<unknown>, firestore: Firestore) =>
  upsertCatalogDocument(FEST_CONFIG, request, firestore);
export const upsertEraContentHandler = async (request: AdminRequest<unknown>, firestore: Firestore) => {
  await requireStaff(request, firestore, ...CATALOG_ROLES);
  eraContentId(String(idOf(request)));
  return upsertCatalogDocument(ERA_CONTENT, request, firestore);
};
export const upsertHeritageSportHandler = (request: AdminRequest<unknown>, firestore: Firestore) =>
  upsertCatalogDocument(HERITAGE_SPORT, request, firestore);
export const upsertLegendHandler = (request: AdminRequest<unknown>, firestore: Firestore) =>
  upsertCatalogDocument(LEGEND, request, firestore);
export const upsertPastEditionHandler = (request: AdminRequest<unknown>, firestore: Firestore) =>
  upsertCatalogDocument(PAST_EDITION, request, firestore);
export const upsertUdaanMilestoneHandler = (request: AdminRequest<unknown>, firestore: Firestore) =>
  upsertCatalogDocument(UDAAN_MILESTONE, request, firestore);
export const upsertFutureChampionHandler = (request: AdminRequest<unknown>, firestore: Firestore) =>
  upsertCatalogDocument(FUTURE_CHAMPION, request, firestore);

/**
 * `factCheckContent({ collection, id, contentVersion, platform, reason? })`, owner or organiser.
 * Records the caller as the fact-checker of the content they read: `contentVersion` must be the
 * document's current one (from `listContent`), or it's refused (`STALE`) because someone has
 * changed it since. Refused (`SAME_PERSON`) when the caller made the last content edit. Audited.
 */
export async function factCheckContentHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<{ id: string; factCheckedBy: string }> {
  const caller = await requireStaff(request, firestore, ...CATALOG_ROLES);
  const data = typeof request.data === "object" && request.data !== null ? (request.data as Doc) : {};
  const collection = oneOf(CONTENT_COLLECTIONS)(data.collection, "collection") as ContentCollection;
  const id = documentId(data.id, "id") as string;
  const contentVersion = wholeNumber(1, 1_000_000)(data.contentVersion, "contentVersion") as number;
  const platform = parsePlatform(data.platform);
  const reason = parseReason(data.reason);
  const ref = firestore.collection(collection).doc(id);
  return firestore.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(ref);
    if (!snapshot.exists) throw new HttpsError("not-found", `No ${collection} document has the id "${id}".`);
    if (snapshot.get("contentVersion") !== contentVersion) {
      throw new HttpsError(
        "failed-precondition",
        "This content has changed since you read it. Reload it and check the current version.",
        { reason: "STALE", contentVersion: snapshot.get("contentVersion") ?? null },
      );
    }
    const editedBy = snapshot.get("contentEditedBy");
    if (editedBy === caller.uid) {
      throw new HttpsError("failed-precondition", "Someone other than the last editor must fact-check this.", {
        reason: "SAME_PERSON",
      });
    }
    const before = { factCheckedBy: snapshot.get("factCheckedBy") ?? null, contentVersion };
    const now = FieldValue.serverTimestamp();
    transaction.update(ref, { factCheckedBy: caller.uid, factCheckedAt: now, updatedAt: now, updatedBy: caller.uid });
    writeAuditEntry(transaction, firestore, {
      actor: caller,
      platform,
      action: "factCheckContent",
      target: ref.path,
      before,
      after: { factCheckedBy: caller.uid, contentVersion },
      reason,
    });
    return { id, factCheckedBy: caller.uid };
  });
}

/**
 * `listContent({ collection? })`, owner or organiser. Every document, drafts included, with
 * fact-check state; timestamps as ISO-8601 strings. Without `collection`, all seven.
 */
export async function listContentHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<Partial<Record<ContentCollection, Array<{ id: string } & Doc>>>> {
  await requireStaff(request, firestore, ...CATALOG_ROLES);
  const data = typeof request.data === "object" && request.data !== null ? (request.data as Doc) : {};
  const collections =
    data.collection === undefined || data.collection === null
      ? [...CONTENT_COLLECTIONS]
      : [oneOf(CONTENT_COLLECTIONS)(data.collection, "collection") as ContentCollection];
  const result: Partial<Record<ContentCollection, Array<{ id: string } & Doc>>> = {};
  for (const collection of collections) {
    const snapshot = await firestore.collection(collection).get();
    result[collection] = snapshot.docs
      .map((document): { id: string } & Doc => ({ id: document.id, ...(toJson(document.data()) as Doc) }))
      .sort((a, b) => Number(a.sortOrder ?? 0) - Number(b.sortOrder ?? 0) || a.id.localeCompare(b.id));
  }
  return result;
}
