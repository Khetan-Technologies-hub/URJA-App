import { applyCredit, readCreditContext } from "./points.js";
import { FieldValue, Timestamp, type DocumentReference, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { parsePlatform, parseReason, writeAuditEntry } from "./audit.js";
import { requireStaff } from "./assignments.js";
import { ADMIN_ROLES, type AdminRequest } from "./roles.js";
import { isValidSportId } from "./matches.js";

/** Mirrors `PointsConfig.VENUE_CHECKIN_POINTS` in the app. */
export const VENUE_CHECKIN_POINTS = 150;
/** Mirrors `PointsConfig.MAX_CHECKINS_PER_DAY` in the app. */
export const MAX_CHECKINS_PER_DAY = 5;
/** A claim is accepted up to this long after the start, even if the match has finished. */
export const CLAIM_WINDOW_MILLIS = 6 * 60 * 60 * 1000;
/** Fixes less accurate than this are rejected. */
export const MAX_FIX_ACCURACY_METERS = 100;
/** Fixes taken further than this from server time are rejected. */
export const MAX_FIX_AGE_MILLIS = 2 * 60 * 1000;

const MINUTE_MILLIS = 60 * 1000;
const DAY_MILLIS = 24 * 60 * MINUTE_MILLIS;
/** IST is UTC+05:30 with no daylight saving. */
const IST_OFFSET_MILLIS = 330 * MINUTE_MILLIS;
const EARTH_RADIUS_METERS = 6_371_008.8;
const MATCH_ID_PATTERN = /^[A-Za-z0-9_-]{1,128}$/;

export type CheckInState = "NOT_OPEN" | "AVAILABLE" | "PENDING" | "VERIFIED" | "EXPIRED";

export type CheckInReason =
  | "NOT_LIVE"
  | "NOT_OPEN"
  | "ALREADY_VERIFIED"
  | "NO_START"
  | "TOO_EARLY"
  | "WINDOW_EXPIRED"
  | "DAILY_LIMIT"
  | "OUTSIDE_RADIUS"
  | "INACCURATE_FIX"
  | "STALE_FIX"
  | "MOCK_LOCATION"
  | "INVALID_FIX";

export type CheckInResponse = {
  state: CheckInState;
  minStayMinutes?: number;
  radiusMeters?: number;
  startedAtMillis?: number;
  claimableAtMillis?: number;
  pointsAwarded?: number;
};

type HandlerRequest = {
  data: unknown;
  auth: { uid: string } | null;
};

/** Returns the current server time in epoch milliseconds. Tests pass a fixed clock. */
export type Clock = () => number;

type Fix = { lat: number; lng: number; accuracyMeters: number; takenAtMillis: number; isMock: boolean };

type CheckInSite = { lat: number; lng: number; radiusMeters: number; minStayMinutes: number };

type CheckInRecord = {
  matchId: string;
  sportId: string;
  status: "PENDING" | "VERIFIED";
  startedAtMillis: number;
  minStayMinutes: number;
  claimableAtMillis: number;
  pointsAwarded: number;
};

function reject(
  code: "failed-precondition" | "invalid-argument" | "resource-exhausted",
  reason: CheckInReason,
  message: string,
  extra: Record<string, number> = {},
): never {
  throw new HttpsError(code, message, { reason, ...extra });
}

function requireUid(request: HandlerRequest): string {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in to check in at the venue.");
  }
  return request.auth.uid;
}

function requestObject(value: unknown): Record<string, unknown> {
  if (typeof value !== "object" || value === null || Array.isArray(value)) {
    throw new HttpsError("invalid-argument", "Provide a check-in request.");
  }
  return value as Record<string, unknown>;
}

function parseMatchId(data: Record<string, unknown>): string {
  if (typeof data.matchId !== "string" || !MATCH_ID_PATTERN.test(data.matchId)) {
    throw new HttpsError("invalid-argument", "Provide a valid match ID.");
  }
  return data.matchId;
}

function isFiniteNumber(value: unknown): value is number {
  return typeof value === "number" && Number.isFinite(value);
}

