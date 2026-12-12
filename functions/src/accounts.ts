import type { Auth } from "firebase-admin/auth";
import { FieldValue, type Firestore } from "firebase-admin/firestore";
import { logger } from "firebase-functions";
import { HttpsError } from "firebase-functions/v2/https";
import { rebuildLeaderboards } from "./points.js";

const REAUTH_WINDOW_SECONDS = 5 * 60;
const CLOCK_SKEW_SECONDS = 60;

/** Top-level documents (with every subcollection) keyed by the athlete's uid. */
const UID_KEYED_COLLECTIONS = [
  "users", // notificationDevices, state/main
  "userStates",
  "predictions", // matches
  "pointLedgers", // transactions
  "pointsAccounts",
  "checkIns", // matches
  "announcementInbox", // items
  "adminUsers",
] as const;

async function ignoreMissingUser(call: () => Promise<unknown>) {
  try {
    await call();
  } catch (error) {
    if ((error as { code?: string }).code !== "auth/user-not-found") throw error;
  }
}

export interface DeleteAccountRequest {
  data: unknown;
  auth: { uid: string; token?: { auth_time?: number } } | null;
}

/**
 * App Store 5.1.1(v) account deletion. The uid comes from Firebase Auth only; the input is ignored.
 * Needs a sign-in within 5 minutes and refuses the owner. Firestore goes first and Auth last, so a
 * failed call can be retried; a replay after a partial run finishes the job.
 * Kept on purpose: adminAuditLog (staff trail), matches, content, config, notification delivery logs.
 */
export async function deleteAccountHandler(
  request: DeleteAccountRequest,
  firestore: Firestore,
  auth: Auth,
): Promise<{ deleted: boolean; allowed?: true }> {
  if (!request.auth) throw new HttpsError("unauthenticated", "Sign in to delete your account.");
  const { uid } = request.auth;

  // Dry run lets the app learn "owner can't delete" before it re-authenticates or revokes Apple.
  const dryRun = (request.data as { dryRun?: unknown } | null)?.dryRun === true;
  const age = Date.now() / 1000 - Number(request.auth.token?.auth_time);
  if (!dryRun && (!Number.isFinite(age) || age > REAUTH_WINDOW_SECONDS || age < -CLOCK_SKEW_SECONDS)) {
    throw new HttpsError("failed-precondition", "Sign in again to delete your account.", { reason: "REAUTH_REQUIRED" });
  }

  try {
    const admin = await firestore.collection("adminUsers").doc(uid).get();
    if (admin.get("role") === "owner" && admin.get("active") === true) {
      throw new HttpsError("failed-precondition", "The owner account can't be deleted. Hand over ownership first.", {
        reason: "OWNER_CANNOT_DELETE",
      });
    }

    if (dryRun) return { deleted: false, allowed: true };

    // Stop new ID tokens being minted mid-deletion.
    await ignoreMissingUser(() => auth.revokeRefreshTokens(uid));

    const organised = await firestore.collection("matches").where("organiserUids", "array-contains", uid).get();
    for (const document of organised.docs) {
      await document.ref.update({ organiserUids: FieldValue.arrayRemove(uid) });
    }
    for (const collection of UID_KEYED_COLLECTIONS) {
      await firestore.recursiveDelete(firestore.collection(collection).doc(uid));
    }

    try {
      await rebuildLeaderboards(firestore);
    } catch (error) {
      logger.warn("Leaderboard rebuild after account deletion failed; the hourly rebuild will catch up.", { error });
    }

    await ignoreMissingUser(() => auth.deleteUser(uid));
    return { deleted: true };
  } catch (error) {
    if (error instanceof HttpsError) throw error;
    logger.error("Account deletion failed.", { uid, error });
    throw new HttpsError("internal", "We couldn't delete your account. Please try again.");
  }
}
