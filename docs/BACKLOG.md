# URJA 2027 App — Ticket structure

How the app is broken into GitHub issues, labelled, and sequenced. This document is the source of truth
for what each ticket means; the GitHub issues are its working copies.

## The app in one paragraph

URJA 2027 follows India's sporting journey through four eras. Each era is a chapter and a section of the
app, and the design shifts from traditional and earthy to modern and futuristic as the user moves
through them in order.

| # | Era | Theme | In the app |
|---|-----|-------|------------|
| 1 | **AADI — The Origin** | Earliest sports: wrestling, archery, kalaripayattu, chaturanga (later chess) | Cinematic intro, landing page, sign up / sign in |
| 2 | **VIRASAT — The Legacy** | Traditions passed down: kabaddi, kho-kho, mallakhamb, kushti, hockey's golden era | Traditional sports section, legends wall, past editions |
| 3 | **UDAAN — The Transformation** | From traditional fields to international arenas: 1983 World Cup, Bindra's gold, IPL, Pro Kabaddi | Main hub: schedule, live scores, live streams |
| 4 | **VIJAY — The Future** | Today's and tomorrow's champions: Neeraj Chopra, Gukesh, Chess Olympiad, the students at URJA | Predictions, points, leaderboards, goodies |

Features across the app:

- Basics: sports, events, registrations, schedule, venues, results
- Live scores and live streaming
- Points for correct match predictions
- Points for watching matches at the venue (verified by photo/location)
- A personal points table, with points redeemable for goodies

Prediction rules:

1. Before a match starts, the user predicts the outcome: mainly the winner, plus optional harder
   questions such as top scorer or winning margin.
2. Predictions lock when the match begins.
3. When the final result is posted, everyone who predicted correctly gets points automatically, with
   more points for harder questions.
4. Prediction points join attendance points on the personal points table and can be redeemed for goodies.

Decisions already made:

- The opening is a **code-animated** intro, not a video file, so it works with no asset today and looks
  identical on Android and iOS. A real trailer can replace it later.

## How we work

- **One ticket = one PR.** If a PR grows past a screen or two, split the ticket.
- **Titles:** `[<Era>] <imperative title>`, e.g. `[UDAAN] Schedule with day tabs and sport filters`.
  Use `[Core]` for cross-era work and `[QA]` for release work.
- **Branches:** `<backlog-id>-<short-name>` from `main`, e.g. `e3.2-schedule`.
- **Merging:** PR into `main` only, with a passing CI check.
- **Definition of done:**
  - Every acceptance criterion in the ticket is met
  - Builds and tests pass in CI
  - Checked on Android and iOS, or the untested platform is named in the PR
  - Sample content is labelled as sample
- **Epics are tracking issues.** Each epic issue holds a checklist of its tickets; each ticket says
  "Part of #\<epic\>" in its first line.
- **Dependencies:** list the blocking issue numbers in the ticket and add the `blocked` label until
  they close.
- **Platforms:** every ticket ends with where it applies: both platforms, Android only, iOS only,
  backend only, or no app code. Backend tickets are tracked here because the app depends on them;
  move them if the backend gets its own repository.

## Labels

GitHub's default labels stay (`bug`, `enhancement`, `documentation`, `good first issue`, `help wanted`,
`accessibility`, …). Add these:

**Type**

| Label | Colour | Use for |
|-------|--------|---------|
| `epic` | `#5319e7` | Tracking issue for a group of tickets |
| `enhancement` | `#a2eeef` | A feature (GitHub default) |
| `task` | `#c2e0c6` | Work with no user-visible behaviour: tooling, refactor |
| `design` | `#ffd4a3` | Visual design, assets, icons |
| `content` | `#fbe3b1` | Copy, sample data, real data |
| `spike` | `#d4c5f9` | Time-boxed research before building |

**Priority**

| Label | Colour | Meaning |
|-------|--------|---------|
| `P0` | `#b60205` | Must be in the app for the fest |
| `P1` | `#d93f0b` | Should be in; cut first if time runs short |
| `P2` | `#fbca04` | Nice to have |
| `P3` | `#c5def5` | Later |

**Era**

| Label | Colour | Chapter |
|-------|--------|---------|
| `era: aadi` | `#a4471f` | The Origin |
| `era: virasat` | `#7b1e2b` | The Legacy |
| `era: udaan` | `#0f4c81` | The Transformation |
| `era: vijay` | `#ff8a1f` | The Future |
| `era: cross-era` | `#9e9e9e` | Shared: intro, navigation, design system |

