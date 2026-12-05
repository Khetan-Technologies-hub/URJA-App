# Ticket: #53 — [VIJAY] Save and lock predictions on the server

## Summary

Prediction writes now go through authenticated Firebase callables that derive the athlete identity
from Firebase Auth, read the authoritative match document, and allow creation or revision only while
the match is `UPCOMING`. Winner and bonus answers are checked against the match definition before a
single per-athlete/per-match document is written with server timestamps. The app repository and
store load and submit predictions through the backend while leaving the existing prediction screens
unchanged. Firebase user-state persistence no longer treats its client-writable prediction copy as
authoritative.

## Files changed

**Trusted backend and access rules**
- `functions/src/predictions.ts` — validates and saves predictions transactionally and returns only the authenticated athlete's records.
- `functions/src/index.ts` — exports `savePrediction` and `getMyPredictions` callables using verified Firebase Auth context.
- `firestore.rules` — permits reads only for the owning athlete and denies direct client writes to prediction documents.
- `functions/test/predictions.test.ts` — covers authentication, identity isolation, create/revise, locking, invalid inputs, timestamps, and direct client access.
- `functions/package.json` — runs both Functions test files serially against one emulator project.
- `functions/README.md` — documents callable contracts and prediction storage.

**Shared app integration**
- `gradle/libs.versions.toml` and `shared/build.gradle.kts` — add the multiplatform Firebase Functions client.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/Repositories.kt` — defines the prediction repository contract.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/FirebaseUrjaRepository.kt` — calls the save/list functions and excludes client-writable predictions from user-state persistence.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/state/UrjaAppStore.kt` — queues authenticated saves, loads server predictions on sign-in, and exposes persistence status/errors without changing screen call sites.
- `shared/src/commonTest/kotlin/com/khetantechnologies/urja/PredictionPersistenceTest.kt` — verifies server-backed loading, queued saves, unauthenticated rejection, and failure handling.

## How to test

From the repository root:

1. `Set-Location functions; npm test` — passed; TypeScript build and 12 Firestore-emulator tests.
2. `.\gradlew.bat :shared:testAndroidHostTest :androidApp:assembleDebug --console=plain` — passed; 20 shared host tests and Android debug assembly.

The iOS simulator tests were not run because this work was performed on Windows.

## Acceptance criteria

- **Met:** A signed-in athlete can create or revise only their own prediction while the authoritative match is `UPCOMING`.
- **Met:** The server rejects writes when the match is `LIVE` or completed, regardless of cached client state.
- **Met:** Client-supplied user IDs are ignored; identity is taken from verified callable auth context.
- **Met:** Invalid match IDs, winners, and bonus question IDs/options are rejected without changing an existing prediction.
- **Met:** Shared app flows use the Firebase prediction repository; existing prediction screens and their call sites are unchanged.
- **Met:** Emulator and shared tests cover allowed and rejected cases.

## Deviations / decisions

- Added `getMyPredictions` alongside the save callable so the store can hydrate predictions from the server-owned collection across sign-ins/devices.
- Firebase user-state documents still support other mutable state, but their prediction field is cleared on read/write so they cannot override the server-owned records.

## Open questions / follow-ups

- iOS simulator validation remains untested on this Windows host; verify through macOS CI before merge.
- No production Functions deployment was performed.
