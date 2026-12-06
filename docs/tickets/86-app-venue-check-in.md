# #86 [VIJAY] Check in at the venue with GPS and claim points after the stay
Labels: enhancement, P1, era: vijay, area: check-in, blocked · Milestone: M4 — Live & backend
Status: GitHub issue #86 — awaiting Product Owner review (Gate 1).

Part of #77

> **Status:** awaiting Product Owner review (Gate 1). Blocked by #85.
> **Brief:** none yet. Source: PRD scope "Venue check-in with geofence verification"; backlog E4.7. Server side: #85.

## Story / Why
As a fan at a live match, I want to check in when I arrive and claim my +150 points once I've stayed the organiser's minimum time, so that being there in person is rewarded. Today the check-in screen's button does nothing, the offline sheet fakes a 22 m distance, and the app credits points itself.

## Context
**How check-in works (Manager decisions, 6 Dec 2026; details in #85):**
- GPS only. The server decides.
- Two steps:
  - **Start:** inside the venue radius while the match is LIVE.
  - **Claim:** after the sport's minimum stay, with a second fix inside the radius. The app does **not** track location in between.
- The radius and minimum stay are set per sport by organisers (future dashboard). Until a sport has settings, the server reports `NOT_OPEN`.
- The app reads everything from three callables: `getVenueCheckIn`, `startVenueCheckIn` and `claimVenueCheckIn`. Errors carry a stable `details.reason`: `NOT_LIVE`, `NOT_OPEN`, `ALREADY_VERIFIED`, `NO_START`, `TOO_EARLY`, `WINDOW_EXPIRED`, `DAILY_LIMIT`, `OUTSIDE_RADIUS` (+ `distanceMeters`, `radiusMeters`), `INACCURATE_FIX`, `STALE_FIX`, `MOCK_LOCATION`, `INVALID_FIX`.
- The developer tests against the local emulators. The Manager deploys.
- The app still shows demo matches, which the server only knows through the emulator seed. That's fine for this ticket; real use needs the server-fixtures ticket before release.
- Design: no new mockups. Build the states from the existing `PaperKit` components and `UrjaTheme` tokens, matching the current check-in screen.

**Current code** (paths under `shared/src/commonMain/kotlin/com/khetantechnologies/urja/`):
- `ui/screens/VenueCheckInScreen.kt:88–92`: the **Verify Check-In** `PrimaryButton` has `onClick = { }`. Its copy says "GPS + photo verification required"; change it to GPS only.
- `ui/screens/Modals.kt:174–292` `CheckInSheet` (Rewards → "Scan Ground QR"): submits `matchId = "m_cric_live"`, `distanceMeters = 22`.
- `state/UrjaAppStore.kt:967–1030` `submitVenueCheckIn()`: checks the match status, limits, geofence and points locally. Lines ~225–245 seed fake check-ins (`m_hockey_done`, `m_kab_live`) into every user.
- `data/Repositories.kt`, `data/FirebaseUrjaRepository.kt`: no Cloud Functions client today. Firebase Kotlin libraries are `dev.gitlive:*` 3.0.0-rc1 (`gradle/libs.versions.toml`).
- `model/UrjaModels.kt`: `CheckInStatus` (PENDING, VERIFIED, DECLINED), `VenueCheckInRecord`, `PointsConfig.VENUE_CHECKIN_POINTS = 150`.
- Android declares no location permission. iOS `Info.plist` already has `NSLocationWhenInUseUsageDescription`; review its wording.
- #67 adds the shared "current LIVE match" selector. Use it for the Scan Ground QR path.

## 🔑 Access & prerequisites
- JDK 21, Android Studio, Node 22 + Firebase CLI (to run the emulators with the #85 functions and seed data: `functions/scripts/seed-checkin-sample.mjs`).
- **Point the app at the emulators in debug builds only** (Auth, Firestore and Functions hosts from `firebase.json`). Release builds must never use emulator hosts.
- **iOS needs a Mac with Xcode 26+.** Without one, rely on CI's `iOS build and test` and name iOS as untested in the PR.
- **Adding `dev.gitlive:firebase-functions` changes the Swift packages:**
  1. Add the `FirebaseFunctions` product to `iosApp.xcodeproj` (package `firebase-ios-sdk`).
  2. Regenerate the linkage package on a Mac: `XCODEPROJ_PATH="$PWD/iosApp/iosApp.xcodeproj" ./gradlew :shared:integrateLinkagePackage`. Or download the `kmp-linkage-patch` artifact from the CI run and commit it (see README "iOS CI").
- No credentials are needed. Never commit API keys or tokens.

## Scope
- **Dependency:** `dev.gitlive:firebase-functions` (version ref `firebase-kotlin-sdk`), plus the iOS steps above.
- **Repository:** `CheckInRepository` in `data/Repositories.kt`, implemented in `FirebaseUrjaRepository.kt`, with `status(matchId)`, `start(matchId, fix)` and `claim(matchId, fix)`. Map callable errors to a sealed `CheckInError` using `details.reason`.
- **Location:** `expect`/`actual` `DeviceLocation` with `permissionState()`, `requestPermission()` and `currentFix(): LocationFix?` (`lat`, `lng`, `accuracyMeters`, `takenAtMillis`, `isMock`). It takes one fix with a 20 s timeout.
  - **Android:** `ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION` in the manifest, requested at the point of use. `isMock` from `Location.isMock` (API 31+) or `isFromMockProvider`.
  - **iOS:** `CLLocationManager` when-in-use, one-shot. `isMock = false`.
- **Store:** `UrjaAppStore` gets `checkInState(matchId)`, `startCheckIn(matchId)` and `claimCheckIn(matchId)`.
  - Remove the local status, limit, geofence and points logic in `submitVenueCheckIn()`. Remove the seeded fake check-ins.
  - After a verified claim, add one `ATTENDANCE` `PointTransaction` (+150, id `checkin_{matchId}`) only if it isn't already in the list.
- **`VenueCheckInScreen` states**, refreshed from `getVenueCheckIn` when the screen opens and when the app resumes:
  | State | Shows | Action |
  |---|---|---|
  | Loading | Spinner | none |
  | `NOT_OPEN` | "Check-in isn't open for this match yet." | none |
  | `AVAILABLE` | Minimum stay: "Stay at least N min to earn +150." | **Start check-in** |
  | `PENDING` | "Checked in at 6:40 PM" + countdown to `claimableAt`, from server times | **Claim +150**, enabled when the countdown reaches zero |
  | `VERIFIED` | "Verified · +150 earned" | none |
  | `EXPIRED` | "This check-in has expired." | none |
- **Errors** are shown inline:
  - **Permission denied:** an "Open Settings" link
  - **Location unavailable / timeout:** **Retry**
  - **Network:** **Retry**
  - **Each reason code:** a plain-language message, for example `OUTSIDE_RADIUS` → "You're 420 m from the venue. Check-in works within 150 m."
- **`CheckInSheet`** ("Scan Ground QR") navigates to `VenueCheckIn` for the current LIVE match (from #67), and is disabled when there is none. It no longer submits anything.
- **Strings:** all new user-facing text lives in one strings file or object, ready for translation.

## Acceptance Criteria
- [ ] First tap on **Start check-in** shows the platform permission prompt, preceded by a one-line rationale. Denying it shows the "Open Settings" state, and the app doesn't crash or loop.
- [ ] Inside the radius on a configured LIVE match (emulator seed), Start → PENDING with the correct server start time and countdown.
- [ ] Claim is disabled until the countdown ends. Claiming inside the radius → VERIFIED, and Rewards shows exactly one +150 check-in entry, even after reopening the screen or restarting the app.
- [ ] Each reason code shows its own message. `OUTSIDE_RADIUS` shows the distance and radius.
- [ ] Leaving and reopening the screen, or backgrounding and resuming the app, shows the current state from the server, and the countdown is correct.
- [ ] `NOT_OPEN` and `EXPIRED` states render with no action button.
- [ ] No code path submits a hard-coded distance or match ID, and no new user starts with check-ins.
- [ ] Shared tests cover the store using a fake `CheckInRepository` and fake `DeviceLocation`: available → start → pending → claim → verified; each error; idempotent ledger entry; no local crediting.
- [ ] Release builds don't point at emulator hosts. Checked by a test or a build-config assertion.
- [ ] CI passes (`build-and-test`, `iOS build and test`). Checked on a real Android phone and an iPhone with the emulator backend, or the untested platform is named in the PR.

## 🖼️ UI standards
_(Adapted for this project: Compose Multiplatform shared UI; one light "paper" theme, so there is no dark mode; no desktop target.)_
- [ ] **No new design:** build from existing `PaperKit` components and `UrjaTheme` tokens, with no hard-coded colours or sizes. Match the current check-in screen's layout and type.
- [ ] Use the platform permission dialogs. Don't rebuild them.
- [ ] Edge-to-edge: content stays clear of the status bar, notch, home indicator and Android navigation bar.
- [ ] Responsive on small phones (360 dp), large phones, tablets and landscape. Long venue or team names ellipsize (`…`) rather than clip.
- [ ] Every state above has loading, empty or disabled, and error handling. Buttons show progress and are disabled during calls.
- [ ] Accessibility: the countdown and result are announced politely to screen readers; buttons are at least 48 dp with labels; respect reduce-motion (#81) for the countdown animation, if any.
- [ ] All strings are translation-ready.

## Out of scope
- Background location, geofencing APIs, and periodic pings.
- A "you can claim now" notification (follow-up if wanted).
- Photo proof, marshal review, QR scanning, and App Check.
- The organiser dashboard.
- Moving the app from demo matches to server fixtures.
- Match selection (#67).

## Dependencies
- **#85 (blocking):** callables, data contract, seed script. Labelled `blocked` until it closes.
- #67: LIVE-match selector for the Scan Ground QR path. Either can merge first; whichever lands second reuses the selector.

## References
- `docs/PRD.md`
- `docs/BACKLOG.md` E4.7, E4.8
- #85 (data contract and reason codes)
- `README.md` "iOS CI" (linkage package)
- Epic #77

## Platforms
Both platforms.

## Kickoff prompt
`/start-ticket <#>`
