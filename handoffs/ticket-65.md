# Ticket 65 — Notification scope update

## Summary

Removed the in-app sample notification feed, category toggles, and locally generated sample alerts. The Notifications screen now only exposes platform permission status and settings. Android requests the operating-system notification permission on first launch.

## Current limitation

This PR does not receive remote organizer messages. The organizer admin panel and device-targeting contract are not defined yet, so FCM/APNs receive handling and notification-tap routing are deferred. Ticket #65's remote-delivery acceptance criteria are not met; this PR must not be treated as closing the ticket.

## Changed areas

- Shared notification sheet and demo presentation fixtures: remove custom inbox content, category switches, and sample-alert actions.
- Shared state/model and platform preference storage: remove category preference state and persistence.
- Android/iOS notification adapters: retain permission request/status/settings only; remove local sample scheduling and pending match-route handlers.
- README: document that organizer push delivery is pending the admin messaging contract.

## Validation

- `./gradlew :shared:testAndroidHostTest :androidApp:assembleDebug` — passed.
- `git diff --check` — passed.
- iOS build/device validation — not run; this environment is Windows.

## Follow-up

Define the admin sender, FCM/APNs targeting mechanism, device-token registration, and push payload/deep-link contract before implementing remote push delivery.
