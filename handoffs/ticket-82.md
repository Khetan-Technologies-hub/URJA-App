# Ticket: #82 — [Core] Meet WCAG AA text contrast in every era

## Summary

This adds `ThemeContrastTest`, a shared unit test that lists every foreground-on-background colour pair the paper theme puts on screen and checks each against WCAG 2.2 AA: 4.5:1 for normal text, 3:1 for large text and for non-text UI that identifies a control. On `main` the test fails on 13 pairs. Six token changes in `UrjaTheme.kt` make it pass. Each is the smallest darkening or lightening that passes, keeping the same hue: `mutedInk`, `live`, `ruleStrong`, `darkRaised`, `gold`, and a new `liveTint`. Two call sites moved to text-safe tokens, and deliberate exemptions are documented next to the tokens. Before and after screenshots from a real Android phone are committed under `docs/screenshots/ticket-82/`.

## Files changed

### Theme

- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/theme/UrjaTheme.kt` — token changes, each with a comment giving the old value and the reason:
  - `mutedInk` `#887C6C` → `#6E6457`: secondary text was 3.2–3.7:1 on paper; now at least 4.5:1 on page, nav and card.
  - `live` `#DC4040` → `#BE1E1E`: fixes error text and the "LIVE" eyebrow on paper, plus white labels on live badges.
  - `liveTint` (new, `live` at 8% alpha): the wash behind the Home "FEST IS LIVE" text. It replaces a 12% inline tint that failed near the bottom of the page gradient.
  - `ruleStrong` `#A0927C` → `#8E7F66`: input, checkbox and outline-control borders now reach 3:1 on paper and white (WCAG 1.4.11).
  - `darkRaised` `#8A5A45` → `#845540`: `muted` text on brick chips was 4.43:1.
  - `gold` `#D48838` → `#D79044`: `ink` labels on gold fills (leading-team chip, "Predict Winner" button) were 4.24:1.
  - Documentation only: `disabledText` is exempt as disabled text, and the VIJAY `fill` must not be used as text on `card`. The VIJAY comment's ratio is corrected from 4.9:1 to 5.1:1.

### Call sites

- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/App.kt` — the splash loading spinner uses `goldInk` instead of `gold`, which was 2.6:1 on the page.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/screens/HomeScreen.kt` — the "FEST IS LIVE" strip uses `Paper.liveTint`.

### Tests

- `shared/src/commonTest/kotlin/com/khetantechnologies/urja/ui/theme/ThemeContrastTest.kt` (new) — 3 tests:
  - The ratio function matches known WCAG values (21:1 for black on white, 4.54:1 for `#767676` on white, and the ratio is symmetric).
  - Every pair in the catalogue meets its threshold. A failure lists each pair that fell short, with its ratio.
  - Every era appears in the catalogue.

### Evidence

- `docs/screenshots/ticket-82/*.jpg` — 13 before/after pairs, with `main` on the left and this branch on the right, plus `zoom_comparison.jpg`, which crops the changed areas side by side (added after the Product Owner asked how visible the change is). The pairs cover:
  - Home (top and scrolled), Schedule, Live, Rewards and Profile
  - The era screen for each of AADI, VIRASAT, UDAAN and VIJAY
  - A match detail for each of AADI, VIRASAT and UDAAN

## How to test

1. `./gradlew :shared:testAndroidHostTest` — passes: 17 tests, 0 failures, including `ThemeContrastTest` (3).
2. To see the test catch a regression, set `Paper.mutedInk` back to `0xFF887C6C` and re-run. It fails with "mutedInk on card: 3.22:1 (needs 4.5:1 for Text)".
3. `./gradlew :androidApp:assembleDebug` — builds.
4. Install on a device and compare against `docs/screenshots/ticket-82/`. Secondary grey text is a little darker. LIVE red is deeper. Input and checkbox borders are firmer. Gold buttons are a touch lighter.

