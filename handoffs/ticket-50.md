# Ticket: #50 — [Core] Surface Firebase user-state persistence failures

## Summary

Firebase user-state loads now return `null` only when both current and supported legacy documents
are absent; malformed data, backend errors, and migration-write failures propagate instead of
looking like missing state. Save failures propagate through the repository and are exposed by
`UrjaAppStore` as a persistence status and error. The serialized save worker handles each failure
independently, so a failed write does not prevent later queued writes. Coroutine cancellation is
re-thrown, and focused fake-repository tests cover missing state, successful loads, failures,
cancellation, and recovery.

## Files changed

**Repository contract and Firebase persistence**
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/Repositories.kt` — documents that missing state returns `null`, while persistence errors propagate.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/UserState.kt` — defines the typed persistence exception used for failed writes.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/FirebaseUrjaRepository.kt` — distinguishes absent documents from invalid/read failures and stops swallowing user-state write and migration errors.

**Application state and tests**
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/state/UrjaAppStore.kt` — exposes persistence status/error, reports load/save failures, clears Firebase user state before loading, and continues the save worker after ordinary write failures.
- `shared/src/commonTest/kotlin/com/khetantechnologies/urja/UserStatePersistenceTest.kt` — verifies missing/successful loads, surfaced read errors, cancellation, and recovery after a failed queued write.

## How to test

From the repository root:

1. Run `.\gradlew.bat :shared:testAndroidHostTest --rerun-tasks --console=plain` — passed; 18 tests across the shared host-test suites, with 0 failures.
2. Run `.\gradlew.bat :shared:testAndroidHostTest :androidApp:assembleDebug --console=plain` — passed.

The iOS simulator tests are disabled on this Windows host and were not run.

## Acceptance criteria

- **Met:** A missing state document remains distinguishable from backend, decode, or migration failures.
- **Met:** Read and write failures are surfaced; no success-shaped fallback is returned.
- **Met:** Firebase repository and store paths rethrow coroutine cancellation.
- **Met:** `UrjaAppStore` exposes the latest persistence status/error, and ordinary failed writes do not stop later queued writes.
- **Met:** Focused fake-repository tests cover missing state, successful load, read/write failure, cancellation, and recovery after failure.

## Deviations / decisions

- Kept the repository's suspend API shape: `null` represents absence, and exceptions represent failures. This avoids adding result wrappers while making the distinction explicit in the repository contract.
- No UI was changed; the status and error are exposed from the app store for UI or diagnostics to consume.

## Open questions / follow-ups

- iOS simulator validation remains untested on this Windows machine; CI should provide that coverage once the iOS CI ticket is completed.
