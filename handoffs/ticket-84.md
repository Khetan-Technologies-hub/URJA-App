# Ticket: #84 — [Core] Keep every screen usable at 200% text size

## Summary

Every screen now stays usable when the system text size is at its largest. That's 200% on Android, and iOS Dynamic Type up to the accessibility sizes.

- **Boxes grow with their text.** Containers that hold text use `heightIn(min = …)` instead of a fixed `height`. At 100% they look the same as before; at large text they get taller.
- **Rows wrap instead of squeezing.** Many rows had a leading item, a weighted spacer and a trailing item. At 2× the trailing item was squeezed to zero width, or words split mid-word. These rows now use a new `SpreadRow`: one line while the items fit, and the trailing item drops to the next line when they don't.
- **Large-text layouts.** At large text:
  - Pairs of buttons stack.
  - Pictures and avatars sit above their details.
  - The schedule time sits above its card.
  - Detail rows put their label above the value.
  - The rewards grid drops to one column.
- **Bottom nav (option A).** Labels grow up to 1.5×, then step down in size to fit their tab. At large text, a long press on a tab shows its name full size above the bar, as iOS tab bars do.
- **Test.** A new Robolectric test renders every screen at 200% on a 360 dp phone, in landscape and on a tablet. It fails on any cut-off text or any word split across two lines.

## Files changed

### Design system
- `shared/src/commonMain/.../ui/theme/LargeText.kt` (new):
  - **`isLargeText`:** true at a font scale of 1.3 or more.
  - **`CapFontScale`:** caps the font scale for its content.
  - **`Dp.forText()`:** scales a size by the font scale, with an optional upper limit.
  - **Constants:** the nav label cap (1.5×) and the large-text threshold (1.3).
- `.../ui/components/PaperKit.kt`:
  - **New layout helpers:** `SpreadRow`, `ButtonPair` and `StackAtLargeText`.
  - **Bottom nav and rail:**
    - The nav bar and each tab use `heightIn`, and the gutters shrink at large text.
    - Labels are a `NavLabel` that is capped at 1.5× and uses `TextAutoSize.StepBased`.
    - At large text, holding a tab for the long-press timeout shows a `LargeTabLabel` popup, placed by `AboveAnchor`. The hold is detected by `holdToShowLargeLabel`, a pointer listener that only watches the touch. It hides the label on release, cancel or teardown, and lifting the finger still selects the tab, as on iOS.
    - The tab keeps its `selectable(role = Role.Tab)` from #83, so screen readers see exactly what they saw before: the label is touch-only and is never a screen-reader action.
    - The rail uses the same `NavLabel`.
  - **Header:** the row uses `heightIn`. The logo sits in a weighted box, capped at the old 61 dp, so the coins pill and the bell keep their width.
  - **Buttons:** `PrimaryButton`, `SecondaryButton` and `CoinButton` use `heightIn(min = 44.dp)` with 4 dp vertical padding and centred labels that wrap.
  - **Small pieces:** `CoinsPill`, `CoinChip`, `EraBadge`, `FilterChips` and `PickOption` use `heightIn`. `EraBadge` and `PickOption` labels now wrap instead of ellipsizing.
  - **`SectionTitle`:** now a `SpreadRow`, so the hint drops below the title instead of squeezing it. The title no longer has `maxLines = 1`.
  - **`PaperSheet`:** the header row uses `heightIn`, and the title takes the weighted middle.

### Screens
- `.../ui/screens/HomeScreen.kt`:
  - The countdown, the live ticker header, the hero card's button row and the prediction header use `SpreadRow`.
  - Era cards are sized with `forText()`: width capped at 1.5×, and the height grows with the text.
  - The prediction split labels share the row in halves and wrap.
  - Ticker team names keep their ellipsis but are now weighted.
- `.../ui/screens/ScheduleScreen.kt`:
  - The PROGRAMME/toggle row uses `SpreadRow`, and the toggle uses `heightIn`/`widthIn`.
  - Day tiles use `heightIn`, and the date wraps.
  - At large text the time sits above the card. The card is extracted into `TimelineCard`.
