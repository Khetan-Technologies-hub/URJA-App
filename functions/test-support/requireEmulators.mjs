// Local-emulator test helpers only (Decision 5, #159): every seed script calls this before it
// touches Firestore, so a seed can never reach production. Both emulator addresses must be set,
// as `firebase emulators:exec --only firestore,auth` does.
const REQUIRED = ["FIRESTORE_EMULATOR_HOST", "FIREBASE_AUTH_EMULATOR_HOST"];

export function requireEmulators(scriptName) {
  const missing = REQUIRED.filter((name) => !process.env[name]);
  if (missing.length) {
    for (const name of missing) {
      console.error(`${scriptName}: ${name} is not set. This script only seeds the local emulators.`);
    }
    process.exit(1);
  }
}
