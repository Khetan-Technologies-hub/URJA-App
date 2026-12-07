# Ticket: #81 — [Core] Respect the system reduce-motion setting

## Summary

The app now follows the phone's reduce-motion setting: Android "Remove animations" (animator duration scale 0) and iOS "Reduce Motion".
- **Reading it:** `isSystemReduceMotionEnabled()` is read before the first frame and again on every return to the foreground (`ON_RESUME`), into `UrjaAppStore.reducedMotionEnabled`.
- **Sharing it:** `UrjaTheme` passes it to every screen as `LocalReducedMotion`.
- **When it's on:**
  - Screens, tabs, popups and sheets switch with a 150 ms fade.
  - The LIVE dot, the Home score ticker loop and both loading spinners stop.
  - The tab underline, the button press and a popup's snap-back after a short drag no longer animate.
  - The notification switches use a toggle that doesn't slide.
  - Taps show a fading tint instead of Material's growing ripple.
- **With the setting off,** every animation uses its original values.

## Files changed

### Reading the setting
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/Platform.kt` — `expect fun isSystemReduceMotionEnabled()`.
- `.../androidMain/.../Platform.android.kt` — `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`, read through the activity's `contentResolver`. It returns `false` when there's no activity.
- `.../iosMain/.../Platform.ios.kt` — `UIAccessibilityIsReduceMotionEnabled()`.
- `.../state/UrjaAppStore.kt` — the unused `toggleReducedMotion()` is renamed `setReducedMotion()` and documented.

### Sharing it with the UI
- `.../ui/theme/ReducedMotion.kt` (new):
  - `LocalReducedMotion`, which defaults to `false`.
  - The `ReducedMotion` helpers: `FADE_MILLIS = 150`, `duration(millis, reduced)` and `crossFade()` (a fade only, with no size animation).
  - `FadeTintIndication`, the tap tint that fades in over `Motion.press` (90 ms).
- `.../ui/theme/UrjaTheme.kt` — a new `reducedMotion` parameter that provides `LocalReducedMotion`. When it's on, it also swaps `LocalIndication` for `FadeTintIndication` and sets `LocalRippleConfiguration` to `null`.
- `.../App.kt`:
  - The store reads the setting when it's created, and `LifecycleEventEffect(ON_RESUME)` reads it again.
  - The value is passed to `UrjaTheme`.
  - The screen, overlay and tab `AnimatedContent`s use `ReducedMotion.crossFade()` when it's on.
  - `BootPlate` uses `LoadingRing`.

### Turning off each animation
- `.../ui/components/PaperKit.kt`:
  - **New `LoadingRing`:** it spins normally and is a still three-quarter ring under reduced motion. It's used by `BootPlate` and `PrimaryButton`, which also shows "…" under reduced motion.
  - **`LivePill`:** the dot stays at full brightness instead of pulsing.
  - **Bottom-bar underline:** its duration is 0.
  - **`pressSink`:** there's no sink at all under reduced motion.
- `.../ui/screens/HomeScreen.kt` — the `LiveTicker` auto-scroll loop doesn't start under reduced motion. The strip can still be scrolled by hand.
- `.../ui/screens/Modals.kt` — the sheet plate's `animateEnterExit` slide becomes `None`, so it fades with its container. The notification preference `Switch` becomes a private `StillSwitch` under reduced motion: same 52×32 size and colours, `Role.Switch`, the same semantics, and a 48 dp touch target.
- `.../ui/screens/DetailPopups.kt` — `settleBack()` resets the drag offset instantly under reduced motion, and animates otherwise. It replaces two duplicated blocks.

### Tests and build
- `shared/src/commonTest/kotlin/com/khetantechnologies/urja/ReducedMotionTest.kt` (new, 5 tests):
  - the store flag defaults to off and can be set
  - `LocalReducedMotion` defaults to `false` in a real composition
  - a provided value is carried through
  - durations are unchanged with full motion and 0 under reduced motion
  - `crossFade()` is exactly a ≤150 ms fade in and out, with no size transform
- `shared/build.gradle.kts` — `isReturnDefaultValues = true` for host tests, so a composition can run on the Android host. Without it, the Compose runtime's calls to `android.os.Trace` and `android.util.Log` throw.

## How to test

1. `./gradlew :shared:testAndroidHostTest` should pass 42 tests with 0 failures (5 new).
2. `./gradlew :androidApp:assembleDebug` should build.
3. **Android, setting off:** open the app and confirm everything looks as before. The Home ticker scrolls, the LIVE dot pulses, sheets slide up, tabs slide, and the loading ring spins.
4. **Android, setting on, without restarting:** with the app open, press Home, then turn on Settings → Accessibility → "Remove animations" (or run the three `adb` commands below). Return to the app. Then:
   - The Home ticker should stay still.
   - The bell sheet should fade in place.
   - Tabs should cross-fade.
   - The LIVE dots should stay solid.
   - A cold start should show a still ring on "Loading the arena…".
   ```
   adb shell settings put global animator_duration_scale 0
   adb shell settings put global transition_animation_scale 0
   adb shell settings put global window_animation_scale 0
   ```
   Set them back to `1` afterwards.
5. **iOS (needs a Mac):** Settings → Accessibility → Motion → Reduce Motion, then repeat steps 3–4.

Verified here, on a Samsung phone, with recorded videos compared frame by frame at 30 fps:
- **Setting off:** the Home ticker region changed every frame (mean change 13.7), the sheet slid up over about 5 frames, and the loading ring spun.
- **Setting on, switched while the app was in the background:** the process ID was the same before and after, so this was a resume and not a restart.
  - The ticker region was still (mean change 0.01).
  - The sheet and tab changes were cross-fades in place, about 3–5 frames long, with no sliding in the frames.
  - The Live tab showed no change between transitions, so the LIVE dot had stopped.
  - On a cold start, the loading area had zero frame-to-frame change (a still ring), then cut straight to Home.
- The phone's animation scales were put back to 1 afterwards.

**Not checked on the device:** tapping the still switch, a short popup drag, the tap tint, and a loading button. These are code-reviewed only.

## Acceptance criteria

- **Met on Android, untested on iOS:** with the setting on, nothing moves, scales, rotates or loops, and only fades of 150 ms or less remain. Every animation found in `commonMain` is covered: `App.kt`, `PaperKit.kt`, `HomeScreen.kt`, `Modals.kt` and `DetailPopups.kt`. The recordings above show the main flows. All screens share the same transitions and components, so every era is covered by the same code, but not every era screen was recorded.
- **Met:** the loading screen shows a still logo, text and ring, and hands over as soon as loading finishes. That moment is driven by data loading, not a timer, so it isn't slower.
- **Met:** switching the setting while the app is in the background takes effect on return without a restart (same process ID, checked on the phone).
- **Met:** with the setting off, every animation uses its original values. The only new code on that path is `ReducedMotion.duration(x, false) == x`, which is unit-tested, and the baseline recording matches today's behaviour.
- **Met:** a shared test covers the store flag and the `CompositionLocal` default.
- **Partly met:** CI is pending until the PR opens. **Checked on Android; iOS is untested** (no Mac). The `UIAccessibilityIsReduceMotionEnabled` call will first compile in CI's iOS job.

## Deviations / decisions

- **The ticket's list of animations didn't match the code.** It mentions "4 `rememberInfiniteTransition` loops in PaperKit", but there's one, the LIVE dot. The other endless motion was the two loading spinners and the Home ticker. `CLAUDE.md`'s "2-second fading splash" no longer exists; the loading screen (`BootPlate`) is what's covered.
- **Still loading indicator** (developer's decision): a three-quarter ring that doesn't rotate. Buttons add "…" so a still ring doesn't look stuck.
- **Tap ripple replaced by a fading tint** (developer's decision), under reduced motion only. It's done once in `UrjaTheme` through `LocalIndication`, rather than in each of the roughly 60 tappable places.
- **No press sink under reduced motion,** where the plan had an instant 1 dp sink. Even an instant jump moves the button, and the ticket says nothing may move. Each control's pressed colour is the feedback.
- **Notification switch:** Material's `Switch` always slides its thumb, so a small `StillSwitch` with the same look replaces it under reduced motion only.
- **Test setup:** `isReturnDefaultValues = true` is now on for all Android host tests. The existing 37 tests still pass with it.

## Open questions / follow-ups

- **iOS check on a Mac:** Reduce Motion on and off, changing it while the app is in the background, and the loading screen.
- **Existing popup behaviour, unchanged:** dragging a popup's content down while it's scrolled to the top moves the sheet (`nestedScrollConnection`), and nothing settles it back afterwards. That's existing behaviour in `DetailPopups.kt`, not touched here.
- **`AnimatedDetailSheet` in `DetailPopups.kt` is unused,** and was left as it is.
- **Out of scope:** an in-app reduce-motion override in Profile.
- **The phone now has this branch's build installed.**
