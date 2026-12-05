import { getAuth } from "firebase-admin/auth";
import { initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { onDocumentUpdated } from "firebase-functions/v2/firestore";
import { onCall } from "firebase-functions/v2/https";
import { gradeCompletedMatchHandler } from "./grading.js";
import { listMatchesHandler, publishMatchUpdateHandler, toHandlerRequest } from "./matches.js";
import { listMyPredictionsHandler, savePredictionHandler } from "./predictions.js";
import { getLeaderboardsHandler, getMyPointLedgerHandler } from "./points.js";
import {
  awardWelcomeBonusHandler,
  getRewardsDataHandler,
  redeemGoodieHandler,
  registerTeamHandler,
  submitVenueCheckInHandler,
} from "./rewards.js";

initializeApp();

const firestore = getFirestore();

export const getMatches = onCall(async (request) =>
  listMatchesHandler(
    toHandlerRequest(
      request.data,
      request.auth
        ? { uid: request.auth.uid, organizerClaim: request.auth.token.organizer }
        : null,
    ),
    firestore,
  ),
);

export const publishMatchUpdate = onCall(async (request) =>
  publishMatchUpdateHandler(
    toHandlerRequest(
      request.data,
      request.auth
        ? { uid: request.auth.uid, organizerClaim: request.auth.token.organizer }
        : null,
    ),
    firestore,
  ),
);

export const savePrediction = onCall(async (request) =>
  savePredictionHandler(
    {
      data: request.data,
      auth: request.auth ? { uid: request.auth.uid } : null,
    },
    firestore,
  ),
);

export const getMyPredictions = onCall(async (request) =>
  listMyPredictionsHandler(
    {
      data: request.data,
      auth: request.auth ? { uid: request.auth.uid } : null,
    },
    firestore,
  ),
);

export const gradePredictionsOnResult = onDocumentUpdated(
  { document: "matches/{matchId}", retry: true },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (before?.status !== "LIVE" || after?.status !== "COMPLETED") return;
    await gradeCompletedMatchHandler(event.params.matchId, firestore);
  },
);

export const getMyPointLedger = onCall(async (request) =>
  getMyPointLedgerHandler(
    {
      data: request.data,
      auth: request.auth ? { uid: request.auth.uid } : null,
    },
    firestore,
  ),
);

export const getLeaderboards = onCall(async (request) =>
  getLeaderboardsHandler(
    {
      data: request.data,
      auth: request.auth ? { uid: request.auth.uid } : null,
    },
    firestore,
  ),
);

export const getRewardsData = onCall(async (request) =>
  getRewardsDataHandler(
    {
      data: request.data,
      auth: request.auth ? { uid: request.auth.uid } : null,
    },
    firestore,
  ),
);

export const awardWelcomeBonus = onCall(async (request) => {
  if (!request.auth) {
    return awardWelcomeBonusHandler({ data: {}, auth: null }, firestore);
  }
  const user = await getAuth().getUser(request.auth.uid);
  return awardWelcomeBonusHandler(
    {
      data: { authCreatedAtMillis: Date.parse(user.metadata.creationTime) },
      auth: { uid: request.auth.uid },
    },
    firestore,
  );
});

export const registerTeamForEvent = onCall(async (request) =>
  registerTeamHandler(
    {
      data: request.data,
      auth: request.auth ? { uid: request.auth.uid } : null,
    },
    firestore,
  ),
);

export const submitVenueCheckIn = onCall(async (request) =>
  submitVenueCheckInHandler(
    {
      data: request.data,
      auth: request.auth ? { uid: request.auth.uid } : null,
    },
    firestore,
  ),
);

export const redeemGoodie = onCall(async (request) =>
  redeemGoodieHandler(
    {
      data: request.data,
      auth: request.auth ? { uid: request.auth.uid } : null,
    },
    firestore,
  ),
);