/** Validates the app's GPS fix against the server clock. */
export function parseFix(value: unknown, nowMillis: number): Fix {
  if (typeof value !== "object" || value === null || Array.isArray(value)) {
    reject("invalid-argument", "INVALID_FIX", "Provide a location fix.");
  }
  const fix = value as Record<string, unknown>;
  if (
    !isFiniteNumber(fix.lat) ||
    fix.lat < -90 ||
    fix.lat > 90 ||
    !isFiniteNumber(fix.lng) ||
    fix.lng < -180 ||
    fix.lng > 180 ||
    !isFiniteNumber(fix.accuracyMeters) ||
    fix.accuracyMeters < 0 ||
    typeof fix.takenAtMillis !== "number" ||
    !Number.isSafeInteger(fix.takenAtMillis) ||
    typeof fix.isMock !== "boolean"
  ) {
    reject("invalid-argument", "INVALID_FIX", "The location fix is not valid.");
  }
  if (fix.isMock) {
    reject("invalid-argument", "MOCK_LOCATION", "Mock locations can't be used to check in.");
  }
  if (fix.accuracyMeters > MAX_FIX_ACCURACY_METERS) {
    reject("invalid-argument", "INACCURATE_FIX", "The location fix is not accurate enough.");
  }
  if (Math.abs(nowMillis - fix.takenAtMillis) > MAX_FIX_AGE_MILLIS) {
    reject("invalid-argument", "STALE_FIX", "The location fix is too old.");
  }
  return {
    lat: fix.lat,
    lng: fix.lng,
    accuracyMeters: fix.accuracyMeters,
    takenAtMillis: fix.takenAtMillis,
    isMock: false,
  };
}

/** Great-circle distance in metres between two points (haversine). */
export function distanceMeters(
  a: { lat: number; lng: number },
  b: { lat: number; lng: number },
): number {
  const toRadians = (degrees: number) => (degrees * Math.PI) / 180;
  const dLat = toRadians(b.lat - a.lat);
  const dLng = toRadians(b.lng - a.lng);
  const h =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRadians(a.lat)) * Math.cos(toRadians(b.lat)) * Math.sin(dLng / 2) ** 2;
  return 2 * EARTH_RADIUS_METERS * Math.asin(Math.min(1, Math.sqrt(h)));
}

/** Start of the IST calendar day containing `millis`, as epoch milliseconds. */
export function istDayStartMillis(millis: number): number {
  const ist = millis + IST_OFFSET_MILLIS;
  return ist - (((ist % DAY_MILLIS) + DAY_MILLIS) % DAY_MILLIS) - IST_OFFSET_MILLIS;
}

function isIntegerInRange(value: unknown, min: number, max: number): value is number {
  return typeof value === "number" && Number.isInteger(value) && value >= min && value <= max;
}

/**
 * Sample sites (`isSample: true`, from the seed script) open check-in only in the emulator and
 * `demo-*` projects; a production project treats them as not configured (#103).
 */
export function sampleSitesAllowed(env: Record<string, string | undefined> = process.env): boolean {
  const project = env.GCLOUD_PROJECT ?? env.GOOGLE_CLOUD_PROJECT ?? "";
  return env.FUNCTIONS_EMULATOR === "true" || env.FIRESTORE_EMULATOR_HOST !== undefined || project.startsWith("demo-");
}

/** A missing or invalid site document means the sport is not configured. */
export function readSite(
  data: Record<string, unknown> | undefined,
  allowSample: boolean = sampleSitesAllowed(),
): CheckInSite | null {
  if (!data) return null;
  if (data.isSample === true && !allowSample) return null;
  if (
    !isFiniteNumber(data.lat) ||
    data.lat < -90 ||
    data.lat > 90 ||
    !isFiniteNumber(data.lng) ||
    data.lng < -180 ||
    data.lng > 180 ||
    !isIntegerInRange(data.radiusMeters, 25, 2000) ||
    !isIntegerInRange(data.minStayMinutes, 0, 480)
  ) {
    return null;
  }
  return {
    lat: data.lat,
    lng: data.lng,
    radiusMeters: data.radiusMeters,
    minStayMinutes: data.minStayMinutes,
  };
}

function readRecord(data: Record<string, unknown> | undefined): CheckInRecord | null {
  if (!data) return null;
  if (
    (data.status !== "PENDING" && data.status !== "VERIFIED") ||
    !(data.startedAt instanceof Timestamp) ||
    !(data.claimableAt instanceof Timestamp) ||
    typeof data.matchId !== "string" ||
    typeof data.sportId !== "string" ||
    typeof data.minStayMinutes !== "number" ||
    typeof data.pointsAwarded !== "number"
  ) {
    throw new HttpsError("data-loss", "The stored check-in is invalid.");
  }
  return {
    matchId: data.matchId,
    sportId: data.sportId,
    status: data.status,
    startedAtMillis: data.startedAt.toMillis(),
    minStayMinutes: data.minStayMinutes,
    claimableAtMillis: data.claimableAt.toMillis(),
    pointsAwarded: data.pointsAwarded,
  };
}

