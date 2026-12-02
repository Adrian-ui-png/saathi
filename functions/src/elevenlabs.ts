import * as admin from "firebase-admin";
import { onRequest } from "firebase-functions/v2/https";

/**
 * Authenticated HTTP endpoint to mint short-lived ElevenLabs conversation tokens
 * without exposing ELEVENLABS_API_KEY in Android source code.
 * Expects header: Authorization: Bearer <Firebase Auth ID Token>
 */
export const getElevenLabsConversationToken = onRequest(
  { secrets: ["ELEVENLABS_API_KEY"] },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ error: "Method not allowed" });
      return;
    }

    const authHeader = req.headers.authorization || "";
    const match = /^Bearer\s+(.+)$/i.exec(authHeader);
    if (!match) {
      res.status(401).json({ error: "Missing Firebase Authorization Bearer token" });
      return;
    }

    let decoded: admin.auth.DecodedIdToken;
    try {
      decoded = await admin.auth().verifyIdToken(match[1]);
    } catch {
      res.status(401).json({ error: "Invalid or expired Firebase ID token" });
      return;
    }

    const db = admin.firestore();
    const userSnap = await db.collection("users").doc(decoded.uid).get();
    if (!userSnap.exists) {
      res.status(403).json({ error: "User account is not registered" });
      return;
    }
    const role = userSnap.get("role");
    if (role !== "elderly" && role !== "family") {
      res.status(403).json({ error: "Unsupported user role" });
      return;
    }

    const bodyAgentId = typeof req.body?.agentId === "string" ? req.body.agentId.trim() : "";
    const queryAgentId = typeof req.query?.agentId === "string" ? req.query.agentId.trim() : "";
    const agentId = bodyAgentId || queryAgentId || (process.env.ELEVENLABS_AGENT_ID || "").trim();
    const apiKey = (process.env.ELEVENLABS_API_KEY || "").trim();

    if (!apiKey) {
      res.status(500).json({ error: "ELEVENLABS_API_KEY secret is not configured" });
      return;
    }
    if (!agentId) {
      res.status(400).json({ error: "agentId is required" });
      return;
    }

    try {
      const upstream = await fetch(
        `https://api.elevenlabs.io/v1/convai/conversation/token?agent_id=${encodeURIComponent(agentId)}`,
        {
          method: "GET",
          headers: {
            "xi-api-key": apiKey,
          },
        }
      );

      if (upstream.status === 429) {
        res.status(429).json({ error: "ElevenLabs quota exceeded" });
        return;
      }
      if (!upstream.ok) {
        const errText = await upstream.text();
        res.status(upstream.status).json({ error: errText || "Failed to generate conversation token" });
        return;
      }

      const json = (await upstream.json()) as { token?: string };
      if (!json?.token) {
        res.status(502).json({ error: "No token returned by ElevenLabs" });
        return;
      }

      res.status(200).json({ conversationToken: json.token });
    } catch (err) {
      const msg = err instanceof Error ? err.message : "Upstream connection error";
      res.status(502).json({ error: msg });
    }
  }
);
