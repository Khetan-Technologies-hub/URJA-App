import {
  FieldValue,
  Timestamp,
  type DocumentReference,
  type DocumentSnapshot,
  type Firestore,
  type Transaction,
} from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { parsePlatform, parseReason, writeAuditEntry } from "./audit.js";
import { requireStaff } from "./assignments.js";
import { type AdminRequest } from "./roles.js";

/**
 * Points (#101, spec §5.12, §5.19). Every credit goes through [applyCredit], which writes one
 * ledger entry and updates `pointsAccounts/{uid}` in the same transaction, so
 * `availablePoints == Σ pointsDelta` always holds. Ledger IDs are deterministic, so a retried
 * event never pays twice.
 */
export const LEDGER_SOURCES = ["PREDICTION", "ATTENDANCE", "BONUS", "REDEMPTION", "REFUND", "ADJUSTMENT"] as const;
export type LedgerSource = (typeof LEDGER_SOURCES)[number];

export type PointsConfig = {
  winnerPoints: number;
  defaultMarginPoints: number;
  defaultTopPerformerPoints: number;
  perfectSweepBonus: number;
  venueCheckInPoints: number;
  welcomeBonus: number;
  registrationBonus: number;
  maxCheckInsPerDay: number;
  rewardTiers: Array<{ points: number; label: string }>;
  ranks: Array<{ name: string; minPoints: number }>;
};

/** Today's `PointsConfig` values in the Users app; used until an owner saves `config/points`. */
export const DEFAULT_POINTS_CONFIG: PointsConfig = {
  winnerPoints: 100,
  defaultMarginPoints: 150,
  defaultTopPerformerPoints: 200,
  perfectSweepBonus: 100,
  venueCheckInPoints: 150,
  welcomeBonus: 100,
  registrationBonus: 50,
  maxCheckInsPerDay: 5,
  rewardTiers: [250, 500, 800, 1200, 1500].map((points) => ({ points, label: `${points} pts` })),
  ranks: [
    { name: "Pack Hunter", minPoints: 0 },
    { name: "Alpha Wolf", minPoints: 2000 },
  ],
};

const POINTS_CONFIG_REF = (firestore: Firestore) => firestore.collection("config").doc("points");

/** `config/points` merged over the defaults; a missing or partial document never breaks awards. */
export async function readPointsConfig(firestore: Firestore, transaction?: Transaction): Promise<PointsConfig> {
  const ref = POINTS_CONFIG_REF(firestore);
  const snapshot = transaction ? await transaction.get(ref) : await ref.get();
  const stored = snapshot.data() ?? {};
  // Only the settings themselves: bookkeeping fields (updatedAt, updatedBy) stay in the document.
  const config = { ...DEFAULT_POINTS_CONFIG };
  for (const key of Object.keys(DEFAULT_POINTS_CONFIG) as Array<keyof PointsConfig>) {
    if (stored[key] !== undefined) (config as Record<string, unknown>)[key] = stored[key];
  }
  return config;
}

function points(value: unknown, field: string, min = 0, max = 1000): number {
  if (typeof value !== "number" || !Number.isInteger(value) || value < min || value > max) {
    throw new HttpsError("invalid-argument", `${field} must be a whole number from ${min} to ${max}.`, { field });
  }
  return value;
}

function label(value: unknown, field: string, max = 40): string {
  if (typeof value !== "string" || value.trim().length < 1 || value.trim().length > max) {
    throw new HttpsError("invalid-argument", `${field} must be 1 to ${max} characters.`, { field });
  }
  return value.trim();
}

/**
 * `updatePointsConfig({ platform, reason?, ...fields })`, owner only. Sends only the fields that
 * change; the rest keep their values. Affects future awards only; past awards are never
 * recalculated. Audited.
 */
