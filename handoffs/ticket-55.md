# Ticket: #55 — [VIJAY] Add server-backed goodies and redemption

## Summary

Goodies and redemption history are now read from authenticated Functions callables, and redemption checks the server-owned wallet and inventory in one Firestore transaction. Successful redemption creates a unique reserved voucher code and a negative ledger entry; retries are idempotent, while insufficient balance, sold-out stock, and concurrent requests cannot overdraw the wallet or inventory. Firebase accounts no longer use client-writable reward balances or transactions to authorize spending; demo sessions retain their local flow. With approval during kickoff, the implementation also makes welcome, registration, and venue check-in awards server-authoritative, adding GPS and camera evidence capture for check-in.

## Files changed

**Trusted backend and access rules**
- `functions/src/rewards.ts` — implements authenticated rewards reads, wallet awards, team registration, verified check-in, and atomic redemption.
- `functions/src/index.ts` — exports the rewards callables.
- `functions/src/points.ts` and `functions/src/grading.ts` — keep prediction leaderboard totals separate from the spendable wallet.
- `firestore.rules` — denies client writes to authoritative reward, wallet, and geofence data.
- `functions/test/rewards.test.ts` and `functions/test/points.test.ts` — cover redemption, awards, check-in, wallet invariants, and access rules.
- `functions/package.json` and `functions/README.md` — configure emulator tests and document the backend and production setup requirements.

**Shared app and platform integration**
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/Repositories.kt` and `FirebaseUrjaRepository.kt` — define and implement server-backed rewards operations.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/state/UrjaAppStore.kt` — separates Firebase reward flows from local demo state and applies server snapshots.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/screens/RewardsScreen.kt`, `Modals.kt`, `VenueCheckInScreen.kt`, and `EraDetailScreen.kt` — connect redemption and check-in actions to the store and collect required check-in evidence.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/CheckInEvidenceCapture.kt` and platform implementations under `shared/src/androidMain/.../data/` and `shared/src/iosMain/.../data/` — capture GPS and photo evidence.
- `androidApp/src/main/AndroidManifest.xml` and `iosApp/iosApp/Info.plist` — declare the location and camera permissions.

## How to test

From `functions`:

1. `npm test` — passed; TypeScript build and all 26 Firestore emulator tests.

From the repository root:

2. `.\gradlew.bat :shared:testAndroidHostTest :androidApp:assembleDebug` — passed; shared host tests and Android debug assembly.
3. `git diff --check` — reports a pre-existing trailing blank line in `shared/src/commonMain/kotlin/com/khetantechnologies/urja/App.kt:426`; it also warns that `docs/BACKLOG.md` will be normalized from LF to CRLF.

The iOS build was not run because this validation host is Windows. No production Functions or Firestore deployment was performed.

## Acceptance criteria

- **Met:** A successful redemption atomically deducts the correct points, decrements one item, and returns a unique voucher.
- **Met:** Insufficient balance and sold-out stock leave wallet and inventory unchanged; repeating a request returns the original voucher without another deduction or stock decrement.
- **Met:** User IDs and balances in the request are ignored; the callable derives the athlete from Firebase Auth.
- **Met:** Redemption history and point ledger reads are scoped to the authenticated athlete.
- **Met:** The shared rewards UI keeps its existing layout and invokes the server-backed store path. Check-in UI changes are part of the separately approved GPS/photo check-in expansion.
- **Met:** Emulator tests cover atomic redemption, duplicate requests, concurrency, failures, and server-owned reward records.

## Deviations / decisions

- Per kickoff approval, scope also includes server-authoritative welcome and registration awards, GPS/photo venue check-in, and separating spendable wallet points from prediction-only leaderboard totals.
- Existing client-only point balances are not migrated or accepted as spending authority for Firebase accounts. Demo sessions continue to use local sample data.

## Open questions / follow-ups

- Production needs organizer-verified `venueGeofences/{venueId}` documents with numeric coordinates and `isSample: false`, plus administratively loaded goodies with `isSample: false`.
- Validate the iOS capture implementation on macOS/Xcode before release. Android compilation succeeds but reports deprecation warnings for its location-provider APIs.
- Deploying Functions and Firestore rules remains a separate release step.
