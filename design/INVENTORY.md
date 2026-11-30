# URJA'27 App — Figma inventory vs. current app

Source of truth: Figma file **Urja'27 App**, key `v6e3djeeTNEt1A2KE75CB4`, page `Page 1`,
document version `2426238407718381803`, last modified **2026-11-26**.
Pulled through the REST API (`/v1/files/:key/nodes`); raw JSON is in `design/figma-nodes.json`
(git-ignored), human-readable dumps in `design/dump/`, regenerate with `python design/dump.py`.

---

## 1. What the file actually contains

Nine frames, all **390 wide** (an iPhone-class artboard), one page, no components library and
no styles — every value is baked into the layer, which is why the token list below had to be
read out of the layers rather than from a published style guide.

| Node | Frame | Height | Role | Screens it defines |
|---|---|---|---|---|
| `1:834` | **1. Home — Arena Hub** | 1328 | Tab 1 | Hero carousel, era grid, live tickers, key moments, prediction CTA |
| `1:513` | **2. Schedule & Calendar** | 884 | Tab 2 | Day chips, sport filters, chronological timeline |
| `1:674` | **3. Live Hub** | 1035 | Tab 3 | Stream player, crowd meter, live scorecards, settled prediction |
| `1:174` | **4. Rewards & Merch Shop** | 1256 | Tab 4 | Rank banner, earn strip, 5-item redemption grid |
| `1:2` | **5. Profile & 4-Era Passport** | 943 | Tab 5 | Identity, passport stamps, ticket wallet, coin ledger |
| `1:353` | **Modal A — Offline Match Verification** | 868 | Modal | Camera viewfinder, GPS telemetry, submit CTA |
| `1:403` | **Modal B — Notifications Center** | 884 | Modal | Filters, 3 notification cards |
| `1:458` | **Modal C — Free Ticket Stub** | 884 | Modal | Parchment ticket, perforation, QR, actions |
| — | 4 loose rectangles | 12–28 px | Stray | Non-text marks, ignore |

**The bottom navigation in every frame has five items: Home · Schedule · Live · Rewards · Profile.**
Era is *not* a tab. It appears as a header chip (`ERA 2: VIRASAT`), as badges on cards
(`ERA 1 • AADI`), as a 2×2 grid on Home (`Evolution of Sports`), and as a collectible
`4-Era Digital Passport` on Profile.

There is **no welcome, sign-up or sign-in frame**, no sport/legend/venue/match detail frame,
no leaderboard frame, and no past-editions frame.

---

## 2. Screen-by-screen

### 1. Home — Arena Hub (390×1328, scrolls)

| Section | Content and state shown |
|---|---|
| Global header (61 h) | `URJA'27` (Cinzel 18) · era chip `ERA 2: VIRASAT` · coin pill `1,450` · bell with `3` badge |
| Heading | `Arena Hub` + eyebrow `11TH EDITION • TIET` |
| Featured Events | Horizontal carousel, 332-wide dark cards, corner brackets, 88-wide era badge, title over image, venue+time, gold primary button + ghost metric. Card 1 `Opening Ceremony: The Torch of Aadi` / `ERA 1 • AADI` / `Main Athletics Track • Nov 26, 06:00 PM` / `Claim Free Ticket` / `+150 🪙 Check-In`. Card 2 `Inter-Varsity Basketball Finals` / `ERA 2 • VIRASAT` / `Indoor Sports Complex • Live Q3` / `Watch Live` + live dot / `64 - 59` |
| Evolution of Sports | Heading + `4 Eras of India`; 2×2 grid of 175-wide era cards: badge, crest icon, era name (Cinzel 18), `The Origin • 8 Matches` / `The Legacy • 14 Matches` / `Transformation • 11 Matches` / `The Future • 9 Finals`. Card 2 active: fill `#FFEED8`, 2px border, badge `ERA 2 • NOW` |
| Live Now | Heading + `All 6 Live →`; horizontal ticker cards (256 wide, dark): `LIVE • CRICKET` `18.4 OV` `TIET Wolves 168/4` / `NIT Jalandhar 154/7`; `LIVE • FOOTBALL` `74'` `2` / `1` |
| Key Moments | 5 × 64-px circular video stills: `Sixer 15s`, `71' Goal`, `100m Dash`, `Q3 Dunk`, `Q3 Dunk` |
| Quick Match Prediction | Dark card: `MATCH PREDICTION • SEMIS` + `+100 🪙`; `Predict Winner: TIET Wolves vs PEC Chandigarh (Football Semis)`; `TIET Wolves (64%)` filled / `PEC (36%)` outlined; 8-px progress bar; `Tap a side to lock your prediction before 80'` |
| Bottom nav (57 h) | 5 links, active = gold icon + `#7D5800` label |