export async function updatePointsConfigHandler(request: AdminRequest<unknown>, firestore: Firestore): Promise<{ config: PointsConfig; changed: boolean }> {
  const caller = await requireStaff(request, firestore, "owner");
  const data = typeof request.data === "object" && request.data !== null ? (request.data as Record<string, unknown>) : {};
  const platform = parsePlatform(data.platform);
  const reason = parseReason(data.reason);
  const values: Partial<PointsConfig> = {};
  for (const key of ["winnerPoints", "defaultMarginPoints", "defaultTopPerformerPoints", "perfectSweepBonus", "venueCheckInPoints", "welcomeBonus", "registrationBonus"] as const) {
    if (data[key] !== undefined) values[key] = points(data[key], key);
  }
  if (data.maxCheckInsPerDay !== undefined) values.maxCheckInsPerDay = points(data.maxCheckInsPerDay, "maxCheckInsPerDay", 1, 20);
  if (data.rewardTiers !== undefined) {
    if (!Array.isArray(data.rewardTiers) || data.rewardTiers.length > 10) throw new HttpsError("invalid-argument", "rewardTiers must list up to 10 tiers.", { field: "rewardTiers" });
    values.rewardTiers = data.rewardTiers.map((tier, index) => {
      const t = (tier ?? {}) as Record<string, unknown>;
      return { points: points(t.points, `rewardTiers[${index}].points`, 1, 100000), label: label(t.label, `rewardTiers[${index}].label`) };
    });
  }
  if (data.ranks !== undefined) {
    if (!Array.isArray(data.ranks) || data.ranks.length < 1 || data.ranks.length > 10) throw new HttpsError("invalid-argument", "ranks must list 1 to 10 ranks.", { field: "ranks" });
    values.ranks = data.ranks.map((rank, index) => {
      const r = (rank ?? {}) as Record<string, unknown>;
      return { name: label(r.name, `ranks[${index}].name`), minPoints: points(r.minPoints, `ranks[${index}].minPoints`, 0, 100000) };
    });
  }
  const unknown = Object.keys(data).filter((key) => !(key in DEFAULT_POINTS_CONFIG) && key !== "platform" && key !== "reason");
  if (unknown.length > 0) throw new HttpsError("invalid-argument", `${unknown[0]} is not a points setting.`, { field: unknown[0] });

  const ref = POINTS_CONFIG_REF(firestore);
  return firestore.runTransaction(async (transaction) => {
    const before = await readPointsConfig(firestore, transaction);
    const after = { ...before, ...values };
    if (JSON.stringify(before) === JSON.stringify(after)) return { config: before, changed: false };
    transaction.set(ref, { ...after, updatedAt: FieldValue.serverTimestamp(), updatedBy: caller.uid });
    writeAuditEntry(transaction, firestore, { actor: caller, platform, action: "updatePointsConfig", target: ref.path, before, after, reason });
    return { config: after, changed: true };
  });
}

// ----- Ledger and accounts ---------------------------------------------------------------------

export type LedgerEntry = {
  source: LedgerSource;
  pointsDelta: number;
  title: string;
  detail?: string;
  matchId?: string;
  createdBy?: string;
  /** When the credit happened; defaults to the server time. Check-ins use the claim time. */
  createdAt?: Timestamp;
};

/** What [applyCredit] needs, read before any write in the transaction. */
export type CreditContext = {
  uid: string;
  ledgerRef: DocumentReference;
  accountRef: DocumentReference;
  ledger: DocumentSnapshot;
  account: DocumentSnapshot;
  profile: DocumentSnapshot;
};

export function ledgerRef(firestore: Firestore, uid: string, entryId: string): DocumentReference {
  return firestore.collection("pointLedgers").doc(uid).collection("transactions").doc(entryId);
}

/** Reads the ledger entry, the account and the profile. Call before any write in the transaction. */
export async function readCreditContext(transaction: Transaction, firestore: Firestore, uid: string, entryId: string): Promise<CreditContext> {
  const ledger = ledgerRef(firestore, uid, entryId);
  const accountRef = firestore.collection("pointsAccounts").doc(uid);
  const [ledgerSnap, accountSnap, profileSnap] = await Promise.all([
    transaction.get(ledger),
    transaction.get(accountRef),
    transaction.get(firestore.collection("users").doc(uid)),
  ]);
  return { uid, ledgerRef: ledger, accountRef, ledger: ledgerSnap, account: accountSnap, profile: profileSnap };
}

/**
 * Writes the entry and updates the account, unless the entry already exists (then nothing is
 * written and it returns false). Prediction credits also count towards `totalPoints`, the
 * leaderboard points (prediction-only, the default for spec §11 Q5).
 */
export function applyCredit(
  transaction: Transaction,
  context: CreditContext,
  entry: LedgerEntry,
  prediction?: { won: boolean },
): boolean {
  if (context.ledger.exists) return false;
  const account = context.account.data() ?? {};
  const profile = context.profile.data() ?? {};
  const now = FieldValue.serverTimestamp();
  transaction.create(context.ledgerRef, { ...entry, createdAt: entry.createdAt ?? now });
  transaction.set(context.accountRef, {
    uid: context.uid,
    availablePoints: Number(account.availablePoints ?? 0) + entry.pointsDelta,
    totalPoints: Number(account.totalPoints ?? 0) + (entry.source === "PREDICTION" ? entry.pointsDelta : 0),
    predictionsGraded: Number(account.predictionsGraded ?? 0) + (prediction ? 1 : 0),
    predictionsWon: Number(account.predictionsWon ?? 0) + (prediction?.won ? 1 : 0),
    displayName: typeof profile.name === "string" && profile.name.trim() ? profile.name.trim() : "Athlete",
    collegeId: listedCollegeId(profile.collegeId),
    college: typeof profile.college === "string" ? profile.college : null,
    updatedAt: now,
    ...(context.account.exists ? {} : { createdAt: now }),
  }, { merge: true });
  return true;
}