type MatchInfo = { status: unknown; sport: string; sportId: string | null };

function readMatchInfo(data: Record<string, unknown> | undefined): MatchInfo | null {
  if (!data) return null;
  return {
    status: data.status,
    sport: typeof data.sport === "string" ? data.sport : "",
    sportId: isValidSportId(data.sportId) ? data.sportId : null,
  };
}

function recordResponse(
  record: CheckInRecord,
  site: CheckInSite | null,
  nowMillis: number,
): CheckInResponse {
  const expired =
    record.status === "PENDING" && nowMillis > record.startedAtMillis + CLAIM_WINDOW_MILLIS;
  return {
    state: record.status === "VERIFIED" ? "VERIFIED" : expired ? "EXPIRED" : "PENDING",
    minStayMinutes: record.minStayMinutes,
    ...(site ? { radiusMeters: site.radiusMeters } : {}),
    startedAtMillis: record.startedAtMillis,
    claimableAtMillis: record.claimableAtMillis,
    pointsAwarded: record.pointsAwarded,
  };
}

function refs(firestore: Firestore, uid: string, matchId: string) {
  return {
    match: firestore.collection("matches").doc(matchId),
    record: firestore.collection("checkIns").doc(uid).collection("matches").doc(matchId),
    ledger: firestore
      .collection("pointLedgers")
      .doc(uid)
      .collection("transactions")
      .doc(`checkin_${matchId}`),
  };
}

export const MIN_RADIUS_METERS = 25;
export const MAX_RADIUS_METERS = 2000;
export const MAX_MIN_STAY_MINUTES = 480;

function numberOrNull(value: unknown): number | null {
  return isFiniteNumber(value) ? value : null;
}

function siteField(field: string, message: string): never {
  throw new HttpsError("invalid-argument", message, { field });
}

/**
 * `upsertCheckInSite({ sportId, lat, lng, radiusMeters, minStayMinutes, platform, reason? })`,
 * owner or organiser (#103). Validates the #85 ranges and that the sport exists in the catalogue,
 * then writes `checkInSites/{sportId}` with `isSample: false` and `updatedAt`. Audited.
 */
export async function upsertCheckInSiteHandler(request: AdminRequest<unknown>, firestore: Firestore) {
  const caller = await requireStaff(request, firestore, "owner", "organiser");
  const data = requestObject(request.data);
  const platform = parsePlatform(data.platform);
  const reason = parseReason(data.reason);
  if (!isValidSportId(data.sportId)) siteField("sportId", "Provide a valid sportId.");
  const sportId = data.sportId as string;
  if (!isFiniteNumber(data.lat) || data.lat < -90 || data.lat > 90) siteField("lat", "lat must be a number from -90 to 90.");
  if (!isFiniteNumber(data.lng) || data.lng < -180 || data.lng > 180) siteField("lng", "lng must be a number from -180 to 180.");
  if (!isIntegerInRange(data.radiusMeters, MIN_RADIUS_METERS, MAX_RADIUS_METERS)) {
    siteField("radiusMeters", `radiusMeters must be a whole number from ${MIN_RADIUS_METERS} to ${MAX_RADIUS_METERS}.`);
  }
  if (!isIntegerInRange(data.minStayMinutes, 0, MAX_MIN_STAY_MINUTES)) {
    siteField("minStayMinutes", `minStayMinutes must be a whole number from 0 to ${MAX_MIN_STAY_MINUTES}.`);
  }
  const site = {
    lat: data.lat as number,
    lng: data.lng as number,
    radiusMeters: data.radiusMeters as number,
    minStayMinutes: data.minStayMinutes as number,
  };
  const ref = siteRef(firestore, sportId);
  return firestore.runTransaction(async (transaction) => {
    const [sport, existing] = await Promise.all([
      transaction.get(firestore.collection("sports").doc(sportId)),
      transaction.get(ref),
    ]);
    if (!sport.exists) siteField("sportId", `sportId "${sportId}" does not match any sport.`);
    transaction.set(ref, { ...site, isSample: false, updatedAt: FieldValue.serverTimestamp(), updatedBy: caller.uid });
    writeAuditEntry(transaction, firestore, {
      actor: caller, platform, action: "upsertCheckInSite", target: ref.path,
      before: existing.data() ?? null, after: { ...site, isSample: false }, reason,
    });
    return { sportId, ...site, isSample: false };
  });
}

