import { createHash } from "node:crypto";
import { FieldValue, type DocumentReference, type Firestore, type Transaction } from "firebase-admin/firestore";
import type { Auth, UserRecord } from "firebase-admin/auth";
import { HttpsError } from "firebase-functions/v2/https";
import { writeAuditEntry, type AuditActor, type AuditPlatform } from "./audit.js";
import { claimsForRole, isAdminRole, requireRole, type AdminAuth, type AdminRequest, type AdminRole } from "./roles.js";

/**
 * Sports coordinators and per-match organisers (#156, Manager decision of 10 Dec 2026).
 *
 * - A coordinator's sports are `adminUsers/{uid}.sportIds` (and the `sportIds` claim).
 * - A match's organisers are `matches/{id}.organiserUids`; emails that haven't signed in yet wait in
 *   `matches/{id}.pendingOrganiserEmails`.
 * - Coordinator sports for an email that hasn't signed in yet wait in `pendingCoordinators/{hash}`.
 *
 * The role follows from what an account holds: one sport or more makes it `coordinator`, one match
 * or more makes it `scorer` (shown "Match organiser"), and nothing makes it lose either. Owners and
 * legacy organisers keep their role. Desk and viewer are raised by an assignment, and the raised
 * account's earlier role is kept in `adminUsers/{uid}.baseRole`, so it gets that role back when its
 * last sport and match are gone: an assignment never takes away a role it didn't grant.
 *
 * Access checks read these documents, not the token, so a removal takes effect at once.
 */
export const ADMIN_USERS_COLLECTION = "adminUsers";
export const PENDING_COORDINATORS_COLLECTION = "pendingCoordinators";
export const SPORT_ID = /^[a-z0-9_-]{1,128}$/;
export const MATCH_ID = /^[A-Za-z0-9_-]{1,128}$/;

/** Roles that already outrank both assignments; assigning never changes them. */
const ABOVE_ASSIGNMENTS: ReadonlySet<AdminRole> = new Set(["owner", "organiser"]);

export function pendingId(email: string): string {
  return createHash("sha256").update(email).digest("hex").slice(0, 40);
}

export function parseEmail(value: unknown): string {
  if (typeof value !== "string") throw new HttpsError("invalid-argument", "Provide an email address.", { field: "email" });
  const email = value.trim().toLowerCase();
  if (email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    throw new HttpsError("invalid-argument", "Provide a valid email address.", { field: "email" });
  }
  return email;
}

export function stringsOf(value: unknown): string[] {
  return Array.isArray(value) ? value.filter((id): id is string => typeof id === "string") : [];
}

export async function findUser(auth: Auth, email: string): Promise<UserRecord | null> {
  try {
    return await auth.getUserByEmail(email);
  } catch (error) {
    if ((error as { code?: unknown }).code === "auth/user-not-found") return null;
    throw error;
  }
}

/** Roles that come only from assignments. */
const ASSIGNED: ReadonlySet<AdminRole> = new Set(["coordinator", "scorer"]);

/**
 * The role an account ends with after its sports or matches change. [base] is the role it had
 * before an assignment raised it (desk or viewer), which it gets back when nothing is left.
 */
export function nextRole(
  current: AdminRole | null,
  base: AdminRole | null,
  sportIds: string[],
  organisesMatches: boolean,
): AdminRole | null {
  if (current !== null && ABOVE_ASSIGNMENTS.has(current)) return current;
  if (sportIds.length > 0) return "coordinator";
  if (organisesMatches) return "scorer";
  return current !== null && ASSIGNED.has(current) ? base : current;
}

/** The stored role an assignment raised the account from, if any. */
function baseRoleOf(data: Record<string, unknown> | undefined): AdminRole | null {
  const base = data?.baseRole;
  return isAdminRole(base) && !ASSIGNED.has(base as AdminRole) && !ABOVE_ASSIGNMENTS.has(base as AdminRole)
    ? (base as AdminRole)
    : null;
}

function activeRole(data: Record<string, unknown> | undefined): AdminRole | null {
  return data?.active === true && isAdminRole(data.role) ? (data.role as AdminRole) : null;
}

async function storedRole(firestore: Firestore, uid: string, transaction?: Transaction) {
  const ref = firestore.collection(ADMIN_USERS_COLLECTION).doc(uid);
  const data = (transaction ? await transaction.get(ref) : await ref.get()).data();
  return { role: activeRole(data), data };
}

/**
 * Whether [uid]'s stored record is an active owner. An ID token keeps its `owner` claim for up to
 * an hour after the owner is demoted, so owner access is checked against the record, not the token.
 */
export async function isStoredOwner(firestore: Firestore, uid: string, transaction?: Transaction): Promise<boolean> {
  return (await storedRole(firestore, uid, transaction)).role === "owner";
}

/**
 * `requireRole` for admin callables. A token that says `owner` is checked against the stored
 * record, since the claim outlives a demotion by up to an hour: a demoted owner acts as the role
 * they now hold, and is refused when that role isn't allowed. Other roles are taken from the token.
 */
