# URJA 2027 — The Evolution of Indian Sports

Cross-platform **Kotlin Multiplatform + Compose Multiplatform** mobile application for **URJA 2027**, targeting **Android** and **iOS** from a single shared Kotlin UI and domain codebase (`com.khetantechnologies.urja`).

> **Demo & Sample Data Notice:** Fixtures, live score ticks, past editions, leaderboards, and goodies inventory currently run on an offline-ready `DemoUrjaRepository` implementing clean repository interfaces (`CatalogRepository`, `MatchRepository`, `PredictionGrader`) so backend APIs, realtime scores, and auth (Milestone M4) can be swapped in without touching UI screens.

---

## The 4-Era Theme Evolution

The app visually transforms as the user travels through the history and future of Indian sports:

| Chapter | Era | Anchor Colour | Visual Language | App Modules |
| :--- | :--- | :--- | :--- | :--- |
| **I** | **AADI — The Origin** | `#A4471F` (Terracotta) | Full-bleed Vedic archer artwork, rising embers, serif display headings | Logo-only launch splash, Interactive 4-Era Welcome Portal, Holographic Shimmer Athlete Pass, Ancient Origins, Sports & Events Catalogue & Team Registration |
| **II** | **VIRASAT — The Legacy** | `#7B1E2B` (Royal Crimson) | Rich ceremonial tones, woven gold accents, archival typography | Traditional Sports (Kabaddi, Kho-Kho, Mallakhamb, Kushti, Hockey's Golden Era) with detail pages, 8-Legend Wall, URJA Past Editions |
| **III** | **UDAAN — The Transformation** | `#0F4C81` (Stadium Blue) | Clean broadcast score-bugs, high-contrast live badges, sans-serif UI | Turning Points (1983, Abhinav Bindra, IPL, Pro Kabaddi), Live Now Strip, Schedule (Day tabs, sport filters, search), Match Detail, Results, Venues & Live Stream Player |
| **IV** | **VIJAY — The Future** | `#FF8A1F` (Solar Saffron on Dark) | High-energy dark futuristic arena, electric cyan accents, neon rings | Next-Gen Stars (Neeraj Chopra, D. Gukesh, Chess Olympiad, Asian Games), Match Predictions (Locking + Auto-Grading + Perfect Sweep), Live Venue Photo & GPS Check-In, Personal Points Ledger, Individual & College Leaderboards (pinned user row), Goodies Store & Pickup Vouchers |

---

## Project Structure

- `/androidApp` — Android application host (`MainActivity`, manifest permissions, edge-to-edge setup).
- `/iosApp` — Xcode SwiftUI host launching `MainViewControllerKt.MainViewController()`.
- `/shared` — Shared Kotlin Multiplatform module (`commonMain`, `androidMain`, `iosMain`, `commonTest`):
  - `App.kt` — Root composable, typed route navigation stack, animated 4-era theme wrapper, live match ticker.
  - `model/UrjaModels.kt` — Domain models, `UrjaEra`, typed `UrjaRoute`, `PointsConfig`.
  - `data/Repositories.kt` & `data/DemoUrjaRepository.kt` — Clean repository contracts, demo fest data & `DefaultPredictionGrader`.
  - `state/UrjaAppStore.kt` — Reactive state container, points ledger invariants, locking/auto-grading, geofence check-in, team registration & store redemption.
  - `ui/theme/UrjaTheme.kt` — Animated 4-era design tokens (`UrjaTheme(era)`).
  - `ui/components/` — `UrjaIcons.kt` (custom vector sport pictograms & UI icons) and `UrjaComponents.kt`.
  - `ui/screens/` — `SplashScreen.kt`, `AuthSheet.kt`, `AadiTabScreen.kt`, `VirasatTabScreen.kt`, `UdaanTabScreen.kt`, `VijayTabScreen.kt`, `DetailScreens.kt`, `ProfileScreen.kt`.
- `/docs/BACKLOG.md` — Full epic, ticket, and milestone specification.

---

## Running & Building

### iOS CI
GitHub Actions runs the `iOS build and test` check on `macos-15` with Xcode 26.3 (Swift 6.2), JDK 21 and the iOS Simulator SDK. It runs the shared iOS simulator tests, then builds the iOS app for the simulator. It needs no code signing, sign-in or secrets. The `main` branch requires this check.

Xcode 26 or later is required: `firebase-ios-sdk` 13 (needed by the `dev.gitlive` Firebase libraries) declares Swift tools 6.2.

To run the same steps locally on macOS:
```bash
./gradlew :shared:iosSimulatorArm64Test
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO ARCHS=arm64 build
```
Build through the shared `iosApp` scheme, not `-target iosApp`. A bare target build compiles each Swift package in its own folder, and Firebase's nanopb module map can't be found.

The Xcode project includes `iosApp/KotlinMultiplatformLinkedPackage`, Kotlin's SwiftPM linkage package for the `dev.gitlive` Firebase modules. If you change Kotlin dependencies that bring Swift packages, regenerate it on a Mac and commit the result:
```bash
XCODEPROJ_PATH="$PWD/iosApp/iosApp.xcodeproj" ./gradlew :shared:integrateLinkagePackage
```
CI runs the same task before the Xcode build and uploads any changes as the `kmp-linkage-patch` artifact.

### Android (Android Studio or CLI)
1. Open the project in Android Studio (JDK 17+ / Gradle wrapper included).
2. Run the **`androidApp`** run configuration on an emulator or physical device, or build via terminal:
   ```bash
   ./gradlew :androidApp:assembleDebug
   ```

### iOS (macOS + Xcode)
1. Open `iosApp/iosApp.xcodeproj` in Xcode (or select the `iosApp` run configuration in Android Studio on macOS).
2. Build and run on an iOS Simulator or iPhone.

### Shared Unit Tests
Run the core logic, prediction grading, geofence check-in, points ledger, and team registration tests:
```bash
./gradlew :shared:testAndroidHostTest
```

### Local Firebase emulators (debug builds)
Debug builds can use the local emulators (Auth, Firestore, Functions) instead of the real backend; release builds never do (`./gradlew :androidApp:verifyReleaseBackend`, run in CI, fails otherwise).
1. Start them from the repo root: `npm --prefix functions run build`, then `firebase emulators:start --only auth,firestore,functions --project demo-urja-functions`. For a physical phone, add `"host": "0.0.0.0"` to each emulator in a local copy of `firebase.json`.
2. Seed sample fixtures: `FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099 npm --prefix functions run seed:matches`. The seed scripts are emulator-only test helpers in `functions/test-support/` and refuse to run without both addresses.
3. Point the app at them:
   - **Android:** add `urja.emulatorHost=10.0.2.2` to `local.properties` (Android emulator), or your computer's LAN IP for a phone, then rebuild the debug app. Remove the line to use the real backend again.
   - **iOS:** Edit Scheme > Run > Environment Variables: `URJA_EMULATOR_HOST` = `127.0.0.1` (Simulator) or your Mac's LAN IP (iPhone). Only Debug builds read it.

Signed-in athletes see exactly the fixtures in `matches/*` (#93). If they can't be loaded, the app shows an error with Retry; it never falls back to demo matches. The demo account keeps the demo matches.

### Device Notifications
- On app launch, URJA requests the operating system's notification permission. If permission is denied, the Notifications sheet explains how to enable it and links to the app's notification settings.
- The Notifications sheet and its existing controls remain unchanged; they apply to the in-app inbox and are not synced as remote device alert categories.
- The in-app inbox may contain older alerts labelled `SAMPLE`; these historical items are never scheduled as device notifications. The app clears any legacy sample notifications left by earlier builds.
- Devices register their FCM token only after the account's Firestore profile is complete and notification permission is granted. Registrations live under `users/{uid}/notificationDevices/{deviceId}` and contain no device alert categories. Firestore rules require the authenticated owner and a completed profile.
- Organizer campaigns are sent from Firebase Console. The app sets the Analytics user property `profile_complete=true` only after profile completion; create a Firebase Analytics audience where that property equals `true`, then target that audience when creating a campaign instead of all app installations. Audience membership can take time to update.
- Firebase Functions send live-start, score-change, final-result, and 15-minute kickoff notifications only to completed-profile device registrations. Match events older than a device registration are not delivered, and past campaigns are not replayed to new installs.
- To enable delivery, confirm Android `google-services.json` points to the intended Firebase project, enable Push Notifications for the iOS app's Apple App ID, and upload the APNs authentication key, Key ID, and Team ID in Firebase Project Settings → Cloud Messaging. Firebase Messaging is included in both app targets; the repository has Debug and Release APNs entitlements, but signing still requires the correct Apple team/provisioning profile.
- Deploy the backend and security rules with `firebase deploy --only functions,firestore:rules`. Scheduled reminders require a Firebase billing plan that supports Cloud Scheduler. The Admin SDK uses the Functions runtime service account; never place service-account credentials or APNs private keys in the app or repository.
- Points-awarded remains an in-app preference only until an authoritative backend points event exists; client-writable points state is not used to trigger remote pushes.

### Deep Links
Links with the custom `urja://` scheme open a screen on Android and iOS, from a cold start or while the app is running. They are meant for venue QR codes, shared links and notification payloads. Parsing lives in `shared/.../navigation/UrjaDeepLink.kt`.

| URI | Opens |
|-----|-------|
| `urja://home` | Home (Arena Hub) |
| `urja://schedule` | Schedule tab |
| `urja://live` | Live tab |
| `urja://rewards` | Rewards tab |
| `urja://profile` | Profile tab |
| `urja://match/{matchId}` | Match detail |
| `urja://match/{matchId}/stream` | Live stream |
| `urja://match/{matchId}/predict` | Predict the match |
| `urja://match/{matchId}/check-in` | Venue check-in |
| `urja://venue/{venueId}` | Venue popup |
| `urja://sport/{sportId}` | Heritage sport popup |
| `urja://legend/{legendId}` | Legend popup |

- IDs must match `[A-Za-z0-9_-]{1,64}`. The scheme and path words ignore case, one trailing `/` is allowed, and `?query` / `#fragment` are ignored.
- An unknown path, a bad ID, an extra path segment or another scheme opens Home. So does an unknown venue, sport or legend ID. An unknown match ID opens the match screen's "Match not found." state.
- Signed out: the link is held, the sign-in screen shows, and the screen opens right after sign-in.
- Back from a linked screen returns to Home after a cold start, or to where you were if the app was already open.
- Notification taps send `data.matchId` through the same parser as `urja://match/{matchId}`.
- Intro, Welcome, era chapters, profile editing and the bottom sheets are not linkable. Verified `https://` App Links / Universal Links are not set up.

Manual checks:
```bash
adb shell am start -a android.intent.action.VIEW -d "urja://match/m_cric_live"
xcrun simctl openurl booted "urja://match/m_cric_live"
```

---

## Demo Account & Interactive Pitch Walkthrough

- **Demo Credentials:** `demo@urja2027.edu` / `urja2027` (or tap **One-Tap Demo Pass** on the Welcome screen).
- **Launch Splash:** A logo-only URJA'27 splash fades in on launch and hands over to the Welcome portal in about 2 seconds (shorter with **Reduced Motion**); it can be replayed from the welcome card's replay button.
- **Prediction Auto-Grading Demo (demo account only):** the store's demo lock (`startUpcomingMatchForDemo`) and simulated final result (`finalizeMatchAndAutoGrade`) lock a prediction and credit points on the device. They do nothing for a signed-in athlete (Google on Android, Apple on iOS), whose fixtures, scores and results come from the server (#93).
- **Venue Check-In Demo:** Open **VIJAY → Check-In** on a LIVE match to test both **Inside Stands (Verified +150 pts)** and **Outside Geofence (Declined)** flows.

### Account deletion

Profile > Delete account removes the athlete's profile, registrations, predictions, points and check-ins for good. The athlete confirms, then signs in again (Apple on iOS, Google on Android). On iOS the Sign in with Apple token is revoked first. The `deleteAccount` callable then deletes the data and the Auth user, and the app returns to Welcome. Organiser owner accounts can't be deleted in the app, and the demo pass doesn't offer deletion.
