# Ticket: #69 — [QA] Add iOS build and test coverage to CI

## Summary

Added a macOS GitHub Actions job that runs the shared iOS simulator tests and builds the iOS app for the simulator with code signing disabled. Documented the CI toolchain and equivalent local macOS commands in the README. Configured `main` to require the `iOS build and test` status check. The Android checks remain unchanged.

## Files changed

**CI**
- `.github/workflows/ci.yml` — Adds the macOS iOS test and simulator app build job.

**Documentation**
- `README.md` — Documents the iOS CI environment, local commands, and required status check.

## How to test

On macOS with JDK 21 and Xcode installed:

```bash
./gradlew :shared:iosSimulatorArm64Test
xcodebuild -project iosApp/iosApp.xcodeproj -target iosApp -configuration Debug -sdk iphonesimulator CODE_SIGNING_ALLOWED=NO build
```

Open a PR targeting `main` and confirm the `iOS build and test` check runs and passes alongside the existing Android workflow.

Validation run in this Windows environment:

- `.\gradlew.bat :shared:testAndroidHostTest :androidApp:assembleDebug` — passed.
- `python -c "import yaml; data=yaml.safe_load(open('.github/workflows/ci.yml', encoding='utf-8')); print('workflow YAML parsed; jobs:', ', '.join(data['jobs'].keys()))"` — passed; both jobs parsed.
- `git diff --check` — passed.
- iOS simulator tests and Xcode build — not run locally; require macOS/Xcode. The initial CI run exposed a SwiftPM tool-version mismatch, iOS Kotlin compile errors, and a session test that assumed an in-memory cache. The workflow now selects Xcode 26.3, the iOS source handles nullable settings and imports the UIKit registration extension, and the test clears its persistent profile cache before/after running; rerun is pending.

## Acceptance criteria

- [x] **Met:** The workflow is configured to run Android and iOS build/test jobs on PRs targeting `main`.
- [ ] **Not yet verified:** The iOS app target is configured to compile on macOS; confirm with the first macOS CI run.
- [ ] **Not yet verified:** Shared tests are configured for `iosSimulatorArm64Test`; confirm successful execution on macOS CI.
- [x] **Met:** The `iOS build and test` status check is required for `main`.
- [x] **Met:** README documents the CI commands and Xcode/JDK assumptions.
- [x] **Met:** The iOS build disables code signing and the workflow uses no interactive sign-in or secrets.

## Deviations / decisions

- Used the existing `iosSimulatorArm64` Gradle target and the Xcode project target `iosApp`; no new dependencies or signing credentials were added.
- Configured the required status check in GitHub branch protection. The macOS workflow itself still needs its first PR run to verify the commands against the hosted runner.

## Open questions / follow-ups

- Confirm macOS CI passes both the shared simulator tests and Xcode app build after the test-isolation fix. If the hosted Xcode version or simulator runtime requires adjustment, update the workflow and README.
