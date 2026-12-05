# Ticket: #54 — [VIJAY] Grade results and serve points and leaderboards

## Summary

Completed-result events now trigger server grading for each saved prediction. The server applies the winner, bonus-question, and perfect-sweep rules, then atomically writes the grading result, a deterministic prediction-ledger entry, and the athlete's aggregate points account; retries cannot issue the same award twice. Authenticated callables serve an athlete's ledger and individual/college leaderboards from those server-owned records, with the current athlete included even before earning points. The shared Firebase repository and store now load those results, exclude client-stored prediction awards, and leave the existing screens unchanged; the local demo continues using its seeded data and grader.

## Files changed

**Trusted backend and access rules**
- `functions/src/grading.ts` — validates completed results and predictions, applies scoring, and transactionally updates grading, ledger, and account records.
- `functions/src/points.ts` — implements authenticated ledger and leaderboard reads from server-owned point records.
- `functions/src/index.ts` — exports the match-completion trigger and points callables.
- `functions/src/predictions.ts` — includes validated server grading fields in prediction reads.
- `firestore.rules` — denies direct client access to point accounts and writes to point ledgers.
- `functions/test/points.test.ts` — covers scoring variants, retry idempotency, ledger/account totals, leaderboard inclusion, and direct client access.
- `functions/package.json` — adds the points emulator tests to the serial test run.
- `functions/README.md` — documents grading, ledger, account, and callable behavior.

**Shared app integration**
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/Repositories.kt` — defines the points repository contract and leaderboard snapshot.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/FirebaseUrjaRepository.kt` — reads prediction ledgers and leaderboards and strips server-owned prediction state from client-writable user state.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/state/UrjaAppStore.kt` — merges server prediction awards with other local point sources, uses server leaderboard data, and prevents Firebase users from locally grading matches.
- `shared/src/commonTest/kotlin/com/khetantechnologies/urja/PointsPersistenceTest.kt` — verifies server points replace seeded prediction awards/leaderboards and server-backed sessions do not grade locally.

## How to test

From the repository root:

1. `Set-Location functions; npm test` — passed; TypeScript build and all 16 Firestore-emulator tests.
2. `.\gradlew.bat :shared:testAndroidHostTest :androidApp:assembleDebug --console=plain` — passed; all 21 shared host tests and Android debug assembly.
3. `git diff --check` — passed.

The iOS simulator was not tested on this Windows host. No production Functions deployment was performed.

## Acceptance criteria

- **Met:** Results use the documented winner, bonus reward, and perfect-sweep scoring rules.
- **Met:** Reprocessing a result does not double-credit the prediction.
- **Met:** Server point-account totals match the sum of server-issued ledger transactions.
- **Met:** Individual and college leaderboards use server-owned totals and include the signed-in athlete.
- **Met:** Firestore rules deny client writes to prediction results, ledgers, and point accounts; client-writable user state is not trusted for prediction grades or awards.
- **Met:** Shared repository/store integration uses the backend without UI changes.
- **Met:** Emulator tests cover scoring, idempotency, ledger invariants, and leaderboard reads.

## Deviations / decisions

- Leaderboard totals intentionally include prediction awards only, as agreed during ticket kickoff; other point sources remain in the personal app ledger but are outside this backend aggregate.
- The demo athlete retains local grading and seeded leaderboards. Server-backed sessions do not locally finalize or grade matches.

## Open questions / follow-ups

- Verify iOS behavior in macOS CI or on an iOS simulator before merge.
- Deploying the Functions and Firestore rules to production remains out of scope for this handoff.
