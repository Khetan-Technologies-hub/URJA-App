import { HttpsError } from "firebase-functions/v2/https";

export const ADMIN_ROLES = ["owner", "organiser", "scorer", "desk", "viewer"] as const;

export type AdminRole = (typeof ADMIN_ROLES)[number];

/** Roles that also carry the legacy `organizer: true` claim used by `publishMatchUpdate`. */
const ORGANIZER_ROLES: ReadonlySet<AdminRole> = new Set(["owner", "organiser", "scorer"]);

export type AdminAuth = {
  uid: string;
  email: string | null;
  role: AdminRole | null;
};

export type AdminRequest<T> = {
  data: T;
  auth: AdminAuth | null;
};

export function isAdminRole(value: unknown): value is AdminRole {
  return typeof value === "string" && (ADMIN_ROLES as readonly string[]).includes(value);
}

export function grantsOrganizer(role: AdminRole | null): boolean {
  return role !== null && ORGANIZER_ROLES.has(role);
}

/**
 * Returns the custom claims for an account after a role change. Claims this ticket does not own
 * are kept, so later tickets can add their own (for example assigned sports).
 */
export function claimsForRole(
  existing: Record<string, unknown> | undefined,
  role: AdminRole | null,
): Record<string, unknown> {
  const { role: _role, organizer: _organizer, ...kept } = existing ?? {};
  if (role === null) return kept;
  return grantsOrganizer(role) ? { ...kept, role, organizer: true } : { ...kept, role };
}

/**
 * Builds a handler request from the verified callable context. The uid, email and role come only
 * from the Firebase Auth ID token, never from request data.
 */
export function toAdminRequest<T>(
  data: T,
  auth: { uid: string; token: { email?: unknown; role?: unknown } } | undefined | null,
): AdminRequest<T> {
  return {
    data,
    auth: auth
      ? {
          uid: auth.uid,
          email: typeof auth.token.email === "string" ? auth.token.email : null,
          role: isAdminRole(auth.token.role) ? auth.token.role : null,
        }
      : null,
  };
}

/** Shared access check for every admin callable. */
export function requireRole(
  request: AdminRequest<unknown>,
  ...allowed: AdminRole[]
): AdminAuth {
  const auth = request.auth;
  if (!auth) {
    throw new HttpsError("unauthenticated", "Sign in to use admin tools.");
  }
  if (auth.role === null || !allowed.includes(auth.role)) {
    throw new HttpsError("permission-denied", "Your account does not have access to this action.");
  }
  return auth;
}
