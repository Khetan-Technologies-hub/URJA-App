# Handoff — Ticket #97

**Ticket:** #97 — [UDAAN] Let organisers create, edit and import fixtures on the server
**Branch:** `ticket-97-fixtures` (base `main`; #96 is merged)

## Summary

Organisers can now create, edit and bulk-import fixtures through callables, and drafts stay hidden from fans.

- **`upsertFixture`** (owner/organiser) creates or edits an `UPCOMING` fixture from catalogue IDs (event, teams, venue), day, kickoff, stage, bonus questions and stream fields.
  - It derives the sport and `sportId`, team names and short names, venue name, `Day N · DD Mon` and `hh:mm AM/PM IST`.
  - The stored document is run through `readMatch` before writing, so `getMatches` can't break.
- **Refusals, with no writes:**
  - venue double booking and team overlap (`VENUE_CLASH`, `TEAM_CLASH`);
  - editing a live/completed fixture (`NOT_UPCOMING`);
  - changing teams or questions after a prediction exists (`HAS_PREDICTIONS`);
  - a day or date that doesn't match the fest days, when `festConfig/current` exists;
  - invalid fields.
- **`importFixtures`** validates every row (including clashes between rows) and returns a per-row diff. `dryRun: false` writes all rows in one transaction, or nothing.
- **`getAdminMatches`** (any admin role) returns drafts, `sportId`, catalogue IDs and results.
- **`getMatches`** hides `published: false`.
- Every write is audited.

## Files changed

- `functions/src/fixtures.ts` (new):
  - `prepareFixture` (shared validation, derivation, clash, prediction and fest-day checks, with a cached catalogue reader);
  - `upsertFixtureHandler`, `importFixturesHandler`, `getAdminMatchesHandler`;
  - `dayLabel` and `startTimeLabel`.
- `functions/src/matches.ts`: `readMatch` exported; `getMatches` filters out `published: false`.
- `functions/src/catalog.ts`: field parsers exported for reuse (the same exports as URJA-App#142).
- `functions/src/index.ts`: exports `upsertFixture`, `importFixtures` and `getAdminMatches`.
- `functions/test/fixtures.test.ts` (new, 5 tests):
  - IST labels;
  - create → derived fields → draft hidden from `getMatches`, visible to `getAdminMatches` → published → visible → no-op edit, audited;
  - venue and team clashes and invalid fields refused with no writes, then a valid later slot;
  - fest-day checks, `HAS_PREDICTIONS`, `NOT_UPCOMING`;
  - import: dry run writes nothing; a clash between rows fails the whole commit; a valid commit writes all rows, audited; re-import is "unchanged"; empty and duplicate-ID rows.
- `functions/README.md`: "Fixtures (#97)".

## How to test

`npm --prefix functions test`: 62/62 against the emulators. I used a copy of `firebase.json` on other ports, as 9099 was taken.

## Acceptance criteria

- [x] **Created fixtures appear in `getMatches` and pass `readMatch`.** Met, once published; see decision 1.
- [x] **Clashes and invalid fields are rejected without writes.** Met.
- [x] **Import dry-run writes nothing; a commit is all-or-nothing.** Met.
- [x] **Drafts are invisible to `getMatches` and visible to `getAdminMatches`.** Met.

## Deviations / decisions (made without the Manager)

1. **New fixtures are drafts by default** (`published: false`), like the catalogue. Fixtures written before #97 have no `published` field and stay visible, so existing data doesn't vanish.
2. **No `scorerUids`.** The Manager's #114 decision moved scorers to per-sport; `sportId` is stored instead.
3. **Match length:** a new optional `durationMinutes` (default 120) and a derived `scheduledEndAt` define the window for clash checks. The spec didn't say how long a match lasts.
4. **Clashes ignore completed fixtures**, and check the venue plus both teams against every other non-completed fixture.
5. **Prediction lock:** a collection-group query on `predictions/*/matches` by `matchId`. Production needs a collection-group index exemption on `matchId` (noted in the README); the emulator doesn't need it.
6. **Fest days:** checked only when `festConfig/current` exists (#106, open). Otherwise the day label uses the kickoff's IST date.
7. **Import has no CSV parsing on the server.** Rows are JSON shaped like `upsertFixture`; URJA Admin (#11) parses the CSV.
8. **`catalog.ts` exports** overlap URJA-App#142. Whichever merges second may need a small conflict fix in that file.

## Open questions

- Is 120 minutes a good default match length, or should it come from the sport?
- Should organisers be able to cancel or postpone fixtures (spec `cancelMatch` / `postponeMatch`)? Not in this ticket.
