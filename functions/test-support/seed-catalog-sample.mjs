#!/usr/bin/env node
// Seeds the app's SAMPLE fest catalogue into the local Firestore emulator (#96): the demo sports,
// events, colleges, teams and venues from `DemoUrjaRepository`, so URJA Admin and the Users app can
// be tried before organisers enter real data. Local-emulator test helper
// only (#159): it refuses to run without FIRESTORE_EMULATOR_HOST and FIREBASE_AUTH_EMULATOR_HOST.
//
//   npm --prefix functions run seed:catalog
//   (or) FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099 node functions/test-support/seed-catalog-sample.mjs
//
// Every document is `isSample: true` and `published: true`. Sport IDs match the venue check-in
// sample seed (#85).
// Teams come from the demo matches' team names; the demo football fixtures have no event, so they
// have no teams. Coordinates are the demo labels, not surveyed points. Running it again overwrites
// the same documents. Sports get the test scoring definitions from `test/fixtures/scoring.ts`.
import { requireEmulators } from "./requireEmulators.mjs";
import { initializeApp } from "firebase-admin/app";
import { FieldValue, getFirestore } from "firebase-admin/firestore";

const DEFAULT_EMULATOR_PROJECT = "demo-urja-functions";

requireEmulators("seed-catalog-sample");

// Test scoring definitions, never shipped (build first: `npm run build`).
const { SCORING_FIXTURES } = await import("../lib/test/fixtures/scoring.js");

const projectId = process.env.GCLOUD_PROJECT ?? DEFAULT_EMULATOR_PROJECT;
const firestore = getFirestore(initializeApp({ projectId }));

const SEED_ACTOR = "seed-catalog-script";

function coordinatesLabel(lat, lng) {
  return `${Math.abs(lat).toFixed(4)}° ${lat < 0 ? "S" : "N"}, ${Math.abs(lng).toFixed(4)}° ${lng < 0 ? "W" : "E"}`;
}

const sports = [
  ["cricket", "Cricket", "MODERN", "UDAAN", "cricket"],
  ["kabaddi", "Kabaddi", "TRADITIONAL", "VIRASAT", "kabaddi"],
  ["archery", "Archery", "TRADITIONAL", "AADI", "archery"],
  ["chess", "Chess", "MODERN", "VIJAY", "chess"],
  ["wrestling", "Wrestling", "TRADITIONAL", "AADI", "wrestling"],
  ["hockey", "Hockey", "TRADITIONAL", "VIRASAT", "hockey"],
  ["basketball", "Basketball", "MODERN", "UDAAN", "basketball"],
  ["football", "Football", "MODERN", "UDAAN", "football"],
  ["athletics", "Athletics", "MODERN", "VIJAY", "athletics"],
  ["kho_kho", "Kho-Kho", "TRADITIONAL", "VIRASAT", "khokho"],
  ["badminton", "Badminton", "MODERN", "UDAAN", "badminton"],
].map(([id, name, category, eraLink, iconKey]) => ({
  id,
  name,
  category,
  eraLink,
  iconKey,
  predictionsEnabled: true,
  checkInEnabled: true,
  // Starter scoring buttons (#114); sports without a preset (archery, athletics) start unset.
  scoring: SCORING_FIXTURES[id] ?? null,
}));

const venues = [
  ["v_cricket", "Main Cricket Stadium", "North Sports Complex", 30.3564, 76.3647, ["Cricket", "Opening Ceremony"], 4500],
  ["v_akhada", "Akhada & Mat Arena", "Central Heritage Plaza", 30.3548, 76.3659, ["Kabaddi", "Kushti / Wrestling", "Mallakhamb"], 2200],
  ["v_bball", "Floodlit Basketball Courts", "West Arena Block", 30.3539, 76.3632, ["Basketball", "Badminton Annex"], 1400],
  ["v_track", "Synthetic Athletics & Turf Oval", "East Stadium Oval", 30.3555, 76.3681, ["Hockey", "Football", "Javelin & Track", "Kho-Kho"], 3200],
  ["v_chess", "Grandmaster Hall", "Main Auditorium Wing", 30.3542, 76.3644, ["Chess / Chaturanga"], 650],
  ["v_archery", "Dhanurvidya Range Lawn", "South Practice Fields", 30.3512, 76.3668, ["Archery"], 400],
].map(([id, name, campusZone, lat, lng, sportsHosted, capacity]) => ({
  id,
  name,
  campusZone,
  lat,
  lng,
  coordinatesLabel: coordinatesLabel(lat, lng),
  addressText: `${campusZone}, URJA campus (sample address)`,
  mapsUrl: null,
  sportsHosted,
  capacity,
  photoUrl: null,
}));

const colleges = [
  ["col_tiet", "TIET Patiala", "TIET", "Patiala"],
  ["col_pec", "PEC Chandigarh", "PEC", "Chandigarh"],
  ["col_nitj", "NIT Jalandhar", "NITJ", "Jalandhar"],
  ["col_iitr", "IIT Ropar", "IITR", "Ropar"],
  ["col_bits", "BITS Pilani", "BITS", "Pilani"],
  ["col_dtu", "DTU Delhi", "DTU", "Delhi"],
  ["col_nsut", "NSUT Delhi", "NSUT", "Delhi"],
  ["col_lnmiit", "LNMIIT Jaipur", "LNMIIT", "Jaipur"],
  ["col_nitk", "NIT Kurukshetra", "NITK", "Kurukshetra"],
  ["col_iitm", "IIT Mandi", "IITM", "Mandi"],
].map(([id, name, shortName, city]) => ({
  id,
  name,
  shortName,
  city,
  emailDomains: [],
  logoUrl: null,
}));

