#!/usr/bin/env node
// Seeds the app's SAMPLE fest settings and editorial content into the local Firestore emulator
// (#106): festConfig/current, the four era hero cards, and the demo heritage sports, legends, past
// editions, UDAAN milestones and future champions from `DemoUrjaRepository` (copied into
// `sample-content.json`). Emulator only: it refuses to run without FIRESTORE_EMULATOR_HOST.
//
//   npm --prefix functions run seed:content
//
// Every document is `isSample: true` and `published: true`, and marked fact-checked by the seed so
// the Users app can show it. Real content must be entered and fact-checked through URJA Admin.
// The era cards' check-in rewards are all +150, the real rule; the old hard-coded cards promised
// +100…+300. Running it again overwrites the same documents.
import { readFileSync } from "node:fs";
import { initializeApp } from "firebase-admin/app";
import { FieldValue, Timestamp, getFirestore } from "firebase-admin/firestore";

if (!process.env.FIRESTORE_EMULATOR_HOST) {
  console.error("seed-content-sample: FIRESTORE_EMULATOR_HOST is not set. This script only seeds the emulator.");
  process.exit(1);
}

const projectId = process.env.GCLOUD_PROJECT ?? "demo-urja-functions";
const firestore = getFirestore(initializeApp({ projectId }));
const SEED_EDITOR = "seed-content-script";
const SEED_CHECKER = "seed-content-fact-check";

const demo = JSON.parse(readFileSync(new URL("./sample-content.json", import.meta.url), "utf8"));

// Catalogue IDs from seed-catalog-sample.mjs.
const SPORT_IDS = ["cricket", "kabaddi", "archery", "chess", "wrestling", "hockey", "basketball", "football", "athletics", "kho_kho", "badminton"];
const COLLEGE_IDS = {
  "TIET Patiala": "col_tiet", "PEC Chandigarh": "col_pec", "NIT Jalandhar": "col_nitj", "IIT Ropar": "col_iitr",
  "BITS Pilani": "col_bits", "DTU Delhi": "col_dtu", "NSUT Delhi": "col_nsut", "LNMIIT Jaipur": "col_lnmiit",
  "NIT Kurukshetra": "col_nitk", "IIT Mandi": "col_iitm",
};

function sportIdFor(name) {
  const id = name.trim().toLowerCase().replace(/[\s-]+/g, "_");
  return SPORT_IDS.includes(id) ? id : null;
}

const festConfig = [{
  id: "current",
  editionLabel: "11TH EDITION • TIET",
  hostInstitution: "Thapar Institute of Engineering & Technology, Patiala",
  festStartAt: Timestamp.fromDate(new Date("2027-02-18T18:00:00+05:30")),
  festEndAt: Timestamp.fromDate(new Date("2027-02-22T23:59:59+05:30")),
  timezone: "Asia/Kolkata",
  days: [
    { dayNumber: 1, date: "2027-02-18", era: "AADI" },
    { dayNumber: 2, date: "2027-02-19", era: "VIRASAT" },
    { dayNumber: 3, date: "2027-02-20", era: "UDAAN" },
    { dayNumber: 4, date: "2027-02-21", era: "VIJAY" },
    { dayNumber: 5, date: "2027-02-22", era: "VIJAY" },
  ],
  minAppVersion: null,
}];

const hero = (id, heroTitle, heroVenueText, heroKickoffText, primaryCta) => ({
  id, heroTitle, heroMatchId: null, heroVenueText, heroKickoffText, primaryCta, rewardText: "+150 Check-In", keyMoments: [],
});
const eraContent = [
  hero("aadi", "Opening Ceremony:\nThe Torch of Aadi", "Main Athletics Track", "Feb 18, 06:00 PM", "TICKET"),
  hero("virasat", "Kabaddi Nationals:\nLegacy on the Mat", "Main Cricket Oval", "Feb 19, 05:00 PM", "TICKET"),
  hero("udaan", "Live Tonight:\nUDAAN Kickoff", "Indoor Complex", "Feb 20, 07:00 PM", "WATCH_LIVE"),
  hero("vijay", "Finals:\nVijay Showdown", "Main Stadium", "Feb 22, 06:30 PM", "PREDICT"),
];

const heritageSports = demo.heritageSports.map(({ linkedSportName, ...sport }) => ({
  ...sport,
  linkedSportId: sportIdFor(linkedSportName),
}));
const legends = demo.legends.map((legend) => ({ ...legend, imageUrl: null, era: null }));
const pastEditions = demo.pastEditions.map(({ championCollege, runnerUpCollege, ...edition }) => ({
  id: String(edition.year),
  ...edition,
  championCollegeId: COLLEGE_IDS[championCollege] ?? null,
  runnerUpCollegeId: COLLEGE_IDS[runnerUpCollege] ?? null,
}));

const content = {
  festConfig,
  eraContent,
  heritageSports,
  legends,
  pastEditions,
  udaanMilestones: demo.udaanMilestones,
  futureChampions: demo.futureChampions,
};

const batch = firestore.batch();
const now = FieldValue.serverTimestamp();
let count = 0;
for (const [collection, documents] of Object.entries(content)) {
  documents.forEach(({ id, ...fields }, index) => {
    batch.set(firestore.collection(collection).doc(id), {
      ...fields,
      isSample: true,
      published: true,
      sortOrder: (index + 1) * 10,
      contentEditedBy: SEED_EDITOR,
      contentVersion: 1,
      factCheckedBy: SEED_CHECKER,
      factCheckedAt: now,
      createdAt: now,
      updatedAt: now,
      updatedBy: SEED_EDITOR,
    });
    count += 1;
  });
}
await batch.commit();
console.log(
  `seed-content-sample: wrote ${count} SAMPLE documents to ${projectId}: ` +
    Object.entries(content).map(([name, documents]) => `${documents.length} ${name}`).join(", ") + ".",
);
