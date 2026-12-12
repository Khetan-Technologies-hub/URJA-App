import { FieldValue, Timestamp, type Firestore } from "firebase-admin/firestore";
import type { Auth } from "firebase-admin/auth";
import { HttpsError } from "firebase-functions/v2/https";
import {
  ADMIN_USERS_COLLECTION,
  PENDING_COORDINATORS_COLLECTION,
  SPORT_ID,
  applyAccountChange,
  applyPendingAssignments,
  coordinatedSports,
  findUser,
  parseEmail,
  pendingId,
  requireOwner,
  stringsOf,
  type AssignmentState,
  requireStaff,
} from "./assignments.js";
import { parsePlatform, parseReason, writeAuditEntry, type AuditPlatform } from "./audit.js";
import { isAdminRole, type AdminRequest, type AdminRole } from "./roles.js";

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

/**
 * `assignSportCoordinator({ sportId, email, assign, platform, reason? })`, owner only (#156).
 * Adds or removes one sport for an email: the first sport grants `coordinator`, the last removes it
 * (down to Match organiser if the account still organises matches). An email that has never signed
 * in gets a pending assignment, applied on first sign-in. Never lowers an owner. Audited.
 */
export async function assignSportCoordinatorHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
  auth: Auth,
): Promise<AssignmentState> {
  const caller = await requireOwner(request, firestore);
  const input = parseAssign(request.data);
  const sport = await firestore.collection("sports").doc(input.sportId).get();
  if (!sport.exists) {
    throw new HttpsError("invalid-argument", `No sport has the ID "${input.sportId}".`, { field: "sportId" });
  }
  const change = (current: string[]) =>
    input.assign ? [...current, input.sportId] : current.filter((id) => id !== input.sportId);
  const audit = { actor: caller, platform: input.platform, action: "assignSportCoordinator", reason: input.reason };

  const user = await findUser(auth, input.email);
  if (user) {
    const { appliedPending: _applied, lostAccess: _lost, ...result } = await applyAccountChange(
      firestore,
      auth,
      user,
      input.email,
      { sports: change },
      audit,
    );
    return result;
  }

  // Never signed in: keep the assignment until they do.
  const ref = firestore.collection(PENDING_COORDINATORS_COLLECTION).doc(pendingId(input.email));
  return firestore.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(ref);
    const current = stringsOf(snapshot.data()?.sportIds).sort();
    const sportIds = [...new Set(change(current))].sort();
    const changed = JSON.stringify(sportIds) !== JSON.stringify(current);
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
        ...audit,
        target: ref.path,
        before: snapshot.exists ? { email: input.email, sportIds: current, pending: true } : null,
        after: sportIds.length === 0 ? null : { email: input.email, sportIds, pending: true },
      });
    }
    return { uid: null, email: input.email, role: null, sportIds, matchIds: [], pending: sportIds.length > 0, changed };
  });
}

export type CoordinatorEntry = {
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
 * `listCoordinators()`, owner only (#156). Every account with at least one sport, and every
 * pending assignment, sorted by email. Coordinators read their own sports with `getMyAdminProfile`.
 */
export async function listCoordinatorsHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<{ coordinators: CoordinatorEntry[] }> {
  await requireOwner(request, firestore);
  const [accounts, pending] = await Promise.all([
    firestore.collection(ADMIN_USERS_COLLECTION).get(),
    firestore.collection(PENDING_COORDINATORS_COLLECTION).get(),
  ]);
  const coordinators: CoordinatorEntry[] = [
    ...accounts.docs
      .map((document) => ({ id: document.id, data: document.data() }))
      .filter(({ data }) => stringsOf(data.sportIds).length > 0)
      .map(({ id, data }) => ({
        uid: id,
        email: typeof data.email === "string" ? data.email : "",
        role: data.active === true && isAdminRole(data.role) ? (data.role as AdminRole) : null,
        sportIds: stringsOf(data.sportIds),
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
        sportIds: stringsOf(data.sportIds),
        assignedBy: typeof data.assignedBy === "string" ? data.assignedBy : null,
        assignedAt: iso(data.assignedAt),
        pending: true,
      };
    }),
  ];
  coordinators.sort((a, b) => a.email.localeCompare(b.email));
  return { coordinators };
}

/** IDs of the matches that list [uid] as an organiser. */
export async function organisedMatchIds(firestore: Firestore, uid: string): Promise<string[]> {
  const snapshot = await firestore.collection("matches").where("organiserUids", "array-contains", uid).get();
  return snapshot.docs.map((document) => document.id).sort();
}

/**
 * `getMyAdminProfile()`, any signed-in account. Applies pending coordinator sports and match
 * invitations, then returns the caller's role, coordinated sports and organised matches as stored.
 * After `applied: true` the app refreshes its token.
 */
export async function getMyAdminProfileHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
  auth: Auth,
): Promise<{ role: AdminRole | null; sportIds: string[]; matchIds: string[]; applied: boolean }> {
  if (!request.auth) throw new HttpsError("unauthenticated", "Sign in to read your admin profile.");
  const user = await auth.getUser(request.auth.uid);
  const applied = await applyPendingAssignments(firestore, auth, user);
  const record = (await firestore.collection(ADMIN_USERS_COLLECTION).doc(user.uid).get()).data();
  const role = record?.active === true && isAdminRole(record.role) ? (record.role as AdminRole) : null;
  return {
    role,
    sportIds: stringsOf(record?.sportIds),
    matchIds: await organisedMatchIds(firestore, user.uid),
    applied: applied !== null,
  };
}

export type ScoringDefinitionEntry = { id: string; name: string; scoring: unknown };

/**
 * `getScoringDefinitions()`, staff who can score (#114, reworked by #156). Returns the sports the
 * caller may score with their scoring definitions: every sport for owners and organisers; a
 * coordinator's sports plus those of the matches they organise; a match organiser's match sports.
 * Sports without scoring are included with `scoring: null`, so the portal can say it isn't set up.
 */
export async function getScoringDefinitionsHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
): Promise<{ sports: ScoringDefinitionEntry[] }> {
  const caller = await requireStaff(request, firestore, "owner", "organiser", "coordinator", "scorer");
  let ids: Set<string> | null = null;
  if (caller.role === "coordinator" || caller.role === "scorer") {
    const [coordinated, organised] = await Promise.all([
      coordinatedSports(firestore, caller),
      firestore.collection("matches").where("organiserUids", "array-contains", caller.uid).get(),
    ]);
    ids = new Set([
      ...(coordinated ?? []),
      ...organised.docs.map((document) => document.get("sportId")).filter((id): id is string => typeof id === "string"),
    ]);
  }
  const snapshot = await firestore.collection("sports").get();
  const sports = snapshot.docs
    .filter((document) => ids === null || ids.has(document.id))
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