**Area**

`area: design-system` · `area: navigation` · `area: data` · `area: auth` · `area: registrations` ·
`area: schedule` · `area: live` · `area: predictions` · `area: points` · `area: check-in` ·
`area: backend` · `area: infra` · `area: release`

**Platform** (only when a ticket is not both)

`platform: android` (`#3ddc84`) · `platform: ios` (`#e8e8e8`)

**Blockers**

| Label | Colour | Meaning |
|-------|--------|---------|
| `needs backend` | `#c94f4f` | Can't be finished until the API exists; build the UI against demo data first |
| `needs design` | `#c94f4f` | Waiting on a design decision or asset |
| `needs content` | `#c94f4f` | Waiting on real data from the organisers |
| `blocked` | `#000000` | Blocked by another issue |

Useful filters:

- What can I pick up now? `is:open no:label:blocked no:label:"needs backend" milestone:"M1 — The Opening"`
- Everything left in a chapter: `is:open label:"era: udaan"`
- My platform: `is:open label:"platform: ios"`

## Milestones

Targets are suggestions until the fest dates are confirmed.

| Milestone | Contains | Suggested target |
|-----------|----------|------------------|
| **M0 — Foundations** | Everything the app needs before a screen can be built | End of Dec 2026 |
| **M1 — The Opening** | Intro, welcome, sign up / sign in | End of Dec 2026 |
| **M2 — The Journey** | VIRASAT and UDAAN chapters on demo data | End of Jan 2027 |
| **M3 — Engagement** | The prediction and points loop on demo data | End of Jan 2027 |
| **M4 — Live & backend** | Real auth, live scores, streaming, check-in, all APIs | Feb 2027 |
| **M5 — Release** | Real content, QA, store submission | Two weeks before the fest |

M0 to M3 together make a complete, demo-able app with no backend. M4 swaps the demo data for real
services without changing the screens.

## Epics and tickets

Each ticket lists its labels, milestone and dependencies, then a summary and acceptance criteria.
Backlog IDs (E1.4 …) are for this document; add the issue number next to the ID once the ticket is open.

### Epic 0 — Foundations `[Core]`

> Repo, CI, design system, navigation and demo data. Everything else depends on this.

| ID | Ticket | Priority | Depends on |
|----|--------|----------|------------|
| E0.1 | [Core] Commit the scaffold and set up the repo | P0 | — |
| E0.2 | [Core] CI: build Android and run tests on every PR | P0 | E0.1 |
| E0.3 | [Core] Era design system and UrjaTheme | P0 | E0.1 |
| E0.4 | [Core] Shared component library | P0 | E0.3 |
| E0.5 | [Core] Navigation with back handling | P0 | E0.1 |
| E0.6 | [Core] Demo data layer with simulated live matches | P0 | E0.1 |
| E0.7 | [Core] App shell: root flow and chapter tabs | P0 | E0.3, E0.5, E0.6 |
| E0.8 | [Core] Platform chrome: edge-to-edge and safe areas | P1 | E0.7 |
| E0.9 | [Core] App icon, splash and sport pictograms | P1 | — |
| E0.10 | [Core] Contributor guide in the README | P2 | E0.6 |

#### E0.1 — [Core] Commit the scaffold and set up the repo
`task` `area: infra` `P0` · M0 · Depends on: — · Both platforms

Commit the Kotlin Multiplatform scaffold so there is a restore point, and add the workflow files.

- [ ] Scaffold is committed on `main` and builds from a clean checkout
- [ ] Issue templates, PR template and `docs/BACKLOG.md` are on `main`
- [ ] Labels and milestones from this document exist on GitHub
- [ ] Merging into `main` requires a PR

#### E0.2 — [Core] CI: build Android and run tests on every PR
`task` `area: infra` `P0` · M0 · Depends on: E0.1 · Both platforms

A GitHub Actions workflow that builds the Android debug APK and runs the shared unit tests.

- [ ] Runs on every PR and on pushes to `main`
- [ ] Fails when compilation or any test fails
- [ ] Uploads the debug APK as an artifact
- [ ] Is a required check before merging

#### E0.3 — [Core] Era design system and UrjaTheme
`design` `area: design-system` `era: cross-era` `P0` · M0 · Depends on: E0.1 · Both platforms

Design tokens for the four eras and one `UrjaTheme` that applies them: AADI earthy, VIRASAT heritage,
UDAAN stadium and broadcast, VIJAY dark and futuristic. Fonts are bundled with their licences.

