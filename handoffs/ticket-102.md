# Handoff — Ticket #102

**Ticket:** #102 — [VIJAY] Show server points, ledger and leaderboards in the app
**Branch:** `ticket-102-server-points`, **stacked on `ticket-101-grading-points`** (PR #144). #137 is merged. Merge #144, then this. Both branches now include `main` (fixtures #97/#143); the `functions/src/index.ts` conflict is resolved in #144 by keeping both sets of callables.

## Summary

- **For a Firebase athlete:**
  - the balance and ledger come from `getMyPointLedger`, with times formatted in IST from `createdAt`;
  - leaderboards, the caller's rank and college standings come from `getLeaderboards`;
  - reward tiers, the rank ladder and "ways to earn" come from a new **`getPointsConfig`** callable (owners edit `config/points` from #101).
  - These load on sign-in, after `awardWelcomeBonus` (idempotent), on every pull-to-refresh (so a grading appears after refresh) and after a verified venue check-in. Only the newest load is applied.
  - **The leaderboards, rank and college standings are loaded into the store but no screen shows them yet.** Nothing in `ui/` renders a leaderboard; that screen is separate work.
- **Saved points on the device** (`PointsCache`): the last ledger, boards and config the server confirmed are kept per account (SharedPreferences on Android, NSUserDefaults on iOS). On the next launch the balance shows at once; offline it stays, with "Offline · last updated hh:mm" on Rewards. Another account never sees them.
- **While loading** the header, Rewards and Profile show "…" and no rank or progress. **If the first load fails with nothing saved**, Rewards says "Couldn't load your points" with a Retry button.
- **The seeded transactions and leaderboard rows are gone** for them. The ledger is never copied into `userStates`.
- **No client path adds points** for them:
  - the registration bonus isn't credited;
  - redemption refuses with a clear message;
  - check-in was already server-only (#86). After the server confirms VERIFIED, the app shows its `checkin_{matchId}` entry at once with the server's amount, then reloads the ledger, which holds the same id, so it counts once;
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
  - `pointsLoaded`, `pointsReady`, `pointsOffline`, `pointsSavedAtMillis`, `pointsLoadFailed`, `retryServerPoints`; the reload after a verified check-in.
- `shared/.../data/PointsCache.kt` (new) with `PointsCache.android.kt` and `PointsCache.ios.kt`: the saved points.
- `shared/.../ui/components/PaperKit.kt`: the header coin pill shows "…" while loading.
- `shared/.../ui/screens/RewardsScreen.kt`, `ProfileScreen.kt`: the rank ladder and "ways to earn" from the store; "…", the offline note, and the failed-load message with Retry. The "TO ALPHA" label now names the next configured rank.
- `shared/.../ui/content/FestShowcase.kt`: removed `RANK_*`, `NEXT_RANK_*` and `waysToEarn`.
- Tests:
  - `shared/src/commonTest/.../ServerPointsTest.kt` (new, 8 tests: server ledger/boards/config, an empty device state never wipes the ledger, the saved balance and offline, another account, no client credits, failed first load and retry, verified check-in reload, demo);
  - `UrjaAppLogicTest` no longer uses the removed bonus.
- `CLAUDE.md`: "Server points (#102)".

## How to test

- `./gradlew :shared:testAndroidHostTest` passes (165/165, with `main` merged in). `./gradlew :androidApp:assembleDebug` succeeds.
- `npm --prefix functions test` passes (108/108).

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
- iOS: not built here (no Mac). CI's "iOS build and test" job builds it and runs the tests; it hasn't run on an iPhone.
