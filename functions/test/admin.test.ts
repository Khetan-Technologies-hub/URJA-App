import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getAuth, type Auth } from "firebase-admin/auth";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { bootstrapOwner, listAdminUsersHandler, setAdminRoleHandler } from "../src/admin.js";
import { getAuditLogHandler, redact, redactEmail } from "../src/audit.js";
import { publishMatchUpdateHandler, toHandlerRequest } from "../src/matches.js";
import { toAdminRequest, type AdminRequest } from "../src/roles.js";

const projectId = "demo-urja-functions";
const password = "test-password";
const OWNER = "owner@example.test";
const MEMBER = "member@example.test";
const OTHER = "other@example.test";

let app: App;
let firestore: Firestore;
let auth: Auth;
let authHost: string;

type SignedIn = { uid: string; idToken: string; claims: Record<string, unknown> };

async function signIn(email: string): Promise<SignedIn> {
  const response = await fetch(
    `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email, password, returnSecureToken: true }),
    },
  );
  const body = (await response.json()) as { idToken?: unknown; localId?: unknown };
  assert.ok(response.ok && typeof body.idToken === "string" && typeof body.localId === "string");
  const payload = (body.idToken as string).split(".")[1];
  const claims = JSON.parse(Buffer.from(payload, "base64url").toString("utf8")) as Record<
    string,
    unknown
  >;
  return { uid: body.localId as string, idToken: body.idToken as string, claims };
}

/** A callable request built from a freshly issued ID token, as the deployed callable does. */
async function requestAs(email: string, data: unknown): Promise<AdminRequest<unknown>> {
  const session = await signIn(email);
  return toAdminRequest(data, { uid: session.uid, token: session.claims });
}

function grant(email: string, role: string | null, extra: Record<string, unknown> = {}) {
  return { email, role, platform: "android", ...extra };
}

function rejectsWith(code: string) {
  return (error: unknown) => error instanceof HttpsError && error.code === code;
}

async function auditEntries() {
  const snapshot = await firestore.collection("adminAuditLog").get();
  return snapshot.docs.map((document) => document.data());
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore and Auth emulators.");
  }
  authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
  app = initializeApp({ projectId }, "admin-tests");
  firestore = getFirestore(app);
  auth = getAuth(app);
});

beforeEach(async () => {
  for (const collectionName of ["adminUsers", "adminAuditLog", "matches", "liveMatchFeed"]) {
    const existing = await firestore.collection(collectionName).get();
    await Promise.all(existing.docs.map((document) => document.ref.delete()));
  }
  const cleared = await fetch(
    `http://${authHost}/emulator/v1/projects/${projectId}/accounts`,
    { method: "DELETE" },
  );
  assert.ok(cleared.ok);
  for (const email of [OWNER, MEMBER, OTHER]) {
    await auth.createUser({ email, password });
  }
  await bootstrapOwner(firestore, auth, { email: OWNER, isSample: true });
});

after(async () => {
  await deleteApp(app);
});

test("bootstrap makes the first owner once, as sample data, with an audit entry", async () => {
  const owner = await signIn(OWNER);
  assert.equal(owner.claims.role, "owner");
  assert.equal(owner.claims.organizer, true);

  const record = (await firestore.collection("adminUsers").doc(owner.uid).get()).data();
  assert.equal(record?.role, "owner");
  assert.equal(record?.active, true);
  assert.equal(record?.isSample, true);
  assert.equal(record?.grantedBy, "bootstrap-owner-script");

  const entries = await auditEntries();
  assert.equal(entries.length, 1);
  assert.equal(entries[0].action, "bootstrapOwner");
  assert.equal(entries[0].platform, "script");

  await assert.rejects(
    bootstrapOwner(firestore, auth, { email: MEMBER, isSample: true }),
    rejectsWith("failed-precondition"),
  );
});

