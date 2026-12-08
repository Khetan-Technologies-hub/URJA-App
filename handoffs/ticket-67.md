# Ticket: #67 — [VIJAY] Open check-in only for the LIVE match

## Summary

Every Check-In entry point now opens the LIVE match, the only kind `submitVenueCheckIn()` accepts. Before this, three buttons opened the first UPCOMING match and the Scan QR sheet always used `m_cric_live`.
- **Selector:** one selector in shared state, `selectCheckInMatch()`, exposed as `UrjaAppStore.checkInMatch`. It picks the first LIVE match in schedule order and returns `null` when nothing is live.
- **Entry points:** the era detail screen (VIJAY), both Rewards Check-In buttons and the Scan QR sheet (`CheckInSheet`) all use the selector. No hard-coded match IDs remain in them.
- **Nothing live:** every Check-In button stays visible but is disabled, with *"Check-in opens when a match is live"* below it. The sheet shows the same line in place of the match card, and its **Submit & Claim +150** button is disabled and cannot submit.

## Files changed

### Shared state
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/state/UrjaAppStore.kt`:
  - New top-level `selectCheckInMatch(matches)`. It filters LIVE matches, does a stable `sortedBy { dayNumber }` and takes the first.
  - New `UrjaAppStore.checkInMatch` property that delegates to it.
  - New `CHECK_IN_CLOSED_NOTE` constant, so all four places use the same wording.

### Screens
- `.../ui/screens/EraDetailScreen.kt`: VIJAY's **Check-In** opens `checkInMatch` and is enabled only when it is non-null. The caption appears under the button row when nothing is live. **Predict & Win** is unchanged.
- `.../ui/screens/RewardsScreen.kt`: the same change for both **Check-In** buttons.
  - The hero card is a dark Scoreboard, so its caption uses `Paper.muted`. The lower pair is on paper, so its caption uses `Paper.mutedInk`.
  - **Scan QR** stays enabled, because the sheet explains the closed state itself.
- `.../ui/screens/Modals.kt` (`CheckInSheet`): `match = store.checkInMatch` replaces the `"m_cric_live"` lookup.
  - When `match` is null, the caption card replaces the "Checking in at" card and the submit button gets `enabled = false`.
  - The click handler also returns early on null, so nothing can be submitted without a LIVE match.

### Tests
- `shared/src/commonTest/kotlin/com/khetantechnologies/urja/UrjaAppLogicTest.kt`: four new tests. They build match lists by copying seed matches with new statuses, through the helper `seedMatches`.
  - `checkInMatchPicksLiveOverUpcoming`: LIVE + UPCOMING.
  - `checkInMatchIsNullWithOnlyUpcomingOnlyCompletedOrNoMatches`: only UPCOMING, only COMPLETED, and no matches.
  - `checkInMatchUsesFirstLiveInScheduleOrder`: several LIVE matches across days (the earlier day wins even when listed second) and on the same day (list order wins).
  - `seededStoreChecksInToALiveMatchAndSubmitStillRejectsOthers`:
    - The seeded store's `checkInMatch` is LIVE.
    - `submitVenueCheckIn` rejects UPCOMING (`m_bball_up`) and COMPLETED (`m_hockey_done`) with the LIVE-only message.
    - An unknown ID returns "Match not found.".
    - Rejected attempts leave `checkIns` unchanged.

## How to test

1. Run `./gradlew :shared:testAndroidHostTest`. All 97 tests pass locally.
2. Run `./gradlew :androidApp:assembleDebug`, install, and sign in with **One-Tap Demo Pass**. The seed has `m_cric_live` and `m_kab_live` LIVE, both on day 1.
3. Check that each entry point opens **m_cric_live** (the cricket match) on Venue Check-In:
   - **Rewards** → hero **Check-In**
   - **Rewards** → the **Check-In** next to Predict Winner
   - The **VIJAY** era detail → **Check-In**
   - **Rewards** → **Scan QR**: the sheet shows "Checking in at" the same match.
4. Check the disabled state. The demo seed always has a LIVE match, so to see it, temporarily set both seed LIVE matches in `DemoUrjaRepository` to UPCOMING (do not commit). Then:
   - Every Check-In button is greyed out, does nothing when tapped, and shows *"Check-in opens when a match is live"*.
   - The Scan QR sheet shows that line and its submit button is disabled.

## Acceptance criteria

- [x] **With one LIVE and one or more UPCOMING matches, every Check-in entry point opens the LIVE match.** Met. All four use `store.checkInMatch`, and `checkInMatchPicksLiveOverUpcoming` covers it.
- [x] **With no LIVE match, every Check-in entry point is disabled and shows the caption, and nothing navigates or submits.** Met in code: `enabled = checkInMatch != null` plus the caption, and the sheet's submit is disabled with a null guard. Not checked on a device (see open questions).
- [x] **With several LIVE matches, the first LIVE match in schedule order is used.** Met. `checkInMatchUsesFirstLiveInScheduleOrder` covers it.
- [x] **No hard-coded match ID remains in the check-in entry points or `CheckInSheet`.** Met. `"m_cric_live"` now appears only in seed and showcase data, which this ticket doesn't touch.
- [x] **`submitVenueCheckIn()` still rejects UPCOMING and COMPLETED matches, and still returns "Match not found." for unknown IDs, with tests.** Met. `submitVenueCheckIn` is unchanged and `seededStoreChecksInToALiveMatchAndSubmitStillRejectsOthers` covers these cases.
- [x] **Tests cover LIVE + UPCOMING, only UPCOMING, only COMPLETED, no matches, and several LIVE.** Met.
- [ ] **`./gradlew :shared:testAndroidHostTest` passes in CI.** It passes locally. CI hasn't run yet because there is no PR.

## Deviations / decisions

- **"Schedule order" defined as day, then list order.** `FestMatch` has no sortable start time (`startTimeLabel` is display text). This rule matches how the Schedule screen groups matches.
- **Selector is a pure function plus a store property.** `matches` has a `private set`, so tests call `selectCheckInMatch(list)` directly and also check the store property on seed data.
- **Scan QR stays enabled with nothing LIVE.** The ticket asks for the Check-In buttons to be disabled and for the sheet not to submit. Scan QR isn't a Check-In button, so it still opens the sheet, which shows the caption and a disabled submit.

## Open questions / follow-ups

- **Platforms:** checked on neither platform's UI. The selector and tests are shared code, and the Android debug build compiles. The screens weren't checked on an Android device, and iOS wasn't checked at all because this is a Windows-only machine.
- **Out of scope, as the ticket says:**
  - The Predict buttons still use the first-UPCOMING / `m_bball_up` fallback pattern.
  - **Verify Check-In** on `VenueCheckInScreen` still does nothing.
  - `CheckInSheet` still submits a fixed `distanceMeters = 22`. Real GPS check-in is #85 and #86.
- **Ticket header:** the ticket still says "Awaiting Product Owner review (Gate 1)".
