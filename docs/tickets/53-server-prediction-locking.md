# [VIJAY] Save and lock predictions on the server

Issue: #53

**Part of #47**

## Summary
Persist predictions through trusted backend functions so an athlete can submit or revise a prediction only before the authoritative match status changes to LIVE.

## Backlog ID
E4.9a

## Scope
- Add authenticated callable functions to create and revise a user's prediction; derive the athlete ID from Firebase Auth context.
- Read authoritative match status from the schedule/results service in #52 and reject submissions or edits once a match is LIVE or completed.
- Store one prediction per athlete and match, validate winner and bonus answer IDs/options against the match definition, and record server timestamps.
- Update the shared repository/store adapter to use these functions while preserving existing prediction screens.
- Add emulator tests for create, revise-before-start, reject-after-start, invalid answers, and cross-user access denial.

## Acceptance criteria
- [ ] A signed-in athlete can create and revise only their own prediction while the match is UPCOMING.
- [ ] The server rejects edits when the match is LIVE or completed, regardless of client state.
- [ ] Client-supplied user IDs are ignored or rejected; identity comes from verified auth context.
- [ ] Invalid match IDs, winners, and bonus answers are rejected without changing stored predictions.
- [ ] Shared app flows use the backend repository implementation without screen changes.
- [ ] Emulator and shared tests cover the allowed and rejected cases.

## Out of scope
Automatic grading, points, leaderboards, goodies/redemption, and live score streaming.

## Depends on
#52

## Platforms
Both Android and iOS.
