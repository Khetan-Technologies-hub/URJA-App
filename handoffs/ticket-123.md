# Ticket: #123 — [QA] Finish the accessibility audit on iOS and TalkBack

## Summary

This PR finishes the **Android half** of #123. The iOS half needs a Mac, so #123 stays open for it (option (a), agreed at the start).

- **Sign-in sheet:** Accessibility Scanner reports "No suggestions", on the Galaxy A15, signed out. The audit doc records it with a screenshot.
- **TalkBack order:** the column is filled in for every Android screen.
  - TalkBack itself can't be driven over adb on the A15, so this was a **reader-order pass**, not a live listen.
  - It combined a `uiautomator` walk of each screen on the device with a walk of the accessibility nodes Compose hands TalkBack, rendered in a Robolectric host test.
- **Five small fixes, 12–16:** each hides a decorative duplicate from readers or groups side-by-side cards. Each has a regression test that fails without it.
- **Two bigger problems ticketed:** #127 (profile-setup field labels) and #128 (spoken scores).
- **Sign-off:** E4 and S1–S6 are recorded as accepted. The Product Owner delegated that decision.
- **iOS focus return:** filed as #126.

## Files changed

### Screens and components (reader fixes)
- `shared/src/commonMain/.../ui/screens/LiveScreen.kt`: the team initials in `ScoreLine` ("TI", "PE") use `hideFromAccessibility()`. They repeat the name beside them (fix 12).
- `shared/src/commonMain/.../ui/screens/ProfileScreen.kt`: the avatar initials are hidden from readers the same way (fix 12).
- `shared/src/commonMain/.../ui/components/PaperKit.kt`: `SectionTitle` hides its section number ("01"), so readers go straight to the heading (fix 13).
- `shared/src/commonMain/.../ui/screens/EraDetailScreen.kt`: the Roman-numeral `chapterLabel` ("CHAPTER I") is hidden from readers. It repeats "CHAPTER 1 OF 4" (fix 14).
- `shared/src/commonMain/.../ui/screens/RewardsScreen.kt`: `ProductCard` and `WideRewardRow` set `isTraversalGroup = true`. Each card is then read in full before the next, instead of side-by-side cards being read row by row (fix 15).
- `shared/src/commonMain/.../ui/screens/Modals.kt`: in `NotificationPreferenceRow`, the title and description beside each switch are hidden from readers. The switch's own name already carries them (fix 16).

`hideFromAccessibility()` was chosen over `clearAndSetSemantics {}` because it keeps the texts' layout semantics. The #84 200% clipping test still measures them.

### Tests
- `shared/src/androidHostTest/.../ui/LargeTextLayoutTest.kt`: a new helper, `readerTexts()`, returns the texts not hidden from accessibility. Six new tests use it:
  - `liveScoreLinesDontReadTeamInitials`
  - `profileAvatarDoesntReadInitials`
  - `sectionNumbersAreNotRead`
  - `eraChapterIsReadOnce`
  - `notificationSwitchesAreReadOnce`
  - `rewardCardsAreReadOneCardAtATime`, which checks that every "N LEFT" stock line sits in a traversal group with no other stock line

  All six failed with the screen changes stashed and pass with them.

### Docs
- `docs/accessibility-audit.md`:
  - Status line: Android complete, iOS pending.
  - "What was audited" now includes the #123 commit.
  - TalkBack order column filled for every screen, and Profile setup's names cell set to **F** (#127).
  - Fixes 12–16 added.
  - E4 and S1–S6 sign-off, with a note on the delegation.
  - Follow-ups #126, #127 and #128.
  - The new "TalkBack pass (#123)" section: why it isn't a live listen, how it was run, results, limits, and the script for a live listen.
  - The sign-in Scanner result.
- `docs/screenshots/ticket-123/scanner-sign-in.jpg`: the signed-out sign-in screen beside Scanner's "No suggestions" result.

## How to test

1. Host tests: `./gradlew :shared:testAndroidHostTest`. The last run here: 103 tests, 0 failures.
2. Just the new tests: `./gradlew :shared:testAndroidHostTest --tests "*LargeTextLayoutTest.*Initials*" --tests "*LargeTextLayoutTest.sectionNumbersAreNotRead" --tests "*LargeTextLayoutTest.eraChapterIsReadOnce" --tests "*LargeTextLayoutTest.notificationSwitchesAreReadOnce" --tests "*LargeTextLayoutTest.rewardCardsAreReadOneCardAtATime"`.
3. On an Android phone with TalkBack on, 100% text:
   - **Live:** a match card reads team names without "TI" or "PE" before them.
   - **Profile:** the avatar initials aren't read, and "4-Era Digital Passport, heading" isn't preceded by a separate "01".
   - **Any era detail:** "CHAPTER 1 OF 4" is read once, with no "CHAPTER I" after it.
   - **Notifications sheet (bell):** each alert row is one item, "Match starting. Kickoff and start-time reminders, On, switch".
   - **Rewards:** swiping through the two-across grid finishes one card (photo, tag, name, price, stock, button) before the next.
