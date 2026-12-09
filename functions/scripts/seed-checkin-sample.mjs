#!/usr/bin/env node
// Seeds SAMPLE venue check-in settings into the local Firestore emulator (#85), so the check-in
// callables can be tried before the organiser dashboard exists. Emulator only: it refuses to run
// without FIRESTORE_EMULATOR_HOST, so it can never touch production.
//
//   npm --prefix functions run seed:checkins
//   (or) FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 node functions/scripts/seed-checkin-sample.mjs
//
// It writes `checkInSites/{sportId}` for each sample sport, with a `note` marking the values as
// sample, and sets `sportId` on the matching fixtures in `matches/*`: the `sample_*` fixtures from
// `seed:matches` and the app's demo match IDs, where those documents exist. Run `seed:matches`
// first. Running it again overwrites the same documents.
import { initializeApp } from "firebase-admin/app";
import { FieldValue, getFirestore } from "firebase-admin/firestore";

const DEFAULT_EMULATOR_PROJECT = "demo-urja-functions";

if (!process.env.FIRESTORE_EMULATOR_HOST) {
  console.error(
    "seed-checkin-sample: FIRESTORE_EMULATOR_HOST is not set. This script only seeds the emulator.",
  );
  process.exit(1);
}

const projectId = process.env.GCLOUD_PROJECT ?? DEFAULT_EMULATOR_PROJECT;
const firestore = getFirestore(initializeApp({ projectId }));

const NOTE = "SAMPLE coordinates for emulator testing only. Not a real venue.";

// Sample coordinates around one campus point. Real values come from the organiser dashboard.
const sites = {
  cricket: { lat: 30.3398, lng: 76.3869, radiusMeters: 300, minStayMinutes: 2 },
  football: { lat: 30.3412, lng: 76.3851, radiusMeters: 250, minStayMinutes: 2 },
  basketball: { lat: 30.3405, lng: 76.3880, radiusMeters: 100, minStayMinutes: 2 },
  kabaddi: { lat: 30.3391, lng: 76.3858, radiusMeters: 100, minStayMinutes: 2 },
  hockey: { lat: 30.3412, lng: 76.3851, radiusMeters: 250, minStayMinutes: 2 },
  chess: { lat: 30.3400, lng: 76.3875, radiusMeters: 50, minStayMinutes: 0 },
  kho_kho: { lat: 30.3391, lng: 76.3858, radiusMeters: 100, minStayMinutes: 2 },
};

const matchSports = {
  // seed:matches fixtures
  sample_cricket_live: "cricket",
  sample_football_soon: "football",
  sample_basketball_tomorrow: "basketball",
  sample_kabaddi_day3: "kabaddi",
  sample_hockey_done: "hockey",
  // The app's demo match IDs
  m_cric_live: "cricket",
  m_kab_live: "kabaddi",
  m_bball_up: "basketball",
  m_foot_up: "football",
  m_chess_up: "chess",
  m_khokho_up: "kho_kho",
  m_hockey_done: "hockey",
  m_foot_done: "football",
};

const batch = firestore.batch();
for (const [sportId, site] of Object.entries(sites)) {
  batch.set(firestore.collection("checkInSites").doc(sportId), {
    ...site,
    note: NOTE,
    // Sample sites never open check-in in a production project (#103).
    isSample: true,
    updatedAt: FieldValue.serverTimestamp(),
  });
}

const tagged = [];
for (const [matchId, sportId] of Object.entries(matchSports)) {
  const ref = firestore.collection("matches").doc(matchId);
  if ((await ref.get()).exists) {
    batch.update(ref, { sportId });
    tagged.push(`  ${matchId.padEnd(28)} -> ${sportId}`);
  }
}
await batch.commit();

console.log(
  `seed-checkin-sample: wrote ${Object.keys(sites).length} sample check-in sites to ` +
    `${process.env.FIRESTORE_EMULATOR_HOST} (${projectId}).`,
);
console.log(tagged.length ? `Tagged ${tagged.length} matches:\n${tagged.join("\n")}` : "No matches to tag; run seed:matches first.");
