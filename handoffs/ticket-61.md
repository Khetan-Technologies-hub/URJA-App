# Ticket: #61 — [UDAAN] Publish live scores through a trusted real-time feed

## Summary

The organizer-authorized `publishMatchUpdate` callable now accepts score changes only while a match is live, validating both scores as non-empty strings of at most 32 characters. Starting a match, updating live scores, and publishing a final result each atomically update the authoritative match and a sanitized `liveMatchFeed` document with a server timestamp. Firestore rules allow authenticated clients to read the feed while denying client writes and continuing to deny direct access to authoritative match documents. Completed results remain immutable.

## Files changed

**Backend and access rules**
- `functions/src/matches.ts` — validates live score payloads and transactionally writes match and feed updates.
- `firestore.rules` — permits authenticated feed reads and denies client feed writes.
- `firebase.json` and `functions/package.json` — run the Auth Emulator alongside Firestore for authenticated rules tests.

**Tests and documentation**
- `functions/test/matches.test.ts` — covers authorization, score validation and state restrictions, immutable completion, sanitized feed contents, and client access rules.
- `functions/README.md` — documents callable payloads, feed schema, access rules, and emulator tests.

## How to test

From `functions/`:

1. `npm test` — passed; TypeScript build and all 27 Firestore/Auth emulator tests.

No Android or iOS app changes are included; this ticket is backend-only. No production deployment was performed.

## Acceptance criteria

- **Met:** Only an authenticated user with the verified `organizer: true` claim can publish a live score update.
- **Met:** Score updates require a LIVE match and two valid scores; invalid payloads and states are rejected without changing the match or feed.
- **Met:** Existing start and final-result transitions work; completed results cannot be changed through the callable.
- **Met:** Authoritative match and feed writes occur in the same Firestore transaction.
- **Met:** Feed documents contain only the match ID, status, scores, and server timestamp; official answers are not exposed.
- **Met:** Firestore rules allow authenticated feed reads, deny feed writes, and continue to deny direct client access to authoritative matches.
- **Met:** Emulator tests cover organizer authorization, valid and invalid updates, state restrictions, projection contents, transactional writes, and access rules without production credentials.
- **Met:** The documented Functions build and emulator test command passes.

## Deviations / decisions

- Added the Auth Emulator to the local test command so feed read and write rules are verified with an authenticated client token; no production credentials or new dependencies are required.
- No organizer UI, external score provider, or participant app subscription was added, consistent with the ticket scope.

## Open questions / follow-ups

- The dependent participant app ticket #62 can consume `liveMatchFeed/{matchId}` after this ticket is merged.
- Deploying the Functions and Firestore rules remains a separate release step.
