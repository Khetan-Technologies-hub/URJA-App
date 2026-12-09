import { createHash } from "node:crypto";
import { FieldValue, Timestamp, type Firestore } from "firebase-admin/firestore";
import type { Auth, UserRecord } from "firebase-admin/auth";
import { HttpsError } from "firebase-functions/v2/https";
import { ADMIN_USERS_COLLECTION } from "./admin.js";
import { parsePlatform, parseReason, writeAuditEntry, type AuditActor, type AuditPlatform } from "./audit.js";
import { claimsForRole, isAdminRole, requireRole, type AdminRequest, type AdminRole } from "./roles.js";

/**
 * Scorers are assigned per sport (#114, Manager decision on URJA Admin #20). A scorer may update
 * only matches whose `sportId` is in their `sportIds` claim (checked by `publishMatchUpdate`).
 *
 * Assignments for an email that has never signed in wait in `pendingScorers/{emailHash}` and apply
 * on that account's first sign-in (auth trigger) or its first `getMyAdminProfile` call.
 */
export const PENDING_SCORERS_COLLECTION = "pendingScorers";
const SPORT_ID = /^[a-z0-9_-]{1,128}$/;


/** Roles that already outrank a scorer; assigning a sport never lowers them. */
const ABOVE_SCORER: ReadonlySet<AdminRole> = new Set(["owner", "organiser"]);

export function pendingId(email: string): string {
  return createHash("sha256").update(email).digest("hex").slice(0, 40);
}

function parseEmail(value: unknown): string {
  if (typeof value !== "string") throw new HttpsError("invalid-argument", "Provide the scorer's email address.", { field: "email" });
  const email = value.trim().toLowerCase();
  if (email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    throw new HttpsError("invalid-argument", "Provide a valid email address.", { field: "email" });
  }
  return email;
}

function sportIdsOf(value: unknown): string[] {
  return Array.isArray(value) ? value.filter((id): id is string => typeof id === "string") : [];
}

type AssignInput = { sportId: string; email: string; assign: boolean; platform: AuditPlatform; reason?: string };

function parseAssign(value: unknown): AssignInput {
  if (typeof value !== "object" || value === null || Array.isArray(value)) {
    throw new HttpsError("invalid-argument", "Provide a sport, an email and whether to assign.");
  }
  const data = value as Record<string, unknown>;
  if (typeof data.sportId !== "string" || !SPORT_ID.test(data.sportId)) {
    throw new HttpsError("invalid-argument", "Provide a valid sport ID.", { field: "sportId" });
  }
  if (typeof data.assign !== "boolean") {
    throw new HttpsError("invalid-argument", "assign must be true or false.", { field: "assign" });
  }
  return {
    sportId: data.sportId,
    email: parseEmail(data.email),
    assign: data.assign,
    platform: parsePlatform(data.platform),
    reason: parseReason(data.reason),
  };
}

async function findUser(auth: Auth, email: string): Promise<UserRecord | null> {
  try {
    return await auth.getUserByEmail(email);
  } catch (error) {
    if ((error as { code?: unknown }).code === "auth/user-not-found") return null;
    throw error;
  }
}

export type ScorerChange = {
  uid: string | null;
  email: string;
  role: AdminRole | null;
  sportIds: string[];
  pending: boolean;
  changed: boolean;
};

/** The role an account ends with after its sports change. */
function nextRole(current: AdminRole | null, sportIds: string[]): AdminRole | null {
  if (current !== null && ABOVE_SCORER.has(current)) return current;
  if (sportIds.length > 0) return "scorer";
  // The last sport went: a scorer loses the role; desk and viewer keep theirs.
  return current === "scorer" ? null : current;
}

/**
 * Applies a new sport list to a signed-up account: record, audit entry, then claims.
 *
 * Any pending assignment for the account's email is folded in first and deleted in the same
 * transaction, so a pending record never outlives the account it was waiting for (an owner's later
 * removal can't be undone by an old pending sport). `appliedPending` says whether one existed.
 */