function requireSignedIn(request: { auth: { uid: string } | null }): string {
  if (!request.auth) throw new HttpsError("unauthenticated", "Sign in to see your points.");
  return request.auth.uid;
}

type SignedInRequest = { data: unknown; auth: { uid: string } | null };

/** `awardWelcomeBonus()`, any signed-in athlete. Credits `welcome` once; later calls change nothing. */
export async function awardWelcomeBonusHandler(request: SignedInRequest, firestore: Firestore): Promise<{ awarded: boolean; points: number }> {
  const uid = requireSignedIn(request);
  return firestore.runTransaction(async (transaction) => {
    const config = await readPointsConfig(firestore, transaction);
    const context = await readCreditContext(transaction, firestore, uid, "welcome");
    // No profile (e.g. a deleted account's token still valid): don't recreate points records.
    if (!context.profile.exists) return { awarded: false, points: 0 };
    const awarded = applyCredit(transaction, context, { source: "BONUS", pointsDelta: config.welcomeBonus, title: "Welcome to URJA 2027" });
    return { awarded, points: awarded ? config.welcomeBonus : 0 };
  });
}

/**
 * `adjustPoints({ uid, delta, reason, platform })`, owner only. A manual correction with a
 * required reason, as ledger entry `adjust_{id}`. It can't take the balance below 0. Audited.
 */
export async function adjustPointsHandler(request: AdminRequest<unknown>, firestore: Firestore): Promise<{ entryId: string; availablePoints: number }> {
  const caller = await requireStaff(request, firestore, "owner");
  const data = typeof request.data === "object" && request.data !== null ? (request.data as Record<string, unknown>) : {};
  const platform = parsePlatform(data.platform);
  if (typeof data.uid !== "string" || data.uid.length < 1 || data.uid.length > 128) throw new HttpsError("invalid-argument", "Provide the athlete's uid.", { field: "uid" });
  const delta = points(data.delta, "delta", -10000, 10000);
  if (delta === 0) throw new HttpsError("invalid-argument", "delta can't be 0.", { field: "delta" });
  const reason = parseReason(data.reason);
  if (!reason) throw new HttpsError("invalid-argument", "Give a reason for the adjustment.", { field: "reason" });
  const uid = data.uid;
  const entryId = `adjust_${firestore.collection("pointLedgers").doc().id}`;
  return firestore.runTransaction(async (transaction) => {
    const context = await readCreditContext(transaction, firestore, uid, entryId);
    if (!context.account.exists && !context.profile.exists) throw new HttpsError("not-found", "No athlete has that uid.");
    const balance = Number(context.account.get("availablePoints") ?? 0);
    if (balance + delta < 0) {
      throw new HttpsError("failed-precondition", `That would take the balance below 0 (it's ${balance}).`, { reason: "NEGATIVE_BALANCE" });
    }
    applyCredit(transaction, context, { source: "ADJUSTMENT", pointsDelta: delta, title: "Points adjustment", detail: reason, createdBy: caller.uid });
    writeAuditEntry(transaction, firestore, {
      actor: caller, platform, action: "adjustPoints", target: context.ledgerRef.path,
      before: { availablePoints: balance }, after: { availablePoints: balance + delta, delta }, reason,
    });
    return { entryId, availablePoints: balance + delta };
  });
}

function iso(value: unknown): string | null {
  return value instanceof Timestamp ? value.toDate().toISOString() : null;
}

/** `getMyPointLedger()`, any signed-in athlete: the account and every entry, newest first. */
export async function getMyPointLedgerHandler(request: SignedInRequest, firestore: Firestore) {
  const uid = requireSignedIn(request);
  const [account, entries] = await Promise.all([
    firestore.collection("pointsAccounts").doc(uid).get(),
    firestore.collection("pointLedgers").doc(uid).collection("transactions").orderBy("createdAt", "desc").get(),
  ]);
  const data = account.data() ?? {};
  return {
    availablePoints: Number(data.availablePoints ?? 0),
    totalPoints: Number(data.totalPoints ?? 0),
    predictionsGraded: Number(data.predictionsGraded ?? 0),
    predictionsWon: Number(data.predictionsWon ?? 0),
    entries: entries.docs.map((document) => {
      const entry = document.data();
      return {
        id: document.id,
        source: entry.source,
        pointsDelta: entry.pointsDelta,
        title: entry.title ?? "",
        detail: entry.detail ?? null,
        matchId: entry.matchId ?? null,
        createdAt: iso(entry.createdAt),
      };
    }),
  };
}

/**
 * `getPointsConfig()`, any signed-in user (#102): the reward tiers, ranks and the point values
 * the app shows under "ways to earn". Clients can't read `config/points` directly.
 */
