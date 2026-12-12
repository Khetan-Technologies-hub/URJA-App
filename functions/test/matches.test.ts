import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, Timestamp, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import {
  listMatchesHandler,
  publishMatchUpdateHandler,
  toHandlerRequest,
} from "../src/matches.js";
import { matchNotificationForUpdate } from "../src/notifications.js";

const projectId = "demo-urja-functions";
let app: App;
let firestore: Firestore;
let authenticatedIdToken: string;
let authenticatedUid: string;

type TestRequest = {
  data: unknown;
  auth: { uid: string; isOrganizer: boolean; role?: string } | null;
};

function request(data: unknown, authenticatedAsOrganizer = false): TestRequest {
  return {
    data,
    auth: authenticatedAsOrganizer
      ? { uid: "organizer-1", isOrganizer: true, role: "owner" }
      : { uid: "athlete-1", isOrganizer: false },
  };
}

function matchFixture(overrides: Record<string, unknown> = {}) {
  return {
    sport: "Hockey",
    stage: "Semi-final",
    dayNumber: 1,
    dayLabel: "Day 1",
    startTimeLabel: "10:00 AM",
    countdownLabel: "Starts in 30 minutes",
    clockOrDetail: "Field A",
    venueId: "v_track",
    venueName: "Synthetic Athletics & Turf Oval",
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
    bonusQuestions: [
      {
        id: "q_margin",
        kind: "WINNING_MARGIN",
        prompt: "Winning margin",
        pointsReward: 150,
        options: ["1 Goal", "2 Goals"],
      },
      {
        id: "q_top",
        kind: "TOP_PERFORMER",
        prompt: "Top performer",
        pointsReward: 200,
        options: ["Athlete A", "Athlete B"],
      },
    ],
    ...overrides,
  };
}

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST) {
    throw new Error("Run these tests with the Firestore emulator.");
  }
  const authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST ?? "127.0.0.1:9099";
  const authResponse = await fetch(
    `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake-api-key`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        email: "matches-tests@example.test",
        password: "test-password",
        returnSecureToken: true,
      }),
    },
  );
  const authBody = (await authResponse.json()) as { idToken?: unknown; localId?: unknown };
  if (
    !authResponse.ok ||
    typeof authBody.idToken !== "string" ||
    typeof authBody.localId !== "string"
  ) {
    throw new Error("Could not create an authenticated Firestore emulator test user.");
  }
  authenticatedIdToken = authBody.idToken;
  authenticatedUid = authBody.localId;
  app = initializeApp({ projectId }, "matches-tests");
  firestore = getFirestore(app);
});

beforeEach(async () => {
  for (const collectionName of ["matches", "liveMatchFeed"]) {
    const existing = await firestore.collection(collectionName).get();
    await Promise.all(existing.docs.map((document) => document.ref.delete()));
  }
  // The owner test caller has a stored owner record: publishMatchUpdate reads it, not the claim (#156).
  await firestore.collection("adminUsers").doc("organizer-1").set({ role: "owner", active: true });
});

after(async () => {
  await deleteApp(app);
});

