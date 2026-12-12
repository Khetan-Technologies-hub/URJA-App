import {
  FieldPath,
  FieldValue,
  Timestamp,
  type DocumentReference,
  type Firestore,
  type Transaction,
} from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { parsePlatform, parseReason, writeAuditEntry, type AuditActor, type AuditPlatform } from "./audit.js";
import { bool, instant, invalidField, list, object, oneOf, text, toJson, wholeNumber, type Doc } from "./catalog.js";
import { readMatch } from "./matches.js";
import { coordinatedSports, requireCoordinated, stringsOf, requireStaff } from "./assignments.js";
import { type AdminRequest } from "./roles.js";

/**
 * The owner, and coordinators for their own sports (#156), create and edit fixtures (#97, spec §5.9, §6.2). Everything the Users app reads is
 * derived on the server from the catalogue (#96): sport, team names, venue name and the IST day
 * and time labels, so every stored fixture passes `readMatch` and `getMatches` never breaks.
 */
const MATCH_ID = /^[A-Za-z0-9_-]{1,128}$/;
const CATALOG_ID = /^[a-z0-9_-]{1,128}$/;
const MINUTE = 60_000;
const IST_OFFSET = 330 * MINUTE;
const DEFAULT_DURATION_MINUTES = 120;
const MAX_IMPORT_ROWS = 200;
const FIXTURE_ROLES = ["owner", "coordinator"] as const;

const BONUS_QUESTION = object({
  id: { parse: text(1, 40, /^[a-z0-9_]+$/, "must be lowercase letters, digits or _"), required: true },
  kind: { parse: oneOf(["WINNING_MARGIN", "TOP_PERFORMER"]), required: true },
  prompt: { parse: text(1, 60), required: true },
  pointsReward: { parse: wholeNumber(0, 1000), required: true },
  options: { parse: list(text(1, 40), 6, true), required: true },
});

/** Fields an organiser sends. Everything else on a match is derived or owned by match updates. */
const INPUT_FIELDS: Record<string, { parse: (value: unknown, field: string) => unknown; required?: boolean }> = {
  eventId: { parse: catalogId, required: true },
  teamAId: { parse: catalogId, required: true },
  teamBId: { parse: catalogId, required: true },
  venueId: { parse: catalogId, required: true },
  dayNumber: { parse: wholeNumber(1, 30), required: true },
  kickoffAt: { parse: instant, required: true },
  durationMinutes: { parse: wholeNumber(10, 600) },
  stage: { parse: text(1, 60), required: true },
  bonusQuestions: { parse: list(BONUS_QUESTION, 5) },
  isStreamed: { parse: bool },
  streamChannel: { parse: text(0, 60) },
  published: { parse: bool },
  isSample: { parse: bool },
};

function catalogId(value: unknown, field: string): string {
  if (typeof value !== "string" || !CATALOG_ID.test(value)) {
    throw invalidField(field, `${field} must be 1 to 128 characters of lowercase letters, digits, _ or -.`);
  }
  return value;
}

/** `Day 3 · 20 Feb` for the IST calendar date of [millis]. */
export function dayLabel(dayNumber: number, millis: number): string {
  const date = new Date(millis + IST_OFFSET);
  const month = date.toLocaleString("en-GB", { month: "short", timeZone: "UTC" });
  return `Day ${dayNumber} · ${String(date.getUTCDate()).padStart(2, "0")} ${month}`;
}

/** `07:30 PM IST` for [millis]. */
export function startTimeLabel(millis: number): string {
  const date = new Date(millis + IST_OFFSET);
  const hours = date.getUTCHours();
  const minutes = String(date.getUTCMinutes()).padStart(2, "0");
  return `${String(((hours + 11) % 12) + 1).padStart(2, "0")}:${minutes} ${hours < 12 ? "AM" : "PM"} IST`;
}

function istDate(millis: number): string {
  return new Date(millis + IST_OFFSET).toISOString().slice(0, 10);
}

type Input = { id: string; values: Doc };

