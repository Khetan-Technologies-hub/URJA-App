# URJA 2027 — Khetan Tech Force CLAUDE.md

## Project Overview
URJA 2027 is a cross-platform **Kotlin Multiplatform + Compose Multiplatform** mobile application targeting **Android** and **iOS** from a single shared Kotlin UI and domain codebase (`com.khetantechnologies.urja`).

## Directory Structure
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

## eras & Themes
| Era | Colour | Visual Language |
|-----|--------|-----------------|
| AADI — The Origin | `#A4471F` (Terracotta) | Full-bleed Vedic archer artwork, rising embers, serif display headings |
| VIRASAT — The Legacy | `#7B1E2B` (Royal Crimson) | Rich ceremonial tones, woven gold accents, archival typography |
| UDAAN — The Transformation | `#0F4C81` (Stadium Blue) | Clean broadcast score-bugs, high-contrast live badges, sans-serif UI |
| VIJAY — The Future | `#FF8A1F` (Solar Saffron on Dark) | High-energy dark futuristic arena, electric cyan accents, neon rings |

## Key Conventions
- **One ticket = one PR.** If a PR grows past a screen or two, split the ticket.
- **Titles:** `[<Era>] <imperative title>`, e.g. `[UDAAN] Schedule with day tabs and sport filters`. Use `[Core]` for cross-era work and `[QA]` for release work.
- **Branches:** `<backlog-id>-<short-name>` from `main`, e.g. `e3.2-schedule`.
- **Merging:** PR into `main` only, with a passing CI check.
- **Definition of done:**
  - Every acceptance criterion in the ticket is met
  - Builds and tests pass in CI
  - Checked on Android and iOS, or the untested platform is named in the PR
  - Sample content is labelled as sample
- **Epics are tracking issues.** Each epic issue holds a checklist of its tickets; each ticket says "Part of #<epic>" in its first line.
- **Dependencies:** list the blocking issue numbers in the ticket and add the `blocked` label until they close.
- **Platforms:** every ticket ends with where it applies: both platforms, Android only, iOS only, backend only, or no app code.

