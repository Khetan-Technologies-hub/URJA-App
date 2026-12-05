import { FieldPath, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";

type HandlerRequest<T> = {
  data: T;
  auth: { uid: string } | null;
};

type PointSource = "PREDICTION" | "ATTENDANCE" | "BONUS" | "REDEMPTION";

type PointTransaction = {
  id: string;
  title: string;
  source: PointSource;
  pointsDelta: number;
  timestampLabel: string;
  detail: string;
};

type Account = {
  uid: string;
  name: string;
  college: string;
  points: number;
  accuracyPercent: number;
};

type IndividualLeaderboardEntry = Account & {
  isCurrentUser: boolean;
};

type CollegeStanding = {
  college: string;
  totalPoints: number;
  participantsCount: number;
  isUserCollege: boolean;
};

function requireAuthenticated(request: HandlerRequest<unknown>): { uid: string } {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in to access your points.");
  }
  return request.auth;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function requiredString(value: unknown, field: string): string {
  if (typeof value !== "string") {
    throw new HttpsError("data-loss", `Point record has an invalid ${field}.`);
  }
  return value;
}

function requiredNonNegativeInteger(value: unknown, field: string): number {
  if (typeof value !== "number" || !Number.isInteger(value) || value < 0) {
    throw new HttpsError("data-loss", `Points account has an invalid ${field}.`);
  }
  return value;
}

function requiredInteger(value: unknown, field: string): number {
  if (typeof value !== "number" || !Number.isInteger(value)) {
    throw new HttpsError("data-loss", `Point record has an invalid ${field}.`);
  }
  return value;
}

function readTransaction(
  id: string,
  value: Record<string, unknown>,
): PointTransaction {
  const source = value.source;
  if (
    value.id !== id ||
    (source !== "PREDICTION" &&
      source !== "ATTENDANCE" &&
      source !== "BONUS" &&
      source !== "REDEMPTION")
  ) {
    throw new HttpsError("data-loss", `Point transaction ${id} has an invalid stored schema.`);
  }
  const pointsDelta = requiredInteger(value.pointsDelta, "transaction amount");
  if ((source === "REDEMPTION" && pointsDelta >= 0) ||
      (source !== "REDEMPTION" && pointsDelta < 0)) {
    throw new HttpsError("data-loss", `Point transaction ${id} has an invalid point delta.`);
  }
  return {
    id,
    title: requiredString(value.title, "title"),
    source,
    pointsDelta,
    timestampLabel: requiredString(value.timestampLabel, "timestamp label"),
    detail: requiredString(value.detail, "detail"),
  };
}

export async function getMyPointLedgerHandler(
  request: HandlerRequest<unknown>,
  firestore: Firestore,
): Promise<{ transactions: PointTransaction[] }> {
  const { uid } = requireAuthenticated(request);
  const snapshot = await firestore
    .collection("pointLedgers")
    .doc(uid)
    .collection("transactions")
    .orderBy("createdAt", "desc")
    .orderBy(FieldPath.documentId())
    .get();

  return {
    transactions: snapshot.docs.map((document) =>
      readTransaction(document.id, document.data() as Record<string, unknown>),
    ),
  };
}

function readAccount(id: string, value: Record<string, unknown>): Account {
  if (value.uid !== id) {
    throw new HttpsError("data-loss", `Points account ${id} has an invalid identity.`);
  }
  const gradedPredictions = requiredNonNegativeInteger(
    value.gradedPredictions,
    "graded prediction count",
  );
  const scoringPredictions = requiredNonNegativeInteger(
    value.scoringPredictions,
    "scoring prediction count",
  );
  if (scoringPredictions > gradedPredictions) {
    throw new HttpsError("data-loss", `Points account ${id} has invalid accuracy totals.`);
  }

  return {
    uid: id,
    name: requiredString(value.name, "athlete name"),
    college: requiredString(value.college, "college"),
    points: requiredNonNegativeInteger(value.totalPoints, "total points"),
    accuracyPercent: gradedPredictions === 0
      ? 0
      : Math.floor((scoringPredictions * 100) / gradedPredictions),
  };
}

export async function getLeaderboardsHandler(
  request: HandlerRequest<unknown>,
  firestore: Firestore,
): Promise<{
  individuals: IndividualLeaderboardEntry[];
  colleges: CollegeStanding[];
}> {
  const { uid } = requireAuthenticated(request);
  const [accountsSnapshot, profileSnapshot] = await Promise.all([
    firestore.collection("pointsAccounts").get(),
    firestore.collection("users").doc(uid).get(),
  ]);
  const accounts = accountsSnapshot.docs.map((document) =>
    readAccount(document.id, document.data() as Record<string, unknown>),
  );
  let currentAccount = accounts.find((account) => account.uid === uid);
  if (!currentAccount) {
    const profile = profileSnapshot.data();
    currentAccount = {
      uid,
      name: typeof profile?.name === "string" && profile.name.trim() ? profile.name : uid,
      college: typeof profile?.college === "string" && profile.college.trim()
        ? profile.college
        : "Unassigned",
      points: 0,
      accuracyPercent: 0,
    };
    accounts.push(currentAccount);
  }

  const individuals = accounts
    .sort((left, right) =>
      right.points - left.points ||
      left.name.localeCompare(right.name) ||
      left.uid.localeCompare(right.uid),
    )
    .map((account): IndividualLeaderboardEntry => ({
      ...account,
      isCurrentUser: account.uid === uid,
    }));

  const collegesByName = new Map<string, CollegeStanding>();
  for (const account of accounts) {
    const standing = collegesByName.get(account.college) ?? {
      college: account.college,
      totalPoints: 0,
      participantsCount: 0,
      isUserCollege: account.college === currentAccount.college,
    };
    standing.totalPoints += account.points;
    standing.participantsCount += 1;
    collegesByName.set(account.college, standing);
  }

  return {
    individuals,
    colleges: [...collegesByName.values()].sort(
      (left, right) =>
        right.totalPoints - left.totalPoints || left.college.localeCompare(right.college),
    ),
  };
}
