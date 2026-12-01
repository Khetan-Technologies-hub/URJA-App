# URJA'27 — App Feature Documentation

**Project:** URJA'27 (KMP Compose — Android & iOS)
**Package:** `com.khetantechnologies.urja`
**Theme:** Warm brick-red / burnt-saffron light-paper ("Paper" skin)
**Festival:** URJA 2027 — 11th Edition, TIET Patiala, Feb 18–22

This document is the single source of truth for what the app does. Update it whenever a feature is added, changed, or removed.

---

## 1. App shell & navigation

- **Five-tab bottom bar:** Home · Schedule · Live · Rewards · Profile (`FestTab`).
- **Typed route stack** (`UrjaRoute`): Intro, Welcome, SignUp, SignIn, Hub, Schedule, Live, Rewards, SportDetail, LegendDetail, MatchDetail, VenueDetail, LiveStream, PredictMatch, VenueCheckIn, Profile.
- **Intro flow** → Welcome → (Sign Up / Sign In / Guest) → Hub.
- **Guest mode:** browse-only; sign-in required to predict, check in, register, redeem.
- **Back handling:** phone back button + on-screen back arrow return to previous screen (centralized in `App.kt`); popups/sheets dismiss first.
- **Detail screens** (Match, Sport, Legend, Venue, LiveStream, PredictMatch, VenueCheckIn, Era) open as overlays with slide/fade animation; mounted holders keep exit animation safe.
- **Bottom-sheet popups** for Sport / Legend / Venue details with drag-to-dismiss (follows finger) and photo.

## 2. Theming

- Light paper substrate: cream page `#F6F2E9`, parchment cards `#E8DEC8`.
- Accent pair from logo: brick-red/bronze ink `#9A3412` (Paper.goldInk) for text-safe primary; burnt saffron `#E08020` (Paper.gold) for hairlines/accent.
- Material3 `lightColorScheme`; `UrjaTheme(era)` tints per active era.
- Four eras (Aadi, Virasat, Udaan, Vijay) each with `EraAccent` (fill/ink/hairline).

## 3. Eras ("Evolution of Indian Sports")

Four chronological chapters taking users from India's sporting past to its future. Design shifts from traditional/earthy (Aadi) to modern/futuristic (Vijay).

- **AADI – The Origin:** earliest sports that began India's sporting culture — wrestling, archery, kalaripayattu, chaturanga (chess). Landing page + sign-up; user's journey starts here.
- **VIRASAT – The Legacy:** traditions passed down — kabaddi, kho-kho, mallakhamb, kushti, hockey's golden era. Traditional sports section, legends wall, URJA's past editions.
- **UDAAN – The Transformation:** traditional fields to international arenas — 1983 World Cup, Bindra's Olympic gold, IPL, Pro Kabaddi. Main hub for schedule, live scores, live streams.
- **VIJAY – The Future:** next-gen champions — Neeraj Chopra, Gukesh, Chess Olympiad wins, Asian Games performance, students competing at URJA. Predictions, points, leaderboards, goodies.

Each has chapter label, title, subtitle, tagline, 8–14 matches. Era is a content filter, not navigation (no "Enter era" button). Eras card on Home shows chapter number, title, summary, match count (no "NOW" placeholder).

## 4. Home (Arena Hub)

- Header: URJA'27 logo, era pill, coin balance, notification bell.
- Hero banner (Opening Ceremony: Torch of Aadi) with "Claim Free Ticket" + "+150 🪙 Check-In".
- Countdown banner (FEST STARTS IN).
- Live ticker (college names / statuses).
- Arena Hub card (image, era badge).
- Evolution of Sports: horizontal era cards (4).
- Live Now section.
- Bottom nav.

## 5. Schedule

- Match list by day/era with status (UPCOMING/LIVE/FINAL) and results.
- Match cards clickable → MatchDetailScreen.
- Venue cards clickable → VenueDetailPopup.
- Registration flow for events (team name, captain contact, members, team-size validation).
- Offline verification modal, ticket stubs.
- Basics covered: sports, events, registrations, schedule, venues, results.

## 6. Live

- Live match feeds, live scores ticking (simulated), crowd cheer (Team A/B), stream viewers.
- **Live match streaming** screen for streamed matches (`isStreamed`), with stream channel + viewer count.
- **Live scoreboard** with real-time score updates (scoreA/scoreB, status, clock/detail).
- Match detail navigation, reminders (star matches), start-upcoming-match demo control.
- Campus hype counter, crowd battle cheer buttons (Team A/B).

## 7. Rewards

