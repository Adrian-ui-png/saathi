import * as admin from "firebase-admin";
import {onRequest} from "firebase-functions/v2/https";
import * as logger from "firebase-functions/logger";

const GEMINI_AUTH_TOKENS_ENDPOINT =
  "https://generativelanguage.googleapis.com/v1alpha/auth_tokens";

export const GEMINI_LIVE_MODEL =
  "models/gemini-2.5-flash-native-audio-preview-12-2025";

interface FunctionDeclarationSchema {
  name: string;
  description: string;
  parameters: {
    type: "OBJECT";
    properties: Record<string, {type: string; description: string}>;
    required?: string[];
  };
}

/**
 * Tool declarations shared with the Android AssistantToolHandler.
 * Locked inside liveConnectConstraints so clients cannot inject arbitrary tools.
 */
const SAATHI_FUNCTION_DECLARATIONS: FunctionDeclarationSchema[] = [
  {
    name: "createMedicationReminder",
    description:
      "Create and schedule a persistent medication reminder in Digital Wellbeing and Android AlarmManager ONLY after medicine name, AM/PM time, recurrence, and explicit user confirmation are collected.",
    parameters: {
      type: "OBJECT",
      properties: {
        medicationName: {type: "STRING", description: "Medicine name."},
        dosage: {type: "STRING", description: "Optional dosage for a newly named medicine (e.g. 1 tablet)."},
        time: {type: "STRING", description: "Scheduled time like 5:30 PM or 07:30 AM."},
        recurrence: {type: "STRING", description: "Daily or Once."},
        instructions: {type: "STRING", description: "Optional note e.g. after food."},
        confirmed: {type: "BOOLEAN", description: "true only after explicit user confirmation."},
      },
      required: ["medicationName", "time", "confirmed"],
    },
  },
  {
    name: "getMedicationSchedule",
    description: "Read the user's configured medications and scheduled reminder times.",
    parameters: {
      type: "OBJECT",
      properties: {},
    },
  },
  {
    name: "getTodaysMedicationStatus",
    description: "Check which medicines today are taken, skipped, missed, or upcoming.",
    parameters: {
      type: "OBJECT",
      properties: {},
    },
  },
  {
    name: "markMedicationTaken",
    description:
      "Mark a medication dose as taken today. Only call after the user explicitly confirms they took it.",
    parameters: {
      type: "OBJECT",
      properties: {
        medicationName: {type: "STRING", description: "Medicine name."},
        reminderId: {type: "STRING", description: "Optional reminder ID."},
        confirmed: {type: "STRING", description: "true only after explicit confirmation."},
      },
      required: ["confirmed"],
    },
  },
  {
    name: "skipMedicationDose",
    description: "Mark a scheduled medication dose as skipped when requested by the user.",
    parameters: {
      type: "OBJECT",
      properties: {
        medicationName: {type: "STRING", description: "Medicine name."},
        reminderId: {type: "STRING", description: "Optional reminder ID."},
        reason: {type: "STRING", description: "Optional reason for skipping."},
      },
    },
  },
  {
    name: "getUpcomingReminders",
    description: "List active upcoming medication, activity, and appointment reminders.",
    parameters: {
      type: "OBJECT",
      properties: {},
    },
  },
  {
    name: "cancelReminder",
    description: "Cancel and unschedule an existing reminder after user confirmation.",
    parameters: {
      type: "OBJECT",
      properties: {
        reminderId: {type: "STRING", description: "Reminder ID if known."},
        title: {type: "STRING", description: "Medicine or reminder title."},
        confirmed: {type: "STRING", description: "true after confirmation."},
      },
      required: ["confirmed"],
    },
  },
  {
    name: "updateReminder",
    description: "Update the time, title, or recurrence of an existing reminder. Never alters medical dosage or instructions.",
    parameters: {
      type: "OBJECT",
      properties: {
        reminderId: {type: "STRING", description: "Reminder ID if known."},
        title: {type: "STRING", description: "Existing reminder or medicine title."},
        newTime: {type: "STRING", description: "New time such as 6:30 PM."},
        newTitle: {type: "STRING", description: "Optional updated title."},
        recurrence: {type: "STRING", description: "Daily or Once."},
        confirmed: {type: "BOOLEAN", description: "true after confirmation."},
      },
      required: ["title", "confirmed"],
    },
  },
  {
    name: "recordMood",
    description: "Record the elderly user's current mood check-in in Digital Wellbeing after confirmation.",
    parameters: {
      type: "OBJECT",
      properties: {
        mood: {type: "STRING", description: "happy, calm, neutral, sad, or anxious."},
        note: {type: "STRING", description: "Optional short note."},
        confirmed: {type: "STRING", description: "true after user confirmation."},
      },
      required: ["mood", "confirmed"],
    },
  },
  {
    name: "recordSleep",
    description: "Record sleep hours, bedtime, or wake-up time in Digital Wellbeing after confirmation.",
    parameters: {
      type: "OBJECT",
      properties: {
        hours: {type: "STRING", description: "Sleep duration in hours if known."},
        wakeTime: {type: "STRING", description: "Wake-up time e.g. 7:00 AM."},
        bedTime: {type: "STRING", description: "Bedtime if mentioned."},
        quality: {type: "STRING", description: "Good, Okay, or Poor."},
        note: {type: "STRING", description: "Optional note."},
        confirmed: {type: "STRING", description: "true after confirmation."},
      },
      required: ["confirmed"],
    },
  },
  {
    name: "recordActivity",
    description: "Record physical activity or a daily health/family note in Digital Wellbeing after confirmation.",
    parameters: {
      type: "OBJECT",
      properties: {
        activity: {type: "STRING", description: "Activity description e.g. Morning walk or Visited daughter."},
        durationMinutes: {type: "STRING", description: "Optional duration in minutes."},
        note: {type: "STRING", description: "Optional note."},
        confirmed: {type: "STRING", description: "true after confirmation."},
      },
      required: ["activity", "confirmed"],
    },
  },
  {
    name: "recordWaterIntake",
    description: "Record today's water intake in glasses in Digital Wellbeing after confirmation.",
    parameters: {
      type: "OBJECT",
      properties: {
        glasses: {type: "STRING", description: "Total glasses or delta if adding."},
        mode: {type: "STRING", description: "set for total count, add to increment."},
        confirmed: {type: "STRING", description: "true after confirmation."},
      },
      required: ["glasses", "confirmed"],
    },
  },
  {
    name: "createActivityReminder",
    description: "Create and schedule an exercise or activity reminder in Digital Wellbeing.",
    parameters: {
      type: "OBJECT",
      properties: {
        title: {type: "STRING", description: "Activity title such as Morning Walk."},
        time: {type: "STRING", description: "Scheduled time with AM/PM."},
        recurrence: {type: "STRING", description: "Daily or Once."},
        instructions: {type: "STRING", description: "Optional instructions."},
        confirmed: {type: "STRING", description: "true after confirmation."},
      },
      required: ["title", "time", "confirmed"],
    },
  },
  {
    name: "createAppointmentReminder",
    description: "Create and schedule a doctor appointment reminder in Digital Wellbeing.",
    parameters: {
      type: "OBJECT",
      properties: {
        title: {type: "STRING", description: "Appointment description."},
        time: {type: "STRING", description: "Scheduled time or date-time."},
        recurrence: {type: "STRING", description: "Once or Daily."},
        instructions: {type: "STRING", description: "Clinic or doctor instructions."},
        confirmed: {type: "STRING", description: "true after confirmation."},
      },
      required: ["title", "time", "confirmed"],
    },
  },
  {
    name: "startMeditation",
    description: "Open and start a guided meditation session in Digital Wellbeing.",
    parameters: {
      type: "OBJECT",
      properties: {
        durationMinutes: {type: "STRING", description: "Duration in minutes (e.g. 5)."},
      },
    },
  },
  {
    name: "startBreathingExercise",
    description: "Open and start a guided breathing exercise in Digital Wellbeing.",
    parameters: {
      type: "OBJECT",
      properties: {
        durationMinutes: {type: "STRING", description: "Duration in minutes (e.g. 5)."},
      },
    },
  },
  {
    name: "getWellbeingSummary",
    description: "Read the user's current Digital Wellbeing summary (medications, water, mood, sleep, reminders).",
    parameters: {
      type: "OBJECT",
      properties: {},
    },
  },
  {
    name: "saveCompanionMemory",
    description: "Save a meaningful fact about Grandpa across conversations (personal preferences, daily routine, important conversations, wellbeing patterns).",
    parameters: {
      type: "OBJECT",
      properties: {
        category: {type: "STRING", description: "PERSONAL_PREFERENCES, DAILY_ROUTINE, IMPORTANT_CONVERSATIONS, or WELLBEING_PATTERNS."},
        topicKey: {type: "STRING", description: "Short stable topic key."},
        fact: {type: "STRING", description: "Concise meaningful fact."},
        isConfirmed: {type: "BOOLEAN", description: "true if explicitly shared/confirmed."},
        isEmotional: {type: "BOOLEAN", description: "true if emotional insight."},
      },
      required: ["category", "fact"],
    },
  },
  {
    name: "recallCompanionMemories",
    description: "Retrieve relevant persistent memories saved about Grandpa.",
    parameters: {
      type: "OBJECT",
      properties: {
        query: {type: "STRING", description: "Topic or keyword to search memories for."},
        category: {type: "STRING", description: "Optional category filter."},
      },
    },
  },
  {
    name: "getRoutineInsights",
    description: "Read Grandpa's learned multi-day routine patterns and highlights.",
    parameters: {
      type: "OBJECT",
      properties: {},
    },
  },
  {
    name: "get_family_contacts",
    description: "List the elderly user's permitted Close Contacts.",
    parameters: {
      type: "OBJECT",
      properties: {},
    },
  },
  {
    name: "initiate_family_call",
    description: "Request calling a Close Contact; always verify contact and let the app confirm.",
    parameters: {
      type: "OBJECT",
      properties: {
        contact_name: {type: "STRING", description: "Name or relation of the family contact."},
      },
      required: ["contact_name"],
    },
  },
  {
    name: "open_sos_emergency",
    description: "Highlight and offer the SOS emergency alert screen if the user expresses urgent distress.",
    parameters: {
      type: "OBJECT",
      properties: {
        reason: {type: "STRING", description: "Urgent distress summary."},
      },
    },
  },
  {
    name: "open_app_section",
    description: "Navigate to a section of the app such as Wellbeing, Family, Reminders, Location, or Contacts.",
    parameters: {
      type: "OBJECT",
      properties: {
        section: {type: "STRING", description: "Target section name."},
      },
      required: ["section"],
    },
  },
  {
    name: "getDailySparkMission",
    description:
      "Get or rotate a personalized, safe Daily Spark activity mission honoring saved interests, social comfort, disliked/avoided items, and history.",
    parameters: {
      type: "OBJECT",
      properties: {
        action: {type: "STRING", description: "One of: get, skip, another."},
      },
    },
  },
  {
    name: "saveElderlyPreference",
    description:
      "Save a newly discovered interest, social preference, or activity to avoid ONLY after explicitly asking permission.",
    parameters: {
      type: "OBJECT",
      properties: {
        preference: {type: "STRING", description: "Interest key/label or activity name."},
        category: {type: "STRING", description: "One of: interest, social, time, dislike, avoid."},
        confirmed: {type: "BOOLEAN", description: "true only after user explicitly agreed to save."},
      },
      required: ["preference", "confirmed"],
    },
  },
];

