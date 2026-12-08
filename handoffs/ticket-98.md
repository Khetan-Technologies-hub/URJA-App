# Ticket: #98 — [UDAAN] Add clock text, scorer flags and push throttling to live match updates

Part of #91.

## Summary

`publishMatchUpdate` LIVE updates now accept two optional fields. `clockOrDetail` is live clock or situation text such as "16.4 Ov" or "2nd Half 35:10"; it is trimmed, may be up to 80 characters, and `""` clears it. `notify` is a boolean that defaults to false. A live match accepts new scores, new clock text, or both, so a scorer can post a clock-only update without changing the scores. Starting a match may also set the clock.

`liveMatchFeed/{matchId}` now carries `clockOrDetail` on every write: start, live update and final result.

`deliverMatchNotifications` now sends a live-update push only when the scorer sent `notify: true`. Each match gets at most one such push per `config/notifications.liveUpdateMinIntervalSec`, which defaults to 300 seconds. The "Match is live" and "Final result posted" pushes are unchanged and never throttled.

Backend only. Nothing was deployed.

## Files changed

### Callable
- `functions/src/matches.ts`:
  - `parseUpdate` validates `clockOrDetail` (string, ≤ 80 characters after trimming) and `notify` (boolean).
  - LIVE → LIVE accepts scores, clock text, or both. Fields that aren't sent keep their stored values.
  - `notify: true` on a live match writes a fresh `liveNotifyRequestedAt` server timestamp to the match.
  - All three feed writes include `clockOrDetail`.

### Pushes
- `functions/src/notifications.ts`:
  - `matchNotificationForUpdate` now returns a `MatchNotificationDecision`, which carries a `throttled` flag.
  - A LIVE → LIVE push is chosen only when `liveNotifyRequestedAt` changed between the "before" and "after" documents. A plain score change no longer pushes.
  - The live-update body adds ` · {clockOrDetail}` when there is clock text.
  - New `claimLiveUpdateSlot(firestore, matchId, eventId, now)`. It runs a transaction on `config/notifications` and `notificationThrottle/{matchId}`, refuses inside the interval, and lets a retry of the event that already holds the slot through.
  - New exported constant `DEFAULT_LIVE_UPDATE_MIN_INTERVAL_SEC = 300`.
- `functions/src/index.ts`: for throttled decisions, `deliverMatchNotifications` calls `claimLiveUpdateSlot` before sending. If the slot is refused, it logs `info` and returns.

### Tests
- `functions/test/matches.test.ts`:
  - The two feed-key assertions now expect `clockOrDetail`.
  - New test: clock text reaches `matches` and `liveMatchFeed` (on start, after a score-only update, and on a clock-only update). It checks that 80 characters is accepted, and that 81 characters, a non-string clock, a non-boolean `notify`, and an empty update are rejected.
  - New test: updates written by the real callable produce no push without `notify`, and a push with `notify`. A clock-only update with `notify` also pushes, and a later update without `notify` doesn't reuse the earlier request.
- `functions/test/notifications.test.ts`:
  - `config` and `notificationThrottle` are cleared before each test.
  - The category test now checks that a score change without the marker returns `null`, that a marker change pushes with `throttled: true`, and that a repeated marker doesn't push.
  - New tests: the default 300-second interval (per match, at the boundary, and for a retry of the same event), the interval read from `config/notifications`, and the fallback when the configured value is invalid.

### Docs
- `functions/README.md`: the LIVE `clockOrDetail` / `notify` contract, the feed fields, and a new "Live-update push throttling" section.

## How to test

1. Check out `ticket-98-live-clock-throttle`.
2. Run `npm --prefix functions test`. It needs ports 9099 and 8080 free, so stop any other emulators first. It should report 26 tests passing, 0 failing.
3. Optional manual check on the emulators:
   - Start a fixture with `{ matchId, status: "LIVE", clockOrDetail: "1st Half" }`.
   - Send `{ matchId, status: "LIVE", clockOrDetail: "35:10" }`.
   - Check that `matches/{id}` and `liveMatchFeed/{id}` both show the new clock and the scores haven't changed.

## Acceptance criteria

- [x] **Clock text reaches `matches` and `liveMatchFeed`: met.** Covered by "live updates carry clock text to the match and the live feed".
- [x] **Score changes without `notify` send no push; with `notify` they respect the interval: met.**
  - No push without `notify`: "only live updates sent with notify request a live-update push" and "match transitions select live-score and result categories".
  - Interval: "live-update pushes are limited per match by the default interval" and "live-update push interval comes from config/notifications".
- [x] **Existing match tests still pass: met.** All 26 tests pass. The only existing assertions that changed are the two exact feed-key lists, which now include `clockOrDetail` because the ticket adds it to the feed. In `notifications.test.ts`, the old expectation that a plain score change pushes now expects `null`, which is the behaviour this ticket asks for.
- Definition of done:
  - Tests run against the emulators only.
  - Nothing was deployed.
  - The uid and organizer role still come only from Firebase Auth (`toHandlerRequest` is unchanged).
  - No seed script was added.
  - The README documents the contract.

## Deviations / decisions

These were agreed with the developer before the build:

- **A clock-only update with `notify: true` pushes** (subject to the interval). The body includes the clock.
- **The feed always has `clockOrDetail`.** Start and final-result writes copy the match's current value, so the feed keeps the same fields.
- **A `notify` request inside the interval is dropped and logged** (`logger.info`), not queued for later.
- **How `notify` reaches the trigger.** The trigger only sees the match document, not the callable's request. So the callable writes a fresh `liveNotifyRequestedAt` timestamp for each `notify` request, and the trigger compares it between "before" and "after". A plain `notify: true` field would stay set and fire again on the next update.
- **Throttle state lives in `notificationThrottle/{matchId}`, not on the match.** Writing it to the match would run `deliverMatchNotifications` again. The throttle doc stores `lastEventId`, so a retried trigger event (the trigger has `retry: true`) can still send after a transient FCM failure.
- **`notify` is ignored when starting a match**, because the start push is always sent.
- **An empty LIVE update on a live match** (no scores and no clock) is still rejected with `failed-precondition`, as before.
- Firestore rules are unchanged. The existing catch-all `allow read, write: if false` already denies clients access to `config/*` and `notificationThrottle/*`.

## Open questions / follow-ups

- `config/notifications` is not created by anything. Until an owner sets `liveUpdateMinIntervalSec`, the default of 300 seconds applies. URJA Admin will need a setting or a manual Console edit to change it.
- `scorerUids`-based match assignment (spec §5.9, `scorer` role) is not part of this ticket. Any `organizer: true` account can still update any match.
- The Users app does not read `clockOrDetail` from `liveMatchFeed` yet. That belongs to #94.
- `lastEventText` (proposed in spec §5.10) is not added.
