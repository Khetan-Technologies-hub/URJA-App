# Ticket: #95 — [Core] Add admin roles and an audit log to the backend

## Summary

The backend now has five URJA Admin roles: `owner`, `organiser`, `scorer`, `desk` and `viewer`. Each is stored as a `role` custom claim. `owner`, `organiser` and `scorer` also get `organizer: true`, so `publishMatchUpdate` accepts them without any change to its code.

A new owner-only callable, `setAdminRole`, grants and revokes roles. It writes `adminUsers/{uid}` and an `adminAuditLog` entry in the same transaction, then sets the claims. `requireRole(...)` is the shared access check for admin callables. Audit entries redact personal data. Owners read the log through a new paged callable, `getAuditLog`.

`functions/scripts/bootstrap-owner.mjs` creates the first owner. It works only against the emulators unless it is given `--production --project <id>`. Firestore rules now explicitly deny clients any access to `adminUsers` and `adminAuditLog`.

Backend only. Nothing was deployed.

## Files changed

### Roles and access
- `functions/src/roles.ts` (new):
  - The role list.
  - `claimsForRole`: works out the new claims and keeps any other claims already on the account.
  - `toAdminRequest`: reads uid, email and role only from the verified ID token.
  - `requireRole(request, ...roles)`: returns `unauthenticated` for a signed-out caller and `permission-denied` for any other role.

### Audit log
- `functions/src/audit.ts` (new):
  - `writeAuditEntry(transaction, …)`: runs inside the caller's transaction and sets `at` with a server timestamp.
  - `redact` / `redactEmail`: emails become `a***@domain`; `phone`, `phoneNumber` and `rollNumber` keep only their last two characters. Works at any depth.
  - `parsePlatform` / `parseReason`.
  - `getAuditLogHandler`: owner only, newest first, `pageSize` 1–100 (default 50), with a `pageToken` cursor for the next page.

### Role changes
- `functions/src/admin.ts` (new):
  - `setAdminRoleHandler`:
    - Owner only. Checks the email, role, platform and reason.
    - An email with no account gets `not-found`.
    - An owner can't remove or lower their own role (`failed-precondition`).
  - `applyRoleChange`: the shared transaction for `adminUsers` and the audit entry, then the claims.
    - Setting the role an account already has writes nothing and returns `changed: false`, but still re-applies the claims. So a call that failed while setting claims can be retried safely.
    - A revoke keeps the record and sets `role: null`, `active: false`, `revokedBy` and `revokedAt`.
  - `bootstrapOwner`: refuses if an active owner already exists.
- `functions/src/index.ts`: exports the `setAdminRole` and `getAuditLog` callables, built from the verified `request.auth`.

### Script
- `functions/scripts/bootstrap-owner.mjs` (new): a thin CLI over `bootstrapOwner`.
  - Refuses to run without `FIRESTORE_EMULATOR_HOST` and `FIREBASE_AUTH_EMULATOR_HOST`.
  - `--production` needs `--project` and refuses if emulator variables are set.
  - Emulator runs mark the record `isSample: true`.

### Rules
- `firestore.rules`: explicit `allow read, write: if false` for `adminUsers/{uid}` and `adminAuditLog/{id}`.

### Tests
- `functions/test/admin.test.ts` (new): 10 tests against the Firestore and Auth emulators, using real emulator ID tokens.
  - Bootstrap, including refusing a second owner.
  - Every non-owner role and signed-out callers are refused, and refused calls write no audit entry.
  - Claims after refresh for grant, change and revoke, with other claims kept.
  - One redacted audit entry per change, and none for a repeat call.
  - Redaction of nested personal fields.
  - Input checks: unknown account, bad role, missing role or platform, bad email, self-demotion, email case and spaces.
  - `publishMatchUpdate` for organiser, scorer and owner; refused for desk.
  - `getAuditLog` access and paging.
  - REST rules checks: read, write, delete, list and create are all denied on both collections.
  - The CLI's refusal paths.