test("only an owner can grant or revoke roles", async () => {
  await setAdminRoleHandler(await requestAs(OWNER, grant(OTHER, "viewer")), firestore, auth);
  const auditCountBefore = (await auditEntries()).length;

  for (const role of ["organiser", "scorer", "desk", "viewer"]) {
    await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, role)), firestore, auth);
    await assert.rejects(
      setAdminRoleHandler(await requestAs(MEMBER, grant(OTHER, "organiser")), firestore, auth),
      rejectsWith("permission-denied"),
    );
    await assert.rejects(
      setAdminRoleHandler(await requestAs(MEMBER, grant(OTHER, null)), firestore, auth),
      rejectsWith("permission-denied"),
    );
  }
  await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, null)), firestore, auth);
  await assert.rejects(
    setAdminRoleHandler(await requestAs(MEMBER, grant(OTHER, "owner")), firestore, auth),
    rejectsWith("permission-denied"),
  );
  await assert.rejects(
    setAdminRoleHandler({ data: grant(OTHER, "owner"), auth: null }, firestore, auth),
    rejectsWith("unauthenticated"),
  );

  const other = await signIn(OTHER);
  assert.equal(other.claims.role, "viewer");
  // Four grants plus one revoke by the owner; no entries from refused calls.
  assert.equal((await auditEntries()).length, auditCountBefore + 5);
});

test("a role reaches the ID token claims after refresh and a revoke removes it", async () => {
  const member = await auth.getUserByEmail(MEMBER);
  await auth.setCustomUserClaims(member.uid, { sportIds: ["hockey"] });

  await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, "organiser")), firestore, auth);
  let claims = (await signIn(MEMBER)).claims;
  assert.equal(claims.role, "organiser");
  assert.equal(claims.organizer, true);
  assert.deepEqual(claims.sportIds, ["hockey"]);

  await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, "desk")), firestore, auth);
  claims = (await signIn(MEMBER)).claims;
  assert.equal(claims.role, "desk");
  assert.equal(claims.organizer, undefined);

  await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, "scorer")), firestore, auth);
  claims = (await signIn(MEMBER)).claims;
  assert.equal(claims.role, "scorer");
  assert.equal(claims.organizer, true);

  const result = await setAdminRoleHandler(
    await requestAs(OWNER, grant(MEMBER, null)),
    firestore,
    auth,
  );
  assert.deepEqual(result, { uid: member.uid, role: null, changed: true });
  claims = (await signIn(MEMBER)).claims;
  assert.equal(claims.role, undefined);
  assert.equal(claims.organizer, undefined);
  assert.deepEqual(claims.sportIds, ["hockey"]);

  const record = (await firestore.collection("adminUsers").doc(member.uid).get()).data();
  assert.equal(record?.active, false);
  assert.equal(record?.role, null);
  assert.equal(record?.email, MEMBER);
});

test("every grant and revoke writes one redacted audit entry", async () => {
  const owner = await signIn(OWNER);
  const member = await auth.getUserByEmail(MEMBER);
  const bootstrapEntries = (await auditEntries()).length;

  await setAdminRoleHandler(
    await requestAs(OWNER, grant(MEMBER, "organiser", { platform: "desktop", reason: "  Day 1 lead  " })),
    firestore,
    auth,
  );
  const repeat = await setAdminRoleHandler(
    await requestAs(OWNER, grant(MEMBER, "organiser")),
    firestore,
    auth,
  );
  assert.equal(repeat.changed, false);
  await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, null)), firestore, auth);

  const entries = (await auditEntries()).filter((entry) => entry.action === "setAdminRole");
  assert.equal(entries.length, 2);
  assert.equal((await auditEntries()).length, bootstrapEntries + 2);

  const grantEntry = entries.find((entry) => entry.after.role === "organiser");
  assert.ok(grantEntry);
  assert.equal(grantEntry.actorUid, owner.uid);
  assert.equal(grantEntry.actorEmail, OWNER);
  assert.equal(grantEntry.role, "owner");
  assert.equal(grantEntry.platform, "desktop");
  assert.equal(grantEntry.target, `adminUsers/${member.uid}`);
  assert.equal(grantEntry.reason, "Day 1 lead");
  assert.equal(grantEntry.before, null);
  assert.deepEqual(grantEntry.after, { email: "m***@example.test", role: "organiser", active: true });
  assert.ok(grantEntry.at);

  const revokeEntry = entries.find((entry) => entry.after.role === null);
  assert.ok(revokeEntry);
  assert.deepEqual(revokeEntry.before, { email: "m***@example.test", role: "organiser", active: true });
  assert.deepEqual(revokeEntry.after, { email: "m***@example.test", role: null, active: false });
  assert.equal(revokeEntry.reason, undefined);

  const serialised = JSON.stringify(entries);
  assert.ok(!serialised.includes(MEMBER));
});

