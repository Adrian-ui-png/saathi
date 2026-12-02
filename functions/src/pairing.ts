import * as crypto from "crypto";
import * as admin from "firebase-admin";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { sendNotificationToUsers } from "./notifications";

const CODE_TTL_MS = 10 * 60 * 1000; // 10 minutes
const REQUEST_TTL_MS = 24 * 60 * 60 * 1000; // 24 hours
const RATE_LIMIT_WINDOW_MS = 15 * 60 * 1000; // 15 minutes
const RATE_LIMIT_MAX_ATTEMPTS = 5;

const ALLOWED_RELATIONSHIPS = new Set([
  "SON",
  "DAUGHTER",
  "SPOUSE",
  "RELATIVE",
  "FRIEND",
  "OTHER",
]);

function hashPairingCode(code: string): string {
  const pepper = process.env.PAIRING_CODE_PEPPER || "saathi-pairing-salt-v1";
  return crypto.createHmac("sha256", pepper).update(code).digest("hex");
}

async function assertUserRole(uid: string, expectedRole: "elderly" | "family"): Promise<FirebaseFirestore.DocumentData> {
  const db = admin.firestore();
  const snap = await db.collection("users").doc(uid).get();
  if (!snap.exists) {
    throw new HttpsError("failed-precondition", "User profile not registered.");
  }
  const data = snap.data() ?? {};
  if (data.role !== expectedRole) {
    throw new HttpsError("permission-denied", `Only ${expectedRole} accounts can perform this action.`);
  }
  return data;
}

/**
 * Father's phone: generates a cryptographically random 8-digit pairing code,
 * stores only its HMAC-SHA256 hash with a 10-minute expiration, and invalidates
 * any older unused codes owned by this elderly account.
 */
export const generatePairingCode = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const elderlyUid = request.auth.uid;
  await assertUserRole(elderlyUid, "elderly");

  const db = admin.firestore();
  const now = Date.now();
  const expiresAtMs = now + CODE_TTL_MS;
  const plainCode = crypto.randomInt(10_000_000, 100_000_000).toString();
  const codeHash = hashPairingCode(plainCode);

  const previousActive = await db
    .collection("pairingCodes")
    .where("elderlyUid", "==", elderlyUid)
    .where("used", "==", false)
    .get();

  const batch = db.batch();
  previousActive.docs.forEach((doc) => {
    batch.update(doc.ref, {
      used: true,
      invalidatedAt: admin.firestore.Timestamp.fromMillis(now),
    });
  });

  batch.set(db.collection("pairingCodes").doc(codeHash), {
    codeHash,
    elderlyUid,
    used: false,
    createdAt: admin.firestore.Timestamp.fromMillis(now),
    expiresAt: admin.firestore.Timestamp.fromMillis(expiresAtMs),
  });

  await batch.commit();

  return {
    code: plainCode,
    expiresAtMillis: expiresAtMs,
    ttlSeconds: CODE_TTL_MS / 1000,
  };
});

/**
 * Son's phone: validates the 8-digit pairing code via hash lookup, enforces rate limits,
 * enforces single-use and 10-minute expiry, creates a pending pairing request requiring
 * explicit approval from the elderly user, and notifies the elderly user via FCM.
 */
