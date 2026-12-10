# Handoff — Ticket #105

**Ticket:** #105 — [Core] Read sports, events, venues and colleges from the server
**Branch:** `ticket-105-server-catalogue`, from `main`. Its dependencies, #96 and #93, are merged.

## Summary

- **Catalogue from Firestore:** `FirebaseUrjaRepository` reads published `events`, `venues`, `colleges` and `sports` with `where published == true`, as the #96 rules require.
  - Each event's sport name comes from `sports`.
  - Documents are decoded into tolerant DTOs: every field has a default. A document that fails to decode is skipped (`readEach`), so one bad record never blanks the list. Decoding real emulator documents (with fields the DTOs don't declare, such as `iconKey`, `scoring`, `eligibility` and timestamps) has not been run yet.
- **Store:**
  - A server-backed store loads the catalogue only once an athlete is signed in.
  - Before that, and after a failure, the lists are empty. Firebase users never see the demo catalogue.
  - Pull-to-refresh retries a failed load. Sign-out clears the lists.
  - The demo athlete still gets the demo catalogue.
- **College:**
  - When the server lists colleges, the profile form picks one from a menu, or **Other (not listed)** with a typed name.
  - `users/{uid}` gains `collegeId`, which is a college id or `other`. A picked college is saved under its listed name.
  - **Leaderboards (review fix):** `functions/src/points.ts` treats `other` as no college id (`listedCollegeId`), both when it copies the profile onto `pointsAccounts` and when it rebuilds `leaderboards/colleges`. Listed colleges group by id; Other athletes group by their typed name, so unlisted colleges never share one row.
  - Profiles saved before this change (typed college, no `collegeId`) still load. The app then shows the profile form, pre-filled, with a note asking for a pick (`needsCollegePick`).
- **Venues:** `demoDistanceMeters` is gone.
  - Venue detail, the venue popup and the Schedule venue card show the address.
  - "Open in Maps" uses the organisers' `mapsUrl`, or a Google Maps link built from `lat`/`lng`.
  - "Today here" lists the venue's matches today by the IST calendar, from the loaded fixtures.

## Files changed

- `shared/.../data/CatalogMapping.kt` (new): `SportDoc`, `EventDoc`, `VenueDoc`, `CollegeDoc` and their mappers, `readEach` (skip a bad document), plus `matchesAtVenueToday` (IST).
- `functions/src/points.ts`: `listedCollegeId`, so "Other" is never a leaderboard key (review fix). `functions/test/points.test.ts`: two tests for it.
- `shared/.../data/FirebaseUrjaRepository.kt`:
  - published-only catalogue reads and `servesServerCatalogue`;
  - `collegeId` read and written on the profile.
- `shared/.../data/Repositories.kt`: `CatalogRepository.getColleges()` and `servesServerCatalogue`.
- `shared/.../model/UrjaModels.kt`:
  - `VenueInfo` drops `demoDistanceMeters` and gains `addressText`, `lat`, `lng`, `mapsUrl` and `mapLink`;
  - new `CollegeInfo` and `OTHER_COLLEGE_ID`;
  - `UserProfile.collegeId`.
- `shared/.../data/DemoUrjaRepository.kt`: demo venues get a labelled sample address and coordinates.
- `shared/.../state/UrjaAppStore.kt`:
  - `colleges`, `catalogueLoad` (`CatalogueLoad`) and `loadCatalogue`;
  - the sign-in, sign-out and refresh hooks;
  - `needsCollegePick` is now part of `needsProfileSetup`;
  - `completeProfile(collegeId)`.
- `shared/.../ui/screens/ProfileSetupScreen.kt`: `CollegePicker` (menu + Other), and the note for older profiles.
- `shared/.../ui/screens/VenueDetailScreen.kt`: `VenueLocation` (address, Open in Maps) and `VenueToday`.
- `shared/.../ui/screens/DetailPopups.kt`, `ScheduleScreen.kt`, `App.kt`: use them, and no demo distance.
- `shared/src/commonTest/.../ServerCatalogueTest.kt` (new, 9 tests):
  - mapping and map links; a bad document is skipped;
  - IST "today" at a venue;
  - the store: server catalogue only after sign-in, failure shows nothing, sign-out clears;
  - an older profile loads and is asked to pick, an unknown id is refused, Other needs a typed name;
  - demo never asks.
- `CLAUDE.md`: "Server catalogue (#105)".

## How to test

- After merging `main` (with #102 and #107): `./gradlew :shared:testAndroidHostTest` passes (182/182) and `./gradlew :androidApp:assembleDebug` succeeds. `cd functions; npm test` passes (110/110), including the two "Other" leaderboard tests.
- Published-only reads are enforced by the rules, and #96's `catalog.test.ts` covers them: drafts and unfiltered queries are refused.
- On a device (not done):
  1. Run a debug build against the emulators.
  2. Seed the catalogue: run `seed-catalog` from #96, then publish some documents.
  3. Sign in. Published events and venues should appear, drafts shouldn't, and an older profile should be asked to pick a college.

## Acceptance criteria

- [ ] **Published records from the emulator appear; drafts don't.** Partly met.
  - The query asks only for `published == true`, and the rules refuse drafts (tested in `catalog.test.ts`). The store shows only what the repository returns (unit-tested).
  - Not run end to end in the app against the emulator: that needs a device or emulator session.
- [x] **Existing profiles with free-text college still load, and the user is asked to pick one.** Met (`aProfileWithATypedCollegeLoadsAndIsAskedToPickOne`).
- [x] **No demo catalogue is shown to Firebase users.** Met: empty before sign-in and after a failure (tested).

## Deviations / decisions (made without the Manager)

1. **Asking to pick:** an older profile is sent back to the profile form, which is pre-filled and has a note. This is the same gate as an incomplete profile. It appears once the college list has loaded, a moment after sign-in.
2. **"Other"** is stored as `collegeId = "other"` with the typed name in `college` (spec §11 Q10). The points functions read `other` as no id, so the leaderboard groups those athletes by typed name.
3. **The college picker** is a dropdown menu with name and city. Fine for tens of colleges; with hundreds, add search.
4. **"Today here"** uses the IST date of `kickoffAt`, plus any LIVE match. Fixtures without a kickoff time can't be placed on a day and are left out.
5. **Sports** are read only to name each event's sport. The heritage sport pages still come from the content catalogue (#106's area).
6. The catalogue loads once per sign-in. Pull-to-refresh reloads it only after a failure. Edits to the catalogue appear at the next sign-in.
7. **Demo venues** carry a labelled "Sample address".

## Open questions

- Should the catalogue also refresh on pull-to-refresh when it loaded fine (picking up admin edits mid-session)?
- iOS: the iOS CI job builds and tests it; it has not been run on an iPhone or simulator (no Mac).
- `users/{uid}` rules let the athlete write any field, so `collegeId` is not checked against `colleges` on the server. A follow-up should validate it (a rule or a callable) before the college leaderboard counts.
