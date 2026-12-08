# Ticket: #121 — [UDAAN] Keep phones in portrait and open the live stream full screen in landscape

## Summary

Phones now stay in portrait on every screen, and tablets still rotate freely. The live stream card has a new full-screen button in its corner: 48 dp, labelled "Full screen" (and "Exit full screen" once open). Tapping it shows the stream on its own, filling the screen in landscape on every device, a tablet held in portrait included, because matches are filmed in landscape. The app header, nav, back row and match details are hidden, and on Android the system bars are too. Back, or the button again, returns to the stream screen in the normal orientation: portrait on a phone, free rotation on a tablet. There is still no real player, so full screen shows the existing placeholder card (sample content), as the ticket allows.

## Files changed

### Orientation rule (shared)
- `shared/src/commonMain/.../ScreenOrientation.kt` (new): `ScreenOrientation` (Portrait / Landscape / Unlocked) and `screenOrientationFor(isPhone, fullScreenStream)`, the one rule both platforms follow. Also `isPhoneSize(smallestWidthDp)`, under 600 dp, the same line as #120, and the `expect` composable `FullScreenStreamEffect(active)`.

### Android
- `shared/src/androidMain/.../ScreenOrientation.android.kt` (new):
  - `Activity.applyUrjaOrientation()` maps the rule to `requestedOrientation`: `PORTRAIT`, `SENSOR_LANDSCAPE` (either side), or `UNSPECIFIED` (follows the system setting).
  - The `actual` `FullScreenStreamEffect` applies it and hides the system bars while full screen is on, then puts both back when it ends.
- `androidApp/.../MainActivity.kt`: calls `applyUrjaOrientation()` in `onCreate`, before the first frame, so a phone never draws landscape.

### iOS (written, not run)
- `shared/src/iosMain/.../ScreenOrientation.ios.kt` (new): `UrjaOrientation` holds the full-screen flag and exposes `allowsPortrait(isPhone:)` / `allowsLandscape(isPhone:)`. Its `onChange` callback is set by Swift. The `actual` `FullScreenStreamEffect` flips the flag.
- `iosApp/iosApp/iOSApp.swift`:
  - `AppDelegate` implements `supportedInterfaceOrientationsFor`, built from those two answers: iPhone portrait only, or iPad portrait and upside-down, plus landscape when allowed.
  - On change, it calls `setNeedsUpdateOfSupportedInterfaceOrientations()` and `requestGeometryUpdate`. The deployment target is iOS 18.2, so both APIs are available.
  - The Xcode iPhone orientation list keeps its landscape entries, so the app is allowed to turn for the stream.

### UI
- `shared/src/commonMain/.../ui/screens/LiveStreamScreen.kt`:
  - The card becomes a private `StreamPlate` with an `IconControl` (`Fullscreen` / `FullscreenExit` icon, 48 dp) in the bottom-right corner.
  - New public `FullScreenStream(matchId, store, onExit)` draws the plate filling the screen. In full screen, the control is padded clear of the notch and home indicator (`WindowInsets.safeDrawing`).
  - `LiveStreamScreen` gains an `onFullScreen` parameter.
- `shared/src/commonMain/.../App.kt`:
  - `streamFullScreen` (saveable) drives a top layer that draws `FullScreenStream` above everything, outside the width-capped, status-bar-padded column.
  - It is only on while the stream screen is the base route, no overlay is open and the user is in the app. Leaving the screen resets it.
  - A second `SystemBackHandler`, declared after the main one, makes Back exit full screen first.
  - The screen underneath is hidden from TalkBack/VoiceOver while full screen is up.

### Tests
- `shared/src/commonTest/.../ScreenOrientationTest.kt` (new): phone → portrait, tablet → unlocked, full screen → landscape on both, and the 600 dp boundary.
- `shared/src/androidHostTest/.../ui/LargeTextLayoutTest.kt`:
  - `fullScreenStreamInPhoneLandscapeAt200Percent`: nothing clipped at 780×360 dp and 200% text, and "Exit full screen" is ≥ 48 dp and calls `onExit`.
  - `liveStreamHasAFullScreenButton`: a "Full screen" button with role Button, ≥ 48 dp, that calls `onFullScreen`.
  - The existing stream test passes the new parameter.