- [ ] Colours, typography and shapes for all four eras live in one place
- [ ] `UrjaTheme(era)` switches colour scheme, typography and shapes
- [ ] Switching era is animated, with no flash of unstyled content
- [ ] Text meets WCAG AA contrast in every era
- [ ] Every bundled font has its licence file in the repo

#### E0.4 — [Core] Shared component library
`design` `area: design-system` `era: cross-era` `P0` · M0 · Depends on: E0.3 · Both platforms

The building blocks every chapter uses, so screens stay consistent.

- [ ] Buttons, cards, chips, section headers, dividers
- [ ] Status badges for upcoming, live and finished matches
- [ ] Score bug showing both teams, scores and clock
- [ ] Empty, error and loading states
- [ ] Each component adapts to the active era and has a preview in all four

#### E0.5 — [Core] Navigation with back handling
`task` `area: navigation` `era: cross-era` `P0` · M0 · Depends on: E0.1 · Both platforms

A typed route stack. Every screen is addressable by a route object (match ID, venue ID, …) so deep
links and notifications can open it later.

- [ ] Push, pop and replace work, with enter and exit transitions
- [ ] Android back button and back gesture pop one screen, or leave the app at the root
- [ ] Any screen can be opened from its route without first visiting its parent
- [ ] Tab selection and scroll position survive opening a detail screen and coming back

#### E0.6 — [Core] Demo data layer with simulated live matches
`task` `area: data` `era: cross-era` `P0` · M0 · Depends on: E0.1 · Both platforms

Repository interfaces for catalog, matches, predictions, points and auth, plus an in-memory demo
implementation. Matches progress from upcoming to live to finished on a timer, so the app can be built
and demoed before any backend exists.

- [ ] One interface per domain area, with no UI code depending on the demo implementation
- [ ] Demo data covers sports, events, venues, teams, matches, legends, goodies and colleges
- [ ] A simulation moves matches through upcoming → live → finished and emits score updates
- [ ] Sample data is marked as sample in the README

#### E0.7 — [Core] App shell: root flow and chapter tabs
`enhancement` `area: navigation` `era: cross-era` `P0` · M0 · Depends on: E0.3, E0.5, E0.6 · Both platforms

The root flow (intro → welcome → sign up / sign in → hub) and the hub with bottom navigation across the
four chapters. Auth can be stubbed here.

- [ ] Cold start reaches the hub through intro and auth
- [ ] Four chapter tabs switch content and theme, in the order AADI, VIRASAT, UDAAN, VIJAY
- [ ] Each chapter shows a styled placeholder ready for its tickets

#### E0.8 — [Core] Platform chrome: edge-to-edge and safe areas
`task` `platform: android` `platform: ios` `P1` · M0 · Depends on: E0.7 · Both platforms

- [ ] Content is not hidden behind the status bar or navigation bar on either platform
- [ ] System bar icons are readable on every era, including the dark VIJAY theme
- [ ] Correct with both gesture and three-button navigation on Android
- [ ] Correct on notched iPhones in both orientations

#### E0.9 — [Core] App icon, splash and sport pictograms
`design` `P1` · M0 · Depends on: — · Both platforms

- [ ] App icon installed on Android (adaptive) and iOS
- [ ] Launcher name is "URJA 2027"
- [ ] A pictogram exists for every sport in the catalogue, in one consistent style
- [ ] Source files for all assets are in the repo

#### E0.10 — [Core] Contributor guide in the README
`documentation` `P2` · M0 · Depends on: E0.6 · No app code

- [ ] How to build and run on Android and iOS
- [ ] Where to add a screen, a route and a piece of data
- [ ] How the demo data layer works and how to swap in a real API

### Epic 1 — The Opening `[Core]` `[AADI]`

> Where the user's journey starts: the cinematic intro, the landing page, and sign up / sign in.

| ID | Ticket | Priority | Depends on |
|----|--------|----------|------------|
| E1.1 | [Core] Cinematic intro | P0 | E0.3 |
| E1.2 | [Core] Intro controls: skip, replay, reduced motion | P1 | E1.1 |
| E1.3 | [AADI] Welcome screen | P0 | E0.7 |
| E1.4 | [AADI] Sign up | P0 | E1.3, E0.6 |
| E1.5 | [AADI] Sign in | P0 | E1.3 |
| E1.6 | [Core] Session management | P0 | E1.4, E1.5 |
| E1.7 | [Core] Profile | P2 | E1.6, E4.4 |
| E1.8 | [Core] Backend: auth API and client integration | P0 | E1.4, E1.5 |

