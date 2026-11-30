# URJA '27 — Almanac Reskin Design

**Date:** 2026-11-29
**Status:** awaiting approval
**Scope:** `shared` Compose Multiplatform (Android + iOS). Website is a separate project and is out of scope for this repo.

## Intent

Re-skin the existing URJA '27 app so the visual journey matches the fest brief: a **printed almanac** that opens on kraft paper (AADI) and only turns to night at the end (VIJAY), instead of the current dark-mode-everywhere tokens. The splash already does this; the app must follow it so the handoff at the crest is seamless and the era progression reads as one continuous story from India's sporting past to its future.

Structure is unchanged — the app already has AADI / VIRASAT / UDAAN / VIJAY tabs, `EraTokens`, predictions, points and goodies. This is a **token + component pass**, not a feature rebuild.

## Goals

- AADI → UDAAN read as cream/kraft paper with ink line art and foil accents; VIJAY reads as obsidian with mint/cyber accents.
- The era transition (420 ms colour animation already in `UrjaTheme`) stays smooth and never flashes a dark frame.
- Every hardcoded `Color(0x…)` in the UI is audited and either moved into `EraTokens` or removed.
- Splash → app handoff: the near-black final frame of the splash matches `VijayTokens.background` so the crest pops without a seam.

## Non-goals

- No changes to feature logic: predictions, scoring, points tables, redemptions, live scores, streaming.
- No new screens, routes or navigation.
- No font downloads or new dependencies unless the chosen typefaces are already bundled.
- No website work (separate repo).

## Anti-goals (what would make this a failure)

- Looking like the default AI palette (cream + terracotta `#D97757`, or near-black + acid green). The foil accents are era-specific, not one accent reused everywhere.
- A dark flash between eras because a screen ignores `LocalEraTokens`.
- Cards all sharing one radius/shadow regardless of hierarchy (the SaaS-card-kit tell).

## Approaches considered

1. **Keep dark mode everywhere, swap accents.** Smaller diff, but reads like every other dark theme and fights the paper Figma look. Rejected.
2. **Paper almanac for AADI–UDAAN, obsidian for VIJAY (chosen).** Matches the splash, the Figma thumbnail and the brief's "traditional → futuristic" axis. Costs an audit of 110 hardcoded colours. Chosen.
3. **Light mode all four eras.** Novel, but cyber-VIJAY on cream loses contrast and the future feel. Rejected.

## Constraints

- Figma is view-only; only a 640 px oEmbed thumbnail is available, so layouts are guided by the brief + thumbnail, not pixel-perfect. Spacing and component details are my calls, marked as such.
- Compose Multiplatform: no CSS, no web libraries. Everything is `@Composable` + `Modifier`.
- `EraTokens` is `@Immutable` and provided via `LocalEraTokens`; all UI must read from it rather than literals.
- Preserve `core.autocrlf` and existing dependency set.

## Token system

### Substrates (the page itself)

| Era | Paper / background | Ink / onBackground | Accent (foil) | Second tone |
|---|---|---|---|---|
| AADI | `#EFE2C7` kraft stock | `#181615` ink | `#B8860B` turmeric brass | `#8B4513` clay |
| VIRASAT | `#F4E9D4` ivory stock | `#1C1216` ink | `#9C7A3A` antique brass | `#7B1E2B` sindoor |
| UDAAN | `#EEF2F7` cool paper | `#0E1F3A` ink | `#1F6F8B` floodlight teal | `#D96B32` jersey saffron |
| VIJAY | `#060711` obsidian | `#F5F8FF` phosphor | `#00F5A0` cyber mint | `#FF9B2E` saffron-gold |

VIJAY stays dark because the brief puts the future last and the splash lands on obsidian; eras 1–3 are paper.

### Type

- Display (headlines): a high-contrast serif for AADI/VIRASAT (Georgia or bundled serif), a geometric sans for UDAAN/Vijay (existing sans). One family per era, switched via `displayFont`.
- Body: a single sans across all eras for legibility; line-height slightly taller on serif screens.
- No all-caps eyebrows, no spaced em-dash labels, no `→` on buttons (AI tells). Labels are sentence case and only where they name a thing.

### Layout and components

- Hairline rules (`1.dp`) as the primary divider, not card shadows. Shadows only where elevation is real (modals, bottom sheets).
- Radius scales with era: AADI 4 dp (carved, square), VIRASAT 8 dp, UDAAN 12 dp, VIJAY 16 dp (rounded, futuristic). Never one radius for everything.
- Bottom navigation: 5 icons, era-tinted, with a single selected indicator. No gradient wash behind it.
- Cards: outlined, not shadowed, with a 1 dp border in `border`. Density varies by era (AADI sparse, VIJAY dense telemetry).

### Motion

- One orchestrated moment per screen maximum. Era colour transition is the one ambient motion; everything else answers a user action.
- Reduced motion respected (already wired in `CinematicIntroScreen`).

## What stays the builder's call

- Exact hex tuning once Figma PNGs arrive (currently from the thumbnail + brief).
- Which components get a hairline vs a filled surface.
- Whether `AuthScreens` keeps its current card stack or moves to a sheet.

## Implementation order (next step, after approval)

1. Rewrite `EraTokens` values (this file's table) and audit `UrjaTheme` typography/shapes.
2. Grep-and-replace the 110 hardcoded `Color(0x…)` usages, routing through `LocalEraTokens`.
3. Re-skin components in `UrjaComponents.kt`, `FestMotionComponents.kt`, `FestInteractiveWidgets.kt`.
4. Re-skin screens: Home/AADI → Schedule/VIRASAT → Live/UDAAN → Profile/VIJAY → modals.
5. Build after each step; visual check on the 4 era tabs.

## Open questions for the user

- Confirm VIJAY stays dark while 1–3 go paper (recommended above).
- Confirm the website is handled in a separate repo (assumed yes).

---

*This doc was written before any product code changed. Approval of this doc is the gate to the implementation plan.*