function parseRow(value: unknown, path = ""): Input {
  if (typeof value !== "object" || value === null || Array.isArray(value)) {
    throw new HttpsError("invalid-argument", "Provide a fixture.");
  }
  const data = value as Record<string, unknown>;
  if (typeof data.id !== "string" || !MATCH_ID.test(data.id)) {
    throw invalidField(`${path}id`, "id must be 1 to 128 letters, digits, _ or -.");
  }
  const values: Doc = {};
  for (const [key, raw] of Object.entries(data)) {
    if (key === "id" || key === "platform" || key === "reason" || raw === undefined) continue;
    const spec = INPUT_FIELDS[key];
    if (!spec) throw invalidField(`${path}${key}`, `${key} isn't a fixture field you can set.`);
    values[key] = spec.parse(raw, `${path}${key}`);
  }
  return { id: data.id, values };
}

/** A fixture ready to write, with what the audit entry needs. */
type Prepared = {
  ref: DocumentReference;
  action: "create" | "update" | "unchanged";
  before: Doc | null;
  after: Doc;
  /** For clash checks against other rows of the same import. */
  window: { start: number; end: number; venueId: string; teams: string[] };
};

/**
 * Reads happen inside the caller's transaction. Catalogue reads are cached, so an import of 200
 * rows reads each event, team and venue once.
 */
class Reader {
  private cache = new Map<string, Promise<Doc | null>>();
  constructor(private transaction: Transaction, private firestore: Firestore) {}

  doc(collection: string, id: string): Promise<Doc | null> {
    const key = `${collection}/${id}`;
    if (!this.cache.has(key)) {
      this.cache.set(
        key,
        this.transaction.get(this.firestore.collection(collection).doc(id)).then((snapshot) => (snapshot.exists ? (snapshot.data() as Doc) : null)),
      );
    }
    return this.cache.get(key)!;
  }

  async linked(collection: string, id: string, field: string): Promise<Doc> {
    const doc = await this.doc(collection, id);
    if (!doc) throw invalidField(field, `${field} "${id}" does not match any document in ${collection}.`);
    return doc;
  }
}

function overlaps(a: { start: number; end: number }, b: { start: number; end: number }): boolean {
  return a.start < b.end && b.start < a.end;
}

