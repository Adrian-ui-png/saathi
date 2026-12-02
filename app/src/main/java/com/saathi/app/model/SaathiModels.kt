package com.saathi.app.model

import androidx.compose.ui.graphics.Color
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.LightBlue
import com.saathi.app.ui.theme.SoftCoralBg
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.WarmAmberBg

enum class UserRole {
    SENIOR,
    FAMILY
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

data class FamilyContact(
    val id: String,
    val name: String,
    val relation: String,
    val phone: String,
    val initials: String,
    val avatarBg: Color,
    val avatarTint: Color,
    val isPrimaryEmergency: Boolean = false,
    val isAvailable: Boolean = true
)

data class ElderlyAppShortcut(
    val id: String,
    val name: String,
    val subtitle: String,
    val bgColor: Color,
    val iconTint: Color
)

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
    val isCritical: Boolean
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
        locationAddress = "12th Main Road, HAL 2nd Stage, Indiranagar, Bengaluru",
        locationUpdatedAt = "Updated just now"
    )

    val familyContacts = listOf(
        FamilyContact(
            id = "c1",
            name = "Aarav Sharma",
            relation = "Son",
            phone = "+91 98450 11234",
            initials = "AS",
            avatarBg = DeepTealContainer,
            avatarTint = Color(0xFF0E5A57),
            isPrimaryEmergency = true,
            isAvailable = true
        ),
        FamilyContact(
            id = "c2",
            name = "Meera Nair",
            relation = "Daughter",
            phone = "+91 98201 44519",
            initials = "MN",
            avatarBg = SoftMint,
            avatarTint = Color(0xFF1F6E4C),
            isPrimaryEmergency = false,
            isAvailable = true
        ),
        FamilyContact(
            id = "c3",
            name = "Dr. Kavita Rao",
            relation = "Family Doctor",
            phone = "+91 80 2528 3310",
            initials = "KR",
            avatarBg = LightBlue,
            avatarTint = Color(0xFF215B8F),
            isPrimaryEmergency = false,
            isAvailable = true
        ),
        FamilyContact(
            id = "c4",
            name = "Sunita Verma",
            relation = "Neighbour",
            phone = "+91 97400 78921",
            initials = "SV",
            avatarBg = WarmAmberBg,
            avatarTint = Color(0xFF9C5500),
            isPrimaryEmergency = false,
            isAvailable = true
        ),
        FamilyContact(
            id = "c5",
            name = "Kabir Sharma",
            relation = "Grandson",
            phone = "+91 99001 66210",
            initials = "KS",
            avatarBg = SoftCoralBg,
            avatarTint = Color(0xFF9E2B27),
            isPrimaryEmergency = false,
            isAvailable = false
        )
    )

    val appShortcuts = listOf(
        ElderlyAppShortcut(
            id = "phone",
            name = "Phone",
            subtitle = "Make a call",
            bgColor = SoftMint,
            iconTint = Color(0xFF1A7A48)
        ),
        ElderlyAppShortcut(
            id = "whatsapp",
            name = "Messages",
            subtitle = "Family chat",
            bgColor = DeepTealContainer,
            iconTint = Color(0xFF0E5A57)
        ),
        ElderlyAppShortcut(
            id = "youtube",
            name = "Bhajans & TV",
            subtitle = "Watch videos",
            bgColor = SoftCoralBg,
            iconTint = Color(0xFFB3261E)
        ),
        ElderlyAppShortcut(
            id = "photos",
            name = "Family Photos",
            subtitle = "Saved albums",
            bgColor = LightBlue,
            iconTint = Color(0xFF24639A)
        ),
        ElderlyAppShortcut(
            id = "camera",
            name = "Camera",
            subtitle = "Take a photo",
            bgColor = WarmAmberBg,
            iconTint = Color(0xFFB26200)
        ),
        ElderlyAppShortcut(
            id = "magnifier",
            name = "Reading Zoom",
            subtitle = "Read small print",
            bgColor = Color(0xFFEDE7F6),
            iconTint = Color(0xFF563D82)
        )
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
        DailyPulseEntry("Sun", true, "8:40 AM", "Video call with Meera"),
        DailyPulseEntry("Sat", true, "7:58 AM", "Checked in on time")
    )

    val sampleGuardExamples = listOf(
        "BESCOM: Your power will be cut tonight. Pay Rs 12 immediately at http://bescom-kyc-pay.xyz",
        "Congratulations! Your SBI KYC expired. Click bit.ly/sbi-verify-now to avoid block",
        "https://www.irctc.co.in/nget/train-search"
    )
}
