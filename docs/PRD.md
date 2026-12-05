# URJA 2027 — Product Requirements Document

## Product Vision
URJA 2027 is a journey through the evolution of Indian sports, spanning four eras from ancient traditions to modern champions. The app enables users to explore sports, events, and history while participating in the engagement loop of prediction, attendance, and rewards.

## Users
- **Sports enthusiasts** who want to explore India's sporting heritage and follow modern athletes
- **Students and college communities** participating in URJA 2027 fest
- **Organisers** managing events, participants, and points
- **Casual users** discovering the app through the welcome screen and intro

## Scope
### In Scope
- Four chapters (AADI, VIRASAT, UDAAN, VIJAY) representing eras of Indian sports
- Sports catalogue with traditional and modern events
- Event registration and team participation
- Match predictions with automatic grading and points
- Venue check-in with geofence verification
- Personal points ledger with redemption for goodies
- Leaderboards (individual and college-wise)
- Live score updates and match details
- Live streaming of matches
- Notifications for match events

### Out of Scope (for M0-M3 demo-able app)
- Real backend APIs (M4+)
- Real auth with production credentials
- Real venue geofences (M4+)
- Real prediction grading on live data (M4+)
- Real goodie inventory and redemption (M4+)

## Non-Negotiables (Product Owner constraints)
1. **Four-era theme progression** — The app must visually transform through AADI → VIRASAT → UDAAN → VIJAY
2. **Demo data layer** — M0-M3 must be fully functional with demo data and no backend
3. **Sample data marking** — All sample content must be clearly marked as sample in the README
4. **No sample content remaining at release** — E5.1 requires replacing all sample content with real data before store submission
5. **Cross-platform parity** — Features must work on both Android and iOS unless explicitly platform-specific
6. **Accessibility WCAG AA** — All four eras must meet WCAG AA contrast, large font support, and reduced-motion respect
7. **Typed navigation** — Every screen must be addressable by a route object for deep links and notifications

## Acceptance-Level Outcomes (for M0-M3 demo-able app)
- User can navigate from intro → welcome → sign up/sign in → hub chapter tabs
- All four chapters render with correct era-themed colours, typography, and shapes
- Demo data covers sports, events, venues, teams, matches, legends, goodies, and colleges
- Matches progress from upcoming → live → finished on a timer, emitting score updates
- User can make predictions on upcoming matches; predictions lock when match starts
- Correct predictions earn points automatically when result is posted
- Personal points table shows balance with entries from predictions, attendance, bonuses, and redemptions
- Leaderboards show individual and college-wise ranks with user's row pinned
- Venue check-in works with geofence (simulated for demo)
- App builds and runs on both Android and iOS
- All tests pass in CI

## Decisions Already Made
- The opening is a **code-animated** intro, not a video file, so it works with no asset today and looks identical on Android and iOS
- A real trailer can replace it later
- Prediction points join attendance points on the personal points table and can be redeemed for goodies
- Prediction rules: winner question worth least, top performer worth most; all-correct prediction earns a bonus
- Demo account: `demo@urja2027.edu` / `urja2027` or one-tap Demo Pass
- Opening splash fades in on launch and hands over to welcome screen in ~2 seconds