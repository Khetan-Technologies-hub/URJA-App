# [Core] Surface Firebase user-state persistence failures

Issue: #50

## Summary
Firebase user-state reads currently treat backend/decode failures as missing data, and writes silently swallow exceptions. Propagate these outcomes to the app store so persistence failures are observable and do not look like successful syncs.

## Backlog ID
E4.9 follow-up

## Scope
- In `FirebaseUrjaRepository`, distinguish a missing user-state document from read, decode, or backend failures.
- Return an explicit save outcome or propagate the save failure through `UserStateRepository` to `UrjaAppStore`; preserve coroutine cancellation.
- Expose the latest user-state persistence status/error from `UrjaAppStore` for UI and diagnostics to consume.
- Ensure one failed write does not terminate the serialized save worker; later save requests must still be processed.
- Add focused tests for missing state, successful persistence, read failure, write failure, and subsequent writes after a failure using a fake repository.

## Done when
- [ ] A missing user-state document remains distinguishable from a failed read.
- [ ] A failed read or write is surfaced explicitly; neither path returns a success-shaped fallback.
- [ ] Cancellation continues to propagate rather than being converted to an ordinary persistence error.
- [ ] The store exposes failure status and processes later queued writes after a failure.
- [ ] Focused tests cover the failure and recovery cases.

## Out of scope
- Server-authoritative points, prediction locking/grading, registration, and redemption rules; these remain tracked by #47.
- Automatic retry/backoff policy and Firebase emulator setup.

## Depends on
none

## Platforms
Both Android and iOS.
