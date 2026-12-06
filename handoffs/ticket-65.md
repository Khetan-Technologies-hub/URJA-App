# Ticket: #65 — [UDAAN] Deliver match notifications and deep-link targets

## Summary

This follow-up adds remote FCM delivery for authoritative match events while preserving the in-app inbox, existing local sample notifications, launch-time permission request, and category controls. Android and iOS register each signed-in device's FCM token and category preferences in an owner-restricted Firestore subcollection; trusted Firebase Functions send match-start reminders, live updates, and final results. Scheduled kickoff reminders use a `kickoffAt` Firestore timestamp and are sent about 15 minutes before kickoff. The Firebase Console/APNs configuration and deployment remain environment setup tasks, and points-awarded remote delivery is not implemented because no trusted points event source exists.

## Files changed

### Firebase Functions and data access

- `functions/src/notifications.ts` — maps authoritative match changes to push categories, filters registered devices, batches FCM sends, removes invalid tokens, and sends idempotent scheduled kickoff reminders.
- `functions/src/index.ts` — exports the Firestore match-update trigger and scheduled reminder.
- `functions/test/notifications.test.ts` — tests category mapping, preference filtering, and reminder idempotency with a fake FCM sender.
- `functions/test/matches.test.ts` — verifies only the authenticated token owner can register a device.
- `functions/package.json` — runs all Functions test files.
- `firestore.rules` — allows owners to write their own notification device token/preferences, denies client reads, and rejects cross-user writes.

### Android

- `androidApp/build.gradle.kts` and `shared/build.gradle.kts` — add Firebase Auth, Firestore, and Messaging SDK dependencies.
- `androidApp/src/main/AndroidManifest.xml` — registers the FCM service and notification channel.
- `androidApp/src/main/kotlin/com/khetantechnologies/urja/MainActivity.kt` — syncs tokens when Firebase auth changes and routes remote notification taps.
- `androidApp/src/main/kotlin/com/khetantechnologies/urja/notifications/UrjaFirebaseMessagingService.kt` — receives refreshed tokens and foreground pushes.
- `shared/src/androidMain/kotlin/com/khetantechnologies/urja/notifications/AndroidRemoteNotificationRegistration.kt` — stores the installation ID, synchronizes categories/tokens, and displays remote pushes.
- `shared/src/androidMain/kotlin/com/khetantechnologies/urja/notifications/DeviceNotifications.android.kt` — refreshes registration after permission is granted and syncs preference changes.

### iOS and shared session

- `iosApp/iosApp.xcodeproj/project.pbxproj` — adds Firebase Messaging and APNs entitlements to Debug and Release.
- `iosApp/iosApp/iOSApp.swift` — registers with APNs, syncs FCM tokens/preferences, presents foreground pushes, and preserves match IDs on taps.
- `shared/src/iosMain/kotlin/com/khetantechnologies/urja/notifications/DeviceNotifications.ios.kt` — registers for remote notifications after permission and exposes the persistent installation ID.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/notifications/DeviceNotifications.kt` — adds the cross-platform installation-ID API.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/data/FirebaseUrjaRepository.kt` — removes this device's registration before Firebase sign-out.
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/state/UrjaAppStore.kt` — retains the signed-in state and reports an error if secure sign-out cannot finish.

### Documentation

- `README.md` — documents token storage, match events, kickoff timestamps, APNs/Firebase setup, deployment, and the points-notification limitation.

## How to test

- `npm --prefix functions test` — passed; Functions build and all 11 emulator tests passed.
- `.\gradlew.bat :shared:testAndroidHostTest :androidApp:assembleDebug` — passed.
- `git diff --check` — passed.
- iOS build/device test — not run; this work was performed on Windows and requires macOS/Xcode.
- Firebase deployment and real-device push test — not run; requires Firebase project access, APNs credentials, and signed-in test devices.

## Acceptance criteria

- **Met in code:** Match-start reminders, live/status/score updates, and final results have independent category filtering; kickoff reminders require a Firestore `kickoffAt` timestamp.
- **Met in code:** Category preferences remain persisted locally and are synchronized with each authenticated device registration.
- **Met in code:** Existing permission-denial handling remains in place; denied devices are not registered for remote delivery.
- **Met in code:** Remote match pushes include the match ID and route to the corresponding match detail on tap.
- **Met:** Demo notifications remain labelled `SAMPLE`; remote organizer pushes are not labelled as sample.
- **Met:** README documents Android/iOS, Firebase, APNs, deployment, and kickoff timestamp setup.
- **Not verified:** iOS compilation and Android/iOS foreground/background behavior need macOS/Xcode and physical-device testing.
- **Not deployed:** Firebase Functions and Firestore rules have not been deployed; APNs key, Apple Push Notifications capability, and billing-enabled Cloud Scheduler setup remain external prerequisites.

## Deviations / decisions

- Device registration uses authenticated owner-restricted Firestore writes instead of callable Functions; clients cannot read tokens or write another user's device path.
- The scheduled reminder uses a 15-minute window and requires trusted match documents to include `kickoffAt` as a Firestore timestamp.
- Points-awarded remote pushes remain out of scope until an authoritative backend points event exists; client-writable points state is not trusted.

## Open questions / follow-ups

- Configure the APNs authentication key and Apple Push Notifications capability in the target Firebase/Apple projects, then deploy Functions and Firestore rules.
- Populate authoritative match documents with UTC `kickoffAt` timestamps and verify a start reminder, live update, and final-result push on real Android/iOS devices.
- Add a trusted points-awarded event before enabling remote pushes for that category.
