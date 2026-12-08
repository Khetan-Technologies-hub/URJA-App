# Ticket: #66 — [QA] Run the WCAG AA accessibility audit on Android and iOS

## Summary

This PR adds the audit record, `docs/accessibility-audit.md`. Every screen was checked on real Android devices: a Galaxy A15 phone and a Lenovo TB336ZU tablet, both on Android 16. Each check has its result and its evidence, with screenshots in `docs/screenshots/ticket-66/`.

The audit found eleven problems, all fixed in this PR:
- **Fixes 1–4:** words split across lines at 200% text, on match detail, the ticket stub, the sheet headings and the offline-verification sheet.
- **Fixes 5–11:** Accessibility Scanner findings: duplicate screen-reader names, unnamed repeated card buttons, image names repeating their headings, and one contrast problem over a photo.

Each fix except the contrast one has a regression test in `LargeTextLayoutTest`; the contrast fix was confirmed by rescanning on the device. The Scanner suggestions that are left (S1–S6) and the exceptions (E1–E4) are recorded with their reasons, for Product Owner sign-off.

**Tablet nav (#120), done here at the PO's request:**
- **Tablet portrait** uses the phone's bottom bar, and the side rail is for landscape only.
- **The rail's tabs** spread down its full height.
- **Tablets fill the screen,** instead of sitting in a centred 820/1080 dp column.

**iOS is not done.** Every iPhone row, VoiceOver and Xcode Accessibility Inspector are marked pending, because this machine is Windows-only. So are the manual TalkBack pass and a Scanner run on the sign-in sheet. This PR is **part of** #66 and does not close it.

## Files changed

### Audit record
- `docs/accessibility-audit.md` (new): what's in it:
  - **Header:** the audited commit, and a test matrix of devices and OS versions.
  - **Method:** how each check was run.
  - **Results:** one row per screen, with a column for each check.
  - **Fixes:** the eleven fixes.
  - **Accepted items:** exceptions E1–E4 and Scanner suggestions S1–S6.
  - **Follow-ups:** #120, #121 and iOS VoiceOver focus return.
  - **TalkBack script:** a manual pass for a person to follow.
  - **iOS:** a pending checklist.
- `docs/screenshots/ticket-66/*.jpg` (9 new): screenshots:
  - **Every screen:** phone at 100% and 200%; tablet in portrait and landscape, at 100% and 200%.
  - **Before and after:** fixes 1 and 2.
  - **Exception E1:** the phone in landscape.

  Profile and profile-setup screenshots are left out because they show real account details. On the tablet's ticket stub, the profile behind the sheet is greyed out.

### 200% text fixes
- `.../ui/screens/MatchDetailScreen.kt`: the team name under the score is a `BasicText` with at most one line per word, and `TextAutoSize.StepBased` down to 10 sp. It steps down in size rather than splitting a word: fix 1.
- `.../ui/screens/Modals.kt`:
  - **`SheetHeading` (all three sheets):** at large text the close button moves up into a `SpreadRow` beside the eyebrow, so the title gets the full width (fix 3).
  - **Notifications:** each alert's label and time are a `SpreadRow`, so the time wraps instead of being squeezed (fix 3).
  - **Offline verification:** at large text the era badge moves up beside the "CHECKING IN AT" eyebrow (fix 4).
  - **Ticket stub:** the header row is a `SpreadRow`. At large text, the date/gate/pass row becomes a `SpreadRow` instead of weighted thirds (fix 2).

### Accessibility Scanner fixes
- `.../ui/screens/ScheduleScreen.kt`:
  - **Time column:** merged into one reader item, so it reads "06:30 PM IST" instead of a lone "IST" (fix 5).
  - **"Get free ticket" pill:** its content description names the match (fix 11).
- `.../ui/screens/DetailPopups.kt`: the `ImageHeader` photo reads "Photo of $title" (venue, sport and legend sheets; fix 6).
- `.../ui/screens/RewardsScreen.kt`:
  - **Product photos:** read "Photo of $name", in the grid and the wide row (fix 7).
  - **🎫 placeholder:** `clearAndSetSemantics {}` hides it from readers (fix 7).
- `.../ui/screens/ProfileScreen.kt`: `StampTile` merges its descendants, so each passport stamp is one reader item (fix 8).
- `.../ui/screens/LiveScreen.kt`:
  - **Hero caption:** the scrim under it starts at 35% and is 80% dark by 60% (fix 9).
  - **"Watch Stream" and "Check-In" on each card:** the content descriptions name the match, starting with the visible label so voice control still matches (WCAG 2.5.3; fix 11).
- `.../ui/components/PaperKit.kt`: the logo in `UrjaNavigationRail` is decorative (`contentDescription = null`), because the header beside it already names the logo (fix 10).

### Tablet nav (#120)
- `shared/src/commonMain/.../App.kt`: `TabShell` changed from `private` to `internal`, for the shell tests.
- `.../ui/theme/ResponsiveLayout.kt`:
  - **`useNavigationRail`** is now `isTablet && isLandscape`, so tablet portrait gets the bottom bar.
  - **`contentMaxWidth`** is `Dp.Infinity` on tablets, so the app fills the screen. It was 820/1080 dp, centred.
- `.../ui/components/PaperKit.kt`: `UrjaNavigationRail` has a weighted spacer around each tab, so the tabs spread down the rail's full height.
- `.../ui/screens/LiveScreen.kt`: on a landscape tablet, `StreamPlate` takes 45% of the screen height instead of a full-width 16:9, growing with text size up to 80%. Phones and tablet portrait keep 16:9. Tagged `live-hero` for tests.
- `docs/screenshots/ticket-66/tablet-nav-portrait-landscape.jpg` and `tablet-live-hero-landscape.jpg`: the tablet nav in both orientations, and the capped Live hero, at 100% and 200%.

### Tests
- `shared/src/androidHostTest/.../ui/LargeTextLayoutTest.kt`: new tests:
  - `matchDetailNeverSplitsATeamNameWordAt200Percent`: team names were exempt from the old check.
  - `festSheetsAt200Percent`: the three fest sheets weren't rendered before.
  - `scheduleReadsEachTimeAsOneItem`.
  - `legendPhotoIsNotNamedLikeItsHeading` and `venuePhotoIsNotNamedLikeItsHeading`.
  - `rewardPhotosAreNotNamedLikeTheirTitles`.
  - `passportStampsReadAsOneItemEach`.
  - `liveCardButtonsNameTheirMatch` and `scheduleTicketButtonsNameTheirMatch`.
  - `railBesideHeaderNamesTheLogoOnce`.
  - `railTabsSpreadOverItsFullHeight`.
  - `liveHeroIsCappedOnALandscapeTablet` and `liveHeroKeepsItsShapeOnAPhone`.
  - `tabletPortraitShellHasABottomBar` and `tabletLandscapeShellHasASideRail`: these render the real tab shell (`TabShell` in `App.kt` is now `internal` so tests can use it).
  - The Live and Schedule button tests also check that each spoken name starts with its visible label (WCAG 2.5.3).
- `shared/src/commonTest/.../UrjaAppLogicTest.kt`: the layout test now expects a bottom bar in tablet portrait, and `Dp.Infinity` as the max width on tablets.

  Each new test was run without its fix and failed, then passed with it.

## How to test

1. Run the tests and the build:
   ```bash
   ./gradlew :shared:testAndroidHostTest
   ./gradlew :androidApp:assembleDebug
   ```
   All 93 host tests should pass.
2. Install the debug APK on an Android phone. Set **Settings → Display → Font size** to the largest (200%), then open:
   - **Match detail** for "TIET Patiala vs PEC Chandigarh" (`adb shell am start -a android.intent.action.VIEW -d urja://match/m_cric_live`). "Chandigarh" stays whole.
   - **Profile → View full stub.** "OFFLINE READY" is one pill, and "#URJ-4092" is on one line.
   - **The bell (notifications)** and **Live → Check-In (offline verification).** The headings and the "Checking in at" match name don't split mid-word.
3. Set the font size back to default. With **TalkBack** on:
   - **Schedule:** a time reads "06:30 PM IST", and "Get free ticket" names its match.
   - **Live:** each card's "Watch stream" and "Check in" name their match.
   - **Profile → passport:** each stamp is one stop.
   - **Venue, sport or legend sheet:** the photo reads "Photo of …".
4. Optional: install **Accessibility Scanner** and scan the screens. Only the suggestions listed as S1–S6 in the audit doc should remain.
5. **Tablet:** in portrait, the nav is a bottom bar. In landscape, it's a side rail at the screen edge with its five tabs spread top to bottom, and the app fills the width with no empty bands.
6. Read `docs/accessibility-audit.md`, and check that the evidence matches the screenshots.

## Acceptance criteria

- [ ] **`docs/accessibility-audit.md` exists, covering every screen and check listed, on Android and iOS.** Partly met:
  - **Android:** every screen and every check is covered, except the TalkBack focus order (manual pass pending) and Scanner on the sign-in sheet (both devices are signed in).
  - **iOS:** every row is pending, because it needs a Mac.
- [ ] **No unresolved fail rows, except ones linked to an open ticket or accepted with the PO's sign-off.** Partly met:
  - **Fails:** all eleven are fixed.
  - **Phone landscape (E1):** linked to #121 and decided by the PO in chat.
  - **Awaiting written PO sign-off:** E4 (the long email wraps on profile setup) and Scanner suggestions S1–S6.
- [ ] **Accessibility Scanner and Xcode Accessibility Inspector show no unresolved errors on the listed screens.** Partly met:
  - **Accessibility Scanner (Android):** run on every screen except the splash (shown for 2 s) and the sign-in sheet. All findings are fixed or listed as S1–S6.
  - **Accessibility Inspector (iOS):** not run (needs a Mac).
- [x] **The audit doc records the app version / commit and the devices and OS versions used.** Met: version 1.0 (code 1); `main` at `ff68079` plus this branch; build numbers and security patch levels for both devices.

## Deviations / decisions

- **Scope of "small fixes".** The ticket says one- or two-line fixes go in this PR. Most fixes here are one or two lines. Fixes 2 and 3 are 10–15 lines each in `Modals.kt`. They use the existing `SpreadRow` helper from #84, with no new components. They're kept here because each is a single-screen layout fix found by this audit. If you'd rather review them separately, they can move to their own ticket.
- **Phone landscape is out of scope (E1).** Product Owner decision on 7 Dec 2026: phones are used in portrait, and only the live stream goes landscape, full screen. Filed as #121. At 200% the nav rail's last item runs off the bottom in phone landscape; that isn't fixed here.
- **Tablet layout changes were requested during the audit:** bottom nav in portrait, a full-height rail in landscape, and the app filling the screen. They were filed as #120. On 8 Dec 2026 the PO asked for them to be built in this PR, so this PR closes #120.
  - **The cost of filling the screen:** page content on a landscape tablet now stretches to the full width (up to about 1200 dp) instead of stopping at 1080 dp.
  - **Phones in portrait:** unchanged (the 430 dp cap stays).
  - **Phones in landscape:** at 832 dp they're now uncapped too (the cap was 820 dp). That's out of scope (#121), and it's recorded in exception E1.
  - **Phone landscape:** still gets the rail, but it's out of scope (#121).
- **Screen-reader checks were partly automated.** The checks were a `uiautomator` tree audit, Accessibility Scanner and Compose semantics tests. TalkBack couldn't be driven over adb: its speech log is encrypted and it asks for phone permissions. So focus order is left to the manual script in the audit doc.
- **Device settings were changed during the audit and then restored:** font scale, animation scales, rotation, TalkBack and Scanner. On the tablet, the app's notification permission prompt was declined.
- **Privacy in the evidence.** Screenshots that show real account details are left out or greyed out.

## Open questions / follow-ups

- **iOS pass (needs a Mac):** every row of the iOS table in the audit doc:
  - VoiceOver, Dynamic Type up to AX5, Reduce Motion and the Xcode Accessibility Inspector audit.
  - Whether VoiceOver focus returns when a sheet closes (`AccessibilityFocusReturn.ios.kt` does nothing today; from #83).
- **Manual TalkBack pass:** follow the script in the audit doc, then fill in the "TalkBack order" column.
- **Scanner on the sign-in sheet:** needs a signed-out device.
- **PO sign-off:** exception E4 and Scanner suggestions S1–S6.
- **#121:** phones stay in portrait, and a full-screen live stream in landscape.
- **CI:** `build-and-test` and `iOS build and test` pass on PR #122. iOS is untested on a device, and the PR says so.