#### E1.1 — [Core] Cinematic intro
`enhancement` `era: cross-era` `P0` · M1 · Depends on: E0.3 · Both platforms

A movie-trailer opening, animated in code: a black frame, letterbox bars, quick cuts through AADI,
VIRASAT, UDAAN and VIJAY, each with its colour wash and an animated pictogram, ending on the URJA 2027
title reveal. It then hands over to the welcome screen.

- [ ] Runs 8 to 10 seconds and plays the four eras in order
- [ ] Ends on the URJA 2027 title and "The Evolution of Indian Sports"
- [ ] Hands over to the welcome screen with a smooth transition
- [ ] Holds a smooth frame rate on a mid-range phone
- [ ] Needs no video or image asset

#### E1.2 — [Core] Intro controls: skip, replay, reduced motion
`enhancement` `era: cross-era` `P1` · M1 · Depends on: E1.1 · Both platforms

- [ ] A Skip button appears after the first second and ends the intro
- [ ] Rotating the phone or briefly backgrounding the app does not restart the intro
- [ ] The intro can be replayed from the profile
- [ ] With reduced motion enabled, a short fade replaces the animation

#### E1.3 — [AADI] Welcome screen
`enhancement` `era: aadi` `P0` · M1 · Depends on: E0.7 · Both platforms

The landing page before sign up / sign in, in the earthy AADI style: wordmark, tagline, a teaser of the
four chapters, and the entry points.

- [ ] Sign up and sign in buttons open their screens
- [ ] "Explore as guest" opens the hub with personal features locked
- [ ] The four chapters are introduced in order
- [ ] Verified at 360 × 640 dp and on a tablet

#### E1.4 — [AADI] Sign up
`enhancement` `area: auth` `era: aadi` `P0` · M1 · Depends on: E1.3, E0.6 · Both platforms

Fields: name, email, password with a strength hint, college from a list, and sports of interest.

- [ ] Every field shows an inline message when invalid
- [ ] An email that is already registered is handled with a clear message
- [ ] Submitting creates a session and opens the hub
- [ ] The keyboard never covers the field being edited
- [ ] Works against the demo repository now and a real auth API later

#### E1.5 — [AADI] Sign in
`enhancement` `area: auth` `era: aadi` `P0` · M1 · Depends on: E1.3 · Both platforms

- [ ] Email and password sign in, with show / hide password
- [ ] Wrong credentials show an error and keep the form filled
- [ ] A demo account signs in with one tap, for pitch demos
- [ ] A "Forgot password" entry point exists and links to the website

#### E1.6 — [Core] Session management
`enhancement` `area: auth` `P0` · M1 · Depends on: E1.4, E1.5 · Both platforms

- [ ] Reopening the app keeps the user signed in
- [ ] Sign out returns to the welcome screen
- [ ] A guest who signs in lands back where they were
- [ ] A guest who tries to predict or redeem is asked to sign in first

#### E1.7 — [Core] Profile
`enhancement` `P2` · M1 · Depends on: E1.6, E4.4 · Both platforms

- [ ] Shows avatar, name and college
- [ ] Shows points balance, prediction history and redemption history
- [ ] Settings: replay intro, notification preferences
- [ ] Sign out

#### E1.8 — [Core] Backend: auth API and client integration
`enhancement` `area: backend` `needs backend` `P0` · M4 · Depends on: E1.4, E1.5 · Both platforms

- [ ] Register, log in and token refresh endpoints
- [ ] The app uses them in place of the demo auth, with no screen changes
- [ ] Passwords are never stored on the device; tokens live in secure storage

### Epic 2 — VIRASAT and registrations `[VIRASAT]`

> The traditions passed down: the traditional sports section, the legends wall, past editions, and the
> event catalogue and registrations.

| ID | Ticket | Priority | Depends on |
|----|--------|----------|------------|
| E2.1 | [VIRASAT] Traditional sports section | P0 | E0.4, E0.6 |
| E2.2 | [VIRASAT] Legends wall | P0 | E0.4 |
| E2.3 | [VIRASAT] Past editions | P1 | E0.4 |
| E2.4 | [Core] Sports and events catalogue | P0 | E0.6 |
| E2.5 | [Core] Event registration | P0 | E2.4, E1.8 |
| E2.6 | [Core] Backend: registrations | P0 | E2.5 |

#### E2.1 — [VIRASAT] Traditional sports section
`enhancement` `era: virasat` `P0` · M2 · Depends on: E0.4, E0.6 · Both platforms