async function applyToAccount(
  firestore: Firestore,
  auth: Auth,
  user: UserRecord,
  email: string,
  change: (current: string[]) => string[],
  audit: { actor: AuditActor; platform: AuditPlatform; action: string; reason?: string },
): Promise<ScorerChange & { appliedPending: boolean }> {
  const ref = firestore.collection(ADMIN_USERS_COLLECTION).doc(user.uid);
  const pendingRef = firestore.collection(PENDING_SCORERS_COLLECTION).doc(pendingId(email));
  const result = await firestore.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(ref);
    const pending = await transaction.get(pendingRef);
    const data = snapshot.data();
    const currentRole = data?.active === true && isAdminRole(data.role) ? (data.role as AdminRole) : null;
    const currentSports = sportIdsOf(data?.sportIds);
    const pendingSports = sportIdsOf(pending.data()?.sportIds);
    const sportIds = [...new Set(change([...currentSports, ...pendingSports]))].sort();
    const role = nextRole(currentRole, sportIds);
    const changed = role !== currentRole || JSON.stringify(sportIds) !== JSON.stringify([...currentSports].sort());
    // Gaining a sport needs no sign-out: the claims apply at the next token refresh. Losing a sport,
    // or any change away from an existing role, revokes refresh tokens so the old access ends.
    const lostAccess =
      (currentRole !== null && role !== currentRole) || currentSports.some((id) => !sportIds.includes(id));
    if (pending.exists) transaction.delete(pendingRef);
    if (!changed) return { role, sportIds, changed, lostAccess, appliedPending: pending.exists };
    const now = FieldValue.serverTimestamp();
    transaction.set(
      ref,
      {
        email,
        role,
        active: role !== null,
        sportIds,
        sportsAssignedBy: audit.actor.uid,
        sportsAssignedAt: now,
        // A grant ends any earlier revoke, so its fields must not survive the merge (as in admin.ts).
        ...(role !== currentRole && role !== null
          ? { grantedBy: audit.actor.uid, grantedAt: now, revokedBy: FieldValue.delete(), revokedAt: FieldValue.delete() }
          : {}),
        ...(role === null && currentRole !== null ? { revokedBy: audit.actor.uid, revokedAt: now } : {}),
      },
      { merge: true },
    );
    writeAuditEntry(transaction, firestore, {
      actor: audit.actor,
      platform: audit.platform,
      action: audit.action,
      target: ref.path,
      before:
        snapshot.exists || pending.exists
          ? {
              email,
              role: currentRole,
              sportIds: currentSports,
              ...(pending.exists ? { pendingSportIds: pendingSports } : {}),
            }
          : null,
      after: { email, role, sportIds },
      reason: audit.reason,
    });
    return { role, sportIds, changed, lostAccess, appliedPending: pending.exists };
  });
  // Claims live in Firebase Auth, outside the transaction; a failure here fails the call, and a
  // retry finds the record already changed and re-applies the claims.
  const { sportIds: _old, ...kept } = claimsForRole(user.customClaims, result.role);
  await auth.setCustomUserClaims(user.uid, result.sportIds.length > 0 ? { ...kept, sportIds: result.sportIds } : kept);
  if (result.lostAccess) await auth.revokeRefreshTokens(user.uid);
  return {
    uid: user.uid,
    email,
    role: result.role,
    sportIds: result.sportIds,
    pending: false,
    changed: result.changed,
    appliedPending: result.appliedPending,
  };
}

/**
 * `assignSportScorer({ sportId, email, assign, platform, reason? })`, owner only. Adds or removes
 * one sport for a scorer, granting the `scorer` role with the first sport and removing it with
 * the last. An account that has never signed in gets a pending assignment instead.
 */
export async function assignSportScorerHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
  auth: Auth,
): Promise<ScorerChange> {
  const caller = requireRole(request, "owner");
  const input = parseAssign(request.data);
  const sport = await firestore.collection("sports").doc(input.sportId).get();
  if (!sport.exists) {
    throw new HttpsError("invalid-argument", `No sport has the ID "${input.sportId}".`, { field: "sportId" });
  }
  const change = (current: string[]) =>
    input.assign ? [...current, input.sportId] : current.filter((id) => id !== input.sportId);
  const audit = { actor: caller, platform: input.platform, action: "assignSportScorer", reason: input.reason };

  const user = await findUser(auth, input.email);
  if (user) {
    const { appliedPending: _applied, ...result } = await applyToAccount(firestore, auth, user, input.email, change, audit);
    return result;
  }

  // Never signed in: keep the assignment until they do.
  const ref = firestore.collection(PENDING_SCORERS_COLLECTION).doc(pendingId(input.email));
  return firestore.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(ref);
    const current = sportIdsOf(snapshot.data()?.sportIds);
    const sportIds = [...new Set(change(current))].sort();
    const changed = JSON.stringify(sportIds) !== JSON.stringify([...current].sort());
    if (changed) {
      if (sportIds.length === 0) {
        transaction.delete(ref);
      } else {
        transaction.set(ref, {
          email: input.email,
          sportIds,
          assignedBy: caller.uid,
          assignedAt: FieldValue.serverTimestamp(),
        });
      }
      writeAuditEntry(transaction, firestore, {
        actor: caller,
        platform: input.platform,
        action: "assignSportScorer",
        target: ref.path,
        before: snapshot.exists ? { email: input.email, sportIds: current, pending: true } : null,
        after: sportIds.length === 0 ? null : { email: input.email, sportIds, pending: true },
        reason: input.reason,
      });
    }
    return { uid: null, email: input.email, role: null, sportIds, pending: sportIds.length > 0, changed };
  });
}

export const PENDING_ACTOR: AuditActor = { uid: "pending-scorer-assignment", email: null, role: null };

/**
 * Applies and clears a pending assignment for [user], if there is one. Runs on first sign-in (auth
 * trigger) and from `getMyAdminProfile`. Returns null when nothing was pending.
 */
