# Handoff — Ticket #107

**Ticket:** #107 — [Core] Show fest settings, era and heritage content from the server
**Branch:** `ticket-107-fest-content-app`, based on `main`. It was stacked on #106 (PR #142, the content collections, rules and callables), which is now merged.

## Summary

- **Fest config:** `festConfig/current` (published) drives:
  - the countdown window and the hero banner's dates;
  - the edition and host line;
  - the day → era mapping. `store.eraForDay` replaces `FestShowcase.eraForDay` everywhere; screens without the store use `LocalEraForDay`.
- **Era heroes:** Home's matchday card and key moments come from `eraContent/{era}`.
  - With `heroMatchId`, the venue, kickoff and LIVE state come from that match. Without it, the hero uses `heroVenueText`/`heroKickoffText`.
  - `primaryCta` sets the button; `NONE` hides it. `PREDICT` opens the prediction for the hero's match while it's open, else the next open match, else the Live tab (`store.predictMatchIdFor`).
- **Heritage catalogue:** `FirebaseUrjaRepository` reads published heritage sports (with linked sport names), legends, past editions (with college names), UDAAN milestones and future champions.
- **Legends by era:** each era screen lists the legends whose server `era` matches (`store.legendsFor`). A legend without an era is listed under VIRASAT. UDAAN and VIJAY get a legends section too, hidden when empty. The old "years contain 19" rule is gone, and the demo legends now carry eras.
- **Legend images:** a legend with an https `imageUrl` shows it in its detail sheet through Coil, with `imageDescription` as the accessibility text. Otherwise the placeholder art is shown, also described by `imageDescription`.
- **Firebase users never see sample content:**
  - Before sign-in, and until the organisers publish, there is no countdown, no edition line, no hero card and no key moments, and the heritage lists are empty.
  - Era screens hide an empty section (heritage sports, legends, milestones, champions) instead of saying "loading…".
  - Content loads after sign-in and reloads on every pull-to-refresh (so a changed `festConfig` shows). On app resume it reloads only when older than 15 minutes, and a finished match's re-fetch doesn't reload it. Each section loads on its own: a failed section keeps what it showed, and the rest still update.
- **The demo athlete** gets `DemoFestContent`: the old values, labelled "11TH EDITION (SAMPLE)".

## Files changed

- `shared/.../model/FestContent.kt` (new): `FestConfig` (`eraForDay`, `datesLabel`), `FestDay`, `EraContent`, `PrimaryCta`, `KeyMomentContent`, `EraHero` with `toHero`, and `DemoFestContent`.
- `shared/.../data/ContentMapping.kt` (new): `FestContentRepository`, the Firestore DTOs for the seven content collections, and their mappers.
- `shared/.../data/FirebaseUrjaRepository.kt`:
  - published-only reads of `festConfig`, `eraContent`, `heritageSports`, `legends`, `pastEditions`, `udaanMilestones` and `futureChampions`;
  - name lookups from `sports` and `colleges`.
- `shared/.../data/DemoUrjaRepository.kt`: implements `FestContentRepository` (sample content).
- `shared/.../model/UrjaModels.kt`: `LegendProfile.imageUrl` and `LegendProfile.era`.
- `shared/.../state/UrjaAppStore.kt`:
  - `festConfig`, `eraContent`, `eraForDay`, `eraHero`, `legendsFor`, `predictMatchIdFor` and `loadFestContent` (per section);
  - the sign-in, sign-out and refresh hooks (content reload sits in `refreshMatches`: always on pull-to-refresh, on resume only after 15 minutes; `nowMillis` is injectable for tests);
  - `defaultEraForDay`.