export const submitPairingRequest = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const familyUid = request.auth.uid;
  const familyUser = await assertUserRole(familyUid, "family");

  const rawCode = typeof request.data?.code === "string" ? request.data.code.replace(/\D/g, "") : "";
  if (!/^\d{8}$/.test(rawCode)) {
    throw new HttpsError("invalid-argument", "Pairing code must be an 8-digit number.");
  }

  const rawRel = typeof request.data?.relationship === "string"
    ? request.data.relationship.trim().toUpperCase()
    : "SON";
  const relationship = ALLOWED_RELATIONSHIPS.has(rawRel) ? rawRel : "OTHER";

  const db = admin.firestore();
  const now = Date.now();
  const limitRef = db.collection("pairingAttemptLimits").doc(familyUid);
  const codeHash = hashPairingCode(rawCode);
  const codeRef = db.collection("pairingCodes").doc(codeHash);

  const result = await db.runTransaction(async (tx) => {
    const limitSnap = await tx.get(limitRef);
    let windowStart = now;
    let attempts = 0;

    if (limitSnap.exists) {
      const prevStart = limitSnap.get("windowStartMillis") ?? 0;
      const prevAttempts = limitSnap.get("attempts") ?? 0;
      if (now - prevStart < RATE_LIMIT_WINDOW_MS) {
        windowStart = prevStart;
        attempts = prevAttempts;
      }
    }

    if (attempts >= RATE_LIMIT_MAX_ATTEMPTS) {
      throw new HttpsError(
        "resource-exhausted",
        "Too many pairing attempts. Please wait 15 minutes before trying again."
      );
    }

    tx.set(
      limitRef,
      {
        windowStartMillis: windowStart,
        attempts: attempts + 1,
        lastAttemptAt: admin.firestore.Timestamp.fromMillis(now),
      },
      { merge: true }
    );

    const codeSnap = await tx.get(codeRef);
    if (!codeSnap.exists) {
      throw new HttpsError("not-found", "Invalid pairing code.");
    }

    const codeData = codeSnap.data() ?? {};
    const elderlyUid = codeData.elderlyUid as string | undefined;
    const used = Boolean(codeData.used);
    const expiresAtTs = codeData.expiresAt as admin.firestore.Timestamp | undefined;

    if (!elderlyUid) {
      throw new HttpsError("not-found", "Invalid pairing code.");
    }
    if (used) {
      throw new HttpsError("failed-precondition", "This pairing code has already been used.");
    }
    if (!expiresAtTs || expiresAtTs.toMillis() <= now) {
      throw new HttpsError("deadline-exceeded", "This pairing code has expired. Ask for a new code.");
    }
    if (elderlyUid === familyUid) {
      throw new HttpsError("invalid-argument", "You cannot pair an account with itself.");
    }

    const existingMemberRef = db
      .collection("elderlyProfiles")
      .doc(elderlyUid)
      .collection("familyMembers")
      .doc(familyUid);
    const existingMember = await tx.get(existingMemberRef);
    if (existingMember.exists) {
      throw new HttpsError("already-exists", "Your account is already connected to this senior profile.");
    }

    // Consume single-use code atomically
    tx.update(codeRef, {
      used: true,
      usedBy: familyUid,
      usedAt: admin.firestore.Timestamp.fromMillis(now),
    });

    const requestRef = db.collection("pairingRequests").doc();
    tx.set(requestRef, {
      elderlyUid,
      familyUid,
      familyName: familyUser.name || "Family Member",
      familyEmail: familyUser.email || "",
      relationship,
      status: "pending",
      createdAt: admin.firestore.Timestamp.fromMillis(now),
      expiresAt: admin.firestore.Timestamp.fromMillis(now + REQUEST_TTL_MS),
      approvedAt: null,
    });

    return {
      requestId: requestRef.id,
      elderlyUid,
      familyName: (familyUser.name as string) || "Family Member",
      relationship,
    };
  });

  await sendNotificationToUsers([result.elderlyUid], {
    type: "NEW_PAIRING_REQUEST",
    title: "New Family Connection Request",
    body: `${result.familyName} wants to connect to your Saathi.`,
    channelId: "saathi_pairing_requests",
    highPriority: true,
    data: {
      requestId: result.requestId,
      familyUid,
      familyName: result.familyName,
      relationship: result.relationship,
    },
  });

  return {
    requestId: result.requestId,
    elderlyUid: result.elderlyUid,
    status: "pending",
  };
});

/**
 * Father's phone: atomically approves or rejects a pending pairing request.
 * Only when explicitly approved by the elderly account is `familyMembers/{familyUid}` created.
 */
