# Handoff — Ticket #103

**Ticket:** #103 — [VIJAY] Let organisers save check-in sites from the admin app
**Branch:** `ticket-103-checkin-sites`, from `main`. Its dependencies, #85, #95 and #96, are merged.

## Summary

- `upsertCheckInSite` (owner or organiser):
  - validates the #85 ranges and that the sport exists in the catalogue;
  - writes `checkInSites/{sportId}` with `isSample: false`, `updatedAt` and `updatedBy`;
  - audited in the same transaction.
- `listCheckInSites` (any staff role) lists every site, with `isSample` and whether it's `active` in this project.
- Sample sites (`isSample: true`, now set by `seed-checkin-sample`) count as not configured in a production project. They still work in the emulator and in `demo-*` projects.

## Files changed

- `functions/src/checkins.ts`: `sampleSitesAllowed`, the sample guard in `readSite` (now exported), `upsertCheckInSiteHandler`, `listCheckInSitesHandler`, and the range constants.
- `functions/src/index.ts`: the `upsertCheckInSite` and `listCheckInSites` callables.
- `functions/scripts/seed-checkin-sample.mjs`: marks sites `isSample: true`.
- `functions/test/checkinSites.test.ts` (new, 4 tests):
  - an organiser's settings make `getVenueCheckIn` return `AVAILABLE` for the live match;
  - out-of-range values and unknown sports are refused, with no write and no audit;
  - roles: scorer, desk and viewer are refused, signed-out callers are refused, and staff can list;
  - the production sample guard.
- `functions/README.md`: "Check-in site settings (#103)".

## How to test

`npm --prefix functions test`: 61/61 against the emulators. I used a copy of `firebase.json` on other ports.

## Acceptance criteria

- [x] **Valid settings make `getVenueCheckIn` return `AVAILABLE` for that sport's live match (emulator).** Met.
- [x] **Out-of-range values are rejected; non-organisers refused; writes audited.** Met.

## Deviations / decisions (made without the Manager)

1. **Owners can write too**, alongside organisers, matching the other catalogue writes.
2. **"Production"** means not the emulator (`FUNCTIONS_EMULATOR`/`FIRESTORE_EMULATOR_HOST`) and a project id that doesn't start with `demo-`.
3. **The sport must exist** in `sports`, but it needn't be published, so organisers can configure check-in before publishing.
4. **No delete callable.** Removing a site isn't in scope. A site can be made unusable by editing it, or removed in the console.

## Open questions

- Should the Admin app (A#13?) also get a "clear site" action?
