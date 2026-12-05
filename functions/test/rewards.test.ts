import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import {
  awardWelcomeBonusHandler,
  getRewardsDataHandler,
  redeemGoodieHandler,
  registerTeamHandler,
  submitVenueCheckInHandler,
} from "../src/rewards.js";

const projectId = "demo-urja-functions";
const testUsers = ["wallet-user", "register-user", "redeem-user", "checkin-user"];
const jpegDataUrl = "data:image/jpeg;base64,/9j/AA==";
let app: App;
let firestore: Firestore;

function request<T = unknown>(uid: string | null, data: T = {} as T): { data: T; auth: { uid: string } | null } {
  return { data, auth: uid ? { uid } : null };
}

async function clearTopLevelCollection(collectionName: string): Promise<void> {
  const documents = await firestore.collection(collectionName).get();
  await Promise.all(documents.docs.map((document) => document.ref.delete()));
}

async function clearNested(collection: string, documentId: string, subcollection: string): Promise<void> {
  const documents = await firestore.collection(collection).doc(documentId).collection(subcollection).get();
  await Promise.all(documents.docs.map((document) => document.ref.delete()));
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore emulator.");
  }
  app = initializeApp({ projectId }, "rewards-tests");
  firestore = getFirestore(app);
});

beforeEach(async () => {
  for (const uid of testUsers) {
    await Promise.all([
      clearNested("pointLedgers", uid, "transactions"),
      clearNested("registrations", uid, "events"),
      clearNested("venueCheckIns", uid, "matches"),
      clearNested("redemptions", uid, "vouchers"),
    ]);
  }
  await Promise.all([
    "goodies",
    "matches",
    "pointsAccounts",
    "users",
    "pointLedgers",
    "registrations",
    "venueCheckIns",
    "venueGeofences",
    "redemptions",
    "voucherCodes",
    "checkInCounters",
  ].map(clearTopLevelCollection));
});

after(async () => {
  await deleteApp(app);
});

test("welcome bonus is limited to newly created accounts and is idempotent", async () => {
  const now = Date.now();
  const eligible = request("wallet-user", { authCreatedAtMillis: now - 1_000 });

  assert.deepEqual(await awardWelcomeBonusHandler(eligible, firestore, now), { awarded: true });
  assert.deepEqual(await awardWelcomeBonusHandler(eligible, firestore, now), { awarded: false });
  assert.deepEqual(
    await awardWelcomeBonusHandler(
      request("register-user", { authCreatedAtMillis: now - 8 * 24 * 60 * 60 * 1000 }),
      firestore,
      now,
    ),
    { awarded: false },
  );
  assert.equal(
    (await firestore.collection("pointsAccounts").doc("wallet-user").get()).get("availablePoints"),
    100,
  );
  assert.equal(
    (await firestore.collection("pointLedgers").doc("wallet-user").collection("transactions").get()).size,
    1,
  );
});

test("event registration validates server-owned team limits and awards only once", async () => {
  const uid = "register-user";
  await firestore.collection("users").doc(uid).set({ name: "Athlete", college: "TIET Patiala" });
  const valid = request(uid, {
    eventId: "ev_chess",
    teamName: "Patiala Pawns",
    captainContact: "athlete@example.edu",
    members: ["A", "B", "C", "D"],
    points: 999_999,
  });

  const first = await registerTeamHandler(valid, firestore);
  const second = await registerTeamHandler(
    request(uid, { ...valid.data as object, teamName: "Updated Pawns" }),
    firestore,
  );
  assert.equal(first.registration.id, "reg_ev_chess");
  assert.equal(second.registration.teamName, "Updated Pawns");
  assert.equal(
    (await firestore.collection("pointsAccounts").doc(uid).get()).get("availablePoints"),
    50,
  );
  assert.equal(
    (await firestore.collection("pointLedgers").doc(uid).collection("transactions").get()).size,
    1,
  );
  await assert.rejects(
    registerTeamHandler(
      request(uid, {
        eventId: "ev_kabaddi",
        teamName: "Too Small",
        captainContact: "1234567",
        members: ["A", "B", "C", "D", "E", "F"],
      }),
      firestore,
    ),
    (error: unknown) => error instanceof HttpsError && error.code === "invalid-argument",
  );
});

