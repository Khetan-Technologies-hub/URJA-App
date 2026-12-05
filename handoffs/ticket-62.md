# Ticket: #62 — [UDAAN] Show server-driven live scores in the app

## Summary

Firebase-authenticated match data now loads from the `getMatches` callable, while live score snapshots are read from the sanitized `liveMatchFeed` collection. The live scoreboard, match detail, and live stream screens collect updates only while composed, animate score changes, and respect reduced-motion preferences. Stale feed and match-load states remain visible with the last known scores, server update age, and a retry action. Demo scores are explicitly labelled as simulated sample data. Completed matches are refreshed through `getMatches` so official answers are not read from the public feed; demo sessions retain the local simulation.

## Files changed

**Repository and state**
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/Repositories.kt` — defines the live-feed update contract, including server update time.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/FirebaseUrjaRepository.kt` — loads authoritative match records and parses sanitized feed snapshots.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/state/UrjaAppStore.kt` — applies updates, tracks connection/staleness, refreshes completed results, and prevents Firebase users from using demo simulation.

**UI**
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/components/LiveFeedStatusNotice.kt` — presents the sample-data label, loading, load-error, stale-age, and retry states.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/components/PaperKit.kt` — adds score-change animation and reduced-motion-aware live badges.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/screens/LiveScreen.kt` — displays changing scores and owns the live feed while visible.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/screens/MatchDetailScreen.kt` — displays changing detail scores and owns the live feed while visible.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/screens/LiveStreamScreen.kt` — keeps the stream route's score current and surfaces feed status.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/screens/HomeScreen.kt` — labels sample live scores and applies the reduced-motion preference to live badges.
- `shared/src/commonMain/composeResources/values/strings.xml` — adds shared strings for loading, stale, and retry notices.

**Tests**
- `shared/src/commonTest/kotlin/com/khetantechnologies/urja/UrjaAppLogicTest.kt` — covers live updates and server timestamps, stale state, collector cancellation, completed-result refresh, and demo simulation.

## How to test

From the repository root:

1. `.\gradlew.bat :shared:testAndroidHostTest :androidApp:assembleDebug` — passed.
2. `git diff --check` over the ticket files — passed. The repository-wide check still reports a pre-existing trailing blank line in the unrelated `shared/src/commonMain/kotlin/com/khetantechnologies/urja/App.kt`.

No Android device/emulator was available (`adb` is not installed), so runtime visual checks and screenshots were not captured. iOS simulator checks were not run because this environment is Windows.

## Acceptance criteria

- **Met:** Firebase-authenticated sessions load through `getMatches` and do not use demo score simulation.
- **Met:** Feed updates appear on the live scoreboard and match-detail screen; the live stream screen also stays current.
- **Met:** Score changes animate, live indicators pulse, and reduced-motion preferences are respected.
- **Met:** Feed failures keep the last known scores visible with server update age, stale state, and retry.
- **Met:** Screen-scoped collection is cancelled on exit; returning attaches a new Firestore snapshot listener.
- **Met:** Completion triggers an authoritative `getMatches` refresh; the public feed contains no official answers.
- **Met:** Demo simulation remains local and demo sessions skip Firebase feed collection.
- **Met:** Demo scores are explicitly labelled as simulated sample data on the home, live, detail, and stream views.
- **Met:** Loading, empty, and error states have visible user-facing text and the retry action is an accessible button.
- **Met:** Shared tests cover updates, stale/error state, cancellation, completion refresh, and demo behavior.
- **Met:** Shared host tests and Android debug assembly pass. iOS simulator checks are untested in this Windows environment and are named above.

## Deviations / decisions

- Applied the feed to the Live Stream route as well because it displays match scores and should not present stale values as current.
- Used existing UDAAN Compose components and theme tokens; no approved external mockup was provided.

## Open questions / follow-ups

- Run Android and iOS visual checks across the ticket's requested themes, layouts, and font sizes, and attach screenshots when devices/simulators are available.
