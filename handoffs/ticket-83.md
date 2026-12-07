# Ticket: #83 — [Core] Label controls for screen readers and enlarge small touch targets

## Summary

TalkBack and VoiceOver can now tell users what each control is and what it does. Every tappable element is at least 48 × 48 dp.
- **Roles and names:** buttons, cards and chips say they're buttons. Bottom-bar items, Schedule's day tiles and the Timeline/Map toggle are tabs with a selected state. Filter chips and match picks are radio buttons. Icon-only controls are named, for example "Back", "Close" and "Open notifications".
- **Touch targets:** small controls keep their drawn size but reserve 48 × 48 dp around it, through `minimumInteractiveComponentSize()`. The 36 dp back buttons are replaced by a shared `BackButton`.
- **Headings and scores:** screen titles, section titles and sheet titles are headings. Score text is a polite live region, so changes are read out without moving focus.
- **Sheets and popups:**
  - They announce a title when they open.
  - Screen readers can close them with a dismiss action.
  - The screen underneath is hidden from screen readers while they're open.
  - On Android, TalkBack's focus goes back to the control that opened them.
- **Test:** a new Robolectric test checks role, name and touch size on the shared `PaperKit` controls.

## Files changed

### Shared controls
- `shared/src/commonMain/.../ui/components/PaperKit.kt`:
  - **Roles:** `PrimaryButton`, `SecondaryButton`, `CoinButton`, clickable `PaperCard`, clickable `CoinChip`, the coin pill and the `SectionTitle` hint are now `Role.Button`.
  - **Touch targets:** these controls all have `minimumInteractiveComponentSize()`.
  - **Loading button:** `PrimaryButton` keeps its name while loading and adds the state "Loading".
  - **Tabs:** `UrjaNavBar` items use `selectable(role = Role.Tab)` inside a `selectableGroup()`. The tab icons in the nav bar and the rail are now `contentDescription = null`, so the label isn't read twice.
  - **Radio buttons:** `FilterChips` and `PickOption` use `selectable(role = Role.RadioButton)`.
  - **Headings:** `ScreenTitle` and `SectionTitle` mark their titles with `heading()`.
  - **Header:** the bell is "Open notifications", with the state "New notifications" when there are unread ones, and has a 48 dp target. The coin amounts read as "N coins" through the new `coinsLabel()`.
  - **`PaperSheet`:** a new `title` parameter that becomes its `paneTitle` and heading. It uses `CloseButton`.
  - **New controls:** `IconControl`, an icon-only button named by its label with a 48 dp target, and the `BackButton` and `CloseButton` built on it.
- `.../ui/components/AccessibilityFocusReturn.kt` (new): an `expect` that remembers the screen reader's focus when an overlay opens and restores it when the overlay closes.
- `.../androidMain/.../ui/components/AccessibilityFocusReturn.android.kt` (new):
  - **On open:** if touch exploration is on, finds the node TalkBack has focused through the Compose host's `AccessibilityNodeProvider`. Otherwise it returns at once.
  - **On close:** puts TalkBack's focus back on that node with `ACTION_ACCESSIBILITY_FOCUS`.
- `.../iosMain/.../ui/components/AccessibilityFocusReturn.ios.kt` (new): does nothing yet (see open questions).

### App shell
- `.../App.kt`:
  - While a sheet or popup is open, the screen underneath gets `clearAndSetSemantics {}`, so focus stays inside the overlay.
  - The opener's focus is remembered as the overlay opens. It's restored `Motion.exit + 300 ms` after the overlay closes.

### Screens
- **Back buttons:** `LegendDetailScreen`, `LiveStreamScreen`, `PredictMatchScreen`, `SportDetailScreen`, `VenueCheckInScreen`, `VenueDetailScreen`, `EraDetailScreen` and `MatchDetailScreen` replace their hand-built 36 dp back box with `BackButton`.
- **`DetailPopups.kt`** (sport, legend and venue popups):
  - The scrim is hidden from screen readers.
  - The sheet gets `paneTitle = "Details"` and a `dismiss` action labelled "Close". These popups have no visible close button.
  - The popup titles are headings.
- **`Modals.kt`** (check-in, notifications and ticket sheets):
  - The scrim is hidden.
  - Each sheet gets a `paneTitle`: Check-in, Notifications or Ticket.
  - Each sheet gets a "Close" dismiss action.
  - `SheetHeading`'s title is a heading and uses `CloseButton`.
- **`HomeScreen.kt`:**
  - "Live Now" is a heading.
  - "All N Live →" is a 48 dp button that reads "All N live matches".
  - The era cards are buttons.
  - The ticker scores are live regions.
  - The logo is named "URJA'27".
- **`ScheduleScreen.kt`:**
  - The Timeline/Map toggle and the day tiles are tabs, each row in a `selectableGroup()` so TalkBack can say "tab 2 of 3".
  - "GET FREE TICKET" is a 48 dp button.
- **`LiveScreen.kt`:**
  - The fullscreen glyph is hidden from screen readers. Its `.clickable { }` did nothing.
  - "Wolf Cheer" is a 48 dp button.
  - The scores are live regions.
