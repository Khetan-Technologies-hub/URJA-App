# Ticket: #85 — [VIJAY] Verify venue check-ins and stay time on the server

## Summary

Venue check-in is now decided on the server, using GPS only. Three new callables, `getVenueCheckIn`, `startVenueCheckIn` and `claimVenueCheckIn`, run a two-step check-in with a per-sport minimum stay:
- **Start** inside the venue radius while the match is LIVE. The server records its own start time.
- **Claim** with a second fix inside the radius, once `minStayMinutes` has passed and within 6 hours of the start.

The server validates every fix (mock, accuracy, staleness, range), computes the haversine distance itself, and allows at most 5 verified check-ins per IST calendar day. A claim sets the record to VERIFIED and writes one +150 `ATTENDANCE` ledger entry in a single transaction, so it can never pay twice.

Supporting changes:
- Matches gain an optional `sportId`, which links them to `checkInSites/{sportId}`. It is validated but never returned by `getMatches`.
- Firestore rules close `checkInSites` and make `checkIns` owner-read-only.
- An emulator-only seed script writes sample settings.

Nothing was deployed.

## Files changed

### Backend (`functions/src/`)
- `checkins.ts` (new):
  - The three handlers, each with an injectable clock (`now`) so tests control time.
  - Fix validation (`parseFix`), `distanceMeters` (haversine) and `istDayStartMillis`.
  - Site and record readers. A missing or invalid site counts as not configured.
  - Server constants that mirror `PointsConfig`: 150 points, 5 per day, a 6 h window, 100 m accuracy, a 2 min fix age.
  - Errors are `HttpsError`s carrying `details.reason`.
- `index.ts`: exports the three `onCall` functions. The uid comes only from `request.auth`.
- `matches.ts`: optional `sportId` on `MatchRecord` and `isValidSportId`, which allows lowercase letters, digits and `_`, 1–64 characters. `readMatch` rejects an invalid `sportId` with `data-loss` and doesn't include it in the output.

### Rules
- `firestore.rules`:
  - `checkIns/{uid}/matches/{matchId}`: owner read, no client writes.
  - `checkInSites/{sportId}`: no client access.
  - The `pointLedgers` rule is unchanged.

### Scripts
- `functions/scripts/seed-checkin-sample.mjs` (new):
  - Writes sample `checkInSites` for 7 sports, each with a `note` saying "SAMPLE…".
  - Sets `sportId` on the `sample_*` fixtures and on any of the app's demo match IDs that exist.
  - Refuses to run without `FIRESTORE_EMULATOR_HOST`.
- `functions/package.json`: adds a `seed:checkins` script.

### Tests
- `functions/test/checkins.test.ts` (new, 17 tests):
  - Auth, and that a uid in the body is ignored.
  - Every `NOT_OPEN` case, including 8 invalid-settings variants and missing fields.
  - Start and repeat start, start outside the radius, and start preconditions.
  - All fix rejections on both start and claim.
  - Claim timing, a verified claim with its ledger entry, double and concurrent claims, and a claim outside the radius.
  - A claim after COMPLETED, a zero-minute stay, and the IST daily limit across midnight.
  - `getMatches` hides `sportId`, plus rules tests.
  - The seed script's refusal without the emulator and its happy path.

### Docs
- `functions/README.md`:
  - New "Venue check-in (#85)" section: data contract, callables, stay rules, reason-code table and the seed script.
  - `sportId` noted in "Match document".
  - Removed the stale sections for the code dropped in the 5 Dec rollback: `savePrediction`/`getMyPredictions`, prediction records, "Prediction grading and points", and "Rewards and wallet" (the old photo `submitVenueCheckIn`/`venueGeofences`).

## How to test

