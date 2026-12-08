# URJA Firebase Functions

This package is the trusted backend for match state. Callable functions require Firebase
Authentication; organizer mutations additionally require the verified `organizer: true` custom
claim. User IDs and roles are taken from the verified callable context, not request data.

## Match document

Documents live in `matches/{matchId}`. The `id` exposed to clients is the Firestore document ID.
Each fixture contains `sport`, `stage`, `dayNumber`, `dayLabel`, `startTimeLabel`, `countdownLabel`,
`clockOrDetail`, `venueId`, `venueName`, `teamA`, `teamAShort`, `teamB`, `teamBShort`, `scoreA`,
`scoreB`, `status`, `isStreamed`, `streamChannel`, `streamViewers`, and `bonusQuestions`; optional
`lockedAtLabel` and `officialWinner` match the shared `FestMatch` model. Optional `kickoffAt` (a
Firestore Timestamp, or epoch milliseconds) is the kickoff time: the reminder job queries it, and
`getMatches` returns it as epoch milliseconds so the app can compute countdowns (#93). Status is `UPCOMING`,
`LIVE`, or `COMPLETED`. Result fields are returned only after the match is `COMPLETED`.

Each `bonusQuestions` item contains `id`, `kind` (`WINNING_MARGIN` or `TOP_PERFORMER`), `prompt`,
integer `pointsReward`, and string-array `options`; `officialAnswer` is optional and is returned
only after completion. A completed match also stores `officialWinner`, `officialBonusAnswers`
(question ID to selected option), `resultPostedAt`, and `updatedAt`.

## Sample fixtures (emulator only)

`npm run seed:matches` (with `FIRESTORE_EMULATOR_HOST` set) writes five sample fixtures, IDs
`sample_*` and stages marked "(Sample)", with kickoff times relative to now: one LIVE, three
upcoming across three days, one completed. It refuses to run without the emulator and replaces
only `sample_*` documents.

## Callables

- `getMatches` returns fixtures and published results ordered by match document ID.
- `publishMatchUpdate` accepts `{ matchId, status: "LIVE" }` to start an upcoming match,
  `{ matchId, status: "LIVE", scoreA, scoreB }` to update the scores of a live match, or a
  completed-result payload with scores, winner, and one official answer per bonus question. Score
  updates require both non-empty scores (up to 32 characters). Allowed transitions are
  `UPCOMING -> LIVE -> COMPLETED`; completed results are immutable.
- `LIVE` updates also accept optional `clockOrDetail` (live clock or situation text such as
  `"16.4 Ov"` or `"2nd Half 35:10"`, trimmed, at most 80 characters; `""` clears it) and optional
  `notify` (boolean, default `false`). Starting a match may set the clock. A live match accepts new
  scores, new clock text, or both, so a clock-only update leaves the scores unchanged. A `LIVE`
  update with neither is rejected. `notify` is ignored when starting a match, because the start
  push is always sent.
- With `notify: true` on a live match, the callable writes a fresh server timestamp to
  `matches/{matchId}.liveNotifyRequestedAt`. That marker is how `deliverMatchNotifications` knows
  the scorer asked for a push; see "Live-update push throttling".
- Every successful match publication atomically updates the authoritative `matches/{matchId}`
  document and its sanitized `liveMatchFeed/{matchId}` projection. The projection contains only
  `matchId`, `status`, `scoreA`, `scoreB`, `clockOrDetail`, and the server-generated `updatedAt`
  timestamp.
  Authenticated clients may read this projection; client writes and direct access to authoritative
  match documents are denied by Firestore rules.
- `savePrediction` accepts `{ matchId, pickedWinner, bonusAnswers }`. It derives the athlete ID from
  Firebase Auth, checks the current match and answer options, rejects any match not `UPCOMING`, and
  creates or revises the athlete's single record for that match.
- `getMyPredictions` returns only the authenticated athlete's prediction records.

Prediction records live at `predictions/{uid}/matches/{matchId}`. The callable sets `createdAt` and
`updatedAt` using Firestore server timestamps; Firestore rules allow athletes to read only their
own records and deny client writes.

## Live-update push throttling

`deliverMatchNotifications` runs on every `matches/{matchId}` update:

- `UPCOMING -> LIVE` sends the "Match is live" push, and `-> COMPLETED` sends "Final result
  posted". These two are never throttled.
- A `LIVE` update sends a live-update push only when `liveNotifyRequestedAt` changed, meaning the
  scorer sent `notify: true`. Score or clock changes without `notify` send no push. The body is
  `Score: {a} - {b}`, followed by ` · {clockOrDetail}` when there is clock text.
- A match gets at most one live-update push per `config/notifications.liveUpdateMinIntervalSec`
  seconds (default `300` when the document or field is missing or not a non-negative number).
  The last push time for each match is kept in `notificationThrottle/{matchId}`
  (`lastLiveUpdatePushAt`, `lastEventId`). A `notify` request inside the interval is dropped and
  logged, not queued. A retried trigger event reuses the slot it already claimed.
- `config/*` and `notificationThrottle/*` are server-only. Firestore rules deny client access.

## Prediction grading and points

When a match transitions from `LIVE` to `COMPLETED`, `gradePredictionsOnResult` grades its saved
predictions using the winner, bonus-question rewards, and perfect-sweep rules. Each athlete's
grading fields, deterministic ledger entry at
`pointLedgers/{uid}/transactions/prediction_{matchId}`, and aggregate record at
`pointsAccounts/{uid}` are written atomically. Reprocessing the same result cannot award the
prediction twice. A zero-point prediction still receives a ledger entry and counts toward accuracy.

Point accounts and ledgers are server-owned; Firestore rules deny client access to accounts and
allow athletes to read only their own ledger. `getMyPointLedger` returns the authenticated athlete's
complete wallet ledger. `pointsAccounts/{uid}.totalPoints` remains the prediction-only leaderboard
total; `availablePoints` is the spendable wallet and includes server-issued awards and redemptions.
Prediction grading increments both fields. Client-writable `userStates` balances are not migrated
or used to authorize spending.

## Rewards and wallet

- `awardWelcomeBonus` awards 100 points once and only to a Firebase Auth account created within the
  previous seven days.
- `registerTeamForEvent` validates the event ID, team size, and required fields against server-owned
  event policies. The 50-point registration award is issued once per athlete and event.
- `submitVenueCheckIn` requires a LIVE match, valid GPS coordinates, and a JPEG/PNG photo payload
  under 512 KB. It calculates distance against `venueGeofences/{venueId}` on the server, allows
  up to five verified check-ins per India-local day, and awards 150 points once per match. The image
  is hashed during processing and is not stored; only its hash and the result are retained.
- `getRewardsData` returns the signed-in athlete's goodies, complete ledger, registrations,
  check-ins, and redemption history.
- `redeemGoodie` derives the athlete from Firebase Auth and atomically checks the current wallet
  balance and stock, deducts points, decrements stock, and creates a voucher and negative ledger
  entry. `requestId` makes retries of the same request idempotent.

The six catalogue items are sample inventory. Only `demo-*` projects seed missing documents in
`goodies/{goodieId}` with `isSample: true`; existing stock is never reset. Sample goods cannot be
redeemed outside a `demo-*` project. Production projects need an authorized administrative process
to create the real catalogue with `isSample: false`. Voucher codes are reserved in
`voucherCodes/{code}` in the same transaction as the redemption.
Venue geofences are not seeded from the demo coordinates: create
`venueGeofences/{venueId}` documents with numeric `latitude` and `longitude` using verified
organizer-provided coordinates and set `isSample: false`. Missing, sample, or unverified geofences
cannot issue points. Firestore
rules deny client reads and writes to wallet, registration, check-in, inventory, and geofence data.

Signup, registration, attendance, and redemption awards update `availablePoints` and their ledger
entry in one transaction. Historical client-only point balances and unverified interactive bonuses
are not spendable for Firebase accounts.

`getMyPredictions` includes grading fields after a result is processed. Client-writable user state
is not an authority for prediction grades or prediction-source transactions.

## Admin roles and audit log

URJA Admin access uses a `role` custom claim: `owner`, `organiser`, `scorer`, `desk` or `viewer`.
`owner`, `organiser` and `scorer` also carry `organizer: true`, so `publishMatchUpdate` accepts
them unchanged. `desk` and `viewer` do not. A role change reaches the app on the next ID-token
refresh. Other custom claims on the account are kept when a role changes.

Every admin callable checks access with `requireRole(request, ...roles)` (`src/roles.ts`). The uid,
email and role come only from the verified ID token. A signed-out caller gets `unauthenticated`; any
other role gets `permission-denied`.

- `setAdminRole({ email, role, platform, reason? })`, owner only. `role` is one of the five roles or
  `null` to revoke. `platform` is `android`, `ios` or `desktop`. `reason` is optional text up to 500
  characters. Returns `{ uid, role, changed }`. The account must have signed in once (`not-found`
  otherwise). An owner can't remove or lower their own role (`failed-precondition`). Setting the
  role an account already has writes nothing and returns `changed: false`, but re-applies the
  claims, so a call that failed while setting claims can simply be retried.
- `getAuditLog({ pageSize?, pageToken? })`, owner only. Returns `{ entries, nextPageToken }`, newest
  first. `pageSize` is 1–100 (default 50). Pass the returned `nextPageToken` to get the next page;
  it is `null` on the last page. Timestamps are ISO-8601 strings.

`adminUsers/{uid}` holds `email`, `role`, `grantedBy`, `grantedAt` and `active`. A revoke sets
`role: null`, `active: false`, `revokedBy` and `revokedAt`, and keeps the record.

`adminAuditLog/{id}` holds `actorUid`, `actorEmail`, `role` (the actor's), `platform`, `action` (the
callable name), `target` (document path), `before`, `after`, optional `reason`, and a server `at`
timestamp. Entries are written with `writeAuditEntry` (`src/audit.ts`) inside the same transaction
as the change. `before`/`after` are redacted: emails become `a***@domain`, and `phone`,
`phoneNumber` and `rollNumber` keep only their last two characters. Firestore rules deny all client
access to both collections.

### First owner

`scripts/bootstrap-owner.mjs <email>` makes the first owner and refuses if an active owner already
exists. The account must have signed in once. Build first with `npm run build`.

- **Emulator (default):** it refuses to run unless `FIRESTORE_EMULATOR_HOST` and
  `FIREBASE_AUTH_EMULATOR_HOST` are set, and marks the record `isSample: true`.
- **Production:** run by the Manager only, with `--production --project <id>` and the emulator
  variables unset.

Its audit entry uses `platform: "script"` and `action: "bootstrapOwner"`.

## Local checks

Run `npm test` from this package. It builds the functions and runs handler and Firestore rule tests
against the local Firestore and Auth emulators; it does not deploy to or require credentials for
production.
