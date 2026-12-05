# Ticket: #65 — [UDAAN] Deliver match notifications and deep-link targets

## Summary

Added independent controls for match starts, live updates, results, and points notifications to the in-app Notifications sheet, and persisted those preferences using Android SharedPreferences and iOS UserDefaults. The app requests native notification permission on launch, explains denials in the sheet, and provides a shortcut to system notification settings. When permission and a category are enabled, the corresponding sample inbox alerts are posted to the device once per stable ID; device titles and the in-app section are labelled `SAMPLE`. Match-start, live-update, and result sample alerts carry valid match IDs and open the matching detail on tap.

Delivery currently mirrors static local sample data, not live organiser messages. Remote FCM delivery requires the live backend, device-token registration, iOS APNs configuration, and a trusted backend sender; no Firebase Console changes are required for this local demo.

## Files changed

- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/content/FestShowcase.kt` — added stable IDs, event categories, labelled sample content, and valid kickoff/live/result match IDs.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/model/UrjaModels.kt`, `state/UrjaAppStore.kt`, and `notifications/DeviceNotifications.kt` — defined notification categories, persisted preference state, and shared platform APIs.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/App.kt` — request OS permission at launch, filter sample deliveries by preference, and open a match from notification taps.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/ui/screens/Modals.kt` — added category switches, sample labelling, and denied-permission guidance with a system settings link.
- `shared/src/androidMain/kotlin/com/khetantechnologies/urja/notifications/DeviceNotifications.android.kt` — Android permission status/request, notification channel, local delivery, preference persistence, settings deep link, and match tap data.
- `androidApp/src/main/AndroidManifest.xml` — declared `POST_NOTIFICATIONS`.
- `androidApp/src/main/kotlin/com/khetantechnologies/urja/MainActivity.kt` — registered the Android permission launcher and notification tap intent handling.
- `shared/src/iosMain/kotlin/com/khetantechnologies/urja/notifications/DeviceNotifications.ios.kt` — iOS permission, local delivery, preference persistence, settings link, and pending match tap data.
- `iosApp/iosApp/iOSApp.swift` — enabled native foreground presentation and persisted the match ID on notification taps.
- `shared/src/commonTest/kotlin/com/khetantechnologies/urja/UrjaAppLogicTest.kt` — checks sample IDs/categories/match links and independent category filtering.
- `README.md` — documented permission denial, preference behavior, local demo delivery, and future Firebase requirements.

## How to test

- `.\gradlew.bat :shared:testAndroidHostTest :androidApp:assembleDebug` — passed.
- `git diff --check` — passed.
- iOS build and device/simulator behavior — not run; this work ran on Windows.
- PR CI — fails in the existing Firebase Functions TypeScript build with unresolved `grading.js`, `predictions.js`, `points.js`, and `rewards.js` imports. The same failure is present on `main`; this PR changes no Functions files.

## Acceptance criteria

- **Met:** Match-start, live, and result categories can be enabled independently; the existing points-awarded preference is also exposed.
- **Met in implementation:** Category preferences load from and save to Android SharedPreferences and iOS UserDefaults.
- **Met in implementation:** Permission denial is explained in the Notifications sheet with a shortcut to system notification settings.
- **Met for sample match alerts:** Match-start, live-update, and result notification taps open their corresponding valid match-detail IDs.
- **Met:** Demo alerts are clearly labelled `SAMPLE` in the inbox and device notification title.
- **Met:** README documents platform permission/settings behavior, local demo delivery, and Firebase/APNs/backend requirements for remote push.
- **Not verified:** iOS compilation and device behavior require macOS/Xcode; Android runtime UI was not manually exercised.
- **Not verified:** iOS compilation and device behavior require macOS/Xcode.

## Deviations / decisions

- Current alerts are static demo fixtures, so no real-time organizer/backend event integration was added; the ticket identifies the live-score backend as a dependency for real delivery.
- No remote FCM sender or token-registration flow was added; Firebase Console configuration alone cannot make organiser messages arrive without that backend integration.

## Open questions / follow-ups

- Implement remote FCM delivery with organizer authorization, device-token lifecycle, and APNs credentials when the backend notification sender is in scope.
- Resolve the existing Firebase Functions CI TypeScript errors on `main` (`grading.js`, `predictions.js`, `points.js`, `rewards.js`).
- Validate permission persistence, foreground/background delivery, notification taps, and denial handling on Android and iOS devices.