### 2. Schedule & Calendar (390×884)

| Section | Content |
|---|---|
| Header | `Fest\nTimeline` H1 (two lines, 24/30) + segmented control `Timeline\nList` (active) / `Live Arena Map` |
| Date selector | 4 × 84×48 cards: `DAY 1 25 NOV` … `DAY 4 28 NOV`, DAY 2 filled gold |
| Filters | Chips: `All Sports` (dark, active), `Cricket`, `Football`, `Basketball`, `Athletics`, `Kabaddi`, `Badminton` |
| Timeline | Three events with time gutter (`09:30 AM`, `11:00 AM`, `04:30 PM`) + 1-px gold vertical rule. Each: sport + icon, era badge, Cinzel title, venue • round, state row. States: `Ticket Availed ✓` (green) + `15m Alert`; `Get Free Ticket` + `+150 🪙`; `Ticket Availed ✓` + `Set 15m Alert` |

### 3. Live Hub (390×1035)

| Section | Content |
|---|---|
| Featured stream (276 h, dark) | Video still, `LIVE • 1.2K Watching`, `Cam 1: Pitch` selector, fullscreen button, overlay title card `MAIN CRICKET STADIUM` + `TIET Wolves vs NIT Jalandhar` |
| Crowd hype | `Live Crowd Hype` `78%`, 8-px pill bar, `Wolf Cheer` gold button |
| Sport switcher | `All Live (6)` (active) · Cricket · Football · Basketball · Volleyball |
| Cricket scorecard (dark) | `LIVE • CRICKET T20` + `18.4 / 20 OV • CRR 9.02`; crest `TW` + `TIET Wolves` `168/4` (Mono 22); `NJ` + `NIT Jalandhar` `154/7`; form line `A. Sharma 64*(38) • R. Verma 2/24 (3.4)`; `Watch Stream` + `Check-In (+150 🪙)` |
| Football scorecard (dark) | `LIVE • FOOTBALL SEMIS` `74'`; `TIET Wolves / Gill 22', 71'` — `2 - 1` — `PEC Chd / Saini 49'`; `Prediction Locked 🔒 TIET` (green) + `Check-In +150 🪙 →` |
| Match Predictions | `Match Predictions`; card `BASKETBALL FINALS • 04:30 PM` + `Won +100 🪙`; `TIET Wolves vs PU Chandigarh`; `Your pick: TIET Wolves • Settled after Q4` |

### 4. Rewards & Merch Shop (390×1256)

| Section | Content |
|---|---|
| Rank banner (dark, laurel) | `PACK HUNTER • TIER 2`, `1,450 URJA\nCoins` (Mono 22), pill `550 to Alpha`, progress bar 233/324, `Pack Hunter` → `Alpha Wolf (2,000 🪙)` |
| Quick actions | `Scan Ground QR` (outline) + `Offline Check-In` (gold) |
| Ways to Earn | 3 horizontal cards: `+150 🪙 Offline Match Check-In`, `+100 🪙 Correct Prediction`, `+50 🪙 Fun-Zone QR Checkpoint` |
| Redeem with URJA Coins | `5 Items`; 2-col grid, 173×287 cards: image (147), tier pill, name, price, stock, `Redeem` button. `URJA'27 Official Wolf\nJersey` 1,200 🪙 / 12 left / Tier 2 · `Virasat Heritage\nBrass Sipper` 850 / 19 / Tier 1 · `4-Era Collector\nEnamel Pin Set` 500 / 34 / Tier 1 · `Alpha Wolf\nEmbroidered Cap` 700 / 8 / Tier 2 · fifth item is a full-width **insufficient-balance** row: `Finals VIP Bleacher Pass`, `Alpha Tier`, 4 left, `1,500 🪙`, disabled `Need 50 more 🪙` |

