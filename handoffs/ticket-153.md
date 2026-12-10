# Handoff — Ticket #153

**Ticket:** #153 — [Core] Only accept a published college as users.collegeId
**Branch:** `ticket-153-college-id-rule`, from `main`. No dependencies; #145 (ticket #105) writes only values this rule accepts.

## Summary

- **Rule:** writes to `users/{uid}` (create and update) now need `collegeId` to be:
  - absent, or empty (no pick yet);
  - `"other"` (a typed college, #105);
  - unchanged from the stored value;
  - or a published `colleges` document whose id matches the catalogue's id format (`^[a-z0-9_-]{1,128}$`).
- Read and delete are unchanged: only the athlete's own profile.

## Files changed

- `firestore.rules`: `users/{uid}` splits `write` into `create, update` (checked) and `delete`; new `validCollegeId(data, existing)`.
- `functions/test/users.test.ts` (new, 4 tests): allowed values, refused values, a college unpublished later, own profile only.

## How to test

- `cd functions; npm test` passes (112/112), against the Firestore and Auth emulators.

## Acceptance criteria

- [x] A profile with no college, an empty one, `other` or a published college id saves.
- [x] A draft, unknown, malformed or non-string `collegeId` is refused.
- [x] An athlete whose college is unpublished can still save their profile; nobody can newly pick it.
- [x] Athletes still read, write and delete only their own profile.

## Deviations / decisions (made without the Manager)

1. **Unchanged values are allowed**, so unpublishing a college never locks its athletes out of the profile form. Their points keep counting for that college.
2. **Values written before this rule are not cleaned up.** Before it, nothing stopped a client writing any value, though the app never wrote a bad one; a stored bad value stays until the athlete picks again.
3. Each profile save with a new college id costs two reads in the rule (`exists` and `get`).

## Open questions

- Deploy: the rules go out with the next backend release. Nothing is deployed.
