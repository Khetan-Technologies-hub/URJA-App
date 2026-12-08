# URJA'27 accessibility audit (WCAG 2.2 AA)

Ticket #66 · Part of #78 · Audit of the fixes in #81, #82, #83 and #84.

> **Status: Android audited, iOS pending.** Every Android row below was checked on real devices on
> 7–8 Dec 2026, including an Accessibility Scanner run on both devices. Still open before #66 can close:
>
> 1. **iOS**: every iPhone row, VoiceOver and Xcode Accessibility Inspector need a Mac.
> 2. **TalkBack focus order**: the [manual TalkBack pass](#talkback-pass-manual) below needs a
>    person. TalkBack can't be driven reliably over adb.
> 3. **Scanner on the sign-in sheet**: both devices are signed in, so it hasn't been scanned yet
>    (the tree audit and the 200% test pass).
> 4. **Product Owner sign-off** on the accepted exceptions and Scanner items marked below.

## What was audited

| | |
|---|---|
| App | URJA 2027, version 1.0 (version code 1), debug build |
| Code | `main` at `ff68079` (7 Dec 2026), plus the fixes on branch `ticket-66-a11y-audit` |
| Data | Demo data (`DemoUrjaRepository`). All content is sample content |
| Date | 7 Dec 2026 |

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
| **Focus order** (#83) | **Pending:** manual TalkBack pass. | TalkBack on |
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
| Splash | P | P (logo labelled) | — | P | P | P | P | pending | — (shown for 2 s) |
| Sign-in sheet | P | P | P | P (test) | P | P | P (split layout) | pending | pending |
| Profile setup | P | P | P | X ([E4](#accepted-exceptions)) | P | P | P | pending | P |
| Home | P | P | P | P | P | P (ticker stops) | P | pending | P |
| Era detail: AADI | P | P | P | P | P | P | P | pending | P |
| Era detail: VIRASAT | P | P | P | P | P | P | P | pending | P |
| Era detail: UDAAN | P | P | P | P | P | P | P | pending | P |
| Era detail: VIJAY | P | P | P | P | P | P | P | pending | P |
| Schedule | P | F→P ([5](#fixed-in-this-pr), [11](#fixed-in-this-pr)) | P | P | P | P | P | pending | F→P ([5](#fixed-in-this-pr), [11](#fixed-in-this-pr)); [S6](#accepted-scanner-suggestions) |
| Live | F→P ([9](#fixed-in-this-pr)) | F→P ([11](#fixed-in-this-pr)) | P | P | P | P (pulse stops) | P | pending | F→P ([9](#fixed-in-this-pr), [11](#fixed-in-this-pr)) |
| Match detail | P | P | P | **F→P** ([fix 1](#fixed-in-this-pr)) | P | P | P | pending | X ([S1](#accepted-scanner-suggestions)) |
| Live stream | P | P | P | P | P | P | P | pending | P |
| Predict | P | P | P | P | P | P | P | pending | P |
| Venue check-in | P | P | P | P | P | P | P | pending | P |
| Rewards | F→P ([7](#fixed-in-this-pr)); X ([S3](#accepted-scanner-suggestions)) | F→P ([7](#fixed-in-this-pr)) | P | P | P | P | P | pending | F→P ([7](#fixed-in-this-pr)); X ([S2, S3](#accepted-scanner-suggestions)) |
| Profile | P | F→P ([8](#fixed-in-this-pr)) | P | P | P | P | P | pending | F→P ([8](#fixed-in-this-pr), [10](#fixed-in-this-pr)) |
| Sheet: offline verification | P | P (Close action) | P | **F→P** ([fix 4](#fixed-in-this-pr)) | P | P | P | pending | P |
| Sheet: notifications | P | P (switches labelled) | P | **F→P** ([fix 3](#fixed-in-this-pr)) | P | P | P | pending | P |
| Sheet: ticket stub | P | P | P | **F→P** ([fix 2](#fixed-in-this-pr)) | P | P | P | pending | X ([S4](#accepted-scanner-suggestions)) |
| Detail sheets (venue, sport, legend) | P | F→P ([6](#fixed-in-this-pr)); Close action | — | P | P | P | P | pending | F→P ([6](#fixed-in-this-pr)); X ([S5](#accepted-scanner-suggestions)) |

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

Fixes 1–4 were found at 200% text, and fixes 5–11 by Accessibility Scanner. Each has a regression test in `LargeTextLayoutTest`, except fix 9, which is visual (rescanned on device).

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

These sheets weren't covered by the #84 layout test at all. A new test, `festSheetsAt200Percent`, now renders all three.

## Accepted exceptions

These need the Product Owner's sign-off.

| # | What | Why it's accepted | Sign-off |
|---|---|---|---|
| E1 | **Phone landscape** (everything except the live stream) is out of scope. At 200% the nav rail's last item runs off the bottom. Since #120, phone landscape also fills the screen width (it was capped at 820 dp). | Product Owner decision, 7 Dec 2026: phones are used in portrait. Only the live stream is watched in landscape, full screen. Tracked in #121. | PO, 7 Dec 2026 (in chat) |
| E2 | **Bottom nav labels** stop growing at 1.5×. Holding a tab shows its name at full size. | Five tabs don't fit at 2× on a 360 dp phone. Agreed on #84 (option A). | Agreed on #84 |
| E3 | Under reduce motion, the **text cursor** keeps blinking. | Platform convention: system cursors keep blinking too. Decided on #81 / PR #117. | Decided on #81 |
| E4 | **Profile setup at 200%**: a long email address wraps mid-address ("…@gm / ail.com"). | An address has no spaces to break at, so wrapping is the only way to show it all. Nothing is cut off. | **Needs PO sign-off** |

## Tablet nav change (#120)

The Product Owner asked during the audit for the tablet nav to be fixed in this PR.

- **Tablet portrait** uses the phone's bottom bar. The side rail is only for landscape (`useNavigationRail = isTablet && isLandscape`).
- **The rail's five tabs** spread evenly down its full height, instead of bunching under the logo.
- **Tablets fill the screen.** The app used to be capped at 820/1080 dp wide and centred, which left the rail floating in an empty band. Now it runs edge to edge.

- **The Live hero on a landscape tablet** has a height cap. A full-width 16:9 photo filled the screen, so it now takes 45% of the screen height, growing with text size up to 80% so the pills and caption still fit. Phones and tablet portrait keep 16:9. Evidence: `tablet-live-hero-landscape.jpg`.

Checked on the Lenovo tablet in both orientations, at 100% and 200%. New tests: `railTabsSpreadOverItsFullHeight`, `liveHeroIsCappedOnALandscapeTablet` and `liveHeroKeepsItsShapeOnAPhone`. The layout unit test now expects a bottom bar in tablet portrait.

## Accepted Scanner suggestions

Scanner reports *suggestions*, not WCAG failures. Each one left after the fixes was reviewed and is accepted for the reason given. They need the Product Owner's sign-off.

| # | Screen | Suggestion | Why it's accepted |
|---|---|---|---|
| S1 | Match detail | "LIVE" and "ERA 1 • AADI" in the score card repeat the status and era rows below. | The same words mean the same thing in both places. Neither is a control. |
| S2 | Rewards | Two "Check-In" buttons (in the coins card and the actions row). | Both open the same venue check-in, so the same name is correct. |
| S3 | Rewards | Low contrast on "Need 80 more" (and similar) text. | That text is on a disabled button. WCAG 1.4.3 exempts inactive controls. |
| S4 | Ticket stub | Two "Close" buttons (the × and the button at the bottom). | Both close the sheet. |
| S5 | Legend sheet | Image contrast on the portrait photo. | It's a photograph, not text or a control. WCAG 1.4.11 doesn't cover it. |
| S6 | Schedule (tablet) | "Unexposed text: ERA 2 e VIRASAT". | A false positive: the badge's text "ERA 2 • VIRASAT" is exposed, and Scanner's text recognition read the "•" as "e". |

### Scanner evidence

Before the fixes, the phone had 14 suggestions on 8 screens and the tablet 17 on 7 screens. After the fixes, only S1–S6 are left. Every other screen reports "No suggestions".

## Follow-up tickets

| Ticket | What | Why it isn't in this PR |
|---|---|---|
| #120: tablet layout | Bottom nav bar in tablet portrait and side rail in landscape. The rail's items spread over its full height. The app fills the whole screen. | **Done in this PR**, at the PO's request (8 Dec 2026). See the tablet nav change below. |
| #121: phone orientation | Phones stay in portrait. A full-screen button on the live stream opens it in landscape. | New behaviour. The stream screen is still a placeholder. |
| iOS VoiceOver focus return | `AccessibilityFocusReturn.ios.kt` is a no-op, so VoiceOver focus doesn't return to the trigger when a sheet closes. From #83's handoff. | Needs a Mac to build and verify. Confirm during the iOS pass. |

## TalkBack pass (manual)

TalkBack can't be driven reliably over adb: its speech log is encrypted, and it asks for phone permissions. This needs a person, on the Galaxy A15 at 100% text.

1. Settings → Accessibility → TalkBack → on.
2. On each screen in the results table, swipe right through every element. Check that:
   - each element reads a sensible name and role (for example "Schedule, tab, 2 of 5", or "Close, button")
   - the order follows the screen from top to bottom
   - the score reads sensibly, for example "164 for 4"
   - nothing is read twice, and no hidden element is reached
3. Open each sheet. Focus should stay inside it, and swiping back (or the Close action) should close it.
4. Record pass or fail per screen in the **TalkBack order** column above.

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