### 5. Profile & 4-Era Passport (390×943)

| Section | Content |
|---|---|
| Athlete identity | 80-px avatar ring + `Pack Hunter` tag; `Yuvaan Mutreja`; `TIET Patiala • Host Contingent`; `1,450 🪙`; `Roll #102304182` |
| 4-Era Digital Passport | `3 / 4 STAMPED`; stamps `AADI` / `VIRASAT` / `UDAAN` = `Verified Offline ✓` + venue; `VIJAY` locked: `Attend 1 Era 4 match offline to unlock +300 🪙 Bonus` |
| My Tickets Wallet | `View Full Stub →`; two perforated stubs with side cut-outs + QR tile: `#URJ-4092 Cricket Semis / Zone B • Main Stadium / Active • Ready for Check-In`; `#URJ-3814 Basketball Finals / Court A • Indoor Complex / Verified +150 🪙` |
| Coin Ledger | 3 rows with hairline dividers: `Offline Check-In: Cricket Semis / Today, 02:15 PM • Main Stadium / +150 🪙`; `Prediction Won: TIET vs Chitkara / Yesterday, 06:40 PM / +100 🪙`; `Redeemed: Enamel Pin Set / Nov 24, 04:10 PM • Merch Desk / -500 🪙` (red) |

### Modal A — Offline Match Verification (390×868)

Header with close + `Offline Check-In` + `+150 🪙`; ticket prerequisite card (`Free Ticket Availed`, `Ticket #URJ-4092`, note about claiming in Schedule); **live camera viewfinder** 358×324 with gold corner brackets, `Live Camera Only` badge, telemetry strip (`GPS Geofence Lock` green pill, `Verified ✓`, `TIET Main Sports Ground • 12m accuracy`, `Nov 2026 • 04:42 PM`); gold CTA `Submit Proof & Claim +150 🪙`; footnote `Photo + GPS stamp is verified instantly at TIET grounds.`

### Modal B — Notifications Center (390×884)

Header close + `Notifications` + `3 Unread`; filters `All` / `Matches` / `Coins & Predictions`; three cards: `15M KICKOFF ALERT · 2m ago` → `Football Semis starts in 15 mins at Ground 2 — Tap for Arena Map route.`; `PREDICTION WON · 18m ago` → `Your pick TIET Wolves won! +100 URJA Coins added to your wallet.`; `ERA STAMP UNLOCKED · 1h ago` → `You stamped ERA 2: VIRASAT! 1 Era left to complete your Digital Passport.`

### Modal C — Free Ticket Stub (390×884)

`COLLECTIBLE EVENT PASS` + `#URJ-4092`; parchment ticket with corner flourishes, era badge `ERA 2 • VIRASAT`, `Cricket Semifinal` (Cinzel 28), `TIET Wolves vs NIT Jalandhar`; 2×2 details grid `VENUE / ZONE / GATE / DATE & TIME / PASS HOLDER`; perforated divider with 24-px semicircular cut-outs; QR tile 144 + `Active • Match Hours Open ✓`; gold `Verify Offline Attendance (+150 🪙)`, dark `Add to Wallet`.

---

## 3. Primitives read out of the layers

### Colour, by role (usage count across the 8 frames)

