# Handoff — Ticket #102

**Ticket:** #102 — [VIJAY] Show server points, ledger and leaderboards in the app
**Branch:** `ticket-102-server-points`, **stacked on `ticket-101-grading-points`** (PR #144, itself stacked on #137). Merge #137, then #144, then this.

## Summary

- **For a Firebase athlete:**
  - the balance and ledger come from `getMyPointLedger`, with times formatted in IST from `createdAt`;
  - leaderboards, the caller's rank and college standings come from `getLeaderboards`;
  - reward tiers, the rank ladder and "ways to earn" come from a new **`getPointsConfig`** callable (owners edit `config/points` from #101).
  - These load on sign-in, after `awardWelcomeBonus` (idempotent), and again on every pull-to-refresh, so a grading appears after refresh.
- **The seeded transactions and leaderboard rows are gone** for them. The ledger is never copied into `userStates`.
- **No client path adds points** for them:
  - the registration bonus isn't credited;
  - the device check-in flow and redemption refuse, the latter with a clear message;
  - the cheer and hype counters don't change;
  - `claimInteractiveBonus` is removed (nothing called it).
- The rank ladder and "ways to earn" now come from config. The fake "+50 Fun-Zone QR" is gone for everyone.
- **The demo account** keeps its demo ledger, board and tiers.

## Files changed

- Backend:
  - `functions/src/points.ts`: `getPointsConfigHandler`;
  - `functions/src/index.ts`: the `getPointsConfig` callable;
  - `functions/test/points.test.ts`: tests for it;
  - `functions/README.md`.
- `shared/.../data/PointsMapping.kt` (new): `PointsRepository`, the DTOs, `istLedgerLabel`, and the ledger, board and college mappers.
- `shared/.../data/FirebaseUrjaRepository.kt`: the four points callables.
- `shared/.../data/DemoUrjaRepository.kt`: implements `PointsRepository` (not server).
- `shared/.../model/UrjaModels.kt`: `PointSource.REFUND` and `ADJUSTMENT`.
- `shared/.../state/UrjaAppStore.kt`:
  - `usesServerPoints`, `serverBoards`, `pointsConfig`, `loadServerPoints`;
  - the server branches for board, rank, colleges and tiers;
  - `rankName`, `rankTierLabel`, `nextRank`, `waysToEarn`;
  - the credit guards; `claimInteractiveBonus` removed;
  - the sign-in, refresh and sign-out hooks.
- `shared/.../ui/screens/RewardsScreen.kt`, `ProfileScreen.kt`: the rank ladder and "ways to earn" from the store.
- `shared/.../ui/content/FestShowcase.kt`: removed `RANK_*`, `NEXT_RANK_*` and `waysToEarn`.
- Tests:
  - `shared/src/commonTest/.../ServerPointsTest.kt` (new, 3 tests);
  - `UrjaAppLogicTest` no longer uses the removed bonus.
- `CLAUDE.md`: "Server points (#102)".

## How to test

- `./gradlew :shared:testAndroidHostTest` passes (144/144). `./gradlew :androidApp:assembleDebug` succeeds.
- `npm --prefix functions test` passes (71/71).

## Acceptance criteria

- [x] **Balance equals the server ledger sum; a grading in the emulator appears after refresh.** Met in unit tests: a new server ledger entry shows after `refreshMatchesNow`. Not run on a device against the emulator.
- [x] **No client path can add points for a Firebase user.** Met (tested).
- [x] **The demo account still works with demo data.** Met (tested).

## Deviations / decisions (made without the Manager)

1. **Added a `getPointsConfig` callable** in this branch. The app needs tiers and ranks, and clients can't read `config/points`.
2. **Redemption is closed for Firebase athletes** ("Redeeming opens at the fest desk soon"). A client-side deduction would break balance = server ledger, and there's no server redemption yet.
3. **Registration no longer credits +50 locally** for Firebase athletes. The server doesn't award it yet; `registrationBonus` exists in config for when it does.
4. **The rank ladder uses the wallet balance**, as the screen did before. The leaderboard uses prediction points (#101).
5. **The board has no uids**, so "you" is the row at your rank with your name. If you're outside the top 100, your row is appended.
6. **The crowd pick split** (`HOME/AWAY_PICK_PERCENT`) and `HYPE_PERCENT` are untouched; they aren't points.
7. **Stacked on #101.**

## Open questions

- When should server redemption (and the registration bonus) be ticketed?
- iOS: not built here (no Mac).
