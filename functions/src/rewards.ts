import { createHash } from "node:crypto";
import {
  FieldValue,
  type DocumentSnapshot,
  type Firestore,
} from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";

type HandlerRequest<T> = {
  data: T;
  auth: { uid: string } | null;
};

type PointSource = "PREDICTION" | "ATTENDANCE" | "BONUS" | "REDEMPTION";

type PointTransaction = {
  id: string;
  title: string;
  source: PointSource;
  pointsDelta: number;
  timestampLabel: string;
  detail: string;
};

type Goodie = {
  id: string;
  name: string;
  description: string;
  pointsCost: number;
  stock: number;
  tag: string;
  pickupDesk: string;
};

type VenueCheckIn = {
  matchId: string;
  venueId: string;
  venueName: string;
  photoSourceLabel: string;
  distanceMeters: number;
  status: "VERIFIED" | "DECLINED";
  pointsAwarded: number;
  note: string;
  timestampLabel: string;
};

const WELCOME_BONUS = 100;
const REGISTRATION_BONUS = 50;
const CHECK_IN_BONUS = 150;
const GEOFENCE_METERS = 150;
const MAX_CHECKINS_PER_DAY = 5;
const MAX_PHOTO_BYTES = 512 * 1024;
const WELCOME_ELIGIBILITY_WINDOW_MS = 7 * 24 * 60 * 60 * 1000;

const SAMPLE_GOODIES: Goodie[] = [
  {
    id: "g_cafe",
    name: "Arena Energy Fuel Combo",
    description: "Iced cold coffee + athlete protein wrap at Fest Food Court.",
    pointsCost: 180,
    stock: 42,
    tag: "INSTANT",
    pickupDesk: "Food Court Desk #2",
  },
  {
    id: "g_pins",
    name: "Four Eras Enamel Pin Pack",
    description: "Collector set: AADI • VIRASAT • UDAAN • VIJAY metallic pins.",
    pointsCost: 250,
    stock: 28,
    tag: "COLLECTIBLE",
    pickupDesk: "URJA Merch Booth · Main Plaza",
  },
  {
    id: "g_sipper",
    name: "URJA '27 Pro Athlete Sipper",
    description: "750ml matte obsidian insulated steel bottle with golden crest.",
    pointsCost: 350,
    stock: 20,
    tag: "POPULAR",
    pickupDesk: "URJA Merch Booth · Main Plaza",
  },
  {
    id: "g_vip",
    name: "VIP Finals Courtside Pass",
    description: "Front-row seating + closing ceremony golden zone access.",
    pointsCost: 500,
    stock: 10,
    tag: "LIMITED",
    pickupDesk: "Main Stadium VIP Gate",
  },
  {
    id: "g_jersey",
    name: "Official URJA 2027 Jersey",
    description: "Dry-fit athlete edition jersey with custom squad number.",
    pointsCost: 800,
    stock: 12,
    tag: "FLAGSHIP",
    pickupDesk: "URJA Merch Booth · Main Plaza",
  },
  {
    id: "g_hoodie",
    name: "Champion Varsity Hoodie",
    description: "Heavyweight obsidian & saffron-gold embroidered varsity hoodie.",
    pointsCost: 1200,
    stock: 5,
    tag: "ELITE",
    pickupDesk: "URJA Merch Booth · Main Plaza",
  },
];

const EVENT_POLICIES: Record<string, { name: string; min: number; max: number }> = {
  ev_kabaddi: { name: "Virasat Floodlit Kabaddi", min: 7, max: 12 },
  ev_khokho: { name: "Kho-Kho Sprint Cup", min: 9, max: 12 },
  ev_chess: { name: "Chaturanga → Gukesh Blitz", min: 1, max: 4 },
  ev_archery: { name: "Dhanurvidya Archery", min: 1, max: 1 },
  ev_wrestling: { name: "Malla-Yuddha Wrestling Bout", min: 1, max: 1 },
  ev_basketball: { name: "Udaan Night Basketball", min: 5, max: 12 },
  ev_cricket: { name: "URJA T20 Premier Cup", min: 11, max: 15 },
  ev_hockey: { name: "Golden Era Hockey Classic", min: 11, max: 16 },
  ev_athletics: { name: "Vijay Track & Javelin Meet", min: 1, max: 4 },
};

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function requireAuthenticated(request: HandlerRequest<unknown>): { uid: string } {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in to access rewards.");
  }
  return request.auth;
}

