package com.saathi.app.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.LightBlue
import com.saathi.app.ui.theme.LightBlueAccent
import com.saathi.app.ui.theme.SoftCoralBg
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.SoftMintAccent
import com.saathi.app.ui.theme.WarmAmberAccent
import com.saathi.app.ui.theme.WarmAmberBg

enum class UserRole {
    SENIOR,
    FAMILY
}

enum class AppLanguage(val code: String, val nativeLabel: String) {
    ENGLISH("en", "English"),
    MALAYALAM("ml", "മലയാളം"),
    HINDI("hi", "हिन्दी");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

enum class ElderlyTextSize(val scaleFactor: Float) {
    NORMAL(1.0f),
    LARGE(1.15f),
    EXTRA_LARGE(1.30f);

    companion object {
        fun fromString(raw: String?): ElderlyTextSize =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LARGE
    }
}

enum class HomeShortcutOption {
    CALL_FAMILY,
    MY_CONTACTS,
    MY_APPS,
    TALK_TO_SAATHI,
    DAILY_CHECKIN,
    DIGITAL_GUARD;

    companion object {
        val defaultAll: Set<HomeShortcutOption> = entries.toSet()
    }
}

@Immutable
data class RemoteElderlyConfig(
    val elderlyId: String = "default-appa-profile",
    val elderlyName: String = "Ramesh Sharma",
    val honorificName: String = "Appa",
    val pairingCode: String = "SAATHI-7429",
    val preferredLanguage: AppLanguage = AppLanguage.ENGLISH,
    val textSize: ElderlyTextSize = ElderlyTextSize.LARGE,
    val simplifiedMode: Boolean = false,
    val voiceAssistantEnabled: Boolean = true,
    val enabledHomeShortcuts: Set<HomeShortcutOption> = HomeShortcutOption.defaultAll,
    val scamLinkWarnings: Boolean = true,
    val dailyCheckInReminder: Boolean = true,
    val locationSharingEnabled: Boolean = true,
    val sosCountdownSeconds: Int = 5,
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
    val lastLocationUrl: String? = null,
    val lastLocationAddress: String? = null,
    val lastLocationUpdatedAtMillis: Long = 0L,
    val locationPingRequestedAtMillis: Long = 0L,
    val lastCheckInDate: String? = null,
    val lastCheckInTime: String? = null,
    val lastCheckInAtMillis: Long = 0L,
    val linkedFamilyMembers: List<String> = emptyList(),
    val updatedByRole: UserRole? = null,
    val updatedAtMillis: Long = 0L,
    // Daily Sparks Interests & Preferences stored directly under elderlyProfiles/{elderlyUid}
    val interests: List<String> = emptyList(),
    val socialPreferences: List<String> = emptyList(),
    val preferredActivityTime: String = "",
    val activityPreference: String = "",
    val activityIntensity: String = "",
    val favoriteActivities: List<String> = emptyList(),
    val dislikedActivities: List<String> = emptyList(),
    val activitiesToAvoid: List<String> = emptyList(),
    val familyNotes: String = "",
    val interestsSetupCompleted: Boolean = false,
    val interestsUpdatedAtMillis: Long = 0L,
    val interestsUpdatedByRole: UserRole? = null
) {
    fun toInterestsPreferences(): ElderlyInterestsPreferences = ElderlyInterestsPreferences(
        interests = interests,
        socialPreferences = socialPreferences,
        preferredActivityTime = preferredActivityTime,
        activityPreference = activityPreference,
        activityIntensity = activityIntensity,
        favoriteActivities = favoriteActivities,
        dislikedActivities = dislikedActivities,
        activitiesToAvoid = activitiesToAvoid,
        familyNotes = familyNotes,
        interestsSetupCompleted = interestsSetupCompleted,
        interestsUpdatedAtMillis = interestsUpdatedAtMillis,
        interestsUpdatedByRole = interestsUpdatedByRole
    )

    fun withInterestsPreferences(prefs: ElderlyInterestsPreferences): RemoteElderlyConfig = copy(
        interests = prefs.interests,
        socialPreferences = prefs.socialPreferences,
        preferredActivityTime = prefs.preferredActivityTime,
        activityPreference = prefs.activityPreference,
        activityIntensity = prefs.activityIntensity,
        favoriteActivities = prefs.favoriteActivities,
        dislikedActivities = prefs.dislikedActivities,
        activitiesToAvoid = prefs.activitiesToAvoid,
        familyNotes = prefs.familyNotes,
        interestsSetupCompleted = prefs.interestsSetupCompleted,
        interestsUpdatedAtMillis = prefs.interestsUpdatedAtMillis,
        interestsUpdatedByRole = prefs.interestsUpdatedByRole
    )
}

enum class SeniorTab {
    HOME,
    CONTACTS,
    SETTINGS
}

enum class SafetyVerdict {
    SAFE,
    SUSPICIOUS,
    DANGEROUS
}

enum class FamilyQuickAction {
    MANAGE_CONTACTS,
    REMOTE_SETUP,
    DAILY_PULSE,
    LOCATION
}

enum class ContactRelationship(val label: String) {
    SON("Son"),
    DAUGHTER("Daughter"),
    SPOUSE("Spouse"),
    RELATIVE("Relative"),
    FRIEND("Friend"),
    OTHER("Other");

