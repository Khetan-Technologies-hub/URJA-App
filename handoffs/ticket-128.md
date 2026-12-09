# Handoff — Ticket #128

**Ticket:** #128 — [Core] Read cricket scores the way they're said ("164 for 4")
**Branch:** `ticket-128-spoken-scores` (base `main`)

## Summary

A new helper, `SpokenScore`, turns a displayed score into a spoken one. "164/4" becomes "164 for 4"; scores without a slash, such as kabaddi "31" or "—", read as written. The visible text is unchanged everywhere.

| Screen | What readers hear now |
|---|---|
| Home score ticker (Live Now cards) | Each score as "164 for 4", inside the card's normal reading |
| Home live-score ticker strip (top of Home) | "TIET Patiala 164 for 4, PEC Chandigarh 138 for 6" |
| Live match cards | Each score as "164 for 4", inside the card's normal reading |
| Match detail score card | Each side once, name before score: "TIET Patiala, 164 for 4". The short code isn't read. |
| Live stream | "164 for 4, 138 for 6" |

The existing polite live regions on score changes are kept.

## Files changed

- `shared/src/commonMain/.../util/SpokenScore.kt` (new): `of(score)`, `pair(a, b)` and `match(teamA, a, teamB, b)`. It replaces every `N/W` in the string, so extra detail such as "164/4 (18.2 ov)" still reads naturally.
- `ui/screens/HomeScreen.kt`:
  - `TickerTeam`: the score's spoken text replaces its text (`clearAndSetSemantics { text = … }`);
  - `LiveTicker` (the scrolling strip at the top of Home): each match line gets a content description naming each team before its score.
- `ui/screens/LiveScreen.kt`: `ScoreLine` uses the same spoken-text replacement.
- `ui/screens/MatchDetailScreen.kt`: `TeamScoreColumn` is one node described as "name, spoken score", with the live region. It does not merge its children, and the code, score and name texts are hidden from readers, so "TIET" and "164/4" never reach TalkBack or VoiceOver. The texts keep their semantics, so the 200% clipping and split-word checks still measure them.
- `ui/screens/LiveStreamScreen.kt`: the score line gets the spoken pair as its content description.
- Tests:
  - `commonTest/SpokenScoreTest.kt` (new, 3 tests);
  - `androidHostTest/ui/LargeTextLayoutTest.kt`: `matchDetailReadsEachTeamOnceNameBeforeScore` (also checks that no reader-visible node carries "164/4" or "TIET", and that the hidden score still lays out) and `liveScoresReadAsRunsForWickets`.
- `docs/accessibility-audit.md`: the four #128 TalkBack cells (Home, Live, Match detail, Live stream) are now F→P with the issue link; the status note and follow-up row say it's fixed.

## How to test

1. `./gradlew :shared:testAndroidHostTest` and `./gradlew :androidApp:assembleDebug` pass.
2. With TalkBack on an Android phone, using the demo pass:
   - Home ticker: reads "164 for 4" and "138 for 6", with the team names and status still read;
   - open the cricket match detail: each side reads "TIET Patiala, 164 for 4";
   - Live tab: the same scores;
   - Live stream: "164 for 4, 138 for 6".

## Acceptance criteria

- [x] **Every cricket score listed reads as "N for W", with no "slash".** Met on Home, Live, Match detail and Live stream. The optional Notifications sample prose was left unchanged.
- [x] **The Match detail score card reads each team once, name before score.** Met (host test).
- [x] **Host tests cover the helper and at least one screen.** Met: the helper plus Match detail and Live.
- [x] **`docs/accessibility-audit.md`: the affected TalkBack rows link here and are updated.** Met.

## Deviations / decisions (made without the Manager)

1. **Inside clickable cards (Home ticker, Live cards) the score's text is replaced, not given a content description.** The existing "spoken name starts with the visible label" test caught that a content description on a child makes TalkBack read only that description for the whole card, dropping the team names and status. Replacing the score node's text keeps the whole card readable.
2. As a result, those two score `Text`s (Home Live Now cards and Live cards) no longer report a text layout to the 200% clipping check, so their clipping isn't tested there any more. They are short, single-line numbers. Recorded in `docs/accessibility-audit.md`.
5. **After manager review:** Match detail first merged its column with a content description, which left "TIET" and "164/4" in the merged node and relied on TalkBack preferring the description. It now hides the texts and doesn't merge, so no platform can read them.
3. **The Notifications sheet's sample prose is unchanged** (optional in the ticket).
4. The 200% layout tests still pass, and the visible text is unchanged.

## Open questions

- Hear it with TalkBack on a device in the live listen before release.
- iOS VoiceOver: not checked (no Mac).
- This PR and #127's PR both edit the status note in `docs/accessibility-audit.md`; whichever merges second needs a one-line conflict fix.