| Role | Hex | Uses |
|---|---|---|
| Page paper | `#F6F2E9` | 57 |
| Card / parchment | `#E8DEC8` | 61 |
| Nav / header tint | `#EFE8D8` | 5 |
| Pure white (product tiles, badges) | `#FFFFFF` | 48 |
| Ink (titles, dark type) | `#1C1C16` | 95 |
| Body ink | `#4F4537` | 71 |
| Deeper body ink | `#382F22` | 11 |
| Muted ink (unplayed, meta) | `#9B8F7D` | 20 |
| Gold rule / accent | `#B8892D` | 74 + **128 strokes** |
| Gold ink (the "accent text" colour) | `#7D5800` | 50 |
| Dark card | `#181615` | 21 |
| Dark raised (chips on dark) | `#262321` | 10 |
| Warm border | `#D3C4B1` | 1 + 8 strokes |
| Live red | `#DC2626` | 13 |
| Success | `#15803D` / `#166534` | 6 / 15 |
| Era 1 accent | `#9A3412` | 6 |
| Era 2 accent | `#7D5800` | — |
| Era 3 accent | `#1E40AF` | 4 |
| Era 4 accent | `#166534` | — |
| Active era card tint | `#FFEED8` | 1 |
| Disabled button | `#E6E2D9` | 1 |
| Ticket cut-out fills | `#F0E1C4`, `#EFE0C5`, `#F3E6CD`, `#F5ECD9`, `#F4E9D4`, `#EEDEC2`, `#EDDEC0`, `#EFE2C9` | 1 each |

### Type (295 text nodes)

| Family / weight | Uses | Role |
|---|---|---|
| **Cinzel 700** | 38 | display: H1 24/30 +0.25, H2 18/24 +0.25, ticket title 28/34 +0.5 |
| **Plus Jakarta Sans 700** | 146 | card titles 16/22, 14/20, buttons 13/18 +0.2, and the workhorse label 11/14 **+0.5** (134 of the 11-px nodes) |
| **Plus Jakarta Sans 500** | 46 | body 14/20, meta 12/17 |
| **JetBrains Mono 600** | 38 | timestamps, ticket IDs, telemetry 12/16 |
| **JetBrains Mono 700** | 26 | coin values 15/20, scores 22/26 tracking −0.5 |
| Inter 400 | 1 | an emoji placeholder only, not a design font |

Type scale in use: 28 / 24 / 22 / 18 / 16 / 15 / 14 / 13 / 12 / 11. Ten steps, no in-between values.

### Geometry and motifs

- 390 artboard, 16 outer margin, **358 content**, 20 between sections, 8–12 inside cards.
- Radii: **16** = card, **12** = row/stamp/chip-block/QR wrapper, **20** = ticket, **9999** = pill
  (buttons, badges, chips, progress bars), **6** = QR inner tile.
- Every card carries a **1-px `#B8892D` hairline**; active/highlight states go to **2 px**.
- **No shadows anywhere** — zero drop-shadow effects in the file. Depth comes from the hairline,
  the dark `#181615` inset cards and the paper tones.
- Recurring ornaments: 16–20-px **corner brackets** (hero cards, camera, ticket), **perforated
  edge with semicircular cut-outs** (ticket stubs), **laurel** icon in the rank banner,
  dark **overlay title plate**, **8-px pill progress bar**.
- Icons are gold 1-px vectors, 12–20 px, inside 22–40 px circular or square containers.

### Image fills to export (not yet pulled as assets)

Frame backdrops (a paper texture behind all five screens), the live cricket stream still,
`Main` backdrops in modals A and B, and four 147-px product shots (wolf jersey, brass sipper,
enamel pin set, embroidered cap). `design/` scripts can fetch these through
`/v1/images/:key?ids=…`.

---

## 4. What the app has today

**Shell** — `App.kt` (507 lines): a typed route stack in `UrjaAppStore`, `UrjaTheme(era)` wrapper,
and `UrjaHubScaffold`, whose entire navigation is the **four eras** (bottom `NavigationBar` on
phones, `NavigationRail` on tablets). `EraChapterContent` swaps one of four era screens.
`displayEra` forces VIRASAT for the legend/detail routes and lets detail routes follow the
sport's era.

**Routes (13)** — `Intro`, `Welcome`, `SignUp`, `SignIn`, `Hub`, `SportDetail(sportId)`,
`LegendDetail(legendId)`, `MatchDetail(matchId)`, `VenueDetail(venueId)`,
`LiveStream(matchId)`, `PredictMatch(matchId)`, `VenueCheckIn(matchId)`, `Profile`.