export async function getPointsConfigHandler(request: SignedInRequest, firestore: Firestore): Promise<PointsConfig> {
  requireSignedIn(request);
  return readPointsConfig(firestore);
}

// ----- Leaderboards ----------------------------------------------------------------------------

export const LEADERBOARD_SIZE = 100;

/** `users/{uid}.collegeId` when the athlete picked "Other" in the app (#105). */
export const OTHER_COLLEGE_ID = "other";

/**
 * The `colleges` id an athlete belongs to, or null. "Other" (#105) is not a college: those
 * athletes are grouped by the name they typed, so unlisted colleges never share one row.
 */
export function listedCollegeId(value: unknown): string | null {
  if (typeof value !== "string") return null;
  const id = value.trim();
  return id && id !== OTHER_COLLEGE_ID ? id : null;
}

/**
 * Rebuilds `leaderboards/individual` (top 100 by prediction points) and `leaderboards/colleges`
 * (every college's total). Runs after grading and on a schedule. Display names and colleges only:
 * no uids or contact details leave the server.
 */
export async function rebuildLeaderboards(firestore: Firestore): Promise<{ individuals: number; colleges: number }> {
  // shortcut: a rebuild racing an account deletion can re-add the row until the hourly rebuild; a per-account profile check would cost a getAll per run.
  const accounts = await firestore.collection("pointsAccounts").get();
  const rows = accounts.docs
    .map((document) => document.data())
    .filter((data) => Number(data.predictionsGraded ?? 0) > 0)
    .map((data) => ({
      displayName: String(data.displayName ?? "Athlete"),
      // Accounts written before #105's "Other" fix may still hold "other".
      collegeId: listedCollegeId(data.collegeId),
      college: typeof data.college === "string" ? data.college : null,
      totalPoints: Number(data.totalPoints ?? 0),
      predictionsWon: Number(data.predictionsWon ?? 0),
      predictionsGraded: Number(data.predictionsGraded ?? 0),
    }))
    .sort((a, b) => b.totalPoints - a.totalPoints || a.displayName.localeCompare(b.displayName));
  let rank = 0;
  const individual = rows.slice(0, LEADERBOARD_SIZE).map((row, index, all) => {
    if (index === 0 || all[index - 1].totalPoints !== row.totalPoints) rank = index + 1;
    return { rank, ...row };
  });
  const byCollege = new Map<string, { collegeId: string | null; college: string; totalPoints: number; members: number }>();
  for (const row of rows) {
    const key = row.collegeId ?? row.college?.trim().toLowerCase();
    if (!key) continue;
    const current = byCollege.get(key) ?? { collegeId: row.collegeId, college: row.college ?? row.collegeId ?? key, totalPoints: 0, members: 0 };
    current.totalPoints += row.totalPoints;
    current.members += 1;
    byCollege.set(key, current);
  }
  const colleges = [...byCollege.values()].sort((a, b) => b.totalPoints - a.totalPoints).map((row, index) => ({ rank: index + 1, ...row }));
  const now = FieldValue.serverTimestamp();
  const batch = firestore.batch();
  batch.set(firestore.collection("leaderboards").doc("individual"), { entries: individual, updatedAt: now });
  batch.set(firestore.collection("leaderboards").doc("colleges"), { entries: colleges, updatedAt: now });
  await batch.commit();
  return { individuals: individual.length, colleges: colleges.length };
}

/** The caller's rank by prediction points (1 + how many have more); `null` before any grading. */
async function myRank(firestore: Firestore, uid: string) {
  const account = (await firestore.collection("pointsAccounts").doc(uid).get()).data();
  if (!account || Number(account.predictionsGraded ?? 0) === 0) return null;
  const totalPoints = Number(account.totalPoints ?? 0);
  const ahead = await firestore.collection("pointsAccounts").where("totalPoints", ">", totalPoints).count().get();
  return { rank: ahead.data().count + 1, totalPoints, displayName: String(account.displayName ?? "Athlete") };
}

/** `getLeaderboards()`, any signed-in user: the precomputed boards plus the caller's rank. */
export async function getLeaderboardsHandler(request: SignedInRequest, firestore: Firestore) {
  const uid = requireSignedIn(request);
  const [individual, colleges, me] = await Promise.all([
    firestore.collection("leaderboards").doc("individual").get(),
    firestore.collection("leaderboards").doc("colleges").get(),
    myRank(firestore, uid),
  ]);
  return {
    individual: (individual.get("entries") as unknown[] | undefined) ?? [],
    colleges: (colleges.get("entries") as unknown[] | undefined) ?? [],
    updatedAt: iso(individual.get("updatedAt")),
    me,
  };
}

/** `getMyRank()`, any signed-in user. */
export async function getMyRankHandler(request: SignedInRequest, firestore: Firestore) {
  return { me: await myRank(firestore, requireSignedIn(request)) };
}