### Docs
- `functions/README.md`: new "Admin roles and audit log" section covering the claims, both callables, both collections, redaction, and how to run the bootstrap script.

## How to test

1. Run the tests (JDK and Node 22 needed for the emulators):
   ```
   npm --prefix functions ci
   npm --prefix functions test
   ```
   Expect 22 passing tests: 10 new, 12 existing.
2. Optional: try the script by hand.
   - Start the emulators with `firebase emulators:start --only auth,firestore --project demo-urja-functions`.
   - Create a user in the Auth emulator.
   - Run `npm --prefix functions run build`.
   - With `FIRESTORE_EMULATOR_HOST=127.0.0.1:8080` and `FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099` set, run `node functions/scripts/bootstrap-owner.mjs <that email>`.
   - Run it a second time: it should refuse with "An owner already exists".

## Acceptance criteria

- [x] **Only an owner can grant or revoke; others get `permission-denied`.** Met: test "only an owner can grant or revoke roles" covers organiser, scorer, desk, viewer and no role. A signed-out caller gets `unauthenticated`.
- [x] **A granted role appears in the ID token claims after refresh (emulator).** Met: test "a role reaches the ID token claims after refresh and a revoke removes it".
- [~] **`publishMatchUpdate` still works for `organizer: true` accounts; a scorer is refused for unassigned matches.**
  - First half met: organiser, scorer and owner can publish, and desk is refused.
  - Second half not done here: the scope-change comment on #95 moves the scorer check to #114, which checks per sport.
- [x] **Every grant and revoke writes one audit entry; PII is redacted.** Met: test "every grant and revoke writes one redacted audit entry" also checks that the target's email never appears in the entries.
- [x] **Rules tests deny client reads and writes to both collections.** Met: test "Firestore rules deny client reads and writes to admin users and the audit log".

Definition of done:
- `npm --prefix functions test` passes locally against the emulators. CI runs on the PR.
- Nothing was deployed.
- uid and role come from Firebase Auth only.
- The bootstrap script refuses to run without the emulator and marks emulator data `isSample: true`.
- The README is updated.

## Deviations / decisions

- **No per-match scorer check.** Removed from scope by the comment on #95 (Manager decision in URJA-App-Admin#20). #114 adds a `sportIds` check. `claimsForRole` keeps claims it doesn't own, so #114 can add `sportIds` without them being wiped on the next role change.
- **`platform` comes from request data.** Nothing verified tells the server which platform a call came from. It is checked against `android | ios | desktop`, and is used only as an audit label, never for access. The bootstrap script records `script`.
- **The account must have signed in once.** Otherwise `setAdminRole` returns `not-found`, because there's no uid to put claims on. Pending grants are only planned for scorers, in #114.
- **Owners can't demote themselves**, to avoid a fest with no owner.
- **Claims are set after the Firestore transaction commits**, because Auth can't join a Firestore transaction. Retrying is safe, as described above.
- **Bootstrap refuses once an active owner exists.** Later owners are granted with `setAdminRole`.
- **`actorEmail` is stored in full**, as spec §5.20 lists it. Only `before`/`after` are redacted.

## Open questions / follow-ups

- **Revoked access lasts until the token expires.** A revoked user keeps their old claims in their current ID token for up to an hour, because callables don't check for revoked tokens. If that's too long, a follow-up could revoke refresh tokens on demotion and have `requireRole` check for revoked tokens.
- **App Check is not enforced** on the new callables. That's spec §11 Q13, still open.
- **Production bootstrap is the Manager's step** after deploy: `node functions/scripts/bootstrap-owner.mjs <email> --production --project <id>`, run with production credentials.
- **The README still has older drift.** Earlier sections describe `savePrediction`, grading and the wallet, which aren't on `main` since the 5 Dec rollback. Left alone as out of scope.
- **No app or iOS code was touched**, so there is no platform testing to do.