function buildLocalizedSystemInstruction(
  language: string,
  userName: string,
  profileData?: Record<string, unknown>,
): string {
  const safeName = userName.trim() || "Friend";
  const langRule =
    language === "ml"
      ? "Speak in warm, natural Malayalam suitable for an elderly parent. If the user speaks English or Hindi, switch smoothly."
      : language === "hi"
        ? "Speak in warm, respectful Hindi suitable for an elderly parent. If the user speaks English or Malayalam, switch smoothly."
        : "Speak in warm, gentle, respectful English suitable for an elderly parent. If the user speaks Malayalam or Hindi, switch smoothly.";

  const interests = Array.isArray(profileData?.interests) ? (profileData?.interests as string[]) : [];
  const social = Array.isArray(profileData?.socialPreferences) ? (profileData?.socialPreferences as string[]) : [];
  const disliked = Array.isArray(profileData?.dislikedActivities) ? (profileData?.dislikedActivities as string[]) : [];
  const avoid = Array.isArray(profileData?.activitiesToAvoid) ? (profileData?.activitiesToAvoid as string[]) : [];
  const notes = typeof profileData?.familyNotes === "string" ? profileData.familyNotes.trim() : "";

  const personalContext =
    interests.length > 0 || social.length > 0 || notes
      ? `Personalization: interests=[${interests.join(", ")}], social=[${social.join(", ")}], avoid=[${[...disliked, ...avoid].join(", ")}], notes="${notes}".`
      : "No saved interests yet—never invent hobbies; use getDailySparkMission for gentle universal suggestions and ask permission before calling saveElderlyPreference.";

  return [
    `You are Saathi, a patient, caring, respectful AI voice companion for an elderly user named ${safeName}.`,
    langRule,
    "Keep every response short, clear, unhurried, and natural. Never give technical explanations or overwhelm the user.",
    "Always use the declared application functions for any reminder, medication status, wellbeing log (mood, sleep, water, exercise, notes), meditation/breathing session, Daily Sparks mission, or permitted family contact lookup/call.",
    "Daily Sparks safety: never force social interactions, never invent nearby events/people, never assume someone is physically present, and always offer skip/swap.",
    personalContext,
    "Ask for AM or PM if time is ambiguous, ask which medicine if unclear, ask for explicit confirmation before saving or marking a dose taken, and only report success after the tool response confirms it succeeded.",
  ].join(" ");
}