test("redaction masks personal fields at any depth", () => {
  assert.equal(redactEmail("asha@college.edu"), "a***@college.edu");
  assert.equal(redactEmail("not-an-email"), "***");
  assert.deepEqual(
    redact({ email: "asha@college.edu", profile: { phone: "9876543210", rollNumber: "R17", name: "Asha" } }),
    { email: "a***@college.edu", profile: { phone: "***10", rollNumber: "***17", name: "Asha" } },
  );
});

test("setAdminRole validates input and refuses unknown accounts and self-demotion", async () => {
  await assert.rejects(
    setAdminRoleHandler(await requestAs(OWNER, grant("nobody@example.test", "viewer")), firestore, auth),
    rejectsWith("not-found"),
  );
  await assert.rejects(
    setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, "admin")), firestore, auth),
    rejectsWith("invalid-argument"),
  );
  await assert.rejects(
    setAdminRoleHandler(await requestAs(OWNER, { email: MEMBER, platform: "ios" }), firestore, auth),
    rejectsWith("invalid-argument"),
  );
  await assert.rejects(
    setAdminRoleHandler(await requestAs(OWNER, { email: MEMBER, role: "viewer" }), firestore, auth),
    rejectsWith("invalid-argument"),
  );
  await assert.rejects(
    setAdminRoleHandler(await requestAs(OWNER, grant("not-an-email", "viewer")), firestore, auth),
    rejectsWith("invalid-argument"),
  );
  await assert.rejects(
    setAdminRoleHandler(await requestAs(OWNER, grant(OWNER, "organiser")), firestore, auth),
    rejectsWith("failed-precondition"),
  );
  await assert.rejects(
    setAdminRoleHandler(await requestAs(OWNER, grant(OWNER, null)), firestore, auth),
    rejectsWith("failed-precondition"),
  );

  // Emails are matched without regard to case or surrounding spaces.
  const result = await setAdminRoleHandler(
    await requestAs(OWNER, grant("  Member@Example.TEST ", "viewer")),
    firestore,
    auth,
  );
  assert.equal(result.role, "viewer");
  assert.equal((await auditEntries()).length, 2);
});

test("publishMatchUpdate works for accounts whose role carries the organizer claim", async () => {
  await firestore.collection("matches").doc("match-1").set({
    sport: "Hockey",
    stage: "Final",
    dayNumber: 1,
    dayLabel: "Day 1",
    startTimeLabel: "10:00 AM",
    countdownLabel: "Starts soon",
    clockOrDetail: "Field A",
    venueId: "v_track",
    venueName: "Turf Oval",
    teamA: "TIET Patiala",
    teamAShort: "TIET",
    teamB: "GNDU Amritsar",
    teamBShort: "GNDU",
    scoreA: "0",
    scoreB: "0",
    status: "UPCOMING",
    isStreamed: false,
    streamChannel: "",
    streamViewers: 0,
    bonusQuestions: [],
  });

  async function publishAs(email: string, data: unknown) {
    const session = await signIn(email);
    return publishMatchUpdateHandler(
      toHandlerRequest(data, { uid: session.uid, organizerClaim: session.claims.organizer }),
      firestore,
    );
  }

  await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, "desk")), firestore, auth);
  await assert.rejects(
    publishAs(MEMBER, { matchId: "match-1", status: "LIVE" }),
    rejectsWith("permission-denied"),
  );

  await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, "organiser")), firestore, auth);
  assert.deepEqual(await publishAs(MEMBER, { matchId: "match-1", status: "LIVE" }), {
    matchId: "match-1",
    status: "LIVE",
  });

  await setAdminRoleHandler(await requestAs(OWNER, grant(OTHER, "scorer")), firestore, auth);
  assert.deepEqual(
    await publishAs(OTHER, { matchId: "match-1", status: "LIVE", scoreA: "1", scoreB: "0" }),
    { matchId: "match-1", status: "LIVE" },
  );
  assert.deepEqual(
    await publishAs(OWNER, { matchId: "match-1", status: "LIVE", scoreA: "2", scoreB: "0" }),
    { matchId: "match-1", status: "LIVE" },
  );
});