function requiredString(value: unknown, field: string): string {
  if (typeof value !== "string" || value.trim().length === 0) {
    throw new HttpsError("data-loss", `Stored reward record has an invalid ${field}.`);
  }
  return value;
}

function requiredInteger(value: unknown, field: string): number {
  if (typeof value !== "number" || !Number.isInteger(value)) {
    throw new HttpsError("data-loss", `Stored reward record has an invalid ${field}.`);
  }
  return value;
}

function requiredNonNegativeInteger(value: unknown, field: string): number {
  const parsed = requiredInteger(value, field);
  if (parsed < 0) {
    throw new HttpsError("data-loss", `Stored reward record has an invalid ${field}.`);
  }
  return parsed;
}

function readTransaction(id: string, value: Record<string, unknown>): PointTransaction {
  const source = value.source;
  if (
    value.id !== id ||
    (source !== "PREDICTION" &&
      source !== "ATTENDANCE" &&
      source !== "BONUS" &&
      source !== "REDEMPTION")
  ) {
    throw new HttpsError("data-loss", `Point transaction ${id} has an invalid stored schema.`);
  }
  const pointsDelta = requiredInteger(value.pointsDelta, "point delta");
  if ((source === "REDEMPTION" && pointsDelta >= 0) ||
      (source !== "REDEMPTION" && pointsDelta < 0)) {
    throw new HttpsError("data-loss", `Point transaction ${id} has an invalid point delta.`);
  }
  return {
    id,
    title: requiredString(value.title, "title"),
    source,
    pointsDelta,
    timestampLabel: requiredString(value.timestampLabel, "timestamp label"),
    detail: requiredString(value.detail, "detail"),
  };
}

function currentWalletBalance(account: DocumentSnapshot): number {
  if (!account.exists) return 0;
  const stored = account.get("availablePoints") ?? account.get("totalPoints") ?? 0;
  return requiredNonNegativeInteger(stored, "available point balance");
}

function accountUpdate(
  uid: string,
  profile: DocumentSnapshot,
  account: DocumentSnapshot,
  availablePoints: number,
): Record<string, unknown> {
  const storedAccount = account.data() ?? {};
  const storedProfile = profile.data() ?? {};
  const name = typeof storedProfile.name === "string" && storedProfile.name.trim()
    ? storedProfile.name
    : typeof storedAccount.name === "string" ? storedAccount.name : uid;
  const college = typeof storedProfile.college === "string" && storedProfile.college.trim()
    ? storedProfile.college
    : typeof storedAccount.college === "string" ? storedAccount.college : "Unassigned";

  return {
    uid,
    name,
    college,
    totalPoints: requiredNonNegativeInteger(storedAccount.totalPoints ?? 0, "total points"),
    gradedPredictions: requiredNonNegativeInteger(
      storedAccount.gradedPredictions ?? 0,
      "graded prediction count",
    ),
    scoringPredictions: requiredNonNegativeInteger(
      storedAccount.scoringPredictions ?? 0,
      "scoring prediction count",
    ),
    availablePoints,
    createdAt: storedAccount.createdAt ?? FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  };
}

function timestampLabel(date = new Date()): string {
  return `Today · ${new Intl.DateTimeFormat("en-IN", {
    timeZone: "Asia/Kolkata",
    hour: "2-digit",
    minute: "2-digit",
  }).format(date)}`;
}