- **`LiveStreamScreen.kt` and `MatchDetailScreen.kt`:** scores are live regions.
- **`EraDetailScreen.kt`:** the sport and legend cards and the venue rows are buttons. Venue rows get a 48 dp minimum.
- **`ProfileScreen.kt`:** the stamp icon reads "Verified" or "Locked", because it's the only sign of that state.
- **`ProfileSetupScreen.kt`:** the close button gets `Role.Button`. It was already 48 dp.
- **`AuthSheet.kt`:** the logo is named "URJA'27".

### Tests and build
- `shared/src/androidHostTest/.../ui/components/PaperKitSemanticsTest.kt` (new), 9 tests:
  - role, name and a 48 dp touch target on `PrimaryButton`, `SecondaryButton`, `CoinButton`, `BackButton`, `CloseButton` and `CoinChip`;
  - the loading and disabled states;
  - `PaperSheet`'s pane title, heading and close;
  - nav tabs with a selected state;
  - filter chips and picks as radio buttons;
  - headings.
- `shared/build.gradle.kts` and `gradle/libs.versions.toml`: `junit`, Robolectric 4.18.1 and `androidx.compose.ui:ui-test-junit4` / `ui-test-manifest` 1.12.1 for `androidHostTest`.

## How to test

1. Run `./gradlew :shared:testAndroidHostTest`. All suites should pass, including `PaperKitSemanticsTest` (9 tests).
2. Run `./gradlew :androidApp:assembleDebug` and install the build on a device.
3. Turn on TalkBack.
   - Swipe through Home, Schedule, Live, Rewards and Profile. Every control should read a name and a role, for example "Schedule, tab", "Live, tab, selected" or "Open notifications, button".
4. Check the sheet focus:
   - Focus the bell and double-tap to open notifications. Swiping should stay inside the sheet.
   - Close it with Back or Close. TalkBack's focus should land back on the bell.
5. Open a sport, legend or venue popup from an era chapter.
   - Open TalkBack's actions menu: "Close" should be there, and Back should also close the popup.
6. Optionally, run Android Accessibility Scanner on the screens above. It should report no touch-target or missing-label issues.

## Acceptance criteria

- [ ] **TalkBack and VoiceOver read a meaningful name and role for every control.** Partially met: Android only.
  - **Android:** met. All five tabs and the notifications sheet were audited on a Galaxy A15 (Android 16) through `uiautomator` dumps: every control had a name, and tabs and radio buttons had the right state.
  - **iOS:** VoiceOver not checked.
  - **Detail screens and the sign-in sheet:** covered by the code changes, but not individually audited on the device.
- [x] **Nothing interactive is smaller than 48 × 48 dp, and Accessibility Scanner reports no issues.**
  - **Met in code and in the device audit.** The audit only flagged cards clipped at the screen or carousel edge.
  - **Scanner:** Accessibility Scanner itself was not run; the dump audit reproduced its touch-target and missing-label checks.
- [ ] **Every sheet and dialog can be closed with a screen reader alone, and focus returns to the control that opened it.** Partially met: Android only.
  - **Closing:** every overlay has a dismiss action and Back, and the `Modals.kt` sheets also have a Close button.
  - **Focus return:** confirmed by hand with TalkBack on the device (the bell). It only runs while a touch-exploration screen reader is on.
  - **iOS:** focus return isn't implemented.
- [x] **A Compose UI or semantics test checks role and name on the shared buttons in `PaperKit.kt`.** Met by `PaperKitSemanticsTest`.
- [x] **CI passes, and both platforms are checked or the untested one is named.**
  - **CI:** `build-and-test` and `iOS build and test` both pass on PR #118, so the iOS source set compiles.
  - **iOS:** named as untested. VoiceOver hasn't been tried on a device.

## Deviations / decisions

- **Fullscreen glyph on Live:** it was a `.clickable { }` with no action. I made it decoration, hidden from screen readers, rather than build a fullscreen feature.
- **Popup close:** the detail popups have no visible close button. I added a screen-reader dismiss action and didn't change the layout.
- **Layout space:** `minimumInteractiveComponentSize()` reserves 48 dp of layout. Filter chips, the view toggle, match picks and small buttons draw at the same size, but the rows around them are slightly taller.
- **Focus return on Android:** it uses Android's accessibility node provider directly. `RootForTest.semanticsOwner` is a public API, but it was made for tests. Compose has no supported API for moving a screen reader's focus.
- **`PaperSheet`:** it has no callers, but it was fixed anyway, because the ticket names it in the test criterion.

## Open questions / follow-ups

- **Live-region wording:** score live regions announce only the score text, for example "165/4". The demo never changes scores (`UrjaAppStore.tickLiveMatches()` has no caller), so no announcement was heard on the device. Add the team name to the announcement when real live data arrives.
- **Screenshots:** small controls now take 48 dp of layout height. Check the Schedule toggle and chips and the Predict picks for spacing.

- **iOS:** VoiceOver focus return needs a way to move VoiceOver's focus from Kotlin, for example `UIAccessibilityPostNotification`. It should be verified on a Mac, together with a VoiceOver pass over the whole app.
- **Device audit gaps:** the detail screens and the sign-in sheet were changed but not individually audited on the device.
- **Check-in options:** the check-in sheet's two options use `PaperCard(selected = …)` as buttons. Their visible "SELECTED" / "OPTION n" text conveys the state, but they could become radio buttons.
