# URJA'27 accessibility audit (WCAG 2.2 AA)

Ticket #66 · Part of #78 · Audit of the fixes in #81, #82, #83 and #84.

> **Status: Android audited, iOS pending.** Every Android row below was checked on real devices on
> 7 Dec 2026. Three things are still open before #66 can close:
>
> 1. **iOS**: every iPhone row, VoiceOver and Xcode Accessibility Inspector need a Mac.
> 2. **Android Accessibility Scanner**: not installed on the test devices yet. The tree audit
>    described below covers its touch-target and missing-label checks, but not its contrast check.
> 3. **TalkBack focus order**: the [manual TalkBack pass](#talkback-pass-manual) below needs a
>    person. TalkBack can't be driven reliably over adb.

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
| **Contrast** (#82) | The colour pairs are verified by the contrast tests from #82 (`ThemeContrastTest`), and the screenshots were reviewed by eye. Accessibility Scanner's contrast check is still **pending** (not installed). | Default |
| **Names and roles** (#83) | Tree audit: a `uiautomator` dump of every screen, checking that every clickable, checkable or long-clickable node has a text or content description, directly or from its merged children. Headings and the sheets' "Close" dismiss action were checked in code. | Default |
| **Focus order** (#83) | **Pending:** manual TalkBack pass. | TalkBack on |
| **Touch targets** (#83) | The same tree audit flags any interactive node smaller than 48 × 48 dp. Nodes cut off by the screen edge or a scroll edge were looked at one by one. They are full size when scrolled into view. | Default |
| **200% text** (#84) | `font_scale` 2.0, with a screenshot of every screen checked for clipped or split text. Backed by `LargeTextLayoutTest` in CI. | Font size 200% |
| **Reduce motion** (#81) | Every animation scale set to 0, then Home and Live captured twice, 1.5 s apart, and the pixels compared. Control run with animations on. | Remove animations |
| **Landscape and tablet** | Every screen captured on the tablet, in portrait and landscape, at 100% and 200%. | Rotation locked per run |
| **Accessibility Scanner** | **Pending:** install it from the Play Store on both devices, then scan each screen. | — |

## Results: Android

**P** = pass, **F→P** = failed and fixed in this PR, **X** = accepted exception, **—** = not applicable, **pending** = not yet run.

The **names / roles** and **touch targets** columns come from the tree audit, which is the same on the phone and the tablet. The **landscape / tablet** column is tablet-only. Phone landscape is out of scope ([E1](#accepted-exceptions)).

| Screen | Contrast | Names / roles | Touch targets | 200% text (phone) | 200% text (tablet) | Reduce motion | Landscape / tablet | TalkBack order | Scanner |
|---|---|---|---|---|---|---|---|---|---|
| Splash | P | P (logo labelled) | — | P | P | P | P | pending | pending |
| Sign-in sheet | P | P | P | P (test) | P | P | P (split layout) | pending | pending |
| Profile setup | P | P | P | X ([E4](#accepted-exceptions)) | P | P | P | pending | pending |
| Home | P | P | P | P | P | P (ticker stops) | P | pending | pending |
| Era detail: AADI | P | P | P | P | P | P | P | pending | pending |
| Era detail: VIRASAT | P | P | P | P | P | P | P | pending | pending |
| Era detail: UDAAN | P | P | P | P | P | P | P | pending | pending |
| Era detail: VIJAY | P | P | P | P | P | P | P | pending | pending |
| Schedule | P | P | P | P | P | P | P | pending | pending |
| Live | P | P | P | P | P | P (pulse stops) | P | pending | pending |
| Match detail | P | P | P | **F→P** ([fix 1](#fixed-in-this-pr)) | P | P | P | pending | pending |
| Live stream | P | P | P | P | P | P | P | pending | pending |
| Predict | P | P | P | P | P | P | P | pending | pending |
| Venue check-in | P | P | P | P | P | P | P | pending | pending |
| Rewards | P | P | P | P | P | P | P | pending | pending |
| Profile | P | P | P | P | P | P | P | pending | pending |
| Sheet: offline verification | P | P (Close action) | P | **F→P** ([fix 4](#fixed-in-this-pr)) | P | P | P | pending | pending |
| Sheet: notifications | P | P (switches labelled) | P | **F→P** ([fix 3](#fixed-in-this-pr)) | P | P | P | pending | pending |
| Sheet: ticket stub | P | P | P | **F→P** ([fix 2](#fixed-in-this-pr)) | P | P | P | pending | pending |
| Detail sheets (venue, sport, legend) | P | P (Close action) | — | P | P | P | P | pending | pending |

Every screen also keeps working with the nav labels capped at 1.5× ([E2](#accepted-exceptions)).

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

**Reduce motion.** With every animation scale at 0, the only pixels that change on Home between two frames 1.5 s apart are the countdown's seconds digit. On Live, nothing changes. In the control run with animations on, the score ticker on Home moves (changed area 984 × 165 px).

**Tree audit.** On every screen, every interactive node had a name. The only small or unlabelled nodes reported were cut off by the screen or a scroll edge: the next card peeking above the nav bar, chips at the end of a horizontal row, and buttons below the fold. Each is full size and labelled when scrolled into view.

## Fixed in this PR

All four were found at 200% text. Each has a regression test in `LargeTextLayoutTest`.

| # | Screen | Problem | Fix |
|---|---|---|---|
| 1 | Match detail | Team names broke mid-word: "PEC Chandiga / rh", "NIT Jalandhar", "NIT Kurukshetra". The #84 test exempted team names, so it missed this. | The name allows at most one line per word, and steps its size down rather than splitting a word. New test: `matchDetailNeverSplitsATeamNameWordAt200Percent`. |
| 2 | Ticket stub | The "OFFLINE READY" pill stacked letter by letter, and the pass code split as "#URJ-4 / 092". | The pill drops below the eyebrow, and the date/gate/pass row wraps rather than squeezing into thirds (`SpreadRow`, from #84). |
| 3 | Notifications sheet | On a 360 dp phone, "Notifications" split mid-word, and "1h ago" was squeezed to one character wide. | At large text, the close button moves up beside the eyebrow, and the time drops to its own line. This applies to all three sheet headings. |
| 4 | Offline verification | The match name in "Checking in at" was squeezed by the era badge. | At large text, the badge moves up beside the eyebrow. |

These sheets weren't covered by the #84 layout test at all. A new test, `festSheetsAt200Percent`, now renders all three.

## Accepted exceptions

These need the Product Owner's sign-off.

| # | What | Why it's accepted | Sign-off |
|---|---|---|---|
| E1 | **Phone landscape** (everything except the live stream) is out of scope. At 200% the nav rail's last item runs off the bottom. | Product Owner decision, 7 Dec 2026: phones are used in portrait. Only the live stream is watched in landscape, full screen. Tracked in the phone-orientation ticket (number added once filed). | PO, 7 Dec 2026 (in chat) |
| E2 | **Bottom nav labels** stop growing at 1.5×. Holding a tab shows its name at full size. | Five tabs don't fit at 2× on a 360 dp phone. Agreed on #84 (option A). | Agreed on #84 |
| E3 | Under reduce motion, the **text cursor** keeps blinking. | Platform convention: system cursors keep blinking too. Decided on #81 / PR #117. | Decided on #81 |
| E4 | **Profile setup at 200%**: a long email address wraps mid-address ("…@gm / ail.com"). | An address has no spaces to break at, so wrapping is the only way to show it all. Nothing is cut off. | **Needs PO sign-off** |

## Follow-up tickets

| Ticket | What | Why it isn't in this PR |
|---|---|---|
| Tablet layout (number added once filed) | Bottom nav bar in tablet portrait and side rail in landscape. The rail's items spread over its full height. The app fills the whole screen: today it's capped at 1080 dp wide and centred, which leaves empty bands in tablet landscape. | Layout change requested by the PO during the audit, not an accessibility fix. |
| Phone orientation (number added once filed) | Phones stay in portrait. A full-screen button on the live stream opens it in landscape. | New behaviour. The stream screen is still a placeholder. |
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
