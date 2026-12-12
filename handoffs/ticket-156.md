# Handoff — Ticket #156

**Ticket:** #156 — [Backend] Sports coordinators and per-match organisers
**Branch:** `ticket-156-coordinators` (base `main`)

## Summary

The server now enforces the Manager's 10 Dec role model.

- **Sports coordinators.** The owner makes a sports coordinator (`coordinator`, with `sportIds`) per sport, by email. This works for emails that have never signed in: the assignment is applied on first sign-in.
- **Match organisers.** The owner or the sport's coordinator picks each match's organisers. They are stored in `matches/{id}.organiserUids`, with `pendingOrganiserEmails` for emails that haven't signed in. Their role keeps the server value `scorer`.
- **Access rules.** Each callable below allows the owner plus:

  | Callable | Also allowed | Refusal reason |
  |---|---|---|
  | `publishMatchUpdate` | the match's organisers, and a coordinator of its sport | `NOT_MATCH_ORGANISER`, or `NO_SPORT` |
  | `upsertFixture`, `importFixtures`, `upsertEvent`, `upsertTeam` | a coordinator, only for their sports | `SPORT_NOT_COORDINATED` |
  | `upsertSport`, `upsertCollege`, `upsertVenue` | nobody else | – |
  | `getAdminMatches`, `getScoringDefinitions` | – | results are filtered by the caller's sports and matches |

- **Retired.** Per-sport scorers (`assignSportScorer`, `listScorers`, `pendingScorers`) are removed, and `setAdminRole` no longer grants `organiser`.
- **Checked against stored data.** Coordinator sports and match organisers are read from the stored documents, not the token, so a removal takes effect at once.
- **Audit and sign-out.** Every assignment change is audited, and losing any access (owner included) revokes refresh tokens.

## Files changed

**Server (`functions/src`)**
- `assignments.ts` (new): the shared assignment logic.
  - `nextRole` works out the role: owners and legacy organisers keep theirs; one sport or more gives `coordinator`; otherwise one match or more gives `scorer`; otherwise a coordinator or scorer goes back to the role it was raised from (`baseRole`, desk or viewer), or has no role.
  - `applyAccountChange` writes the record, the match lists, pending clean-up and the audit entry in one transaction. It then sets the claims and revokes tokens when access was lost.
  - Also: `applyPendingAssignments`, `coordinatedSports` and `requireCoordinated`.
- `coordinators.ts` (new):
  - `assignSportCoordinator` and `listCoordinators`, owner only.
  - `getMyAdminProfile` now applies pending sports and match invitations and also returns `matchIds`.
  - `getScoringDefinitions` returns the caller's sports plus the sports of their matches.
- `matchOrganisers.ts` (new): `assignMatchOrganiser` and `listMatchOrganisers`, for the owner or the sport's coordinator.
- `matches.ts`: `publishMatchUpdate` drops the `organizer`-claim gate and the per-sport scorer check. The new `requireMatchAccess` runs inside the transaction.
- `fixtures.ts`:
  - `upsertFixture` and `importFixtures` allow owner and coordinator, checking both the new and the current sport.
  - `getAdminMatches` filters for coordinators and scorers.
- `catalog.ts`:
  - Each entity now carries its own `roles` and `sportOf`. Sports, colleges and venues are owner only; events and teams are owner or coordinator, scoped by sport.
  - `listCatalog` adds coordinators.
  - Content still uses `CATALOG_ROLES` (owner, organiser).
- `admin.ts`:
  - `setAdminRole` refuses `organiser`, `coordinator` and `scorer` with `ROLE_NOT_GRANTABLE`.
  - Any role change clears the account's sports, match listings and pending record, and revokes tokens unless the new role is owner.
- `roles.ts`: adds `coordinator` (which carries `organizer: true`) and `GRANTABLE_ROLES`.
- `index.ts`:
  - Exports `assignSportCoordinator`, `listCoordinators`, `assignMatchOrganiser` and `listMatchOrganisers`.
  - Renames the auth trigger to `applyPendingAssignmentsOnSignUp`.
  - Removes `assignSportScorer` and `listScorers`.
