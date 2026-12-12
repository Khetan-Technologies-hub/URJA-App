#!/usr/bin/env node
// Seeds SAMPLE fixtures into the local Firestore emulator's `matches/*` (#93), so the app can be
// tested against the server without real organiser data. Local-emulator test helper only
// (#159): it refuses to run without FIRESTORE_EMULATOR_HOST and FIREBASE_AUTH_EMULATOR_HOST.
//
//   npm --prefix functions run seed:matches
//   (or) FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099 node functions/test-support/seed-matches.mjs
//
// Kickoff times are relative to now, so the countdowns are meaningful whenever you run it:
// one LIVE match, upcoming matches later today, tomorrow and the day after, and one completed.
// Every fixture ID starts with `sample_` and every stage says "(Sample)".
// Running it again replaces the sample fixtures and leaves any other match untouched.
import { requireEmulators } from "./requireEmulators.mjs";
import { initializeApp } from "firebase-admin/app";
import { getFirestore, Timestamp } from "firebase-admin/firestore";

const DEFAULT_EMULATOR_PROJECT = "demo-urja-functions";

requireEmulators("seed-matches");

const projectId = process.env.GCLOUD_PROJECT ?? DEFAULT_EMULATOR_PROJECT;
const firestore = getFirestore(initializeApp({ projectId }));

const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const now = Date.now();

// Day 1 is the day the script runs, in IST (the fest's time zone).
const IST_OFFSET = 330 * MINUTE;
const istMidnight = (millis) => {
  const ist = millis + IST_OFFSET;
  return ist - (ist % (24 * HOUR)) - IST_OFFSET;
};
const day1 = istMidnight(now);

function dayNumberOf(millis) {
  return Math.floor((istMidnight(millis) - day1) / (24 * HOUR)) + 1;
}

function dayLabelOf(millis) {
  const date = new Date(millis + IST_OFFSET);
  const month = date.toLocaleString("en-GB", { month: "short", timeZone: "UTC" });
  return `Day ${dayNumberOf(millis)} · ${date.getUTCDate()} ${month}`;
}

function timeLabelOf(millis) {
  const date = new Date(millis + IST_OFFSET);
  const hours = date.getUTCHours();
  const minutes = String(date.getUTCMinutes()).padStart(2, "0");
  const hour12 = String(((hours + 11) % 12) + 1).padStart(2, "0");
  return `${hour12}:${minutes} ${hours < 12 ? "AM" : "PM"} IST`;
}

function bonusQuestions(prefix, margins, performers) {
  return [
    {
      id: `q_${prefix}_margin`,
      kind: "WINNING_MARGIN",
      prompt: "Winning Margin",
      pointsReward: 150,
      options: margins,
    },
    {
      id: `q_${prefix}_top`,
      kind: "TOP_PERFORMER",
      prompt: "Top Performer / MVP",
      pointsReward: 200,
      options: performers,
    },
  ];
}

function fixture({ id, kickoffAt, status, ...rest }) {
  const base = {
    dayNumber: dayNumberOf(kickoffAt),
    dayLabel: dayLabelOf(kickoffAt),
    startTimeLabel: timeLabelOf(kickoffAt),
    // Fallback labels for older app builds; current builds derive them from kickoffAt.
    countdownLabel: status === "LIVE" ? "LIVE NOW" : status === "COMPLETED" ? "COMPLETED" : "Upcoming",
    lockedAtLabel: status === "UPCOMING" ? null : `Locked at ${timeLabelOf(kickoffAt).replace(" IST", "")}`,
    kickoffAt: Timestamp.fromMillis(kickoffAt),
    status,
    isStreamed: false,
    streamChannel: "",
    streamViewers: 0,
    scoreA: "—",
    scoreB: "—",
    ...rest,
  };
  return [id, base];
}

