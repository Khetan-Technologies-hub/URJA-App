# Handoff — Ticket #100

**Ticket:** #100 — [VIJAY] Save and lock predictions on the server
**Branch:** `ticket-100-server-predictions` (base `main`; #93 is merged)

## Summary

Predictions are now saved on the server and locked there.

- **Backend:** two callables in `functions/src/predictions.ts`.
  - `savePrediction({ matchId, pickedWinner, bonusAnswers? })` creates or revises the caller's one record at `predictions/{uid}/matches/{matchId}`.
    - It checks the winner and every answer against the match.
    - It accepts only while the match is `UPCOMING` and server time is before `lockAt` (default `kickoffAt`).
    - Validation and write share one transaction, so a refusal changes nothing.
  - `getMyPredictions()` returns the caller's picks.
  - The uid comes only from Firebase Auth; a `uid` in the request is ignored.
- **App:** for signed-in athletes, the store sends picks through `savePrediction` and loads them with `getMyPredictions` at sign-in.
  - A pick shows "Saving …" until the server answers. It shows as saved only after the server confirms.
  - A refusal shows the server's reason, and the previous confirmed pick stays.
  - The seeded demo predictions and the device's old `userStates` copy are never shown to a signed-in athlete. Server picks are no longer written into `userStates`.
  - The demo athlete is unchanged: picks are saved on the device.

## Files changed

**Backend — `functions/`**
- `src/predictions.ts` (new): `savePredictionHandler` (with an injectable clock for tests) and `getMyPredictionsHandler`.
  - Refusals: `failed-precondition` with `details.reason` `MATCH_STARTED` / `LOCKED`, `invalid-argument` with `details.field`, `not-found`, `unauthenticated`.
  - A malformed match or stored record is `data-loss`. That includes a `lockAt` or `kickoffAt` that is set but isn't a Timestamp or epoch milliseconds, so a bad time never switches the lock off (review fix).
- `src/index.ts`: exports `savePrediction` and `getMyPredictions`.
- `test/predictions.test.ts` (new, 10 tests):
  - create and revise, and a winner-only pick;
  - the lock at kickoff while still UPCOMING, `lockAt` overriding `kickoffAt`, and the lock once LIVE or COMPLETED;
  - an untimed fixture locking only on status, and a malformed `kickoffAt` or `lockAt` refusing the save;
  - invalid match, winner or answers rejected without changes;
  - a request `uid` ignored, and signed-out callers refused;
  - Firestore rules: own read only, no client writes.
- `README.md`: "Predictions (#100)" section with the contract.

**App — `shared/src/commonMain/.../`**
- `data/Repositories.kt`: `PredictionRepository` and `PredictionRefusedException`.
- `data/PredictionMapping.kt` (new): request/response DTOs, `toUserPrediction`, and `predictionRefusalMessage`, which uses the server's text for refusals it explains and a plain message otherwise.
- `data/FirebaseUrjaRepository.kt`: implements `PredictionRepository` with the two callables.
- `state/UrjaAppStore.kt`:
  - `savePrediction` now returns `PredictionSave` (`Saved`, `Sending`, `Busy`, `Refused`).
  - New state: `pendingPredictions`, `predictionErrors`, `predictionsLoadFailed`, and `loadServerPredictions()`.
  - At sign-in a server session clears the seeded picks and loads its own. A failed load retries on pull-to-refresh, app resume, or opening Predict Match.
  - `snapshotUserState` leaves server picks out.
  - Sign-out clears the new state.
- `ui/screens/PredictMatchScreen.kt`, `ui/screens/HomeScreen.kt`: the shown pick is the pending or confirmed one, never an optimistic local one. A shared `predictionStatusText` reads "Saving …", "Not saved: <reason> Your pick is still …", "Locked: … • Saved to your account", or, when the saved picks couldn't load, "Couldn't load your saved pick. Pull down on Home to try again." (review fix).

**Tests — `shared/src/commonTest/.../`**
- `ServerPredictionsTest.kt` (new, 7 tests):
  - server picks replace the demo seed;
  - saved only after confirmation, and a double tap sends once;
  - a refusal keeps the last pick and shows the reason;
  - a started match is refused locally;
  - picks come back on a fresh store (reinstall or another device);
  - a failed load says so on the card and retries on refresh;
  - refusal messages.
- `UrjaAppLogicTest.kt`: the demo test uses `PredictionSave`.

**Docs:** `CLAUDE.md` notes the server-predictions behaviour.

## How to test

1. `npm --prefix functions test`: 67/67 pass against the emulators. Run locally with a copy of `firebase.json` on other ports, because 9099 was taken; CI runs it too.
2. `./gradlew :shared:testAndroidHostTest` and `./gradlew :androidApp:assembleDebug` pass.
3. Manual, with the emulators and a debug build (README "Local Firebase emulators"):
   - `npm run seed:matches`, then sign in with Google.
   - On an upcoming match, tap a side: "Saving …", then "Locked: … • Saved to your account".
   - Reinstall or sign in on another device: the pick is still there.
   - Start the match from URJA Admin and tap the other side: "Predictions are locked because … has already started."
   - Set a sample match's `kickoffAt` in the past while it stays UPCOMING, then tap: the server's "Predictions are locked: kickoff has passed." is shown.
   - Stop the Functions emulator and sign in again: the cards say "Couldn't load your saved pick. Pull down on Home to try again." Restart it and pull down on Home: the pick returns.

## Acceptance criteria

- [x] **Create and revise before lock; rejected after `lockAt` even if the match is still UPCOMING, and after LIVE.** Met; backend tests cover kickoff, `lockAt` and LIVE/COMPLETED.
- [x] **Invalid match, winner or answers are rejected without changes.** Met; a test checks the stored record is unchanged after eight bad calls.
- [x] **A uid in the request is ignored; cross-user reads are denied.** Met.
  - A test sends `uid: OTHER` and the record lands under the caller.
  - `getMyPredictions` returns only the caller's picks.
  - The rules test shows a 403 when reading another athlete's prediction.
- [x] **The app shows the saved pick after reinstall or on another device.** Met in shared tests: a fresh store on the same account loads the pick from `getMyPredictions`. Not checked on a real device.

## Deviations / decisions (made without the Manager)

1. **The app doesn't lock at kickoff by itself.** It keeps the status rule (`UPCOMING`) and lets the server refuse after `lockAt`/`kickoffAt`, showing the server's reason. `getMatches` doesn't return `lockAt`, and adding kickoff to the shared `canPredict` would change the Predict shortcuts' behaviour, which belongs in a UI ticket. The server is the authority either way.
2. **Bonus answers are optional** in `savePrediction`; any subset of questions may be answered. Today the app's pick buttons send only the winner, as before. The bonus-question UI says "Available on match day" and wasn't part of this ticket.
3. **Unknown request fields are ignored**, not refused, so a stray `uid` is harmless, as the ticket asks.
4. **Saved times are server time** (`Timestamp.fromMillis(now)` in the transaction) rather than `FieldValue.serverTimestamp()`, so the callable can return the exact saved time. Both come from the server clock.
5. **The pick label is "Saved to your account"** instead of a formatted time. The server returns ISO times; formatting them in IST belongs with the other time labels.
6. **`savePrediction` now returns a sealed `PredictionSave`** instead of `Result`. The server path can't answer synchronously, and `Result.success` would have claimed a save that hadn't happened.
7. **Prior art** on `e4.9a-server-predictions` (#53, rolled back) was used as a starting point for validation. The lock time, field-level errors, transaction-time stamps and app flow are new.

## Open questions

- Should the app also disable the pick buttons at kickoff (needs `lockAt` in `getMatches`, or kickoff in `canPredict`)?
- Grading of server predictions is #101; until it lands, a signed-in athlete's picks are never graded. The demo grading is unchanged.
- iOS: the PR's "iOS build and test" CI job builds it and runs the shared tests; not run on a device (no Mac here).

## Review fixes (manager review of PR #137)

1. **The server lock no longer fails open on a bad time.** `predictions.ts` `lockTimeMillis`: a `lockAt` or `kickoffAt` that is set but unreadable is now `data-loss`, as in `getMatches`. It used to count as "no lock time", so picks were accepted after kickoff. Both fields are checked even when `lockAt` is set.
2. **A failed load of saved picks is now visible.** Both pick cards show "Couldn't load your saved pick. Pull down on Home to try again." instead of "Tap a side …", so an athlete doesn't overwrite a pick they can't see. Predict Match, which has no pull-to-refresh, retries the load when it opens.
3. Not fixed here: if the sign-in load answers after a pick saved in the meantime, it can hide that pick on screen until the next load (it stays saved on the server). `loadServerPredictions` replaces the map rather than merging.
