# [UDAAN] Add authoritative fixtures and results with Firebase Functions

Issue: #52

**Part of #46**

## Summary
Add the first Firebase Cloud Functions slice for schedule data: read authoritative fixtures/results and allow authorized organizers to publish match status and final results. This establishes the source of truth required by prediction locking and grading.

## Backlog ID
E3.9a

## Era
UDAAN

## Scope
- Add a TypeScript Firebase Functions package in this repository and register it in `firebase.json`.
- Define and document the Firestore match/result schema, mapping the existing shared `FestMatch` identifiers and result fields without changing the app client in this ticket.
- Add a callable function that returns match fixtures and published results from Firestore.
- Add an organizer-only callable function to transition a match to LIVE or publish its final score, winner, and official bonus answers. Derive the organizer permission from a verified Firebase Auth claim; never trust a caller-supplied user ID or role.
- Prevent clients from directly writing authoritative match/result documents through Firestore rules.
- Add Firebase Emulator Suite tests for authenticated reads, rejected unauthorized writes, valid result publication, and invalid state transitions.

## Acceptance criteria
- [ ] Functions build with the supported Node.js runtime recorded in the package configuration.
- [ ] The callable API contract and match/result fields are documented in the Functions source or accompanying README.
- [ ] Match reads return Firestore-backed fixtures/results in stable match-ID order and reject unauthenticated callers.
- [ ] Only an authenticated organizer can publish a result; invalid transitions or malformed results are rejected.
- [ ] Firestore rules deny client writes to authoritative match/result documents.
- [ ] Emulator tests cover the authorization, validation, and successful publication cases without production credentials.
- [ ] Existing Android/iOS client screens and repository behavior are unchanged by this backend-only slice.

## Out of scope
- Live score streaming/polling and the organizer score-entry UI; these remain follow-up work under #46.
- Prediction submission/locking, automatic grading, points/leaderboards, and goodies/redemption; these are tracked under #47.
- Importing verified real festival content or deploying to production.

## Depends on
none

## Platforms
Backend only.

## Design notes and assets
Use the existing Firebase project and Firestore configuration. Emulator tests must not require production credentials; production deployment access is provided through the team's secure channel, never committed to the repository.
