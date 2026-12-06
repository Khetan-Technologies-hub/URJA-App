# #85 [VIJAY] Verify venue check-ins and stay time on the server
Labels: enhancement, P1, era: vijay, area: check-in, area: backend · Milestone: M4 — Live & backend
Status: GitHub issue #85 — awaiting Product Owner review (Gate 1).

Part of #77

> **Status:** awaiting Product Owner review (Gate 1). Manager decisions folded in 6 Dec 2026.
> **Brief:** none yet. Source: PRD scope "Venue check-in with geofence verification"; backlog E4.8 (server attendance verification). App side: #86, which is blocked by this one.

## Story / Why
As an organiser, I want attendance points awarded only to fans who were really at the venue and stayed for the minimum time I set, so that the +150 check-in reward can't be faked from home or by passing through for a moment.

## Context
**How check-in works (Manager decisions, 6 Dec 2026):**
1. **GPS only, decided instantly by the server.** No photo, and no marshal review.
2. **Two steps with a minimum stay.**
   - *Start:* inside the venue radius while the match is LIVE, the server records the start time.
   - *Claim:* once at least `minStayMinutes` has passed by the server clock, a second GPS fix inside the radius earns +150.
   - The app does not track location in between.
3. **Settings are per sport:** latitude, longitude, radius in metres and minimum stay in minutes.
4. **An organiser dashboard will enter these settings, but it doesn't exist yet.** This ticket defines the Firestore format the dashboard will write, and only reads it. Tests use sample data in the emulator. Until a sport has settings, its check-in reports `NOT_OPEN`.
5. **The developer uses the local emulators only.** The Manager deploys functions and rules after merge.
6. **Match IDs:** the app still shows demo matches. Tests seed `matches/*` with the app's demo IDs. Real check-ins in production need the app to load matches from the server (separate ticket, required before release).

**Assumptions for the Product Owner to confirm at Gate 1:**
- A claim is accepted up to **6 hours after start**, even if the match has finished, so a fan who stays to the end isn't penalised.
- Claiming outside the radius is rejected, but the check-in stays open, so the fan can move closer and claim again within the window.
- Changing a sport's `minStayMinutes` affects new starts only. A start keeps the value it began with.