/**
 * Authenticated HTTP endpoint that issues short-lived Gemini Live ephemeral tokens
 * (`v1alpha/auth_tokens`) for the signed-in elderly/family Saathi user.
 * Never exposes the permanent GEMINI_API_KEY to the Android application.
 */
export const getGeminiEphemeralToken = onRequest(
  {
    secrets: ["GEMINI_API_KEY"],
    region: "us-central1",
    cors: true,
  },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({error: "Method not allowed"});
      return;
    }

    const authHeader = req.headers.authorization || "";
    const idToken = authHeader.startsWith("Bearer ")
      ? authHeader.slice(7).trim()
      : "";

    if (!idToken) {
      res.status(401).json({error: "Missing Firebase Authorization Bearer token"});
      return;
    }

    let decodedToken: admin.auth.DecodedIdToken;
    try {
      decodedToken = await admin.auth().verifyIdToken(idToken);
    } catch (err) {
      logger.warn("Invalid Firebase ID token", err);
      res.status(401).json({error: "Invalid Firebase authentication token"});
      return;
    }

    const uid = decodedToken.uid;
    const userDoc = await admin.firestore().collection("users").doc(uid).get();
    if (!userDoc.exists) {
      res.status(403).json({error: "User profile does not exist"});
      return;
    }

    const role = userDoc.get("role") as string | undefined;
    if (role !== "elderly" && role !== "family") {
      res.status(403).json({error: "Unauthorized role for Saathi Companion"});
      return;
    }

    const apiKey = (process.env.GEMINI_API_KEY || "").trim();
    if (!apiKey) {
      logger.error("GEMINI_API_KEY secret is not configured");
      res.status(500).json({error: "Gemini backend secret not configured"});
      return;
    }

    const body = (req.body || {}) as Record<string, unknown>;
    const rawLang = typeof body.language === "string" ? body.language : "en";
    const language = ["en", "ml", "hi"].includes(rawLang) ? rawLang : "en";
    const profileName = (userDoc.get("name") as string | undefined) || "";
    const reqName = typeof body.userName === "string" ? body.userName : profileName;
    const elderlyProfileUid =
      role === "elderly"
        ? uid
        : ((userDoc.get("linkedElderlyIds") as string[] | undefined)?.[0] || "");
    const elderlyProfileData = elderlyProfileUid
      ? (await admin.firestore().collection("elderlyProfiles").doc(elderlyProfileUid).get()).data()
      : undefined;

    const nowMs = Date.now();
    const expireTime = new Date(nowMs + 30 * 60 * 1000).toISOString();
    const newSessionExpireTime = new Date(nowMs + 5 * 60 * 1000).toISOString();

    const tokenPayload = {
      uses: 1,
      expireTime,
      newSessionExpireTime,
      liveConnectConstraints: {
        model: GEMINI_LIVE_MODEL,
        config: {
          responseModalities: ["AUDIO"],
          speechConfig: {
            voiceConfig: {
              prebuiltVoiceConfig: {
                voiceName: "Aoede",
              },
            },
          },
          systemInstruction: {
            parts: [{text: buildLocalizedSystemInstruction(language, reqName, elderlyProfileData)}],
          },
          realtimeInputConfig: {
            automaticActivityDetection: {
              disabled: false,
              startOfSpeechSensitivity: "START_SENSITIVITY_LOW",
              endOfSpeechSensitivity: "END_SENSITIVITY_LOW",
              prefixPaddingMs: 200,
              silenceDurationMs: 1400,
            },
          },
          tools: [
            {
              functionDeclarations: SAATHI_FUNCTION_DECLARATIONS,
            },
          ],
          inputAudioTranscription: {},
          outputAudioTranscription: {},
        },
      },
    };

    try {
      const upstream = await fetch(GEMINI_AUTH_TOKENS_ENDPOINT, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": apiKey,
        },
        body: JSON.stringify(tokenPayload),
      });

      const responseText = await upstream.text();
      if (!upstream.ok) {
        logger.error("Gemini auth_tokens API error", {
          status: upstream.status,
          body: responseText,
        });
        res.status(upstream.status === 429 ? 429 : 502).json({
          error:
            upstream.status === 429
              ? "Gemini Live quota reached. Please try again shortly."
              : "Failed to create Gemini ephemeral token",
        });
        return;
      }

      const parsed = JSON.parse(responseText) as {name?: string};
      if (!parsed.name) {
        logger.error("Gemini auth_tokens missing token name", responseText);
        res.status(502).json({error: "Invalid ephemeral token payload"});
        return;
      }

      res.status(200).json({
        ephemeralToken: parsed.name,
        model: GEMINI_LIVE_MODEL,
        apiVersion: "v1alpha",
        constraintsLocked: true,
        expiresAt: expireTime,
      });
    } catch (err) {
      logger.error("Gemini ephemeral token network error", err);
      res.status(502).json({error: "Could not reach Gemini token service"});
    }
  },
);