test("redemption atomically spends wallet points and does not reseed stock", async () => {
  const uid = "redeem-user";
  await getRewardsDataHandler(request(uid), firestore);
  const goodieRef = firestore.collection("goodies").doc("g_pins");
  await goodieRef.update({ stock: 2 });
  await firestore.collection("pointLedgers").doc(uid).collection("transactions").doc("welcome_signup").set({
    id: "welcome_signup",
    uid,
    title: "Welcome",
    source: "BONUS",
    pointsDelta: 300,
    timestampLabel: "Today",
    detail: "Welcome",
    createdAt: new Date(),
  });
  await firestore.collection("pointsAccounts").doc(uid).set({
    uid,
    name: "Athlete",
    college: "TIET Patiala",
    totalPoints: 0,
    availablePoints: 300,
    gradedPredictions: 0,
    scoringPredictions: 0,
  });
  const redemption = request(uid, {
    goodieId: "g_pins",
    requestId: "redeem-once",
    uid: "forged-other-user",
    pointsBalance: 999_999,
  });

  const first = await redeemGoodieHandler(redemption, firestore);
  const retry = await redeemGoodieHandler(redemption, firestore);
  assert.deepEqual(retry, first);
  assert.equal(
    (await firestore.collection("pointsAccounts").doc(uid).get()).get("availablePoints"),
    50,
  );
  assert.equal((await goodieRef.get()).get("stock"), 1);
  assert.match(first.voucher.code, /^URJA27-INS-[A-F0-9]{12}$/);
  assert.equal((await firestore.collection("voucherCodes").doc(first.voucher.code).get()).exists, true);
  assert.equal(
    (await firestore.collection("pointLedgers").doc(uid).collection("transactions").get()).size,
    2,
  );
  const ownerRewards = await getRewardsDataHandler(request(uid), firestore);
  const anotherAthleteRewards = await getRewardsDataHandler(request("wallet-user"), firestore);
  assert.equal(ownerRewards.redeemedVouchers.length, 1);
  assert.equal(ownerRewards.transactions.reduce((total, item) => total + item.pointsDelta, 0), 50);
  assert.equal(anotherAthleteRewards.redeemedVouchers.length, 0);
  assert.equal(anotherAthleteRewards.transactions.length, 0);
  assert.equal((await goodieRef.get()).get("stock"), 1);
});

test("concurrent redemptions cannot overspend or overdraw inventory", async () => {
  const uid = "redeem-user";
  await getRewardsDataHandler(request(uid), firestore);
  const goodieRef = firestore.collection("goodies").doc("g_pins");
  await goodieRef.update({ stock: 2 });
  await firestore.collection("pointLedgers").doc(uid).collection("transactions").doc("starting_bonus").set({
    id: "starting_bonus",
    uid,
    title: "Starting bonus",
    source: "BONUS",
    pointsDelta: 250,
    timestampLabel: "Today",
    detail: "Test wallet funding",
    createdAt: new Date(),
  });
  await firestore.collection("pointsAccounts").doc(uid).set({
    uid,
    name: "Athlete",
    college: "TIET Patiala",
    totalPoints: 0,
    availablePoints: 250,
    gradedPredictions: 0,
    scoringPredictions: 0,
  });

  const attempts = await Promise.allSettled([
    redeemGoodieHandler(request(uid, { goodieId: "g_pins", requestId: "redeem-a" }), firestore),
    redeemGoodieHandler(request(uid, { goodieId: "g_pins", requestId: "redeem-b" }), firestore),
  ]);
  assert.equal(attempts.filter((attempt) => attempt.status === "fulfilled").length, 1);
  assert.equal(attempts.filter((attempt) => attempt.status === "rejected").length, 1);
  assert.equal((await firestore.collection("pointsAccounts").doc(uid).get()).get("availablePoints"), 0);
  assert.equal((await goodieRef.get()).get("stock"), 1);
  assert.equal(
    (await firestore.collection("redemptions").doc(uid).collection("vouchers").get()).size,
    1,
  );
});

