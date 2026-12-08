# Ticket: #93 — [UDAAN] Load fixtures from the server instead of demo matches

## Summary

Signed-in Google athletes now see the organisers' fixtures from the `getMatches` callable instead of the 8 demo matches. `FirebaseUrjaRepository.getInitialMatches()` calls the callable through the new `dev.gitlive:firebase-functions` dependency and maps the response to `FestMatch`.

The store loads matches per session:
- a server session calls the server;
- the demo account gets demo matches;
- signing out clears them.

A failed or empty load shows an error with Retry, or "No fixtures published yet". It never shows demo matches.

On the server, `getMatches` now returns `kickoffAt` as epoch milliseconds. The app computes the countdown and "Locked at" text from it, falling back to the stored labels when it's missing. In a server session, the demo-only match actions do nothing:
- the demo lock;
- the simulated final result;
- the fake score ticker.

Two scope additions agreed at kickoff:
- a sample fixture seed script for the emulator;
- debug-only, opt-in emulator wiring for Android and iOS.

A build check stops a release build from ever pointing at the emulators. Nothing was deployed.

## Files changed

### Backend (`functions/`)
- `src/matches.ts`: `readMatch` reads an optional `kickoffAt` (Firestore Timestamp or epoch millis) and returns it as epoch millis. Any other value is a `data-loss` error.
- `test/matches.test.ts`: covers `kickoffAt` as a Timestamp, as millis and absent, and rejects a string, a negative number and a non-integer.
- `scripts/seed-matches.mjs` (new): writes 5 sample fixtures to the Firestore emulator.
  - IDs start with `sample_`; stages end in "(Sample)".
  - Kickoffs are relative to now: 1 LIVE, 3 upcoming over days 1–3, 1 completed.
  - Refuses to run without `FIRESTORE_EMULATOR_HOST`, and replaces only `sample_*` documents.
- `package.json`: a `seed:matches` script.
- `README.md`: documents `kickoffAt` and the seed script.

### Cloud Functions client
- `gradle/libs.versions.toml`, `shared/build.gradle.kts`: add `dev.gitlive:firebase-functions` (ref `firebase-kotlin-sdk`), plus `com.google.firebase:firebase-functions` for Android.
- `iosApp/iosApp.xcodeproj/project.pbxproj`: adds the `FirebaseFunctions` product from `firebase-ios-sdk`.
- `iosApp/KotlinMultiplatformLinkedPackage/` (`Package.swift` + new `subpackages/dev_gitlive_firebase_functions_3_0_0_rc1/`): the linkage subpackage for the new module. Written by hand to mirror the Firestore one, not generated on a Mac (see Deviations).

### Emulator wiring (debug only)
- `shared/.../data/FirebaseEmulators.kt` (new):
  - `hostFor(isDebugBuild, configuredHost)` returns a host only for a debug build with one configured.
  - `connect(...)` points Auth (9099), Firestore (8080) and Functions (5001) at that host, once per process.
- `androidApp/build.gradle.kts`:
  - The debug `BuildConfig.FIREBASE_EMULATOR_HOST` comes from `urja.emulatorHost` in `local.properties` and is empty by default. The host is checked to be a plain host name or IP.
  - The release value is always `""`.
  - Turns on `buildConfig`.
  - New `verifyReleaseBackend` task: reads the generated release `BuildConfig` and fails if it has an emulator host. Wired into `check`.
- `androidApp/src/main/kotlin/.../UrjaApplication.kt` (new), `src/main/AndroidManifest.xml`: an `Application` class that connects to the emulators before anything uses Firebase.
- `androidApp/src/debug/AndroidManifest.xml`, `src/debug/res/xml/network_security_config_debug.xml` (new): allow cleartext HTTP in debug builds only, so the app can reach the emulators.
- `iosApp/iosApp/iOSApp.swift`: inside `#if DEBUG`, reads `URJA_EMULATOR_HOST` from the scheme environment and calls `FirebaseEmulators.shared.connect`, right after `FirebaseApp.configure()`.
- `.github/workflows/ci.yml`: the Android test step also runs `:androidApp:verifyReleaseBackend`.

### Data and state (`shared/src/commonMain/...`)
- `data/FixtureMapping.kt` (new):
  - `FixtureListDto` / `FixtureDto` / `BonusQuestionDto` for the callable's response.
  - `toFestMatch()` skips fixtures whose status the app doesn't know, and drops bonus questions of an unknown kind.
  - `toFestMatches()` orders by day, then kickoff (untimed fixtures last), then ID.
