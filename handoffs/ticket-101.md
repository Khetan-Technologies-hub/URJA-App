# Handoff — Ticket #101

**Ticket:** #101 — [VIJAY] Grade results and keep the points ledger on the server
**Branch:** `ticket-101-grading-points`, from `main` (#100, PR #137, merged on 2026-12-09).

**Depends on #143 before deploy.** Grading finds predictions with a collection-group query on `matchId`, which needs the collection-group index that #143 adds in `firestore.indexes.json` (and deploys through `firebase.json`). The emulator doesn't check indexes, so the tests pass without it; in production the trigger would fail and keep retrying. Merge #143 first, deploy the indexes (`firebase deploy --only firestore:indexes`), wait for the index to finish building, then deploy the functions.

## Summary

- **Grading:** when a match goes LIVE → COMPLETED, a trigger grades every prediction with the app's `DefaultPredictionGrader` rules (winner, each bonus question, perfect sweep).
  - It writes the result on the prediction and a `prediction_{matchId}` ledger entry, and updates the athlete's account, in one transaction per prediction.
  - A repeated event grades nothing twice.
- **One credit path:** every ledger write (welcome, prediction, check-in, adjustment) goes through `applyCredit`, which updates `pointsAccounts/{uid}` in the same transaction. So `availablePoints` always equals the ledger's sum. The #85 check-in claim now uses it as well.
- **Config:** `config/points`, editable by owners (`updatePointsConfig`, audited), with today's app values as defaults.
- **Callables:**
  - `awardWelcomeBonus` (once);
  - `adjustPoints` (owner; reason required; never below 0; audited);
  - `getMyPointLedger`, `getLeaderboards` (with the caller's rank) and `getMyRank`.
- **Leaderboards:** `leaderboards/individual` (top 100, display name and college only) and `leaderboards/colleges`, rebuilt after grading and hourly. Basis: **prediction-only** `totalPoints`, the default for spec §11 Q5.

## Files changed

- `functions/src/points.ts` (new):
  - `DEFAULT_POINTS_CONFIG`, `readPointsConfig`, `updatePointsConfigHandler`;
  - `readCreditContext` and `applyCredit`;
  - `awardWelcomeBonusHandler`, `adjustPointsHandler`, `getMyPointLedgerHandler`;
  - `rebuildLeaderboards`, `getLeaderboardsHandler`, `getMyRankHandler`.
- `functions/src/grading.ts` (new): `gradePick` (pure rules), `gradeCompletedMatch` (idempotent per prediction; rebuilds leaderboards), `isCompletion`.
- `functions/src/predictions.ts`: `getMyPredictions` returns grading fields once graded.
- `functions/src/checkins.ts`: the claim credits through `applyCredit` (keeps the claim time as `createdAt`).
- `functions/src/index.ts`: the six callables, the `gradeMatchOnCompletion` trigger (9-minute timeout) and `rebuildLeaderboardsHourly`.
- `functions/test/points.test.ts` (new, 5 tests):
  - grading rules: winner-only 100, partial 250, sweep 550, wrong winner 350 with no sweep, no questions means no sweep;
  - an end-to-end completion: four athletes graded once, the repeat grades 0, account equals ledger sum, the leaderboard order and ties, colleges, the caller's rank, no uids on the board;
  - the welcome bonus once, and it isn't leaderboard points;
  - config (owner only, range, unknown field; the new value applies to the next grading) and adjustments (never negative, reason required, audited);
  - Firestore rules (no client writes to accounts, boards, config or ledger).
- `functions/README.md`: "Points, grading and leaderboards (#101)".

## How to test

`npm --prefix functions test`: 71/71 against the emulators (this branch includes #100). I used a copy of `firebase.json` on other ports.

## Acceptance criteria

- [x] **Winner-only, partial, perfect-sweep and wrong cases grade correctly; duplicate events never double-credit.** Met.
- [x] **`availablePoints` always equals the sum of the user's ledger entries.** Met: checked after grading, welcome and adjustment, and check-ins now use the same path.
- [x] **Leaderboards come only from server totals and include the caller's rank.** Met.
- [x] **Clients can't write grades, ledgers, accounts or leaderboards.** Met (rules test).

## Deviations / decisions (made without the Manager)

1. **Leaderboard basis is prediction-only points** (`totalPoints`). This is the ticket's default while spec §11 Q5 is open. Check-ins, bonuses and adjustments affect only the wallet.
2. **Bonus question rewards come from each question** (`pointsReward`, set when the fixture is made); config only provides the defaults for new questions. Winner and sweep points come from config at grading time.
3. **Check-in points and the daily limit** still use #85's constants (the same values as the config). Reading them from config is a small follow-up if owners need to change them.
4. **Display name and college** on the leaderboard come from `users/{uid}` (`name`, `collegeId`/`college`) at the time of the last credit. Names change on the board after the next credit or rebuild.
5. **Ties share a rank**, and only athletes with at least one graded prediction appear on the board.
6. **`awardWelcomeBonus` is a callable** the app calls after first sign-in. It's idempotent, so calling it on every sign-in is safe. The client-side welcome bonus in `userStates` is replaced in #102.
7. **Needs #143's index before deploy** (see the top of this report).
8. **`gradeMatchOnCompletion` has `timeoutSeconds: 540`.** It grades one transaction per prediction, so a popular match could outrun the 60-second default.

## Changes after manager review

- Recorded the #143 index dependency and the deploy order here, in the PR and in `functions/README.md`; removed the out-of-date "merge #137 first" note.
- `gradeMatchOnCompletion` timeout raised to 540 seconds.
- `functions/test/checkins.test.ts`: after a claim, concurrent claims and the six-claim day, `pointsAccounts.availablePoints` equals the ledger sum and `totalPoints` stays 0.
- `readPointsConfig` returns only the settings, so `updatedAt` and `updatedBy` no longer leak into `updatePointsConfig`'s response (tested in `points.test.ts`).

## Open questions

- PO (spec §11 Q5): should leaderboard points include check-ins and bonuses?
- Should a regrade (`amendResult`) exist for wrong results? Not in this ticket. The same callable could re-run grading if the trigger ever gives up after its retries.