4. Visually nothing changes. Every hidden text is still on screen.

## Acceptance criteria

- [ ] **Not met (iOS).** The iOS table in `docs/accessibility-audit.md` is filled in for every screen and check, with evidence. It needs a Mac, which this machine doesn't have. #123 stays open for it.
- [x] **Met, with a caveat.** The TalkBack order column is filled in for every Android screen. It comes from a reader-order pass, not a live TalkBack listen; see Deviations.
- [x] **Met.** Scanner shows no unresolved suggestions on the sign-in sheet ("No suggestions", 8 Dec 2026, A15).
- [ ] **Not met (iOS).** Xcode Accessibility Inspector shows no unresolved errors. It needs a Mac.
- [x] **Met.** E4 and S1–S6 each show the Product Owner's sign-off or are fixed. All are accepted under the PO's delegation; see Deviations.
- [x] **Met.** No unresolved fail rows, except ones linked to an open ticket. The remaining **F** cells link #127 or #128.
- [ ] **Partly met.** The audit doc records the iOS device, the iOS version and the commit audited. The commit is recorded (`2a9e52c` plus this branch). The iOS device and version wait for the iOS pass.
- [x] **Done (as a ticket).** VoiceOver focus return: not a small fix, because it needs UIKit and a Mac to verify. Filed as #126 and linked from the audit doc.
- [x] **Done.** The status line is updated.

## Deviations / decisions

- **Scope (option (a)):** only the Android half is in this PR. This was agreed at the start because there's no Mac. The PR says "Part of #123", not "Closes".
- **A reader-order pass, not a live TalkBack listen.** The developer asked for this to be done without them. TalkBack can't be driven over adb on the A15:
  - Injected swipes and Alt + arrow shortcuts didn't move its focus.
  - `sendevent` is blocked by SELinux.

  The column was instead filled from what TalkBack is *given*: the device's `uiautomator` tree, and the accessibility nodes walked in Robolectric. This doesn't cover what TalkBack actually says, focus staying inside sheets, focus returning to the trigger, or live-region announcements. The audit doc lists these limits and recommends a short live listen before release.
- **The Robolectric walker was a scratch tool**, not committed. Only the fixes and their focused tests are in the diff.
- **Fix 15 rests on Compose's documented default order**, which reads side-by-side content row by row. TalkBack wasn't heard doing it, and the uiautomator dump doesn't show traversal hints. The new test checks that the grouping is in place.
- **PO sign-off by delegation.** The Product Owner (who is also the developer) said "Do by your own" without having seen the app. E4 and S1–S6 were rechecked and accepted, and the doc says so plainly. The PO can reopen any of them.
- **Device changes made during the pass:**
  - **Galaxy A15:** signed out, then signed back in with the same Google account; sample profile values entered (roll 100000001, "Sample Branch", "Sample College", phone 9999999999).
  - **TalkBack:** turned on and off again. Its phone-access prompt was answered **Don't allow**.
  - **Accessibility Scanner's service:** turned on and off again.
  - **Debug build:** reinstalled on the A15 and the tablet.
  - **A stray input:** one Back press left URJA, and a later tap opened the Clock app from the home-screen widget. The activity log shows only Clock's alarm list was opened and scrolled; no alarm was edited. Both scripts now stop if URJA isn't in front.

## Open questions / follow-ups

- **#123 (open):** the iOS pass on an iPhone with the latest iOS: contrast, VoiceOver, 44 pt targets, Dynamic Type to AX5, Reduce Motion, Inspector. Record the device, version and commit.
- **#126:** iOS VoiceOver focus return.
- **#127:** profile-setup fields read their placeholder or value, not their label (WCAG 1.3.1, 2.5.3, 4.1.2).
- **#128:** spoken scores ("164 for 4"), and Match detail reading the short code before the name.
- **A live TalkBack listen** on the A15 before release, using the script in the audit doc.
- **Rewards "Need … more" buttons and Home's prediction chips** measure about 39–44 dp and 40 dp tall. That's under Android's 48 dp guideline, but WCAG 2.2 AA (2.5.8) only needs 24 px, and #66's Scanner run didn't flag them. They're noted here, not changed.
