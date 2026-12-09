# Handoff — Ticket #108

**Ticket:** #108 — [Core] Send organiser announcements and honour notification categories
**Branch:** `ticket-108-announcements`, from `main`. Its dependencies, #95 and #96, are merged.

## Summary

- **Categories honoured:** device docs may carry `categories` (an opt-in list).
  - Every push now goes only to devices whose list includes its category. That covers match live, result and reminder pushes, and announcements.
  - Devices without the field (today's apps) still get everything. `EMERGENCY` ignores preferences.
  - The rules accept the field and reject unknown values or non-lists.
- **Announcements:** `announcements/{id}` uses the spec §5.14 fields.
  - Callables: `saveAnnouncement` (draft), `previewMatchAnnouncement` (server-built match copy in IST; refuses a venue without a verified location), `sendAnnouncement` (send now, or schedule by `sendAt`) and `cancelAnnouncement`.
  - `sendScheduledAnnouncements` runs every minute.
  - Delivery reuses the match-push sender, now `deliverPush`: batching, invalid-token cleanup and idempotency on `notificationDeliveries/announcement_{id}`.
  - All callables are owner or organiser only, audited, with uid and role from Auth.
- **Inbox read rule:** signed-in users read `announcements` only when `status == "SENT"`.

## Files changed

- `functions/src/notifications.ts`:
  - `DEVICE_CATEGORIES`, `deviceWantsCategory`;
  - the generic `deliverPush` (category and uid filters, idempotent claim). `sendMatchNotification` now delegates to it, with the same payload `{ matchId, eventId }`.
- `functions/src/announcements.ts` (new): `KIND_CATEGORY`, the four handlers, `istLabel`, audience resolution, `sendDueAnnouncements`.
- `functions/src/index.ts`: `saveAnnouncement`, `previewMatchAnnouncement`, `sendAnnouncement`, `cancelAnnouncement`, `sendScheduledAnnouncements`.
- `firestore.rules`: the optional device `categories`, and the `announcements` read rule.
- `functions/test/announcements.test.ts` (new, 8 tests):
  - category filtering, with a fake FCM that records tokens;
  - idempotent re-send;
  - emergency, audiences and inbox-only;
  - scheduling: due once, cancel;
  - roles and validation;
  - IST match copy and the venue check;
  - rules for announcements reads and device categories.
- `functions/README.md`: "Notification categories and announcements (#108)".

## How to test

`npm --prefix functions test`: 64/64 against the emulators. I used a copy of `firebase.json` on other ports.

## Acceptance criteria

- [x] **A sent announcement reaches only devices with its category enabled (fake FCM sender in tests).** Met.
- [x] **Re-sending is idempotent.** Met: a second `sendAnnouncement` pushes nothing, and the scheduler sends a due announcement once.
- [x] **Rules tests cover the new device field and the announcements read rule.** Met.

## Deviations / decisions (made without the Manager)

1. **Category names:**
   - The device list uses the app's existing preference keys (`matchStarting`, `resultsPosted`, `liveStreams`, `pointsAwarded`), plus the server's `liveUpdates` and a new `announcements` for general, schedule-change and venue announcements.
   - `MATCH` → `matchStarting`; `STREAM_LIVE` → `liveStreams`; `EMERGENCY` → everyone.
   - The Users app doesn't send `categories` yet (a client ticket). Until it does, every device keeps getting everything. When it does, it must include `liveUpdates` for live-score pushes, because the app has no such preference today.
2. **Added `saveAnnouncement` and `cancelAnnouncement`.** The ticket names only preview and send, but an announcement has to be created before it can be sent, and the spec has a CANCELLED status.
3. **Audiences:** `all`, `uids` and `collegeIds` (via `users.collegeId` from #105) are supported. `eventIds` is refused until registrations are on the server.
4. **A "verified location"** means the venue is published and has `lat`/`lng`.
5. **Status `SENDING`** (not in the spec) marks an announcement while it's being delivered, so a double click or the scheduler can't send it twice. A failed send goes back to `DRAFT` (or `SCHEDULED` for the scheduler).
6. **Approval:** `approvedBy` is whoever sent it. There's no separate approval step.

## Open questions

- Should the Users app ticket for syncing `categories` be raised now? It's needed for preferences to take effect.
- Does an announcement need a second person to approve it before sending?
