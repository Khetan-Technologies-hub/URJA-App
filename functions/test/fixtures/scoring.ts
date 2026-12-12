import type { Scoring, ScoringButton, ScoringCounter } from "../../src/scoring.js";

/**
 * TEST DATA ONLY (#159): scoring definitions for the tests and the emulator catalogue seed
 * (`test-support/seed-catalog-sample.mjs`). Not shipped and not offered to anyone: real sports get
 * their scoring from the owner through URJA Admin (Decision 5, #156). Every one passes `parseScoring`.
 *
 * Counters only move by whole steps, so a few sports are approximations: badminton counts games won
 * with the points of the current game shown in brackets, and chess counts board wins and draws.
 */
function counter(key: string, label: string, main = false, display: ScoringCounter["display"] = "NUMBER"): ScoringCounter {
  return { key, label, display, main };
}

function button(id: string, label: string, shortcut: string | undefined, ...effects: Array<[string, number]>): ScoringButton {
  return {
    id,
    label,
    ...(shortcut ? { shortcut } : {}),
    effects: effects.map(([counterKey, delta]) => ({ counter: counterKey, delta })),
  };
}

const goals = (label: string): Scoring => ({
  counters: [counter("goals", label, true)],
  buttons: [button("goal", "+1 Goal", "g", ["goals", 1]), button("undo_goal", "−1 Goal", "u", ["goals", -1])],
  scoreTemplate: "{goals}",
});

const points = (...steps: number[]): Scoring => ({
  counters: [counter("points", "Points", true)],
  buttons: [
    ...steps.map((step) => button(`plus_${step}`, `+${step}`, String(step), ["points", step])),
    button("minus_1", "−1", "u", ["points", -1]),
  ],
  scoreTemplate: "{points}",
});

export const SCORING_FIXTURES: Record<string, Scoring> = {
  cricket: {
    counters: [counter("runs", "Runs", true), counter("wickets", "Wickets"), counter("balls", "Balls", false, "OVERS_FROM_BALLS")],
    buttons: [
      button("dot", "Dot", "0", ["balls", 1]),
      button("one", "1", "1", ["runs", 1], ["balls", 1]),
      button("two", "2", "2", ["runs", 2], ["balls", 1]),
      button("three", "3", "3", ["runs", 3], ["balls", 1]),
      button("four", "4", "4", ["runs", 4], ["balls", 1]),
      button("six", "6", "6", ["runs", 6], ["balls", 1]),
      button("wide", "Wide", "w", ["runs", 1]),
      button("no_ball", "No ball", "n", ["runs", 1]),
      button("bye", "Bye", "b", ["runs", 1], ["balls", 1]),
      button("wicket", "Wicket", "x", ["wickets", 1], ["balls", 1]),
    ],
    scoreTemplate: "{runs}/{wickets} ({balls:overs})",
  },
  football: goals("Goals"),
  hockey: goals("Goals"),
  basketball: points(1, 2, 3),
  kabaddi: {
    counters: [counter("points", "Points", true)],
    buttons: [
      button("touch", "Touch +1", "1", ["points", 1]),
      button("bonus", "Bonus +1", "b", ["points", 1]),
      button("tackle", "Tackle +1", "t", ["points", 1]),
      button("all_out", "All out +2", "a", ["points", 2]),
      button("minus_1", "−1", "u", ["points", -1]),
    ],
    scoreTemplate: "{points}",
  },
  kho_kho: points(1),
  badminton: {
    counters: [counter("games", "Games", true, "GAMES"), counter("points", "Points")],
    buttons: [
      button("point", "+1 Point", "p", ["points", 1]),
      button("undo_point", "−1 Point", "u", ["points", -1]),
      button("game", "Game won", "g", ["games", 1]),
      button("undo_game", "−1 Game", "h", ["games", -1]),
    ],
    scoreTemplate: "{games} ({points})",
  },
  wrestling: points(1, 2, 4, 5),
  chess: {
    counters: [counter("wins", "Board wins", true), counter("draws", "Draws")],
    buttons: [
      button("win", "Board win", "w", ["wins", 1]),
      button("draw", "Draw", "d", ["draws", 1]),
      button("undo_win", "−1 Win", "u", ["wins", -1]),
      button("undo_draw", "−1 Draw", "e", ["draws", -1]),
    ],
    scoreTemplate: "{wins}W {draws}D",
  },
};