- `data/Repositories.kt`: `MatchRepository.servesServerFixtures` (default `false`).
- `data/FirebaseUrjaRepository.kt`: `servesServerFixtures = true`. `getInitialMatches()` calls `getMatches` with a 20 s timeout and throws on failure, with no demo fallback.
- `model/UrjaModels.kt`: `FestMatch.kickoffAtMillis: Long? = null`.
- `util/MatchTiming.kt` (new), pure functions:
  - `countdownText`: "Starts in 2h 15m" / "Starts in 45m" / "Starts in 3d 4h" / "Starting now", "LIVE NOW", "COMPLETED".
  - `lockedAtText`: "Locked at 03:30 PM" in local time once the match is live or completed.
  - `startsIn`, `clockText`.
  - Each falls back to the stored labels when `kickoffAtMillis` is null.
- `util/Clock.kt` (common + Android + iOS): `localUtcOffsetMinutes(atMillis)`, the device's UTC offset with daylight saving, for the lock time.
- `state/UrjaAppStore.kt`:
  - New state and actions: `matchesLoad` (`Idle` / `Loading` / `Ready` / `Error`), `isServerSession`, `loadMatches()`, `retryMatches()`, `nextPredictableMatch`.
  - Session handling:
    - a Google sign-in or session restore on a server-backed store loads from the server;
    - the demo sign-in loads demo matches through `demoMatchRepo`;
    - sign-out clears server matches;
    - a generation counter drops responses that belong to an earlier session.
  - `loadInitialData()` loads matches up front only on a demo-only store.
  - In a server session, `tickLiveMatches`, `startUpcomingMatchForDemo` and `finalizeMatchAndAutoGrade` return without doing anything.

### UI (`shared/src/commonMain/.../ui/`)
- `components/MatchesLoadState.kt` (new): the shared loading / error-with-Retry / "No fixtures published yet" states, announced to screen readers through polite live regions. Also `rememberNowMillis()`, which ticks every 30 s for countdowns.
- `screens/ScheduleScreen.kt`:
  - Shows the load states.
  - Falls back to the first day with fixtures when day 2 doesn't exist.
  - Upcoming cards with `kickoffAt` show the live countdown.
- `screens/MatchDetailScreen.kt`:
  - While fixtures load, shows loading or the error instead of "Match not found", so a notification tap during the load works.
  - New "Starts" row and, once locked, a "Predictions: Locked at …" row.
- `screens/LiveScreen.kt`: shows the loading and error states.
- `screens/HomeScreen.kt`:
  - Shows the loading and error states.
  - The prediction card uses `store.nextPredictableMatch` instead of `"m_foot_up"`.
  - The ticker is hidden when there are no matches.
- `screens/EraDetailScreen.kt`, `screens/RewardsScreen.kt`: "Predict" opens `nextPredictableMatch` instead of falling back to `"m_bball_up"`, and is disabled when nothing is upcoming.

### Tests
- `shared/src/commonTest/.../MatchFixturesTest.kt` (new), 13 tests:
  - mapping, unknown status and bonus kind, ordering;
  - the countdown and "Starts in" wording, fallback labels, local lock time at UTC+5:30 and UTC−5;
  - store behaviour with a fake server repository:
    - exactly the server fixtures load;
    - a failure shows the error with no demo matches, and Retry recovers;
    - an empty list stays empty;
    - the demo account keeps demo matches and never calls the server;
    - sign-out clears the fixtures;
    - the demo-only actions do nothing in a server session.
  - `FirebaseEmulators.hostFor`.

### Docs
- `README.md`: a new "Local Firebase emulators (debug builds)" section. The demo walkthrough now says the demo lock and simulated result work only on the demo account.
- `CLAUDE.md`: the same walkthrough change, and a "Server fixtures (#93)" note.

## How to test

1. Run the automated checks:
   - `npm --prefix functions test` (needs Java for the emulators).
   - `./gradlew :shared:testAndroidHostTest :androidApp:verifyReleaseBackend`
2. Start the emulators from the repo root:
   - `npm --prefix functions run build`
   - `firebase emulators:start --only auth,firestore,functions --project urja-sports-fest`. This is the app's project ID, so its calls reach the emulated `getMatches`. Nothing touches production while Auth, Firestore and Functions are all emulated.
