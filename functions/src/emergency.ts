import * as admin from "firebase-admin";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { sendNotificationToUsers } from "./notifications";

/**
 * Records an emergency SOS event from the elderly user's device alongside native SIM SMS.
 */
export const recordEmergencyAlert = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }

  const elderlyUid = request.auth.uid;
  const latitude = typeof request.data?.latitude === "number" ? request.data.latitude : null;
  const longitude = typeof request.data?.longitude === "number" ? request.data.longitude : null;
  const locationUrl = typeof request.data?.locationUrl === "string" ? request.data.locationUrl : "";
  const status = typeof request.data?.status === "string" ? request.data.status : "active";
  const recipientStatuses = Array.isArray(request.data?.recipientStatuses)
    ? request.data.recipientStatuses
    : [];

  const db = admin.firestore();
  const alertRef = typeof request.data?.alertId === "string" && request.data.alertId.trim()
    ? db.collection("emergencyAlerts").doc(request.data.alertId.trim())
    : db.collection("emergencyAlerts").doc();

  await alertRef.set({
    elderlyUid,
    latitude,
    longitude,
    locationUrl,
    timestamp: admin.firestore.FieldValue.serverTimestamp(),
    status,
    recipientStatuses,
  });

  return { alertId: alertRef.id, elderlyUid, status };
});

/**
 * Firestore trigger: when an emergency alert document is created under `emergencyAlerts/{alertId}`,
 * notify all linked family members via high-priority FCM push notifications.
 * Note: Native SIM SMS alerts are sent independently by the elderly user's device.
 */
export const onEmergencyAlertCreated = onDocumentCreated(
  "emergencyAlerts/{alertId}",
  async (event) => {
    const snapshot = event.data;
    if (!snapshot) return;

    const alertData = snapshot.data();
    const elderlyUid = alertData.elderlyUid as string | undefined;
    if (!elderlyUid) return;

    const db = admin.firestore();
    const [profileSnap, familyMembersSnap] = await Promise.all([
      db.collection("elderlyProfiles").doc(elderlyUid).get(),
      db.collection("elderlyProfiles").doc(elderlyUid).collection("familyMembers").get(),
    ]);

    const familyUids = familyMembersSnap.docs.map((doc) => doc.id);
    if (familyUids.length === 0) return;

    const elderlyName = (profileSnap.get("name") as string) || "Senior Family Member";
    const locationUrl = (alertData.locationUrl as string) || "";

    await sendNotificationToUsers(familyUids, {
      type: "EMERGENCY_ALERT",
      title: `🚨 SOS Alert from ${elderlyName}`,
      body: locationUrl
        ? `${elderlyName} triggered an SOS emergency. Location: ${locationUrl}`
        : `${elderlyName} triggered an SOS emergency. Please call immediately.`,
      channelId: "saathi_emergency_alerts",
      highPriority: true,
      data: {
        alertId: event.params.alertId,
        elderlyUid,
        elderlyName,
        locationUrl,
        latitude: alertData.latitude != null ? String(alertData.latitude) : "",
        longitude: alertData.longitude != null ? String(alertData.longitude) : "",
      },
    });
  }
);