- `.../ui/screens/LiveScreen.kt`:
  - The hero plate grows taller at large text (its aspect ratio divided by the font scale, up to 2×).
  - The hero's top row, the hype row, the scoreboard header and the prediction header use `SpreadRow`.
  - Watch Stream / Check-In is a `ButtonPair`.
- `.../ui/screens/RewardsScreen.kt`:
  - The hero and the rank rows use `SpreadRow`.
  - Both button pairs are `ButtonPair`s.
  - The grid is one column at large text.
  - The wide reward row uses `StackAtLargeText`, and its Redeem button is `widthIn(min = 112.dp)`.
  - Product names wrap.
- `.../ui/screens/ProfileScreen.kt`:
  - The avatar sits above the details at large text, and the name wraps.
  - The pills sit in a `FlowRow`, and the roll/passport row uses `SpreadRow`.
  - Ledger lines wrap.
  - Stamp tiles in a row share one height through `IntrinsicSize.Min`, at least 140 dp.
- `.../ui/screens/MatchDetailScreen.kt`:
  - **Header:** at large text the clock gets its own line under the pill and badge.
  - **Code and score:** `BasicText` with auto-size, so they step down to fit instead of cutting a digit off.
  - **Team names:** wrap.
  - **Detail rows:** stack the label above the value.
- `.../ui/screens/EraDetailScreen.kt`: the top bar, the legend card header, the champion card header and venue rows use `SpreadRow`.

### Tests and evidence
- `shared/src/androidHostTest/.../ui/LargeTextLayoutTest.kt` (new, 27 tests):
  - **Graphics mode:** runs with `@GraphicsMode(NATIVE)`, because legacy mode fakes text measurement.
  - **What counts as clipped:** a line wider than its box, lines taller than the box, lines dropped for an ellipsis, or a word split across lines.
  - **Allowed truncation:** only team names, which may truncate in score rows.
  - **Coverage:**
    - The nav bar and rail, including the hold label: it shows after a long hold and hides on release, a short tap never shows it, it never shows at normal text, and no tab exposes it as a screen-reader action.
    - The header and sheet, and the buttons and chips.
    - All five tabs and the sign-in sheet.
    - Profile setup and every detail screen, including all four era details.
    - Landscape and tablet.
    - A 100% check of every tab.
    - The `forText`/`CapFontScale` helpers.
- `docs/screenshots/ticket-84/` (new): 26 Android screenshots from a Galaxy A15 (Android 16) set to 360 dp wide.
  - **Both scales:** each screen at 100% and at 200%.
  - **Hold label:** `android-200-nav-longpress.jpg` (held) and `android-200-nav-released.jpg` (after release: the label is gone and Rewards is selected). Both are from the review-fix build, at the phone's default 384 dp width.

## How to test

1. Run `./gradlew :shared:testAndroidHostTest`. All suites should pass, including `LargeTextLayoutTest` (27 tests) and `PaperKitSemanticsTest`.
2. Run `./gradlew :androidApp:assembleDebug` and install the build on a phone.
3. In Settings → Display, set **Font size** to the maximum.
4. Optionally, to match the ticket's 360 dp phone, run `adb shell wm density <px-width × 160 / 360>`. Undo it afterwards with `adb shell wm density reset`.
5. Visit Home, Schedule, Live, Rewards and Profile, then open a match, a venue, a sport and a legend, and the predict, check-in and stream screens. No text should be cut off or broken mid-word. Screens scroll.
6. Hold a bottom-nav tab. The tab's name should show full size above the bar, disappear when you let go, and the tab should be selected.
7. With TalkBack on, the tabs' actions menu should have no long-press action.
8. Set the font size back to default. The screens should look as they did before this change; compare them with the `android-100-*` screenshots.

## Acceptance criteria

