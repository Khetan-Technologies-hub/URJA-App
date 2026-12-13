import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore, Timestamp } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { logger } from "firebase-functions";
import { onDocumentUpdated } from "firebase-functions/v2/firestore";
import { onCall } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { auth as authV1 } from "firebase-functions/v1";
import { deleteAccountHandler } from "./accounts.js";
import { listAdminUsersHandler, setAdminRoleHandler } from "./admin.js";
import { getAuditLogHandler } from "./audit.js";
import {
  listCatalogHandler,
  upsertCollegeHandler,
  upsertEventHandler,
  upsertSportHandler,
  upsertTeamHandler,
  upsertVenueHandler,
} from "./catalog.js";
import {
  claimVenueCheckInHandler,
  getVenueCheckInHandler,
  startVenueCheckInHandler,
  listCheckInSitesHandler,
  upsertCheckInSiteHandler,
} from "./checkins.js";
import { listMatchesHandler, publishMatchUpdateHandler, toHandlerRequest } from "./matches.js";
import {
  claimLiveUpdateSlot,
  matchNotificationForUpdate,
  sendMatchNotification,
  sendUpcomingMatchReminders,
} from "./notifications.js";
import {
  factCheckContentHandler,
  listContentHandler,
  upsertEraContentHandler,
  upsertFestConfigHandler,
  upsertFutureChampionHandler,
  upsertHeritageSportHandler,
  upsertLegendHandler,
  upsertPastEditionHandler,
  upsertUdaanMilestoneHandler,
} from "./content.js";
import { getMyPredictionsHandler, savePredictionHandler } from "./predictions.js";
import {
  cancelAnnouncementHandler,
  previewMatchAnnouncementHandler,
  saveAnnouncementHandler,
  sendAnnouncementHandler,
  sendDueAnnouncements,
} from "./announcements.js";
import { gradeCompletedMatch, isCompletion } from "./grading.js";
import {
  adjustPointsHandler,
  awardWelcomeBonusHandler,
  getLeaderboardsHandler,
  getMyPointLedgerHandler,
  getMyRankHandler,
  getPointsConfigHandler,
  rebuildLeaderboards,
  updatePointsConfigHandler,
} from "./points.js";
import { getAdminMatchesHandler, importFixturesHandler, upsertFixtureHandler } from "./fixtures.js";
import { toAdminRequest } from "./roles.js";
import { applyPendingAssignments } from "./assignments.js";
import {
  assignSportCoordinatorHandler,
  getMyAdminProfileHandler,
  getScoringDefinitionsHandler,
  listCoordinatorsHandler,
} from "./coordinators.js";
import { assignMatchOrganiserHandler, listMatchOrganisersHandler } from "./matchOrganisers.js";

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
        ? {
            uid: request.auth.uid,
            organizerClaim: request.auth.token.organizer,
            roleClaim: request.auth.token.role,
            sportIdsClaim: request.auth.token.sportIds,
          }
        : null,
    ),
    firestore,
  ),
);

// Venue check-in (#85). The uid comes from Firebase Auth only; any uid in the request is ignored.
const checkInRequest = (request: { data: unknown; auth?: { uid: string } }) => ({
  data: request.data,
  auth: request.auth ? { uid: request.auth.uid } : null,
});

export const getVenueCheckIn = onCall(async (request) =>
  getVenueCheckInHandler(checkInRequest(request), firestore),
);

export const startVenueCheckIn = onCall(async (request) =>
  startVenueCheckInHandler(checkInRequest(request), firestore),
);

export const claimVenueCheckIn = onCall(async (request) =>
  claimVenueCheckInHandler(checkInRequest(request), firestore),
);

// Predictions (#100). The uid comes from Firebase Auth only; any uid in the request is ignored.
export const savePrediction = onCall(async (request) =>
  savePredictionHandler(checkInRequest(request), firestore),
);

export const getMyPredictions = onCall(async (request) =>
  getMyPredictionsHandler(checkInRequest(request), firestore),
);

