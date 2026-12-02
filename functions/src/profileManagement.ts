import * as admin from "firebase-admin";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { onDocumentUpdated } from "firebase-functions/v2/firestore";
import { sendNotificationToUsers } from "./notifications";

const VALID_LANGUAGES = new Set(["en", "ml", "hi"]);
const VALID_TEXT_SIZES = new Set(["NORMAL", "LARGE", "EXTRA_LARGE"]);
const DEFAULT_SHORTCUTS = [
  "CALL_FAMILY",
  "MY_CONTACTS",
  "MY_APPS",
  "TALK_TO_SAATHI",
  "DAILY_CHECKIN",
  "DIGITAL_GUARD",
];

/**
 * Assigns role ("elderly" | "family") securely on the server, stamps custom Auth claims,
 * creates `users/{uid}`, and initializes `elderlyProfiles/{uid}` for elderly users.
 * Existing roles cannot be modified or escalated by subsequent client calls.
 */
export const registerUserRole = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }

  const uid = request.auth.uid;
  const email = request.auth.token.email ?? (typeof request.data?.email === "string" ? request.data.email.trim() : "");
  const name = typeof request.data?.name === "string" ? request.data.name.trim() : "";
  const requestedRole = typeof request.data?.role === "string" ? request.data.role.trim().toLowerCase() : "";
  const profilePhoto = typeof request.data?.profilePhoto === "string" ? request.data.profilePhoto : "";

  if (requestedRole !== "elderly" && requestedRole !== "family") {
    throw new HttpsError("invalid-argument", "Role must be 'elderly' or 'family'.");
  }
  if (name.length < 1 || name.length > 80) {
    throw new HttpsError("invalid-argument", "Please provide a valid full name.");
  }

  const db = admin.firestore();
  const userRef = db.collection("users").doc(uid);
  const existingUser = await userRef.get();
  const now = admin.firestore.Timestamp.now();

  if (existingUser.exists) {
    const existingRole = existingUser.get("role");
    if (existingRole && existingRole !== requestedRole) {
      throw new HttpsError(
        "permission-denied",
        `This account is registered as ${existingRole} and cannot switch roles.`
      );
    }
  }

  await admin.auth().setCustomUserClaims(uid, { role: requestedRole });

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(userRef);
    if (!snap.exists) {
      tx.set(userRef, {
        uid,
        name,
        email,
        role: requestedRole,
        profilePhoto,
        linkedElderlyIds: [],
        createdAt: now,
        updatedAt: now,
      });
    } else {
      tx.update(userRef, {
        name,
        ...(profilePhoto ? { profilePhoto } : {}),
        updatedAt: now,
      });
    }

    if (requestedRole === "elderly") {
      const profileRef = db.collection("elderlyProfiles").doc(uid);
      const profileSnap = await tx.get(profileRef);
      if (!profileSnap.exists) {
        tx.set(profileRef, {
          name,
          honorificName: name.split(/\s+/)[0] || "Parent",
          preferredLanguage: "en",
          textSize: "LARGE",
          simplifiedMode: false,
          voiceAssistantEnabled: true,
          homeShortcuts: DEFAULT_SHORTCUTS,
          scamLinkWarnings: true,
          dailyCheckInReminder: true,
          locationSharingEnabled: true,
          sosCountdownSeconds: 5,
          linkedFamilyMembers: [],
          createdAt: now,
          updatedAt: now,
          updatedAtMillis: Date.now(),
          updatedByRole: "SENIOR",
        });
      }
    }
  });

  return { uid, role: requestedRole, name, email };
});

/**
 * Allows the elderly owner or an authorized linked family member with matching permissions
 * to update remote language, accessibility, shortcuts, or emergency settings.
 */
