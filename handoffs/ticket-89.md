# Ticket: #89 — [Core] Fix clipped and broken layouts at default text size

## Summary

This fixes the layout bugs found by a full-app survey on a real phone at normal (100%) text size:
- **Match detail scoreboard:** rebuilt as one column per team (code, score, full name). Team codes no longer break mid-word ("TI / ET") and full names are no longer cut ("PEC Chand").
- **Match detail header:** the status text now wraps in its own space, so the era badge always shows in full instead of as a single "E".
- **Era screens:** heritage sport descriptions now show their full "How it's played" text.
- **Rewards:** the header button reads "Scan QR", so it fits on one line.
- **Profile setup:** error messages show in full.
- **Everywhere else:** every remaining line-limited text now ends with "…" instead of silently dropping words. No layout logic changed outside match detail.

## Files changed

### Screens with visible fixes

- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/screens/MatchDetailScreen.kt`:
  - New private `TeamScoreColumn`: a code in `monoBig`, the score in `score` style and the full name in `title` style, each with ellipsis. It replaces the single row of code, score, separator, score and code.
  - The header row's status text gets `Modifier.weight(1f)` and wraps freely, so `LivePill`/`Pill` and `EraBadge` keep their natural width.
- `.../ui/screens/EraDetailScreen.kt` — the "How it's played" text loses `maxLines = 3`.
- `.../ui/screens/RewardsScreen.kt` — the label "Scan Ground QR" becomes "Scan QR" (approved by the PO in #89). Two item texts get an ellipsis.
- `.../ui/screens/ProfileSetupScreen.kt` — the error message loses `maxLines = 3`.

### Ellipsis sweep (no layout change, only "…" where text overflowed)

- `.../ui/components/PaperKit.kt` (3 texts), `.../ui/screens/HomeScreen.kt` (6), `.../ui/screens/LiveScreen.kt` (2), `.../ui/screens/ProfileScreen.kt` (3) and `.../ui/screens/ScheduleScreen.kt` (2): `overflow = TextOverflow.Ellipsis` added next to the existing `maxLines`, plus the `TextOverflow` import where it was missing.

### Evidence

- `docs/screenshots/ticket-89/*.jpg` — 7 before/after pairs, with `main` on the left and this branch on the right:
  - The live cricket match detail (AADI)
  - Match details for the first card on Day 1 (AADI), Day 2 (VIRASAT) and Day 3 (UDAAN)
  - AADI heritage cards (two scroll positions)
  - Rewards
- `docs/screenshots/ticket-89/remaining_matches_after.jpg` — after-only shots of the other four match details (kabaddi live, kho-kho, and the finished hockey and football matches), added after manager review.

## How to test

1. `./gradlew :shared:testAndroidHostTest` — passes: 14 tests, 0 failures. No new tests: the fixes are visual, and the repo has no UI or screenshot test setup yet.
2. `./gradlew :androidApp:assembleDebug` — builds.
3. On a phone at default text size:
   - **Match detail:** Home → Live Now → tap the live cricket card. "TIET 164/4 vs PEC 138/6" should show on one line each with full names below, and "ERA 1 • AADI" should show in full.
   - **Every scoreboard:** Schedule → each day → tap the first card. Each one should look right, including the long "LNMIIT" code and the wrapped "PREDICTIONS OPEN • 4-BOARD 5+3 CLASH".
   - **Era descriptions:** Home → Evolution of Sports → Aadi, then scroll. Every "How it's played" should end in a full sentence.
   - **Rewards:** the "Scan QR" and "Check-In" buttons should each be on one line.
4. Repeated check (24 `maxLines` calls in `commonMain`, 0 without `overflow`): run the scan script used in this session, or `grep -rn "maxLines" shared/src/commonMain` and eyeball each call.

Verified here:
- Steps 1–3 on a Samsung SM-A156E (Android 16, font scale 1.0), using the screenshots above.
- Step 4 via script.

## Acceptance criteria

- **Met:** on match detail, no team code or name breaks or is cut off, and the era badge is fully visible. Checked on all 8 demo matches: the 4 in the before/after pairs, plus kabaddi (live), kho-kho (upcoming), and hockey and football (final) in `remaining_matches_after.jpg`. The finished hockey match's long status line wraps to four lines beside the badge, which is expected now that it wraps freely.
- **Met:** heritage sport descriptions show their full text. Checked on AADI. The same composable renders every era.
- **Met:** the Rewards header buttons fit on one line, with "Scan QR".
- **Met:** every `Text` with `maxLines` in `commonMain` sets `overflow = TextOverflow.Ellipsis` (24 of 24).
- **Met:** before and after screenshots of match detail, an era screen and Rewards are committed and linked from the PR.
- **Partly met:** CI is pending until the PR opens. Checked on Android. **iOS is untested** (Windows only, no Mac). The changes are shared Compose code with no platform-specific parts.

## Deviations / decisions

- **The scoreboard puts "vs" between the teams instead of "-" between the scores.** With scores inside each team's column, "vs" reads better and needs less width.
- **The team code is smaller (22 sp instead of 34 sp) and muted,** so the score stays the biggest thing on the plate, as on a broadcast score bug.
- **The status text wraps freely instead of being capped.** A 2-line cap cut "…5+3 CLASH" on the chess match, and that text is content.
- **The profile-setup error message is no longer limited to 3 lines.** An error the user needs to act on shouldn't be cut off.

## Open questions / follow-ups

- **Seen during the check, outside this ticket:** finished matches (hockey, football) still show a "Predict Winner" button, and going back from match detail resets Schedule to Day 2. This PR changes neither (the Predict button and Schedule navigation are untouched in the diff).

- **iOS visual check** when Mac access is available. It can be done alongside the iOS check for #82 (PR #88).
- **Interaction with #82 / PR #88:** both branches touch different lines. `Paper.muted` on the scoreboard codes stays AA under #82's colours (`muted` on `dark` is 5.6:1). Expect no merge conflict, but re-run CI after whichever merges second.
- **The 200% text size work stays in #84:** fixed heights, the Dynamic Type pass-through, and checking these new layouts at large fonts.
- **The phone now has this branch's build installed,** without #82's colours. Reinstall from whichever branch you want to look at next.