The list of traditional sports (kabaddi, kho-kho, mallakhamb, kushti, hockey) in the heritage style,
each opening a page with its history, how it is played, the URJA format and rules, and its fixtures.

- [ ] Every traditional sport in the catalogue has a detail page
- [ ] Each page covers history, how it is played, URJA rules and fixtures
- [ ] A fixture opens the match detail screen
- [ ] Hockey's golden era is told as part of hockey's page

#### E2.2 — [VIRASAT] Legends wall
`enhancement` `era: virasat` `needs content` `P0` · M2 · Depends on: E0.4 · Both platforms

- [ ] At least eight legends, focused on the traditional sports, shown on one scrollable wall
- [ ] Each opens a profile with a headline, a story and key stats
- [ ] Pictures load with a placeholder, and every picture has a text description
- [ ] Names, facts and spellings are checked by a second person before release

#### E2.3 — [VIRASAT] Past editions
`enhancement` `era: virasat` `needs content` `P1` · M2 · Depends on: E0.4 · Both platforms

URJA's earlier editions: year, tagline, champions, highlights and a gallery.

- [ ] Each past edition shows year, tagline, champions and highlights
- [ ] A missing edition shows a clear empty state rather than wrong information

#### E2.4 — [Core] Sports and events catalogue
`enhancement` `era: cross-era` `P0` · M2 · Depends on: E0.6 · Both platforms

Every sport and event at URJA with its category (traditional or modern), rules, team size, entry
limits, venue and fixtures.

- [ ] All events are listed and filterable by category
- [ ] Each event links to its fixtures and to registration

#### E2.5 — [Core] Event registration
`enhancement` `area: registrations` `needs backend` `P0` · M4 · Depends on: E2.4, E1.8 · Both platforms

Register a team for an event: choose the event, add team members and the captain's contact, then track
the status.

- [ ] Team size is checked against the event's rules before submitting
- [ ] Status is shown as pending, approved or rejected
- [ ] Entries can be edited until the registration deadline and are locked after it

#### E2.6 — [Core] Backend: registrations
`enhancement` `area: backend` `needs backend` `P0` · M4 · Depends on: E2.5 · Backend only

- [ ] Registration endpoints with validation on the server
- [ ] An approval view for the organisers

### Epic 3 — UDAAN: schedule, scores and streams `[UDAAN]`

> The main hub. From traditional fields to international arenas.

