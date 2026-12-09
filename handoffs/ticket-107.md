# Handoff — Ticket #107

**Ticket:** #107 — Fest content from the server: countdown, era cards, heritage and legends
**Branch:** `ticket-107-fest-content-app`, **stacked on `ticket-106-fest-content`** (PR #142), which adds the content collections, rules and callables. Merge #142 first.

## Summary

- **Fest config:** `festConfig/current` (published) drives:
  - the countdown window and the hero banner's dates;
  - the edition and host line;
  - the day → era mapping. `store.eraForDay` replaces `FestShowcase.eraForDay` everywhere; screens without the store use `LocalEraForDay`.
- **Era heroes:** Home's matchday card and key moments come from `eraContent/{era}`.
  - With `heroMatchId`, the venue, kickoff and LIVE state come from that match. Without it, the hero uses `heroVenueText`/`heroKickoffText`.
  - `primaryCta` sets the button; `NONE` hides it.
- **Heritage catalogue:** `FirebaseUrjaRepository` reads published heritage sports (with linked sport names), legends, past editions (with college names), UDAAN milestones and future champions.
- **Legend images:** a legend with an https `imageUrl` shows it in its detail sheet through Coil, with `imageDescription` as the accessibility text. Otherwise the placeholder art is shown, also described by `imageDescription`.
- **Firebase users never see sample content:**
  - Before sign-in, and until the organisers publish, there is no countdown, no edition line, no hero card and no key moments, and the heritage lists are empty.
  - Content loads after sign-in and reloads on every pull-to-refresh (so a changed `festConfig` shows). A failed reload keeps what was shown.
- **The demo athlete** gets `DemoFestContent`: the old values, labelled "11TH EDITION (SAMPLE)".

## Files changed

- `shared/.../model/FestContent.kt` (new): `FestConfig` (`eraForDay`, `datesLabel`), `FestDay`, `EraContent`, `PrimaryCta`, `KeyMomentContent`, `EraHero` with `toHero`, and `DemoFestContent`.
- `shared/.../data/ContentMapping.kt` (new): `FestContentRepository`, the Firestore DTOs for the seven content collections, and their mappers.
- `shared/.../data/FirebaseUrjaRepository.kt`:
  - published-only reads of `festConfig`, `eraContent`, `heritageSports`, `legends`, `pastEditions`, `udaanMilestones` and `futureChampions`;
  - name lookups from `sports` and `colleges`.
- `shared/.../data/DemoUrjaRepository.kt`: implements `FestContentRepository` (sample content).
- `shared/.../model/UrjaModels.kt`: `LegendProfile.imageUrl`.
- `shared/.../state/UrjaAppStore.kt`:
  - `festConfig`, `eraContent`, `eraForDay`, `eraHero` and `loadFestContent`;
  - the sign-in, sign-out and refresh hooks;
  - `defaultEraForDay`.
- `shared/.../ui/screens/HomeScreen.kt`: the countdown, banner, edition, hero and key moments read from the store. The hard-coded `eraHero` and fest window are gone.
- `shared/.../ui/content/FestShowcase.kt`: `LocalEraForDay` and `keyMomentIcon(iconKey)`. Removed `edition`, `eraForDay`, `keyMoments`, `HeroCard` and `hero`.
- `shared/.../ui/screens/DetailPopups.kt`: the legend portrait (Coil `AsyncImage`) with its accessibility text, and quotes hidden when empty.
- `shared/.../ui/screens/EraDetailScreen.kt`: quotes hidden when empty.
- `MatchDetailScreen.kt`, `Modals.kt`, `ScheduleScreen.kt`: use the published day → era.
- `App.kt`: provides `LocalEraForDay`. The boot screen's hard-coded edition line is removed.
- `gradle/libs.versions.toml`, `shared/build.gradle.kts`: Coil 3.7.0 (`coil-compose`, `coil-network-ktor3`), plus Ktor 3.6.0 engines (OkHttp on Android, Darwin on iOS).
- `shared/src/commonTest/.../FestContentTest.kt` (new, 5 tests).
- `CLAUDE.md`: "Fest content (#107)".

## How to test

- `./gradlew :shared:testAndroidHostTest` passes (139/139). `./gradlew :androidApp:assembleDebug` succeeds.
- On a device (not done):
  1. Run a debug build against the emulators.
  2. Seed with #106's `seed-content-sample`, publish `festConfig/current`, and sign in. Check the countdown.
  3. Change `festStartAt` with `upsertFestConfig`, then pull to refresh: the countdown should change.

## Acceptance criteria

- [ ] **Changing `festConfig` in the emulator changes the countdown after refresh.** Met in a unit test, not run on a device. `firebaseUsersSeeOnlyPublishedContentAndARefreshPicksUpChanges` changes the config, calls refresh, and checks the new window and day → era.
- [x] **No hard-coded hero copy or fest dates remain for Firebase users.** Met.
  - The hero, dates, edition, countdown window and key moments all come from the store.
  - The only remaining copies are in `DemoFestContent`, which is demo only and labelled SAMPLE. A Firebase user without published content sees none of it (tested).
- [ ] **Legend images load with their accessibility text.** Met in code, not seen on a device. Coil `AsyncImage` uses `imageDescription` as its `contentDescription`; the mapping keeps https URLs only (tested).

## Deviations / decisions (made without the Manager)

1. **Coil 3.7.0 + Ktor 3.6.0 added**, because the app had no image loader. Ktor uses the same version as the Admin app.
2. **Content reloads on every pull-to-refresh** (fixtures pull-to-refresh), so `festConfig` changes show, as the AC asks. A failed reload keeps the last content.
3. **Nothing published means nothing shown:** no countdown, no hero, no key moments (sections hidden), and empty heritage lists. There's no "coming soon" copy, to avoid adding copy.
4. **Day → era** falls back to the old 1-AADI … 4+-VIJAY walk when the config doesn't list a day. That's a mapping, not dates or copy.
5. **Hero buttons:** `WATCH_LIVE` and `PREDICT` open the Live tab, `TICKET` opens the ticket stub, and a LIVE hero match opens Live.
6. **The demo UDAAN hero** no longer shows LIVE: liveness now comes from a hero match, and the demo content has none.
7. Only https legend images are used.
8. **Stacked on #106 (PR #142)**, not on #105 (PR #145). Both add a "load after sign-in" hook in `UrjaAppStore` (`completeSignIn`, `signOut`, `refreshMatchesNow`), so expect small conflicts there, plus `CLAUDE.md`.

## Open questions

- Should Home show "Fest dates coming soon" while `festConfig` isn't published, rather than nothing?
- iOS: not built here (no Mac). The Darwin Ktor engine is configured but uncompiled.
