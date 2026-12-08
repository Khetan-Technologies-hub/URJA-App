# Ticket: #94 — [UDAAN] Show live scores from the live feed and refresh without restarting

Part of #91.

## Summary

Signed-in athletes now get live scores from `liveMatchFeed` without restarting the app. The listener runs only while a score screen (Home, Live, Schedule or Match Detail) is visible and the app is in the foreground. It is reference-counted, so moving between score screens keeps one listener, and it stops when the last one goes. Each update's status, scores and clock text are merged into `store.matches`. When the feed shows a match finishing, the app re-fetches fixtures once so the official winner and bonus answers arrive, because the feed has no official result. Fixtures also re-fetch quietly on app resume and by pull-to-refresh on Home, Live and Schedule. A failed refresh keeps the matches already on screen. When the feed can't reach the server, the score screens say "Offline · last updated hh:mm", using the newest `updatedAt`. The demo account has no feed and never re-fetches.

## Files changed

### Data
- `shared/.../data/LiveFeed.kt` (new): `LiveFeedUpdate`, `LiveFeedSnapshot` (updates plus a `fromCache` flag), and a pure `mergeLiveFeed`. The merge ignores unknown match IDs, keeps the fixture's clock text when the feed has none, and returns the same list when nothing changed.
- `shared/.../data/Repositories.kt`: `MatchRepository.liveFeed(): Flow<LiveFeedSnapshot>`, which defaults to `emptyFlow()`, so demo data has no feed.
- `shared/.../data/FirebaseUrjaRepository.kt`: `liveFeed()` listens to the whole `liveMatchFeed` collection with metadata changes, and maps each document (status, scores, optional clock, `updatedAt` Timestamp → millis). Documents it can't read are skipped.

### State
- `shared/.../state/UrjaAppStore.kt`:
  - `startLiveFeed()` / `stopLiveFeed()` are reference-counted. The listener runs for server sessions only, and a failed listener marks the scores stale.
  - New state: `liveFeedFromCache`, `lastFeedUpdateMillis`, `isRefreshing`, `isLiveFeedListening`.
  - COMPLETED feed updates trigger one fixtures re-fetch per match.
  - `refreshMatches(userInitiated)` / `refreshMatchesNow()`: a quiet re-fetch with no spinner that keeps the current list on failure. From the error state it acts like Retry. A request made mid-refresh queues exactly one more fetch.
  - Fetched fixtures are re-merged with the latest server feed data, so a refresh can't undo a newer live score.
  - Sign-in and sign-out reset the feed and stop the listener.
  - New `MATCHES_REFRESH_ERROR` message, shown only for a failed pull-to-refresh.

### UI
- `shared/.../ui/components/LiveFeedUi.kt` (new):
  - `LiveFeedEffect`: `LifecycleStartEffect` that starts and stops the feed.
  - `LiveFeedOfflineNote`: shown after the feed has been offline for 3 s, so the short cache-first answer while Firestore connects doesn't flash it.
  - `offlineNoteText`.
  - `MatchesPullToRefresh`: `PullToRefreshBox` for server sessions only.
- `HomeScreen.kt`, `LiveScreen.kt`, `ScheduleScreen.kt`: feed effect, offline note and pull-to-refresh.
- `MatchDetailScreen.kt`: feed effect and offline note.
- `shared/.../App.kt`: the existing `ON_RESUME` hook also calls `store.refreshMatches()`.

### Tests
- `shared/src/commonTest/.../LiveFeedTest.kt` (new, 12 tests):
  - merge rules
  - a score and each status change arriving
  - the one-time official-result fetch
  - the listener's reference counting and stop
  - sign-out clearing the feed
  - the demo account never listening
  - the offline flag and last-updated time
  - a failed listener showing stale scores and restarting on refresh
  - quiet refresh success and failure
  - a refresh not undoing a newer score
  - the offline note text

### Docs
- `CLAUDE.md`: a "Live feed (#94)" line in the demo walkthrough.

## How to test

1. Check out `ticket-94-live-feed`.
2. Run `./gradlew :shared:testAndroidHostTest` and `./gradlew :androidApp:assembleDebug`. Both pass. `LiveFeedTest`: 12 run, 0 failed.
3. On a device against the emulators (README "Local Firebase emulators"):
   - **Use the app's project ID.** Start the emulators with `--project urja-sports-fest`; the functions emulator only answers for the project it was started with. With the demo project ID the app's calls return 404.
   - **Expect real pushes.** Because that isn't a `demo-` project, start and final-result pushes go through real FCM to the registered test device.
   - **Seed and connect.** Seed with `GCLOUD_PROJECT=urja-sports-fest`, set `urja.emulatorHost`, sign in, then open Live.
   - **Publish as an organiser.** Use an emulator user with the `organizer: true` claim, and check each of:
     - a LIVE score update appears in about 3 s
     - an UPCOMING match → LIVE appears on Live
     - COMPLETED shows FINAL on Match Detail, followed by one `getMatches` call
   - **Drop the connection.** "Offline · last updated hh:mm" should appear and the last score should stay. When the connection comes back, the note goes and the missed score arrives.
   - **Pull down on Live.** It should call `getMatches`.