- [x] **At 200% on a 360 dp phone, no essential text is clipped or overlapping on Home, Schedule, Live, Rewards, Profile, the sign-in sheet and each detail screen.** Met on Android.
  - **Test:** `LargeTextLayoutTest` checks every one of these screens for cut-off and mid-word-split text.
  - **Device:** checked on screenshots for every screen except the sign-in sheet and era detail. Those two are covered by the test only: the sign-in sheet needs a signed-out session, and era detail has no deep link.
  - **Truncation:** team names truncate in score rows, as the ticket allows, and readers still get the full name from the text semantics.
  - **Limit:** the test can't detect overlaps between separate elements. The Live hero overlap was found on the device and fixed.
- [x] **Bottom navigation and primary buttons stay reachable and readable at 200%.** Met.
  - **Nav labels:** capped at 1.5×, with the long-press label above that (option A, agreed before building).
  - **Buttons:** they grow and wrap, and button pairs stack.
- [x] **Landscape on a phone and portrait on a tablet stay usable at 200%.** Met in the test: 780 × 360 and 800 × 1280 dp, all five tabs. Not checked on a device.
- [ ] **Screenshots at 100% and 200% for those screens, on Android and iOS, are attached to the PR.** Partially met: Android only. iOS screenshots need a Mac.
- [ ] **CI passes. Checked on Android and iOS, or the untested platform is named in the PR.**
  - **Locally:** host tests and `assembleDebug` pass. CI hasn't run yet.
  - **iOS:** untested, and has to be named in the PR.

## Deviations / decisions

- **Nav labels don't reach 200%.** Five tabs on a 360 dp phone leave about 56 dp a label, and "Schedule" at 2× needs about 85 dp. As agreed (option A), labels stop growing at 1.5×. Past that, a long press shows the label full size, as iOS's Large Content Viewer does.
- **No iOS `actual`.** The Compose Multiplatform 1.12.2 source already maps `UIContentSizeCategory` to `fontScale`: XXXL is 1.3 and AX5 is 1.8. So iOS text never goes past 1.8×, and the long-press label appears from XXXL up. This comes from reading the library source; it hasn't been tried on an iPhone.
- **Large-text layouts, not only taller boxes.** Some screens switch layout at a font scale of 1.3 or more: stacked button pairs, picture above details, time above the card, label above the value, one-column rewards. Making boxes taller alone left words split mid-word. 100% layouts are unchanged.
- **Small changes visible at 100%:**
  - Button labels are centred and may wrap.
  - `SectionTitle` hints, and other trailing items in `SpreadRow`, drop to the next line when they don't fit. Before, the title was ellipsized instead.
  - Some `maxLines` limits were removed: product names, profile name, ledger lines, `EraBadge`, `PickOption`, team names on match detail.
- **Ellipsis kept on purpose:** team names in the Home ticker and in the Live score lines, where the score must stay on one line.
- **Button padding is 4 dp.** It was going to be 8 dp. `PaperKitSemanticsTest` runs in Robolectric's legacy graphics mode, which measures a text line about 35 dp tall, so 8 dp made the test see a 51 dp button. Real buttons are 44 dp either way.
- **Fixed during device testing:** at 100%, the header logo had grown to its full size once the row became `heightIn`. It is now capped at the old 61 dp.

- **Review fix (PR #119):** the first version used `combinedClickable` with a long-click action. Screen readers could run that action with no press, and the label then never closed. The hold is now detected outside the semantics, as described under Files changed. Checked on the Galaxy A15 at 200%: the label shows while held, disappears on release, and the tab is selected.

## Open questions / follow-ups


- **iOS:** a pass on a Mac is needed.
  - Take screenshots at XXXL and at AX5.
  - Confirm the long-press label works with touch on iPhone.
  - Then name iOS as checked, or leave it untested in the PR.
- **Rewards hero at 2×:** when "URJA COINS / 1900 TO ALPHA" drops below, it stays right-aligned, so "URJA COINS" looks slightly indented. It reads fine; a cosmetic tidy-up would be optional.
- **Overlap test:** the test catches cut-off and split words, but not two elements drawn over each other. A bounds-overlap check could be added later.
