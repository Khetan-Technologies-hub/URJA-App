# Handoff — Ticket #86

**Ticket:** #86 — [VIJAY] Check in at the venue with GPS and claim points after the stay
**Branch:** `ticket-86-gps-checkin` (base `main`; #85 and #67 are merged)

## Summary

Venue check-in now runs on the server (#85) for signed-in athletes. The check-in screen reads its state from `getVenueCheckIn` when it opens and whenever the app resumes. Every state comes from the server; the only device work is one GPS fix per step.

| State | Shows | Action |
|---|---|---|
| Loading | Spinner and "Checking your check-in…" | none |
| `NOT_OPEN` | "Check-in isn't open for this match yet." | none |
| `AVAILABLE` | "Stay at least N min to earn +150.", then a one-line rationale for the location permission | **Start check-in** |
| `PENDING` | "Checked in at hh:mm AM", then a countdown to the server's `claimableAt` | **Claim +150**, enabled when the countdown ends |
| `VERIFIED` | "Verified · +150 earned" | none |
| `EXPIRED` | "This check-in has expired." | none |

- **Start / Claim:**
  - ask for location if it was never asked;
  - take one fix (20 s timeout);
  - call `startVenueCheckIn` / `claimVenueCheckIn`.
- **Errors show inline:**
  - permission denied → **Open Settings**;
  - no fix or offline → **Retry**;
  - each of the 12 reason codes → its own sentence. `OUTSIDE_RADIUS` gives the distance and radius.
- **Points:** after the server reports VERIFIED, Rewards gets exactly one `checkin_{matchId}` ATTENDANCE entry (+150), however often the state is read.
- **Removed:**
  - the app's local status, limit, geofence and points logic (`submitVenueCheckIn`);
  - the seeded fake check-ins;
  - the Scan Ground QR sheet's hard-coded `m_cric_live` / 22 m submission. The sheet now opens the check-in screen for the current LIVE match (#67), and is disabled when nothing is live.

## Files changed

**Shared — `shared/src/commonMain/.../`**
- `location/DeviceLocation.kt` (new): `LocationFix`, `LocationPermission`, the `DeviceLocation` interface (`permissionState`, `requestPermission`, `currentFix` with a 20 s timeout, `openSettings`), and `expect fun platformDeviceLocation()`.
- `data/CheckIn.kt` (new):
  - `CheckInPhase`, `CheckInSnapshot`, a sealed `CheckInError`, `CheckInException` and the `CheckInRepository` interface;
  - wire DTOs, `checkInErrorFrom(code, details)` (reason first, then code; numbers read from Android or iOS details);
  - `CheckInStrings`: every user-facing check-in string in one object, ready for translation.
- `data/FirebaseUrjaRepository.kt`: implements `CheckInRepository` with the three #85 callables.
- `state/UrjaAppStore.kt`:
  - `checkInViews` / `checkInState(matchId)`, `canCheckIn`, `refreshCheckIn`, `startCheckIn`, `claimCheckIn`; the suspend `…Now` versions are for tests;
  - `CheckInView` and `CheckInAction`;
  - `recordCheckInPoints` (idempotent ledger entry);
  - new constructor parameters `checkInRepo` and `deviceLocation`;
  - removed `submitVenueCheckIn`, the `checkIns` map and its seed; `UserState.checkIns` is now always saved empty.
- `ui/screens/VenueCheckInScreen.kt`: rewritten with the states above, from `PaperKit` components and theme tokens.
  - The countdown ticks once a second from server times.
  - Status and error lines are polite live regions; the countdown announces only when it reaches "You can claim your points now."
- `ui/screens/Modals.kt`: `CheckInSheet` becomes "Venue Check-In" with **Open check-in**; it submits nothing.

**Android**
- `shared/src/androidMain/.../location/DeviceLocation.android.kt` (new):
  - `LocationManager.getCurrentLocation` on API 30+, `requestSingleUpdate` below;
  - `isMock` from `Location.isMock` (API 31+) or `isFromMockProvider`;
  - `AndroidLocationBridge` connects to the Activity's permission launcher;
  - "never asked" vs "denied for good" uses a remembered flag plus `shouldShowRequestPermissionRationale`.
- `androidApp/.../AndroidManifest.xml`: `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION`.
- `androidApp/.../MainActivity.kt`: a `RequestMultiplePermissions` launcher wired to the bridge.

**iOS**
- `shared/src/iosMain/.../location/DeviceLocation.ios.kt` (new): one-shot when-in-use `CLLocationManager` on the main thread; `isMock` is always false. **Not compiled here** (no Mac).
- `Info.plist` already says "URJA uses your location to verify that you are at the event venue." I kept that wording.

**Tests — `shared/src/commonTest/.../`**
- `VenueCheckInTest.kt` (new, 8 tests, fake `CheckInRepository` and fake `DeviceLocation`):
  - available → start (one permission prompt) → pending with the server's `claimableAt` → claim → verified, with one ledger entry after repeated refreshes and no credit before verification;
  - permission denied sends nothing and doesn't prompt again;
  - no fix → location unavailable with Retry;
  - an `OUTSIDE_RADIUS` refusal keeps the state and shows distance and radius;
  - all 12 reason codes have distinct messages;
  - error mapping, unknown states treated as closed, the countdown text, and sign-out clearing state.
- `UrjaAppLogicTest.kt`: the old local-geofence tests are replaced by "the demo pass can't check in, nothing credited" and "no athlete starts with check-ins".

**Docs:** `CLAUDE.md` replaces the old "Venue Check-In Demo" note.

## How to test

1. `./gradlew :shared:testAndroidHostTest` and `./gradlew :androidApp:assembleDebug` pass. The 200% text layout test covers the new screen.
2. Manual (Android phone or emulator, debug build pointed at the local emulators; README "Local Firebase emulators"):
   - In `functions/`, run `npm run seed:matches` then `npm run seed:checkins`, and start a sample match from URJA Admin.
   - Sign in with Google and open VIJAY → Check-In. It shows AVAILABLE with the minimum stay.
   - Tap **Start check-in**: the rationale line is visible, the system prompt appears; allow it. On an emulator, set the location inside the seeded radius. The screen moves to PENDING with "Checked in at …" and a countdown.
   - After the countdown, tap **Claim +150**. It shows VERIFIED, and Rewards shows one +150 entry. Leave and reopen, or background and resume: still one entry.
   - Deny the permission twice, then tap Start: "Location access is off…" with **Open Settings**.
   - Set the emulator's location far away and tap Start: "You're N m from the venue. Check-in works within R m."

## Acceptance criteria

- [x] **First Start shows the platform prompt, preceded by a one-line rationale; denying shows Open Settings without crashing or looping.** Met in code and shared tests (one prompt, then Settings). The prompt itself was not tried on a device.
- [x] **Inside the radius on a configured LIVE match, Start → PENDING with the server's start time and countdown.** Met in shared tests with a fake server. Not run against the emulator backend on a device.
- [x] **Claim disabled until the countdown ends; claim → VERIFIED; exactly one +150 entry, even after reopening or restarting.** Met. The button is enabled only when `now ≥ claimableAt`; the entry is keyed `checkin_{matchId}` and checked before adding.
- [x] **Each reason code shows its own message; `OUTSIDE_RADIUS` shows distance and radius.** Met (test).
- [x] **Reopening or resuming shows the current server state, and the countdown is correct.** Met: `LaunchedEffect` on open plus `ON_RESUME` call `getVenueCheckIn`, and the countdown is computed from server `claimableAt`. Not checked on a device.
- [x] **`NOT_OPEN` and `EXPIRED` render with no action button.** Met.
- [x] **No hard-coded distance or match ID is submitted, and no new user starts with check-ins.** Met: `submitVenueCheckIn` and the seed are gone, and the sheet only navigates.
- [x] **Shared tests cover the store with fake repository and location.** Met (`VenueCheckInTest`).
- [x] **Release builds don't point at emulator hosts.** Met by the existing `FirebaseEmulators.hostFor` test from #93 (`MatchFixturesTest`); unchanged here.
- [ ] **CI passes, and checked on a real Android phone and an iPhone.** Not met here:
  - CI runs on the PR;
  - **iOS is untested**: there is no Mac, so the iOS location code hasn't even been compiled;
  - Android was not run on a phone.

## Deviations / decisions (made without the Manager)

1. **The demo pass can't check in.** It has no server behind it, and the ticket removes all local crediting. The screen says "Check-in works for signed-in athletes at the venue. The demo pass can't check in." The CLAUDE.md demo walkthrough step was replaced. If the pitch demo needs check-in, it would need a fake server mode; please decide.
2. **A permission denied for good isn't prompted again.** Android can't distinguish "never asked" from "denied for good" by API, so the app remembers that it asked and uses `shouldShowRequestPermissionRationale`. A single refusal still allows one more prompt, as Android itself does.
3. **"Open Settings" opens the app's settings page** on Android (`ACTION_APPLICATION_DETAILS_SETTINGS`) and `UIApplicationOpenSettingsURLString` on iOS.
4. **iOS `isMock` is always false**, as the ticket says. iOS 15's `sourceInformation.isSimulatedBySoftware` could be used later.
5. **The Rewards entry is the app's mirror of the server ledger.** The server's `pointLedgers` entry is the record; the app adds its `checkin_{matchId}` entry only after seeing VERIFIED. Showing the server ledger directly is #102.
6. **Retry placement:** in PENDING and AVAILABLE, the Start/Claim button itself is the retry, so the error card shows no second button. Retry appears on the loading-failure state.
7. **Team and venue names wrap instead of ellipsizing.** The ticket asked for ellipsis, but the existing 200% text test (#84) fails on any clipped text, so wrapping keeps both.
8. **The sheet's old option cards (QR vs GPS) were removed.** QR scanning is out of scope, and showing it as an option would promise something that doesn't exist.

## Open questions

- The ticket is marked "awaiting Product Owner review (Gate 1)". I built it as written.
- Should the demo pass get a simulated check-in for pitches? (Decision 1.)
- iOS needs a build on a Mac. `DeviceLocation.ios.kt` uses `CLLocationManager.authorizationStatus` (iOS 14+) and `requestLocation()`.
