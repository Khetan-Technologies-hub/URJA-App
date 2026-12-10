# Handoff — Ticket #153

**Ticket:** #153 — [Core] Only accept a published college as users.collegeId
**Branch:** `ticket-153-college-id-rule`, from `main`. No dependencies; #145 (ticket #105) writes only values this rule accepts.

## Summary

- **Rule:** writes to `users/{uid}` (create and update) now need `collegeId` to be:
  - absent, or empty (no pick yet);
  - `"other"` (a typed college, #105);
  - an unchanged string from the stored value (`null` never counts as unchanged);
  - or a published `colleges` document whose id matches the catalogue's id format (`^[a-z0-9_-]{1,128}$`).
- Read and delete are unchanged: only the athlete's own profile.
- `collegeId` also picks the recipients of college-targeted announcements (#108), so this rule stops an athlete from reading another college's targeted announcements.

## Files changed

- `firestore.rules`: `users/{uid}` splits `write` into `create, update` (checked) and `delete`; new `validCollegeId(data, existing)`.
- `functions/test/users.test.ts` (new, 6 tests): allowed values, refused values on a new profile and on an existing one, `null` on a profile with no college, a college unpublished later, own profile only.

## How to test

- `cd functions; npm test` passes (128/128) with `main` merged in, against the Firestore and Auth emulators.

## Acceptance criteria

- [x] A profile with no college, an empty one, `other` or a published college id saves.
- [x] A draft, unknown, malformed or non-string `collegeId` is refused.
- [x] An athlete whose college is unpublished can still save their profile; nobody can newly pick it.
- [x] Athletes still read, write and delete only their own profile.

## Deviations / decisions (made without the Manager)

1. **Unchanged values are allowed**, so unpublishing a college never locks its athletes out of the profile form. Their points keep counting for that college.
2. **Values written before this rule are not cleaned up.** Before it, nothing stopped a client writing any value, though the app never wrote a bad one; a stored bad value stays until the athlete picks again.
3. Each profile save with a new college id costs one read in the rule (`get`; a missing college makes `get` fail, which refuses the write).

## Open questions

- Deploy: the rules go out with the next backend release. Nothing is deployed.

## Review fixes (manager review)

- Merged `main` (#145–#148) so CI runs against the current rules.
- The unchanged check now needs a string, so `collegeId: null` can't pass on a profile without one.
- Dropped the redundant `exists()`.
- Added tests for an existing profile moving to a refused id, and for `null`.
- Follow-up, not in this ticket: listed leaderboard rows take their display name from a member's typed `college` (`points.ts` `rebuildLeaderboards`), which this rule doesn't check; the server could use `colleges/{id}.name` instead.