3. Load the sample fixtures: `FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 GCLOUD_PROJECT=urja-sports-fest npm --prefix functions run seed:matches`
4. Point the debug app at the emulators:
   - **Android phone over USB:** add `urja.emulatorHost=127.0.0.1` to `local.properties`, run `adb reverse tcp:9099 tcp:9099`, then the same for 8080 and 5001.
   - **Android emulator:** use `urja.emulatorHost=10.0.2.2` instead.
   - Then run `./gradlew :androidApp:assembleDebug` and install it.
   - If the phone was signed in to the live project, clear the app's data first. Otherwise the saved sign-in fails against the Auth emulator and the app stays on the boot screen.
5. Sign in with Google and fill in the profile form.
   - **Expect:** Schedule shows exactly the 5 `sample_*` fixtures (3 on day 1 in kickoff order, 1 on day 2, 1 on day 3), and upcoming cards count down.
6. Simulate a notification tap: `adb shell am start -n com.khetantechnologies.urja/.MainActivity --es matchId sample_football_soon`.
   - **Expect:** that match's detail screen. Repeat after `am force-stop` to test a cold start.
7. Test the error state: `adb reverse --remove tcp:5001`, then restart the app.
   - **Expect:** "Couldn't load the fixtures…" with Retry and no demo matches.
   - Restore the route and tap Retry. **Expect:** the fixtures load.
8. Remove `urja.emulatorHost` from `local.properties` when done.

## Acceptance criteria

- [x] **Met:** a signed-in Firebase user sees exactly the fixtures in `matches/*` (emulator seed), ordered and grouped as today. Checked on a Galaxy A15 against the emulators with the 5 sample fixtures. Grouping is by `dayNumber` as before; within a day, fixtures are now ordered by kickoff (see Deviations).
- [x] **Met:** tapping a match push opens that match's detail screen. Checked on the phone by sending the push's `matchId` extra to `MainActivity`, both with the app open and from a cold start. A real FCM push wasn't sent, because the emulators can't send one.
- [x] **Met:** a failed load shows an error with Retry, and demo matches never appear for a Firebase user. Checked on the phone by cutting the route to Functions, then Retry recovered. Also covered by unit tests.
- [x] **Met:** the countdown is computed from `kickoffAt`, and the mapping and countdown are unit-tested (`MatchFixturesTest`).
- [x] **Met:** Functions tests cover `kickoffAt` in the `getMatches` response (`test/matches.test.ts`).
- [ ] **iOS not checked.** It hasn't been compiled locally (Windows only, no Mac). CI's `iOS build and test` is the first check of the Kotlin/Native code, the `FirebaseFunctions` package and the hand-written linkage subpackage.

## Deviations / decisions

- **Emulator wiring and seed script added** (agreed with the PO at kickoff). Opt-in: a debug build uses the real backend unless a host is set.
- **Release check is a Gradle task, not a unit test.** AGP 9 creates unit-test tasks only for the debug build type, so `verifyReleaseBackend` reads the generated release `BuildConfig` instead. It was confirmed to fail when a release host is set.
- **Linkage subpackage written by hand.** No Mac was available to run `integrateLinkagePackage`. The new subpackage copies the generated Firestore one with the product name changed. If CI's `kmp-linkage-patch` artifact differs, commit the artifact over it.
- **Where the countdown shows** (PO's choice at kickoff): the schedule cards and Match Detail ("Starts", "Predictions: Locked at …"). Before this ticket, no screen showed `countdownLabel` or `lockedAtLabel`.
- **Demo actions guarded, not removed.** No screen calls `startUpcomingMatchForDemo` or `finalizeMatchAndAutoGrade`, and `tickLiveMatches` has no callers either. They now do nothing in a server session and still work for the demo account and its tests.
- **Hard-coded demo IDs replaced.** `"m_foot_up"` and `"m_bball_up"` became `nextPredictableMatch`: the earliest match that can still be predicted, by day and then kickoff. For the demo account, Home's prediction card now shows that match rather than always the football fixture.
- **Order within a day.** Fixtures sort by day, then `kickoffAt`, then ID, because `getMatches` returns them in document-ID order.
- **Unknown values are skipped.** A fixture with a status the app doesn't know, or a bonus question of an unknown kind, is dropped rather than guessed.
- **Home ticker hidden when there are no matches.** Found during the phone test: it drew an empty frame.

## Open questions / follow-ups

- **iOS:** needs CI's `iOS build and test` and a run on the Simulator or an iPhone with `URJA_EMULATOR_HOST` set.
- **Refreshing fixtures:** they load once per session. Refreshing on resume and live score updates belong to #94, which builds on this.
- **#86 (check-in)** can reuse the `firebase-functions` dependency and the `FirebaseEmulators` wiring added here.
- **Release builds** use cleartext-blocked defaults. Only debug builds include the network security config.