/** Validates one fixture against the catalogue, fest days, clashes and predictions. */
async function prepareFixture(
  input: Input,
  firestore: Firestore,
  transaction: Transaction,
  reader: Reader,
  /** The caller's coordinated sports; `null` for the owner (every sport). */
  sports: string[] | null,
  otherRows: Prepared[] = [],
): Promise<Prepared> {
  const ref = firestore.collection("matches").doc(input.id);
  const snapshot = await transaction.get(ref);
  const existing = snapshot.exists ? (snapshot.data() as Doc) : null;
  if (existing && existing.status !== "UPCOMING") {
    throw new HttpsError("failed-precondition", "Only an upcoming fixture can be edited.", { reason: "NOT_UPCOMING" });
  }
  const previous: Doc = existing ?? {};
  const merged: Doc = {
    eventId: previous.eventId,
    teamAId: previous.teamAId,
    teamBId: previous.teamBId,
    venueId: previous.venueId,
    dayNumber: previous.dayNumber,
    kickoffAt: previous.kickoffAt,
    durationMinutes: previous.durationMinutes ?? DEFAULT_DURATION_MINUTES,
    stage: previous.stage,
    bonusQuestions: previous.bonusQuestions ?? [],
    isStreamed: previous.isStreamed ?? false,
    streamChannel: previous.streamChannel ?? "",
    // A fixture written before #97 has no `published` field and is visible; an edit keeps it so.
    published: previous.published ?? existing !== null,
    isSample: previous.isSample ?? false,
    ...input.values,
  };
  // A fixture written before #97 (or by `seed:matches`) has no catalogue IDs, so the first edit
  // must supply them, as a create does.
  for (const [key, spec] of Object.entries(INPUT_FIELDS)) {
    if (spec.required && merged[key] === undefined) {
      throw invalidField(
        key,
        existing
          ? `${key} is required: this fixture was created before fixtures were linked to the catalogue.`
          : `${key} is required to create a fixture.`,
      );
    }
  }
  if (merged.teamAId === merged.teamBId) throw invalidField("teamBId", "A team can't play itself.");
  const kickoff = merged.kickoffAt instanceof Timestamp ? merged.kickoffAt.toMillis() : Number(merged.kickoffAt);
  const end = kickoff + (merged.durationMinutes as number) * MINUTE;

  const event = await reader.linked("events", merged.eventId as string, "eventId");
  const sportId = event.sportId as string;
  // A coordinator may only schedule their sports, and may not move another sport's fixture.
  requireCoordinated(sports, sportId, ...(existing ? [existing.sportId] : []));
  const sport = await reader.doc("sports", sportId);
  const venue = await reader.linked("venues", merged.venueId as string, "venueId");
  const teamA = await reader.linked("teams", merged.teamAId as string, "teamAId");
  const teamB = await reader.linked("teams", merged.teamBId as string, "teamBId");
  for (const [team, field] of [[teamA, "teamAId"], [teamB, "teamBId"]] as const) {
    if (team.eventId !== merged.eventId) throw invalidField(field, `${field} isn't entered in this event.`);
  }

  // The fest days (#106), when set, fix which date each day number is.
  const fest = await reader.doc("festConfig", "current");
  const days = Array.isArray(fest?.days) ? (fest!.days as Array<{ dayNumber: number; date: string }>) : null;
  if (days) {
    const day = days.find((entry) => entry.dayNumber === merged.dayNumber);
    if (!day) throw invalidField("dayNumber", `Day ${merged.dayNumber} isn't one of the fest days.`);
    if (day.date !== istDate(kickoff)) {
      throw invalidField("kickoffAt", `Kickoff must be on day ${merged.dayNumber}'s date, ${day.date} (IST).`);
    }
  }

  // Team or question changes would invalidate predictions already made.
  if (existing) {
    const changesTeams = existing.teamAId !== merged.teamAId || existing.teamBId !== merged.teamBId;
    const changesQuestions = JSON.stringify(existing.bonusQuestions ?? []) !== JSON.stringify(merged.bonusQuestions);
    if (changesTeams || changesQuestions) {
      const predicted = await transaction.get(
        firestore.collectionGroup("matches").where("matchId", "==", input.id).limit(1),
      );
      if (!predicted.empty) {
        throw new HttpsError("failed-precondition", "Fans have already predicted this match, so its teams and questions can't change.", {
          reason: "HAS_PREDICTIONS",
          field: changesTeams ? "teamAId" : "bonusQuestions",
        });
      }
    }
  }

  // Clashes: the venue is booked, or either team is already playing, at an overlapping time.
  const window = { start: kickoff, end, venueId: merged.venueId as string, teams: [merged.teamAId as string, merged.teamBId as string] };
  const candidates = await Promise.all([
    transaction.get(firestore.collection("matches").where("venueId", "==", window.venueId)),
    transaction.get(firestore.collection("matches").where("teamAId", "in", window.teams)),
    transaction.get(firestore.collection("matches").where("teamBId", "in", window.teams)),
  ]);
  const seen = new Set<string>();
  for (const result of candidates) {
    for (const other of result.docs) {
      if (other.id === input.id || seen.has(other.id) || otherRows.some((row) => row.ref.id === other.id)) continue;
      seen.add(other.id);
      const data = other.data();
      if (data.status === "COMPLETED" || !(data.kickoffAt instanceof Timestamp)) continue;
      const span = { start: data.kickoffAt.toMillis(), end: data.kickoffAt.toMillis() + Number(data.durationMinutes ?? DEFAULT_DURATION_MINUTES) * MINUTE };
      if (!overlaps(window, span)) continue;
      if (data.venueId === window.venueId) {
        throw new HttpsError("failed-precondition", `The venue is booked for ${other.id} at that time.`, { reason: "VENUE_CLASH", field: "venueId", matchId: other.id });
      }
      throw new HttpsError("failed-precondition", `A team is already playing ${other.id} at that time.`, { reason: "TEAM_CLASH", field: "teamAId", matchId: other.id });
    }
  }
  for (const row of otherRows) {
    if (row.ref.id === input.id || !overlaps(window, row.window)) continue;
    if (row.window.venueId === window.venueId) {
      throw new HttpsError("failed-precondition", `The venue is booked for ${row.ref.id} at that time.`, { reason: "VENUE_CLASH", field: "venueId", matchId: row.ref.id });
    }
    if (row.window.teams.some((team) => window.teams.includes(team))) {
      throw new HttpsError("failed-precondition", `A team is already playing ${row.ref.id} at that time.`, { reason: "TEAM_CLASH", field: "teamAId", matchId: row.ref.id });
    }
  }

  const derived: Doc = {
    ...merged,
    kickoffAt: Timestamp.fromMillis(kickoff),
    scheduledEndAt: Timestamp.fromMillis(end),
    sportId,
    sport: typeof sport?.name === "string" ? sport.name : sportId,
    teamA: teamA.name,
    teamAShort: teamA.shortName,
    teamB: teamB.name,
    teamBShort: teamB.shortName,
    venueName: venue.name,
    dayLabel: dayLabel(merged.dayNumber as number, kickoff),
    startTimeLabel: startTimeLabel(kickoff),
  };
  const after: Doc = existing
    ? derived
    : {
        ...derived,
        status: "UPCOMING",
        scoreA: "—",
        scoreB: "—",
        countdownLabel: "Upcoming",
        clockOrDetail: "",
        streamViewers: 0,
        lockedAtLabel: null,
      };
  const tracked = Object.keys(after);
  const before = existing ? Object.fromEntries(tracked.map((key) => [key, existing[key] ?? null])) : null;
  const unchanged = before !== null && JSON.stringify(toJson(before)) === JSON.stringify(toJson(after));
  // The full document must be readable by getMatches.
  readMatch(input.id, { ...previous, ...after });
  return { ref, action: existing === null ? "create" : unchanged ? "unchanged" : "update", before, after, window };
}

