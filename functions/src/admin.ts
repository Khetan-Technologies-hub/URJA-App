import { FieldValue, Timestamp, type Firestore } from "firebase-admin/firestore";
import type { Auth, UserRecord } from "firebase-admin/auth";
import { HttpsError } from "firebase-functions/v2/https";
import {
  parsePlatform,
  parseReason,
  writeAuditEntry,
  type AuditActor,
  type AuditPlatform,
} from "./audit.js";
import { ADMIN_USERS_COLLECTION, PENDING_COORDINATORS_COLLECTION, pendingId, requireOwner, stringsOf } from "./assignments.js";
import {
  GRANTABLE_ROLES,
  claimsForRole,
  isAdminRole,
  requireRole,
  type AdminRequest,
  type AdminRole,
} from "./roles.js";

export { ADMIN_USERS_COLLECTION };

type SetAdminRoleInput = {
  email: string;
  role: AdminRole | null;
  platform: ReturnType<typeof parsePlatform>;
  reason?: string;
};

export type SetAdminRoleResult = {
  uid: string;
  role: AdminRole | null;
  /** False when the account already had this role; claims are still re-applied. */
  changed: boolean;
};

function parseEmail(value: unknown): string {
  if (typeof value !== "string") {
    throw new HttpsError("invalid-argument", "Provide the account's email address.");
  }
  const email = value.trim().toLowerCase();
  if (email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    throw new HttpsError("invalid-argument", "Provide a valid email address.");
  }
  return email;
}

function parseSetAdminRole(value: unknown): SetAdminRoleInput {
  if (typeof value !== "object" || value === null || Array.isArray(value)) {
    throw new HttpsError("invalid-argument", "Provide an email and a role.");
  }
  const data = value as Record<string, unknown>;
  if (!("role" in data) || (data.role !== null && !isAdminRole(data.role))) {
    throw new HttpsError(
      "invalid-argument",
      "Role must be owner, desk, viewer, or null to revoke.",
    );
  }
  if (data.role !== null && !GRANTABLE_ROLES.includes(data.role as AdminRole)) {
    // #156: the all-sports organiser is retired; coordinators and match organisers are assigned
    // per sport and per match, so they always come with what they may act on.
    throw new HttpsError(
      "invalid-argument",
      data.role === "organiser"
        ? "The organiser role is retired. Make a sports coordinator or pick match organisers instead."
        : "Assign coordinators with assignSportCoordinator and match organisers with assignMatchOrganiser.",
      { field: "role", reason: "ROLE_NOT_GRANTABLE" },
    );
  }
  return {
    email: parseEmail(data.email),
    role: data.role as AdminRole | null,
    platform: parsePlatform(data.platform),
    reason: parseReason(data.reason),
  };
}

async function findUserByEmail(auth: Auth, email: string): Promise<UserRecord> {
  try {
    return await auth.getUserByEmail(email);
  } catch (error) {
    if ((error as { code?: unknown }).code === "auth/user-not-found") {
      throw new HttpsError(
        "not-found",
        "No account uses that email yet. Ask them to sign in once, then try again.",
      );
    }
    throw error;
  }
}

type RoleChange = {
  actor: AuditActor;
  platform: AuditPlatform;
  action: string;
  reason?: string;
  user: UserRecord;
  email: string;
  role: AdminRole | null;
  isSample?: boolean;
};

/**
 * Records a role change in `adminUsers/{uid}` with its audit entry in one transaction, then sets
 * the custom claims. Claims live in Firebase Auth, so they cannot join the transaction: if setting
 * them fails, the call fails and can be retried. A retry finds the record already changed, writes
 * no second audit entry, and applies the claims.
 *
 * A role set here replaces any coordinator sports and match assignments (#156): they're cleared in
 * the same transaction, and an account that loses them is signed out unless it became owner.
 */
