# Ticket: #52 — [UDAAN] Add authoritative fixtures and results with Firebase Functions

## Summary

Added a TypeScript Firebase Functions package targeting Node.js 22, with authenticated callable
reads for Firestore-backed fixtures and organizer-only match updates. Match documents are validated
against the shared `FestMatch` and `PredictionBonusQuestion` fields before being returned or
updated. Updates enforce `UPCOMING -> LIVE -> COMPLETED`, validate final winners and bonus answers,
and write results transactionally. Unpublished result fields are withheld until a match is
completed. Firestore rules deny clients direct access to match documents. The Functions build and
emulator tests passed in CI on Node.js 22. The existing Android and iOS clients were not changed.

## Files changed

**Firebase configuration and access**
- `firebase.json` — registers the Functions package and local emulator ports.
- `firestore.rules` — denies direct client reads and writes to authoritative matches.

**Functions package**
- `functions/package.json`, `functions/package-lock.json`, `functions/tsconfig.json`, `functions/.gitignore` — define the Node.js 22 package, dependencies, TypeScript build, and generated-file exclusions.
- `functions/src/index.ts` — initializes Firebase Admin and exports the callable endpoints.
- `functions/src/matches.ts` — validates match data and implements authenticated reads, organizer authorization, result validation, and transactional status transitions.
- `functions/test/matches.test.ts` — exercises authorization, fixture ordering, match transitions, result validation, and Firestore rules using the emulator.
- `functions/README.md` — documents the Firestore schema, callable contract, and local checks.
- `.github/workflows/ci.yml` — installs Node.js 22 dependencies and runs Functions emulator tests in pull-request CI.

## How to test

From the repository root:

1. Run `npm --prefix functions test` — passed; TypeScript build succeeded and all 7 Firestore-emulator tests passed.
2. Run `npm --prefix functions audit --omit=dev` — passed; 0 production dependency vulnerabilities reported.
3. GitHub Actions `build-and-test` on PR #56 — passed, including the Node.js 22 Functions build and emulator tests.

The local checks ran with the machine's Node.js 26.13.1; CI verified the Functions build and emulator tests with Node.js 22.

## Acceptance criteria

- **Met:** Functions package records Node.js 22; the PR CI build and emulator tests passed on that runtime.
- **Met:** The callable contract and required fixture, bonus-question, and result fields are documented in `functions/README.md`.
- **Met:** Authenticated match reads return Firestore documents in stable ID order; unauthenticated reads are rejected.
- **Met:** Organizer-only updates enforce valid state transitions and reject invalid final results.
- **Met:** Firestore rules deny clients direct reads and writes to authoritative match documents.
- **Met:** Emulator tests cover authentication, authorization, validation, successful publication, transitions, and direct client access without production credentials.
- **Met:** No Android or iOS client screens or repository code were changed.

## Deviations / decisions

- Emulator tests invoke the request handlers directly while using the Firestore emulator; they do not invoke the callable endpoints over the Functions Emulator HTTP protocol.
- No production deployment or fixture import was performed, consistent with the ticket's out-of-scope items.

## Open questions / follow-ups

- Before production use, establish the secure process for assigning the verified `organizer: true` custom claim and provision/import approved fixtures.
- Consider adding a callable-protocol integration smoke test in the Functions Emulator before deployment.
- Prediction locking, grading/points, and goodies/redemption remain in follow-up tickets #53–#55.
