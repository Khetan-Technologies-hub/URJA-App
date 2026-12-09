# Handoff — Ticket #114

**Ticket:** #114 — [Core] Store sport scoring buttons and assign scorers per sport
**Branch:** `ticket-114-sport-scoring-scorers` (base `main`; #95 and #96 are merged)

## Summary

Backend for URJA Admin #19, #20 and #21.

- **Sport scoring:** `sports/{sportId}.scoring` holds counters, buttons and a score template.
  - `upsertSport` validates it with the same rules as Admin #19 and stores it unchanged.
  - Each invalid case has its own `details.reason`.
  - Changing `scoring` while a match of that sport is LIVE is refused with `SPORT_LIVE`.
  - Nine starter presets are seeded onto the sample sports.
- **Scorers per sport:**
  - `assignSportScorer` (owner only) adds or removes a sport for an email. The first sport grants `scorer`; the last one removed takes it away. It sets claims (`role`, `organizer`, `sportIds`) and audits every change. Refresh tokens are revoked only when access is lost (a sport removed, or a change away from an existing role); a grant applies at the next token refresh.
  - An email that has never signed in gets a pending assignment, applied on first sign-in (auth trigger) or by `getMyAdminProfile`. Any change to an existing account folds in and deletes its pending record in the same transaction.
  - `listScorers` (owner/organiser) lists accounts with sports and pending assignments.
  - `getScoringDefinitions` (owner/organiser/scorer) returns the sports the caller may score with their scoring. URJA Admin #21's scorer portal needs it, because scorers can't call `listCatalog`.
- **`publishMatchUpdate`:** a `scorer` may update only matches whose `sportId` is in their `sportIds` claim. Otherwise it's refused with `SPORT_NOT_ASSIGNED`, or `NO_SPORT` when the match has no `sportId`; nothing is written. Owners and organisers are unchanged.

## Files changed

- `functions/src/scoring.ts` (new): types, `parseScoring` (shape and every rule, refusing with `details.field` + `details.reason`), `renderScore` and `oversFromBalls`.
- `functions/src/scoringPresets.ts` (new): `STARTER_PRESETS` for cricket, football, hockey, basketball, kabaddi, kho_kho, badminton, wrestling and chess.
- `functions/src/catalog.ts`: `sports` gains `scoring` (nullable, default `null`), and a `resolve` step refuses a scoring change while a LIVE match has that `sportId`.
- `functions/src/scorers.ts` (new): `assignSportScorerHandler`, `applyPendingScorer`, `getMyAdminProfileHandler`, `listScorersHandler`, `getScoringDefinitionsHandler`, and `pendingId`.
- `functions/src/matches.ts`: the request carries `role` and `sportIds` from the token when present; `requireAssignedSport` runs inside the transaction before any write.
- `functions/src/index.ts`: exports `assignSportScorer`, `listScorers`, `getScoringDefinitions`, `getMyAdminProfile` and the v1 auth trigger `applyPendingScorerOnSignUp`; `publishMatchUpdate` passes the `role` and `sportIds` claims.
- `functions/scripts/seed-catalog-sample.mjs`: sample sports get their preset (`null` for archery and athletics).
- `functions/test/scorers.test.ts` (new, 17 tests):
  - presets valid; stored unchanged; 11 invalid cases each with its own reason; `SPORT_LIVE`;
  - assign and remove with record, claims and audit; no demotion of higher roles; owner-only and sport-must-exist checks;
  - pending applied on first sign-in and by `getMyAdminProfile`; `listScorers` access;
  - grants don't revoke refresh tokens, removals do; a pending grant at first sign-in doesn't; a pending record is folded in and deleted on any change to an existing account; a re-grant clears `revokedBy`/`revokedAt`;
  - scorer allowed / `SPORT_NOT_ASSIGNED` / `NO_SPORT` with the match unchanged; owners and organisers unchanged; `getScoringDefinitions` scoped to a scorer's sports.
- `functions/README.md`: "Sport scoring (#114)" and "Scorers per sport (#114)".

## How to test

1. `npm --prefix functions test`: 86/86 pass against the emulators (17 in `scorers.test.ts`), after merging main. I used a copy of `firebase.json` on other ports, as 9099 was taken.
2. `npm run seed:catalog` (after `npm run build`, with the Firestore emulator): 11 sports, 9 of them with a scoring preset.

## Acceptance criteria

- [x] **`upsertSport` saves a valid scoring definition and returns it unchanged; each invalid case has its own `details.reason`.** Met (stored == sent; 11 refusal cases).
- [x] **Changing `scoring` while a match of that sport is LIVE is refused with `SPORT_LIVE`.** Met.
- [x] **Assign/remove updates `adminUsers/{uid}.sportIds` and the claims, and is audited; removing the last sport removes `scorer`.** Met.
- [x] **A pending assignment for a never-signed-in email applies on first sign-in.** Met through `applyPendingScorer`, which the auth trigger calls and the test calls directly. The trigger itself isn't run in tests (that needs the Functions emulator).
- [x] **A scorer can update an assigned sport's match, and is refused with `SPORT_NOT_ASSIGNED` / `NO_SPORT` otherwise, with the match unchanged.** Met.
- [x] **Owner/organiser updates still work unchanged.** Met; the existing `matches` tests pass unchanged.
- [x] **Non-owners are refused by `assignSportScorer`.** Met.

## Deviations / decisions (made without the Manager)

1. **Only owners assign scorers.** The ticket's open question ("organiser too?") is for the PO; owner-only is the safe default. It's one line in `assignSportScorerHandler` (`requireRole(request, "owner")`) if the PO says organisers may.
2. **Pending assignments are in `pendingScorers/{hash}`**, not `adminUsers/pending_{hash}`. Keeping them out of `adminUsers` stops them showing as revoked admins in `listAdminUsers` (URJA-App#136) and keeps `adminUsers` one record per real account.
3. **Desk and viewer accounts become scorers** when given a sport; the ticket says only "no higher role". Owners and organisers keep their role.
4. **Refresh tokens are revoked only when access is lost** (changed after manager review). The ticket says to revoke on every change, but that signed a new scorer out on first sign-in. Grants apply at the next ID-token refresh (within an hour, or at once if the app forces one). The Auth emulator records a revocation but still accepts old refresh tokens, so the tests check `tokensValidAfterTime`.
5. **Scoring schema limits I chose** (the ticket didn't fix them):
   - 1–6 counters; counter keys up to 20 characters;
   - button labels up to 12 characters;
   - deltas −10…10 and not 0, with up to 4 effects per button;
   - one-character shortcuts;
   - a template of up to 60 characters, checked by rendering every counter at 999.

   Admin #19's shared rule must use the same limits.
6. **`GAMES` display renders as a plain number.** Badminton's "21-18, 12-10" game history can't be built from counters that only move by steps. The badminton preset shows games won and current points ("2 (14)"); chess counts board wins and draws.
7. The **first-sign-in trigger** uses the v1 `auth.user().onCreate` trigger; v2 has no plain onCreate without Identity Platform blocking functions.
8. **Added `getScoringDefinitions`** in a follow-up commit for Admin #21. Scorers can't call the owner/organiser-only `listCatalog`, so they had no way to read their buttons.
9. `matches.scorerUids` (the old per-match design) was never built, so nothing had to be removed.

## Open questions

- PO: may organisers assign scorers (decision 1)?
- Deploy note: the new auth trigger needs deploying with the functions; nothing is deployed here.

## Manager review fixes

- Merged main (#136 `listAdminUsers`, #100, #86); kept both sides of the `index.ts` conflict.
- Revocation only on lost access (decision 4).
- `applyToAccount` reads the pending record in its transaction, folds it in, and deletes it, so an owner's removal can't be undone by a stale pending sport, and `listScorers` lists the email once. `applyPendingScorer` now applies and deletes in one transaction.
- A re-grant deletes `revokedBy`/`revokedAt`, as `admin.ts` does since #136.
- `listScorers` no longer cuts the list at 5000 before sorting.
- Still open (not fixed): `setAdminRole` revoking a scorer leaves their `sportIds`, so a later scorer grant brings old sports back.