test("match reads require auth and return matches in stable ID order", async () => {
  await firestore.collection("matches").doc("z_match").set(matchFixture());
  await firestore.collection("matches").doc("a_match").set(matchFixture());

  await assert.rejects(
    listMatchesHandler({ data: {}, auth: null }, firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "unauthenticated",
  );

  const result = await listMatchesHandler({ data: {}, auth: { uid: "athlete-1", isOrganizer: false } }, firestore);
  assert.deepEqual(result.matches.map((match) => match.id), ["a_match", "z_match"]);
});

test("match reads return kickoffAt as epoch millis and omit it when absent", async () => {
  const kickoff = Date.UTC(2027, 1, 20, 10, 30);
  await firestore
    .collection("matches")
    .doc("a_timestamp")
    .set(matchFixture({ kickoffAt: Timestamp.fromMillis(kickoff) }));
  await firestore.collection("matches").doc("b_millis").set(matchFixture({ kickoffAt: kickoff }));
  await firestore.collection("matches").doc("c_none").set(matchFixture());

  const result = await listMatchesHandler(
    { data: {}, auth: { uid: "athlete-1", isOrganizer: false } },
    firestore,
  );
  const byId = new Map(result.matches.map((match) => [match.id, match]));
  assert.equal(byId.get("a_timestamp")?.kickoffAt, kickoff);
  assert.equal(byId.get("b_millis")?.kickoffAt, kickoff);
  assert.equal(byId.get("c_none")?.kickoffAt, undefined);
});

test("match reads reject a kickoffAt that is not a timestamp or positive integer", async () => {
  for (const kickoffAt of ["2027-02-20", -5, 1.5]) {
    await firestore.collection("matches").doc("bad").set(matchFixture({ kickoffAt }));
    await assert.rejects(
      listMatchesHandler({ data: {}, auth: { uid: "athlete-1", isOrganizer: false } }, firestore),
      (error: unknown) =>
        error instanceof HttpsError &&
        error.code === "data-loss" &&
        error.message.includes("kickoff"),
    );
  }
});

test("match reads hide official answers until the result is completed", async () => {
  await firestore.collection("matches").doc("match-1").set(
    matchFixture({
      officialWinner: "TIET Patiala",
      officialBonusAnswers: { q_margin: "1 Goal", q_top: "Athlete A" },
      bonusQuestions: [
        {
          id: "q_margin",
          kind: "WINNING_MARGIN",
          prompt: "Winning margin",
          pointsReward: 150,
          options: ["1 Goal", "2 Goals"],
          officialAnswer: "1 Goal",
        },
        {
          id: "q_top",
          kind: "TOP_PERFORMER",
          prompt: "Top performer",
          pointsReward: 200,
          options: ["Athlete A", "Athlete B"],
          officialAnswer: "Athlete A",
        },
      ],
    }),
  );

  const result = await listMatchesHandler(
    { data: {}, auth: { uid: "athlete-1", isOrganizer: false } },
    firestore,
  );
  assert.equal(result.matches[0].officialWinner, undefined);
  assert.equal(result.matches[0].officialBonusAnswers, undefined);
  assert.equal(result.matches[0].bonusQuestions[0].officialAnswer, undefined);
});

test("organizer authorization is derived from the verified auth claim", () => {
  assert.deepEqual(
    toHandlerRequest({}, { uid: "organizer-1", organizerClaim: true }),
    { data: {}, auth: { uid: "organizer-1", isOrganizer: true } },
  );
  assert.deepEqual(
    toHandlerRequest({}, { uid: "athlete-1", organizerClaim: false }),
    { data: {}, auth: { uid: "athlete-1", isOrganizer: false } },
  );
  assert.deepEqual(toHandlerRequest({}, null), { data: {}, auth: null });
});

test("someone who isn't the owner or an organiser of the match can't publish an update", async () => {
  await firestore.collection("matches").doc("match-1").set(matchFixture());

  await assert.rejects(
    publishMatchUpdateHandler(request({ matchId: "match-1", status: "LIVE" }), firestore),
    (error: unknown) =>
      error instanceof HttpsError &&
      error.code === "permission-denied" &&
      (error.details as { reason?: string }).reason === "NO_SPORT",
  );
  assert.equal((await firestore.collection("matches").doc("match-1").get()).get("status"), "UPCOMING");

  await firestore.collection("matches").doc("match-1").update({ status: "LIVE" });
  await assert.rejects(
    publishMatchUpdateHandler(
      request({ matchId: "match-1", status: "LIVE", scoreA: "1", scoreB: "0" }),
      firestore,
    ),
    (error: unknown) => error instanceof HttpsError && error.code === "permission-denied",
  );
  assert.equal((await firestore.collection("matches").doc("match-1").get()).get("scoreA"), "0");
});

test("live score updates require a live match and two valid scores", async () => {
  await firestore.collection("matches").doc("match-1").set(matchFixture());

  await assert.rejects(
    publishMatchUpdateHandler(
      request({ matchId: "match-1", status: "LIVE", scoreA: "1", scoreB: "0" }, true),
      firestore,
    ),
    (error: unknown) => error instanceof HttpsError && error.code === "failed-precondition",
  );
  assert.equal((await firestore.collection("matches").doc("match-1").get()).get("scoreA"), "0");

  await publishMatchUpdateHandler(
    request({ matchId: "match-1", status: "LIVE" }, true),
    firestore,
  );
  for (const payload of [
    { matchId: "match-1", status: "LIVE", scoreA: "1" },
    { matchId: "match-1", status: "LIVE", scoreA: "", scoreB: "0" },
    { matchId: "match-1", status: "LIVE", scoreA: "123456789012345678901234567890123", scoreB: "0" },
  ]) {
    await assert.rejects(
      publishMatchUpdateHandler(request(payload, true), firestore),
      (error: unknown) => error instanceof HttpsError && error.code === "invalid-argument",
    );
  }
  assert.equal((await firestore.collection("matches").doc("match-1").get()).get("scoreA"), "0");

  const updated = await publishMatchUpdateHandler(
    request({ matchId: "match-1", status: "LIVE", scoreA: "2", scoreB: "1" }, true),
    firestore,
  );
  assert.deepEqual(updated, { matchId: "match-1", status: "LIVE" });
  const stored = await firestore.collection("matches").doc("match-1").get();
  assert.equal(stored.get("scoreA"), "2");
  assert.equal(stored.get("scoreB"), "1");
  const feed = await firestore.collection("liveMatchFeed").doc("match-1").get();
  assert.equal(feed.get("scoreA"), "2");
  assert.equal(feed.get("scoreB"), "1");
  assert.ok(feed.get("updatedAt"));
});

test("organizer can transition a match from upcoming through live to completed", async () => {
  await firestore.collection("matches").doc("match-1").set(matchFixture());

  const live = await publishMatchUpdateHandler(
    request({ matchId: "match-1", status: "LIVE" }, true),
    firestore,
  );
  assert.deepEqual(live, { matchId: "match-1", status: "LIVE" });
  const liveFeed = await firestore.collection("liveMatchFeed").doc("match-1").get();
  assert.deepEqual(
    Object.keys(liveFeed.data() ?? {}).sort(),
    ["clockOrDetail", "matchId", "scoreA", "scoreB", "status", "updatedAt"],
  );
  assert.equal(liveFeed.get("status"), "LIVE");
  assert.equal(liveFeed.get("scoreA"), "0");
  assert.ok(liveFeed.get("updatedAt"));

  const completed = await publishMatchUpdateHandler(
    request(
      {
        matchId: "match-1",
        status: "COMPLETED",
        scoreA: "2",
        scoreB: "1",
        officialWinner: "TIET Patiala",
        officialBonusAnswers: { q_margin: "1 Goal", q_top: "Athlete A" },
      },
      true,
    ),
    firestore,
  );
  assert.deepEqual(completed, { matchId: "match-1", status: "COMPLETED" });
  const stored = await firestore.collection("matches").doc("match-1").get();
  assert.equal(stored.get("status"), "COMPLETED");
  assert.equal(stored.get("officialWinner"), "TIET Patiala");
  const completedFeed = await firestore.collection("liveMatchFeed").doc("match-1").get();
  assert.deepEqual(
    Object.keys(completedFeed.data() ?? {}).sort(),
    ["clockOrDetail", "matchId", "scoreA", "scoreB", "status", "updatedAt"],
  );
  assert.equal(completedFeed.get("status"), "COMPLETED");
  assert.equal(completedFeed.get("scoreA"), "2");
  assert.equal(completedFeed.get("officialWinner"), undefined);
  assert.ok(completedFeed.get("updatedAt"));
  const resultView = await listMatchesHandler(
    { data: {}, auth: { uid: "athlete-1", isOrganizer: false } },
    firestore,
  );
  assert.equal(resultView.matches[0].officialWinner, "TIET Patiala");
  assert.deepEqual(resultView.matches[0].officialBonusAnswers, {
    q_margin: "1 Goal",
    q_top: "Athlete A",
  });

  await assert.rejects(
    publishMatchUpdateHandler(
      request({ matchId: "match-1", status: "LIVE", scoreA: "9", scoreB: "9" }, true),
      firestore,
    ),
    (error: unknown) => error instanceof HttpsError && error.code === "failed-precondition",
  );
  const unchanged = await firestore.collection("matches").doc("match-1").get();
  const unchangedFeed = await firestore.collection("liveMatchFeed").doc("match-1").get();
  assert.equal(unchanged.get("scoreA"), "2");
  assert.equal(unchanged.get("scoreB"), "1");
  assert.equal(unchangedFeed.get("scoreA"), "2");
  assert.equal(unchangedFeed.get("scoreB"), "1");

  await assert.rejects(
    publishMatchUpdateHandler(
      request(
        {
          matchId: "match-1",
          status: "COMPLETED",
          scoreA: "3",
          scoreB: "0",
          officialWinner: "TIET Patiala",
          officialBonusAnswers: { q_margin: "1 Goal", q_top: "Athlete A" },
        },
        true,
      ),
      firestore,
    ),
    (error: unknown) => error instanceof HttpsError && error.code === "failed-precondition",
  );
  const unchangedAfterResubmission = await firestore.collection("matches").doc("match-1").get();
  assert.equal(unchangedAfterResubmission.get("scoreA"), "2");
  assert.equal(unchangedAfterResubmission.get("scoreB"), "1");
});

test("live updates carry clock text to the match and the live feed", async () => {
  await firestore.collection("matches").doc("match-1").set(matchFixture());
  const matchRef = firestore.collection("matches").doc("match-1");
  const feedRef = firestore.collection("liveMatchFeed").doc("match-1");

  await publishMatchUpdateHandler(
    request({ matchId: "match-1", status: "LIVE", clockOrDetail: "1st Half 00:00" }, true),
    firestore,
  );
  assert.equal((await matchRef.get()).get("clockOrDetail"), "1st Half 00:00");
  assert.equal((await feedRef.get()).get("clockOrDetail"), "1st Half 00:00");

  await publishMatchUpdateHandler(
    request({ matchId: "match-1", status: "LIVE", scoreA: "1", scoreB: "0" }, true),
    firestore,
  );
  assert.equal((await matchRef.get()).get("clockOrDetail"), "1st Half 00:00");
  assert.equal((await feedRef.get()).get("scoreA"), "1");

  // Clock-only update: scores are unchanged.
  await publishMatchUpdateHandler(
    request({ matchId: "match-1", status: "LIVE", clockOrDetail: "  2nd Half 35:10  " }, true),
    firestore,
  );
  const stored = await matchRef.get();
  assert.equal(stored.get("clockOrDetail"), "2nd Half 35:10");
  assert.equal(stored.get("scoreA"), "1");
  assert.equal(stored.get("scoreB"), "0");
  const feed = await feedRef.get();
  assert.equal(feed.get("clockOrDetail"), "2nd Half 35:10");
  assert.equal(feed.get("scoreA"), "1");
  assert.equal(stored.get("liveNotifyRequestedAt"), undefined);

  for (const payload of [
    { matchId: "match-1", status: "LIVE", clockOrDetail: "x".repeat(81) },
    { matchId: "match-1", status: "LIVE", clockOrDetail: 16.4 },
    { matchId: "match-1", status: "LIVE", scoreA: "2", scoreB: "0", notify: "yes" },
  ]) {
    await assert.rejects(
      publishMatchUpdateHandler(request(payload, true), firestore),
      (error: unknown) => error instanceof HttpsError && error.code === "invalid-argument",
    );
  }
  await assert.rejects(
    publishMatchUpdateHandler(request({ matchId: "match-1", status: "LIVE" }, true), firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "failed-precondition",
  );
  assert.equal((await matchRef.get()).get("clockOrDetail"), "2nd Half 35:10");

  await publishMatchUpdateHandler(
    request({ matchId: "match-1", status: "LIVE", clockOrDetail: "x".repeat(80) }, true),
    firestore,
  );
  assert.equal((await feedRef.get()).get("clockOrDetail"), "x".repeat(80));
});

test("only live updates sent with notify request a live-update push", async () => {
  await firestore.collection("matches").doc("match-1").set(matchFixture());
  const matchRef = firestore.collection("matches").doc("match-1");
  await publishMatchUpdateHandler(request({ matchId: "match-1", status: "LIVE" }, true), firestore);

  const beforeQuiet = (await matchRef.get()).data() ?? {};
  await publishMatchUpdateHandler(
    request({ matchId: "match-1", status: "LIVE", scoreA: "1", scoreB: "0" }, true),
    firestore,
  );
  const afterQuiet = (await matchRef.get()).data() ?? {};
  assert.equal(matchNotificationForUpdate(beforeQuiet, afterQuiet), null);

  await publishMatchUpdateHandler(
    request(
      { matchId: "match-1", status: "LIVE", scoreA: "2", scoreB: "0", clockOrDetail: "62'", notify: true },
      true,
    ),
    firestore,
  );
  const afterNotify = (await matchRef.get()).data() ?? {};
  assert.deepEqual(matchNotificationForUpdate(afterQuiet, afterNotify), {
    category: "liveUpdates",
    title: "TIET Patiala vs GNDU Amritsar — live update",
    body: "Score: 2 - 0 · 62'",
    throttled: true,
  });

  // A later update without notify does not reuse the earlier request.
  await publishMatchUpdateHandler(
    request({ matchId: "match-1", status: "LIVE", clockOrDetail: "63'" }, true),
    firestore,
  );
  const afterClock = (await matchRef.get()).data() ?? {};
  assert.equal(matchNotificationForUpdate(afterNotify, afterClock), null);

  // A clock-only update may still ask for a push.
  await publishMatchUpdateHandler(
    request({ matchId: "match-1", status: "LIVE", clockOrDetail: "Penalty", notify: true }, true),
    firestore,
  );
  const afterClockNotify = (await matchRef.get()).data() ?? {};
  assert.equal(matchNotificationForUpdate(afterClock, afterClockNotify)?.body, "Score: 2 - 0 · Penalty");
});

test("rejects invalid results and invalid match-state transitions", async () => {
  await firestore.collection("matches").doc("match-1").set(matchFixture());

  await assert.rejects(
    publishMatchUpdateHandler(
      request(
        {
          matchId: "match-1",
          status: "COMPLETED",
          scoreA: "2",
          scoreB: "1",
          officialWinner: "Unknown team",
          officialBonusAnswers: { q_margin: "1 Goal", q_top: "Athlete A" },
        },
        true,
      ),
      firestore,
    ),
    (error: unknown) => error instanceof HttpsError && error.code === "failed-precondition",
  );

  await publishMatchUpdateHandler(
    request({ matchId: "match-1", status: "LIVE" }, true),
    firestore,
  );
  await assert.rejects(
    publishMatchUpdateHandler(
      request(
        {
          matchId: "match-1",
          status: "COMPLETED",
          scoreA: "2",
          scoreB: "1",
          officialWinner: "Unknown team",
          officialBonusAnswers: { q_margin: "1 Goal", q_top: "Athlete A" },
        },
        true,
      ),
      firestore,
    ),
    (error: unknown) => error instanceof HttpsError && error.code === "invalid-argument",
  );
  const unchanged = await firestore.collection("matches").doc("match-1").get();
  const unchangedFeed = await firestore.collection("liveMatchFeed").doc("match-1").get();
  assert.equal(unchanged.get("status"), "LIVE");
  assert.equal(unchanged.get("scoreA"), "0");
  assert.equal(unchangedFeed.get("status"), "LIVE");
  assert.equal(unchangedFeed.get("scoreA"), "0");
});

test("clients cannot directly read or write authoritative match documents", async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  assert.ok(host);
  const endpoint =
    `http://${host}/v1/projects/${projectId}/databases/(default)/documents/matches/client-write`;

  const read = await fetch(endpoint);
  assert.equal(read.status, 403);

  const write = await fetch(endpoint, {
    method: "PATCH",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ fields: { status: { stringValue: "LIVE" } } }),
  });
  assert.equal(write.status, 403);

  const feedEndpoint =
    `http://${host}/v1/projects/${projectId}/databases/(default)/documents/liveMatchFeed/client-read`;
  const unauthenticatedFeedRead = await fetch(feedEndpoint);
  assert.equal(unauthenticatedFeedRead.status, 403);

  await firestore.collection("liveMatchFeed").doc("client-read").set({
    matchId: "client-read",
    status: "LIVE",
    scoreA: "1",
    scoreB: "0",
    updatedAt: new Date().toISOString(),
  });
  const authenticatedFeedRead = await fetch(feedEndpoint, {
    headers: { Authorization: `Bearer ${authenticatedIdToken}` },
  });
  assert.equal(authenticatedFeedRead.status, 200);

  const authenticatedFeedWrite = await fetch(feedEndpoint, {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${authenticatedIdToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ fields: { scoreA: { stringValue: "999" } } }),
  });
  assert.equal(authenticatedFeedWrite.status, 403);
});

test("notification device registrations are writable only by their owner", async () => {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  assert.ok(host);
  const deviceData = {
    fields: {
      token: { stringValue: "test-registration-token" },
      platform: { stringValue: "android" },
      profileComplete: { booleanValue: true },
    },
  };
  const ownDevice =
    `http://${host}/v1/projects/${projectId}/databases/(default)/documents/users/${authenticatedUid}/notificationDevices/device-1`;
  const otherDevice =
    `http://${host}/v1/projects/${projectId}/databases/(default)/documents/users/another-user/notificationDevices/device-1`;

  await firestore.collection("users").doc(authenticatedUid).set({ profileComplete: true });
  const ownWrite = await fetch(ownDevice, {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${authenticatedIdToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(deviceData),
  });
  assert.equal(ownWrite.status, 200);

  const crossUserWrite = await fetch(otherDevice, {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${authenticatedIdToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(deviceData),
  });
  assert.equal(crossUserWrite.status, 403);

  await firestore.collection("users").doc(authenticatedUid).set({ profileComplete: false });
  const incompleteProfileWrite = await fetch(ownDevice, {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${authenticatedIdToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(deviceData),
  });
  assert.equal(incompleteProfileWrite.status, 403);
});