test("getAuditLog is owner only and pages newest first", async () => {
  for (const role of ["viewer", "desk", "organiser"]) {
    await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, role)), firestore, auth);
  }
  // Bootstrap plus three grants.
  const total = 4;

  await assert.rejects(
    getAuditLogHandler(await requestAs(MEMBER, {}), firestore),
    rejectsWith("permission-denied"),
  );
  await assert.rejects(getAuditLogHandler({ data: {}, auth: null }, firestore), rejectsWith("unauthenticated"));
  await assert.rejects(
    getAuditLogHandler(await requestAs(OWNER, { pageSize: 101 }), firestore),
    rejectsWith("invalid-argument"),
  );
  await assert.rejects(
    getAuditLogHandler(await requestAs(OWNER, { pageToken: "missing" }), firestore),
    rejectsWith("invalid-argument"),
  );

  const first = await getAuditLogHandler(await requestAs(OWNER, { pageSize: 3 }), firestore);
  assert.equal(first.entries.length, 3);
  assert.ok(first.nextPageToken);
  const second = await getAuditLogHandler(
    await requestAs(OWNER, { pageSize: 3, pageToken: first.nextPageToken }),
    firestore,
  );
  assert.equal(second.entries.length, total - 3);
  assert.equal(second.nextPageToken, null);

  const all = [...first.entries, ...second.entries];
  assert.equal(new Set(all.map((entry) => entry.id)).size, total);
  const times = all.map((entry) => Date.parse(entry.at));
  assert.ok(times.every((time) => !Number.isNaN(time)));
  assert.ok(times.every((time, index) => index === 0 || time <= times[index - 1]));
  assert.equal(all[all.length - 1].action, "bootstrapOwner");
  assert.ok(!JSON.stringify(all).includes(MEMBER));
});

test("listAdminUsers is owner only and lists active then revoked accounts", async () => {
  await setAdminRoleHandler(await requestAs(OWNER, grant(OTHER, "scorer")), firestore, auth);
  await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, "desk")), firestore, auth);
  await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, null)), firestore, auth);

  await assert.rejects(
    listAdminUsersHandler(await requestAs(OTHER, {}), firestore),
    rejectsWith("permission-denied"),
  );
  await assert.rejects(listAdminUsersHandler({ data: {}, auth: null }, firestore), rejectsWith("unauthenticated"));

  const owner = await signIn(OWNER);
  const { users } = await listAdminUsersHandler(await requestAs(OWNER, {}), firestore);
  assert.deepEqual(
    users.map((user) => [user.email, user.role, user.active]),
    [
      [OTHER, "scorer", true],
      [OWNER, "owner", true],
      [MEMBER, null, false],
    ],
  );
  const other = users[0];
  assert.equal(other.grantedBy, owner.uid);
  assert.ok(other.grantedAt && !Number.isNaN(Date.parse(other.grantedAt)));
  assert.equal(other.revokedAt, null);
  const revoked = users[2];
  assert.equal(revoked.revokedBy, owner.uid);
  assert.ok(revoked.revokedAt && !Number.isNaN(Date.parse(revoked.revokedAt)));
});