function write(transaction: Transaction, firestore: Firestore, prepared: Prepared, actor: AuditActor, platform: AuditPlatform, action: string, reason?: string) {
  if (prepared.action === "unchanged") return;
  const now = FieldValue.serverTimestamp();
  const stamp = { updatedAt: now, updatedBy: actor.uid };
  if (prepared.action === "create") transaction.create(prepared.ref, { ...prepared.after, ...stamp, createdAt: now });
  else transaction.update(prepared.ref, { ...prepared.after, ...stamp });
  writeAuditEntry(transaction, firestore, {
    actor,
    platform,
    action,
    target: prepared.ref.path,
    before: prepared.before ? (toJson(prepared.before) as Doc) : null,
    after: toJson(prepared.after) as Doc,
    reason,
  });
}

/**
 * `upsertFixture({ id, platform, reason?, ...fields })`, owner, or a coordinator for their sports
 * (`SPORT_NOT_COORDINATED` otherwise, for the new and the current sport). Creates or edits an
 * UPCOMING fixture. Returns `{ id, created, changed }`. Every refusal writes nothing.
 */
export async function upsertFixtureHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<{ id: string; created: boolean; changed: boolean }> {
  const caller = await requireStaff(request, firestore, ...FIXTURE_ROLES);
  const data = (request.data ?? {}) as Record<string, unknown>;
  const platform = parsePlatform(data.platform);
  const reason = parseReason(data.reason);
  const input = parseRow(request.data);
  return firestore.runTransaction(async (transaction) => {
    const sports = await coordinatedSports(firestore, caller, transaction);
    const prepared = await prepareFixture(input, firestore, transaction, new Reader(transaction, firestore), sports);
    write(transaction, firestore, prepared, caller, platform, "upsertFixture", reason);
    return { id: input.id, created: prepared.action === "create", changed: prepared.action !== "unchanged" };
  });
}

export type ImportRowResult = {
  id: string | null;
  action?: "create" | "update" | "unchanged";
  error?: { message: string; field?: string; reason?: string };
};

