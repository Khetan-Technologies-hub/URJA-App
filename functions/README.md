# URJA Firebase Functions

This package is the trusted backend for match state. Callable functions require Firebase
Authentication; organizer mutations additionally require the verified `organizer: true` custom
claim. User IDs and roles are taken from the verified callable context, not request data.

## Match document

Documents live in `matches/{matchId}`. The `id` exposed to clients is the Firestore document ID.
Each fixture contains `sport`, `stage`, `dayNumber`, `dayLabel`, `startTimeLabel`, `countdownLabel`,
`clockOrDetail`, `venueId`, `venueName`, `teamA`, `teamAShort`, `teamB`, `teamBShort`, `scoreA`,
`scoreB`, `status`, `isStreamed`, `streamChannel`, `streamViewers`, and `bonusQuestions`; optional
`lockedAtLabel` and `officialWinner` match the shared `FestMatch` model. Status is `UPCOMING`,
`LIVE`, or `COMPLETED`. Result fields are returned only after the match is `COMPLETED`.

Each `bonusQuestions` item contains `id`, `kind` (`WINNING_MARGIN` or `TOP_PERFORMER`), `prompt`,
integer `pointsReward`, and string-array `options`; `officialAnswer` is optional and is returned
only after completion. A completed match also stores `officialWinner`, `officialBonusAnswers`
(question ID to selected option), `resultPostedAt`, and `updatedAt`.

## Callables

- `getMatches` returns fixtures and published results ordered by match document ID.
- `publishMatchUpdate` accepts `{ matchId, status: "LIVE" }` to start an upcoming match, or a
  completed-result payload with scores, winner, and one official answer per bonus question.
  Allowed transitions are `UPCOMING -> LIVE -> COMPLETED`; clients cannot write match documents
  directly.
- `savePrediction` accepts `{ matchId, pickedWinner, bonusAnswers }`. It derives the athlete ID from
  Firebase Auth, checks the current match and answer options, rejects any match not `UPCOMING`, and
  creates or revises the athlete's single record for that match.
- `getMyPredictions` returns only the authenticated athlete's prediction records.

Prediction records live at `predictions/{uid}/matches/{matchId}`. The callable sets `createdAt` and
`updatedAt` using Firestore server timestamps; Firestore rules allow athletes to read only their
own records and deny client writes.

## Prediction grading and points

When a match transitions from `LIVE` to `COMPLETED`, `gradePredictionsOnResult` grades its saved
predictions using the winner, bonus-question rewards, and perfect-sweep rules. Each athlete's
grading fields, deterministic ledger entry at
`pointLedgers/{uid}/transactions/prediction_{matchId}`, and aggregate record at
`pointsAccounts/{uid}` are written atomically. Reprocessing the same result cannot award the
prediction twice. A zero-point prediction still receives a ledger entry and counts toward accuracy.

Point accounts and ledgers are server-owned; Firestore rules deny client access to accounts and
allow athletes to read only their own ledger. `getMyPointLedger` returns the authenticated athlete's
prediction awards, while `getLeaderboards` returns individual and college totals from point
accounts and always includes the current athlete. These leaderboard totals intentionally include
prediction awards only; other app point sources remain outside this backend aggregate.

`getMyPredictions` includes grading fields after a result is processed. Client-writable user state
is not an authority for prediction grades or prediction-source transactions.

## Local checks

Run `npm test` from this package. It builds the functions and runs handler and Firestore rule tests
against the local Firestore emulator; it does not deploy to or require credentials for production.