## Labels (as defined in docs/BACKLOG.md)
**Type:**
- `epic` (#5319e7) — Tracking issue for a group of tickets
- `enhancement` (#a2eeef) — A feature
- `task` (#c2e0c6) — Work with no user-visible behaviour: tooling, refactor
- `design` (#ffd4a3) — Visual design, assets, icons
- `content` (#fbe3b1) — Copy, sample data, real data
- `spike` (#d4c5f9) — Time-boxed research before building

**Priority:**
- `P0` (#b60205) — Must be in the app for the fest
- `P1` (#d93f0b) — Should be in; cut first if time runs short
- `P2` (#fbca04) — Nice to have
- `P3` (#c5def5) — Later

**Era:**
- `era: aadi` (#a4471f) — The Origin
- `era: virasat` (#7b1e2b) — The Legacy
- `era: udaan` (#0f4c81) — The Transformation
- `era: vijay` (#ff8a1f) — The Future
- `era: cross-era` (#9e9e9e) — Shared: intro, navigation, design system

**Area:**
- `area: design-system`, `area: navigation`, `area: data`, `area: auth`, `area: registrations`,
- `area: schedule`, `area: live`, `area: predictions`, `area: points`, `area: check-in`,
- `area: backend`, `area: infra`, `area: release`

**Platform (only when a ticket is not both):**
- `platform: android` (#3ddc84) · `platform: ios` (#e8e8e8)

**Blockers:**
- `needs backend` (#c94f4f) — Can't be finished until the API exists
- `needs design` (#c94f4f) — Waiting on a design decision or asset
- `needs content` (#c94f4f) — Waiting on real data from the organisers
- `blocked` (#000000) — Blocked by another issue

## Milestones (as defined in docs/BACKLOG.md)
| Milestone | Contains | Suggested target |
|-----------|----------|------------------|
| M0 — Foundations | Everything the app needs before a screen can be built | End of Dec 2026 |
| M1 — The Opening | Intro, welcome, sign up / sign in | End of Dec 2026 |
| M2 — The Journey | VIRASAT and UDAAN chapters on demo data | End of Jan 2027 |
| M3 — Engagement | The prediction and points loop on demo data | End of Jan 2027 |
| M4 — Live & backend | Real auth, live scores, streaming, check-in, all APIs | Feb 2027 |
| M5 — Release | Real content, QA, store submission | Two weeks before the fest |

## Epics (from docs/BACKLOG.md)
See `docs/BACKLOG.md` for the full epic and ticket structure (E0.1–E5.7).

## Running & Building
### Android
1. Open the project in Android Studio (JDK 17+ / Gradle wrapper included).
2. Run the `androidApp` run configuration on an emulator or physical device, or build via terminal:
   ```bash
   ./gradlew :androidApp:assembleDebug
   ```

### iOS (macOS + Xcode)
1. Open `iosApp/iosApp.xcodeproj` in Xcode (or select the `iosApp` run configuration in Android Studio on macOS).
2. Build and run on an iOS Simulator or iPhone.

### Shared Unit Tests
```bash
./gradlew :shared:testAndroidHostTest
```

## Demo Account & Interactive Pitch Walkthrough
- **Demo Credentials:** `demo@urja2027.edu` / `urja2027` (or tap **One-Tap Demo Pass** on the Welcome screen).
- **Launch Splash:** A logo-only URJA'27 splash fades in on launch and hands over to the Welcome portal in about 2 seconds.
- **Prediction Auto-Grading Demo (demo account only):** the store's demo lock and simulated final result lock a prediction and credit points on the device. They do nothing for a signed-in Google athlete.
- **Server fixtures (#93):** signed-in athletes load matches from the `getMatches` callable, never demo matches; a failed load shows an error with Retry. Debug builds can use the local emulators (README "Local Firebase emulators"); release builds never do.
- **Live feed (#94):** while Home, Live, Schedule or Match Detail is visible, signed-in athletes listen to `liveMatchFeed` and scores, status and clock text update in place; a finished match re-fetches its official result. Fixtures re-fetch on app resume and by pull-to-refresh. When the feed can't reach the server, those screens say "Offline · last updated hh:mm". The demo account has no feed.
- **Server predictions (#100):** signed-in athletes save picks with the `savePrediction` callable and load them with `getMyPredictions`. A pick shows as saved only after the server confirms; a refusal (locked at kickoff, started match, invalid pick) shows the server's reason. The demo athlete still saves on the device.
- **Venue check-in (#86):** signed-in athletes check in on a LIVE match with one GPS fix to start and another to claim +150 after the minimum stay; the server (#85) decides every state and credits the points. Test it against the emulators with `seed:matches` + `seed:checkins` (emulator-only helpers in `functions/test-support/`, #159; they need both `FIRESTORE_EMULATOR_HOST` and `FIREBASE_AUTH_EMULATOR_HOST`). The demo pass can't check in.
- **Server points (#102):** a signed-in athlete's balance and ledger come from `getMyPointLedger`, leaderboards and rank from `getLeaderboards`, and tiers, ranks and "ways to earn" from `getPointsConfig`.
  - They refresh on sign-in and pull-to-refresh, and `awardWelcomeBonus` runs on sign-in.
  - No client path adds or removes their points: the registration bonus, device check-in and redemption are off, and the challenge bonus is removed.
  - They also reload after a verified check-in. The last server copy is saved per account for an instant balance and offline use; a failed first load with nothing saved shows Retry on Rewards.
  - Leaderboards and rank are in the store, but no screen shows them yet.
  - The demo athlete keeps the demo ledger and board.
- **Server catalogue (#105):**
  - Signed-in athletes read published `events`, `venues`, `colleges` and `sports` from Firestore once signed in. They never see the demo catalogue; a failed load shows nothing and pull-to-refresh retries it. A document that can't be read is skipped; the rest still show.
  - The profile form picks a college from the list, or Other with a typed name, and `users/{uid}.collegeId` is saved (`"other"` for Other). Older profiles with only a typed college still load, and are asked to pick one.
  - Leaderboards group a listed college by `collegeId`, and Other by its typed name, so unlisted colleges never share one row.
  - Venues show their address, an "Open in Maps" link and today's matches (IST). The demo athlete keeps the sample catalogue.
- **Fest content (#107):**
  - Signed-in athletes read the published `festConfig/current`, which drives the countdown, edition, dates and day → era.
  - They also read `eraContent` (era hero cards and key moments), heritage sports, legends (with images via Coil, listed on the era screen their `era` names; none = VIRASAT; each section loads and fails on its own), past editions, milestones and champions. These load once signed in; pull-to-refresh reloads them, and an app resume does only when they're over 15 minutes old.
  - Until something is published they see nothing (empty sections are hidden), never sample content. The demo athlete gets `DemoFestContent`, labelled SAMPLE.