Verified here:
- Steps 1–3 on Windows.
- Step 4 on a Samsung SM-A156E (Android). The screenshots were taken on it, signed in with Google, with a test profile that uses sample values.

## Acceptance criteria

- **Met:** `ThemeContrastTest` exists in `commonTest`, runs in the `:shared:testAndroidHostTest` task that CI runs, and fails when a pair drops below its threshold. It failed on 13 pairs against `main`'s colours before the fix.
- **Met:** every ❌ row in the ticket is resolved:
  - `mutedInk` on `page` and `card`: passes after darkening.
  - `gold` as text: neither of the 2 uses is actually text. The spinner moved to `goldInk`. The Rewards trophy icon is decorative (no `contentDescription`) and is documented as exempt.
  - `live` on `page`: passes after darkening.
  - `VijayAccent.fill` as text on `card`: no call site does this (the one use in `HomeScreen.kt` is commented out). It's documented as "use `ink`", and the test checks `fill` only as a badge shape (3:1).
- **Partly met:** the screenshots cover Home, Schedule, Rewards and an era screen for all four eras, before and after.
  - Match details exist for AADI, VIRASAT and UDAAN only. The demo schedule has no VIJAY match, so VIJAY is covered by its era screen.
  - Android only.
- **Partly met:**
  - CI hasn't run yet, because there's no PR. Local tests and the Android build pass.
  - Checked on Android. **iOS is untested**: this work was done on Windows, with no macOS or Xcode. The changes are shared Kotlin colour constants, so iOS renders the same values, but nobody has looked.

## Deviations / decisions

- **More pairs than the ticket's table.** The test found and fixed 4 problems the ticket doesn't list:
  - White on the LIVE badge (4.32:1)
  - "FEST IS LIVE" on its tinted strip (3.38:1)
  - `muted` on `darkRaised` (4.43:1)
  - `ink` on `gold` (4.24:1)

  It also found that `ruleStrong` (input and checkbox borders) failed the 3:1 non-text check the ticket's scope asks for. All of these are inside the ticket's scope ("every text colour on background pair the theme defines").
- **`gold` lightened slightly rather than darkened.** `ink` on `gold` needed more contrast, and lightening `gold` was the smallest change that also kept its hue. Decorative gold on paper gets slightly fainter, which is allowed because it's exempt. Gold is never used as text on paper.
- **The FEST IS LIVE fix is at the call site, not a darker `live`.** Lightening that one strip's tint from 12% to 8% passed the check and avoided pushing `live` towards maroon everywhere.
- **The test catalogue is hand-maintained.** It names the pairs used on screen rather than every token on every background. Its KDoc asks contributors to add a row when a new pair reaches the screen. After manager review it also covers text on the white input fill (typed value and placeholder hint).
- **Screenshots are committed to the repo** (2 MB of JPEG). Nothing in PROCESS.md says where PR screenshots go, and this way the PR body can link them.
- **The new hex values are suggestions.** The ticket says "darken rather than replace", and no design file was attached.

## Open questions / follow-ups

- **Designer or PM sign-off on the new hex values,** and Product Owner Gate 1 for #82, which still says "Awaiting Product Owner review".
- **An iOS visual check** by someone with macOS and Xcode.
- **The VIJAY colour mismatch.** `CLAUDE.md` describes VIJAY as saffron `#FF8A1F` on dark, but the code uses steel blue `#4A6FA5`. This ticket doesn't touch it. Raise it with the PM.
- **`CLAUDE.md` is out of date on sign-in.** It still describes the demo credentials and the "One-Tap Demo Pass", but the app now requires Google sign-in.
- **A team-name wrapping bug on the AADI match detail.** The scoreboard splits the team codes, showing "TI / ET" and "PE / C". It happens on `main` too and belongs with #84 (200% text).
- **A test profile was saved to Firebase** for the Khetan Technologies Google account while taking the screenshots: roll `000000000`, branch `Sample`, college `Sample College`, phone `9999999999`. Clear it if it shouldn't stay.