export async function requireStaff(
  request: AdminRequest<unknown>,
  firestore: Firestore,
  ...allowed: AdminRole[]
): Promise<AdminAuth> {
  const caller = requireRole(request, ...allowed);
  if (caller.role !== "owner") return caller;
  const { role } = await storedRole(firestore, caller.uid);
  if (role === "owner") return caller;
  if (role === null || !allowed.includes(role)) {
    throw new HttpsError("permission-denied", "Your account does not have access to this action.");
  }
  return { ...caller, role };
}

/** `requireStaff(request, firestore, "owner")`. */
export function requireOwner(request: AdminRequest<unknown>, firestore: Firestore): Promise<AdminAuth> {
  return requireStaff(request, firestore, "owner");
}

/**
 * The sports a caller coordinates, from their stored record: `null` means every sport (a stored
 * owner). A caller whose record is no longer an active coordinator gets an empty list, whatever
 * their token says.
 */
export async function coordinatedSports(
  firestore: Firestore,
  caller: AdminAuth,
  transaction?: Transaction,
): Promise<string[] | null> {
  const { role, data } = await storedRole(firestore, caller.uid, transaction);
  if (role === "owner") return null;
  return role === "coordinator" ? stringsOf(data?.sportIds) : [];
}

/** Refuses a coordinator acting outside their sports. `sports === null` (owner) allows all. */
export function requireCoordinated(sports: string[] | null, ...sportIds: unknown[]): void {
  if (sports === null) return;
  for (const sportId of sportIds) {
    if (typeof sportId !== "string" || !sports.includes(sportId)) {
      throw new HttpsError("permission-denied", "You don't coordinate this sport.", { reason: "SPORT_NOT_COORDINATED" });
    }
  }
}

export type AssignmentState = {
  uid: string | null;
  email: string;
  role: AdminRole | null;
  sportIds: string[];
  matchIds: string[];
  pending: boolean;
  changed: boolean;
};

export type AccountChange = {
  /** New coordinator sports from the current ones (pending ones folded in). */
  sports?: (current: string[]) => string[];
  /** Adds or removes the account on one match. */
  match?: { ref: DocumentReference; assign: boolean };
};

export type AuditContext = { actor: AuditActor; platform: AuditPlatform; action: string; reason?: string; target?: string };

export type AccountResult = AssignmentState & { appliedPending: boolean; lostAccess: boolean };

/**
 * Applies a change to a signed-up account in one transaction: its record, its matches and one
 * audit entry. Pending assignments for the account's email (coordinator sports and match
 * invitations) are folded in and cleared in the same transaction, so a pending record never
 * outlives the account it was waiting for. Then the claims are set, and refresh tokens are revoked
 * when the account lost any access.
 */