### Evidence
- `docs/screenshots/ticket-121/`:
  - 1–3: Samsung SM-A156E phone. The stream in portrait, full screen in landscape, and back in portrait.
  - 4–6: Lenovo TB336ZU tablet. The home screen in landscape with the side rail, the stream in portrait, and full screen in landscape.

## How to test

1. Run the tests:
   ```bash
   ./gradlew :shared:testAndroidHostTest
   ```
   Expect 103 tests, all passing.
2. Build and install:
   ```bash
   ./gradlew :androidApp:assembleDebug
   ```
3. **Phone:** turn auto-rotate on and rotate the phone. The app stays in portrait on every tab.
4. Open Live → **Watch Stream**, then tap the corner button. The phone turns to landscape and shows only the stream, with no header, nav or status/navigation bars. This works even with auto-rotate locked.
5. Press Back. You return to the stream screen in portrait, with the bars back. Open full screen again and tap the corner button: same result.
6. **Tablet:** rotate. The app follows, with a bottom bar in portrait and a side rail in landscape (#120). Hold the tablet in portrait and open full screen: it turns to landscape. Back returns it to free rotation.
7. With TalkBack on, the corner button reads "Full screen" and, once open, "Exit full screen".

## Acceptance criteria

- [x] **On a phone, rotating the device doesn't rotate the app, except in full-screen stream.** Met. The Samsung phone reports `requestedOrientation=SCREEN_ORIENTATION_PORTRAIT`, then `SENSOR_LANDSCAPE` with display `ROTATION_90` in full screen, then `PORTRAIT` / `ROTATION_0` after Back and after the exit button.
- [x] **Live stream has a labelled full-screen button (TalkBack/VoiceOver: "Full screen"), at least 48 dp.** Met. It is a 48 dp `IconControl` with that content description, and both host tests check the label and size.
- [x] **Full screen shows the stream in landscape, without the header or nav. Back exits to portrait.** Met on Android (screenshots 2, 3 and 6).
- [x] **Tablets still rotate.** Met. The Lenovo TB336ZU reports `UNSPECIFIED`, turned from `ROTATION_0` to `ROTATION_90` with the side rail (screenshot 4), and returns to `UNSPECIFIED` after full screen.
- [x] **Checked on Android, or iOS is named as untested.** Checked on an Android phone and tablet. **iOS is untested**: the Swift and `iosMain` code was written on Windows and has not been compiled or run, because it needs a Mac.

## Deviations / decisions

- **Full screen is landscape on tablets too.** The ticket said tablets "keep rotating freely". The developer/PO clarified on 8 Dec that the stream is filmed in landscape, so full screen is always landscape. Outside full screen, tablets still rotate freely.
- **Full screen is an `App`-level layer, not a new route.** It needs to escape the width-capped, status-bar-padded column every screen sits in. It stays tied to the stream screen and resets when you leave that screen.
- **Phone vs tablet uses smallest width < 600 dp** on Android, matching #120's breakpoint, and the device idiom (`.phone`) on iOS.
- **iOS rotation lives in Swift.** The Kotlin side only holds the flag and the rule, which keeps the uncompiled Kotlin/ObjC interop surface small.
- **Android hides the system bars in full screen; iOS doesn't do it explicitly**, because iPhone hides the status bar in landscape by default.

## Open questions / follow-ups

- **iOS check on a Mac:** build and confirm the iPhone stays portrait, that full screen turns to landscape and back, and that the iPad still rotates.
- **Live tab hero glyph:** the hero on the Live tab still has a decorative ↗ corner glyph (`LiveScreen.kt`) that looks like a full-screen control but does nothing. It was out of scope here. Should it open the stream, or go?
- **Real player:** when it lands, it should replace the placeholder content inside `StreamPlate`, so both views pick it up.