/**
 * `listCheckInSites()`, any staff role: every site with `sportId`, values, `isSample`, whether
 * check-in would open with it here (`active`) and `updatedAt` (ISO-8601).
 */
export async function listCheckInSitesHandler(request: AdminRequest<unknown>, firestore: Firestore) {
  await requireStaff(request, firestore, ...ADMIN_ROLES);
  const allowSample = sampleSitesAllowed();
  const snapshot = await firestore.collection("checkInSites").get();
  return {
    sites: snapshot.docs.map((document) => {
      const data = document.data();
      const updatedAt = data.updatedAt instanceof Timestamp ? data.updatedAt.toDate().toISOString() : null;
      return {
        sportId: document.id,
        // Numbers only: a malformed stored value is listed as null (and `active` is false).
        lat: numberOrNull(data.lat),
        lng: numberOrNull(data.lng),
        radiusMeters: numberOrNull(data.radiusMeters),
        minStayMinutes: numberOrNull(data.minStayMinutes),
        isSample: data.isSample === true,
        active: readSite(data, allowSample) !== null,
        updatedAt,
      };
    }),
  };
}

function siteRef(firestore: Firestore, sportId: string): DocumentReference {
  return firestore.collection("checkInSites").doc(sportId);
}

export async function getVenueCheckInHandler(
  request: HandlerRequest,
  firestore: Firestore,
  now: Clock = Date.now,
): Promise<CheckInResponse> {
  const uid = requireUid(request);
  const matchId = parseMatchId(requestObject(request.data));
  const nowMillis = now();
  const { match: matchRef, record: recordRef } = refs(firestore, uid, matchId);

  const [matchSnapshot, recordSnapshot] = await Promise.all([matchRef.get(), recordRef.get()]);
  const record = readRecord(recordSnapshot.data());
  const match = readMatchInfo(matchSnapshot.data());
  const sportId = record?.sportId ?? match?.sportId ?? null;
  const site = sportId ? readSite((await siteRef(firestore, sportId).get()).data()) : null;

  if (record) return recordResponse(record, site, nowMillis);
  if (!match || match.status !== "LIVE" || !site) return { state: "NOT_OPEN" };
  return { state: "AVAILABLE", minStayMinutes: site.minStayMinutes, radiusMeters: site.radiusMeters };
}

export async function startVenueCheckInHandler(
  request: HandlerRequest,
  firestore: Firestore,
  now: Clock = Date.now,
): Promise<CheckInResponse> {
  const uid = requireUid(request);
  const data = requestObject(request.data);
  const matchId = parseMatchId(data);
  const nowMillis = now();
  const fix = parseFix(data.fix, nowMillis);
  const { match: matchRef, record: recordRef } = refs(firestore, uid, matchId);

  return firestore.runTransaction(async (transaction) => {
    const [matchSnapshot, recordSnapshot] = await Promise.all([
      transaction.get(matchRef),
      transaction.get(recordRef),
    ]);
    const record = readRecord(recordSnapshot.data());
    if (record?.status === "VERIFIED") {
      reject("failed-precondition", "ALREADY_VERIFIED", "You've already checked in at this match.");
    }

    const match = readMatchInfo(matchSnapshot.data());
    const sportId = record?.sportId ?? match?.sportId ?? null;
    const site = sportId ? readSite((await transaction.get(siteRef(firestore, sportId))).data()) : null;

    // A repeat start never resets the timer.
    if (record) return recordResponse(record, site, nowMillis);

    if (!match || !match.sportId) {
      reject("failed-precondition", "NOT_OPEN", "Check-in isn't open for this match.");
    }
    if (match.status !== "LIVE") {
      reject("failed-precondition", "NOT_LIVE", "Check-in opens when the match is live.");
    }
    if (!site) {
      reject("failed-precondition", "NOT_OPEN", "Check-in isn't open for this match.");
    }

    const distance = Math.round(distanceMeters(fix, site));
    if (distance > site.radiusMeters) {
      reject("failed-precondition", "OUTSIDE_RADIUS", "You're outside the venue.", {
        distanceMeters: distance,
        radiusMeters: site.radiusMeters,
      });
    }

    const claimableAtMillis = nowMillis + site.minStayMinutes * MINUTE_MILLIS;
    transaction.create(recordRef, {
      matchId,
      sportId: match.sportId,
      status: "PENDING",
      startedAt: Timestamp.fromMillis(nowMillis),
      startDistanceMeters: distance,
      minStayMinutes: site.minStayMinutes,
      claimableAt: Timestamp.fromMillis(claimableAtMillis),
      pointsAwarded: 0,
    });
    return {
      state: "PENDING",
      minStayMinutes: site.minStayMinutes,
      radiusMeters: site.radiusMeters,
      startedAtMillis: nowMillis,
      claimableAtMillis,
      pointsAwarded: 0,
    };
  });
}