test("insufficient balance and sold-out goods leave wallet and inventory unchanged", async () => {
  const uid = "redeem-user";
  await getRewardsDataHandler(request(uid), firestore);
  const goodieRef = firestore.collection("goodies").doc("g_cafe");
  await goodieRef.update({ stock: 0 });
  await firestore.collection("pointsAccounts").doc(uid).set({
    uid,
    name: "Athlete",
    college: "TIET Patiala",
    totalPoints: 0,
    availablePoints: 10,
    gradedPredictions: 0,
    scoringPredictions: 0,
  });

  await assert.rejects(
    redeemGoodieHandler(request(uid, { goodieId: "g_cafe", requestId: "sold-out" }), firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "failed-precondition",
  );
  await goodieRef.update({ stock: 1 });
  await assert.rejects(
    redeemGoodieHandler(request(uid, { goodieId: "g_cafe", requestId: "not-enough" }), firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "failed-precondition",
  );
  assert.equal((await goodieRef.get()).get("stock"), 1);
  assert.equal((await firestore.collection("pointsAccounts").doc(uid).get()).get("availablePoints"), 10);
  assert.equal(
    (await firestore.collection("pointLedgers").doc(uid).collection("transactions").get()).size,
    0,
  );
});

test("GPS and a valid photo are required; a verified check-in awards once", async () => {
  const uid = "checkin-user";
  await firestore.collection("matches").doc("live-match").set({
    status: "LIVE",
    venueId: "v_cricket",
    venueName: "Main Cricket Stadium",
    teamAShort: "TIET",
    teamBShort: "PEC",
  });
  await firestore.collection("venueGeofences").doc("v_cricket").set({
    latitude: 30.3564,
    longitude: 76.3647,
    isSample: false,
  });
  const submission = request(uid, {
    matchId: "live-match",
    latitude: 30.3564,
    longitude: 76.3647,
    photoDataUrl: jpegDataUrl,
  });
  const first = await submitVenueCheckInHandler(submission, firestore);
  const retry = await submitVenueCheckInHandler(submission, firestore);

  assert.equal(first.checkIn.status, "VERIFIED");
  assert.equal(first.checkIn.pointsAwarded, 150);
  assert.deepEqual(retry, first);
  assert.equal(
    (await firestore.collection("pointsAccounts").doc(uid).get()).get("availablePoints"),
    150,
  );
  assert.equal(
    (await firestore.collection("pointLedgers").doc(uid).collection("transactions").get()).size,
    1,
  );
  const stored = await firestore.collection("venueCheckIns").doc(uid).collection("matches").doc("live-match").get();
  assert.match(stored.get("photoSha256"), /^[a-f0-9]{64}$/);
  assert.equal(stored.get("photoDataUrl"), undefined);
});

test("out-of-geofence and malformed-photo check-ins never award points", async () => {
  const uid = "checkin-user";
  await firestore.collection("matches").doc("live-match").set({
    status: "LIVE",
    venueId: "v_cricket",
    venueName: "Main Cricket Stadium",
    teamAShort: "TIET",
    teamBShort: "PEC",
  });
  await firestore.collection("venueGeofences").doc("v_cricket").set({
    latitude: 30.3564,
    longitude: 76.3647,
    isSample: false,
  });

  const outside = await submitVenueCheckInHandler(
    request(uid, {
      matchId: "live-match",
      latitude: 30.36,
      longitude: 76.3647,
      photoDataUrl: jpegDataUrl,
    }),
    firestore,
  );
  assert.equal(outside.checkIn.status, "DECLINED");
  assert.equal(outside.checkIn.pointsAwarded, 0);
  assert.equal((await firestore.collection("pointsAccounts").doc(uid).get()).exists, false);
  await assert.rejects(
    submitVenueCheckInHandler(
      request(uid, {
        matchId: "live-match",
        latitude: 30.3564,
        longitude: 76.3647,
        photoDataUrl: "data:image/jpeg;base64,ZmFrZQ==",
      }),
      firestore,
    ),
    (error: unknown) => error instanceof HttpsError && error.code === "invalid-argument",
  );
});

test("missing and sample venue geofences cannot issue real check-in points", async () => {
  const uid = "checkin-user";
  await firestore.collection("matches").doc("live-match").set({
    status: "LIVE",
    venueId: "v_cricket",
    venueName: "Main Cricket Stadium",
    teamAShort: "TIET",
    teamBShort: "PEC",
  });
  const submission = request(uid, {
    matchId: "live-match",
    latitude: 30.3564,
    longitude: 76.3647,
    photoDataUrl: jpegDataUrl,
  });

  await assert.rejects(
    submitVenueCheckInHandler(submission, firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "failed-precondition",
  );
  await firestore.collection("venueGeofences").doc("v_cricket").set({
    latitude: 30.3564,
    longitude: 76.3647,
    isSample: true,
  });
  await assert.rejects(
    submitVenueCheckInHandler(submission, firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "failed-precondition",
  );
  await firestore.collection("venueGeofences").doc("v_cricket").set({
    latitude: 30.3564,
    longitude: 76.3647,
  });
  await assert.rejects(
    submitVenueCheckInHandler(submission, firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "failed-precondition",
  );
  assert.equal((await firestore.collection("pointsAccounts").doc(uid).get()).exists, false);
});

test("daily check-in limit is shared across matches and enforced atomically", async () => {
  const uid = "checkin-user";
  await firestore.collection("venueGeofences").doc("v_cricket").set({
    latitude: 30.3564,
    longitude: 76.3647,
    isSample: false,
  });
  const results = [];
  for (let index = 1; index <= 6; index += 1) {
    const matchId = `live-match-${index}`;
    await firestore.collection("matches").doc(matchId).set({
      status: "LIVE",
      venueId: "v_cricket",
      venueName: "Main Cricket Stadium",
      teamAShort: "TIET",
      teamBShort: "PEC",
    });
    results.push(await submitVenueCheckInHandler(
      request(uid, {
        matchId,
        latitude: 30.3564,
        longitude: 76.3647,
        photoDataUrl: jpegDataUrl,
      }),
      firestore,
    ));
  }

  assert.deepEqual(results.map(({ checkIn }) => checkIn.status), [
    "VERIFIED",
    "VERIFIED",
    "VERIFIED",
    "VERIFIED",
    "VERIFIED",
    "DECLINED",
  ]);
  assert.equal((await firestore.collection("pointsAccounts").doc(uid).get()).get("availablePoints"), 750);
  assert.equal(
    (await firestore.collection("pointLedgers").doc(uid).collection("transactions").get()).size,
    5,
  );
});

test("clients cannot modify reward inventory, geofences, registrations, or redemption records", async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  assert.ok(host);
  const endpoints = [
    `goodies/g_pins`,
    `venueGeofences/v_cricket`,
    `registrations/register-user/events/ev_chess`,
    `venueCheckIns/checkin-user/matches/live-match`,
    `redemptions/redeem-user/vouchers/redeem-once`,
    `voucherCodes/URJA27-PINS-0123456789AB`,
    `checkInCounters/checkin-user_2027-02-19`,
  ].map((path) =>
    `http://${host}/v1/projects/${projectId}/databases/(default)/documents/${path}`,
  );

  for (const endpoint of endpoints) {
    assert.equal((await fetch(endpoint)).status, 403);
    assert.equal(
      (await fetch(endpoint, {
        method: "PATCH",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ fields: { pointsDelta: { integerValue: "999999" } } }),
      })).status,
      403,
    );
  }
});
