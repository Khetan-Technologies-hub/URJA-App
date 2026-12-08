# Handoff — Ticket #127

**Ticket:** #127 — [Core] Give the profile-setup fields their visible label as their spoken name
**Branch:** `ticket-127-profile-field-labels` (base `main`)

## Summary

On Profile setup, each editable field (roll number, branch, college, phone) now has its visible label inside the field's own `decorationBox`. The label is part of the edit box's semantics node, so a screen reader announces the label, then the value or hint, then "edit box". The label is no longer a separate item, so it isn't read twice. Tapping the label also focuses the field. The visible layout is unchanged: label above a bordered box.

## Files changed

- `shared/src/commonMain/.../ui/screens/ProfileSetupScreen.kt`: `ProfileField` is now one `BasicTextField`. Its `decorationBox` draws the label, then the bordered box with the placeholder and the text.
- `shared/src/androidHostTest/.../ui/LargeTextLayoutTest.kt`: new `profileSetupFieldsReadTheirLabelAndValue`. For each of the four labels it checks that:
  - exactly one edit box (a node with `SetText`) has the label as its first text;
  - the label appears only once in the merged tree.

  It then types a roll number and checks the node carries both the label and the value. `profileSetupAt200Percent` still passes.
- `docs/accessibility-audit.md`:
  - the Profile setup row's Names / roles and TalkBack order cells are now F→P, linked to #127;
  - the status note and the follow-up table say it's fixed.

## How to test

1. `./gradlew :shared:testAndroidHostTest` and `./gradlew :androidApp:assembleDebug` pass.
2. On an Android phone with TalkBack:
   - sign in with Google as a new athlete, so Profile setup shows;
   - swipe through the fields: each reads like "ROLL NUMBER, e.g. 102403408, edit box", and after typing, "ROLL NUMBER, 100000001, edit box";
   - the label is never a separate stop.

## Acceptance criteria

- [x] **Each field reads its label, its value or hint, and "edit box".** Met at the semantics level: the host test shows the label and the value on the same edit-box node. Not heard on a device; that belongs to the audit's live TalkBack listen.
- [x] **The visible label is part of the spoken name (2.5.3).** Met: the name starts with the exact visible label.
- [x] **The label isn't read twice.** Met: the label exists once in the merged tree.
- [x] **A host test in `LargeTextLayoutTest` covers it, and the 200% layout test still passes.** Met.
- [x] **`docs/accessibility-audit.md`: the Profile setup TalkBack row links here, and is updated to P.** Met (F→P with the issue link).

## Deviations / decisions (made without the Manager)

1. **Label inside `decorationBox`**, not Material 3 `OutlinedTextField`. Material's floating label would change the look, and the ticket says to keep the design.
2. **The label stays in capitals** ("ROLL NUMBER"), as shown. TalkBack reads it as words. Changing the visible text to sentence case would be a design change.
3. Marked **F→P** in the audit from the semantics check. The live TalkBack listen before release should confirm the wording.

## Open questions

- iOS VoiceOver: not checked (no Mac). The change is shared Compose code, so it should behave the same; that belongs to the #123 iOS pass.
