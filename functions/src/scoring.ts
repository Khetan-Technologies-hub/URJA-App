import { HttpsError } from "firebase-functions/v2/https";

/**
 * A sport's scoring definition (#114), stored on `sports/{sportId}.scoring`. URJA Admin's scorer
 * portal builds `scoreA`/`scoreB` from it; the server only validates and stores it.
 *
 * - `counters`: numbers tracked per team, e.g. runs, wickets, balls. Exactly one is `main`.
 * - `buttons`: what a scorer taps; each adds `delta` to one or more counters of the tapped team.
 * - `scoreTemplate`: builds the score text, e.g. `{runs}/{wickets} ({balls:overs})`.
 */
export type CounterDisplay = "NUMBER" | "OVERS_FROM_BALLS" | "GAMES";
export const COUNTER_DISPLAYS: readonly CounterDisplay[] = ["NUMBER", "OVERS_FROM_BALLS", "GAMES"];

export type ScoringCounter = { key: string; label: string; display: CounterDisplay; main: boolean };
export type ScoringEffect = { counter: string; delta: number };
export type ScoringButton = { id: string; label: string; shortcut?: string; effects: ScoringEffect[] };
export type Scoring = { counters: ScoringCounter[]; buttons: ScoringButton[]; scoreTemplate: string };

/** Stable `details.reason` values, shared with URJA Admin's `ScoringBlockReason`. */
export type ScoringReason =
  | "SCORING_INVALID"
  | "COUNTER_COUNT"
  | "DUPLICATE_COUNTER"
  | "MAIN_COUNTER"
  | "BUTTON_COUNT"
  | "DUPLICATE_BUTTON"
  | "DUPLICATE_SHORTCUT"
  | "UNKNOWN_COUNTER"
  | "TEMPLATE_UNKNOWN_COUNTER"
  | "TEMPLATE_TOO_LONG";

export const MAX_COUNTERS = 6;
export const MAX_BUTTONS = 12;
export const MAX_EFFECTS = 4;
export const MAX_SCORE_LENGTH = 32;
/** Every counter at this value is the widest score a fest match can show. */
export const SAMPLE_COUNTER_VALUE = 999;

const COUNTER_KEY = /^[a-z][a-z0-9_]{0,19}$/;
const BUTTON_ID = /^[a-z0-9_-]{1,20}$/;
const SHORTCUT = /^[a-z0-9]$/;
const PLACEHOLDER = /\{([a-z][a-z0-9_]*)(?::(overs))?\}/g;

function refuse(field: string, reason: ScoringReason, message: string): HttpsError {
  return new HttpsError("invalid-argument", message, { field, reason });
}

function record(value: unknown, field: string): Record<string, unknown> {
  if (typeof value !== "object" || value === null || Array.isArray(value)) {
    throw refuse(field, "SCORING_INVALID", `${field} must be an object.`);
  }
  return value as Record<string, unknown>;
}

function knownKeys(value: Record<string, unknown>, field: string, allowed: string[]): void {
  for (const key of Object.keys(value)) {
    if (!allowed.includes(key)) throw refuse(`${field}.${key}`, "SCORING_INVALID", `${field}.${key} is not a known field.`);
  }
}

function label(value: unknown, field: string, max: number): string {
  if (typeof value !== "string" || value.trim().length < 1 || value.trim().length > max) {
    throw refuse(field, "SCORING_INVALID", `${field} must be 1 to ${max} characters.`);
  }
  return value.trim();
}

/** `18.2` for 110 balls: whole overs, then the balls of the current over. */
export function oversFromBalls(balls: number): string {
  return `${Math.floor(balls / 6)}.${balls % 6}`;
}

/** The score text for one team's counters. Unknown placeholders render as empty text. */
export function renderScore(template: string, counters: Record<string, number>): string {
  return template.replace(PLACEHOLDER, (_, key: string, format?: string) => {
    const value = counters[key];
    if (value === undefined) return "";
    return format === "overs" ? oversFromBalls(value) : String(value);
  });
}

