# [Core] Validate iOS builds and shared tests in CI

Issue: #51

## Summary
PR CI validates Android only. Add a macOS CI job that builds the iOS app for the simulator and runs shared iOS simulator tests, so iOS changes receive automated validation even when a developer cannot access a Mac that week.

## Backlog ID
E0.2 follow-up

## Scope
- Extend `.github/workflows/ci.yml` or add a dedicated workflow triggered on pull requests to `main` and pushes to `main`.
- Run `:shared:iosSimulatorArm64Test` on a macOS runner.
- Build `iosApp/iosApp.xcodeproj` for an iOS Simulator destination with code signing disabled; ensure the Kotlin framework integration runs as part of the build.
- Keep the existing Android CI job and artifact behavior intact.
- State in the PR checklist that CI simulator validation is not a physical-device test; record device validation when performed during the team's weekly Mac access, or explicitly mark it not tested.

## Done when
- [ ] The macOS job runs on every PR to `main` and push to `main`.
- [ ] The shared iOS simulator tests and iOS app simulator build both pass in CI without signing credentials.
- [ ] Either iOS validation failure fails the workflow and emits useful diagnostics.
- [ ] The existing Android test/build job continues to run unchanged.
- [ ] PR guidance distinguishes simulator CI from physical-device verification and allows the latter to be marked not tested.

## Depends on
none

## Platforms
iOS (CI runs on macOS; Android CI remains unchanged).
