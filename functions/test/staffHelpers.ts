import assert from "node:assert/strict";
import type { Auth } from "firebase-admin/auth";
import type { Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { publishMatchUpdateHandler, toHandlerRequest } from "../src/matches.js";
import { toAdminRequest, type AdminRequest } from "../src/roles.js";

/** Shared emulator helpers for the coordinator and match organiser tests (#156). */
export const projectId = "demo-urja-functions";
export const password = "test-password";

export type SignedIn = { uid: string; claims: Record<string, unknown>; refreshToken: string };

export function staffHelpers(context: { authHost: () => string; auth: () => Auth; firestore: () => Firestore }) {
  async function signIn(email: string): Promise<SignedIn> {
    const response = await fetch(
      `http://${context.authHost()}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key`,
      { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ email, password, returnSecureToken: true }) },
    );
    const body = (await response.json()) as { idToken?: string; localId?: string; refreshToken?: string };
    assert.ok(response.ok && body.idToken && body.localId && body.refreshToken);
    const claims = JSON.parse(Buffer.from(body.idToken.split(".")[1], "base64url").toString("utf8")) as Record<string, unknown>;
    return { uid: body.localId, claims, refreshToken: body.refreshToken };
  }

  /** Exchanges a refresh token for a new ID token's claims, or null when the refresh fails. */
  async function refresh(refreshToken: string): Promise<Record<string, unknown> | null> {
    const response = await fetch(`http://${context.authHost()}/securetoken.googleapis.com/v1/token?key=fake-api-key`, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({ grant_type: "refresh_token", refresh_token: refreshToken }).toString(),
    });
    if (!response.ok) return null;
    const body = (await response.json()) as { id_token: string };
    return JSON.parse(Buffer.from(body.id_token.split(".")[1], "base64url").toString("utf8")) as Record<string, unknown>;
  }

  /**
   * When the account's refresh tokens were last revoked. The Auth emulator records revocations here
   * but still accepts the old refresh token, so tests check this instead of a refused refresh.
   */
  async function revokedAt(email: string): Promise<string | undefined> {
    return (await context.auth().getUserByEmail(email)).tokensValidAfterTime;
  }

  async function requestAs(email: string, data: unknown): Promise<AdminRequest<unknown>> {
    const session = await signIn(email);
    return toAdminRequest(data, { uid: session.uid, token: session.claims });
  }

  /** A `publishMatchUpdate` request built from [session]'s token, as the deployed callable does. */
  function publishWith(session: SignedIn, data: unknown) {
    return publishMatchUpdateHandler(
      toHandlerRequest(data, {
        uid: session.uid,
        organizerClaim: session.claims.organizer,
        roleClaim: session.claims.role,
        sportIdsClaim: session.claims.sportIds,
      }),
      context.firestore(),
    );
  }

  async function publishAs(email: string, data: unknown) {
    return publishWith(await signIn(email), data);
  }

  function match(id: string, sportId: string | null, extra: Record<string, unknown> = {}) {
    return context.firestore().collection("matches").doc(id).set({
      sport: "Cricket", stage: "Final", dayNumber: 1, dayLabel: "Day 1", startTimeLabel: "10:00 AM IST",
      countdownLabel: "", clockOrDetail: "", venueId: "v_x", venueName: "Ground", teamA: "A", teamAShort: "A",
      teamB: "B", teamBShort: "B", scoreA: "0", scoreB: "0", status: "UPCOMING", isStreamed: false, streamChannel: "",
      streamViewers: 0, bonusQuestions: [], ...(sportId ? { sportId } : {}), ...extra,
    });
  }

  async function auditActions(action: string) {
    return (await context.firestore().collection("adminAuditLog").where("action", "==", action).get()).docs.map((document) => document.data());
  }

  async function record(email: string) {
    const uid = (await context.auth().getUserByEmail(email)).uid;
    return (await context.firestore().collection("adminUsers").doc(uid).get()).data();
  }

  async function organisers(matchId: string) {
    return (await context.firestore().collection("matches").doc(matchId).get()).get("organiserUids") as string[] | undefined;
  }

  async function clear(collections: string[]) {
    for (const name of collections) await context.firestore().recursiveDelete(context.firestore().collection(name));
    assert.ok((await fetch(`http://${context.authHost()}/emulator/v1/projects/${projectId}/accounts`, { method: "DELETE" })).ok);
  }

  return { signIn, refresh, revokedAt, requestAs, publishWith, publishAs, match, auditActions, record, organisers, clear };
}

export function rejectsWith(code: string, reason?: string) {
  return (error: unknown) => {
    assert.ok(error instanceof HttpsError, `expected HttpsError, got ${String(error)}`);
    assert.equal(error.code, code, error.message);
    if (reason) assert.equal((error.details as { reason?: string } | undefined)?.reason, reason, error.message);
    return true;
  };
}

export function sport(id: string, extra: Record<string, unknown> = {}) {
  return { id, platform: "desktop", name: id, category: "MODERN", eraLink: "UDAAN", iconKey: id, ...extra };
}

/** Revocation has one-second resolution, so wait past it before a change that might revoke. */
export const nextSecond = () => new Promise((resolve) => setTimeout(resolve, 1100));