test("listAdminUsers shows no revoke fields for an account granted again after a revoke", async () => {
  await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, "desk")), firestore, auth);
  await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, null)), firestore, auth);
  await setAdminRoleHandler(await requestAs(OWNER, grant(MEMBER, "scorer")), firestore, auth);

  const member = await signIn(MEMBER);
  const record = (await firestore.collection("adminUsers").doc(member.uid).get()).data();
  assert.equal(record?.active, true);
  assert.equal("revokedBy" in (record ?? {}), false);
  assert.equal("revokedAt" in (record ?? {}), false);

  const { users } = await listAdminUsersHandler(await requestAs(OWNER, {}), firestore);
  const listed = users.find((user) => user.uid === member.uid);
  assert.deepEqual(
    [listed?.role, listed?.active, listed?.revokedBy, listed?.revokedAt],
    ["scorer", true, null, null],
  );
});

test("Firestore rules deny client reads and writes to admin users and the audit log", async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  const owner = await signIn(OWNER);
  const entryId = (await firestore.collection("adminAuditLog").limit(1).get()).docs[0].id;
  const base = `http://${host}/v1/projects/${projectId}/databases/(default)/documents`;
  const headers = { Authorization: `Bearer ${owner.idToken}`, "Content-Type": "application/json" };
  const body = JSON.stringify({ fields: { role: { stringValue: "owner" } } });

  for (const path of [`adminUsers/${owner.uid}`, `adminAuditLog/${entryId}`]) {
    assert.equal((await fetch(`${base}/${path}`, { headers })).status, 403, `read ${path}`);
    assert.equal((await fetch(`${base}/${path}`)).status, 403, `anonymous read ${path}`);
    assert.equal(
      (await fetch(`${base}/${path}`, { method: "PATCH", headers, body })).status,
      403,
      `write ${path}`,
    );
    assert.equal(
      (await fetch(`${base}/${path}`, { method: "DELETE", headers })).status,
      403,
      `delete ${path}`,
    );
  }
  for (const collectionName of ["adminUsers", "adminAuditLog"]) {
    assert.equal((await fetch(`${base}/${collectionName}`, { headers })).status, 403);
    assert.equal(
      (await fetch(`${base}/${collectionName}?documentId=client-made`, { method: "POST", headers, body }))
        .status,
      403,
    );
  }
});

test("the bootstrap script refuses to run without the emulators or a production project", () => {
  const script = fileURLToPath(new URL("../../scripts/bootstrap-owner.mjs", import.meta.url));
  const {
    FIRESTORE_EMULATOR_HOST: _firestoreHost,
    FIREBASE_AUTH_EMULATOR_HOST: _authHost,
    ...productionEnv
  } = process.env;

  const noEmulator = spawnSync(process.execPath, [script, MEMBER], {
    env: productionEnv,
    encoding: "utf8",
  });
  assert.equal(noEmulator.status, 1);
  assert.match(noEmulator.stderr, /Refusing to run without FIRESTORE_EMULATOR_HOST/);

  const productionWithEmulator = spawnSync(process.execPath, [script, MEMBER, "--production"], {
    env: process.env,
    encoding: "utf8",
  });
  assert.equal(productionWithEmulator.status, 1);
  assert.match(productionWithEmulator.stderr, /emulator hosts are set/);

  const productionWithoutProject = spawnSync(process.execPath, [script, MEMBER, "--production"], {
    env: productionEnv,
    encoding: "utf8",
  });
  assert.equal(productionWithoutProject.status, 1);
  assert.match(productionWithoutProject.stderr, /needs --project/);

  const secondOwner = spawnSync(process.execPath, [script, MEMBER], {
    env: process.env,
    encoding: "utf8",
  });
  assert.equal(secondOwner.status, 1);
  assert.match(secondOwner.stderr, /An owner already exists/);
});
