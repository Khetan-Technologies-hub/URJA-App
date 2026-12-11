import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { readdirSync } from "node:fs";
import { after, before, test } from "node:test";
import { fileURLToPath } from "node:url";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, type Firestore } from "firebase-admin/firestore";

// Decision 5 (#156, #159): the seed scripts are local-emulator test helpers only. Each refuses to run,
// and writes nothing, unless both emulator addresses are set.
const projectId = "demo-urja-functions";
const supportDir = new URL("../../test-support/", import.meta.url);
const SCRIPTS = readdirSync(supportDir).filter((name) => /^seed-.*\.mjs$/.test(name)).sort();
const EMULATOR_VARS = ["FIRESTORE_EMULATOR_HOST", "FIREBASE_AUTH_EMULATOR_HOST"] as const;
const SEEDED_COLLECTIONS = ["matches", "checkInSites", "sports", "events", "colleges", "teams", "venues", "festConfig", "eraContent", "legends"];

let app: App;
let firestore: Firestore;

before(() => {
  app = initializeApp({ projectId }, "seed-scripts-tests");
  firestore = getFirestore(app);
});

after(async () => {
  await deleteApp(app);
});

test("every seed script lives in test-support", () => {
  assert.deepEqual(SCRIPTS, ["seed-catalog-sample.mjs", "seed-checkin-sample.mjs", "seed-content-sample.mjs", "seed-matches.mjs"]);
});

test("each seed script refuses to run without either emulator address and writes nothing", async () => {
  for (const name of SEEDED_COLLECTIONS) await firestore.recursiveDelete(firestore.collection(name));
  for (const script of SCRIPTS) {
    for (const missing of EMULATOR_VARS) {
      const env: NodeJS.ProcessEnv = { ...process.env, GCLOUD_PROJECT: projectId };
      delete env[missing];
      const run = spawnSync(process.execPath, [fileURLToPath(new URL(script, supportDir))], { env, encoding: "utf8" });
      assert.equal(run.status, 1, `${script} without ${missing}: ${run.stderr}`);
      assert.match(run.stderr, new RegExp(`${missing} is not set`), `${script} without ${missing}`);
    }
  }
  for (const name of SEEDED_COLLECTIONS) {
    assert.equal((await firestore.collection(name).get()).size, 0, `${name} stays empty`);
  }
});