    companion object {
        fun fromString(raw: String?): ContactRelationship =
            entries.firstOrNull { it.name == raw || it.label.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

@Immutable
data class CloseContact(
    val id: String,
    val name: String,
    val phone: String,
    val relationship: ContactRelationship,
    val photoUri: String? = null
) {
    val initials: String
        get() = name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "SC" }

    val avatarColors: Pair<Color, Color>
        get() = when (relationship) {
            ContactRelationship.SON -> DeepTealContainer to DeepTeal
            ContactRelationship.DAUGHTER -> SoftMint to SoftMintAccent
            ContactRelationship.SPOUSE -> SoftCoralBg to Color(0xFF9E2B27)
            ContactRelationship.RELATIVE -> LightBlue to LightBlueAccent
            ContactRelationship.FRIEND -> WarmAmberBg to WarmAmberAccent
            ContactRelationship.OTHER -> Color(0xFFEDE7F6) to Color(0xFF563D82)
        }
}

enum class SmsDeliveryStatus(val label: String) {
    PENDING("Preparing"),
    SUBMITTED("Submitted"),
    SENT("Sent"),
    DELIVERED("Delivered"),
    FAILED("Failed")
}

@Immutable
data class SosRecipientStatus(
    val contactId: String,
    val contactName: String,
    val phone: String,
    val relationship: String,
    val status: SmsDeliveryStatus,
    val statusDetail: String,
    val attemptId: String,
    val isPermissionError: Boolean = false,
    val totalParts: Int = 1,
    val sentPartsSuccess: Int = 0,
    val deliveredPartsSuccess: Int = 0
)

enum class SosLocationStatus {
    IDLE,
    FETCHING,
    ATTACHED,
    PERMISSION_DENIED,
    GPS_DISABLED,
    UNAVAILABLE
}

@Immutable
data class SosLocationState(
    val status: SosLocationStatus = SosLocationStatus.IDLE,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val mapsUrl: String? = null,
    val statusMessage: String = "Location ready"
)

enum class SosPhase {
    IDLE,
    COUNTDOWN,
    ACTIVE
}

data class LinkSafetyResult(
    val input: String,
    val verdict: SafetyVerdict,
    val headline: String,
    val plainExplanation: String,
    val nextStepAdvice: String
)

data class EmergencyAlert(
    val id: String,
    val title: String,
    val detail: String,
    val timestamp: String,
    val isResolved: Boolean,
    val isCritical: Boolean,
    val type: String = "general",
    val timestampMillis: Long = 0L
)

data class DailyPulseEntry(
    val dayLabel: String,
    val checkedIn: Boolean,
    val timeLabel: String,
    val note: String
)

data class ElderlyProfile(
    val fullName: String,
    val honorificName: String,
    val age: Int,
    val city: String,
    val isConnected: Boolean,
    val lastActive: String,
    val batteryPercent: Int,
    val locationAddress: String,
    val locationUpdatedAt: String
)

data class RemoteSetupSettings(
    val largeTextEnabled: Boolean = true,
    val autoCheckSuspiciousLinks: Boolean = true,
    val dailyCheckInReminder: Boolean = true,
    val locationSharingEnabled: Boolean = true
)

object SaathiSampleData {
    val elderlyProfile = ElderlyProfile(
        fullName = "Ramesh Sharma",
        honorificName = "Ramesh ji",
        age = 74,
        city = "Indiranagar, Bengaluru",
        isConnected = true,
        lastActive = "Active 2 mins ago",
        batteryPercent = 84,
        locationAddress = "Waiting for live GPS fix",
        locationUpdatedAt = "On SOS trigger"
    )

    val initialAlerts = listOf(
        EmergencyAlert(
            id = "a1",
            title = "Suspicious SMS link blocked",
            detail = "Ramesh ji checked an unknown electricity bill message in Digital Guard.",
            timestamp = "Today, 9:40 AM",
            isResolved = true,
            isCritical = false
        ),
        EmergencyAlert(
            id = "a2",
            title = "Morning Check-in pending",
            detail = "Waiting for today's morning tap from Ramesh ji.",
            timestamp = "Today, 8:30 AM",
            isResolved = false,
            isCritical = false
        )
    )

    val dailyPulseHistory = listOf(
        DailyPulseEntry("Today", false, "Pending", "Morning reminder sent"),
        DailyPulseEntry("Yesterday", true, "8:12 AM", "Feeling good after walk"),
        DailyPulseEntry("Mon", true, "8:05 AM", "Checked in on time"),
        DailyPulseEntry("Sun", true, "8:40 AM", "Video call with family"),
        DailyPulseEntry("Sat", true, "7:58 AM", "Checked in on time")
    )

    val sampleGuardExamples = listOf(
        "BESCOM: Your power will be cut tonight. Pay Rs 12 immediately at http://bescom-kyc-pay.xyz",
        "Congratulations! Your SBI KYC expired. Click bit.ly/sbi-verify-now to avoid block",
        "https://www.irctc.co.in/nget/train-search"
    )
}