function validDocumentId(value: unknown, field: string): string {
  if (typeof value !== "string" || !/^[A-Za-z0-9_-]{1,128}$/.test(value)) {
    throw new HttpsError("invalid-argument", `Provide a valid ${field}.`);
  }
  return value;
}

async function ensureGoodiesSeeded(firestore: Firestore): Promise<void> {
  await firestore.runTransaction(async (transaction) => {
    const references = SAMPLE_GOODIES.map((goodie) =>
      firestore.collection("goodies").doc(goodie.id),
    );
    const snapshots = await Promise.all(references.map((reference) => transaction.get(reference)));
    snapshots.forEach((snapshot, index) => {
      if (!snapshot.exists) {
        transaction.create(references[index], {
          ...SAMPLE_GOODIES[index],
          isSample: true,
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
    });
  });
}

function readGoodie(id: string, value: Record<string, unknown>): Goodie {
  if (value.id !== id) {
    throw new HttpsError("data-loss", `Goodie ${id} has an invalid identity.`);
  }
  const pointsCost = requiredNonNegativeInteger(value.pointsCost, "goodie cost");
  if (pointsCost === 0) {
    throw new HttpsError("data-loss", `Goodie ${id} must have a positive point cost.`);
  }
  return {
    id,
    name: requiredString(value.name, "goodie name"),
    description: requiredString(value.description, "goodie description"),
    pointsCost,
    stock: requiredNonNegativeInteger(value.stock, "goodie stock"),
    tag: requiredString(value.tag, "goodie tag"),
    pickupDesk: requiredString(value.pickupDesk, "pickup desk"),
  };
}

function readRegistration(id: string, value: Record<string, unknown>) {
  if (!Array.isArray(value.members) || !value.members.every((member) => typeof member === "string")) {
    throw new HttpsError("data-loss", `Registration ${id} has invalid members.`);
  }
  const status = value.status;
  if (status !== "PENDING" && status !== "APPROVED" && status !== "REJECTED") {
    throw new HttpsError("data-loss", `Registration ${id} has an invalid status.`);
  }
  return {
    id: requiredString(value.id, "registration ID"),
    eventId: requiredString(value.eventId, "event ID"),
    eventName: requiredString(value.eventName, "event name"),
    teamName: requiredString(value.teamName, "team name"),
    captainContact: requiredString(value.captainContact, "captain contact"),
    members: value.members,
    status,
    submittedAtLabel: requiredString(value.submittedAtLabel, "submission label"),
  };
}

function readCheckIn(id: string, value: Record<string, unknown>): VenueCheckIn {
  const status = value.status;
  if (status !== "VERIFIED" && status !== "DECLINED") {
    throw new HttpsError("data-loss", `Check-in ${id} has an invalid status.`);
  }
  return {
    matchId: requiredString(value.matchId, "match ID"),
    venueId: requiredString(value.venueId, "venue ID"),
    venueName: requiredString(value.venueName, "venue name"),
    photoSourceLabel: requiredString(value.photoSourceLabel, "photo source"),
    distanceMeters: requiredNonNegativeInteger(value.distanceMeters, "distance"),
    status,
    pointsAwarded: requiredNonNegativeInteger(value.pointsAwarded, "awarded points"),
    note: requiredString(value.note, "check-in note"),
    timestampLabel: requiredString(value.timestampLabel, "timestamp label"),
  };
}

function readVoucher(id: string, value: Record<string, unknown>) {
  return {
    id,
    goodieId: requiredString(value.goodieId, "voucher goodie ID"),
    goodieName: requiredString(value.goodieName, "voucher goodie name"),
    code: requiredString(value.code, "voucher code"),
    pointsSpent: requiredNonNegativeInteger(value.pointsSpent, "voucher cost"),
    pickupDesk: requiredString(value.pickupDesk, "voucher pickup desk"),
    redeemedAtLabel: requiredString(value.redeemedAtLabel, "voucher timestamp"),
  };
}

export async function getRewardsDataHandler(
  request: HandlerRequest<unknown>,
  firestore: Firestore,
): Promise<{
  goodies: Goodie[];
  transactions: PointTransaction[];
  registrations: ReturnType<typeof readRegistration>[];
  checkIns: VenueCheckIn[];
  redeemedVouchers: ReturnType<typeof readVoucher>[];
}> {
  const { uid } = requireAuthenticated(request);
  if (process.env.GCLOUD_PROJECT?.startsWith("demo-")) {
    await ensureGoodiesSeeded(firestore);
  }

  const [goodiesSnapshot, transactionsSnapshot, registrationsSnapshot, checkInsSnapshot, vouchersSnapshot] =
    await Promise.all([
      firestore.collection("goodies").orderBy("id").get(),
      firestore.collection("pointLedgers").doc(uid).collection("transactions")
        .orderBy("createdAt", "desc").get(),
      firestore.collection("registrations").doc(uid).collection("events")
        .orderBy("submittedAt", "desc").get(),
      firestore.collection("venueCheckIns").doc(uid).collection("matches")
        .orderBy("checkedInAt", "desc").get(),
      firestore.collection("redemptions").doc(uid).collection("vouchers")
        .orderBy("createdAt", "desc").get(),
    ]);

  return {
    goodies: goodiesSnapshot.docs.map((document) =>
      readGoodie(document.id, document.data() as Record<string, unknown>),
    ),
    transactions: transactionsSnapshot.docs.map((document) =>
      readTransaction(document.id, document.data() as Record<string, unknown>),
    ),
    registrations: registrationsSnapshot.docs.map((document) =>
      readRegistration(document.id, document.data() as Record<string, unknown>),
    ),
    checkIns: checkInsSnapshot.docs.map((document) =>
      readCheckIn(document.id, document.data() as Record<string, unknown>),
    ),
    redeemedVouchers: vouchersSnapshot.docs.map((document) =>
      readVoucher(document.id, document.data() as Record<string, unknown>),
    ),
  };
}

export async function awardWelcomeBonusHandler(
  request: HandlerRequest<{ authCreatedAtMillis?: unknown }>,
  firestore: Firestore,
  now = Date.now(),
): Promise<{ awarded: boolean }> {
  const { uid } = requireAuthenticated(request);
  const createdAt = request.data?.authCreatedAtMillis;
  if (
    typeof createdAt !== "number" ||
    !Number.isFinite(createdAt) ||
    createdAt > now ||
    now - createdAt > WELCOME_ELIGIBILITY_WINDOW_MS
  ) {
    return { awarded: false };
  }

  const ledgerId = "welcome_signup";
  const ledgerRef = firestore.collection("pointLedgers").doc(uid).collection("transactions").doc(ledgerId);
  const accountRef = firestore.collection("pointsAccounts").doc(uid);
  const profileRef = firestore.collection("users").doc(uid);

  return firestore.runTransaction(async (transaction) => {
    const [ledger, account, profile] = await Promise.all([
      transaction.get(ledgerRef),
      transaction.get(accountRef),
      transaction.get(profileRef),
    ]);
    if (ledger.exists) return { awarded: false };

    transaction.create(ledgerRef, {
      id: ledgerId,
      uid,
      title: "AADI Athlete Onboarding Bonus",
      source: "BONUS",
      pointsDelta: WELCOME_BONUS,
      timestampLabel: timestampLabel(),
      detail: "Welcome to URJA 2027",
      createdAt: FieldValue.serverTimestamp(),
    });
    transaction.set(
      accountRef,
      accountUpdate(uid, profile, account, currentWalletBalance(account) + WELCOME_BONUS),
    );
    return { awarded: true };
  });
}

export async function registerTeamHandler(
  request: HandlerRequest<unknown>,
  firestore: Firestore,
): Promise<{ registration: ReturnType<typeof readRegistration> }> {
  const { uid } = requireAuthenticated(request);
  if (!isRecord(request.data)) {
    throw new HttpsError("invalid-argument", "Provide a team registration.");
  }
  const eventId = validDocumentId(request.data.eventId, "event ID");
  const policy = EVENT_POLICIES[eventId];
  if (!policy) throw new HttpsError("not-found", "Event is not open for registration.");

  const teamName = typeof request.data.teamName === "string" ? request.data.teamName.trim() : "";
  const captainContact = typeof request.data.captainContact === "string"
    ? request.data.captainContact.trim()
    : "";
  const members = request.data.members;
  if (
    teamName.length < 2 ||
    teamName.length > 80 ||
    captainContact.length < 7 ||
    captainContact.length > 80 ||
    !Array.isArray(members) ||
    !members.every((member) => typeof member === "string" && member.trim().length > 0) ||
    members.length < policy.min ||
    members.length > policy.max
  ) {
    throw new HttpsError("invalid-argument", `${policy.name} requires ${policy.min === policy.max
      ? `exactly ${policy.min}`
      : `between ${policy.min} and ${policy.max}`} valid team member(s).`);
  }

  const registrationId = eventId;
  const registrationRef = firestore.collection("registrations").doc(uid).collection("events").doc(registrationId);
  const ledgerId = `registration_${eventId}`;
  const ledgerRef = firestore.collection("pointLedgers").doc(uid).collection("transactions").doc(ledgerId);
  const accountRef = firestore.collection("pointsAccounts").doc(uid);
  const profileRef = firestore.collection("users").doc(uid);

  const registration = await firestore.runTransaction(async (transaction) => {
    const [existing, ledger, account, profile] = await Promise.all([
      transaction.get(registrationRef),
      transaction.get(ledgerRef),
      transaction.get(accountRef),
      transaction.get(profileRef),
    ]);
    if (existing.exists !== ledger.exists) {
      throw new HttpsError("data-loss", "Registration and its points award are inconsistent.");
    }

    const submittedAtLabel = existing.get("submittedAtLabel") as string | undefined ?? timestampLabel();
    const value = {
      id: `reg_${eventId}`,
      uid,
      eventId,
      eventName: policy.name,
      teamName,
      captainContact,
      members: members.map((member) => (member as string).trim()),
      status: "PENDING",
      submittedAtLabel,
      submittedAt: existing.get("submittedAt") ?? FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    };
    transaction.set(registrationRef, value);

    if (!ledger.exists) {
      transaction.create(ledgerRef, {
        id: ledgerId,
        uid,
        title: `Event Registration · ${policy.name}`,
        source: "BONUS",
        pointsDelta: REGISTRATION_BONUS,
        timestampLabel: timestampLabel(),
        detail: `Team ${teamName} (${members.length} members)`,
        createdAt: FieldValue.serverTimestamp(),
      });
      transaction.set(
        accountRef,
        accountUpdate(uid, profile, account, currentWalletBalance(account) + REGISTRATION_BONUS),
      );
    }

    return readRegistration(registrationId, {
      ...value,
      id: `reg_${eventId}`,
      submittedAtLabel,
    });
  });

  return { registration };
}

function parseCoordinates(data: Record<string, unknown>): { latitude: number; longitude: number } {
  const latitude = data.latitude;
  const longitude = data.longitude;
  if (
    typeof latitude !== "number" ||
    typeof longitude !== "number" ||
    !Number.isFinite(latitude) ||
    !Number.isFinite(longitude) ||
    latitude < -90 ||
    latitude > 90 ||
    longitude < -180 ||
    longitude > 180
  ) {
    throw new HttpsError("invalid-argument", "Provide valid GPS coordinates.");
  }
  return { latitude, longitude };
}

function readVenueCoordinates(value: Record<string, unknown>): { latitude: number; longitude: number } {
  const { latitude, longitude } = value;
  if (
    typeof latitude !== "number" ||
    typeof longitude !== "number" ||
    !Number.isFinite(latitude) ||
    !Number.isFinite(longitude) ||
    latitude < -90 ||
    latitude > 90 ||
    longitude < -180 ||
    longitude > 180
  ) {
    throw new HttpsError("data-loss", "Venue geofence has invalid coordinates.");
  }
  return { latitude, longitude };
}

function photoEvidenceHash(value: unknown): string {
  if (typeof value !== "string" || value.length < 8 || value.length > Math.ceil(MAX_PHOTO_BYTES * 4 / 3) + 8) {
    throw new HttpsError("invalid-argument", "Capture and submit a venue photo.");
  }
  const match = /^data:image\/(jpeg|png);base64,([A-Za-z0-9+/]+={0,2})$/.exec(value);
  if (!match) throw new HttpsError("invalid-argument", "Submit a valid JPEG or PNG venue photo.");
  const bytes = Buffer.from(match[2], "base64");
  const isJpeg = bytes.length >= 3 && bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[2] === 0xff;
  const isPng = bytes.length >= 8 &&
    bytes.subarray(0, 8).equals(Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]));
  if (bytes.length === 0 || bytes.length > MAX_PHOTO_BYTES || (!isJpeg && !isPng)) {
    throw new HttpsError("invalid-argument", "Photo must be a JPEG or PNG under 512 KB.");
  }
  return createHash("sha256").update(bytes).digest("hex");
}

function distanceMeters(
  left: { latitude: number; longitude: number },
  right: { latitude: number; longitude: number },
): number {
  const radians = (degrees: number) => degrees * Math.PI / 180;
  const latitudeDelta = radians(right.latitude - left.latitude);
  const longitudeDelta = radians(right.longitude - left.longitude);
  const a = Math.sin(latitudeDelta / 2) ** 2 +
    Math.cos(radians(left.latitude)) *
    Math.cos(radians(right.latitude)) *
    Math.sin(longitudeDelta / 2) ** 2;
  return Math.round(6_371_000 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
}

function indiaDayKey(date: Date): string {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Kolkata",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).formatToParts(date);
  const value = Object.fromEntries(parts.map((part) => [part.type, part.value]));
  return `${value.year}-${value.month}-${value.day}`;
}

export async function submitVenueCheckInHandler(
  request: HandlerRequest<unknown>,
  firestore: Firestore,
  now = new Date(),
): Promise<{ checkIn: VenueCheckIn }> {
  const { uid } = requireAuthenticated(request);
  if (!isRecord(request.data)) {
    throw new HttpsError("invalid-argument", "Provide check-in evidence.");
  }
  const matchId = validDocumentId(request.data.matchId, "match ID");
  const coordinates = parseCoordinates(request.data);
  const photoHash = photoEvidenceHash(request.data.photoDataUrl);
  const matchRef = firestore.collection("matches").doc(matchId);

  const match = await matchRef.get();
  if (!match.exists || match.get("status") !== "LIVE") {
    throw new HttpsError("failed-precondition", "Venue check-in is only open while a match is LIVE.");
  }
  const venueId = requiredString(match.get("venueId"), "match venue ID");
  const venueName = requiredString(match.get("venueName"), "match venue name");
  const venueRef = firestore.collection("venueGeofences").doc(venueId);
  const checkInRef = firestore.collection("venueCheckIns").doc(uid).collection("matches").doc(matchId);
  const accountRef = firestore.collection("pointsAccounts").doc(uid);
  const profileRef = firestore.collection("users").doc(uid);
  const ledgerId = `attendance_${matchId}`;
  const ledgerRef = firestore.collection("pointLedgers").doc(uid).collection("transactions").doc(ledgerId);
  const dayKey = indiaDayKey(now);
  const counterRef = firestore.collection("checkInCounters").doc(`${uid}_${dayKey}`);

  const checkIn = await firestore.runTransaction(async (transaction) => {
    const [existing, ledger, counter, account, profile, currentMatch, venueSnapshot] = await Promise.all([
      transaction.get(checkInRef),
      transaction.get(ledgerRef),
      transaction.get(counterRef),
      transaction.get(accountRef),
      transaction.get(profileRef),
      transaction.get(matchRef),
      transaction.get(venueRef),
    ]);
    if (
      !currentMatch.exists ||
      currentMatch.get("status") !== "LIVE" ||
      currentMatch.get("venueId") !== venueId ||
      currentMatch.get("venueName") !== venueName
    ) {
      throw new HttpsError("failed-precondition", "Venue check-in is only open while a match is LIVE.");
    }
    if (!venueSnapshot.exists) {
      throw new HttpsError("failed-precondition", "This venue has no verified geofence configured.");
    }
    const geofence = venueSnapshot.data() ?? {};
    if (geofence.isSample !== false) {
      throw new HttpsError("failed-precondition", "Venue geofence must be explicitly verified by an organizer.");
    }
    const center = readVenueCoordinates(geofence);
    const actualDistance = distanceMeters(coordinates, center);

    if (existing.get("status") === "VERIFIED") {
      if (!ledger.exists) {
        throw new HttpsError("data-loss", "Verified check-in has no matching points award.");
      }
      return readCheckIn(existing.id, existing.data() as Record<string, unknown>);
    }

    const previousCount = counter.exists
      ? requiredNonNegativeInteger(counter.get("count"), "daily check-in count")
      : 0;
    const common = {
      matchId,
      venueId,
      venueName,
      photoSourceLabel: "GPS + Camera",
      distanceMeters: actualDistance,
      photoSha256: photoHash,
      checkedInAt: FieldValue.serverTimestamp(),
      timestampLabel: timestampLabel(now),
    };
    if (actualDistance > GEOFENCE_METERS || previousCount >= MAX_CHECKINS_PER_DAY) {
      const note = actualDistance > GEOFENCE_METERS
        ? `Declined: ${actualDistance}m from ${venueName} (must be within ${GEOFENCE_METERS}m).`
        : `Daily check-in limit (${MAX_CHECKINS_PER_DAY}) reached.`;
      const declined = {
        ...common,
        status: "DECLINED",
        pointsAwarded: 0,
        note,
      };
      transaction.set(checkInRef, declined);
      return readCheckIn(matchId, declined);
    }
    if (ledger.exists) {
      throw new HttpsError("data-loss", "Check-in award already exists without a verified check-in.");
    }

    const verified = {
      ...common,
      status: "VERIFIED",
      pointsAwarded: CHECK_IN_BONUS,
      note: `Verified inside ${venueName} (${actualDistance}m) with photo proof.`,
    };
    transaction.set(checkInRef, verified);
    transaction.set(counterRef, {
      uid,
      dayKey,
      count: previousCount + 1,
      updatedAt: FieldValue.serverTimestamp(),
    });
    transaction.create(ledgerRef, {
      id: ledgerId,
      uid,
      matchId,
      title: `Venue Check-In · ${venueName}`,
      source: "ATTENDANCE",
      pointsDelta: CHECK_IN_BONUS,
      timestampLabel: timestampLabel(now),
      detail: `${match.get("teamAShort") ?? "Match"} vs ${match.get("teamBShort") ?? ""} • GPS ${actualDistance}m + Photo`,
      createdAt: FieldValue.serverTimestamp(),
    });
    transaction.set(
      accountRef,
      accountUpdate(uid, profile, account, currentWalletBalance(account) + CHECK_IN_BONUS),
    );
    return readCheckIn(matchId, verified);
  });

  return { checkIn };
}

export async function redeemGoodieHandler(
  request: HandlerRequest<unknown>,
  firestore: Firestore,
): Promise<{ voucher: ReturnType<typeof readVoucher> }> {
  const { uid } = requireAuthenticated(request);
  if (!isRecord(request.data)) {
    throw new HttpsError("invalid-argument", "Provide a goodie redemption.");
  }
  const goodieId = validDocumentId(request.data.goodieId, "goodie ID");
  const requestId = validDocumentId(request.data.requestId, "redemption request ID");
  if (process.env.GCLOUD_PROJECT?.startsWith("demo-")) {
    await ensureGoodiesSeeded(firestore);
  }

  const goodieRef = firestore.collection("goodies").doc(goodieId);
  const voucherRef = firestore.collection("redemptions").doc(uid).collection("vouchers").doc(requestId);
  const ledgerId = `redemption_${requestId}`;
  const ledgerRef = firestore.collection("pointLedgers").doc(uid).collection("transactions").doc(ledgerId);
  const accountRef = firestore.collection("pointsAccounts").doc(uid);
  const profileRef = firestore.collection("users").doc(uid);
  const codeSuffix = createHash("sha256")
    .update(`${uid}:${requestId}`)
    .digest("hex")
    .slice(0, 12)
    .toUpperCase();
  const code = `URJA27-${goodieId.slice(-3).toUpperCase()}-${codeSuffix}`;
  const codeRef = firestore.collection("voucherCodes").doc(code);

  const voucher = await firestore.runTransaction(async (transaction) => {
    const [goodieSnapshot, voucherSnapshot, ledger, account, profile, existingCode] = await Promise.all([
      transaction.get(goodieRef),
      transaction.get(voucherRef),
      transaction.get(ledgerRef),
      transaction.get(accountRef),
      transaction.get(profileRef),
      transaction.get(codeRef),
    ]);
    if (!goodieSnapshot.exists) throw new HttpsError("not-found", "Goodie not found.");
    if (voucherSnapshot.exists || ledger.exists) {
      if (!voucherSnapshot.exists || !ledger.exists) {
        throw new HttpsError("data-loss", "Redemption record and point ledger are inconsistent.");
      }
      return readVoucher(voucherSnapshot.id, voucherSnapshot.data() as Record<string, unknown>);
    }
    if (existingCode.exists) {
      throw new HttpsError("already-exists", "Unable to issue a unique redemption code. Try again.");
    }

    const goodie = readGoodie(goodieSnapshot.id, goodieSnapshot.data() as Record<string, unknown>);
    if (
      !process.env.GCLOUD_PROJECT?.startsWith("demo-") &&
      goodieSnapshot.get("isSample") !== false
    ) {
      throw new HttpsError(
        "failed-precondition",
        "Production inventory must be explicitly configured before redemption.",
      );
    }
    if (goodie.stock <= 0) throw new HttpsError("failed-precondition", "Goodie is out of stock.");
    const balance = currentWalletBalance(account);
    if (balance < goodie.pointsCost) {
      throw new HttpsError(
        "failed-precondition",
        `Not enough points — need ${goodie.pointsCost - balance} more pts for ${goodie.name}.`,
      );
    }

    const redeemedAtLabel = timestampLabel();
    const value = {
      id: requestId,
      uid,
      goodieId: goodie.id,
      goodieName: goodie.name,
      code,
      pointsSpent: goodie.pointsCost,
      pickupDesk: goodie.pickupDesk,
      redeemedAtLabel,
      createdAt: FieldValue.serverTimestamp(),
    };
    transaction.update(goodieRef, {
      stock: goodie.stock - 1,
      updatedAt: FieldValue.serverTimestamp(),
    });
    transaction.create(voucherRef, value);
    transaction.create(codeRef, {
      uid,
      voucherId: requestId,
      createdAt: FieldValue.serverTimestamp(),
    });
    transaction.create(ledgerRef, {
      id: ledgerId,
      uid,
      title: `Redeemed · ${goodie.name}`,
      source: "REDEMPTION",
      pointsDelta: -goodie.pointsCost,
      timestampLabel: redeemedAtLabel,
      detail: `Code ${code} • ${goodie.pickupDesk}`,
      createdAt: FieldValue.serverTimestamp(),
    });
    transaction.set(accountRef, accountUpdate(uid, profile, account, balance - goodie.pointsCost));
    return readVoucher(requestId, value);
  });

  return { voucher };
}