- Points balance (sum of ledger), total earned, rank tier (Pack Hunter → Alpha Wolf).
- Prediction quick-jump, venue check-in quick-jump, points, goodies.
- Goodies catalog with stock; redeem for points → voucher with code + pickup desk.
- Leaderboard (individual + college standings).
- Campus hype counter, interactive bonuses (archery, quiz, daily drop).
- Ways to earn list.

## 8. Profile

- User profile (name, email, college, roll number, sports of interest, pass code).
- Sign in / sign up / sign out, guest mode.
- Notification prefs (match starting, results, streams, points).
- Reduced motion toggle.
- Replay intro.

## 9. Match detail

- Match info, teams, score, venue, time.
- Prediction entry (winner + bonus questions: winning margin, top performer).
- Lock state when match starts; auto-grade on final.
- Venue check-in entry from match.

## 10. Predictions

- Before a match starts, users predict the outcome — mainly the winner, plus optional questions (top scorer, winning margin).
- Predictions lock once the match begins.
- On final result, everyone who predicted correctly gets points automatically, more points for harder questions.
- Points add to personal points table along with attendance points; redeemable for goodies.
- Gives people a reason to follow matches even when their own college isn't playing.
- Points: winner 100, margin 150, top performer 200, perfect sweep +100.
- Auto-grading on match final; grading breakdown.
- Per-match prediction history.

## 11. Venue check-in

- GPS geofence (≤150m) + live stadium photo.
- Verified / pending / declined statuses.
- +150 pts on verified; max 5/day.
- Venue info (name, zone, coordinates, sports hosted, capacity, demo distance).

## 12. Sport / Legend / Venue detail popups

- Bottom-sheet popup with animation, drag-to-dismiss following finger, back button dismiss.
- Sport: photo + name, traditional title, period, origin region, summary, history, how played, URJA format/rules.
- Legend: photo + name, sport, era years, headline, story, key stats, quote.
- Venue: photo + name, campus zone, coordinates, sports hosted, capacity.

## 13. Era detail screen

- Chapter header, heritage sports cards (clickable → SportDetailPopup), legends (clickable → LegendDetailPopup), venues (clickable → VenueDetailPopup).
- Predictions / check-in shortcuts.
- Back button + top back arrow return to previous screen.

## 14. Points & ledger

- Balance = sum of all ledger deltas (invariant).
- Transactions: prediction, attendance, bonus, redemption with timestamps.
- Next reward tier targets (250/500/800/1200/1500).

## 15. Data / catalog

- Heritage sports (Aadi + Virasat), legends, past editions, Udaan milestones, future champions, sport events, venues, matches, goodies, seed leaderboard.
- Demo repository (in-memory) for Android & iOS.

## 16. Campus navigation & maps

- **Campus map / navigation** for visitors (students from other colleges) to find venues, desks, plazas.
- Arena map route from notifications ("Tap for Arena Map route").
- Venue info: campus zone, coordinates label, sports hosted, capacity, demo distance.
- Jump-to-venue shortcuts (Udaan sub-tab).

## 17. Geolocation & attendance

- **Venue check-in geofence** (≤150m GPS radius) with demo distance meters.
- Live stadium photo proof submission.
- Verified / pending / declined check-in statuses.
- Daily check-in cap (5/day), max distance threshold.
- Coordinates label per venue for navigation.

## 18. Multi-college & leaderboard

- College standings aggregated from individual leaderboard entries.
- User's college highlighted; participants count per college.
- Seed leaderboard with multiple colleges (TIET, etc.).
- Rank ladder (Pack Hunter → Alpha Wolf) with points targets.

## 19. Modals, notifications & engagement

- **FestModalSheet**: offline verification, notifications feed, ticket stubs.
- Notification prefs (match starting, results posted, live streams, points awarded).
- Notification items with tones (dark/success/gold) and time labels.
- Ticket stubs (active/verified) with match + era.
- Digital passport stamps per era (verified/locked hints).
- Interactive engagement: match reminders (star), live crowd cheer battle, mini-game bonuses (archery bullseye, quiz, daily energy drop), campus hype tap.
- Celebration tick / confetti triggers.
- Campus hype counter.
- Global search toggle.

## 20. Platform

- KMP: shared module (commonMain) + androidMain + iosMain.
- iOS clock fix using `timeIntervalSinceReferenceDate`.
- Build: `:androidApp:assembleDebug`, `:shared:compileKotlinIosSimulatorArm64`, `:shared:testAndroidHostTest`.

---

*Last updated: December 2026.*