async function applyRoleChange(
  firestore: Firestore,
  auth: Auth,
  change: RoleChange,
): Promise<SetAdminRoleResult> {
  const { user, role } = change;
  const recordRef = firestore.collection(ADMIN_USERS_COLLECTION).doc(user.uid);

  const pendingRef = firestore.collection(PENDING_COORDINATORS_COLLECTION).doc(pendingId(change.email));
  const { changed, lostAssignments, lostOwner } = await firestore.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(recordRef);
    const organised = await transaction.get(
      firestore.collection("matches").where("organiserUids", "array-contains", user.uid),
    );
    const pending = await transaction.get(pendingRef);
    const current = snapshot.data();
    const currentRole = current?.active === true && isAdminRole(current.role) ? current.role : null;
    if (currentRole === role) return { changed: false, lostAssignments: false, lostOwner: false };

    const sportIds = stringsOf(current?.sportIds);
    const matchIds = organised.docs.map((document) => document.id).sort();
    const before = snapshot.exists
      ? {
          email: current?.email ?? null,
          role: current?.role ?? null,
          active: current?.active === true,
          ...(sportIds.length > 0 ? { sportIds } : {}),
          ...(matchIds.length > 0 ? { matchIds } : {}),
        }
      : null;
    for (const document of organised.docs) {
      transaction.update(document.ref, { organiserUids: FieldValue.arrayRemove(user.uid) });
    }
    if (pending.exists) transaction.delete(pendingRef);
    const after = { email: change.email, role, active: role !== null };
    const now = FieldValue.serverTimestamp();

    transaction.set(
      recordRef,
      role !== null
        ? {
            email: change.email,
            role,
            grantedBy: change.actor.uid,
            grantedAt: now,
            active: true,
            sportIds: FieldValue.delete(),
            baseRole: FieldValue.delete(),
            // A re-grant ends any earlier revoke, so its fields must not survive the merge.
            revokedBy: FieldValue.delete(),
            revokedAt: FieldValue.delete(),
            ...(change.isSample ? { isSample: true } : {}),
          }
        : {
            email: change.email,
            role: null,
            active: false,
            sportIds: FieldValue.delete(),
            baseRole: FieldValue.delete(),
            revokedBy: change.actor.uid,
            revokedAt: now,
          },
      { merge: true },
    );
    writeAuditEntry(transaction, firestore, {
      actor: change.actor,
      platform: change.platform,
      action: change.action,
      target: recordRef.path,
      before,
      after,
      reason: change.reason,
    });
    return {
      changed: true,
      lostAssignments: sportIds.length > 0 || matchIds.length > 0,
      lostOwner: currentRole === "owner",
    };
  });

  const { sportIds: _sports, ...claims } = claimsForRole(user.customClaims, role);
  await auth.setCustomUserClaims(user.uid, changed ? claims : claimsForRole(user.customClaims, role));
  // Losing owner, sports or matches signs the account out; access checks already read the record.
  if ((lostAssignments || lostOwner) && role !== "owner") await auth.revokeRefreshTokens(user.uid);
  return { uid: user.uid, role, changed };
}

/** `setAdminRole({ email, role | null, platform, reason? })`, owner only. */
export async function setAdminRoleHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
  auth: Auth,
): Promise<SetAdminRoleResult> {
  const caller = await requireOwner(request, firestore);
  const input = parseSetAdminRole(request.data);
  const user = await findUserByEmail(auth, input.email);

  if (user.uid === caller.uid && input.role !== "owner") {
    throw new HttpsError(
      "failed-precondition",
      "You can't remove or lower your own owner role. Ask another owner to do it.",
    );
  }

  return applyRoleChange(firestore, auth, {
    actor: caller,
    platform: input.platform,
    action: "setAdminRole",
    reason: input.reason,
    user,
    email: input.email,
    role: input.role,
  });
}

export const BOOTSTRAP_ACTOR: AuditActor = { uid: "bootstrap-owner-script", email: null, role: null };

/**
 * Makes the first owner. Used by `scripts/bootstrap-owner.mjs`; refuses once any active owner
 * exists, so it cannot be used to add or replace owners later.
 */
export async function bootstrapOwner(
  firestore: Firestore,
  auth: Auth,
  options: { email: string; isSample: boolean },
): Promise<SetAdminRoleResult> {
  const email = parseEmail(options.email);
  const existingOwners = await firestore
    .collection(ADMIN_USERS_COLLECTION)
    .where("role", "==", "owner")
    .where("active", "==", true)
    .limit(1)
    .get();
  if (!existingOwners.empty) {
    throw new HttpsError(
      "failed-precondition",
      "An owner already exists. Use setAdminRole from an owner account instead.",
    );
  }

  const user = await findUserByEmail(auth, email);
  return applyRoleChange(firestore, auth, {
    actor: BOOTSTRAP_ACTOR,
    platform: "script",
    action: "bootstrapOwner",
    user,
    email,
    role: "owner",
    isSample: options.isSample,
  });
}

export type AdminUserEntry = {
  uid: string;
  email: string;
  /** `null` once revoked. */
  role: AdminRole | null;
  active: boolean;
  grantedBy: string | null;
  grantedAt: string | null;
  revokedBy: string | null;
  revokedAt: string | null;
};

function isoOrNull(value: unknown): string | null {
  return value instanceof Timestamp ? value.toDate().toISOString() : null;
}

/**
 * `listAdminUsers()`, owner only. Returns every `adminUsers` record, revoked ones included, active
 * first and then by email. The collection holds one record per account ever granted a role, so it
 * stays small enough to return in one response.
 */
export async function listAdminUsersHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<{ users: AdminUserEntry[] }> {
  await requireOwner(request, firestore);
  const snapshot = await firestore.collection(ADMIN_USERS_COLLECTION).get();
  const users = snapshot.docs.map((document): AdminUserEntry => {
    const data = document.data();
    const active = data.active === true && isAdminRole(data.role);
    return {
      uid: document.id,
      email: typeof data.email === "string" ? data.email : "",
      role: active ? (data.role as AdminRole) : null,
      active,
      grantedBy: typeof data.grantedBy === "string" ? data.grantedBy : null,
      grantedAt: isoOrNull(data.grantedAt),
      // Records re-granted before revoke fields were cleared on grant may still hold them.
      revokedBy: !active && typeof data.revokedBy === "string" ? data.revokedBy : null,
      revokedAt: active ? null : isoOrNull(data.revokedAt),
    };
  });
  users.sort((a, b) =>
    a.active !== b.active ? (a.active ? -1 : 1) : a.email.localeCompare(b.email),
  );
  return { users };
}