## Acceptance criteria

- [x] **A score published with `publishMatchUpdate` in the emulator appears within seconds on an open Live screen: met.** On an Android phone (Samsung SM-A156E, Android 16) against the emulators: 98/3 → 112/4 with new clock text, visible about 3 s after publishing. Store side covered by `aPublishedScoreAndEachStatusChangeAppearWithoutReloading`.
- [x] **UPCOMING → LIVE → COMPLETED transitions show without restarting: met.**
  - On the phone, an upcoming football fixture appeared on Live ("All Live 2") once started.
  - It updated to 2–1 on Match Detail, then showed FINAL 3–1 when completed. The server log shows one `getMatches` call right after, which is the official-result fetch.
  - Tests: `aPublishedScoreAndEachStatusChangeAppearWithoutReloading`, `aFinishedMatchFetchesItsOfficialResultOnce`.
- [x] **Leaving the screens stops the listener: met.**
  - On the phone, with a temporary log line that isn't committed, the listener:
    - started on Home and stayed on through Home → Live (count 2 → 1)
    - stopped on Rewards and stayed off on Profile
    - restarted on Schedule
    - stopped when the app went to the background, and restarted on return
  - Tests: `theListenerRunsOnlyWhileAScoreScreenIsVisible`, `signingOutStopsTheListenerAndClearsTheFeed`.
- [x] **Offline shows the last-updated time instead of a silently stale score: met.**
  - On the phone, cutting the Firestore connection showed "Offline · last updated 11:41 PM" with the last received score (124/4). The 130/5 published while offline wasn't shown as current.
  - Reconnecting cleared the note and brought in 130/5.
  - Tests: `offlineKeepsTheLastScoresAndSaysWhenTheyWereUpdated`, `aFailedListenerShowsScoresAsStaleAndARefreshRestartsIt`, `theOfflineNoteGivesTheLastUpdateTimeOrSaysScoresMayBeStale`.

Definition of done:
- **CI:** not run yet; the PR will run it. Builds and tests pass locally.
- **Platforms:** Android checked on a phone. **iOS not checked**: it can't be built or run on this Windows machine.
- **Emulators:** debug builds may point at the emulators and release builds never do. That is unchanged by this ticket.
- **Sample content:** only server or sample fixtures are shown.

## Deviations / decisions

- **Listens to the whole `liveMatchFeed` collection, not only LIVE matches.** The ticket says "for LIVE matches", but a match has no feed document until it goes LIVE. A LIVE-only listener could never see UPCOMING → LIVE, which is acceptance criterion 2. The collection holds one small document per started match, and the merge ignores unknown IDs.
- **COMPLETED triggers one fixtures re-fetch.** The feed's COMPLETED document has scores but no `officialWinner` or bonus answers, which grading needs.
- **Refresh is quiet.** Resume and pull-to-refresh don't show the loading state or clear the list on failure; the offline note covers staleness. Only a failed pull-to-refresh shows a message. The existing Retry path (`loadMatches`) is unchanged.
- **"Turn off the demo ticker for Firebase users" needed no change.** `tickLiveMatches()` already returns early for server sessions since #93, and nothing calls it. The demo account still has no feed.
- **The offline note waits 3 s** before showing, so Firestore's brief cache-first answer while connecting doesn't flash it.
- **Pull-to-refresh is on Home, Live and Schedule**, not Match Detail.

## Open questions / follow-ups

- **iOS untested.** It should be checked on a Mac: the listener, pull-to-refresh and the offline note.
- **On-device emulator testing needs the app's project ID** (`urja-sports-fest`). That isn't a demo project, so the Functions emulator reaches real FCM: start and final pushes went to the test phone during this check. Consider a debug-only way to point the app at a `demo-` project ID, and updating the README's emulator steps, which use `demo-urja-functions` and therefore can't serve the phone app.
- **Firewall on public networks.** On a network Windows marks Public, its firewall blocks phone access to the Firestore emulator (Java) on 8080. `adb reverse` over USB works around it.
- **Thread safety.** `isRefreshing` is a check-then-set across the store's background dispatcher. A rare double refresh is harmless (two fetches), but it isn't strictly single-flight.