export async function claimVenueCheckInHandler(
  request: HandlerRequest,
  firestore: Firestore,
  now: Clock = Date.now,
): Promise<CheckInResponse> {
  const uid = requireUid(request);
  const data = requestObject(request.data);
  const matchId = parseMatchId(data);
  const nowMillis = now();
  const fix = parseFix(data.fix, nowMillis);
  const { match: matchRef, record: recordRef, ledger: ledgerRef } = refs(firestore, uid, matchId);
  const dayStart = istDayStartMillis(nowMillis);
  // Only VERIFIED records carry `verifiedAt`, so a range on it alone (no composite index) counts them.
  const verifiedToday = firestore
    .collection("checkIns")
    .doc(uid)
    .collection("matches")
    .where("verifiedAt", ">=", Timestamp.fromMillis(dayStart))
    .where("verifiedAt", "<", Timestamp.fromMillis(dayStart + DAY_MILLIS));

  return firestore.runTransaction(async (transaction) => {
    const [recordSnapshot, matchSnapshot] = await Promise.all([
      transaction.get(recordRef),
      transaction.get(matchRef),
    ]);
    const record = readRecord(recordSnapshot.data());
    if (!record) {
      reject("failed-precondition", "NO_START", "Start your check-in first.");
    }
    if (record.status === "VERIFIED") {
      reject("failed-precondition", "ALREADY_VERIFIED", "You've already checked in at this match.");
    }
    if (nowMillis < record.claimableAtMillis) {
      reject("failed-precondition", "TOO_EARLY", "Stay a little longer before claiming.");
    }
    if (nowMillis > record.startedAtMillis + CLAIM_WINDOW_MILLIS) {
      reject("failed-precondition", "WINDOW_EXPIRED", "This check-in has expired.");
    }

    const site = readSite((await transaction.get(siteRef(firestore, record.sportId))).data());
    if (!site) {
      reject("failed-precondition", "NOT_OPEN", "Check-in isn't open for this match.");
    }
    const distance = Math.round(distanceMeters(fix, site));
    if (distance > site.radiusMeters) {
      reject("failed-precondition", "OUTSIDE_RADIUS", "You're outside the venue.", {
        distanceMeters: distance,
        radiusMeters: site.radiusMeters,
      });
    }

    const todays = await transaction.get(verifiedToday);
    // Read the account with the ledger entry, so the credit updates both (#101).
    const credit = await readCreditContext(transaction, firestore, uid, `checkin_${matchId}`);
    if (todays.size >= MAX_CHECKINS_PER_DAY) {
      reject("resource-exhausted", "DAILY_LIMIT", "You've reached today's check-in limit.");
    }

    const verifiedAt = Timestamp.fromMillis(nowMillis);
    const sport = readMatchInfo(matchSnapshot.data())?.sport;
    transaction.update(recordRef, {
      status: "VERIFIED",
      verifiedAt,
      claimDistanceMeters: distance,
      pointsAwarded: VENUE_CHECKIN_POINTS,
    });
    applyCredit(transaction, credit, {
      source: "ATTENDANCE",
      pointsDelta: VENUE_CHECKIN_POINTS,
      title: sport ? `Venue check-in · ${sport}` : "Venue check-in",
      matchId,
      createdAt: verifiedAt,
    });
    return recordResponse(
      { ...record, status: "VERIFIED", pointsAwarded: VENUE_CHECKIN_POINTS },
      site,
      nowMillis,
    );
  });
}