**Current code:**
- `functions/src/index.ts` exports `getMatches`, `publishMatchUpdate`, `deliverMatchNotifications` and `remindUpcomingMatches`. Callables follow the `toHandlerRequest(request.data, auth)` pattern with handlers in their own module (see `functions/src/matches.ts`).
- `matches/{matchId}` (type `MatchRecord` in `matches.ts`) has `sport` as a display name only ("Athletics · 400m") and **no stable sport ID**.
- Tests: `functions/test/*.test.ts` run against the Firestore and Auth emulators via `npm --prefix functions test` (already in CI's `build-and-test` job).
- `firestore.rules`: `pointLedgers/{uid}/transactions/*` are owner-read, no client writes, and nothing writes them yet. Everything not listed is denied.
- `functions/README.md` still documents prediction and points callables that were removed in the 5 Dec rollback. Remove those sections.
- `PointsConfig` in the app: `VENUE_CHECKIN_POINTS = 150`, `MAX_CHECKINS_PER_DAY = 5`. Mirror these as server constants.

## Data contract (new)
| Path | Fields | Written by |
|---|---|---|
| `checkInSites/{sportId}` | `lat` (−90…90), `lng` (−180…180), `radiusMeters` (int 25–2000), `minStayMinutes` (int 0–480), `updatedAt` | Organiser dashboard (future). This ticket only reads it. |
| `matches/{matchId}.sportId` | new **optional** string, for example `athletics_400m` | Organiser tooling (future); seed script now |
| `checkIns/{uid}/matches/{matchId}` | `matchId`, `sportId`, `status` (`PENDING` \| `VERIFIED`), `startedAt`, `startDistanceMeters`, `minStayMinutes` (copied at start), `claimableAt`, `verifiedAt?`, `claimDistanceMeters?`, `pointsAwarded` | This ticket's callables |
| `pointLedgers/{uid}/transactions/checkin_{matchId}` | `source: "ATTENDANCE"`, `pointsDelta: 150`, `title`, `matchId`, `createdAt` | `claimVenueCheckIn` |

A missing or invalid `checkInSites` document (out-of-range values, missing fields) is treated as **not configured**: `NOT_OPEN`, never a crash.

## 🔑 Access & prerequisites
- Node 22 + npm. Run `npm ci --prefix functions`, then `npm --prefix functions test`. The Firebase CLI starts the emulators (`firebase.json` already configures Auth, Firestore and Functions).
- No Firebase project credentials are needed. Do **not** deploy. The Manager deploys after merge.
- Fix input: `{ lat, lng, accuracyMeters, takenAtMillis, isMock }`, as sent by the app.

## Scope
- `functions/src/checkins.ts` with handlers for three `onCall` functions, exported from `index.ts`. In all three, the uid comes from Firebase Auth only (any uid in the request is ignored), and unauthenticated calls are rejected.
  - **`getVenueCheckIn({ matchId })`** returns `{ state, minStayMinutes?, radiusMeters?, startedAtMillis?, claimableAtMillis?, pointsAwarded? }`:
    - `state`: `NOT_OPEN` | `AVAILABLE` | `PENDING` | `VERIFIED` | `EXPIRED`
    - `NOT_OPEN` when the match isn't LIVE and there's no record, or when the match has no `sportId` or valid site settings
  - **`startVenueCheckIn({ matchId, fix })`:**
    - Requires a LIVE match, valid site settings, and no existing VERIFIED record.
    - Validates the fix, then computes the haversine distance on the server.
    - Inside the radius: creates a PENDING record, with `claimableAt = startedAt + minStayMinutes`.
    - Outside the radius: rejects with the distance and radius, and writes nothing.
    - If a PENDING record already exists, returns it unchanged. The timer is never reset.
  - **`claimVenueCheckIn({ matchId, fix })`:**
    - Requires a PENDING record, server time ≥ `claimableAt`, and server time ≤ `startedAt + 6 h`.
    - Validates the fix and requires it to be inside the radius.
    - Enforces fewer than 5 VERIFIED check-ins for this user on the current **IST calendar day**.
    - In **one transaction**, sets the record to VERIFIED and writes the `checkin_{matchId}` ledger entry. Running it twice never awards points twice.
- **Fix validation:** reject if `accuracyMeters > 100`, if `takenAtMillis` is more than 2 minutes from server time, if `isMock` is true, or if the coordinates are out of range.
- **Errors:** use `HttpsError` with a stable `details.reason` the app can show:
  - `NOT_LIVE`, `NOT_OPEN`, `ALREADY_VERIFIED`, `NO_START`, `TOO_EARLY`, `WINDOW_EXPIRED`, `DAILY_LIMIT`
  - `OUTSIDE_RADIUS` (with `distanceMeters` and `radiusMeters`)
  - `INACCURATE_FIX`, `STALE_FIX`, `MOCK_LOCATION`, `INVALID_FIX`
- Add `sportId?: string` to `MatchRecord`, with validation if present. It is not returned to clients by `getMatches`, so the current client contract is unchanged.
- **`firestore.rules`:**
  - `checkIns/{uid}/matches/{matchId}`: owner read, no client writes
  - `checkInSites/{sportId}`: no client access (callables use the Admin SDK)
  - Keep the existing `pointLedgers` rule
- `functions/scripts/seed-checkin-sample.mjs`: seeds `checkInSites` (values **marked sample** in a `note` field) and adds `sportId` to demo-ID matches in the emulator. It refuses to run without `FIRESTORE_EMULATOR_HOST`, so it can never touch production.
- `functions/test/checkins.test.ts` and rules tests (see criteria).
- `functions/README.md`: document the data contract, the callables, reason codes, the seed script and the stay rules. Remove the stale prediction and points sections.

## Acceptance Criteria
- [ ] Unauthenticated calls to all three callables return `unauthenticated`. A uid in the request body is ignored.
- [ ] `getVenueCheckIn` returns `NOT_OPEN` for: unknown match, UPCOMING or COMPLETED match without a record, a match without `sportId`, a sport without settings, and invalid settings.
- [ ] Start inside the radius on a LIVE, configured match → PENDING record with the correct `claimableAt`. A repeat start returns the same record without resetting the timer.
- [ ] Start outside the radius → `OUTSIDE_RADIUS` with distance and radius, and nothing written.
- [ ] Each fix rejection (`INACCURATE_FIX`, `STALE_FIX`, `MOCK_LOCATION`, `INVALID_FIX`) is covered on both start and claim.
- [ ] Claim before `claimableAt` → `TOO_EARLY`. Claim after 6 h → `WINDOW_EXPIRED`. Claim without a start → `NO_START`.
- [ ] Claim inside the radius after the stay → VERIFIED + one `checkin_{matchId}` ledger entry of +150, written atomically. A second claim → `ALREADY_VERIFIED`, and still one ledger entry.
- [ ] Claim outside the radius → `OUTSIDE_RADIUS`, and the record stays PENDING.
- [ ] A claim still succeeds after the match has turned COMPLETED, within the 6 h window.
- [ ] The 6th verified claim on the same IST day → `DAILY_LIMIT`. The same user can verify again on the next IST day. Tests control the clock; they never wait for real time.
- [ ] `minStayMinutes = 0` lets a claim succeed immediately after start.
- [ ] Rules tests: clients can't read or write `checkInSites`, can't write `checkIns` or `pointLedgers`, and can read only their own `checkIns` and ledger.
- [ ] The seed script refuses to run without the emulator.
- [ ] `npm --prefix functions test` passes locally and in CI (`build-and-test`). Nothing is deployed.

## Out of scope
- The app side: location, UI and calling these functions (#86).
- The organiser dashboard and any callable that writes `checkInSites`.
- Photo proof, marshal review, App Check, and background location.
- Moving the app from demo matches to server fixtures.
- Real coordinates (organisers supply them through the dashboard).

## Dependencies
none. #86 (app) depends on this one.

## References
- `docs/PRD.md` (scope: venue check-in with geofence verification)
- `docs/BACKLOG.md` E4.7, E4.8
- `functions/README.md`, `functions/src/matches.ts` (callable and test patterns)
- Epic #77

## Platforms
Backend only.

## Kickoff prompt
`/start-ticket <#>`
