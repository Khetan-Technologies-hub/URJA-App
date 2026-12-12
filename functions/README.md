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
`LIVE`, or `COMPLETED`. Result fields are returned only after the match is `COMPLETED`. Optional
`sportId` links the match to its venue check-in settings; it is never returned to clients (see
"Venue check-in").

Each `bonusQuestions` item contains `id`, `kind` (`WINNING_MARGIN` or `TOP_PERFORMER`), `prompt`,
integer `pointsReward`, and string-array `options`; `officialAnswer` is optional and is returned
only after completion. A completed match also stores `officialWinner`, `officialBonusAnswers`
(question ID to selected option), `resultPostedAt`, and `updatedAt`.

## Seed helpers (local emulators only)

No sample data or scoring presets ship with the functions (Decision 5, #159). The seed scripts are
test helpers in `test-support/`, which `firebase.json` keeps out of deploys along with `test/`.
Each refuses to run, and writes nothing, unless both `FIRESTORE_EMULATOR_HOST` and
`FIREBASE_AUTH_EMULATOR_HOST` are set, e.g. inside
`firebase emulators:exec --only firestore,auth` or with both exported for running emulators.

## Sample fixtures (emulator only)

`npm run seed:matches` (see "Seed helpers") writes five sample fixtures, IDs `sample_*` and stages
marked "(Sample)", with kickoff times relative to now: one LIVE, three upcoming across three days,
one completed. It replaces only `sample_*` documents.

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
## Fixtures (#97)

Organisers create and edit fixtures with callables. Every field the Users app reads is derived on
the server, so a stored fixture always passes `getMatches`' checks:

- `sport` / `sportId` from the event's sport;
- `teamA` / `teamAShort` / `teamB` / `teamBShort` from the teams;
- `venueName` from the venue;
- `dayLabel` (`Day 1 · 18 Feb`) and `startTimeLabel` (`07:30 PM IST`) from `kickoffAt` in IST;
- `scheduledEndAt` from `kickoffAt` + `durationMinutes`.

New fixtures start `UPCOMING` with scores `—`.

- `upsertFixture({ id, platform, reason?, ...fields })`, owner, or a coordinator for fixtures whose
  event's sport is theirs (and, on an edit, whose current sport is theirs); otherwise
  `permission-denied` with `details.reason` `SPORT_NOT_COORDINATED` (#156). Returns
  `{ id, created, changed }`. Fields:
  - `eventId`, `teamAId`, `teamBId` (two different teams entered in that event), `venueId`;
  - `dayNumber` (1–30), `kickoffAt` (ISO-8601 with a zone), `stage` (1–60);
  - optional: `durationMinutes` 10–600 (default 120), `bonusQuestions` (up to 5 of `{ id, kind,
    prompt ≤ 60, pointsReward 0–1000, options: 2–6 unique ≤ 40 }`), `isStreamed`, `streamChannel`
    ≤ 60, `published` (default `false`), `isSample`.

  The first six are required on create. An edit sends only what changes, except that the first
  edit of a fixture written before #97 (or by `seed:matches`) must also send `eventId`, `teamAId`,
  `teamBId` and `venueId`, which it doesn't have yet. Such a fixture stays published.
- **Refusals** (`failed-precondition` with `details.reason`), and nothing is written:
  - `NOT_UPCOMING`: the fixture is LIVE or COMPLETED.
  - `VENUE_CLASH` / `TEAM_CLASH`: the venue or a team has another non-completed fixture in an
    overlapping time window (`details.matchId` names it).
  - `HAS_PREDICTIONS`: teams or bonus questions would change after a fan has predicted.
  - When `festConfig/current` (#106) exists, `dayNumber` must be one of its days and `kickoffAt`
    must fall on that day's date (`invalid-argument`).
  - Invalid fields are `invalid-argument` with `details.field`; unknown fields are refused.
- `importFixtures({ rows, dryRun, platform, reason? })`, owner or coordinator (each row checked as
  in `upsertFixture`; a refused row reports `SPORT_NOT_COORDINATED`). Takes 1–200 rows, each
  shaped like an `upsertFixture` call. It validates every row, including clashes between rows, and
  returns `{ dryRun, valid, committed, rows: [{ id, action: create|update|unchanged } | { id,
  error: { message, field?, reason? } }] }`. With `dryRun: false` it writes every row in one
  transaction, or nothing if any row is invalid. Each write is audited (`importFixtures`).
- `getAdminMatches()`, any admin role. Every fixture, drafts included, shaped like `getMatches`,
  plus `published`, `sportId`, `eventId`, `teamAId`, `teamBId`, `durationMinutes` and `isSample`.
- `getMatches` now hides fixtures with `published: false`. Fixtures written before #97 have no
  `published` field and stay visible.
- A draft can't be predicted: `savePrediction` answers `not-found`, as for a missing match. It
  can't go live either: `publishMatchUpdate` refuses it with `failed-precondition`, reason `DRAFT`.

**Deploy note:** the prediction check runs a collection-group query on `matches` by `matchId`,
which needs a single-field collection-group index in production (the emulator doesn't).
`firestore.indexes.json` declares it, so deploy it with the functions:
`firebase deploy --only firestore:indexes,functions`. The index takes a few minutes to build;
until it's ready, team or question edits fail. A match's organisers are in `organiserUids` and
`pendingOrganiserEmails` (#156), written only by `assignMatchOrganiser`.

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

## Notification categories and announcements (#108)

**Device categories.** `users/{uid}/notificationDevices/{id}` may carry `categories`: a list of
up to 6 of `matchStarting`, `liveUpdates`, `resultsPosted`, `liveStreams`, `pointsAwarded`,
`announcements`.
- Every push (match pushes and announcements) goes only to devices whose list includes its
  category.
- A device without the field (older apps) gets every category.
- An `EMERGENCY` announcement ignores preferences.
- The rules allow the field and refuse other values.

**`announcements/{id}`** has these fields:
- `title` (3–65), `body` (3–240);
- `kind` (`MATCH`, `GENERAL`, `SCHEDULE_CHANGE`, `STREAM_LIVE`, `VENUE`, `EMERGENCY`);
- `matchId?`, `route?` (`Schedule`, `Rewards`, `VenueDetail:{id}`, `SportDetail:{id}`);
- `audience`: `{ all: true }`, `{ uids }` or `{ collegeIds }`, each up to 500 ids. `eventIds` is refused for now;
- `sendAt?`, `push` (`false` means inbox only);
- `status` (`DRAFT`, `SCHEDULED`, `SENDING`, `SENT`, `CANCELLED`);
- `sentCount`, `failedCount`, `sentAt`, `createdBy`, `approvedBy`.

**Who reads what.** Nobody writes announcements from a client.
- A sent `{ all: true }` announcement is readable by any signed-in user. Inbox queries must filter
  on `status == "SENT"` and `audience.all == true`.
- A targeted announcement (`uids` or `collegeIds`) is never readable from `announcements`, so its
  audience list stays private. When it's sent, each recipient gets a copy at
  `announcementInbox/{uid}/items/{announcementId}` (`announcementId`, `title`, `body`, `kind`,
  `matchId`, `route`, `sentAt`), readable only by that user.
- The app's inbox is both lists merged.

| Kind | Device category |
|---|---|
| `MATCH` | `matchStarting` |
| `STREAM_LIVE` | `liveStreams` |
| `GENERAL`, `SCHEDULE_CHANGE`, `VENUE` | `announcements` |
| `EMERGENCY` | every device |

Callables, all owner or organiser, `platform` required where audited:
- `saveAnnouncement({ id?, title, body, kind, matchId?, route?, audience?, sendAt?, push?, platform, reason? })`
  creates or replaces a `DRAFT` and returns `{ id, status }`.
  - A `MATCH` announcement needs an existing `matchId`.
  - `SENT` or `CANCELLED` announcements can't change.
  - Audited.
- `previewMatchAnnouncement({ matchId })` returns `{ kind: "MATCH", matchId, title, body }`. The
  copy is built from the match and its venue, with the kickoff in **IST**, e.g. "Hockey · Final:
  TIET vs GNDU" / "TIET Patiala vs GNDU Amritsar — Fri 19 Feb, 4:30 PM IST at Hockey Turf, South
  Complex." Nothing is saved.
  - Refused with `NO_VENUE_LOCATION` unless the venue is published with `lat`/`lng`.
  - Refused with `NO_KICKOFF` without `kickoffAt`.
- `sendAnnouncement({ id, platform, reason? })` returns `{ id, status, delivered, failed, alreadySent }`.
  - It sends a draft now, or marks it `SCHEDULED` when `sendAt` is in the future.
  - Delivery reuses the match-push sender: batches of 500, invalid-token cleanup, and the
    idempotency key `notificationDeliveries/announcement_{id}`. Calling it again for a sent
    announcement pushes nothing (`alreadySent: true`).
  - If FCM accepts nothing, the announcement goes back to `DRAFT`.
  - If the push went out but the send failed before marking `SENT`, the announcement stays
    `SENDING` (it can't be edited). Calling `sendAnnouncement` again marks it `SENT` from the
    delivery record without pushing again. While another send is still pushing, it's refused with
    reason `SENDING`.
  - Data: `{ announcementId, matchId?, route?, eventId }`. Audited.
- `cancelAnnouncement({ id, platform, reason? })`: `DRAFT` or `SCHEDULED` only. Audited.

`sendScheduledAnnouncements` runs every minute and sends each due `SCHEDULED` announcement once.
It needs the composite index on `announcements` (`status`, `sendAt`) in `firestore.indexes.json`;
deploy indexes with the functions. It also finishes sends that died more than 10 minutes ago: `SENT`
if the delivery record says the push went out, otherwise back to `SCHEDULED` (or `DRAFT` without
`sendAt`). A push interrupted mid-way stays `SENDING` and is logged for a person to check.

## Venue check-in (#85)

Check-in is GPS only and decided by the server. It has two steps with a minimum stay: **start**
inside the venue radius while the match is `LIVE`, then **claim** with a second fix inside the
radius once the stay has passed by the server clock. A verified claim earns 150 points. The app
doesn't track location between the two steps.

### Data contract

| Path | Fields | Written by |
|---|---|---|
| `checkInSites/{sportId}` | `lat` (−90…90), `lng` (−180…180), `radiusMeters` (integer 25–2000), `minStayMinutes` (integer 0–480), `isSample`, `updatedAt`, `updatedBy?` | `upsertCheckInSite` (#103), or `seed:checkins` in the emulator (`isSample: true`) |
| `matches/{matchId}.sportId` | Optional string: lowercase letters, digits and `_`, 1–64 characters, e.g. `athletics_400m` | Organiser tooling (future); `seed:checkins` in the emulator |
| `checkIns/{uid}/matches/{matchId}` | `matchId`, `sportId`, `status` (`PENDING` or `VERIFIED`), `startedAt`, `startDistanceMeters`, `minStayMinutes` (copied at start), `claimableAt`, `verifiedAt?`, `claimDistanceMeters?`, `pointsAwarded` | The check-in callables |
| `pointLedgers/{uid}/transactions/checkin_{matchId}` | `source: "ATTENDANCE"`, `pointsDelta: 150`, `title`, `matchId`, `createdAt` | `claimVenueCheckIn` |

A missing `checkInSites` document, or one with a missing or out-of-range field, means the sport is
not configured: its check-in reports `NOT_OPEN` and never fails. A match without a valid `sportId`
is not configured either. `getMatches` validates `sportId` when present but never returns it;
`null` counts as absent, so clearing the link is safe.

Firestore rules: athletes may read only their own `checkIns` and `pointLedgers` entries, clients
can't write either, and `checkInSites` is closed to clients (the callables use the Admin SDK).

### Callables

All three take the uid from Firebase Auth only (a uid in the request is ignored) and reject
signed-out calls with `unauthenticated`. `fix` is `{ lat, lng, accuracyMeters, takenAtMillis, isMock }`
as sent by the app.

- `getVenueCheckIn({ matchId })` returns `{ state, minStayMinutes?, radiusMeters?, startedAtMillis?,
  claimableAtMillis?, pointsAwarded? }`. `state` is:
  - `NOT_OPEN`: no record, and the match is unknown, not `LIVE`, or has no valid sport settings
  - `AVAILABLE`: no record yet, and the match is `LIVE` and configured
  - `PENDING`: started and within the claim window
  - `VERIFIED`: claimed
  - `EXPIRED`: started, but the claim window has passed
- `startVenueCheckIn({ matchId, fix })` needs a `LIVE` match with valid settings. Inside the radius it
  creates a `PENDING` record with `claimableAt = startedAt + minStayMinutes`. Outside the radius it
  rejects and writes nothing. If a record already exists it is returned unchanged, so the timer is
  never reset. Returns the same shape as `getVenueCheckIn`.
- `claimVenueCheckIn({ matchId, fix })` needs a `PENDING` record, server time ≥ `claimableAt` and
  ≤ `startedAt + 6 h`, a fix inside the radius, and fewer than 5 verified check-ins for the user on
  the current IST calendar day (counted by `verifiedAt`). In one transaction it sets the record to
  `VERIFIED` and writes the `checkin_{matchId}` ledger entry, so a repeated claim never pays twice.

### Stay rules

- A claim is accepted up to **6 hours after start**, even if the match has completed since.
- A claim outside the radius is rejected, but the record stays `PENDING`, so the fan can move closer
  and claim again within the window.
- `minStayMinutes` is copied onto the record at start. Changing a sport's setting affects new starts
  only. Coordinates and radius are read from the current settings at claim time.
- A fix is rejected if `isMock` is true, `accuracyMeters` is over 100, `takenAtMillis` is more than
  2 minutes from server time, or any field is missing or out of range.
- Server constants (`src/checkins.ts`) mirror the app's `PointsConfig`: 150 points
  (`VENUE_CHECKIN_POINTS`) and 5 per day (`MAX_CHECKINS_PER_DAY`).

### Reason codes

Errors are `HttpsError`s with a stable `details.reason` for the app to show:

| Reason | Code | When |
|---|---|---|
| `NOT_OPEN` | `failed-precondition` | Unknown match, no `sportId`, or no valid settings |
| `NOT_LIVE` | `failed-precondition` | Start on a match that isn't `LIVE` |
| `ALREADY_VERIFIED` | `failed-precondition` | Start or claim after the check-in was verified |
| `NO_START` | `failed-precondition` | Claim with no start |
| `TOO_EARLY` | `failed-precondition` | Claim before `claimableAt` |
| `WINDOW_EXPIRED` | `failed-precondition` | Claim more than 6 h after start |
| `OUTSIDE_RADIUS` | `failed-precondition` | Fix outside the radius; `details` also has `distanceMeters` and `radiusMeters` |
| `DAILY_LIMIT` | `resource-exhausted` | 5 check-ins already verified on this IST day |
| `INACCURATE_FIX` | `invalid-argument` | `accuracyMeters` over 100 |
| `STALE_FIX` | `invalid-argument` | `takenAtMillis` more than 2 minutes from server time |
| `MOCK_LOCATION` | `invalid-argument` | `isMock` is true |
| `INVALID_FIX` | `invalid-argument` | Fix missing, malformed or out of range |

A malformed `matchId` is rejected with `invalid-argument` and no reason code.

### Sample settings (emulator only)

`npm run seed:checkins` (see "Seed helpers") writes sample `checkInSites` for each sample sport,
each with a `note` marking it as sample, and sets `sportId` on the `sample_*` fixtures from
`seed:matches` and on any of the app's demo match IDs present. Run `seed:matches` first. Real
coordinates come from the organisers through the dashboard.

### Check-in site settings (#103)

- `upsertCheckInSite({ sportId, lat, lng, radiusMeters, minStayMinutes, platform, reason? })`,
  owner or organiser. Returns `{ sportId, lat, lng, radiusMeters, minStayMinutes, isSample: false }`.
  - Validates the #85 ranges: `lat` −90…90, `lng` −180…180, `radiusMeters` a whole number
    25–2000, `minStayMinutes` a whole number 0–480.
  - Checks that `sports/{sportId}` exists. A bad field is refused with `details.field`.
  - Writes `checkInSites/{sportId}` with `isSample: false`, `updatedAt` and `updatedBy`. Audited.
- `listCheckInSites()`, any staff role. Returns `{ sites: [{ sportId, lat, lng, radiusMeters,
  minStayMinutes, isSample, active, updatedAt }] }`. `active` says whether the site would open
  check-in in this project. A malformed stored value is listed as `null`.
- **Edits apply at once, even mid-stay.** `claimVenueCheckIn` reads the site when the athlete
  claims, so a moved pin or smaller radius applies to check-ins already in progress. The minimum
  stay doesn't: it's fixed when the athlete starts. Avoid moving a site during a live match.
- **Sample sites:** `seed-checkin-sample` marks its sites `isSample: true`. In a production project
  the check-in callables treat a sample site as not configured, so `getVenueCheckIn` says
  `NOT_OPEN`. In the emulator and `demo-*` projects samples still work.

## Predictions (#100)

Athletes save one prediction per match. The uid always comes from Firebase Auth; a `uid` (or any
other unknown field) in the request is ignored.

- `savePrediction({ matchId, pickedWinner, bonusAnswers? })` creates or revises the caller's
  prediction and returns `{ prediction, created }`.
  - `pickedWinner` must equal the match's `teamA` or `teamB` exactly.
  - `bonusAnswers` maps question IDs to answers. Each ID must be one of the match's
    `bonusQuestions` and each answer one of its `options`. Questions may be left unanswered.
  - Accepted only while the match is `UPCOMING` **and** the server time is before `lockAt`
    (a Timestamp on the match), or `kickoffAt` when there is no `lockAt`. A fixture with neither
    locks only on status. Otherwise `failed-precondition`, with `details.reason` `MATCH_STARTED`
    or `LOCKED`. A `lockAt` or `kickoffAt` that is set but isn't a Timestamp or epoch
    milliseconds is `data-loss`, so a bad time never switches the lock off.
  - Invalid input is `invalid-argument` with `details.field` (`matchId`, `pickedWinner`,
    `bonusAnswers` or `bonusAnswers.<questionId>`); a missing match is `not-found`. Validation and
    the write share one transaction, so a refused call changes nothing.
- `getMyPredictions()` returns `{ predictions }`, ordered by match ID.

Each prediction is `{ matchId, pickedWinner, bonusAnswers, createdAt, savedAt }`, with ISO-8601
server times. It is stored at `predictions/{uid}/matches/{matchId}` with `uid`, `createdAt` and
`updatedAt`. Rules let an athlete read only their own; clients can't write any.

## Points, grading and leaderboards (#101)

Points live only on the server.

- `pointLedgers/{uid}/transactions/{id}`: one entry per credit, with a deterministic ID:
  `welcome`, `prediction_{matchId}`, `checkin_{matchId}` (#85), `adjust_{id}`. Fields: `source`
  (`PREDICTION`, `ATTENDANCE`, `BONUS`, `REDEMPTION`, `REFUND`, `ADJUSTMENT`), `pointsDelta`,
  `title`, `detail?`, `matchId?`, `createdBy?`, `createdAt`.
- `pointsAccounts/{uid}`: `availablePoints` (the wallet, always the sum of the ledger),
  `totalPoints` (leaderboard points: **prediction points only**, the default for spec §11 Q5),
  `predictionsGraded`, `predictionsWon`, `displayName`, `collegeId`, `college`.

Every credit (`applyCredit` in `src/points.ts`) writes the entry and updates the account in one
transaction, and does nothing if the entry already exists. The #85 check-in claim now goes through
it too.

**Grading.** `gradeMatchOnCompletion` runs when a match goes `LIVE → COMPLETED`.
- It grades each prediction in its own transaction, with the app's `DefaultPredictionGrader`
  rules:
  - the winner earns `winnerPoints`;
  - each correct bonus answer earns its question's `pointsReward`;
  - all correct, with at least one question, adds `perfectSweepBonus`.
- It writes `isGraded`, `pointsAwarded`, `perfectSweepEarned`, `gradingBreakdown` and `gradedAt`
  on the prediction (`getMyPredictions` returns them), plus the `prediction_{matchId}` entry.
- Retries are safe. It then rebuilds the leaderboards.
- It runs for up to 9 minutes (`timeoutSeconds: 540`), because each prediction is its own
  transaction.
- It finds a match's predictions with a collection-group query on `matchId`. In production that
  needs the collection-group index on `matchId` in `firestore.indexes.json`, which #143 adds (the
  emulator doesn't check indexes). **Deploy order:** merge #143, run
  `firebase deploy --only firestore:indexes`, wait until the index has finished building in the
  console, then deploy the functions. Without the index, the trigger fails and keeps retrying.

**Config.** `config/points` holds `winnerPoints`, `defaultMarginPoints`,
`defaultTopPerformerPoints`, `perfectSweepBonus`, `venueCheckInPoints`, `welcomeBonus`,
`registrationBonus` (0–1000), `maxCheckInsPerDay` (1–20), `rewardTiers` and `ranks`. Until an owner
saves it, today's app values apply (`DEFAULT_POINTS_CONFIG`). Changes affect future awards only.
The check-in points and daily limit still use #85's constants, which have the same values.

**Callables.**
- `updatePointsConfig({ platform, reason?, ...fields })`, owner only. Sends changed fields only;
  audited.
- `adjustPoints({ uid, delta, reason, platform })`, owner only. `delta` −10000…10000, not 0;
  `reason` is required. It refuses to take a balance below 0 (`NEGATIVE_BALANCE`); audited.
- `awardWelcomeBonus()`, signed in. Credits `welcome` once.
- `getMyPointLedger()`, signed in. Returns `{ availablePoints, totalPoints, predictionsGraded,
  predictionsWon, entries }`, newest first.
- `getLeaderboards()`, signed in. Returns `{ individual, colleges, updatedAt, me }`.
  - `individual`: top 100 `{ rank, displayName, collegeId, college, totalPoints, predictionsWon,
    predictionsGraded }`, with no uids. Ties share a rank.
  - `colleges`: `{ rank, collegeId, college, totalPoints, members }`.
  - `me`: `{ rank, totalPoints, displayName }`, or `null` before any grading.
- `getMyRank()`, signed in. Returns `{ me }`.
- `getPointsConfig()`, signed in (#102). Returns the current `config/points` merged over the
  defaults: point values, `rewardTiers` and `ranks`, for the app's tiers, rank ladder and "ways to
  earn".

`leaderboards/individual` and `leaderboards/colleges` are rebuilt after grading and every hour
(`rebuildLeaderboardsHourly`). Clients can't read or write `pointsAccounts`, `leaderboards` or
`config`, and they read only their own ledger.

## Admin roles and audit log

URJA Admin access uses a `role` custom claim: `owner`, `coordinator` (shown "Sports coordinator"),
`scorer` (shown "Match organiser"), `desk` or `viewer` (#156). `organiser` is retired: `setAdminRole`
no longer grants it, though callables outside #156 still accept an account that has it. `owner`,
`coordinator` and `scorer` also carry `organizer: true`; `desk` and `viewer` do not. A role change
reaches the app on the next ID-token refresh. Custom claims other than `role`, `organizer` and
`sportIds` are kept when a role changes.

Every admin callable checks access with `requireRole(request, ...roles)` (`src/roles.ts`). The uid,
email and role come only from the verified ID token. A signed-out caller gets `unauthenticated`; any
other role gets `permission-denied`.

- `setAdminRole({ email, role, platform, reason? })`, owner only. `role` is `owner`, `desk`, `viewer`
  or `null` to revoke; `organiser`, `coordinator` and `scorer` are refused (`invalid-argument`,
  `details.reason` `ROLE_NOT_GRANTABLE`) because coordinators and match organisers are assigned
  below. A change also clears the account's coordinator sports and takes it off every match, in
  the same transaction; an account that loses any, or loses owner, is signed out (refresh tokens
  revoked) unless it became owner. `platform` is `android`, `ios` or `desktop`. `reason` is optional text up to 500
  characters. Returns `{ uid, role, changed }`. The account must have signed in once (`not-found`
  otherwise). An owner can't remove or lower their own role (`failed-precondition`). Setting the
  role an account already has writes nothing and returns `changed: false`, but re-applies the
  claims, so a call that failed while setting claims can simply be retried.
- `listAdminUsers()`, owner only. Returns `{ users }`: every `adminUsers` record, revoked ones
  included, active first and then by email. Each user has `uid`, `email`, `role` (`null` once
  revoked), `active`, `grantedBy`, `grantedAt`, `revokedBy` and `revokedAt`. `revokedBy` and
  `revokedAt` are `null` while the account is active: granting a role again clears an earlier
  revoke. Timestamps are ISO-8601 strings or `null`.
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

### Sports coordinators and match organisers (#156)

The owner makes a **coordinator** for each sport. Coordinators schedule their sports' fixtures,
edit their events and teams, score their matches, and pick each match's **organisers**
(`scorer`), who score only the matches they were picked for. Per-sport scorers (#114) are gone.

The role follows from what an account holds: one sport or more makes it `coordinator`; otherwise
one match or more makes it `scorer`; with neither, `coordinator` and `scorer` lose the role.
`owner` (and a legacy `organiser`) keep theirs; `desk` and `viewer` are raised by an assignment,
and the earlier role is kept in `adminUsers/{uid}.baseRole` and given back when the last sport and
match are gone, so a coordinator can't take away a desk worker's role by picking and dropping them.
So a coordinator who loses their last sport but still organises a match becomes `scorer`.
`setAdminRole` clears `baseRole` along with the sports and matches.

Access checks read the stored data, not the token: owner from `adminUsers/{uid}.role`, coordinator
sports from `adminUsers/{uid}.sportIds`, organisers from `matches/{id}.organiserUids`. Every admin
callable checks a token that says `owner` against the stored record (`requireStaff`), so a demoted
owner's unexpired token stops working at once: they act as the role they now hold, or are refused.
A removal takes effect
at once; it also revokes refresh tokens so the app signs in again. Gaining access never signs
anyone out: the claims (`role`, `organizer`, and a coordinator's `sportIds`) apply at the next
ID-token refresh.

- `assignSportCoordinator({ sportId, email, assign, platform, reason? })`, owner only. Adds or
  removes one sport (which must exist). Returns `{ uid, email, role, sportIds, matchIds, pending,
  changed }`. Audited as `assignSportCoordinator`.
  - An email that has never signed in gets a pending record in
    `pendingCoordinators/{sha256(email)}`.
- `listCoordinators()`, owner only. Returns `{ coordinators }`: every account with sports and every
  pending assignment, with `uid` (`null` when pending), `email`, `role`, `sportIds`, `assignedBy`,
  `assignedAt` and `pending`, sorted by email.
- `assignMatchOrganiser({ matchId, email, assign, platform, reason? })`, the owner or a coordinator
  of the match's sport (others: `permission-denied`, `SPORT_NOT_COORDINATED` for a coordinator; a
  match with no sport is the owner's alone). Adds or removes the account in
  `matches/{id}.organiserUids`. Same result shape. Audited as `assignMatchOrganiser` with the match
  as the target.
  - An email that has never signed in waits in `matches/{id}.pendingOrganiserEmails`.
- `listMatchOrganisers({ matchId })`, the owner or that sport's coordinator. Returns
  `{ matchId, organisers: [{ uid, email, role, pending }] }`, sorted by email.
- `publishMatchUpdate` accepts the owner, anyone listed in the match's `organiserUids`, or a
  coordinator of the match's sport. Others get `permission-denied` with `details.reason`
  `NOT_MATCH_ORGANISER`, or `NO_SPORT` when the match has no `sportId`. Nothing is written.
- `getAdminMatches` gives a coordinator their sports' matches plus the ones they organise, and an
  organiser only the ones they organise. Other roles get every match.
- `getScoringDefinitions()`, owner, organiser, coordinator or scorer. Returns `{ sports: [{ id,
  name, scoring }] }` sorted by id: every sport for owners and organisers; for coordinators and
  match organisers, their sports and the sports of their matches. `scoring` is `null` for a sport
  that isn't set up.
- `getMyAdminProfile()`, any signed-in account. Applies pending assignments and returns
  `{ role, sportIds, matchIds, applied }`. When `applied` is `true`, or `role`/`sportIds` differ
  from the ID token's claims, the app forces an ID-token refresh.

Pending sports and match invitations apply on the account's first sign-in (the
`applyPendingAssignmentsOnSignUp` auth trigger) or its first `getMyAdminProfile` call, audited as
`applyPendingAssignments`, and never revoke tokens. Any change to an existing account folds in and
clears its pending ones in the same transaction. `pendingCoordinators` is closed to clients.

### First owner

`scripts/bootstrap-owner.mjs <email>` makes the first owner and refuses if an active owner already
exists. The account must have signed in once. Build first with `npm run build`.

- **Emulator (default):** it refuses to run unless `FIRESTORE_EMULATOR_HOST` and
  `FIREBASE_AUTH_EMULATOR_HOST` are set, and marks the record `isSample: true`.
- **Production:** run by the Manager only, with `--production --project <id>` and the emulator
  variables unset.

Its audit entry uses `platform: "script"` and `action: "bootstrapOwner"`.

## Fest catalogue (#96)

URJA Admin keeps the fest catalogue in five collections: `sports`, `events`, `colleges`, `teams` and
`venues`. Clients never write them. Signed-in users may read a document only when
`published == true`, so Users-app queries must filter on `published == true`. An unfiltered list is
refused.

### Callables

Checked with `requireRole` (#156): `upsertSport` (including `scoring`), `upsertCollege` and
`upsertVenue` are **owner** only. `upsertEvent` and `upsertTeam` are the owner's, or a
coordinator's for their sports (a team's sport is its event's; on an edit both the current and the
new sport must be theirs; otherwise `SPORT_NOT_COORDINATED`). `listCatalog` is open to owners,
organisers and coordinators. A signed-out caller gets `unauthenticated`; other roles get
`permission-denied`.

- `upsertSport`, `upsertEvent`, `upsertCollege`, `upsertTeam`, `upsertVenue` take
  `{ id, platform, reason?, ...fields }` and return `{ id, created, changed }`.
  - **Create** when no document has that `id`. Every required field must be sent; the others take
    the defaults below. New documents start as drafts (`published: false`).
  - **Edit** when it exists. Send only the fields that change; the merged document is validated as a
    whole. To unpublish, send `{ id, platform, published: false }`. Nothing is ever deleted.
  - `id` is 1–128 characters of `[a-z0-9_-]` and can't change. Suggested prefixes: `ev_`, `v_`,
    `col_`, `team_`; sports use a plain slug such as `cricket` or `kho_kho`.
  - `platform` is `android`, `ios` or `desktop`; `reason` is optional text up to 500 characters.
  - An edit that changes nothing writes nothing and returns `changed: false`.
  - Every change is written in one transaction with an `adminAuditLog` entry: `action` is the
    callable name, `target` the document path, `before`/`after` the stored fields.
- `listCatalog({ collection? })` returns `{ sports, events, colleges, teams, venues }`, or only the
  named collection, with drafts included. Each list is ordered by `sortOrder`, then `id`.
  Timestamps are ISO-8601 strings.

### Errors

Invalid input is refused with `invalid-argument`. The message names the field, and
`details.field` holds its path, such as `maxTeamSize`, `eligibility.gender` or `players[2].name`,
so URJA Admin can mark the input. These are refused the same way:
- an unknown field
- a field the server owns
- a link to a document that doesn't exist

### Fields

Common to all five (set by the caller): `published` (bool, default `false`), `isSample` (bool,
default `false`), `sortOrder` (whole number −100000…100000, default `0`). Server-owned:
`createdAt`, `updatedAt`, `updatedBy` (the caller's uid from the ID token).

| Collection | Required on create | Optional (default) | Server-owned |
|---|---|---|---|
| `sports` | `name` 2–60, `category` `TRADITIONAL`\|`MODERN`, `eraLink` `AADI`\|`VIRASAT`\|`UDAAN`\|`VIJAY`, `iconKey` 1–40 `[a-z0-9_-]` | `predictionsEnabled` (`true`), `checkInEnabled` (`true`) | |
| `events` | `name` 3–60, `sportId` → `sports`, `category`, `eraLink`, `minTeamSize` and `maxTeamSize` with 1 ≤ min ≤ max ≤ 50, `venueId` → `venues`, `maxSlots` 1–10000 | `rulesSummary` ≤ 300 (`""`), `scheduleLabel` ≤ 60 (`""`), `prizePool` ≤ 60 (`""`), `registrationOpen` (`false`), `registrationOpensAt` / `registrationClosesAt` ISO-8601 with a zone, closes after opens (`null`), `eligibility` `{ collegeIds?: id[] → colleges, gender?: MEN\|WOMEN\|MIXED }` (`null`) | `slotsTaken` (`0` on create; `maxSlots` can't go below it), `venueName` (copied from the venue) |
| `colleges` | `name` 3–80, unique ignoring case; `shortName` 2–6 of `A-Z0-9`; `city` 2–60 | `emailDomains` up to 10 lowercase domains (`[]`), `logoUrl` https (`null`) | |
| `teams` | `eventId` → `events`, `collegeId` → `colleges`, `name` 2–60, `shortName` 2–6 of `A-Z0-9` | `players` up to 50 `{ name 1–60, jerseyNo? 0–999, role? 1–30 }` (`[]`), `registrationId` (`null`) | |
| `venues` | `name` 3–60, `lat` −90…90, `lng` −180…180, `addressText` 3–200, `capacity` 0–1000000 | `campusZone` ≤ 60 (`""`), `mapsUrl` https (`null`), `sportsHosted` up to 20 labels (`[]`), `photoUrl` https (`null`) | `coordinatesLabel` (from `lat`/`lng`, e.g. `30.3564° N, 76.3647° E`) |

Optional link and URL fields accept `null` to clear them. Renaming a venue also updates
`venueName` on its events, in the same transaction. Registration deadlines are stored here; they
are enforced once registrations move to the server (#110), which will also maintain `slotsTaken`.

### Sport scoring (#114)

`sports/{sportId}.scoring` holds how URJA Admin's scorer portal scores the sport, or `null` when it
isn't set up. `upsertSport` validates it (`src/scoring.ts`) and stores it unchanged:

```json
{
  "counters": [{ "key": "runs", "label": "Runs", "display": "NUMBER", "main": true },
               { "key": "wickets", "label": "Wickets", "display": "NUMBER", "main": false },
               { "key": "balls", "label": "Balls", "display": "OVERS_FROM_BALLS", "main": false }],
  "buttons": [{ "id": "six", "label": "6", "shortcut": "6", "effects": [{ "counter": "runs", "delta": 6 }, { "counter": "balls", "delta": 1 }] }],
  "scoreTemplate": "{runs}/{wickets} ({balls:overs})"
}
```

| Part | Rules |
|---|---|
| `counters` | 1–6; `key` starts with a letter, then `a-z0-9_`, up to 20 characters, unique; `label` 1–20; `display` `NUMBER`, `OVERS_FROM_BALLS` or `GAMES`; exactly one `main` |
| `buttons` | 1–12; `id` 1–20 of `a-z0-9_-`, unique; `label` 1–12; `shortcut` optional, one lowercase letter or digit, unique; `effects` 1–4, each naming a counter with a whole `delta` from −10 to 10, not 0 |
| `scoreTemplate` | 1–60 characters; `{key}` or `{key:overs}` placeholders that name counters; with every counter at 999 it must render in at most 32 characters |

A refusal is `invalid-argument` with `details.field` (e.g. `scoring.buttons[3].effects[0].counter`)
and a stable `details.reason`: `SCORING_INVALID`, `COUNTER_COUNT`, `DUPLICATE_COUNTER`,
`MAIN_COUNTER`, `BUTTON_COUNT`, `DUPLICATE_BUTTON`, `DUPLICATE_SHORTCUT`, `UNKNOWN_COUNTER`,
`TEMPLATE_UNKNOWN_COUNTER` or `TEMPLATE_TOO_LONG`.

While any match with that `sportId` is `LIVE`, changing `scoring` is refused with
`failed-precondition` and `details.reason: SPORT_LIVE`. Other sport fields can still change.

There are no scoring presets: the owner enters each sport's scoring through URJA Admin. The tests'
scoring definitions live in `test/fixtures/scoring.ts`; `seed:catalog` puts them on the sample
sports in the emulator (build first).

### Sample catalogue (emulator only)

`npm run seed:catalog` writes the app's demo catalogue to the Firestore emulator:
- 11 sports, 9 events, 10 colleges, 12 teams (the sides of the demo matches that have an event) and
  6 venues
- every document is `isSample: true` and `published: true`
- event slot counts and venue coordinates are the demo values, not real ones

It is a test helper (see "Seed helpers"). Running it again overwrites the same documents.

## Fest settings and content (#106)

Seven collections hold what the Users app hard-codes today (spec §5.1–5.5). Clients never write
them. Signed-in users may read a document only when `published == true`, so queries must filter on
it.

| Collection | Callable | Fields (required in **bold**) |
|---|---|---|
| `festConfig/current` (the only ID) | `upsertFestConfig` | **`editionLabel`** 1–40, **`hostInstitution`** 1–80, **`festStartAt`** < **`festEndAt`** (ISO-8601 with a zone), `timezone` (`Asia/Kolkata`), **`days`**: 1–30 of `{ dayNumber, date "YYYY-MM-DD", era }`, numbered 1, 2, 3… on consecutive dates inside the fest window (IST), `minAppVersion` `{ android?, ios? }` or `null` (not fact-checked) |
| `eraContent/{aadi\|virasat\|udaan\|vijay}` | `upsertEraContent` | **`heroTitle`** 1–60 (line breaks allowed), `heroMatchId` → `matches`, `heroVenueText` ≤ 80, `heroKickoffText` ≤ 40 (venue and kickoff only without a match), **`primaryCta`** `TICKET`\|`WATCH_LIVE`\|`PREDICT`\|`NONE`, `rewardText` ≤ 40, `keyMoments` up to 6 `{ label ≤ 16, iconKey }` |
| `heritageSports/{id}` | `upsertHeritageSport` | **`era`** `AADI`\|`VIRASAT`, **`name`** 2–40, `traditionalTitle`, `period`, `originRegion` ≤ 60, **`summary`** ≤ 240, `historyStory`, `howItIsPlayed` ≤ 1500, **`urjaFormatAndRules`** 1–10 items ≤ 200, **`iconKey`**, `linkedSportId` → `sports` |
| `legends/{id}` | `upsertLegend` | **`name`** 2–60, **`sport`** 2–40, `eraYears` ≤ 40, **`headline`** ≤ 60, **`story`** ≤ 1200, **`keyStats`** 1–6 items ≤ 80, `quote` ≤ 200, **`imageDescription`** ≤ 200, `imageUrl` https, `era` |
| `pastEditions/{year}` | `upsertPastEdition` | **`year`** (equal to the ID), `tagline` ≤ 120, `championCollegeId` / `runnerUpCollegeId` → `colleges`, `collegesCount`, `athletesCount`, `highlights` up to 10 ≤ 200 |
| `udaanMilestones/{id}` | `upsertUdaanMilestone` | **`year`** text ≤ 20, **`title`** ≤ 80, **`detail`** ≤ 400 |
| `futureChampions/{id}` | `upsertFutureChampion` | **`name`** ≤ 60, **`discipline`** ≤ 40, `badge` ≤ 30, **`achievement`** ≤ 300 |

The upserts work like the catalogue's (owner or organiser; `{ id, platform, reason?, ...fields }`;
create or merge; audited; `published`, `isSample` and `sortOrder` on every document).

**Fact check (second person).**
- The server records `contentEditedBy` and adds 1 to `contentVersion` whenever a content field or
  `isSample` changes, and clears `factCheckedBy` / `factCheckedAt`. A changed document needs a new
  check. `published` and `sortOrder` aren't content, and neither is `festConfig.minAppVersion`:
  changing it keeps published fest settings live.
- `factCheckContent({ collection, id, contentVersion, platform, reason? })` (owner or organiser)
  records the caller as the checker of the version they read. `contentVersion` comes from
  `listContent`; if the document has changed since, it's refused (`failed-precondition`,
  `details.reason: STALE`, with the current `details.contentVersion`). The last content editor is
  refused (`SAME_PERSON`).
- `published: true` is refused with `failed-precondition` and `details.reason: NOT_FACT_CHECKED`
  unless `factCheckedBy` is set and differs from `contentEditedBy`. So editing published content
  means unpublishing it in the same call, then re-checking it.
- All four fields are server-owned; sending one is refused.

`listContent({ collection? })` (owner or organiser) returns every document, drafts included, with
these fields.

`npm run seed:content` (see "Seed helpers") writes the demo content
(`test-support/sample-content.json`, extracted from `DemoUrjaRepository`) plus `festConfig/current` and the four era cards to the emulator. Everything
is `isSample: true`, published and marked fact-checked by the seed. The era cards all offer +150 for
check-in, the real rule.

## Local checks

Run `npm test` from this package. It builds the functions and runs handler and Firestore rule tests
against the local Firestore and Auth emulators; it does not deploy to or require credentials for
production.
