import * as admin from "firebase-admin";

admin.initializeApp();

export {
  generatePairingCode,
  submitPairingRequest,
  respondToPairingRequest,
  revokeFamilyLink,
} from "./pairing";

export {
  registerUserRole,
  updateElderlyRemoteSettings,
  onElderlyProfileUpdated,
} from "./profileManagement";

export {
  recordEmergencyAlert,
  onEmergencyAlertCreated,
} from "./emergency";

export {
  getElevenLabsConversationToken,
} from "./elevenlabs";