export const setAdminRole = onCall(async (request) =>
  setAdminRoleHandler(toAdminRequest(request.data, request.auth), firestore, getAuth()),
);

// Sports coordinators and per-match organisers (#156). The owner makes coordinators per sport;
// the owner or the sport's coordinator picks each match's organisers; anyone reads their own profile.
export const assignSportCoordinator = onCall(async (request) =>
  assignSportCoordinatorHandler(toAdminRequest(request.data, request.auth), firestore, getAuth()),
);

export const listCoordinators = onCall(async (request) =>
  listCoordinatorsHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const assignMatchOrganiser = onCall(async (request) =>
  assignMatchOrganiserHandler(toAdminRequest(request.data, request.auth), firestore, getAuth()),
);

export const listMatchOrganisers = onCall(async (request) =>
  listMatchOrganisersHandler(toAdminRequest(request.data, request.auth), firestore, getAuth()),
);

export const getScoringDefinitions = onCall(async (request) =>
  getScoringDefinitionsHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const getMyAdminProfile = onCall(async (request) =>
  getMyAdminProfileHandler(toAdminRequest(request.data, request.auth), firestore, getAuth()),
);

/** Applies pending coordinator sports and match invitations when an account is first created. */
export const applyPendingAssignmentsOnSignUp = authV1.user().onCreate(async (user) => {
  await applyPendingAssignments(firestore, getAuth(), user);
});

export const listAdminUsers = onCall(async (request) =>
  listAdminUsersHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const getAuditLog = onCall(async (request) =>
  getAuditLogHandler(toAdminRequest(request.data, request.auth), firestore),
);

// Fest catalogue (#96). Owner; coordinators for their sports' events and teams (#156).
export const upsertSport = onCall(async (request) =>
  upsertSportHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const upsertEvent = onCall(async (request) =>
  upsertEventHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const upsertCollege = onCall(async (request) =>
  upsertCollegeHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const upsertTeam = onCall(async (request) =>
  upsertTeamHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const upsertVenue = onCall(async (request) =>
  upsertVenueHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const listCatalog = onCall(async (request) =>
  listCatalogHandler(toAdminRequest(request.data, request.auth), firestore),
);

// Fest settings and editorial content (#106). Owner or organiser; a second person fact-checks.
export const upsertFestConfig = onCall(async (request) => upsertFestConfigHandler(toAdminRequest(request.data, request.auth), firestore));
export const upsertEraContent = onCall(async (request) => upsertEraContentHandler(toAdminRequest(request.data, request.auth), firestore));
export const upsertHeritageSport = onCall(async (request) => upsertHeritageSportHandler(toAdminRequest(request.data, request.auth), firestore));
export const upsertLegend = onCall(async (request) => upsertLegendHandler(toAdminRequest(request.data, request.auth), firestore));
export const upsertPastEdition = onCall(async (request) => upsertPastEditionHandler(toAdminRequest(request.data, request.auth), firestore));
export const upsertUdaanMilestone = onCall(async (request) => upsertUdaanMilestoneHandler(toAdminRequest(request.data, request.auth), firestore));
export const upsertFutureChampion = onCall(async (request) => upsertFutureChampionHandler(toAdminRequest(request.data, request.auth), firestore));
export const factCheckContent = onCall(async (request) => factCheckContentHandler(toAdminRequest(request.data, request.auth), firestore));
export const listContent = onCall(async (request) => listContentHandler(toAdminRequest(request.data, request.auth), firestore));
// Points (#101). Athletes read their own; owners configure and adjust; grading runs on completion.
const signedIn = (request: { data: unknown; auth?: { uid: string } }) => ({
  data: request.data,
  auth: request.auth ? { uid: request.auth.uid } : null,
});

// Account deletion (App Store 5.1.1(v)). The uid and sign-in time come from Firebase Auth only.
export const deleteAccount = onCall({ timeoutSeconds: 120 }, async (request) =>
  deleteAccountHandler(
    { data: request.data, auth: request.auth ? { uid: request.auth.uid, token: request.auth.token } : null },
    firestore,
    getAuth(),
  ),
);

export const awardWelcomeBonus = onCall(async (request) => awardWelcomeBonusHandler(signedIn(request), firestore));
export const getMyPointLedger = onCall(async (request) => getMyPointLedgerHandler(signedIn(request), firestore));
export const getLeaderboards = onCall(async (request) => getLeaderboardsHandler(signedIn(request), firestore));
export const getMyRank = onCall(async (request) => getMyRankHandler(signedIn(request), firestore));
export const getPointsConfig = onCall(async (request) => getPointsConfigHandler(signedIn(request), firestore));
export const updatePointsConfig = onCall(async (request) => updatePointsConfigHandler(toAdminRequest(request.data, request.auth), firestore));
export const adjustPoints = onCall(async (request) => adjustPointsHandler(toAdminRequest(request.data, request.auth), firestore));

/**
 * Grades every prediction once a match goes LIVE → COMPLETED. Retries are safe (idempotent).
 * Predictions are graded one transaction each, so a busy match gets the 9-minute event maximum
 * rather than the 60-second default. Needs the collection-group index on `matchId` (#143).
 */
export const gradeMatchOnCompletion = onDocumentUpdated({ document: "matches/{matchId}", retry: true, timeoutSeconds: 540 }, async (event) => {
  if (!isCompletion(event.data?.before.data(), event.data?.after.data())) return;
  const result = await gradeCompletedMatch(firestore, event.params.matchId);
  logger.info("Graded predictions.", result);
});

/** Keeps the leaderboards fresh even when nothing is graded (profile names, adjustments). */
export const rebuildLeaderboardsHourly = onSchedule("every 60 minutes", async () => {
  await rebuildLeaderboards(firestore);
});

// Fixtures (#97). Owner, or coordinators for their sports, write (#156); admin roles read drafts.
export const upsertFixture = onCall(async (request) =>
  upsertFixtureHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const importFixtures = onCall(async (request) =>
  importFixturesHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const getAdminMatches = onCall(async (request) =>
  getAdminMatchesHandler(toAdminRequest(request.data, request.auth), firestore),
);

// Check-in site settings (#103): organisers write them, staff read them.
export const upsertCheckInSite = onCall(async (request) =>
  upsertCheckInSiteHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const listCheckInSites = onCall(async (request) =>
  listCheckInSitesHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const deliverMatchNotifications = onDocumentUpdated(
  { document: "matches/{matchId}", retry: true },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after) return;

    const notification = matchNotificationForUpdate(before, after);
    if (!notification) return;

    const occurredAt = Timestamp.fromDate(new Date(event.time));
    if (
      notification.throttled &&
      !(await claimLiveUpdateSlot(firestore, event.params.matchId, event.id, occurredAt))
    ) {
      logger.info("Skipped a live-update push inside the per-match interval.", {
        matchId: event.params.matchId,
        eventId: event.id,
      });
      return;
    }

    await sendMatchNotification(
      firestore,
      getMessaging(),
      event.params.matchId,
      event.id,
      notification,
      occurredAt,
    );
  },
);

// Organiser announcements (#108). Pushes are only ever sent from here, never from a client.
export const saveAnnouncement = onCall(async (request) =>
  saveAnnouncementHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const previewMatchAnnouncement = onCall(async (request) =>
  previewMatchAnnouncementHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const sendAnnouncement = onCall(async (request) =>
  sendAnnouncementHandler(toAdminRequest(request.data, request.auth), firestore, getMessaging()),
);

export const cancelAnnouncement = onCall(async (request) =>
  cancelAnnouncementHandler(toAdminRequest(request.data, request.auth), firestore),
);

export const sendScheduledAnnouncements = onSchedule(
  { schedule: "every 1 minutes", retryCount: 3 },
  async () => {
    await sendDueAnnouncements(firestore, getMessaging());
  },
);

export const remindUpcomingMatches = onSchedule(
  { schedule: "every 1 minutes", retryCount: 3 },
  async () => {
    await sendUpcomingMatchReminders(firestore, getMessaging(), new Date());
  },
);
