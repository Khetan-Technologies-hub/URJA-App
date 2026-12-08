#!/usr/bin/env node
// Makes the first URJA Admin owner. Run once.
//
//   Emulator (default):  npm --prefix functions run build
//                        FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099 \
//                          node functions/scripts/bootstrap-owner.mjs owner@example.test
//   Production (Manager only):
//                        node functions/scripts/bootstrap-owner.mjs owner@example.com --production --project <id>
//
// The account must have signed in once. The script refuses if any active owner already exists.
import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";

const DEFAULT_EMULATOR_PROJECT = "demo-urja-functions";

function fail(message) {
  console.error(`bootstrap-owner: ${message}`);
  process.exit(1);
}

const args = process.argv.slice(2);
const production = args.includes("--production");
const projectIndex = args.indexOf("--project");
const projectArg = projectIndex >= 0 ? args[projectIndex + 1] : undefined;
const email = args.find(
  (arg, index) => !arg.startsWith("--") && (projectIndex < 0 || index !== projectIndex + 1),
);

if (!email) fail("Usage: bootstrap-owner.mjs <email> [--production --project <id>]");

const usesEmulator =
  Boolean(process.env.FIRESTORE_EMULATOR_HOST) && Boolean(process.env.FIREBASE_AUTH_EMULATOR_HOST);

if (production) {
  if (process.env.FIRESTORE_EMULATOR_HOST || process.env.FIREBASE_AUTH_EMULATOR_HOST) {
    fail("--production was given but emulator hosts are set. Unset them first.");
  }
  if (!projectArg) fail("--production needs --project <id>.");
} else if (!usesEmulator) {
  fail(
    "Refusing to run without FIRESTORE_EMULATOR_HOST and FIREBASE_AUTH_EMULATOR_HOST. " +
      "Production needs --production and is run by the Manager only.",
  );
}

let bootstrapOwner;
try {
  ({ bootstrapOwner } = await import("../lib/src/admin.js"));
} catch {
  fail("Build the functions first: npm --prefix functions run build");
}

const app = initializeApp({ projectId: projectArg ?? DEFAULT_EMULATOR_PROJECT });
try {
  const result = await bootstrapOwner(getFirestore(app), getAuth(app), {
    email,
    isSample: !production,
  });
  console.log(`bootstrap-owner: ${result.uid} is now an owner. They must refresh their ID token.`);
} catch (error) {
  fail(error instanceof Error ? error.message : String(error));
}
process.exit(0);
