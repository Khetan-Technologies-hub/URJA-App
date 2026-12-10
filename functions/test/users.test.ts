import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getAuth, type Auth } from "firebase-admin/auth";
import { getFirestore, type Firestore } from "firebase-admin/firestore";

/*
 * Firestore rules for `users/{uid}` (#105 follow-up): an athlete writes only their own profile,
 * and `collegeId`, which groups the college leaderboard, must be empty, "other" or a published
 * college. The requests go through the emulator's REST API with a real ID token, as the app's do.
 */

const projectId = "demo-urja-functions";
const password = "test-password";
const ATHLETE = "athlete@example.test";
const OTHER_ATHLETE = "other-athlete@example.test";

let app: App;
let firestore: Firestore;
let auth: Auth;
let authHost: string;
let base: string;

async function signIn(email: string): Promise<{ uid: string; idToken: string }> {
  const response = await fetch(
    `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email, password, returnSecureToken: true }),
    },
  );
  const body = (await response.json()) as { idToken?: string; localId?: string };
  assert.ok(response.ok && body.idToken && body.localId);
  return { uid: body.localId, idToken: body.idToken };
}

type Value = string | number | boolean | null;

function toFields(data: Record<string, Value>) {
  return Object.fromEntries(
    Object.entries(data).map(([key, value]) => [
      key,
      value === null
        ? { nullValue: null }
        : typeof value === "string"
          ? { stringValue: value }
          : typeof value === "boolean"
            ? { booleanValue: value }
            : { integerValue: String(value) },
    ]),
  );
}

/** Writes the whole profile as the app does (`set` without merge); returns the HTTP status. */
async function writeProfile(
  session: { idToken: string },
  uid: string,
  data: Record<string, Value>,
): Promise<number> {
  const response = await fetch(`${base}/users/${uid}`, {
    method: "PATCH",
    headers: { Authorization: `Bearer ${session.idToken}`, "Content-Type": "application/json" },
    body: JSON.stringify({ fields: toFields(data) }),
  });
  return response.status;
}

const profile = (collegeId?: Value) => ({
  uid: "set-below",
  name: "Athlete",
  college: "Thapar Institute",
  rollNumber: "R123",
  profileComplete: true,
  ...(collegeId === undefined ? {} : { collegeId }),
});

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore and Auth emulators.");
  }
  authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
  base = `http://${process.env.FIRESTORE_EMULATOR_HOST}/v1/projects/${projectId}/databases/(default)/documents`;
  app = initializeApp({ projectId }, "users-tests");
  firestore = getFirestore(app);
  auth = getAuth(app);
});

beforeEach(async () => {
  for (const name of ["users", "colleges"]) {
    const existing = await firestore.collection(name).listDocuments();
    await Promise.all(existing.map((document) => firestore.recursiveDelete(document)));
  }
  assert.ok((await fetch(`http://${authHost}/emulator/v1/projects/${projectId}/accounts`, { method: "DELETE" })).ok);
  for (const email of [ATHLETE, OTHER_ATHLETE]) await auth.createUser({ email, password });
  await firestore.collection("colleges").doc("col_tiet").set({ name: "Thapar Institute", published: true });
  await firestore.collection("colleges").doc("col_draft").set({ name: "Draft College", published: false });
});

after(async () => {
  await deleteApp(app);
});

test("an athlete saves a profile with no college, an empty one, Other, or a published college", async () => {
  const athlete = await signIn(ATHLETE);
  for (const collegeId of [undefined, "", "other", "col_tiet"]) {
    assert.equal(
      await writeProfile(athlete, athlete.uid, { ...profile(collegeId), uid: athlete.uid }),
      200,
      `collegeId ${JSON.stringify(collegeId)}`,
    );
  }
  const stored = (await firestore.collection("users").doc(athlete.uid).get()).data();
  assert.equal(stored?.collegeId, "col_tiet");
});

test("a draft, unknown, malformed or non-string collegeId is refused", async () => {
  const athlete = await signIn(ATHLETE);
  for (const collegeId of ["col_draft", "col_nope", "Col_TIET", "../colleges/col_tiet", "x".repeat(129), 7, true]) {
    assert.equal(
      await writeProfile(athlete, athlete.uid, { ...profile(collegeId), uid: athlete.uid }),
      403,
      `collegeId ${JSON.stringify(collegeId)}`,
    );
  }
  assert.equal((await firestore.collection("users").doc(athlete.uid).get()).exists, false);
});

test("an existing profile can't move to a draft, unknown, malformed or non-string collegeId", async () => {
  const athlete = await signIn(ATHLETE);
  assert.equal(await writeProfile(athlete, athlete.uid, { ...profile("col_tiet"), uid: athlete.uid }), 200);
  for (const collegeId of ["col_draft", "col_nope", "Col_TIET", "x".repeat(129), 7, null]) {
    assert.equal(
      await writeProfile(athlete, athlete.uid, { ...profile(collegeId), uid: athlete.uid }),
      403,
      `collegeId ${JSON.stringify(collegeId)}`,
    );
  }
  assert.equal((await firestore.collection("users").doc(athlete.uid).get()).data()?.collegeId, "col_tiet");
});

test("a null collegeId is refused even when the stored profile has none", async () => {
  const athlete = await signIn(ATHLETE);
  assert.equal(await writeProfile(athlete, athlete.uid, { ...profile(), uid: athlete.uid }), 200);
  assert.equal(await writeProfile(athlete, athlete.uid, { ...profile(null), uid: athlete.uid }), 403);
});

test("a college unpublished later doesn't lock its athletes out, but nobody can move to it", async () => {
  const athlete = await signIn(ATHLETE);
  const otherAthlete = await signIn(OTHER_ATHLETE);
  assert.equal(await writeProfile(athlete, athlete.uid, { ...profile("col_tiet"), uid: athlete.uid }), 200);
  await firestore.collection("colleges").doc("col_tiet").update({ published: false });

  // The athlete still edits their profile with the same college.
  assert.equal(
    await writeProfile(athlete, athlete.uid, { ...profile("col_tiet"), uid: athlete.uid, branch: "CSE" }),
    200,
  );
  // A new pick of the unpublished college is refused.
  assert.equal(
    await writeProfile(otherAthlete, otherAthlete.uid, { ...profile("col_tiet"), uid: otherAthlete.uid }),
    403,
  );
});

test("an athlete reads, writes and deletes only their own profile", async () => {
  const athlete = await signIn(ATHLETE);
  const otherAthlete = await signIn(OTHER_ATHLETE);
  assert.equal(await writeProfile(athlete, athlete.uid, { ...profile("other"), uid: athlete.uid }), 200);

  const headers = (session: { idToken: string }) => ({ Authorization: `Bearer ${session.idToken}` });
  assert.equal((await fetch(`${base}/users/${athlete.uid}`, { headers: headers(athlete) })).status, 200);
  assert.equal((await fetch(`${base}/users/${athlete.uid}`, { headers: headers(otherAthlete) })).status, 403);
  assert.equal(await writeProfile(otherAthlete, athlete.uid, { ...profile("other"), uid: athlete.uid }), 403);
  assert.equal(
    (await fetch(`${base}/users/${athlete.uid}`, { method: "DELETE", headers: headers(otherAthlete) })).status,
    403,
  );
  assert.equal(
    (await fetch(`${base}/users/${athlete.uid}`, { method: "DELETE", headers: headers(athlete) })).status,
    200,
  );
});