| Screen file | LOC | What it holds |
|---|---|---|
| `AuthScreens.kt` | 1301 | Welcome / SignUp / SignIn — one obsidian emblem stage, shockwave layer, login card, password strength |
| `VijayTabScreen.kt` | 1122 | Future stars, prediction cards, individual + college leaderboards, points ledger, goodie catalog, vouchers, mini QR |
| `DetailScreens.kt` | 1053 | `SportDetail`, `LegendDetail`, `MatchDetail`, `VenueDetail`, `LiveStream`, `PredictionScreen`, `VenueCheckInScreen` |
| `FestMotionComponents.kt` | 1002 | Era backdrops, animated ember/shimmer layers, motion primitives |
| `ProfileScreen.kt` | 704 | Identity, stat strip, ledger, registrations, predictions, attendance, redemptions, settings — **refactored, uncommitted** |
| `FestInteractiveWidgets.kt` | 930 | Pass card, hover/tap widgets, interactive demo controls |
| `UrjaComponents.kt` | 841 | Crest, section headers, buttons, cards, shared chrome |
| `UdaanTabScreen.kt` | 613 | Milestones, live strip, schedule (day tabs + sport filter + search), venues |
| `AadiTabScreen.kt` | 560 | Origin sports, event catalogue, team registration dialog |
| `VirasatTabScreen.kt` | 349 | Heritage sports, legends wall, past editions |
| `UrjaIcons.kt` | 352 | Custom sport pictograms and UI icons |
| `SplashScreen.kt` | 91 | Logo-only splash, 1.5 s hold |

**Era tokens today** — `EraTokens` (16 fields) in `ui/theme/UrjaTheme.kt`, four hand-built palettes:

| Field | AADI | VIRASAT | UDAAN | VIJAY |
|---|---|---|---|---|
| background | `#EFE2C7` kraft | `#F4E9D4` ivory | `#EEF2F7` cool paper | `#060711` obsidian |
| surface | `#F4E9D4` | `#FBF4E6` | `#F6F9FC` | `#121630` |
| primary | `#B8860B` turmeric | `#9C7A3A` brass | `#1F6F8B` teal | `#00F5A0` mint |
| secondary | `#8B4513` clay | `#7B1E2B` sindoor | `#D96B32` saffron | `#FF9B2E` |
| onBackground | `#181615` | `#1C1216` | `#0E1F3A` | `#F5F8FF` |
| border | `#181615` | `#1C1216` | `#0E1F3A` | `#313B70` |
| cardRadius | 4 dp | 8 dp | 12 dp | 16 dp |
| displayFont | Serif | Serif | SansSerif | SansSerif |

No custom font files ship today: `displayFont` is a generic `FontFamily.Serif`/`SansSerif`.
`composeResources/drawable` holds the URJA logos, four era photos and a crater backdrop.

---

## 5. Gap — what the rebuild replaces

| Figma | Current app | Verdict |
|---|---|---|
| 5-tab nav (Home/Schedule/Live/Rewards/Profile) | 4-era nav | **Replaced.** Era moves into the header chip, badges and passport |
| Home — Arena Hub | nothing (Aadi hero + Udaan live strip) | **New screen** |
| Schedule & Calendar | Udaan schedule block (day tabs, filters) | **Rebuilt** as its own tab, + tickets & alerts & map toggle |
| Live Hub | Udaan live strip + `MatchDetail` + `LiveStream` | **Consolidated** into one tab |
| Rewards & Merch Shop | Vijay goodies + profile ledger | **Promoted** to its own tab with a rank banner |
| Profile & 4-Era Passport | `ProfileScreen.kt` (704) | **Replaced**: passport + wallet + ledger; registrations/predictions/attendance/settings lists are not in Figma |
| Modal A / B / C | `VenueCheckInScreen`, notification prefs, no stub | **New/rewritten** |
| — | `AuthScreens` (1301), `SportDetail`, `LegendDetail`, `VenueDetail`, leaderboards, search, past editions | **No Figma frame.** Either dropped or kept as secondary routes outside the 5 tabs |
| `EraTokens` 4 full palettes | 1 paper skin + 4 accents in Figma | **Decide**: single paper skin with accent swapping, or derive 4 sibling skins from the palette (the "last era futuristic" brief needs the latter) |

Unresolved before code: (1) whether the era model becomes a single paper skin with accent swaps or
four derived skins; (2) what happens to the screens Figma doesn't show; (3) auth — Figma has none,
but the store still boots through Welcome/SignIn.