const fixtures = [
  fixture({
    id: "sample_cricket_live",
    kickoffAt: now - 45 * MINUTE,
    status: "LIVE",
    sport: "Cricket",
    stage: "Quarter-Final 1 (Sample)",
    clockOrDetail: "12.2 Ov • Sample live score",
    venueId: "v_cricket",
    venueName: "Main Cricket Stadium",
    teamA: "Sample College A",
    teamAShort: "SCA",
    teamB: "Sample College B",
    teamBShort: "SCB",
    scoreA: "98/3",
    scoreB: "—",
    isStreamed: true,
    streamChannel: "URJA TV 1 · Sample Feed",
    streamViewers: 120,
    bonusQuestions: bonusQuestions("s_cric", ["1–15 runs", "16–30 runs", "Wickets / Last-over"], [
      "Sample Player A1",
      "Sample Player B1",
    ]),
  }),
  fixture({
    id: "sample_football_soon",
    kickoffAt: now + 2 * HOUR + 15 * MINUTE,
    status: "UPCOMING",
    sport: "Football",
    stage: "Group Stage (Sample)",
    clockOrDetail: "Kick-off at the turf oval",
    venueId: "v_track",
    venueName: "Synthetic Athletics & Turf Oval",
    teamA: "Sample College C",
    teamAShort: "SCC",
    teamB: "Sample College D",
    teamBShort: "SCD",
    bonusQuestions: bonusQuestions("s_foot", ["1 Goal", "2 Goals", "3+ Goals"], [
      "Sample Player C1",
      "Sample Player D1",
    ]),
  }),
  fixture({
    id: "sample_basketball_tomorrow",
    // 11:00 AM IST tomorrow (day1 is IST midnight as epoch millis).
    kickoffAt: day1 + 24 * HOUR + 11 * HOUR,
    status: "UPCOMING",
    sport: "Basketball",
    stage: "Semi-Final 1 (Sample)",
    clockOrDetail: "Indoor court",
    venueId: "v_bball",
    venueName: "Indoor Basketball Arena",
    teamA: "Sample College A",
    teamAShort: "SCA",
    teamB: "Sample College D",
    teamBShort: "SCD",
    bonusQuestions: bonusQuestions("s_bball", ["1–5 pts", "6–10 pts", "11+ pts"], [
      "Sample Player A2",
      "Sample Player D2",
    ]),
  }),
  fixture({
    id: "sample_kabaddi_day3",
    kickoffAt: day1 + 2 * 24 * HOUR + 16 * HOUR,
    status: "UPCOMING",
    sport: "Kabaddi",
    stage: "Final (Sample)",
    clockOrDetail: "Akhada mat 1",
    venueId: "v_akhada",
    venueName: "Traditional Akhada Arena",
    teamA: "Sample College B",
    teamAShort: "SCB",
    teamB: "Sample College C",
    teamBShort: "SCC",
    bonusQuestions: bonusQuestions("s_kab", ["1–5 pts", "6–10 pts", "11+ pts"], [
      "Sample Raider B1",
      "Sample Raider C1",
    ]),
  }),
  fixture({
    id: "sample_hockey_done",
    kickoffAt: now - 5 * HOUR,
    status: "COMPLETED",
    sport: "Hockey",
    stage: "Quarter-Final 2 (Sample)",
    clockOrDetail: "Sample College A won • Final result official",
    venueId: "v_track",
    venueName: "Synthetic Athletics & Turf Oval",
    teamA: "Sample College A",
    teamAShort: "SCA",
    teamB: "Sample College C",
    teamBShort: "SCC",
    scoreA: "3",
    scoreB: "1",
    officialWinner: "Sample College A",
    officialBonusAnswers: { q_s_hock_margin: "2 Goals", q_s_hock_top: "Sample Player A3" },
    bonusQuestions: bonusQuestions("s_hock", ["1 Goal", "2 Goals", "3+ Goals"], [
      "Sample Player A3",
      "Sample Player C3",
    ]).map((question) => ({
      ...question,
      officialAnswer: question.kind === "WINNING_MARGIN" ? "2 Goals" : "Sample Player A3",
    })),
  }),
];

const existing = await firestore.collection("matches").get();
const batch = firestore.batch();
for (const document of existing.docs) {
  if (document.id.startsWith("sample_")) batch.delete(document.ref);
}
for (const [id, data] of fixtures) {
  batch.set(firestore.collection("matches").doc(id), data);
}
await batch.commit();

console.log(`seed-matches: wrote ${fixtures.length} sample fixtures to ${process.env.FIRESTORE_EMULATOR_HOST} (${projectId}).`);
for (const [id, data] of fixtures) {
  console.log(`  ${id.padEnd(28)} ${data.status.padEnd(9)} ${data.dayLabel} ${data.startTimeLabel}`);
}
