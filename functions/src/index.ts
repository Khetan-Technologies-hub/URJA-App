import { initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { onDocumentUpdated } from "firebase-functions/v2/firestore";
import { onCall } from "firebase-functions/v2/https";
import { gradeCompletedMatchHandler } from "./grading.js";
import { listMatchesHandler, publishMatchUpdateHandler, toHandlerRequest } from "./matches.js";
import { listMyPredictionsHandler, savePredictionHandler } from "./predictions.js";
import { getLeaderboardsHandler, getMyPointLedgerHandler } from "./points.js";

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
