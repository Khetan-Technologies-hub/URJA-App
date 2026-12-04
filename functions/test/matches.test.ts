import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { deleteApp, initializeApp, type App } from "firebase-admin/app";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import {
  listMatchesHandler,
  publishMatchUpdateHandler,
  toHandlerRequest,
} from "../src/matches.js";

const projectId = "demo-urja-functions";
let app: App;
let firestore: Firestore;

type TestRequest = {
  data: unknown;
  auth: { uid: string; isOrganizer: boolean } | null;
};

function request(data: unknown, authenticatedAsOrganizer = false): TestRequest {
  return {
    data,
    auth: authenticatedAsOrganizer
      ? { uid: "organizer-1", isOrganizer: true }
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
  app = initializeApp({ projectId }, "matches-tests");
  firestore = getFirestore(app);
});

beforeEach(async () => {
  const existing = await firestore.collection("matches").get();
  await Promise.all(existing.docs.map((document) => document.ref.delete()));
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

test("only an organizer can publish a match update", async () => {
  await firestore.collection("matches").doc("match-1").set(matchFixture());

  await assert.rejects(
    publishMatchUpdateHandler(request({ matchId: "match-1", status: "LIVE" }), firestore),
    (error: unknown) => error instanceof HttpsError && error.code === "permission-denied",
  );
  assert.equal((await firestore.collection("matches").doc("match-1").get()).get("status"), "UPCOMING");
});

test("organizer can transition a match from upcoming through live to completed", async () => {
  await firestore.collection("matches").doc("match-1").set(matchFixture());

  const live = await publishMatchUpdateHandler(
    request({ matchId: "match-1", status: "LIVE" }, true),
    firestore,
  );
  assert.deepEqual(live, { matchId: "match-1", status: "LIVE" });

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
  const resultView = await listMatchesHandler(
    { data: {}, auth: { uid: "athlete-1", isOrganizer: false } },
    firestore,
  );
  assert.equal(resultView.matches[0].officialWinner, "TIET Patiala");
  assert.deepEqual(resultView.matches[0].officialBonusAnswers, {
    q_margin: "1 Goal",
    q_top: "Athlete A",
  });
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
});