const venueName = Object.fromEntries(venues.map((venue) => [venue.id, venue.name]));

const events = [
  ["ev_kabaddi", "Virasat Floodlit Kabaddi", "kabaddi", "TRADITIONAL", "VIRASAT", "7-a-side standard mat rules • 30s raid clock • Do-or-Die & Super Tackle active.", 7, 12, "19–21 Feb · 05:30 PM", "v_akhada", "₹45,000 + Belts", 11, 12],
  ["ev_khokho", "Kho-Kho Sprint Cup", "kho_kho", "TRADITIONAL", "VIRASAT", "9 active players + 3 subs • Two 9-minute chase turns per innings.", 9, 12, "20–21 Feb · 11:00 AM", "v_track", "₹32,000 + Trophy", 9, 12],
  ["ev_archery", "Dhanurvidya Archery Open", "archery", "TRADITIONAL", "AADI", "30m Indian Round & 50m Recurve individual ranking + knockout bracket.", 1, 1, "19 Feb · 10:30 AM", "v_archery", "₹25,000 + Medals", 26, 32],
  ["ev_wrestling", "Malla-Yuddha Wrestling Bout", "wrestling", "TRADITIONAL", "AADI", "Individual weight-class freestyle bouts • Two 3-minute periods.", 1, 1, "20 Feb · 03:00 PM", "v_akhada", "₹30,000 + Gada", 19, 24],
  ["ev_hockey", "Golden Era Hockey Classic", "hockey", "TRADITIONAL", "VIRASAT", "11-a-side turf classic • Four 15-minute quarters • Shootout on knockout tie.", 11, 16, "19–21 Feb · 08:30 AM", "v_track", "₹50,000 + Cup", 7, 8],
  ["ev_cricket", "URJA T20 Premier Cup", "cricket", "MODERN", "UDAAN", "White-ball T20 knockout • 6-over powerplay • Super Over on tie.", 11, 15, "19–21 Feb · 09:00 AM", "v_cricket", "₹60,000 + Trophy", 14, 16],
  ["ev_basketball", "Udaan Night Basketball", "basketball", "MODERN", "UDAAN", "FIBA 4×10 minute quarters under LED floodlights • 24s shot clock.", 5, 12, "19–21 Feb · 06:30 PM", "v_bball", "₹40,000 + Trophy", 15, 16],
  ["ev_chess", "Chaturanga → Gukesh Blitz", "chess", "MODERN", "VIJAY", "4-board inter-college squad or solo entry • 5+3 FIDE Blitz clocks.", 1, 4, "20 Feb · 11:00 AM", "v_chess", "₹30,000 + Boards", 54, 64],
  ["ev_athletics", "Vijay Track & Javelin Meet", "athletics", "MODERN", "VIJAY", "100m, 400m, 4×400m Relay & Javelin Throw on synthetic 8-lane track.", 1, 4, "20–21 Feb · 08:00 AM", "v_track", "₹50,000 + Spikes", 68, 80],
].map(
  ([id, name, sportId, category, eraLink, rulesSummary, minTeamSize, maxTeamSize, scheduleLabel, venueId, prizePool, slotsTaken, maxSlots]) => ({
    id,
    name,
    sportId,
    category,
    eraLink,
    rulesSummary,
    minTeamSize,
    maxTeamSize,
    scheduleLabel,
    venueId,
    venueName: venueName[venueId],
    prizePool,
    // Sample counts from the demo. Real counts come from registrations (#110).
    slotsTaken,
    maxSlots,
    registrationOpen: true,
    registrationOpensAt: null,
    registrationClosesAt: null,
    eligibility: null,
  }),
);

const collegeById = Object.fromEntries(colleges.map((college) => [college.id, college]));

// The two sides of each demo match that belongs to an event.
const teams = [
  ["ev_cricket", "col_tiet"],
  ["ev_cricket", "col_pec"],
  ["ev_kabaddi", "col_nitj"],
  ["ev_kabaddi", "col_dtu"],
  ["ev_basketball", "col_tiet"],
  ["ev_basketball", "col_iitr"],
  ["ev_chess", "col_lnmiit"],
  ["ev_chess", "col_pec"],
  ["ev_khokho", "col_tiet"],
  ["ev_khokho", "col_nitk"],
  ["ev_hockey", "col_tiet"],
  ["ev_hockey", "col_nitk"],
].map(([eventId, collegeId]) => ({
  id: `team_${eventId.replace(/^ev_/, "")}_${collegeId.replace(/^col_/, "")}`,
  eventId,
  collegeId,
  name: collegeById[collegeId].name,
  shortName: collegeById[collegeId].shortName,
  players: [],
  registrationId: null,
}));

const catalogue = { sports, venues, colleges, events, teams };

const batch = firestore.batch();
const now = FieldValue.serverTimestamp();
let count = 0;
for (const [collection, documents] of Object.entries(catalogue)) {
  documents.forEach(({ id, ...fields }, index) => {
    batch.set(firestore.collection(collection).doc(id), {
      ...fields,
      isSample: true,
      published: true,
      sortOrder: (index + 1) * 10,
      createdAt: now,
      updatedAt: now,
      updatedBy: SEED_ACTOR,
    });
    count += 1;
  });
}
await batch.commit();

console.log(
  `seed-catalog-sample: wrote ${count} SAMPLE documents to ${projectId}: ` +
    Object.entries(catalogue)
      .map(([collection, documents]) => `${documents.length} ${collection}`)
      .join(", ") +
    ".",
);