| ID | Ticket | Priority | Depends on |
|----|--------|----------|------------|
| E3.1 | [UDAAN] Hub home with live strip | P0 | E0.6, E0.7 |
| E3.2 | [UDAAN] Schedule with day tabs and sport filters | P0 | E3.1 |
| E3.3 | [UDAAN] Match detail | P0 | E3.2 |
| E3.4 | [UDAAN] Live score updates | P0 | E3.3 |
| E3.5 | [UDAAN] Results | P1 | E3.2 |
| E3.6 | [UDAAN] Venues | P1 | E0.6 |
| E3.7 | [UDAAN] Live streaming | P1 | E3.3 |
| E3.8 | [UDAAN] Notifications | P2 | E3.4 |
| E3.9 | [UDAAN] Backend: schedule and live feed (tracking issue #46) | P0 | E3.4 |
| E3.9a | [UDAAN] Add authoritative fixtures and results with Firebase Functions (#52) | P0 | — |

#### E3.1 — [UDAAN] Hub home with live strip
`enhancement` `era: udaan` `area: live` `P0` · M2 · Depends on: E0.6, E0.7 · Both platforms

The hub in stadium and broadcast style: a "live now" strip with current scores, what's next today, and
shortcuts to schedule, results and venues.

- [ ] Live matches appear in the strip with their current score
- [ ] "Next up" lists today's upcoming matches in time order
- [ ] Shortcuts open schedule, results and venues
- [ ] A tap on any match opens its detail

#### E3.2 — [UDAAN] Schedule with day tabs and sport filters
`enhancement` `era: udaan` `area: schedule` `P0` · M2 · Depends on: E3.1 · Both platforms

- [ ] One tab per fest day
- [ ] Filter chips per sport, and a search by team name
- [ ] Each match card shows teams, sport, stage, venue, start time and status
- [ ] Times are shown in the local time zone, with a countdown for the next matches

#### E3.3 — [UDAAN] Match detail
`enhancement` `era: udaan` `area: schedule` `P0` · M2 · Depends on: E3.2 · Both platforms

Teams, score bug, stage, venue, start time and status, with the action that fits the state: Predict
before the match, Watch while it is live, and the result once it is over.

- [ ] Shows the right action for upcoming, live and finished matches
- [ ] Score visible for live and finished matches
- [ ] Opens directly from its route (match ID), without visiting the schedule first

#### E3.4 — [UDAAN] Live score updates
`enhancement` `era: udaan` `area: live` `needs backend` `P0` · M4 · Depends on: E3.3 · Both platforms

Real-time score updates over a live connection, with a fallback when the connection drops.

- [ ] Scores update within seconds of a change
- [ ] A score change is animated, and the live badge pulses
- [ ] A dropped connection shows "last updated" time instead of a stale silent score
- [ ] Leaving the screen closes the connection

#### E3.5 — [UDAAN] Results
`enhancement` `era: udaan` `area: schedule` `P1` · M2 · Depends on: E3.2 · Both platforms

- [ ] Finished matches are filterable by day and sport
- [ ] The winner is highlighted on every result

#### E3.6 — [UDAAN] Venues
`enhancement` `era: udaan` `P1` · M2 · Depends on: E0.6 · Both platforms

- [ ] Venue list and detail: name, location, sports hosted
- [ ] A map button opens the venue in the device's maps app
- [ ] Each venue lists its matches today

#### E3.7 — [UDAAN] Live streaming
`enhancement` `era: udaan` `area: live` `needs backend` `P1` · M4 · Depends on: E3.3 · Both platforms

- [ ] A live stream plays inside the app on Android and iOS
- [ ] The player survives rotation and brief interruptions
- [ ] A schedule shows which matches will be streamed
- [ ] If the in-app player fails, a button opens the stream externally

#### E3.8 — [UDAAN] Notifications
`enhancement` `era: udaan` `P2` · M5 · Depends on: E3.4 · Both platforms

- [ ] Push for: a match is about to start, a result is in, a stream is live, points were awarded
- [ ] Tapping a notification opens the matching screen
- [ ] Each kind can be turned off in settings

#### E3.9 — [UDAAN] Backend: schedule and live feed (tracking issue #46)
`epic` `area: backend` `P0` · M4 · Depends on: E3.4 · Backend only

- [ ] E3.9a (#52): authoritative fixtures and results APIs
- [ ] Follow-up: live score feed and organizer score-entry UI

#### E3.9a — [UDAAN] Add authoritative fixtures and results with Firebase Functions
`enhancement` `area: backend` `P0` · M4 · Depends on: — · Backend only

- [ ] Firebase Functions return Firestore-backed fixtures and published results.
- [ ] Only an authenticated organizer can publish valid match-state changes and final results.
- [ ] Clients cannot directly write authoritative match/result documents.
- [ ] Emulator tests cover authentication, validation and state transitions.

### Epic 4 — VIJAY: predictions, points and goodies `[VIJAY]`

> The engagement loop: predict, watch, earn, redeem.

| ID | Ticket | Priority | Depends on |
|----|--------|----------|------------|
| E4.1 | [VIJAY] Make a prediction | P0 | E3.3 |
| E4.2 | [VIJAY] Prediction locking and history | P0 | E4.1 |
| E4.3 | [VIJAY] Automatic grading and points | P0 | E4.2 |
| E4.4 | [VIJAY] Personal points table | P0 | E4.3 |
| E4.5 | [VIJAY] Leaderboard | P0 | E4.4 |
| E4.6 | [VIJAY] Goodies and redemption | P0 | E4.4 |
| E4.7 | [VIJAY] Venue check-in | P1 | E3.4 |
| E4.8 | [VIJAY] Backend: attendance verification | P1 | E4.7 |
| E4.9 | [VIJAY] Backend: predictions, points and goodies (tracking issue #47) | P0 | E4.3, E3.9a |
| E4.9a | [VIJAY] Save and lock predictions on the server (#53) | P0 | E3.9a |
| E4.9b | [VIJAY] Grade results and serve points and leaderboards (#54) | P0 | E4.9a |
| E4.9c | [VIJAY] Add server-backed goodies and redemption (#55) | P0 | E4.9b |

#### E4.1 — [VIJAY] Make a prediction
`enhancement` `era: vijay` `area: predictions` `P0` · M3 · Depends on: E3.3 · Both platforms

A list of matches open for prediction and a prediction sheet: pick the winner (required), then optional
harder questions such as winning margin and top performer. The points for each question are shown.

- [ ] Only upcoming matches are offered
- [ ] Winner is required; the other questions are optional
- [ ] Each question shows how many points it is worth, and harder questions are worth more
- [ ] A guest is asked to sign in before predicting
- [ ] The saved prediction is confirmed on screen

#### E4.2 — [VIJAY] Prediction locking and history
`enhancement` `era: vijay` `area: predictions` `P0` · M3 · Depends on: E4.1 · Both platforms

- [ ] A prediction can be changed until the match starts and not after
- [ ] The lock is enforced on the server as well as in the app
- [ ] A locked prediction is shown as locked, with the time it locked
- [ ] "My predictions" lists every prediction with its outcome once graded

#### E4.3 — [VIJAY] Automatic grading and points
`enhancement` `era: vijay` `area: predictions` `P0` · M3 · Depends on: E4.2 · Both platforms

When the final result is posted, correct predictions earn points with no action from the user.

- [ ] The winner question is worth the least and top performer the most
- [ ] An all-correct prediction earns a bonus
- [ ] Grading runs for everyone who predicted as soon as the result is posted
- [ ] The point values are defined in one place, and the grading logic has unit tests

#### E4.4 — [VIJAY] Personal points table
`enhancement` `era: vijay` `area: points` `P0` · M3 · Depends on: E4.3 · Both platforms

- [ ] Shows the current balance
- [ ] Lists every entry with its source (prediction, attendance, bonus, redemption) and time
- [ ] The balance always equals the sum of the entries
- [ ] Shows progress towards the next reward tier

#### E4.5 — [VIJAY] Leaderboard
`enhancement` `era: vijay` `area: points` `P0` · M3 · Depends on: E4.4 · Both platforms

- [ ] An individual leaderboard and a college-wise leaderboard
- [ ] The user's own row is pinned and visible from any scroll position
- [ ] The top three are highlighted
- [ ] Ranks update as points change

#### E4.6 — [VIJAY] Goodies and redemption
`enhancement` `era: vijay` `area: points` `P0` · M3 · Depends on: E4.4 · Both platforms

- [ ] A catalogue shows each goodie, its cost in points and whether it is in stock
- [ ] Redeeming deducts the points and shows a unique code or QR to show at the desk
- [ ] Redeeming is refused when the balance is too low, with a clear message
- [ ] A history lists past redemptions and their codes
- [ ] Stock decreases when an item is redeemed

#### E4.7 — [VIJAY] Venue check-in
`enhancement` `era: vijay` `area: check-in` `needs backend` `P1` · M4 · Depends on: E3.4 · Both platforms

"I'm at the match": during a live match, the user captures a photo and shares their location.

- [ ] Check-in is offered only for matches that are live
- [ ] The photo can be taken in the app or chosen from the gallery
- [ ] Location is requested with a plain explanation of why it is needed
- [ ] The check-in shows as pending, then verified with the points added, or declined with a reason

#### E4.8 — [VIJAY] Backend: attendance verification
`enhancement` `area: backend` `area: check-in` `needs backend` `P1` · M4 · Depends on: E4.7 · Backend only

- [ ] Venues have geofences, and a location outside them is rejected
- [ ] Photos go to a review queue for the organisers
- [ ] One check-in per user per match
- [ ] Abuse limits: a maximum number of check-ins per day

#### E4.9 — [VIJAY] Backend: predictions, points and goodies (tracking issue #47)
`epic` `area: backend` `P0` · M4 · Depends on: E4.3, E3.9a · Backend and shared app clients

- [ ] E4.9a (#53): server-side prediction submission and locking
- [ ] E4.9b (#54): automatic grading, points ledger and leaderboards
- [ ] E4.9c (#55): server-backed goodies and redemption

#### E4.9a — [VIJAY] Save and lock predictions on the server
`enhancement` `area: backend` `area: predictions` `P0` · M4 · Depends on: E3.9a · Both platforms

- [ ] Authenticated users can create and revise only their own prediction before a match starts.
- [ ] The server enforces the match lock using authoritative match status.
- [ ] Invalid matches and answers are rejected; shared screens use the backend repository.

#### E4.9b — [VIJAY] Grade results and serve points and leaderboards
`enhancement` `area: backend` `area: predictions` `area: points` `P0` · M4 · Depends on: E4.9a · Both platforms

- [ ] Final results trigger idempotent prediction grading using the agreed points rules.
- [ ] Server-owned ledger totals remain consistent and power both leaderboards.
- [ ] Shared screens use backend data without UI changes.

#### E4.9c — [VIJAY] Add server-backed goodies and redemption
`enhancement` `area: backend` `area: points` `P0` · M4 · Depends on: E4.9b · Both platforms

- [ ] Redemption atomically validates stock and points, deducts the balance, and issues a unique voucher.
- [ ] Failed or duplicate redemptions do not partially change stock or points.
- [ ] Shared screens use backend inventory and redemption data without UI changes.

### Epic 5 — Quality and release `[QA]`

> Getting the app from demo to something on visitors' phones.

| ID | Ticket | Priority | Depends on |
|----|--------|----------|------------|
| E5.1 | [QA] Replace sample content with real data | P0 | Every feature ticket |
| E5.2 | [QA] Device and screen size pass | P1 | Every feature ticket |
| E5.3 | [QA] Performance and app size | P1 | E1.1, E3.2 |
| E5.4 | [QA] Accessibility pass | P1 | Every feature ticket |
| E5.5 | [QA] Crash reporting and analytics | P2 | — |
| E5.6 | [QA] Store release | P0 | E5.1, E5.2, E5.4 |
| E5.7 | [QA] Parity with the website | P2 | — |

#### E5.1 — [QA] Replace sample content with real data
`content` `needs content` `P0` · M5 · Depends on: every feature ticket · Both platforms

- [ ] Real sports and events, schedule, venues, colleges, legends, past editions and goodies
- [ ] Real stream links
- [ ] No sample content remains, and every fact has been checked by a second person

#### E5.2 — [QA] Device and screen size pass
`task` `P1` · M5 · Depends on: every feature ticket · Both platforms

- [ ] Checked at 360 × 640 dp, a modern phone and a tablet
- [ ] Checked with the largest system font size
- [ ] Checked with poor and absent network on every screen that loads data
- [ ] No text is cut off and no control is unreachable

#### E5.3 — [QA] Performance and app size
`task` `P1` · M5 · Depends on: E1.1, E3.2 · Both platforms

- [ ] The intro holds a steady frame rate on a mid-range phone
- [ ] Long lists scroll without stutter
- [ ] Cold start is under three seconds after the first launch
- [ ] Fonts and images are sized so the download stays reasonable

#### E5.4 — [QA] Accessibility pass
`accessibility` `P1` · M5 · Depends on: every feature ticket · Both platforms

- [ ] Every image and icon button has a text description
- [ ] Text meets WCAG AA contrast in all four eras
- [ ] Every screen works with large fonts
- [ ] Motion respects the reduced-motion setting
- [ ] Scores and points are read sensibly by screen readers

#### E5.5 — [QA] Crash reporting and analytics
`task` `P2` · M5 · Depends on: — · Both platforms

- [ ] Crashes are reported with device and screen information
- [ ] Screens visited and predictions made are counted, with no personal data
- [ ] The privacy policy mentions both

#### E5.6 — [QA] Store release
`task` `area: release` `P0` · M5 · Depends on: E5.1, E5.2, E5.4 · Both platforms

- [ ] Release signing is set up and the keys are backed up
- [ ] Android: internal testing track, then production
- [ ] iOS: TestFlight, then the App Store
- [ ] Store listings have screenshots, a description and a privacy policy covering camera, photo and
      location data

#### E5.7 — [QA] Parity with the website
`task` `P2` · M5 · Depends on: the website team · Both platforms

- [ ] Schedule, results and points show the same data as the website
- [ ] The app links to the website for anything the website owns, and the reverse

## Suggested order

The path to a demo-able app with no backend:

```
1  E0.1 repo, then E0.2 CI
2  In parallel:  E0.3 design system, then E0.4 components
                E0.5 navigation
                E0.6 demo data
3  E0.7 app shell                         needs E0.3, E0.5, E0.6
4  In parallel:  E1.1 intro               needs E0.3
                E1.3 welcome              needs E0.7
5  E1.4 sign up and E1.5 sign in, then E1.6 session
6  In parallel:  E3.1 hub, E3.2 schedule, E3.3 match detail, in that order
                E2.1, E2.2, E2.4
7  E4.1, E4.2, E4.3, E4.4 in that order, then E4.5 and E4.6
```

After that, M4 tickets can run in parallel: the backend tickets (E1.8, E3.9, E4.8, E4.9) by whoever
owns the API, and the `needs backend` screens by the app team as each endpoint lands.

## Project board

Create one GitHub Project with a **Status** field (Backlog, Ready, In progress, In review, Done) and
save three views:

- **By status** — the day-to-day board
- **By milestone** — are we on track for the fest
- **By era** — is each chapter complete

A ticket moves to Ready only when it is unblocked and its acceptance criteria are clear.
