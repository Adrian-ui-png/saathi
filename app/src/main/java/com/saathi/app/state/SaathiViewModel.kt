package com.saathi.app.state

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.saathi.app.launcher.InstalledAppInfo
import com.saathi.app.launcher.LauncherHelper
import com.saathi.app.model.DailyPulseEntry
import com.saathi.app.model.ElderlyAppShortcut
import com.saathi.app.model.ElderlyProfile
import com.saathi.app.model.EmergencyAlert
import com.saathi.app.model.FamilyContact
import com.saathi.app.model.LinkSafetyResult
import com.saathi.app.model.RemoteSetupSettings
import com.saathi.app.model.SaathiSampleData
import com.saathi.app.model.SafetyVerdict
import com.saathi.app.model.SeniorTab
import com.saathi.app.model.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Immutable
data class SaathiUiState(
    val selectedRole: UserRole? = null,
    val seniorPhoneInput: String = "+91 98450 99012",
    val familyEmailInput: String = "aarav.sharma@familymail.in",
    val familyPairingCode: String = "SAATHI-7429",
    val currentSeniorTab: SeniorTab = SeniorTab.HOME,
    val elderlyProfile: ElderlyProfile = SaathiSampleData.elderlyProfile,
    val familyContacts: List<FamilyContact> = SaathiSampleData.familyContacts,
    val appShortcuts: List<ElderlyAppShortcut> = SaathiSampleData.appShortcuts,
    val hasCheckedInToday: Boolean = false,
    val lastCheckInTime: String? = null,
    val digitalGuardInput: String = "",
    val digitalGuardResult: LinkSafetyResult? = null,
    val isSosActive: Boolean = false,
    val sosActivatedAt: String? = null,
    val emergencyAlerts: List<EmergencyAlert> = SaathiSampleData.initialAlerts,
    val dailyPulseHistory: List<DailyPulseEntry> = SaathiSampleData.dailyPulseHistory,
    val remoteSettings: RemoteSetupSettings = RemoteSetupSettings(),
    val statusBannerMessage: String? = null,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val pinnedPackageNames: Set<String> = emptySet(),
    val isDefaultLauncher: Boolean = false,
    val deviceBatteryPercent: Int = 84
)

class SaathiViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(SaathiUiState())
    val uiState: StateFlow<SaathiUiState> = _uiState.asStateFlow()

    fun selectRole(role: UserRole) {
        _uiState.update { it.copy(selectedRole = role) }
    }

    fun refreshLauncherState(context: Context) {
        val apps = LauncherHelper.loadInstalledApps(context)
        val pinned = LauncherHelper.getPinnedPackages(context, apps)
        val isDefault = LauncherHelper.isDefaultHomeLauncher(context)
        val battery = LauncherHelper.getDeviceBatteryPercent(context)
        _uiState.update { state ->
            state.copy(
                installedApps = apps,
                pinnedPackageNames = pinned,
                isDefaultLauncher = isDefault,
                deviceBatteryPercent = battery,
                elderlyProfile = state.elderlyProfile.copy(batteryPercent = battery)
            )
        }
    }

    fun togglePinnedPackage(context: Context, packageName: String) {
        _uiState.update { state ->
            val updated = if (packageName in state.pinnedPackageNames) {
                state.pinnedPackageNames - packageName
            } else {
                state.pinnedPackageNames + packageName
            }
            LauncherHelper.savePinnedPackages(context, updated)
            state.copy(pinnedPackageNames = updated)
        }
    }

    fun updateSeniorPhone(phone: String) {
        _uiState.update { it.copy(seniorPhoneInput = phone) }
    }

    fun updateFamilyEmail(email: String) {
        _uiState.update { it.copy(familyEmailInput = email) }
    }

    fun updateFamilyPairingCode(code: String) {
        _uiState.update { it.copy(familyPairingCode = code) }
    }

    fun selectSeniorTab(tab: SeniorTab) {
        _uiState.update { it.copy(currentSeniorTab = tab) }
    }

    fun completeDailyCheckIn() {
        val nowFormatted = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
        _uiState.update { state ->
            val updatedPulse = state.dailyPulseHistory.mapIndexed { index, entry ->
                if (index == 0) {
                    entry.copy(checkedIn = true, timeLabel = nowFormatted, note = "Feeling good today")
                } else {
                    entry
                }
            }
            val updatedAlerts = state.emergencyAlerts.map { alert ->
                if (alert.id == "a2") {
                    alert.copy(
                        title = "Morning Check-in completed",
                        detail = "${state.elderlyProfile.honorificName} tapped 'I'm Doing Good' at $nowFormatted.",
                        timestamp = "Today, $nowFormatted",
                        isResolved = true
                    )
                } else {
                    alert
                }
            }
            state.copy(
                hasCheckedInToday = true,
                lastCheckInTime = nowFormatted,
                dailyPulseHistory = updatedPulse,
                emergencyAlerts = updatedAlerts,
                statusBannerMessage = "Check-in sent! Aarav and Meera know you are doing well."
            )
        }
    }

    fun updateDigitalGuardInput(input: String) {
        _uiState.update { it.copy(digitalGuardInput = input) }
    }

    fun analyzeLinkOrMessage(rawInput: String = _uiState.value.digitalGuardInput) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val result = evaluateLinkSafety(trimmed)
        _uiState.update { state ->
            val updatedAlerts = if (result.verdict == SafetyVerdict.DANGEROUS) {
                val newAlert = EmergencyAlert(
                    id = "guard-${System.currentTimeMillis()}",
                    title = "Dangerous scam message caught",
                    detail = "${state.elderlyProfile.honorificName} checked a risky link in Digital Guard and stayed safe.",
                    timestamp = "Just now",
                    isResolved = true,
                    isCritical = false
                )
                listOf(newAlert) + state.emergencyAlerts
            } else {
                state.emergencyAlerts
            }
            state.copy(
                digitalGuardInput = trimmed,
                digitalGuardResult = result,
                emergencyAlerts = updatedAlerts
            )
        }
    }

    fun clearDigitalGuard() {
        _uiState.update { it.copy(digitalGuardInput = "", digitalGuardResult = null) }
    }

    fun triggerSos() {
        val nowFormatted = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
        _uiState.update { state ->
            val sosAlert = EmergencyAlert(
                id = "sos-${System.currentTimeMillis()}",
                title = "SOS Emergency Alert Triggered",
                detail = "${state.elderlyProfile.honorificName} pressed SOS. Live location is being shared with Aarav & Meera.",
                timestamp = "Today, $nowFormatted",
                isResolved = false,
                isCritical = true
            )
            val withoutOldActiveSos = state.emergencyAlerts.filterNot { it.isCritical && !it.isResolved }
            state.copy(
                isSosActive = true,
                sosActivatedAt = nowFormatted,
                remoteSettings = state.remoteSettings.copy(locationSharingEnabled = true),
                emergencyAlerts = listOf(sosAlert) + withoutOldActiveSos
            )
        }
    }

    fun markSosSafe() {
        _uiState.update { state ->
            val resolvedAlerts = state.emergencyAlerts.map { alert ->
                if (alert.isCritical && !alert.isResolved) {
                    alert.copy(
                        title = "SOS Alert marked Safe",
                        detail = "${state.elderlyProfile.honorificName} confirmed everything is okay.",
                        isResolved = true,
                        isCritical = false
                    )
                } else {
                    alert
                }
            }
            state.copy(
                isSosActive = false,
                sosActivatedAt = null,
                emergencyAlerts = resolvedAlerts,
                statusBannerMessage = "All good! Family has been notified that you are safe."
            )
        }
    }

    fun toggleLocationSharing() {
        _uiState.update { state ->
            state.copy(
                remoteSettings = state.remoteSettings.copy(
                    locationSharingEnabled = !state.remoteSettings.locationSharingEnabled
                )
            )
        }
    }

    fun toggleLargeText() {
        _uiState.update { state ->
            state.copy(
                remoteSettings = state.remoteSettings.copy(
                    largeTextEnabled = !state.remoteSettings.largeTextEnabled
                )
            )
        }
    }

    fun toggleAutoCheckLinks() {
        _uiState.update { state ->
            state.copy(
                remoteSettings = state.remoteSettings.copy(
                    autoCheckSuspiciousLinks = !state.remoteSettings.autoCheckSuspiciousLinks
                )
            )
        }
    }

    fun toggleDailyReminder() {
        _uiState.update { state ->
            state.copy(
                remoteSettings = state.remoteSettings.copy(
                    dailyCheckInReminder = !state.remoteSettings.dailyCheckInReminder
                )
            )
        }
    }

    fun setPrimaryEmergencyContact(contactId: String) {
        _uiState.update { state ->
            state.copy(
                familyContacts = state.familyContacts.map { contact ->
                    contact.copy(isPrimaryEmergency = contact.id == contactId)
                }
            )
        }
    }

    fun addFamilyContact(name: String, relation: String, phone: String) {
        val cleanName = name.trim()
        val cleanRelation = relation.trim().ifEmpty { "Family" }
        val cleanPhone = phone.trim()
        if (cleanName.isEmpty() || cleanPhone.isEmpty()) return

        val initials = cleanName
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "FM" }

        val template = SaathiSampleData.familyContacts.first()
        val newContact = FamilyContact(
            id = "c-${System.currentTimeMillis()}",
            name = cleanName,
            relation = cleanRelation,
            phone = cleanPhone,
            initials = initials,
            avatarBg = template.avatarBg,
            avatarTint = template.avatarTint,
            isPrimaryEmergency = false,
            isAvailable = true
        )
        _uiState.update { state ->
            state.copy(familyContacts = state.familyContacts + newContact)
        }
    }

    fun resolveAlert(alertId: String) {
        _uiState.update { state ->
            state.copy(
                emergencyAlerts = state.emergencyAlerts.map { alert ->
                    if (alert.id == alertId) alert.copy(isResolved = true, isCritical = false) else alert
                }
            )
        }
    }

    fun showStatusBanner(message: String) {
        _uiState.update { it.copy(statusBannerMessage = message) }
    }

    fun dismissStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    companion object {
        fun evaluateLinkSafety(rawText: String): LinkSafetyResult {
            val normalized = rawText.lowercase()

            val highRiskKeywords = listOf(
                "kyc", "blocked", "suspend", "electricity", "bescom", "power will be cut",
                "lottery", "prize", "won rs", "otp", "cvv", "pin", "apk", "anydesk",
                "teamviewer", "urgent", "immediately", "verify-now", ".xyz", ".top", ".tk"
            )
            val suspiciousPatterns = listOf(
                "bit.ly", "tinyurl", "shorturl", "t.co", "http://", "offer", "free",
                "reward", "claim", "bank", "pan card", "aadhaar", "refund", "click here"
            )
            val trustedDomains = listOf(
                "irctc.co.in", "gov.in", "nic.in", "sbi.co.in", "hdfcbank.com",
                "icicibank.com", "youtube.com", "whatsapp.com", "google.com"
            )

            val dangerousMatches = highRiskKeywords.count { normalized.contains(it) }
            val suspiciousMatches = suspiciousPatterns.count { normalized.contains(it) }
            val hasTrustedDomain = trustedDomains.any { normalized.contains(it) } &&
                !normalized.contains("bit.ly") &&
                !normalized.contains(".xyz")

            return when {
                dangerousMatches >= 2 || (dangerousMatches >= 1 && suspiciousMatches >= 1) -> {
                    LinkSafetyResult(
                        input = rawText,
                        verdict = SafetyVerdict.DANGEROUS,
                        headline = "Dangerous — Do Not Open",
                        plainExplanation = "This message uses urgent fear tactics (like power cut, bank block, or KYC expiry) with an untrusted link. Scammers use this trick to steal money or phone access.",
                        nextStepAdvice = "Delete this message right away. Do not tap the link or share any OTP. Call Aarav if you are unsure."
                    )
                }
                !hasTrustedDomain && (suspiciousMatches >= 1 || dangerousMatches == 1 || !normalized.startsWith("https://")) -> {
                    LinkSafetyResult(
                        input = rawText,
                        verdict = SafetyVerdict.SUSPICIOUS,
                        headline = "Be Careful — Looks Suspicious",
                        plainExplanation = "We cannot confirm who sent this link. Shortened links or unverified websites can sometimes hide fake pages.",
                        nextStepAdvice = "Avoid entering personal details or bank info here. Ask a family member to check it before you tap."
                    )
                }
                else -> {
                    LinkSafetyResult(
                        input = rawText,
                        verdict = SafetyVerdict.SAFE,
                        headline = "Looks Safe to Visit",
                        plainExplanation = "This points to a known, official website and does not show common scam warning signs.",
                        nextStepAdvice = "You can open this safely, though never share your OTP or PIN with anyone on a call."
                    )
                }
            }
        }
    }
}
