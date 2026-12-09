# URJA'27 accessibility audit (WCAG 2.2 AA)

Tickets #66 and #123 · Part of #78 · Audit of the fixes in #81, #82, #83 and #84.

> **Status: Android complete, iOS pending (#123).** Every Android row below was checked on real
> devices on 7–8 Dec 2026, including Accessibility Scanner on both devices, the sign-in sheet and
> the [reader-order pass](#talkback-pass-123). Every exception and Scanner item has a sign-off. Still open:
>
> 1. **iOS**: every iPhone row, VoiceOver and Xcode Accessibility Inspector need a Mac. Tracked in #123.
> 2. **Fails linked to tickets, now fixed**: #127 (profile-setup field labels): each field's label is
>    now part of its edit box (host test `profileSetupFieldsReadTheirLabelAndValue`). #128 (spoken
>    scores): scores read "164 for 4", and Match detail reads each team once, name before score.
> 3. **A live TalkBack listen** by a person, before release. The reader-order pass below covers
>    what TalkBack is given, not what it says. See [its limits](#what-this-pass-doesnt-cover).

## What was audited

| | |
|---|---|
| App | URJA 2027, version 1.0 (version code 1), debug build |
| Code | `main` at `ff68079` (7 Dec 2026), plus the fixes on branch `ticket-66-a11y-audit`. The #123 pass: `main` at `2a9e52c` (8 Dec 2026), plus the fixes on branch `ticket-123-a11y-android-finish` |
| Data | Demo data (`DemoUrjaRepository`). All content is sample content |
| Date | 7 Dec 2026 (#66), 8 Dec 2026 (#123) |

### Test matrix

| Device | OS | Screen | Orientations | Status |
|---|---|---|---|---|
| Samsung Galaxy A15 (SM-A156E), phone | Android 16 (SDK 36), patch 2026-07-05 | 1080 × 2340 at 450 dpi (≈ 384 × 832 dp) | Portrait. Landscape out of scope, see [E1](#accepted-exceptions) | Audited |
| Lenovo TB336ZU, tablet | Android 16 (SDK 36), patch 2026-09-05 | 1600 × 2560 at 320 dpi (800 × 1280 dp) | Portrait and landscape | Audited |
| iPhone (latest iOS) | Latest iOS | — | Portrait | **Pending: needs a Mac** |
| iPad (optional) | Latest iPadOS | — | Portrait and landscape | **Pending: needs a Mac** |

## How each check was run (Android)

| Check | Method | Settings used |
|---|---|---|
| **Contrast** (#82) | The colour pairs are verified by the contrast tests from #82 (`ThemeContrastTest`), the screenshots were reviewed by eye, and Accessibility Scanner checked text over images. | Default |
| **Names and roles** (#83) | Tree audit: a `uiautomator` dump of every screen, checking that every clickable, checkable or long-clickable node has a text or content description, directly or from its merged children. Headings and the sheets' "Close" dismiss action were checked in code. | Default |
| **Focus order** (#83) | Reader-order pass (#123): see [TalkBack pass](#talkback-pass-123). | Default |
| **Touch targets** (#83) | The same tree audit flags any interactive node smaller than 48 × 48 dp. Nodes cut off by the screen edge or a scroll edge were looked at one by one. They are full size when scrolled into view. | Default |
| **200% text** (#84) | `font_scale` 2.0, with a screenshot of every screen checked for clipped or split text. Backed by `LargeTextLayoutTest` in CI. | Font size 200% |
| **Reduce motion** (#81) | Every animation scale set to 0, then Home and Live captured twice, 1.5 s apart, and the pixels compared. Control run with animations on. | Remove animations |
| **Landscape and tablet** | Every screen captured on the tablet, in portrait and landscape, at 100% and 200%. | Rotation locked per run |
| **Accessibility Scanner** | Version 2.5.1. A snapshot of every screen on both devices (tablet in portrait), then a rescan of each flagged screen after the fixes. | Default |

## Results: Android

**P** = pass, **F→P** = failed and fixed in this PR, **X** = accepted exception, **—** = not applicable, **pending** = not yet run.

The **names / roles** and **touch targets** columns come from the tree audit, which is the same on the phone and the tablet. The **landscape / tablet** column is tablet-only. Phone landscape is out of scope ([E1](#accepted-exceptions)).

| Screen | Contrast | Names / roles | Touch targets | 200% text (phone) | 200% text (tablet) | Reduce motion | Landscape / tablet | TalkBack order | Scanner |
|---|---|---|---|---|---|---|---|---|---|
| Splash | P | P (logo labelled) | — | P | P | P | P | P (logo only) | — (shown for 2 s) |
| Sign-in sheet | P | P | P | P (test) | P | P | P (split layout) | P | P ([#123](#sign-in-sheet-scanner-123)) |
| Profile setup | P | F→P ([#127](https://github.com/Khetan-Technologies-hub/URJA-App/issues/127)) | P | X ([E4](#accepted-exceptions)) | P | P | P | F→P ([#127](https://github.com/Khetan-Technologies-hub/URJA-App/issues/127)) | P |
| Home | P | P | P | P | P | P (ticker stops) | P | F→P ([13](#fixed-in-this-pr)); F→P ([#128](https://github.com/Khetan-Technologies-hub/URJA-App/issues/128)) | P |
| Era detail: AADI | P | P | P | P | P | P | P | F→P ([14](#fixed-in-this-pr)) | P |
| Era detail: VIRASAT | P | P | P | P | P | P | P | F→P ([14](#fixed-in-this-pr)) | P |
| Era detail: UDAAN | P | P | P | P | P | P | P | F→P ([14](#fixed-in-this-pr)) | P |
| Era detail: VIJAY | P | P | P | P | P | P | P | F→P ([14](#fixed-in-this-pr)) | P |
| Schedule | P | F→P ([5](#fixed-in-this-pr), [11](#fixed-in-this-pr)) | P | P | P | P | P | P | F→P ([5](#fixed-in-this-pr), [11](#fixed-in-this-pr)); [S6](#accepted-scanner-suggestions) |
| Live | F→P ([9](#fixed-in-this-pr)) | F→P ([11](#fixed-in-this-pr)) | P | P | P | P (pulse stops) | P | F→P ([12](#fixed-in-this-pr)); F→P ([#128](https://github.com/Khetan-Technologies-hub/URJA-App/issues/128)) | F→P ([9](#fixed-in-this-pr), [11](#fixed-in-this-pr)) |
| Match detail | P | P | P | **F→P** ([fix 1](#fixed-in-this-pr)) | P | P | P | F→P ([13](#fixed-in-this-pr)); F→P ([#128](https://github.com/Khetan-Technologies-hub/URJA-App/issues/128)) | X ([S1](#accepted-scanner-suggestions)) |
| Live stream | P | P | P | P | P | P | P | F→P ([13](#fixed-in-this-pr)); F→P ([#128](https://github.com/Khetan-Technologies-hub/URJA-App/issues/128)) | P |
| Predict | P | P | P | P | P | P | P | P | P |
| Venue check-in | P | P | P | P | P | P | P | F→P ([13](#fixed-in-this-pr)) | P |
| Rewards | F→P ([7](#fixed-in-this-pr)); X ([S3](#accepted-scanner-suggestions)) | F→P ([7](#fixed-in-this-pr)) | P | P | P | P | P | F→P ([15](#fixed-in-this-pr)) | F→P ([7](#fixed-in-this-pr)); X ([S2, S3](#accepted-scanner-suggestions)) |
| Profile | P | F→P ([8](#fixed-in-this-pr)) | P | P | P | P | P | F→P ([12](#fixed-in-this-pr), [13](#fixed-in-this-pr)) | F→P ([8](#fixed-in-this-pr), [10](#fixed-in-this-pr)) |
| Sheet: offline verification | P | P (Close action) | P | **F→P** ([fix 4](#fixed-in-this-pr)) | P | P | P | P | P |
| Sheet: notifications | P | P (switches labelled) | P | **F→P** ([fix 3](#fixed-in-this-pr)) | P | P | P | F→P ([16](#fixed-in-this-pr)) | P |
| Sheet: ticket stub | P | P | P | **F→P** ([fix 2](#fixed-in-this-pr)) | P | P | P | P | X ([S4](#accepted-scanner-suggestions)) |
| Detail sheets (venue, sport, legend) | P | F→P ([6](#fixed-in-this-pr)); Close action | — | P | P | P | P | P | F→P ([6](#fixed-in-this-pr)); X ([S5](#accepted-scanner-suggestions)) |

Every screen also keeps working with the nav labels capped at 1.5× ([E2](#accepted-exceptions)). On the tablet in landscape, every screen also had the rail's duplicate logo name ([fix 10](#fixed-in-this-pr)).

### Evidence

Screenshots are in [`docs/screenshots/ticket-66/`](screenshots/ticket-66/). Profile and profile-setup captures are left out because they show real account details. On the tablet's ticket stub, the profile behind the sheet is greyed out.

| File | What it shows |
|---|---|
| `android-phone-100.jpg` | Galaxy A15, every screen, 100% text |
| `android-phone-200.jpg` | Galaxy A15, every screen, 200% text, with the fixes |
| `android-tablet-portrait-100.jpg` / `-200.jpg` | Tablet in portrait, 100% and 200% |
| `android-tablet-landscape-100.jpg` / `-200.jpg` | Tablet in landscape, 100% and 200% |
| `fix-match-detail-200.jpg` | Fix 1, before and after |
| `fix-entry-pass-200.jpg` | Fix 2, before and after |
| `phone-landscape-200-rail.jpg` | Exception E1: the nav rail runs off the bottom in phone landscape |
| `tablet-live-hero-landscape.jpg` | The capped Live hero on a landscape tablet, at 100% and 200% |
| `tablet-nav-portrait-landscape.jpg` | The tablet nav after #120: a bottom bar in portrait and a full-height rail in landscape, at 100% and 200% |

The `android-tablet-landscape-*` grids were recaptured on 8 Dec 2026, after the #120 change (full width, full-height rail). The `android-tablet-portrait-*` grids predate it, so they still show the side rail. Portrait now has the bottom bar, as `tablet-nav-portrait-landscape.jpg` shows.

**Reduce motion.** With every animation scale at 0, the only pixels that change on Home between two frames 1.5 s apart are the countdown's seconds digit. On Live, nothing changes. In the control run with animations on, the score ticker on Home moves (changed area 984 × 165 px).

**Tree audit.** On every screen, every interactive node had a name. The only small or unlabelled nodes reported were cut off by the screen or a scroll edge: the next card peeking above the nav bar, chips at the end of a horizontal row, and buttons below the fold. Each is full size and labelled when scrolled into view.

## Fixed in this PR

Fixes 1–4 were found at 200% text, and fixes 5–11 by Accessibility Scanner (#66). Fixes 12–16 were found by the [reader-order pass](#talkback-pass-123) (#123). Each has a regression test in `LargeTextLayoutTest`, except fix 9, which is visual (rescanned on device). Fixes 12–16 each fail their test without the fix.

| # | Screen | Problem | Fix |
|---|---|---|---|
| 1 | Match detail | Team names broke mid-word: "PEC Chandiga / rh", "NIT Jalandhar", "NIT Kurukshetra". The #84 test exempted team names, so it missed this. | The name allows at most one line per word, and steps its size down rather than splitting a word. New test: `matchDetailNeverSplitsATeamNameWordAt200Percent`. |
| 2 | Ticket stub | The "OFFLINE READY" pill stacked letter by letter, and the pass code split as "#URJ-4 / 092". | The pill drops below the eyebrow, and the date/gate/pass row wraps rather than squeezing into thirds (`SpreadRow`, from #84). |
| 3 | Notifications sheet | On a 360 dp phone, "Notifications" split mid-word, and "1h ago" was squeezed to one character wide. | At large text, the close button moves up beside the eyebrow, and the time drops to its own line. This applies to all three sheet headings. |
| 4 | Offline verification | The match name in "Checking in at" was squeezed by the era badge. | At large text, the badge moves up beside the eyebrow. |
| 5 | Schedule | Scanner: "Multiple items have the same description". Every time slot had a separate "IST" item. | Each time is now one reader item ("06:30 PM IST"). New test: `scheduleReadsEachTimeAsOneItem`. |
| 6 | Venue, sport and legend sheets | Scanner: the photo was named exactly like the heading under it, so readers heard the name twice. | The photo reads "Photo of …". New tests: `legendPhotoIsNotNamedLikeItsHeading`, `venuePhotoIsNotNamedLikeItsHeading`. |
| 7 | Rewards | Scanner: each product photo was named like its title, and a 🎫 placeholder (for a missing photo) was read as low-contrast text. | Photos read "Photo of …", and the placeholder is hidden from readers. New test: `rewardPhotosAreNotNamedLikeTheirTitles`. |
| 8 | Profile, passport | Scanner: a lone "Verified" icon and "VERIFIED OFFLINE" text were repeated on every era card. | Each stamp is one reader item ("ERA 1, Verified, AADI, Kabaddi Arena, VERIFIED OFFLINE"). New test: `passportStampsReadAsOneItemEach`. |
| 9 | Live, hero | Scanner: low contrast on the venue name over the bright stands in the photo. | The dark gradient under the caption starts higher and is darker. Rescan: no suggestions. |
| 10 | Tablet nav rail | Scanner: the rail's logo was named "URJA Logo", like the header's logo beside it. | The rail's logo is decoration. New test: `railBesideHeaderNamesTheLogoOnce`. |
| 11 | Live and Schedule (tablet) | Scanner: with several cards on screen, every card's "Watch Stream", "Check-In" and "Get free ticket" had the same name, so readers couldn't tell which match a button was for. | Each button also names its match, for example "Watch stream, TIET Patiala vs PEC Chandigarh". New tests: `liveCardButtonsNameTheirMatch`, `scheduleTicketButtonsNameTheirMatch`. |
| 12 | Live, Profile | Team initials ("TI", "PE") and the profile avatar ("KT") were read just before the name they abbreviate. | The initials are hidden from readers (`hideFromAccessibility`), so the 200% layout test still measures them. Tests: `liveScoreLinesDontReadTeamInitials`, `profileAvatarDoesntReadInitials`. |
| 13 | Every screen with numbered sections | A section number ("01") was a reader item of its own, read before each heading. | `SectionTitle` hides the number. Readers go straight to the heading. Test: `sectionNumbersAreNotRead`. |
| 14 | Era detail (all four) | "CHAPTER I" was read right after "CHAPTER 1 OF 4". | The Roman-numeral line is hidden from readers. Test: `eraChapterIsReadOnce`. |
| 15 | Rewards | Two reward cards side by side had no grouping, so Compose's default order (top to bottom, then left to right) could read across both: one card's price next to the other card's name. | Each reward card is a traversal group (`isTraversalGroup`), read in full before the next. Test: `rewardCardsAreReadOneCardAtATime`. |
| 16 | Notifications sheet | Each alert's title and description were read, then read again by its switch ("On, Match starting. Kickoff and start-time reminders"). | The texts beside the switch are hidden from readers. The switch keeps the full name. Test: `notificationSwitchesAreReadOnce`. |

These sheets weren't covered by the #84 layout test at all. A new test, `festSheetsAt200Percent`, now renders all three.

## Accepted exceptions

These need the Product Owner's sign-off.

| # | What | Why it's accepted | Sign-off |
|---|---|---|---|
| E1 | **Phone landscape** (everything except the live stream) is out of scope. At 200% the nav rail's last item runs off the bottom. Since #120, phone landscape also fills the screen width (it was capped at 820 dp). | Product Owner decision, 7 Dec 2026: phones are used in portrait. Only the live stream is watched in landscape, full screen. Tracked in #121. | PO, 7 Dec 2026 (in chat) |
| E2 | **Bottom nav labels** stop growing at 1.5×. Holding a tab shows its name at full size. | Five tabs don't fit at 2× on a 360 dp phone. Agreed on #84 (option A). | Agreed on #84 |
| E3 | Under reduce motion, the **text cursor** keeps blinking. | Platform convention: system cursors keep blinking too. Decided on #81 / PR #117. | Decided on #81 |
| E4 | **Profile setup at 200%**: a long email address wraps mid-address ("…@gm / ail.com"). | An address has no spaces to break at, so wrapping is the only way to show it all. Nothing is cut off. | Accepted, 8 Dec 2026 ([see note](#sign-off-123)) |

## Tablet nav change (#120)

The Product Owner asked during the audit for the tablet nav to be fixed in this PR.

- **Tablet portrait** uses the phone's bottom bar. The side rail is only for landscape (`useNavigationRail = isTablet && isLandscape`).
- **The rail's five tabs** spread evenly down its full height, instead of bunching under the logo.
- **Tablets fill the screen.** The app used to be capped at 820/1080 dp wide and centred, which left the rail floating in an empty band. Now it runs edge to edge.

- **The Live hero on a landscape tablet** has a height cap. A full-width 16:9 photo filled the screen, so it now takes 45% of the screen height, growing with text size up to 80% so the pills and caption still fit. Phones and tablet portrait keep 16:9. Evidence: `tablet-live-hero-landscape.jpg`.

Checked on the Lenovo tablet in both orientations, at 100% and 200%. New tests: `railTabsSpreadOverItsFullHeight`, `liveHeroIsCappedOnALandscapeTablet` and `liveHeroKeepsItsShapeOnAPhone`. The layout unit test now expects a bottom bar in tablet portrait.

## Accepted Scanner suggestions

Scanner reports *suggestions*, not WCAG failures. Each one left after the fixes was reviewed and is accepted for the reason given. All six were accepted on 8 Dec 2026 ([see note](#sign-off-123)).

| # | Screen | Suggestion | Why it's accepted |
|---|---|---|---|
| S1 | Match detail | "LIVE" and "ERA 1 • AADI" in the score card repeat the status and era rows below. | The same words mean the same thing in both places. Neither is a control. |
| S2 | Rewards | Two "Check-In" buttons (in the coins card and the actions row). | Both open the same venue check-in, so the same name is correct. |
| S3 | Rewards | Low contrast on "Need 80 more" (and similar) text. | That text is on a disabled button. WCAG 1.4.3 exempts inactive controls. |
| S4 | Ticket stub | Two "Close" buttons (the × and the button at the bottom). | Both close the sheet. |
| S5 | Legend sheet | Image contrast on the portrait photo. | It's a photograph, not text or a control. WCAG 1.4.11 doesn't cover it. |
| S6 | Schedule (tablet) | "Unexposed text: ERA 2 e VIRASAT". | A false positive: the badge's text "ERA 2 • VIRASAT" is exposed, and Scanner's text recognition read the "•" as "e". |

### Sign-off (#123)

On 8 Dec 2026 the Product Owner, who hadn't seen the app, asked Claude to decide E4 and S1–S6 on their behalf ("Do by your own"). Each was rechecked against the reason in its row and accepted as written:

- **E4:** nothing is cut off at 200%.
- **S1, S2, S4:** the repeated words mean the same thing in each place, so WCAG 3.2.4 is met.
- **S3:** the "Need … more" button is disabled, so 1.4.3 exempts it. Readers hear "disabled".
- **S5:** the flagged item is a photograph.
- **S6:** a Scanner OCR false positive.

The Product Owner can reopen any of them.

### Scanner evidence

Before the fixes, the phone had 14 suggestions on 8 screens and the tablet 17 on 7 screens. After the fixes, only S1–S6 are left. Every other screen reports "No suggestions".

### Sign-in sheet scanner (#123)

Scanned on 8 Dec 2026 on the Galaxy A15, signed out, at 100% text, with Accessibility Scanner 2.5.1. The build was `main` at `2a9e52c`. Scanner reported **"No suggestions"**. The tree audit agrees: the logo is named "URJA'27", the only control is "Sign in with Google" (990 × 135 px, about 352 × 48 dp), and every piece of text is exposed. Evidence: [`screenshots/ticket-123/scanner-sign-in.jpg`](screenshots/ticket-123/scanner-sign-in.jpg) (the screen, then Scanner's result).

## Follow-up tickets

| Ticket | What | Why it isn't in this PR |
|---|---|---|
| #120: tablet layout | Bottom nav bar in tablet portrait and side rail in landscape. The rail's items spread over its full height. The app fills the whole screen. | **Done in this PR**, at the PO's request (8 Dec 2026). See the tablet nav change below. |
| #121: phone orientation | Phones stay in portrait. A full-screen button on the live stream opens it in landscape. | New behaviour. The stream screen is still a placeholder. |
| #127: profile-setup field labels | Each field's spoken name was its placeholder, not its visible label, and a filled field read only its value. Failed WCAG 1.3.1, 2.5.3 and 4.1.2. | **Fixed by #127:** the label is drawn inside the field's decoration, so the edit box carries its label as well as its value or hint, and the label isn't a separate item. TalkBack reads the value, then "Edit box", then the label: "Sample Branch, Edit box, BRANCH" (speech output on the Galaxy A15, 9 Dec 2026). Checked by a host test and the 200% layout test; still to hear by ear, empty fields included, in the live TalkBack listen. |
| #128: spoken scores | "164/4" was read as written, and Match detail read "TIET, 164/4, TIET Patiala". | **Fixed by #128:** `SpokenScore` reads "164 for 4" on Home, Live, Match detail and Live stream; Match detail reads "TIET Patiala, 164 for 4". Checked by host tests; still to hear on a device in the live TalkBack listen. The Notifications sheet's sample prose is unchanged. The score texts on the Home Live Now cards and Live cards now replace their semantics, so the 200% clipping check no longer measures them (short, one-line numbers); Match detail's score texts are still measured. |
| #126: iOS VoiceOver focus return | `AccessibilityFocusReturn.ios.kt` is a no-op, so VoiceOver focus doesn't return to the trigger when a sheet closes. From #83's handoff. | Not a small fix: it needs UIKit accessibility calls, and a Mac to build and verify. Filed as its own ticket from #123. |

## TalkBack pass (#123)

### Why it isn't a live TalkBack listen

TalkBack couldn't be driven over adb on the Galaxy A15 (Android 16, Samsung TalkBack):

- Injected swipes (`input swipe`, at every speed tried) and TalkBack's keyboard shortcuts (Alt + arrow) didn't move its focus.
- Raw touchscreen events (`sendevent`) are blocked by SELinux.
- Its speech log is encrypted, and it keeps asking for phone access. That was answered **Don't allow**.

The person who'd do the manual pass handed it over, so it was done as a reader-order pass instead.

### How it was run

1. **On the device (Galaxy A15, 100% text).** A `uiautomator` dump of every screen, scrolled to the end, for the build of this branch. This checks what the real app exposes: every reachable item has a name, nothing is read twice, and decorative copies are gone after the fixes. The fixes were rechecked on the device after install: no "TI", "KT" or "01" items, one "CHAPTER" line, and switches named once.
2. **What TalkBack is given.** Every screen and sheet was rendered in a Robolectric host test, and the screen's `AccessibilityNodeProvider` was walked: the same nodes TalkBack reads, with their screen-reader-focusable flag, merged children and visibility. That gives the reader items in order for every screen and sheet, including ones hard to reach on the device. The walker was a scratch tool, not committed. The fixes it led to have committed tests.
3. **Order.** Checked against the screen top to bottom. Where two cards sit side by side, the cards were checked to be traversal groups (fix 15), because Compose's default order reads side-by-side content row by row.
4. **Sheets.** Each sheet has a pane title and a "Close" dismiss action, checked in code since #83, so swiping back or the Close action closes it.

### Results

Every screen reads top to bottom, with each control named by its visible label plus its match where needed (fix 11), and the selected states read ("Selected", "On"). Found and fixed here: fixes 12–16. Found and ticketed:

- **#127, Profile setup:** the fields' spoken names are their placeholders ("e.g. 102403408"), not their labels ("ROLL NUMBER"). A filled field reads only its value.
- **#128, scores:** "164/4" is read as written, not "164 for 4". This affects Home, Live, Match detail and Live stream. Match detail also reads the short code before the full name.

### What this pass doesn't cover

- **What TalkBack actually says**, including how Samsung TTS pronounces "164/4", emoji such as 🪙, and "•".
- **Live focus behaviour:** focus staying inside an open sheet, focus returning to the trigger when it closes (#83's `TalkBackFocusReturn`), and live-region score announcements.

A person should do a short listen on the A15 before release: swipe through Home, Live and one sheet, and close the sheet.

### Script for a live listen

On the Galaxy A15 at 100% text:

1. Settings → Accessibility → TalkBack → on.
2. On each screen in the results table, swipe right through every element. Check that:
   - each element reads a sensible name and role (for example "Schedule, tab, 2 of 5", or "Close, button")
   - the order follows the screen from top to bottom
   - nothing is read twice, and no hidden element is reached
3. Open each sheet. Focus should stay inside it, and swiping back (or the Close action) should close it, with focus going back to what opened it.

## Results: iOS (pending, needs a Mac)

Every row of the Android table, repeated on an iPhone running the latest iOS:

- **Contrast:** a look at each screen plus Accessibility Inspector's audit.
- **VoiceOver:** names, roles and focus order, including the focus-return follow-up above.
- **Touch targets:** Accessibility Inspector, at least 44 × 44 pt.
- **Dynamic Type:** up to AX5. Compose maps that to a 1.8× font scale, and the tab-hold label appears from XXXL.
- **Reduce Motion:** Settings → Accessibility → Motion.
- **Xcode Accessibility Inspector:** an audit of every screen.

| Screen | Contrast | VoiceOver | Touch targets | Dynamic Type | Reduce Motion | Inspector |
|---|---|---|---|---|---|---|
| Every screen in the Android table | pending | pending | pending | pending | pending | pending |