export const respondToPairingRequest = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const elderlyUid = request.auth.uid;
  await assertUserRole(elderlyUid, "elderly");

  const requestId = typeof request.data?.requestId === "string" ? request.data.requestId.trim() : "";
  const approve = Boolean(request.data?.approve);
  if (!requestId) {
    throw new HttpsError("invalid-argument", "requestId is required.");
  }

  const requestedPerms = (request.data?.permissions as Record<string, unknown> | undefined) ?? {};
  const permissions = {
    canManageLanguage: requestedPerms.canManageLanguage !== false,
    canManageAccessibility: requestedPerms.canManageAccessibility !== false,
    canManageShortcuts: requestedPerms.canManageShortcuts !== false,
    canManageContacts: requestedPerms.canManageContacts !== false,
    canManageEmergencySettings: requestedPerms.canManageEmergencySettings !== false,
    canViewLocation: requestedPerms.canViewLocation !== false,
  };

  const db = admin.firestore();
  const now = Date.now();
  const requestRef = db.collection("pairingRequests").doc(requestId);
  const elderlyProfileRef = db.collection("elderlyProfiles").doc(elderlyUid);

  const outcome = await db.runTransaction(async (tx) => {
    const reqSnap = await tx.get(requestRef);
    if (!reqSnap.exists) {
      throw new HttpsError("not-found", "Pairing request not found.");
    }
    const reqData = reqSnap.data() ?? {};
    if (reqData.elderlyUid !== elderlyUid) {
      throw new HttpsError("permission-denied", "Only the senior user can respond to this request.");
    }
    if (reqData.status !== "pending") {
      throw new HttpsError("failed-precondition", "This pairing request was already processed.");
    }

    const expiresAtTs = reqData.expiresAt as admin.firestore.Timestamp | undefined;
    if (expiresAtTs && expiresAtTs.toMillis() <= now) {
      tx.update(requestRef, { status: "expired" });
      throw new HttpsError("deadline-exceeded", "This pairing request has expired.");
    }

    const familyUid = reqData.familyUid as string;
    const relationship = (reqData.relationship as string) || "OTHER";
    const familyName = (reqData.familyName as string) || "Family Member";
    const profileSnap = await tx.get(elderlyProfileRef);
    const elderlyName = (profileSnap.get("name") as string) || "Parent";

    if (approve) {
      tx.update(requestRef, {
        status: "approved",
        approvedAt: admin.firestore.Timestamp.fromMillis(now),
      });

      tx.set(elderlyProfileRef.collection("familyMembers").doc(familyUid), {
        familyUid,
        familyName,
        relationship,
        linkedAt: admin.firestore.Timestamp.fromMillis(now),
        permissions,
      });

      tx.update(elderlyProfileRef, {
        linkedFamilyMembers: admin.firestore.FieldValue.arrayUnion(familyUid),
        updatedAt: admin.firestore.Timestamp.fromMillis(now),
      });

      tx.set(
        db.collection("users").doc(familyUid),
        {
          linkedElderlyIds: admin.firestore.FieldValue.arrayUnion(elderlyUid),
          updatedAt: admin.firestore.Timestamp.fromMillis(now),
        },
        { merge: true }
      );
    } else {
      tx.update(requestRef, {
        status: "rejected",
        rejectedAt: admin.firestore.Timestamp.fromMillis(now),
      });
    }

    return {
      familyUid,
      elderlyName,
      status: approve ? "approved" : "rejected",
    };
  });

  await sendNotificationToUsers([outcome.familyUid], {
    type: approve ? "PAIRING_APPROVED" : "PAIRING_REJECTED",
    title: approve ? "Connection Approved" : "Connection Declined",
    body: approve
      ? `You are now connected to ${outcome.elderlyName}'s Saathi.`
      : `${outcome.elderlyName} declined the pairing request.`,
    channelId: "saathi_pairing_updates",
    highPriority: approve,
    data: {
      requestId,
      elderlyUid,
      status: outcome.status,
    },
  });

  return {
    requestId,
    elderlyUid,
    status: outcome.status,
  };
});

/**
 * Unlinks a family member atomically from both `elderlyProfiles/{elderlyUid}/familyMembers/{familyUid}`
 * and `users/{familyUid}.linkedElderlyIds`.
 */
export const revokeFamilyLink = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const callerUid = request.auth.uid;
  const elderlyUid = typeof request.data?.elderlyUid === "string" ? request.data.elderlyUid : callerUid;
  const familyUid = typeof request.data?.familyUid === "string" ? request.data.familyUid : "";

  if (!familyUid) {
    throw new HttpsError("invalid-argument", "familyUid is required.");
  }
  if (callerUid !== elderlyUid && callerUid !== familyUid) {
    throw new HttpsError("permission-denied", "Only the senior or linked family member can remove this link.");
  }

  const db = admin.firestore();
  const elderlyRef = db.collection("elderlyProfiles").doc(elderlyUid);
  const memberRef = elderlyRef.collection("familyMembers").doc(familyUid);
  const familyUserRef = db.collection("users").doc(familyUid);

  await db.runTransaction(async (tx) => {
    tx.delete(memberRef);
    tx.update(elderlyRef, {
      linkedFamilyMembers: admin.firestore.FieldValue.arrayRemove(familyUid),
      updatedAt: admin.firestore.Timestamp.fromMillis(Date.now()),
    });
    tx.set(
      familyUserRef,
      {
        linkedElderlyIds: admin.firestore.FieldValue.arrayRemove(elderlyUid),
        updatedAt: admin.firestore.Timestamp.fromMillis(Date.now()),
      },
      { merge: true }
    );
  });

  return { elderlyUid, familyUid, removed: true };
});
