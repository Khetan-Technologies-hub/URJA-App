# Ticket 65 — [UDAAN] Deliver match notifications and deep-link targets

## Summary

Added independent persisted notification preferences for match starts, live score updates, and final results. The Notifications sheet now shows platform permission status, requests permission, persists category choices, and exposes explicit sample match alerts.

Added Android 13+ notification permission/channel handling and iOS local notification authorization/scheduling. Notification taps carry the selected match ID into the shared app, where startup routes to the existing typed match-detail route.

Documented Android and iOS notification setup and added a focused shared test for preference independence.

## Files changed

- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/notifications/MatchNotifications.kt` — shared notification status, category, scheduling, and pending-route contract.
- `shared/src/androidMain/kotlin/com/khetantechnologies/urja/notifications/MatchNotifications.android.kt` — Android permission, channel, local notification, and pending match handling.
- `shared/src/iosMain/kotlin/com/khetantechnologies/urja/notifications/MatchNotifications.ios.kt` — iOS authorization, local scheduling, and pending match handling.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/NotificationPrefsCache.kt` — cross-platform preference persistence contract.
- `shared/src/androidMain/kotlin/com/khetantechnologies/urja/data/NotificationPrefsCache.android.kt` — Android preference storage.
- `shared/src/iosMain/kotlin/com/khetantechnologies/urja/data/NotificationPrefsCache.ios.kt` — iOS preference storage.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/state/UrjaAppStore.kt` — load/save preferences and dispatch category-filtered demo alerts.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/screens/Modals.kt` — preference switches, permission feedback, and sample alert controls.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/App.kt` — consume a pending notification match ID after sign-in and open match details.
- `androidApp/src/main/AndroidManifest.xml` and `androidApp/src/main/kotlin/com/khetantechnologies/urja/MainActivity.kt` — Android notification permission and intent handling.
- `iosApp/iosApp/iOSApp.swift` — iOS notification delegate and pending match capture.
- `shared/src/commonTest/kotlin/com/khetantechnologies/urja/UrjaAppLogicTest.kt` — preference behavior test.
- `README.md` — Android/iOS notification setup and demo-data limitations.

## How to test

1. Run `./gradlew :shared:testAndroidHostTest`.
2. Run `./gradlew :androidApp:assembleDebug`.
3. Launch the Android app, sign in, open the Notifications inbox, and enable notifications.
4. Turn off one category and verify its sample alert is not delivered.
5. Tap **Send sample match start**, **Send sample live score**, or **Send sample final result** and confirm the notification copy is labelled sample.
6. Tap a notification and confirm it opens the matching match-detail screen.
7. On macOS, compile/run the iOS app and repeat permission, category, and notification-tap checks.

## Acceptance criteria

- Match-start, live-update, and result preferences are independently enabled — **met**.
- Preferences survive app restarts through platform-local storage — **met**.
- Android and iOS permission denial states are handled visibly — **met**.
- Notification taps carry a match ID and open `UrjaRoute.MatchDetail` after the app restores sign-in state — **met**.
- Demo notifications are explicitly labelled as sample — **met**.
- Android and iOS setup is documented — **met**.

## Deviations / decisions

- Real backend push delivery was not added. The ticket has `needs backend`, and the current implementation provides local demo notifications because no live-score push service exists in this baseline.
- Notification routing uses the existing match-detail route directly rather than adding public URI parsing, because issue #68 owns typed deep-link routing.
- iOS authorization status is refreshed by the permission request result; settings can also be changed in iOS Settings.

## Open questions / follow-ups

- Verify notification-tap warm-start behavior in an actual iOS app process.
- Add Firebase/FCM or equivalent real push delivery when the M4 live-score backend is implemented.
- Complete issue #68 if external notification URIs are required beyond direct match-detail routing.