/** Parses and validates a scoring definition, refusing with a field and a stable reason. */
export function parseScoring(value: unknown, field = "scoring"): Scoring {
  const input = record(value, field);
  knownKeys(input, field, ["counters", "buttons", "scoreTemplate"]);

  if (!Array.isArray(input.counters) || input.counters.length < 1 || input.counters.length > MAX_COUNTERS) {
    throw refuse(`${field}.counters`, "COUNTER_COUNT", `${field}.counters must list 1 to ${MAX_COUNTERS} counters.`);
  }
  const counters = input.counters.map((raw, index): ScoringCounter => {
    const path = `${field}.counters[${index}]`;
    const counter = record(raw, path);
    knownKeys(counter, path, ["key", "label", "display", "main"]);
    if (typeof counter.key !== "string" || !COUNTER_KEY.test(counter.key)) {
      throw refuse(`${path}.key`, "SCORING_INVALID", `${path}.key must start with a letter and use a-z, 0-9 or _ (up to 20).`);
    }
    if (typeof counter.display !== "string" || !(COUNTER_DISPLAYS as readonly string[]).includes(counter.display)) {
      throw refuse(`${path}.display`, "SCORING_INVALID", `${path}.display must be one of ${COUNTER_DISPLAYS.join(", ")}.`);
    }
    if (typeof counter.main !== "boolean") {
      throw refuse(`${path}.main`, "SCORING_INVALID", `${path}.main must be true or false.`);
    }
    return {
      key: counter.key,
      label: label(counter.label, `${path}.label`, 20),
      display: counter.display as CounterDisplay,
      main: counter.main,
    };
  });
  const keys = new Set<string>();
  counters.forEach((counter, index) => {
    if (keys.has(counter.key)) {
      throw refuse(`${field}.counters[${index}].key`, "DUPLICATE_COUNTER", `Counter key "${counter.key}" is used twice.`);
    }
    keys.add(counter.key);
  });
  if (counters.filter((counter) => counter.main).length !== 1) {
    throw refuse(`${field}.counters`, "MAIN_COUNTER", "Mark exactly one counter as the main score.");
  }

  if (!Array.isArray(input.buttons) || input.buttons.length < 1 || input.buttons.length > MAX_BUTTONS) {
    throw refuse(`${field}.buttons`, "BUTTON_COUNT", `${field}.buttons must list 1 to ${MAX_BUTTONS} buttons.`);
  }
  const ids = new Set<string>();
  const shortcuts = new Set<string>();
  const buttons = input.buttons.map((raw, index): ScoringButton => {
    const path = `${field}.buttons[${index}]`;
    const button = record(raw, path);
    knownKeys(button, path, ["id", "label", "shortcut", "effects"]);
    if (typeof button.id !== "string" || !BUTTON_ID.test(button.id)) {
      throw refuse(`${path}.id`, "SCORING_INVALID", `${path}.id must be 1 to 20 of a-z, 0-9, _ or -.`);
    }
    if (ids.has(button.id)) throw refuse(`${path}.id`, "DUPLICATE_BUTTON", `Button id "${button.id}" is used twice.`);
    ids.add(button.id);
    let shortcut: string | undefined;
    if (button.shortcut !== undefined && button.shortcut !== null) {
      if (typeof button.shortcut !== "string" || !SHORTCUT.test(button.shortcut)) {
        throw refuse(`${path}.shortcut`, "SCORING_INVALID", `${path}.shortcut must be one lowercase letter or digit.`);
      }
      if (shortcuts.has(button.shortcut)) {
        throw refuse(`${path}.shortcut`, "DUPLICATE_SHORTCUT", `Shortcut "${button.shortcut}" is used twice.`);
      }
      shortcuts.add(button.shortcut);
      shortcut = button.shortcut;
    }
    if (!Array.isArray(button.effects) || button.effects.length < 1 || button.effects.length > MAX_EFFECTS) {
      throw refuse(`${path}.effects`, "SCORING_INVALID", `${path}.effects must list 1 to ${MAX_EFFECTS} effects.`);
    }
    const effects = button.effects.map((rawEffect, effectIndex): ScoringEffect => {
      const effectPath = `${path}.effects[${effectIndex}]`;
      const effect = record(rawEffect, effectPath);
      knownKeys(effect, effectPath, ["counter", "delta"]);
      if (typeof effect.counter !== "string" || !keys.has(effect.counter)) {
        throw refuse(`${effectPath}.counter`, "UNKNOWN_COUNTER", `${effectPath}.counter must name one of the counters.`);
      }
      if (typeof effect.delta !== "number" || !Number.isInteger(effect.delta) || effect.delta === 0 || Math.abs(effect.delta) > 10) {
        throw refuse(`${effectPath}.delta`, "SCORING_INVALID", `${effectPath}.delta must be a whole number from -10 to 10, not 0.`);
      }
      return { counter: effect.counter, delta: effect.delta };
    });
    return { id: button.id, label: label(button.label, `${path}.label`, 12), ...(shortcut ? { shortcut } : {}), effects };
  });

  if (typeof input.scoreTemplate !== "string" || input.scoreTemplate.trim().length < 1 || input.scoreTemplate.length > 60) {
    throw refuse(`${field}.scoreTemplate`, "SCORING_INVALID", `${field}.scoreTemplate must be 1 to 60 characters.`);
  }
  const scoreTemplate = input.scoreTemplate.trim();
  for (const match of scoreTemplate.matchAll(PLACEHOLDER)) {
    if (!keys.has(match[1])) {
      throw refuse(`${field}.scoreTemplate`, "TEMPLATE_UNKNOWN_COUNTER", `{${match[1]}} in the score template isn't a counter.`);
    }
  }
  const sample = renderScore(scoreTemplate, Object.fromEntries(counters.map((counter) => [counter.key, SAMPLE_COUNTER_VALUE])));
  if (sample.length > MAX_SCORE_LENGTH) {
    throw refuse(
      `${field}.scoreTemplate`,
      "TEMPLATE_TOO_LONG",
      `The score template can produce ${sample.length} characters ("${sample}"); keep it to ${MAX_SCORE_LENGTH}.`,
    );
  }
  return { counters, buttons, scoreTemplate };
}
