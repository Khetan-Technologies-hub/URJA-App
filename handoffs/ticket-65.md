# Ticket 65 — Notification delivery update

## Summary

Restored the in-app sample notification feed and category preferences. When the inbox opens, its sample items are mirrored to native device notifications once per item. Sample match-start, live-update, and result actions also create device notifications with match-detail tap routing.

Android and iOS request device notification permission on first launch. The Notifications screen reports permission status but does not request it.

## Current limitation

Notifications are local demo alerts. Remote organizer push delivery from an admin panel is not implemented; it still needs the sender and device-targeting contract.

## Changed areas

- Shared notification fixtures, preference persistence, store dispatch, and inbox UI.
- Android local notification channel, notification tap intents, and first-launch permission request.
- iOS local notification scheduling, foreground presentation, tap handling, and first-launch authorization.
- README and this handoff updated to describe local demo delivery and the remote-push limitation.

## Validation

- `./gradlew :shared:testAndroidHostTest :androidApp:assembleDebug` — passed.
- `git diff --check` — passed.
- iOS build/device validation — not run; this environment is Windows.

## Follow-up

Connect organizer-originated remote push when the admin service and FCM/APNs device-targeting contract are available.