- `scorers.ts`: deleted.

**Tests (`functions/test`)**
- `coordinators.test.ts` (new, 15 tests):
  - assign and remove, with record, claims and audit;
  - never lowers an owner, raises desk, and gives desk back when the last sport goes;
  - owner-only access;
  - pending by email, both through the trigger and through `getMyAdminProfile`;
  - pending records folded in on a later change;
  - tokens revoked on loss but not on gain or on first sign-in;
  - revoke fields cleared on a re-grant;
  - `setAdminRole` clears sports;
  - the `publishMatchUpdate` matrix, including a removal biting with the old token;
  - scoring definitions;
  - a demoted owner's unexpired token refused at once, with refresh tokens revoked.
- `matchOrganisers.test.ts` (new, 9 tests):
  - the role is gained and lost with matches;
  - who may pick organisers (owner, the sport's coordinator, other coordinators, organiser, desk, a match with no sport);
  - role precedence, including the coordinator → organiser fallback, and a desk worker dropped by a coordinator keeping desk;
  - pending email → first sign-in, withdrawing an invitation, and the listings;
  - the `listMatchOrganisers` matrix;
  - the `publishMatchUpdate` matrix with immediate removal;
  - revoked tokens;
  - scoring definitions;
  - `setAdminRole` revoke takes the account off every match.
- `scoring.test.ts` (new): the four scoring-definition tests moved from `scorers.test.ts`, run as owner.
- `staffHelpers.ts` (new): emulator helpers shared by the two new suites.
- `catalog.test.ts`:
  - The second editor is now an owner.
  - New test: a coordinator writes events and teams only for their sport. It can't move them across sports, is refused sports, colleges and venues, can list the catalogue, and is refused at once after removal.
- `fixtures.test.ts`:
  - The writer is now the cricket coordinator.
  - New tests: coordinator scope for `upsertFixture` and `importFixtures`, and `getAdminMatches` filtering for owner, viewer, coordinator and organiser.
  - A legacy fixture with no sport can only be linked by the owner.
- `admin.test.ts`: uses grantable roles, checks that `organiser`, `coordinator` and `scorer` are refused, checks that `sportIds` claims are cleared on a role change, and checks that publish trusts only a stored owner.
- `matches.test.ts`: the test caller is the owner; a non-staff caller gets `NO_SPORT` on a match with no sport.
- `content.test.ts`: the editor and checker are owners.
- `scorers.test.ts`: deleted.

**Docs**
- `functions/README.md`: the roles section; a new "Sports coordinators and match organisers (#156)" section replacing "Scorers per sport"; the access notes for fixtures and the catalogue.

## How to test

1. `cd functions && npm test` runs build and the emulators: **142/142 pass**.
   - If ports 8080 or 9099 are already taken by other emulators, use a copy of `firebase.json` with other ports and run:

     ```powershell
     npx firebase emulators:exec --config <that file> --project demo-urja-functions --only firestore,auth "node --test --test-concurrency=1 lib/test/*.test.js"
     ```

     This run used auth 9399 and firestore 8380.
   - Delete `lib/` first, so the removed `scorers.test.js` isn't left over from an older build.
2. Spot-check in the code: `functions/src/matches.ts` `requireMatchAccess` and `functions/src/assignments.ts` `nextRole`.

## Acceptance criteria

- [x] **Owner can make and remove a coordinator for a sport by email, including an email that has never signed in (applies on first sign-in).** Met.
  - Coordinator tests: "assigning and removing sports…" and "a never-signed-in email…".
- [x] **A coordinator can create/edit fixtures, events and teams only for their sports; any other sport is refused with `SPORT_NOT_COORDINATED`.** Met.
  - Fixtures test "a coordinator writes fixtures only for their sports".
  - Catalog test "a coordinator edits events and teams only for their sports…".
- [x] **A coordinator (or owner) can add/remove organisers on a match of their sport; nobody else can.** Met.
  - Match-organiser test "only the owner or the match's sport coordinator can pick organisers".
- [x] **`publishMatchUpdate` accepts updates only from the owner, the sport's coordinator, or that match's organisers; others get `NOT_MATCH_ORGANISER`.** Met.
  - `NO_SPORT` is returned when the match has no sport and the caller isn't listed.
- [x] **`getAdminMatches` returns an organiser only their matches, and a coordinator only their sports' matches.** Met.
  - A coordinator also sees matches of other sports that they were picked to organise.
- [x] **Every assignment change is in `adminAuditLog`.** Met.
  - Logged as `assignSportCoordinator`, `assignMatchOrganiser`, `applyPendingAssignments`, and `setAdminRole` (whose `before` now lists cleared sports and matches).
- [x] **`npm test` passes on the emulators, with the new tests.** Met: 142/142.

## Deviations / decisions

The developer agreed to these at kickoff; they were the defaults offered.

1. **`organiser` is only partly retired.** `setAdminRole` no longer grants it. Callables outside this ticket still accept an existing organiser: announcements, content, check-in sites, and `listCatalog`. The callables this ticket names follow the ticket's matrix, so an organiser loses fixture, event, team and sport writes and must be listed on a match to score it.
2. **Fallback role.** A coordinator who loses their last sport but still organises matches becomes `scorer` (Match organiser). A desk or viewer raised by an assignment gets that role back when its last sport and match are gone: the earlier role is kept in `adminUsers/{uid}.baseRole` (fixed after manager review, so a coordinator can't strip a desk worker's role by picking and dropping them). `setAdminRole` clears `baseRole`.
3. **Stored data, not the token.** Access is decided from `adminUsers/{uid}.sportIds` and `matches/{id}.organiserUids`. Owner is read from `adminUsers/{uid}.role` too (fixed after manager review): a demoted owner's ID token keeps the `owner` claim for up to an hour, so `setAdminRole`, `listAdminUsers`, the coordinator and organiser callables, `publishMatchUpdate`, fixture and catalogue writes all check the stored record, and `setAdminRole` revokes refresh tokens when an owner is demoted. Removals bite immediately, and a newly picked organiser can score before their token refreshes. Other owner-only callables outside this ticket (points, audit log, announcements, check-in sites) still trust the claim until it expires: follow-up.
4. **`setAdminRole` is the "remove all access" path.** Any role it sets clears coordinator sports and match listings, and signs the account out unless it became owner. This keeps a desk or viewer from holding stale sports.
5. **Extra fields.**
   - `getMyAdminProfile` also returns `matchIds`.
   - Results from the assign callables include `matchIds`.
   - `listCatalog` is open to coordinators, because they need it to edit their events and teams.
6. **Scoring presets and seed scripts are untouched.** Decision 5 calls for removing them, but the ticket's scope doesn't list that work; it is left for a separate ticket. `scoring.test.ts` still uses `STARTER_PRESETS`.
7. **No change to `firestore.rules`.** `pendingCoordinators` is covered by the existing catch-all deny, and `matches/*` was already server-only.

## Open questions / follow-ups

- **Deploy.**
  - Deploying deletes `assignSportScorer`, `listScorers` and `applyPendingScorerOnSignUp`, and creates `applyPendingAssignmentsOnSignUp`.
  - The current URJA Admin Scorers screen will fail until Admin #40–43 land.
  - Any leftover `pendingScorers` documents and scorer `sportIds` in production should be deleted. Decision 3 says nothing needs migrating.
- **Follow-up ticket:** check owner against the stored record in the remaining owner-only callables (points, audit log, announcements, check-in sites, content).
- **Follow-up ticket:** remove `scoringPresets.ts` and move the seed scripts into a test-only folder (Decision 5).
- **No new index.** The `array-contains` queries on `organiserUids` and `pendingOrganiserEmails` use single-field indexes that Firestore creates automatically.
- **Platforms:** backend only. No app code changed, so there is nothing to check on Android or iOS.
