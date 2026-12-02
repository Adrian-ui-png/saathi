import * as admin from "firebase-admin";

export type NotificationType =
  | "EMERGENCY_ALERT"
  | "NEW_PAIRING_REQUEST"
  | "PAIRING_APPROVED"
  | "PAIRING_REJECTED"
  | "REMOTE_SETTINGS_UPDATED";

export interface PushPayload {
  type: NotificationType;
  title: string;
  body: string;
  channelId: string;
  highPriority?: boolean;
  data?: Record<string, string>;
}

/**
 * Sends an FCM notification to one or more user UIDs by reading `users/{uid}.fcmToken`.
 * Silently ignores users without an active token and clears stale unregistered tokens.
 */
export async function sendNotificationToUsers(
  uids: string[],
  payload: PushPayload
): Promise<void> {
  const uniqueUids = Array.from(new Set(uids.filter((u) => Boolean(u && u.trim()))));
  if (uniqueUids.length === 0) return;

  const db = admin.firestore();
  const userRefs = uniqueUids.map((uid) => db.collection("users").doc(uid));
  const snapshots = await db.getAll(...userRefs);

  const tokenToUid = new Map<string, string>();
  for (const snap of snapshots) {
    if (!snap.exists) continue;
    const token = snap.get("fcmToken");
    if (typeof token === "string" && token.trim().length > 0) {
      tokenToUid.set(token.trim(), snap.id);
    }
  }

  const tokens = Array.from(tokenToUid.keys());
  if (tokens.length === 0) return;

  const response = await admin.messaging().sendEachForMulticast({
    tokens,
    notification: {
      title: payload.title,
      body: payload.body,
    },
    data: {
      type: payload.type,
      title: payload.title,
      body: payload.body,
      channelId: payload.channelId,
      ...(payload.data ?? {}),
    },
    android: {
      priority: payload.highPriority ? "high" : "normal",
      notification: {
        channelId: payload.channelId,
        priority: payload.highPriority ? "max" : "default",
      },
    },
  });

  // Clean up invalid / expired tokens automatically
  const cleanupWrites: Promise<unknown>[] = [];
  response.responses.forEach((res, idx) => {
    if (!res.success && res.error) {
      const code = res.error.code;
      if (
        code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token"
      ) {
        const uid = tokenToUid.get(tokens[idx]);
        if (uid) {
          cleanupWrites.push(
            db.collection("users").doc(uid).update({
              fcmToken: admin.firestore.FieldValue.delete(),
            })
          );
        }
      }
    }
  });
  await Promise.allSettled(cleanupWrites);
}
