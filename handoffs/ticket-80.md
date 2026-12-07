# Ticket: #80 — [Core] Open app screens from urja:// deep links

## Summary

`urja://` links now open the matching screen, from a cold start or while the app is running.
- **Shared parser:** `UrjaDeepLink.parse` / `format` in `commonMain` translate between link text and `UrjaRoute` for the 12 URIs in the ticket. It's plain string parsing with no platform URI classes.
- **One entry point:** both platforms drop links into `DeepLinkInbox`, and `App` passes each one to `store.openDeepLink`. The inbox keeps only the latest unread link, so a cold-start link isn't lost.
- **Signed in or out:** a link opens at once when signed in, or right after sign-in when signed out. #79's `openWhenSignedIn` does the holding.
- **Fallbacks:** a link that doesn't parse opens Home. So does an unknown venue, sport or legend id, as the developer decided, because those popups have no "not found" state. An unknown match id shows the match screen's existing "Match not found."
- **Notification taps:** they go through the same parser (`urja://match/{matchId}`). The old match-only `getPendingNotificationRoute()` is removed, and the backend payload is unchanged.

## Files changed

### Shared
- `shared/src/commonMain/kotlin/com/khetantechnologies/urja/navigation/UrjaDeepLink.kt` (new):
  - `parse`, `format`, and `forNotificationMatch` (which builds the link for a notification's match).
  - **Rules:** ids must match `[A-Za-z0-9_-]{1,64}`. The scheme and path words are matched case-insensitively, while ids keep their case. One trailing `/` is allowed, and `?query` / `#fragment` are ignored.
  - `format` returns `null` for unlinkable routes and for invalid ids.
- `.../navigation/DeepLinkInbox.kt` (new) — a conflated `Channel` that the platform hosts call `offer(uri)` on and `App` collects from. Swift reaches it as `DeepLinkInbox.shared`.
- `.../state/UrjaAppStore.kt`:
  - **New:** `openDeepLink(uri)`, and a private `knownOrHome(route)` that sends unknown venue, sport and legend ids to Home.
  - **Changed:** `openWhenSignedIn` and the held-route path in `completeSignIn` now go through `knownOrHome`.
  - **Changed:** `signOut()` clears `pendingRoute`.
- `.../App.kt` — collects `DeepLinkInbox.links` into `store.openDeepLink`. This replaces the `ON_RESUME` check and the launch-time `getPendingNotificationRoute()` call.
- `.../notifications/DeviceNotifications.kt`, `.android.kt`, `.ios.kt` — removed `expect`/`actual` `getPendingNotificationRoute()`, Android's `pendingMatchId` and the iOS `UserDefaults` key. Their replacement is the inbox.

### Android
- `androidApp/src/main/AndroidManifest.xml` — adds a `VIEW` + `DEFAULT` + `BROWSABLE` filter for `scheme="urja"`. Also adds `launchMode="singleTask"`, so links reach the running activity through `onNewIntent` instead of stacking a second copy.
- `androidApp/.../MainActivity.kt` — `handleLinkIntent()` runs from `onCreate` (fresh launch only, not on a restore) and from `onNewIntent`. It forwards an `urja://` `intent.data`, or a notification's `matchId` extra, to the inbox.

### iOS
- `iosApp/iosApp/Info.plist` — a second `CFBundleURLTypes` entry for `urja`, next to Google's scheme.
- `iosApp/iosApp/ContentView.swift` — `.onOpenURL` sends `urja://` URLs to `DeepLinkInbox`. Every other URL still goes to `GIDSignIn.sharedInstance.handle(url)`.
- `iosApp/iosApp/iOSApp.swift`:
  - `import Shared`.
  - A notification tap offers `urja://match/{matchId}` instead of writing to `UserDefaults`.
  - `application(_:open:)` routes the same way as `onOpenURL`.

### Docs and tests
- `README.md` — a new "Deep Links" section: the URI table, the rules, the signed-out and back behaviour, and the `adb` / `xcrun simctl` commands.
- `shared/src/commonTest/kotlin/com/khetantechnologies/urja/DeepLinkTest.kt` (new, 13 tests):
  - every table row both ways, and `parse(format(r)) == r` for every linkable route
  - unlinkable routes give `null`
  - case, trailing slash, query and the 64-character id limit
  - 19 invalid inputs: unknown path, bad id, extra segment, other scheme, empty
  - the notification link
  - store behaviour: a link stacks on the current tab; a bad link opens Home; unknown popup ids open Home while an unknown match shows not-found; known popup ids open; a signed-out link opens after sign-in; an unknown popup held until sign-in opens Home; sign-out drops a held link

## How to test

1. `./gradlew :shared:testAndroidHostTest` should pass 37 tests with 0 failures (13 new in `DeepLinkTest`).
2. `./gradlew :androidApp:assembleDebug` should build.
3. **Android, signed in.** For each URI in the README table, using demo ids such as `m_cric_live`, `m_bball_up`, `v_akhada`, `sport_kushti` and `leg_dhyanchand`:
   - **Cold:**
     ```
     adb shell am force-stop com.khetantechnologies.urja
     adb shell am start -a android.intent.action.VIEW -d "urja://match/m_cric_live"
     ```
     The screen should open, and back should go to Home.
   - **Warm:** open the Schedule tab, press Home, then run the same `am start`. The screen should open on top, and back should return to Schedule.
4. **Android, bad links** (app open):
   - `urja://match/m1/predict/extra` → Home.
   - `urja://venue/no_such_venue` → Home.
   - `urja://match/no_such_match` → "Match not found."
5. **Android, notification path:**
   ```
   adb shell am start -n com.khetantechnologies.urja/.MainActivity -f 0x24000000 --es notification_match_id m_bball_up
   ```
   The basketball match should open.
6. **iOS (needs a Mac):**
   - `xcrun simctl openurl booted "urja://match/m_cric_live"`, cold and warm.
   - Sign out and sign back in with Google to confirm the redirect still works.

Verified here:
- Steps 1–5 on a Samsung phone. In step 3, all 12 URIs gave the expected screens cold, cold + back, warm, and warm + back (48 screenshots).
- Step 4: all three results were as expected.
- Step 5: the match opened, and `am` reported the intent "delivered to currently running top-most instance", so `singleTask` reused the activity.
- No URJA crash appeared in logcat during the runs.
- **Step 6 was not run.** There's no Mac, and the Swift changes haven't been compiled locally.

## Acceptance criteria

- **Partly met:** every URI in the table opens its screen cold and from the background. **Verified on Android.** **iOS is untested:** the code is in place, but it hasn't been compiled or run here. CI's iOS job is the first compile check.
- **Met:** signed out, the link opens right after sign-in completes. This is covered by unit tests (`aLinkOpenedWhileSignedOutOpensRightAfterSignIn`) but was not run on a device, because Google sign-in wasn't used on the phone.
- **Met:** back from a linked screen returns to Home after a cold start, or to where the user was (Schedule) when the app was open. Checked on Android for all 12 URIs.
- **Met:** an unknown path, a bad id, an extra segment or another scheme opens Home without crashing. This is unit-tested, and the extra-segment case was checked on the phone. Unknown popup ids also open Home, as the developer decided.
- **Not verified:** Google sign-in redirects on iOS still work. Non-`urja` URLs still reach `GIDSignIn` (`ContentView.swift`, `iOSApp.swift`), but nothing was run on iOS.
- **Met:** `parse(format(route)) == route` for every linkable route, and the tests cover each invalid case.
- **To do in the PR:** the manual check commands (`adb shell am start -a android.intent.action.VIEW -d "urja://match/<id>"` and `xcrun simctl openurl booted "urja://match/<id>"`) are in the README and must be listed in the PR description.
- **Partly met:** CI is pending until the PR opens. Android is checked, and **iOS is untested.**

## Deviations / decisions

- **Unknown venue, sport or legend ids open Home** instead of a "not found" state, because those popups have none (decided by the developer on 6 Dec 2026). Unknown match ids keep the existing "Match not found." screens, as the ticket says.
- **Notification payloads are unchanged.** The app turns `data.matchId` into `urja://match/{id}` and parses it, so notification taps share the parser without a backend change. An invalid `matchId` now opens Home, where before it would have shown a not-found match.
- **The parser is lenient in a few ways the ticket doesn't specify:** scheme and path words ignore case, there can be one trailing `/`, and `?query` / `#fragment` are ignored. QR scanners and share targets often add these. A double trailing slash still counts as an extra segment.
- **`MainActivity` is now `singleTask`.** With the default launch mode, a `VIEW` intent from another app would create a second copy on top of the running one instead of calling `onNewIntent`.
- **On Android, links are read only on a fresh `onCreate`** (`savedInstanceState == null`), so relaunching after process death doesn't replay an old link.
- **Sign-out clears a held link.** This is the follow-up from the #115 review, done here because #80 is the first feature that holds links routinely.

## Open questions / follow-ups

- **iOS:** compile and run on a Mac: simulator `openurl` cold and warm, a notification tap, and a Google sign-in round trip. One Swift reference, `UrjaDeepLink.shared.SCHEME` (Kotlin's `const val` as seen from Swift), is unverified until CI's iOS build runs.
- **Backend:** notifications could send an `urja://` `link` field later, for non-match screens. The app would only need to read it in the two notification handlers.
- **Out of scope, unchanged:** verified `https://` App Links / Universal Links, and generating QR codes or share sheets.
- **The phone now has this branch's build installed.**
