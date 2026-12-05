import { initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { onCall } from "firebase-functions/v2/https";
import { listMatchesHandler, publishMatchUpdateHandler, toHandlerRequest } from "./matches.js";
import { listMyPredictionsHandler, savePredictionHandler } from "./predictions.js";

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
