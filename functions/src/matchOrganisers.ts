import { FieldValue, type DocumentReference, type DocumentSnapshot, type Firestore, type Transaction } from "firebase-admin/firestore";
import type { Auth } from "firebase-admin/auth";
import { HttpsError } from "firebase-functions/v2/https";
import {
  ADMIN_USERS_COLLECTION,
  MATCH_ID,
  applyAccountChange,
  coordinatedSports,
  findUser,
  parseEmail,
  requireCoordinated,
  requireStaff,
  stringsOf,
  type AssignmentState,
} from "./assignments.js";
import { parsePlatform, parseReason, writeAuditEntry } from "./audit.js";
import { isAdminRole, type AdminAuth, type AdminRequest, type AdminRole } from "./roles.js";

function parseMatchId(value: unknown): string {
  if (typeof value !== "string" || !MATCH_ID.test(value)) {
    throw new HttpsError("invalid-argument", "Provide a valid match ID.", { field: "matchId" });
  }
  return value;
}

/**
 * Reads the match in [transaction] (or directly) and refuses a caller who is neither the owner nor
 * a coordinator of the match's sport. A match with no sport can only be managed by the owner.
 */
async function requireManages(
  firestore: Firestore,
  caller: AdminAuth,
  ref: DocumentReference,
  transaction?: Transaction,
): Promise<DocumentSnapshot> {
  const snapshot = transaction ? await transaction.get(ref) : await ref.get();
  if (!snapshot.exists) throw new HttpsError("not-found", "Match not found.", { field: "matchId" });
  requireCoordinated(await coordinatedSports(firestore, caller, transaction), snapshot.get("sportId"));
  return snapshot;
}

/**
 * `assignMatchOrganiser({ matchId, email, assign, platform, reason? })`, the owner or a coordinator
 * of the match's sport (#156). Adds or removes a Match organiser on one match. The first match
 * grants the `scorer` role (shown "Match organiser") unless the account already has a higher one;
 * removal from the last match removes it. An email that has never signed in waits in
 * `pendingOrganiserEmails` until first sign-in. Audited.
 */
export async function assignMatchOrganiserHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
  auth: Auth,
): Promise<AssignmentState> {
  const caller = await requireStaff(request, firestore, "owner", "coordinator");
  const data = typeof request.data === "object" && request.data !== null && !Array.isArray(request.data)
    ? (request.data as Record<string, unknown>)
    : null;
  if (!data) throw new HttpsError("invalid-argument", "Provide a match, an email and whether to assign.");
  const matchId = parseMatchId(data.matchId);
  const email = parseEmail(data.email);
  if (typeof data.assign !== "boolean") {
    throw new HttpsError("invalid-argument", "assign must be true or false.", { field: "assign" });
  }
  const assign = data.assign;
  const platform = parsePlatform(data.platform);
  const reason = parseReason(data.reason);
  const ref = firestore.collection("matches").doc(matchId);
  const audit = { actor: caller, platform, action: "assignMatchOrganiser", reason, target: ref.path };

  const user = await findUser(auth, email);
  if (user) {
    const { appliedPending: _applied, lostAccess: _lost, ...result } = await applyAccountChange(
      firestore,
      auth,
      user,
      email,
      { match: { ref, assign } },
      audit,
      async (transaction) => {
        await requireManages(firestore, caller, ref, transaction);
      },
    );
    return result;
  }

  // Never signed in: the invitation waits on the match until they do.
  return firestore.runTransaction(async (transaction) => {
    const snapshot = await requireManages(firestore, caller, ref, transaction);
    const current = stringsOf(snapshot.get("pendingOrganiserEmails"));
    const changed = current.includes(email) !== assign;
    if (changed) {
      transaction.update(ref, {
        pendingOrganiserEmails: assign ? FieldValue.arrayUnion(email) : FieldValue.arrayRemove(email),
      });
      writeAuditEntry(transaction, firestore, {
        ...audit,
        before: current.includes(email) ? { email, matchId, pending: true } : null,
        after: assign ? { email, matchId, pending: true } : null,
      });
    }
    return { uid: null, email, role: null, sportIds: [], matchIds: assign ? [matchId] : [], pending: assign, changed };
  });
}

export type MatchOrganiserEntry = { uid: string | null; email: string; role: AdminRole | null; pending: boolean };

/**
 * `listMatchOrganisers({ matchId })`, the owner or a coordinator of the match's sport (#156).
 * The match's organisers and pending invitations, sorted by email.
 */
export async function listMatchOrganisersHandler(
  request: AdminRequest<unknown>,
  firestore: Firestore,
  auth: Auth,
): Promise<{ matchId: string; organisers: MatchOrganiserEntry[] }> {
  const caller = await requireStaff(request, firestore, "owner", "coordinator");
  const data = typeof request.data === "object" && request.data !== null ? (request.data as Record<string, unknown>) : {};
  const matchId = parseMatchId(data.matchId);
  const snapshot = await requireManages(firestore, caller, firestore.collection("matches").doc(matchId));
  const uids = stringsOf(snapshot.get("organiserUids"));
  const [users, records] = await Promise.all([
    uids.length > 0 ? auth.getUsers(uids.map((uid) => ({ uid }))) : Promise.resolve({ users: [] }),
    Promise.all(uids.map((uid) => firestore.collection(ADMIN_USERS_COLLECTION).doc(uid).get())),
  ]);
  const emails = new Map(users.users.map((user) => [user.uid, user.email?.toLowerCase() ?? ""]));
  const organisers: MatchOrganiserEntry[] = [
    ...uids.map((uid, index) => {
      const record = records[index].data();
      return {
        uid,
        email: emails.get(uid) ?? (typeof record?.email === "string" ? record.email : ""),
        role: record?.active === true && isAdminRole(record.role) ? (record.role as AdminRole) : null,
        pending: false,
      };
    }),
    ...stringsOf(snapshot.get("pendingOrganiserEmails")).map((email) => ({ uid: null, email, role: null, pending: true })),
  ];
  organisers.sort((a, b) => a.email.localeCompare(b.email));
  return { matchId, organisers };
}