/**
 * `importFixtures({ rows, dryRun, platform, reason? })`, owner, or a coordinator for their sports. Validates every row
 * (including clashes between rows) and returns `{ dryRun, valid, rows }`. With `dryRun: false` it
 * writes all rows in one transaction, or nothing if any row is invalid.
 */
export async function importFixturesHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<{ dryRun: boolean; valid: boolean; committed: boolean; rows: ImportRowResult[] }> {
  const caller = await requireStaff(request, firestore, ...FIXTURE_ROLES);
  const data = typeof request.data === "object" && request.data !== null ? (request.data as Record<string, unknown>) : {};
  const platform = parsePlatform(data.platform);
  const reason = parseReason(data.reason);
  if (typeof data.dryRun !== "boolean") throw invalidField("dryRun", "dryRun must be true or false.");
  if (!Array.isArray(data.rows) || data.rows.length < 1 || data.rows.length > MAX_IMPORT_ROWS) {
    throw invalidField("rows", `rows must list 1 to ${MAX_IMPORT_ROWS} fixtures.`);
  }
  const dryRun = data.dryRun;
  const rows = data.rows as unknown[];
  return firestore.runTransaction(async (transaction) => {
    const reader = new Reader(transaction, firestore);
    const sports = await coordinatedSports(firestore, caller, transaction);
    const prepared: Prepared[] = [];
    const results: ImportRowResult[] = [];
    const ids = new Set<string>();
    for (const [index, row] of rows.entries()) {
      try {
        const input = parseRow(row, `rows[${index}].`);
        if (ids.has(input.id)) throw invalidField(`rows[${index}].id`, `id ${input.id} appears twice in the import.`);
        ids.add(input.id);
        const ready = await prepareFixture(input, firestore, transaction, reader, sports, prepared);
        prepared.push(ready);
        results.push({ id: input.id, action: ready.action });
      } catch (error) {
        if (!(error instanceof HttpsError)) throw error;
        const details = (error.details ?? {}) as { field?: string; reason?: string };
        const id = typeof (row as { id?: unknown })?.id === "string" ? ((row as { id: string }).id) : null;
        results.push({ id, error: { message: error.message, field: details.field, reason: details.reason } });
      }
    }
    const valid = results.every((result) => result.error === undefined);
    const committed = valid && !dryRun;
    if (committed) {
      for (const ready of prepared) write(transaction, firestore, ready, caller, platform, "importFixtures", reason);
    }
    return { dryRun, valid, committed, rows: results };
  });
}

/**
 * `getAdminMatches()`, any admin role. A coordinator gets their sports' matches and the ones they
 * organise; a Match organiser (`scorer`) only the ones they organise (#156); everyone else gets
 * every fixture. Drafts included, as `getMatches` returns
 * them plus `published`, `sportId`, `eventId`, `teamAId`, `teamBId`, `venueId`, `durationMinutes`
 * and, once completed, the official result. Ordered by match ID.
 */
export async function getAdminMatchesHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<{ matches: Doc[] }> {
  const caller = await requireStaff(request, firestore, "owner", "organiser", "coordinator", "scorer", "desk", "viewer");
  const limited = caller.role === "coordinator" || caller.role === "scorer";
  const sports = limited ? ((await coordinatedSports(firestore, caller)) ?? []) : [];
  const snapshot = await firestore.collection("matches").orderBy(FieldPath.documentId()).get();
  const visible = limited
    ? snapshot.docs.filter(
        (document) =>
          stringsOf(document.get("organiserUids")).includes(caller.uid) || sports.includes(document.get("sportId")),
      )
    : snapshot.docs;
  return {
    matches: visible.map((document) => {
      const data = document.data() as Doc;
      return {
        ...readMatch(document.id, data),
        published: data.published !== false,
        sportId: typeof data.sportId === "string" ? data.sportId : null,
        eventId: data.eventId ?? null,
        teamAId: data.teamAId ?? null,
        teamBId: data.teamBId ?? null,
        durationMinutes: data.durationMinutes ?? null,
        isSample: data.isSample === true,
      };
    }),
  };
}
