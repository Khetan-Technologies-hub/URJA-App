# Ticket: #96 — [Core] Store the fest catalogue on the server with admin callables

## Summary

The fest catalogue now lives in five Firestore collections: `sports`, `events`, `colleges`, `teams` and `venues`. Each document carries the common fields `isSample`, `published`, `sortOrder`, `createdAt`, `updatedAt` and `updatedBy`.

Six new callables are open to owners and organisers only: `upsertSport`, `upsertEvent`, `upsertCollege`, `upsertTeam`, `upsertVenue` and `listCatalog`. `listCatalog` includes drafts.

Each upsert works like this:
- A new `id` creates the document; an existing one is edited with only the fields sent.
- Every field is validated against spec §5.6–5.8. A bad field is refused with a message naming it, also returned in `details.field`.
- The write and its `adminAuditLog` entry commit in one transaction.

The server sets `slotsTaken`, `venueName`, `coordinatesLabel` and the timestamps. A caller who sends any of them is refused.

Firestore rules let signed-in users read only published catalogue documents; clients can't write any of them. An emulator-only seed script loads the app's demo catalogue as sample data.

Backend only. Nothing was deployed.

## Files changed

### Catalogue callables
- `functions/src/catalog.ts` (new):
  - Field parsers, and the field spec for each entity.
  - One generic upsert, run as a transaction: parse, merge, validate, check links, write, audit.
  - The five upsert handlers and `listCatalog`.
- `functions/src/index.ts`: exports the six `onCall` functions, each wired through `toAdminRequest`. The uid and role come only from the ID token.

### Rules
- `firestore.rules`: the five collections allow reads when `request.auth != null && resource.data.published == true`. All client writes are denied.

### Seed
- `functions/scripts/seed-catalog-sample.mjs` (new): writes 11 sports, 9 events, 10 colleges, 12 teams and 6 venues from `DemoUrjaRepository`. Every document is `isSample: true` and `published: true`. It exits with an error without `FIRESTORE_EMULATOR_HOST`.
- `functions/package.json`: adds the `seed:catalog` script.

### Tests
- `functions/test/catalog.test.ts` (new): 12 emulator tests covering:
  - create, edit and unpublish
  - audit entries
  - 34 invalid-field cases
  - server-owned fields
  - link checks
  - unique college names
  - venue renames reaching events
  - role refusals
  - `listCatalog`
  - rules over REST
  - the seed script

### Docs
- `functions/README.md`: new "Fest catalogue (#96)" section covering:
  - the callables, the error shape and the field table
  - the rules and the seed

## How to test

1. `git checkout ticket-96-catalogue`
2. `npm --prefix functions test`. Expected: 57 tests, 57 pass. It starts the Firestore and Auth emulators on ports 8080 and 9099.
   - If 9099 is busy (for example with another Auth emulator), run the tests with a copy of `firebase.json` that uses other ports. Pass it with `firebase emulators:exec --config <copy> …`.
   - If `lib/` holds files from another branch, delete it first so `npm run build` starts clean.
3. Optional manual check of the seed:
   1. Start the emulators: `firebase emulators:start --project demo-urja-functions --only firestore,auth`.
   2. Run `FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 npm --prefix functions run seed:catalog`.
   3. Expected output: "wrote 48 SAMPLE documents".
   4. Run it again without `FIRESTORE_EMULATOR_HOST`. Expected: it exits with an error.

## Acceptance criteria

- [x] **Each entity can be created, edited and unpublished through its callable; invalid input is rejected with a field-specific message.** Met. The tests "an organiser creates each entity…", "edits merge the sent fields, unpublish works…" and "invalid input is rejected with a field-specific message…" check the code, `details.field` and that the message names the field.
- [x] **Non-organisers are refused; every write is audited.** Met:
  - Scorer, desk, viewer and no-role accounts get `permission-denied` on all six callables. Signed-out callers get `unauthenticated`.
  - Each changing write creates exactly one audit entry. Refused and no-op writes create none.
  - Tests: "only owners and organisers…" and "every write is audited…".
- [x] **Rules tests: signed-in users read only `published == true`; client writes denied.** Met, checked over the emulator REST API:
  - Published GET returns 200. Draft GET and signed-out GET return 403.
  - A `published == true` query returns only published documents. An unfiltered list returns 403.
  - PATCH and DELETE return 403.

Definition of done:
- `npm --prefix functions test` passes locally: 57/57 after rebasing onto `main` with #85, against the emulators only. CI is not yet run; it will run on the PR.
- Callables take the uid and role from Firebase Auth only.
- The seed refuses to run without `FIRESTORE_EMULATOR_HOST` and marks its data `isSample: true`.
- The README documents the contract.

## Deviations / decisions

- **Read rules follow the ticket, not spec §8.** Spec §8 lets signed-in users read `colleges`, `sports` and `teams` with no `published` check. The ticket's acceptance criterion requires `published == true` for all five, so the Users app (#105) must filter on `published == true`.
- **Edits are partial.** An edit sends only the fields that change, and the merged document is validated, so unpublishing is `{ id, platform, published: false }`. A create needs every required field.
- **Callables need `platform`; `reason` is optional.** This follows `setAdminRole`, so audit entries record where the change came from.
- **`listCatalog` is owner and organiser only**, matching the ticket's "`organiser`+".
- **No-op edits write nothing.** An edit that changes nothing returns `changed: false`, with no write and no audit entry.
- **Unknown fields are refused** with `invalid-argument`, so a typo can't store stray data.
- **Validation choices the spec left open** (tell me if any should change):
  - `eligibility.gender` is `MEN` | `WOMEN` | `MIXED`.
  - `maxSlots` ≤ 10000, `capacity` ≤ 1000000, `sortOrder` within ±100000.
  - `prizePool` and `scheduleLabel` ≤ 60 characters.
  - `addressText` 3–200 characters, and required on create.
  - URLs must be https.
  - Jersey numbers 0–999.
  - Sport `name` 2–60 characters, since the spec gives no range.
- **College names are unique ignoring case.** Each college write reads the whole `colleges` collection to check this. That's fine at the expected tens of colleges.
- **Renaming a venue updates `venueName` on its events** in the same transaction. The audit entry records only the venue change.
- **`slotsTaken`:** new events start at 0, and `maxSlots` can't drop below it. The seed keeps the demo counts as sample values. Real counts come with registrations (#110).
- **The seed reuses demo IDs** (`ev_kabaddi`, `v_cricket`) because it converts the demo catalogue. Sport IDs match the #85 check-in seed (`kho_kho` and so on). The demo football matches have no event, so the seed makes no football teams. Colleges get new `col_…` IDs, since the demo had none.

## Open questions / follow-ups

- **Confirm the validation choices** listed under Deviations, especially the `gender` values.
- **Registration deadlines** (`registrationOpensAt` and `registrationClosesAt`) are stored and validated but not enforced. Enforcement belongs to #110.
- **Unpublishing a sport, venue or college doesn't affect published events or teams that link to it.** Should URJA Admin warn about this, or should the server refuse?
- **`listCatalog` has no paging.** It returns whole collections, which is fine at the expected sizes; add paging if the catalogue grows.
