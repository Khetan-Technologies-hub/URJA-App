# [VIJAY] Grade results and serve points and leaderboards

Issue: #54

**Part of #47**

## Summary
When an authoritative final result is published, grade each eligible prediction exactly once, update the points ledger, and serve individual and college leaderboards from backend-owned data.

## Backlog ID
E4.9b

## Scope
- Trigger grading from the final-result state published by #52; use the existing `PointsConfig` and `DefaultPredictionGrader` rules as the agreed scoring reference.
- Make grading idempotent so retries or duplicate result events never award points twice.
- Store ledger entries and prediction grading results in a server-controlled transaction or equivalent atomic operation.
- Add callable reads for the athlete's ledger and individual/college leaderboards; identify the signed-in athlete from auth context.
- Replace client-side grading and seed leaderboard reads in the shared repository/store without changing screens.
- Add emulator tests for winner-only, partial, perfect-sweep, wrong-answer, duplicate-result, ledger-balance, and leaderboard cases.

## Acceptance criteria
- [ ] Results are graded using the documented scoring rules, including the perfect-sweep bonus.
- [ ] Duplicate processing cannot double-credit points.
- [ ] Ledger balance equals the sum of server-issued transactions.
- [ ] Leaderboard responses are derived from server-owned point totals and include the signed-in athlete's row.
- [ ] Client writes cannot directly alter grading results or point totals.
- [ ] Shared screens read the backend repository implementation without UI changes.
- [ ] Emulator tests cover scoring, idempotency, ledger invariants, and leaderboard reads.

## Out of scope
Prediction create/lock, live score transport, attendance verification, and goodies redemption.

## Depends on
#52 and #53

## Platforms
Both Android and iOS.