1. `npm ci --prefix functions`
2. `npm --prefix functions test`. This builds the functions and runs all tests against the Firestore and Auth emulators. Expect **45 pass, 0 fail** (17 of them in `checkins.test.js`).
   - If port 9099 is already in use (for example by another project's Auth emulator), copy `firebase.json` to a temporary config with a different Auth port. From `functions/`, run `npm run build` and then:
     `npx firebase emulators:exec --config ../<temp>.json --project demo-urja-functions --only firestore,auth "node --test --test-concurrency=1 lib/test/*.test.js"`
3. Optional manual check:
   - Start the emulators.
   - Run `npm --prefix functions run seed:matches`, then `npm --prefix functions run seed:checkins`.
   - Confirm that `sample_cricket_live` now has `sportId: "cricket"` and that `checkInSites/cricket` exists with a SAMPLE `note`.
4. Run `node functions/scripts/seed-checkin-sample.mjs` without `FIRESTORE_EMULATOR_HOST`. It should exit 1 with "FIRESTORE_EMULATOR_HOST is not set".

## Acceptance criteria

- [x] Unauthenticated calls to all three callables return `unauthenticated`, and a uid in the request body is ignored.
- [x] `getVenueCheckIn` returns `NOT_OPEN` for an unknown match, an UPCOMING or COMPLETED match without a record, no `sportId`, no settings, and invalid settings.
- [x] Start inside the radius creates PENDING with the correct `claimableAt`, and a repeat start returns the same record with the timer unchanged.
- [x] Start outside the radius returns `OUTSIDE_RADIUS` with distance and radius, and writes nothing.
- [x] `INACCURATE_FIX`, `STALE_FIX` (past and future), `MOCK_LOCATION` and `INVALID_FIX` are covered on both start and claim.
- [x] `TOO_EARLY` before `claimableAt`, `WINDOW_EXPIRED` after 6 h, and `NO_START` without a start.
- [x] A claim after the stay sets VERIFIED and writes one +150 `checkin_{matchId}` entry atomically. A second claim returns `ALREADY_VERIFIED` and there is still one entry. Concurrent claims are also tested.
- [x] A claim outside the radius returns `OUTSIDE_RADIUS` and the record stays PENDING.
- [x] A claim succeeds after the match turns COMPLETED, within 6 h.
- [x] The 6th claim on the same IST day returns `DAILY_LIMIT`, and the same record verifies after IST midnight. The clock is injected, so nothing waits on real time.
- [x] `minStayMinutes = 0` allows an immediate claim.
- [x] Rules tests: `checkInSites` can't be read or written, `checkIns` and `pointLedgers` can't be written, and a user can read only their own `checkIns` and ledger.
- [x] The seed script refuses to run without the emulator.
- [~] `npm --prefix functions test` passes locally (45/45, with a temporary Auth port, see How to test). **CI `build-and-test` not yet run**, because no PR exists yet. Nothing was deployed.

## Deviations / decisions

- **Gate 1 assumptions confirmed by the PO at kickoff:** a 6 h claim window from start, a claim outside the radius leaves the check-in open, and a `minStayMinutes` change applies to new starts only.
- **Seed targets:** the ticket says to tag the app's demo-ID matches. #93 has since moved signed-in athletes to server fixtures, so the script tags the `sample_*` fixtures from `seed:matches` and also any demo IDs that exist (agreed at kickoff).
- **README cleanup was wider than the ticket's wording.** It also removed "Rewards and wallet" and the prediction callable bullets, because none of that code exists after the rollback (agreed at kickoff).
- **Coordinates and radius are read at claim time.** Only `minStayMinutes` is copied at start, as the ticket specifies. If a sport's settings become invalid between start and claim, the claim returns `NOT_OPEN`.
- **The daily limit counts by `verifiedAt` range only.** Only VERIFIED records carry `verifiedAt`, so the query needs no composite index.
- **Status codes:** `DAILY_LIMIT` uses `resource-exhausted`, fix errors use `invalid-argument`, and the rest use `failed-precondition`. A malformed `matchId` is `invalid-argument` with no reason code. All of this is documented in the README.
- `startVenueCheckIn` on an existing PENDING record returns it unchanged, with state `EXPIRED` if the window has passed. A new check-in can't be started for that match.

## Open questions / follow-ups

- **Deploy:** the Manager deploys the functions and `firestore.rules` after merge.
- **#86 (app side)** can now be built against this contract.
- **Before production:** real `checkInSites` must come from the organiser dashboard (not built), and real matches need `sportId` set by organiser tooling. Until then every real match reports `NOT_OPEN`.
- **Concurrency test speed:** the concurrent-claims test takes a few seconds on the emulator because of lock contention. Watch for flakiness in CI.
