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
  - `ui/screens/` — `SplashScreen.kt`, `AuthScreens.kt`, `AadiTabScreen.kt`, `VirasatTabScreen.kt`, `UdaanTabScreen.kt`, `VijayTabScreen.kt`, `DetailScreens.kt`, `ProfileScreen.kt`.
- `/docs/BACKLOG.md` — Full epic, ticket, and milestone specification.

---

## Running & Building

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

### Device Notifications
- On app launch, URJA requests the operating system's notification permission. If permission is denied, the Notifications sheet explains how to enable it and links to the app's notification settings.
- The Notifications sheet has independent controls for match starts, live updates, final results, and points awarded. Preferences persist in Android SharedPreferences and iOS UserDefaults.
- When permission and a category are enabled, matching sample inbox alerts are mirrored to native device notifications once per alert. Device titles and the inbox section identify them as `SAMPLE`; match-related alerts open the corresponding match detail.
- Signed-in devices register their FCM token and category preferences under `users/{uid}/notificationDevices/{deviceId}`. Firestore rules restrict writes to the authenticated owner; Firebase Functions send pushes only from trusted backend code.
- A match entering `LIVE` sends a live update, score changes while live send live updates, and completion sends the result. Matches with a Firestore `kickoffAt` timestamp also receive a reminder about 15 minutes before kickoff. The scheduled reminder uses Cloud Scheduler.
- To enable delivery, confirm Android `google-services.json` points to the intended Firebase project, enable Push Notifications for the iOS app's Apple App ID, and upload the APNs authentication key, Key ID, and Team ID in Firebase Project Settings → Cloud Messaging. Firebase Messaging is included in both app targets; the repository has Debug and Release APNs entitlements, but signing still requires the correct Apple team/provisioning profile.
- Deploy the backend and security rules with `firebase deploy --only functions,firestore:rules`. Scheduled reminders require a Firebase billing plan that supports Cloud Scheduler. The Admin SDK uses the Functions runtime service account; never place service-account credentials or APNs private keys in the app or repository.
- Points-awarded remains an in-app preference only until an authoritative backend points event exists; client-writable points state is not used to trigger remote pushes.

---

## Demo Account & Interactive Pitch Walkthrough

- **Demo Credentials:** `demo@urja2027.edu` / `urja2027` (or tap **One-Tap Demo Pass** on the Welcome screen).
- **Launch Splash:** A logo-only URJA'27 splash fades in on launch and hands over to the Welcome portal in about 2 seconds (shorter with **Reduced Motion**); it can be replayed from the welcome card's replay button.
- **Prediction Auto-Grading Demo:** Open **VIJAY → Predict**, pick your winner & bonus options on an upcoming match, tap **Demo Lock** to observe prediction locking, then tap **Simulate Final Result & Auto-Grade** to watch points credit automatically to your Personal Points Table and Leaderboard!
- **Venue Check-In Demo:** Open **VIJAY → Check-In** on a LIVE match to test both **Inside Stands (Verified +150 pts)** and **Outside Geofence (Declined)** flows.