export async function applyPendingScorer(firestore: Firestore, auth: Auth, user: UserRecord): Promise<ScorerChange | null> {
  const email = user.email?.trim().toLowerCase();
  if (!email) return null;
  // Cheap check first, so an account with nothing pending never opens a transaction.
  if (!(await firestore.collection(PENDING_SCORERS_COLLECTION).doc(pendingId(email)).get()).exists) return null;
  // The transaction re-reads, applies and deletes the pending record, so a concurrent call (the
  // trigger and getMyAdminProfile together) applies it once and the other finds nothing to do.
  const { appliedPending, ...result } = await applyToAccount(
    firestore,
    auth,
    user,
    email,
    (current) => current,
    { actor: PENDING_ACTOR, platform: "script", action: "applyPendingScorer" },
  );
  return appliedPending ? result : null;
}

/**
 * `getMyAdminProfile()`, any signed-in account. Applies a pending scorer assignment, then returns
 * the caller's admin role and sports as stored. After `applied: true` the app refreshes its token.
 */
export async function getMyAdminProfileHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
  auth: Auth,
): Promise<{ role: AdminRole | null; sportIds: string[]; applied: boolean }> {
  if (!request.auth) throw new HttpsError("unauthenticated", "Sign in to read your admin profile.");
  const user = await auth.getUser(request.auth.uid);
  const applied = await applyPendingScorer(firestore, auth, user);
  const record = (await firestore.collection(ADMIN_USERS_COLLECTION).doc(user.uid).get()).data();
  const role = record?.active === true && isAdminRole(record.role) ? (record.role as AdminRole) : null;
  return { role, sportIds: sportIdsOf(record?.sportIds), applied: applied !== null };
}

export type ScorerEntry = {
  uid: string | null;
  email: string;
  role: AdminRole | null;
  sportIds: string[];
  assignedBy: string | null;
  assignedAt: string | null;
  pending: boolean;
};

function iso(value: unknown): string | null {
  return value instanceof Timestamp ? value.toDate().toISOString() : null;
}

/**
 * `listScorers()`, owner or organiser. Every account with at least one sport, and every pending
 * assignment, sorted by email.
 */
export async function listScorersHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<{ scorers: ScorerEntry[] }> {
  requireRole(request, "owner", "organiser");
  const [accounts, pending] = await Promise.all([
    firestore.collection(ADMIN_USERS_COLLECTION).get(),
    firestore.collection(PENDING_SCORERS_COLLECTION).get(),
  ]);
  const scorers: ScorerEntry[] = [
    ...accounts.docs
      .map((document) => ({ id: document.id, data: document.data() }))
      .filter(({ data }) => sportIdsOf(data.sportIds).length > 0)
      .map(({ id, data }) => ({
        uid: id,
        email: typeof data.email === "string" ? data.email : "",
        role: data.active === true && isAdminRole(data.role) ? (data.role as AdminRole) : null,
        sportIds: sportIdsOf(data.sportIds),
        assignedBy: typeof data.sportsAssignedBy === "string" ? data.sportsAssignedBy : null,
        assignedAt: iso(data.sportsAssignedAt),
        pending: false,
      })),
    ...pending.docs.map((document) => {
      const data = document.data();
      return {
        uid: null,
        email: typeof data.email === "string" ? data.email : "",
        role: null,
        sportIds: sportIdsOf(data.sportIds),
        assignedBy: typeof data.assignedBy === "string" ? data.assignedBy : null,
        assignedAt: iso(data.assignedAt),
        pending: true,
      };
    }),
  ];
  scorers.sort((a, b) => a.email.localeCompare(b.email));
  return { scorers };
}



export type ScoringDefinitionEntry = { id: string; name: string; scoring: unknown };

/**
 * `getScoringDefinitions()`, owner, organiser or scorer (#114, for URJA Admin #21). Returns the
 * sports the caller may score with their scoring definitions: every sport for owners and
 * organisers, only the `sportIds` in a scorer's record. Sports without scoring are included with
 * `scoring: null`, so the portal can say a sport isn't set up.
 */
export async function getScoringDefinitionsHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<{ sports: ScoringDefinitionEntry[] }> {
  const caller = requireRole(request, "owner", "organiser", "scorer");
  let ids: string[] | null = null;
  if (caller.role === "scorer") {
    const record = (await firestore.collection(ADMIN_USERS_COLLECTION).doc(caller.uid).get()).data();
    ids = sportIdsOf(record?.sportIds);
  }
  const snapshot = await firestore.collection("sports").get();
  const sports = snapshot.docs
    .filter((document) => ids === null || ids.includes(document.id))
    .map((document) => {
      const data = document.data();
      return {
        id: document.id,
        name: typeof data.name === "string" ? data.name : document.id,
        scoring: data.scoring ?? null,
      };
    })
    .sort((a, b) => a.id.localeCompare(b.id));
  return { sports };
}
