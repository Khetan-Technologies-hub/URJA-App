# Ticket: #79 — [Core] Drive screen navigation from the UrjaRoute back stack

## Summary

The `UrjaRoute` back stack in `UrjaAppStore` now decides what is on screen.
- **`App.kt`:** the 12 per-screen `remember` variables and the 5 `mounted*` exit-animation variables are gone. The topmost non-overlay route picks the screen, and an overlay route on top (a popup or a sheet) is drawn over it.
- **Store:** bottom tabs are root routes. System back pops exactly one route; on another tab it goes to Home, and on Home it lets Android close the app.
- **Opening a route directly:** if the stack has no tab at its root, Home is placed underneath, so back always lands on Home.
- **Notification taps:** both entry points go through `store.openWhenSignedIn(route)`. A route tapped while signed out is held and pushed after sign-in resets the stack to Home.
- **Saved tab state:** each tab's state lives in a `SaveableStateHolder`, so scroll position survives a detail screen. So do Schedule's day, sport filter and view, and Live's sport filter.

## Files changed

### Model
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/model/UrjaModels.kt` — adds the `EraDetail(era)`, `ProfileEdit` and `Sheet(modal: FestModal)` routes, plus `UrjaRoute.isTabRoot` and `UrjaRoute.isOverlay`, so every reachable screen has a route and the app knows how to draw it.
- `.../model/FestTab.kt` — a doc comment only: `FestModal` is now opened through `UrjaRoute.Sheet`.

### State
- `.../state/UrjaAppStore.kt` — the navigation rules:
  - New: `pendingRoute`, `selectedTab`, `canGoBack`, `replaceTop()`, `selectTab()`, `handleBack()` and `openWhenSignedIn()`.
  - `navigate()` now treats a tab route as "select tab" and puts `Hub` underneath when the stack has no tab root.
  - `completeSignIn()` pushes a held `pendingRoute` after resetting the stack to `[Hub]`.

### UI
- `.../App.kt` — renders from `store.backStack`:
  - **Screen layer:** the existing `AnimatedContent`, keyed by the gate (`boot`/`auth`/`profile`), the full-screen route, or `"main"` for the tabs. Same transition as before.
  - **Overlay layer:** one `AnimatedContent` over the top route when it's an overlay. Sheets keep their fade with the plate's own slide; popups fade and slide up as before.
  - **Back:** `SystemBackHandler` is enabled only inside the signed-in app and calls `store.handleBack()`.
  - **Notifications:** both entry points call `store.openWhenSignedIn`.
  - **Tabs:** the duplicated rail and bottom-bar tab code is merged into private `TabShell` and `TabContent`, with each tab wrapped in `SaveableStateProvider`.
  - **Double taps:** the `close()` and `swap()` helpers act only while their route is on top, so a double tap during an exit animation can't pop twice.
- `.../ui/screens/ScheduleScreen.kt` — `day`, `sport` and `view` use `rememberSaveable`, so the tab's state holder restores them after a detail screen.
- `.../ui/screens/LiveScreen.kt` — `sport` uses `rememberSaveable`, for the same reason.

### Tests
- `shared/src/commonTest/kotlin/com/khetantechnologies/urja/NavigationTest.kt` (new, 7 tests):
  - push, pop and replace (including `replaceTop`)
  - back order: Venue → Match → sheet, closing newest first
  - back on a root tab goes Home; back on Home returns `false`
  - opening `MatchDetail` on an Intro-only stack, where back goes Home
  - the selected tab kept across Match and Era detail
  - a route held until demo sign-in
  - a route opened at once when already signed in

## How to test

1. `./gradlew :shared:testAndroidHostTest` should pass 24 tests with 0 failures (7 new in `NavigationTest`).
2. `./gradlew :androidApp:assembleDebug` should build.
3. On an Android phone, signed in:
   - **Back order and scroll:** Schedule → scroll down → tap a match → system back. You should be on Schedule at the same scroll position.
   - **Filters kept:** Schedule → Day 03 → tap the match → back. Day 03 should still be selected.
   - **Back from a tab:** system back on Schedule should go to Home.
   - **Sheet:** tap the bell → system back. The sheet should close and Home should stay.
   - **Popup over a screen:** Home → Evolution of Sports → Virasat → scroll → tap Kushti, and the popup opens over Era detail. Back should return to Era detail at the same scroll, back again should return to Home at the same scroll, and back on Home should close the app.
   - **Notification, cold start:**
     ```
     adb shell am force-stop com.khetantechnologies.urja
     adb shell am start -n com.khetantechnologies.urja/.MainActivity --es matchId m_cric_live
     ```
     The live cricket match should open, and back should go to Home.
   - **Notification, warm start:** switch to Schedule, press Home, then run
     ```
     adb shell am start --activity-single-top -n com.khetantechnologies.urja/.MainActivity --es matchId m_bball_up
     ```
     The basketball match should open, and back should return to Schedule.

Verified here: steps 1–3 on a Samsung phone (1080×2340), screenshot by screenshot.

## Acceptance criteria

- **Met:** every screen reachable in the app has an `UrjaRoute` (new: `EraDetail`, `ProfileEdit`, `Sheet`), and `App.kt` holds no per-screen visibility state. Only `ready` and the tab `SaveableStateHolder` remain.
- **Met:** push, pop and replace work, with the existing enter and exit transitions. Leaving screens animate out because `AnimatedContent` keeps drawing the outgoing route.
- **Met:** back closes the most recently opened screen first. The Venue → Match → back case is unit-tested. On the phone, popup → Era detail → Home was checked.
- **Met:** a detail route opened directly shows the screen, and back returns to Home (unit test, plus the cold-start notification on the phone).
- **Met:** the selected tab and its scroll position survive opening and closing a detail screen (phone: Schedule and Home). Schedule's day and filters survive too.
- **Met:** a notification tap opens its match when signed in, both cold and warm (phone). The signed-out → sign-in case is covered by a unit test only, because Google sign-in wasn't run on the phone.
- **Met:** shared tests cover push/pop/replace, back at root, opening a route without its parent, and holding a route until sign-in.
- **Partly met:** CI will run when the PR opens. **Checked on Android; iOS is untested** (Windows only, no Mac). iOS has no system back, so only the in-app back buttons apply there, and they use the same shared code.

## Deviations / decisions

- **The three `FestModal` sheets are now routes (`UrjaRoute.Sheet`), not overlay state.** The ticket asked for this decision to be recorded. Making them routes means back closes them in stack order and a notification or deep link can open one later. They still look and animate like sheets.
- **Popups stay popups.** `SportDetail`, `LegendDetail` and `VenueDetail` are overlay routes drawn over the screen below, as before. The unused full-screen `VenueDetailScreen`/`SportDetailScreen`/`LegendDetailScreen` are left untouched.
- **Only the top overlay is drawn.** If two overlays are stacked (for example a sheet over a venue popup), the lower one shows again after back.
- **`navigate()` with a tab route selects that tab** (`replaceRoot`) instead of stacking it, so tabs never pile up history.
- **When the stack has no tab root (for example the signed-out `[Intro]`), `navigate()` replaces it with `[Hub, route]`.** This drops the signed-out route, which the signed-in app never shows.
- **Boot, sign-in and first-run profile setup stay gates** driven by `ready`/`isSignedIn`/`needsProfileSetup`, not routes. `Intro` and `Welcome` keep their current store behaviour.
- **Unchanged behaviour carried over:** Era detail → Predict and Era detail → Check-in replace the era screen (`replaceTop`). "Predict Winner" on match detail still just closes the screen.
- **Extra beyond the ticket:** Schedule and Live filters use `rememberSaveable`. This fixes the "back from match detail resets Schedule to Day 2" issue noted in the #89 handoff.

## Open questions / follow-ups

- **iOS check** when Mac access is available (alongside PR #88's iOS check).
- **Deep links, #80,** can now call `store.openWhenSignedIn(route)` directly.
- **"Predict Winner" on match detail only closes the screen.** It could push `PredictMatch` instead. That's a product call, out of scope here.
- **`store.selectEra()` still resets the stack to `[Hub]`** when Home isn't on top. Today it is only called from Home, so nothing visible changes.
- **The phone now has this branch's build installed.**