export async function applyAccountChange(
  firestore: Firestore,
  auth: Auth,
  user: UserRecord,
  email: string,
  change: AccountChange,
  audit: AuditContext,
  /** Reads and checks to make first in the same transaction, such as the caller's access. */
  check?: (transaction: Transaction) => Promise<void>,
): Promise<AccountResult> {
  const ref = firestore.collection(ADMIN_USERS_COLLECTION).doc(user.uid);
  const pendingRef = firestore.collection(PENDING_COORDINATORS_COLLECTION).doc(pendingId(email));
  const matches = firestore.collection("matches");
  const result = await firestore.runTransaction(async (transaction) => {
    // Every read comes before any write.
    await check?.(transaction);
    const snapshot = await transaction.get(ref);
    const pending = await transaction.get(pendingRef);
    const organised = await transaction.get(matches.where("organiserUids", "array-contains", user.uid));
    const invited = await transaction.get(matches.where("pendingOrganiserEmails", "array-contains", email));

    const data = snapshot.data();
    const currentRole = activeRole(data);
    const baseRole = currentRole !== null && ASSIGNED.has(currentRole) ? baseRoleOf(data) : null;
    const currentSports = stringsOf(data?.sportIds).sort();
    const pendingSports = stringsOf(pending.data()?.sportIds);
    const currentMatches = organised.docs.map((document) => document.id);
    const invitedMatches = invited.docs.map((document) => document.id);

    let sportIds = [...new Set([...currentSports, ...pendingSports])];
    const matchIds = new Set([...currentMatches, ...invitedMatches]);
    if (change.sports) sportIds = [...new Set(change.sports(sportIds))];
    if (change.match) {
      if (change.match.assign) matchIds.add(change.match.ref.id);
      else matchIds.delete(change.match.ref.id);
    }
    sportIds.sort();
    const role = nextRole(currentRole, baseRole, sportIds, matchIds.size > 0);
    const appliedPending = pending.exists || invited.size > 0;
    const lostMatches = currentMatches.filter((id) => !matchIds.has(id));
    const gainedMatches = [...matchIds].filter((id) => !currentMatches.includes(id));
    const recordChanged = role !== currentRole || JSON.stringify(sportIds) !== JSON.stringify(currentSports);
    const changed = recordChanged || lostMatches.length > 0 || gainedMatches.length > 0;
    // Gaining needs no sign-out: claims apply at the next token refresh. Losing a sport, a match or
    // a role revokes refresh tokens so the old access ends.
    const lostAccess =
      (currentRole !== null && role !== currentRole) ||
      currentSports.some((id) => !sportIds.includes(id)) ||
      lostMatches.length > 0;

    if (pending.exists) transaction.delete(pendingRef);
    for (const document of invited.docs) {
      transaction.update(document.ref, { pendingOrganiserEmails: FieldValue.arrayRemove(email) });
    }
    for (const id of gainedMatches) {
      transaction.update(matches.doc(id), { organiserUids: FieldValue.arrayUnion(user.uid) });
    }
    for (const id of lostMatches) {
      transaction.update(matches.doc(id), { organiserUids: FieldValue.arrayRemove(user.uid) });
    }
    if (!changed) return { role, sportIds, matchIds: [...matchIds].sort(), changed, lostAccess, appliedPending };

    if (recordChanged) {
      const now = FieldValue.serverTimestamp();
      transaction.set(
        ref,
        {
          email,
          role,
          active: role !== null,
          sportIds,
          ...(JSON.stringify(sportIds) !== JSON.stringify(currentSports)
            ? { sportsAssignedBy: audit.actor.uid, sportsAssignedAt: now }
            : {}),
          // A grant ends any earlier revoke, so its fields must not survive the merge (as in admin.ts).
          ...(role !== currentRole && role !== null
            ? { grantedBy: audit.actor.uid, grantedAt: now, revokedBy: FieldValue.delete(), revokedAt: FieldValue.delete() }
            : {}),
          ...(role === null && currentRole !== null ? { revokedBy: audit.actor.uid, revokedAt: now } : {}),
          // Remember the role an assignment raised the account from; drop it once that role is back.
          ...(role !== null && ASSIGNED.has(role)
            ? currentRole !== null && !ASSIGNED.has(currentRole) && !ABOVE_ASSIGNMENTS.has(currentRole)
              ? { baseRole: currentRole }
              : {}
            : { baseRole: FieldValue.delete() }),
        },
        { merge: true },
      );
    }
    const hadSomething = snapshot.exists || pending.exists || invited.size > 0 || currentMatches.length > 0;
    writeAuditEntry(transaction, firestore, {
      actor: audit.actor,
      platform: audit.platform,
      action: audit.action,
      target: audit.target ?? ref.path,
      before: hadSomething
        ? {
            email,
            role: currentRole,
            sportIds: currentSports,
            matchIds: currentMatches.sort(),
            ...(pending.exists ? { pendingSportIds: pendingSports } : {}),
            ...(invited.size > 0 ? { pendingMatchIds: invitedMatches.sort() } : {}),
          }
        : null,
      after: { email, role, sportIds, matchIds: [...matchIds].sort() },
      reason: audit.reason,
    });
    return { role, sportIds, matchIds: [...matchIds].sort(), changed, lostAccess, appliedPending };
  });

  // Claims live in Firebase Auth, outside the transaction; a failure here fails the call, and a
  // retry finds the documents already changed and re-applies the claims.
  const { sportIds: _old, ...kept } = claimsForRole(user.customClaims, result.role);
  const coordinates = result.role === "coordinator" && result.sportIds.length > 0;
  await auth.setCustomUserClaims(user.uid, coordinates ? { ...kept, sportIds: result.sportIds } : kept);
  if (result.lostAccess) await auth.revokeRefreshTokens(user.uid);
  return {
    uid: user.uid,
    email,
    role: result.role,
    sportIds: result.sportIds,
    matchIds: result.matchIds,
    pending: false,
    changed: result.changed,
    appliedPending: result.appliedPending,
    lostAccess: result.lostAccess,
  };
}

export const PENDING_ACTOR: AuditActor = { uid: "pending-assignment", email: null, role: null };

/**
 * Applies and clears pending assignments for [user] (coordinator sports and match invitations),
 * if there are any. Runs on first sign-in (auth trigger) and from `getMyAdminProfile`. Returns
 * null when nothing was pending.
 */
export async function applyPendingAssignments(
  firestore: Firestore,
  auth: Auth,
  user: UserRecord,
): Promise<AssignmentState | null> {
  const email = user.email?.trim().toLowerCase();
  if (!email) return null;
  // Cheap checks first, so an account with nothing pending never opens a transaction.
  const [pending, invited] = await Promise.all([
    firestore.collection(PENDING_COORDINATORS_COLLECTION).doc(pendingId(email)).get(),
    firestore.collection("matches").where("pendingOrganiserEmails", "array-contains", email).limit(1).get(),
  ]);
  if (!pending.exists && invited.empty) return null;
  // The transaction re-reads, applies and clears, so the trigger and getMyAdminProfile running
  // together apply it once and the other finds nothing to do.
  const { appliedPending, lostAccess: _lost, ...result } = await applyAccountChange(firestore, auth, user, email, {}, {
    actor: PENDING_ACTOR,
    platform: "script",
    action: "applyPendingAssignments",
  });
  return appliedPending ? result : null;
}
