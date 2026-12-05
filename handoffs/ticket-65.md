# Ticket: #65 — [UDAAN] Deliver match notifications and deep-link targets

## Summary

Kept the existing in-app notification feed and its screen unchanged. Added stable IDs and an optional match ID to its sample alerts, requested native notification permission from the app root on launch, and mirrored those sample alerts to Android and iOS device notifications once per alert after permission is granted. Device titles are prefixed with `SAMPLE:`. The kickoff alert carries the valid `m_foot_up` match ID and opens that match when tapped.

These are local notifications for the current static demo inbox. Remote organiser push notifications are not implemented; they will require Firebase Cloud Messaging, iOS APNs configuration, device-token registration, and a trusted backend sender. No Firebase Console changes are required for local mirroring.

## Files changed

- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/content/FestShowcase.kt` — added stable sample notification IDs and the kickoff match ID without changing the displayed content.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/notifications/DeviceNotifications.kt` — declared shared platform notification APIs.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/App.kt` — request OS permission at launch, post current sample alerts after grant, and open a match from a notification tap.
- `shared/src/androidMain/kotlin/com/khetantechnologies/urja/notifications/DeviceNotifications.android.kt` — Android permission status/request, notification channel, one-time local delivery, and match tap data.
- `androidApp/src/main/AndroidManifest.xml` — declared `POST_NOTIFICATIONS`.
- `androidApp/src/main/kotlin/com/khetantechnologies/urja/MainActivity.kt` — registered the Android permission launcher and notification tap intent handling.
- `shared/src/iosMain/kotlin/com/khetantechnologies/urja/notifications/DeviceNotifications.ios.kt` — iOS permission, one-time local delivery, and pending match tap data.
- `iosApp/iosApp/iOSApp.swift` — enabled native foreground presentation and persisted the match ID on notification taps.
- `shared/src/commonTest/kotlin/com/khetantechnologies/urja/UrjaAppLogicTest.kt` — checks sample notification IDs are non-empty/unique and match links resolve.
- `README.md` — documented demo behavior and future Firebase requirements.

## How to test

- `.\gradlew.bat :shared:testAndroidHostTest :androidApp:assembleDebug` — passed.
- `git diff --check` — passed.
- iOS build and device/simulator behavior — not run; this work ran on Windows.

## Acceptance criteria

- **Not met (excluded by the confirmed scope):** Match-start, live and result notification categories cannot be enabled independently; no category controls were added.
- **Not met (excluded by the confirmed scope):** Category preferences do not persist across app restarts; only notification-delivery deduplication IDs persist.
- **Partially met:** The OS permission request is initiated on app launch and denial safely skips delivery. No additional denial explanation or Settings action was added, to keep the in-app screen unchanged.
- **Partially met:** The kickoff notification tap opens the valid `m_foot_up` match detail. Other static sample alerts have no match route, and live/result event delivery is not implemented.
- **Met:** Device sample notifications are labelled with a `SAMPLE:` title; the in-app sample content remains unchanged.
- **Met:** README documents Android/iOS permission behavior, local-notification setup, and the additional Firebase/APNs/backend work required for remote push.
- **Not verified:** iOS compilation and device behavior require macOS/Xcode.

## Deviations / decisions

- Current in-app alerts are static demo fixtures, so only those sample items can be mirrored today. No real-time feed/backend event integration was added.
- Independent category preferences and denial guidance were intentionally left out to honor the confirmed instruction not to change the in-app notification experience.
- No remote FCM sender or token-registration flow was added; Firebase Console configuration alone cannot make organiser messages arrive without that backend integration.

## Open questions / follow-ups

- Implement remote FCM delivery with organizer authorization, device-token lifecycle, and APNs credentials when the backend notification sender is in scope.
- Validate the permission prompt, foreground/background delivery, notification taps, and denial behavior on Android and iOS devices.