export const updateElderlyRemoteSettings = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }

  const callerUid = request.auth.uid;
  const elderlyUid = typeof request.data?.elderlyUid === "string" ? request.data.elderlyUid.trim() : "";
  const settings = request.data?.settings as Record<string, unknown> | undefined;

  if (!elderlyUid || !settings || typeof settings !== "object") {
    throw new HttpsError("invalid-argument", "elderlyUid and settings are required.");
  }

  const db = admin.firestore();
  const profileRef = db.collection("elderlyProfiles").doc(elderlyUid);
  const isOwner = callerUid === elderlyUid;

  let perms: Record<string, boolean> = {};
  if (!isOwner) {
    const memberSnap = await profileRef.collection("familyMembers").doc(callerUid).get();
    if (!memberSnap.exists) {
      throw new HttpsError("permission-denied", "You are not linked to this elderly profile.");
    }
    perms = (memberSnap.get("permissions") as Record<string, boolean>) ?? {};
  }

  const updates: Record<string, unknown> = {};

  if ("preferredLanguage" in settings) {
    if (!isOwner && !perms.canManageLanguage) {
      throw new HttpsError("permission-denied", "Permission denied for language changes.");
    }
    const lang = String(settings.preferredLanguage);
    if (!VALID_LANGUAGES.has(lang)) {
      throw new HttpsError("invalid-argument", "Unsupported language code.");
    }
    updates.preferredLanguage = lang;
  }

  if ("textSize" in settings) {
    if (!isOwner && !perms.canManageAccessibility) {
      throw new HttpsError("permission-denied", "Permission denied for accessibility changes.");
    }
    const sz = String(settings.textSize);
    if (!VALID_TEXT_SIZES.has(sz)) {
      throw new HttpsError("invalid-argument", "Invalid textSize.");
    }
    updates.textSize = sz;
  }

  if ("simplifiedMode" in settings) {
    if (!isOwner && !perms.canManageAccessibility) {
      throw new HttpsError("permission-denied", "Permission denied for simplifiedMode.");
    }
    updates.simplifiedMode = Boolean(settings.simplifiedMode);
  }

  if ("voiceAssistantEnabled" in settings) {
    if (!isOwner && !perms.canManageAccessibility) {
      throw new HttpsError("permission-denied", "Permission denied for voiceAssistantEnabled.");
    }
    updates.voiceAssistantEnabled = Boolean(settings.voiceAssistantEnabled);
  }

  if ("homeShortcuts" in settings && Array.isArray(settings.homeShortcuts)) {
    if (!isOwner && !perms.canManageShortcuts) {
      throw new HttpsError("permission-denied", "Permission denied for homeShortcuts.");
    }
    updates.homeShortcuts = settings.homeShortcuts.map(String);
  }

  for (const flagKey of ["scamLinkWarnings", "dailyCheckInReminder", "locationSharingEnabled"]) {
    if (flagKey in settings) {
      if (!isOwner && !perms.canManageEmergencySettings) {
        throw new HttpsError("permission-denied", `Permission denied for ${flagKey}.`);
      }
      updates[flagKey] = Boolean(settings[flagKey]);
    }
  }

  if ("sosCountdownSeconds" in settings) {
    if (!isOwner && !perms.canManageEmergencySettings) {
      throw new HttpsError("permission-denied", "Permission denied for sosCountdownSeconds.");
    }
    const secs = Number(settings.sosCountdownSeconds);
    if (!Number.isInteger(secs) || secs < 0 || secs > 30) {
      throw new HttpsError("invalid-argument", "sosCountdownSeconds must be 0..30.");
    }
    updates.sosCountdownSeconds = secs;
  }

  if (Object.keys(updates).length === 0) {
    return { updated: false };
  }

  const nowMs = Date.now();
  updates.updatedByRole = isOwner ? "SENIOR" : "FAMILY";
  updates.updatedAtMillis = nowMs;
  updates.updatedAt = admin.firestore.Timestamp.fromMillis(nowMs);

  await profileRef.update(updates);
  return { updated: true, updatedAtMillis: nowMs };
});

/**
 * Firestore trigger: whenever a family member updates `elderlyProfiles/{elderlyUid}`,
 * send an FCM notification (`REMOTE_SETTINGS_UPDATED`) so father's device stays informed.
 */
export const onElderlyProfileUpdated = onDocumentUpdated(
  "elderlyProfiles/{elderlyUid}",
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after) return;

    if (after.updatedByRole !== "FAMILY" || before.updatedAtMillis === after.updatedAtMillis) {
      return;
    }

    const elderlyUid = event.params.elderlyUid;
    await sendNotificationToUsers([elderlyUid], {
      type: "REMOTE_SETTINGS_UPDATED",
      title: "Saathi Settings Updated",
      body: "Your family updated your settings.",
      channelId: "saathi_remote_settings",
      highPriority: false,
      data: {
        elderlyUid,
        preferredLanguage: String(after.preferredLanguage ?? "en"),
        textSize: String(after.textSize ?? "LARGE"),
      },
    });
  }
);
