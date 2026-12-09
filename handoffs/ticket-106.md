# Handoff — Ticket #106

**Ticket:** #106 — [Core] Store fest settings, era and heritage content on the server
**Branch:** `ticket-106-fest-content` (base `main`; #95 and #96 are merged)

## Summary

Seven collections now hold what the Users app hard-codes today: `festConfig/current`, `eraContent/{era}`, `heritageSports`, `legends`, `pastEditions`, `udaanMilestones` and `futureChampions`.

- **Writes:** owner or organiser through seven `upsert*` callables, built on #96's catalogue machinery (validation per field, create or merge, every write audited).
- **Second-person fact check:**
  - the server tracks who last changed the content (`contentEditedBy`);
  - `factCheckContent` records a different person as the checker;
  - `published: true` is refused (`NOT_FACT_CHECKED`) until that's done;
  - changing the content clears the check.
- **`listContent`** gives URJA Admin (#14) every document, drafts included.
- **Firestore rules:** signed-in users read published documents only; no client writes.
- **Seed:** `npm run seed:content` writes the demo content (extracted from `DemoUrjaRepository` into `scripts/sample-content.json`), plus fest settings and era cards, all marked sample.

## Files changed

- `functions/src/content.ts` (new):
  - the seven entities with the spec's fields and checks (fest window and consecutive days in IST; era IDs; venue/kickoff text only without a hero match, which must exist in `matches`; heritage era AADI/VIRASAT; links to `sports` and `colleges`; edition `year` equals its ID);
  - `factCheckContentHandler` and `listContentHandler`.
- `functions/src/catalog.ts`: the field parsers and `Entity` are exported for reuse.
  - `Entity` gains `factChecked` (tracks `contentEditedBy`, clears the check on a content change, refuses unchecked publishing) and `fixedId` (`festConfig` only accepts `current`).
  - The fact-check fields are server-owned.
  - Catalogue behaviour is unchanged; all existing tests pass.
- `functions/src/index.ts`: exports `upsertFestConfig`, `upsertEraContent`, `upsertHeritageSport`, `upsertLegend`, `upsertPastEdition`, `upsertUdaanMilestone`, `upsertFutureChampion`, `factCheckContent` and `listContent`.
- `firestore.rules`: published-only reads for the seven collections.
- `functions/scripts/seed-content-sample.mjs` (new) and `functions/scripts/sample-content.json` (new; 9 heritage sports, 8 legends, 4 editions, 4 milestones, 5 champions); `package.json` `seed:content`.
- `functions/test/content.test.ts` (new, 10 tests):
  - the fact-check flow end to end (refused unchecked; checking your own edit refused; a second person checks, then publish; an edit clears the check; audited);
  - server-owned fields can't be sent, and role checks;
  - fest settings rules;
  - every other entity's rules and `listContent`;
  - all demo content passes the rules;
  - Firestore rules (published readable, drafts hidden, signed-out refused, no client writes);
  - the seed refuses to run without the emulator.
- `functions/README.md`: "Fest settings and content (#106)".

## How to test

1. `npm --prefix functions test`: 79/79 against the emulators (after merging main). I used a copy of `firebase.json` on other ports, as 9099 was taken.
2. `npm run seed:content` with the Firestore emulator: 35 sample documents.

## Acceptance criteria

- [x] **Publishing without a second-person fact check is refused.** Met (`NOT_FACT_CHECKED`; a check by the last editor is refused with `SAME_PERSON`).
- [x] **Rules tests: published readable, drafts hidden, no client writes.** Met.

## Deviations / decisions (made without the Manager)

1. **The fact check is its own callable** (`factCheckContent`), not a field the editor sets. The server takes the checker from the token, so nobody can claim someone else checked it.
2. **"Last editor" means the last person to change content**, not the last to touch the document. Publishing or reordering doesn't change it, so the checker or the editor can publish once it's checked.
3. **An edit clears the check.** Editing published content is refused unless the same call unpublishes it; it then needs a new check. This stops unchecked text going live.
4. **`festConfig` is fact-checked too**, as the ticket's story says "each fact checked by a second person".
5. **Spec deviations:**
   - `linkedSportName` became `linkedSportId` (→ `sports`), as the spec proposes;
   - `pastEditions` college names became `championCollegeId` / `runnerUpCollegeId` (→ `colleges`);
   - legends got the proposed `era`;
   - limits the spec didn't give are mine: `traditionalTitle`/`period`/`originRegion` ≤ 60, `eraYears` ≤ 40, key stats ≤ 80, milestone/champion lengths, up to 6 key moments and 30 days.
6. **Seed era cards offer +150 for check-in** (the real rule), not the hard-coded +100…+300.
7. **`imageUrl`** for legends is an https link field. Uploading to Cloud Storage is not part of this ticket (no upload callable). The seed leaves it `null`.
8. Sample documents are marked fact-checked by `seed-content-fact-check` so they show in the app; real content must be checked through URJA Admin (#14).

## Review fixes (manager review on #142)

1. **A fact check applies to the version the checker read.** The server keeps `contentVersion` (+1 on each content change). `factCheckContent` requires it and refuses `STALE` if the content changed since, so a checker can't approve text they never saw.
2. **`festConfig.minAppVersion` isn't fact-checked** (Manager's decision): changing it keeps published fest settings live. Dates, labels, era cards and all other content still need unpublishing and a new check.
3. **`isSample` counts as content:** turning published sample content into real content (or back) needs a new check.
4. **Fest days must be consecutive** calendar days, as the handoff said; before, increasing dates were enough.
5. **`heroMatchId` must name a document in `matches`**, like the other link fields.

Tests: 3 new (stale check, `isSample`, `minAppVersion`), plus cases for non-consecutive days, a missing hero match and sending `contentVersion`.

## Open questions

- Who may fact-check: any organiser (as built), or owners only?
- Legend images: who uploads them, and is a Storage upload callable needed?
- Users-app reading of this content is #107.