- `shared/.../ui/screens/HomeScreen.kt` (and `App.kt`'s `onPredictOpen`): the countdown, banner, edition, hero and key moments read from the store. The hard-coded `eraHero` and fest window are gone.
- `shared/.../ui/content/FestShowcase.kt`: `LocalEraForDay` and `keyMomentIcon(iconKey)`. Removed `edition`, `eraForDay`, `keyMoments`, `HeroCard` and `hero`.
- `shared/.../ui/screens/DetailPopups.kt`: the legend portrait (Coil `AsyncImage`) with its accessibility text, and quotes hidden when empty.
- `shared/.../ui/screens/EraDetailScreen.kt`: quotes hidden when empty; legends listed by era; empty sections hidden (no "loading…" notes); legends sections on UDAAN and VIJAY.
- `MatchDetailScreen.kt`, `Modals.kt`, `ScheduleScreen.kt`: use the published day → era.
- `App.kt`: provides `LocalEraForDay`. The boot screen's hard-coded edition line is removed.
- `gradle/libs.versions.toml`, `shared/build.gradle.kts`: Coil 3.6.3 (`coil-compose`, `coil-network-ktor3`), plus Ktor 3.6.0 engines (OkHttp on Android, Darwin on iOS).
- `shared/src/commonTest/.../FestContentTest.kt` (new, 8 tests).
- `CLAUDE.md`: "Fest content (#107)".

## How to test

- `./gradlew :shared:testAndroidHostTest` passes (165/165, including the 8 in `FestContentTest`). `./gradlew :androidApp:assembleDebug` succeeds. CI's `iOS build and test` job passed on the Coil 3.6.3 commit.
- On a device (not done):
  1. Run a debug build against the emulators.
  2. Seed with #106's `seed-content-sample`, publish `festConfig/current`, and sign in. Check the countdown.
  3. Change `festStartAt` with `upsertFestConfig`, then pull to refresh: the countdown should change.
  4. Publish legends with `era` AADI and VIRASAT: each era screen lists only its own. With nothing published, the era screens show no heritage sections and no "loading…".

## Acceptance criteria

- [ ] **Changing `festConfig` in the emulator changes the countdown after refresh.** Met in a unit test, not run on a device. `firebaseUsersSeeOnlyPublishedContentAndARefreshPicksUpChanges` changes the config, calls refresh, and checks the new window and day → era.
- [x] **No hard-coded hero copy or fest dates remain for Firebase users.** Met.
  - The hero, dates, edition, countdown window and key moments all come from the store.
  - The only remaining copies are in `DemoFestContent`, which is demo only and labelled SAMPLE. A Firebase user without published content sees none of it (tested).
- [ ] **Legend images load with their accessibility text.** Met in code, not seen on a device. Coil `AsyncImage` uses `imageDescription` as its `contentDescription`; the mapping keeps https URLs only (tested).

## Deviations / decisions (made without the Manager)

1. **Coil 3.6.3 + Ktor 3.6.0 added**, because the app had no image loader. 3.6.3 is the newest Coil built with Kotlin 2.4 (3.7.0 needs Kotlin 2.5 and broke the iOS build). Ktor uses the same version as the Admin app.
2. **Content reloads on every pull-to-refresh** (fixtures pull-to-refresh), so `festConfig` changes show, as the AC asks. On resume it reloads only after 15 minutes (each reload is about 11 Firestore queries). A failed reload keeps the last content.
3. **Nothing published means nothing shown:** no countdown, no hero, no key moments, and no heritage, legend, milestone or champion sections. There's no "coming soon" copy, to avoid adding copy.
4. **Day → era** falls back to the old 1-AADI … 4+-VIJAY walk when the config doesn't list a day. That's a mapping, not dates or copy.
5. **Hero buttons:** `WATCH_LIVE` opens the Live tab, `PREDICT` opens a prediction (hero match, else the next open one, else Live), `TICKET` opens the ticket stub, and a LIVE hero match opens Live.
6. **The demo UDAAN hero** no longer shows LIVE: liveness now comes from a hero match, and the demo content has none.
7. Only https legend images are used.
8. **Legends without an era** are listed under VIRASAT. UDAAN and VIJAY have new legends sections ("Legends of the transformation", "Legends of the future"), shown only when a legend has that era.
9. **Built on #106 (PR #142, merged)**, not on #105 (PR #145). Both add a "load after sign-in" hook in `UrjaAppStore` (`completeSignIn`, `signOut`, `refreshMatchesNow`), so expect small conflicts there, plus `CLAUDE.md`.

## Open questions

- Should Home show "Fest dates coming soon" while `festConfig` isn't published, rather than nothing?
- iOS: CI builds and tests it, but it hasn't been run on a device (no Mac).
