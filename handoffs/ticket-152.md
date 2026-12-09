# Ticket: #152 — [Core] List admin users for the URJA Admin roles screen

## Summary

A new callable, `listAdminUsers()`, lets an owner read the `adminUsers` collection, which clients can't read directly. It returns every record, revoked ones included: active accounts first, then by email.

Each user has `uid`, `email`, `role` (`null` once revoked), `active`, `grantedBy`, `grantedAt`, `revokedBy` and `revokedAt`. Timestamps are ISO-8601 strings or `null`.

Granting a role to a previously revoked account now clears its old `revokedBy` and `revokedAt`. Before, the grant merged into the record and kept them, so an active account looked revoked.

URJA Admin's roles screen (Khetan-Technologies-hub/URJA-App-Admin#18) needs this to list admins.

Backend only. Nothing was deployed.

## Files changed

- `functions/src/admin.ts`:
  - `listAdminUsersHandler` and the `AdminUserEntry` type, checked with `requireRole(request, "owner")`.
  - `applyRoleChange`: a grant now deletes `revokedBy` and `revokedAt` in the same transaction as the role change.
  - `listAdminUsers` returns revoke fields only for inactive accounts, so records written before this fix also read correctly.
- `functions/src/index.ts`: exports the `listAdminUsers` `onCall`, wired through `toAdminRequest`. The uid and role come only from the ID token.
- `functions/test/admin.test.ts`: two emulator tests:
  - "listAdminUsers is owner only and lists active then revoked accounts": a scorer is refused, a signed-out caller is refused, plus ordering, roles and the grant and revoke fields.
  - "listAdminUsers shows no revoke fields for an account granted again after a revoke": desk, then revoke, then scorer. The stored record has no revoke fields, and the list shows `scorer`, active, with `null` revoke fields.
- `functions/README.md`: documents `listAdminUsers` next to `setAdminRole` and `getAuditLog`.

## How to test

1. `git checkout admin-18-list-admin-users`
2. `npm --prefix functions test`. Expected: 59 tests, 59 pass. It starts the Firestore and Auth emulators on ports 8080 and 9099.
   - If 9099 is busy (for example with another Auth emulator), run the tests with a copy of `firebase.json` that uses other ports. Pass it with `firebase emulators:exec --config <copy> …`.
   - If `functions/lib/` holds files from another branch, delete it first so `npm run build` starts clean.

## Acceptance criteria

- [x] **Only an owner can list admin users; other roles get `permission-denied`, signed-out callers `unauthenticated`.** Met: `requireRole(request, "owner")` in `listAdminUsersHandler`. The first test checks a scorer and a signed-out call.
- [x] **The list includes revoked accounts, active first, then by email.** Met: the sort in `listAdminUsersHandler`. The first test expects scorer `other@`, then owner `owner@`, then revoked `member@`.
- [x] **An account revoked and then granted again shows as active with `revokedBy` and `revokedAt` set to `null`.** Met: the delete in `applyRoleChange`, and the `active` check in `listAdminUsersHandler`. The second test covers it.

Definition of done:
- `npm --prefix functions test` passes locally: 59/59 against the emulators only. CI runs on the PR.
- The callable takes the uid and role from Firebase Auth only.
- The README documents the contract.

## Deviations / decisions

- **This work started as a gap in #95** (it was on the PR as "fills a gap in #95") and got its own ticket, #152, at review.
- **No paging.** `adminUsers` holds one record per account ever granted a role, which stays small. Add paging if that changes.
- **A revoked account's last role isn't returned.** A revoke stores `role: null`, so the record doesn't keep the old role. The audit log (`getAuditLog`) has the history.
- **No audit entry for listing.** The audit log records changes only; this callable writes nothing.

## Open questions / follow-ups

- **`isSample` isn't returned.** `bootstrapOwner` marks the first owner `isSample: true` on the emulator. Should the Admin screen label sample accounts? If so, add `isSample` to `AdminUserEntry`.
- **A revoked owner keeps access until their ID token refreshes** (up to about an hour). This is how every admin callable behaves, because roles are read from token claims. Admin#18 already says role changes take effect after a token refresh.
