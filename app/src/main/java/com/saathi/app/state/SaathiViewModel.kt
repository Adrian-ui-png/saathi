package com.saathi.app.state

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.saathi.app.authentication.AuthGateway
import com.saathi.app.authentication.AuthOutcome
import com.saathi.app.authentication.FirebaseAuthRepository
import com.saathi.app.data.CloseContactsStore
import com.saathi.app.data.ContactValidator
import com.saathi.app.data.DataStoreCloseContactsRepository
import com.saathi.app.data.DataStoreSaathiPreferences
import com.saathi.app.data.SaathiPreferencesGateway
import com.saathi.app.data.WallpaperStorage
import com.saathi.app.data.models.BackendUserRole
import com.saathi.app.data.models.EmergencyAlertDocument
import com.saathi.app.data.models.FamilyMemberLink
import com.saathi.app.data.models.GeneratedPairingCode
import com.saathi.app.data.models.PairingRequest
import com.saathi.app.data.models.PairingRequestStatus
import com.saathi.app.data.models.UserAccount
import com.saathi.app.data.remote.FirebaseBackendClient
import com.saathi.app.elderly.ElderlyProfileGateway
import com.saathi.app.elderly.FirebaseElderlyProfileRepository
import com.saathi.app.emergency.EmergencyBackendGateway
import com.saathi.app.emergency.FirebaseEmergencyRepository
import com.saathi.app.family.FamilyManagementGateway
import com.saathi.app.family.FamilyMissionsGateway
import com.saathi.app.family.FirebaseFamilyManagementRepository
import com.saathi.app.family.FirebaseFamilyMissionsRepository
import com.saathi.app.firebase.FirebaseRemoteSyncRepository
import com.saathi.app.firebase.RemoteSyncGateway
import com.saathi.app.intelligence.CompanionIntelligenceEngine
import com.saathi.app.intelligence.CompanionIntelligenceGateway
import com.saathi.app.intelligence.CompanionIntelligenceLocalGateway
import com.saathi.app.intelligence.DailyWellbeingSnapshot
import com.saathi.app.intelligence.DataStoreCompanionIntelligenceStore
import com.saathi.app.intelligence.FamilyDailyReport
import com.saathi.app.intelligence.FamilyNotificationPreferences
import com.saathi.app.intelligence.FamilyWeeklyReport
import com.saathi.app.intelligence.FirebaseCompanionIntelligenceRepository
import com.saathi.app.intelligence.MemoryCategory
import com.saathi.app.intelligence.PrivacySharingSettings
import com.saathi.app.intelligence.RoutineInsightSummary
import com.saathi.app.intelligence.SaathiFamilyNotification
import com.saathi.app.intelligence.SaathiMemoryItem
import com.saathi.app.launcher.InstalledAppInfo
import com.saathi.app.launcher.LauncherHelper
import com.saathi.app.notifications.SaathiNotificationChannels
import com.saathi.app.notifications.SaathiNotificationManager
import com.saathi.app.pairing.FirebasePairingRepository
import com.saathi.app.pairing.PairingActionResult
import com.saathi.app.pairing.PairingGateway
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.model.ContactRelationship
import com.saathi.app.model.DailyPulseEntry
import com.saathi.app.model.DailySparkMission
import com.saathi.app.model.DailySparksEngine
import com.saathi.app.model.ElderlyInterestsPreferences
import com.saathi.app.model.ElderlyProfile
import com.saathi.app.model.ElderlyTextSize
import com.saathi.app.model.EmergencyAlert
import com.saathi.app.model.FamilyMissionTask
import com.saathi.app.model.FamilyTaskStatus
import com.saathi.app.model.HomeShortcutOption
import com.saathi.app.model.InterestCategory
import com.saathi.app.model.LinkSafetyResult
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.model.RemoteSetupSettings
import com.saathi.app.model.SaathiSampleData
import com.saathi.app.model.SafetyVerdict
import com.saathi.app.model.SeniorTab
import com.saathi.app.model.SmsDeliveryStatus
import com.saathi.app.model.SocialPreferenceOption
import com.saathi.app.model.SosLocationState
import com.saathi.app.model.SosLocationStatus
import com.saathi.app.model.SosPhase
import com.saathi.app.model.SosRecipientStatus
import com.saathi.app.model.UserRole
import com.saathi.app.sos.SmsStatusListener
import com.saathi.app.sos.SosLocationProvider
import com.saathi.app.sos.SosSmsSender
import com.saathi.app.wellbeing.AlarmManagerReminderScheduler
import com.saathi.app.wellbeing.DataStoreWellbeingStore
import com.saathi.app.wellbeing.FirebaseWellbeingRepository
import com.saathi.app.wellbeing.MedicationDoseStatus
import com.saathi.app.wellbeing.MedicationScheduleItem
import com.saathi.app.wellbeing.MoodOption
import com.saathi.app.wellbeing.RecordSource
import com.saathi.app.wellbeing.ReminderActionReceiver
import com.saathi.app.wellbeing.ReminderRecurrence
import com.saathi.app.wellbeing.ReminderScheduleGateway
import com.saathi.app.wellbeing.ReminderScheduleOutcome
import com.saathi.app.wellbeing.ReminderStatus
import com.saathi.app.wellbeing.SaathiReminder
import com.saathi.app.wellbeing.SleepQuality
import com.saathi.app.wellbeing.WellbeingActivityEntry
import com.saathi.app.wellbeing.WellbeingExerciseType
import com.saathi.app.wellbeing.WellbeingGateway
import com.saathi.app.wellbeing.WellbeingLocalGateway
import com.saathi.app.wellbeing.WellbeingMoodEntry
import com.saathi.app.wellbeing.WellbeingSleepEntry
import com.saathi.app.wellbeing.WellbeingState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.time.ZoneId
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface ContactSaveResult {
    data object Success : ContactSaveResult
    data class ValidationError(
        val nameError: String? = null,
        val phoneError: String? = null
    ) : ContactSaveResult
}

data class ReminderOperationResult(
    val success: Boolean,
    val isDuplicate: Boolean = false,
    val reminder: SaathiReminder? = null,
    val notificationScheduled: Boolean = false,
    val notificationsPermitted: Boolean = true,
    val syncedToCloud: Boolean = false,
    val message: String
)

@Immutable
data class SaathiUiState(
    val selectedRole: UserRole? = null,
    val currentUser: UserAccount? = null,
    val seniorName: String = "",
    val seniorPhoneInput: String = "",
    val seniorEmailInput: String = "",
    val seniorPasswordInput: String = "",
    val familyNameInput: String = "",
    val familyEmailInput: String = "",
    val familyPasswordInput: String = "",
    val familyPairingCode: String = "",
    val isAuthenticating: Boolean = false,
    val authErrorMessage: String? = null,
    val pairingStatusMessage: String? = null,
    val generatedPairingCode: GeneratedPairingCode? = null,
    val pairingCodeRemainingSeconds: Int = 0,
    val isGeneratingPairingCode: Boolean = false,
    val incomingPairingRequests: List<PairingRequest> = emptyList(),
    val submittedPairingRequests: List<PairingRequest> = emptyList(),
    val linkedFamilyMembers: List<FamilyMemberLink> = emptyList(),
    val linkedElderlyProfiles: List<RemoteElderlyConfig> = emptyList(),
    val remoteEmergencyAlerts: List<EmergencyAlertDocument> = emptyList(),
    val isLocationRefreshing: Boolean = false,
    val isCloudSyncActive: Boolean = false,
    val remoteConfig: RemoteElderlyConfig = RemoteElderlyConfig(),
    val showFamilyUpdatedBanner: Boolean = false,
    val currentSeniorTab: SeniorTab = SeniorTab.HOME,
    val elderlyProfile: ElderlyProfile = SaathiSampleData.emptyElderlyProfile,
    val closeContacts: List<CloseContact> = emptyList(),
    val contactsLoaded: Boolean = false,
    val hasCheckedInToday: Boolean = false,
    val lastCheckInTime: String? = null,
    val lastAssistanceRequestedTime: String? = null,
    val wellbeing: WellbeingState = WellbeingState(),
    val digitalGuardInput: String = "",
    val digitalGuardResult: LinkSafetyResult? = null,
    // Working SOS Emergency state
    val sosPhase: SosPhase = SosPhase.IDLE,
    val sosCountdownSeconds: Int = 5,
    val isSosActive: Boolean = false,
    val isSosDispatching: Boolean = false,
    val sosHasNoContactsError: Boolean = false,
    val sosActivatedAt: String? = null,
    val sosLocationState: SosLocationState = SosLocationState(),
    val sosRecipientStatuses: List<SosRecipientStatus> = emptyList(),
    val lastSosMessage: String = "",
    val navigateToSosStatusTick: Int = 0,
    // Family & Launcher state
    val emergencyAlerts: List<EmergencyAlert> = emptyList(),
    val dailyPulseHistory: List<DailyPulseEntry> = emptyList(),
    val remoteSettings: RemoteSetupSettings = RemoteSetupSettings(),
    val statusBannerMessage: String? = null,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val pinnedPackageNames: Set<String> = emptySet(),
    val isDefaultLauncher: Boolean = false,
    val deviceBatteryPercent: Int = 0,
    val hasSmsPermission: Boolean = false,
    val hasPhoneStatePermission: Boolean = false,
    val hasLocationPermission: Boolean = false,
    // Daily Sparks & Interests Onboarding state
    val showInterestsOnboarding: Boolean = false,
    val dismissedInterestsOnboardingInSession: Boolean = false,
    val activeDailySpark: DailySparkMission? = null,
    val recentMissionHistory: List<String> = emptyList(),
    val familyAssignedMission: String? = null,
    // Family-Assigned Tasks ("Give Grandpa a task" / "Today's Tasks")
    val familyMissions: List<FamilyMissionTask> = emptyList(),
    val isMissionsLoading: Boolean = false,
    val isAssigningMission: Boolean = false,
    val missionActionError: String? = null,
    val missionConfirmationMessage: String? = null,
    // Elderly Home Screen Custom Wallpaper (local-only, persisted in DataStore)
    val homeWallpaperUri: String? = null,
    val shakeToSosEnabled: Boolean = true,
    // Companion Persistent Memory, Routine Intelligence, Privacy & Family Reports
    val companionMemories: List<SaathiMemoryItem> = emptyList(),
    val privacySharingSettings: PrivacySharingSettings = PrivacySharingSettings(),
    val dailySnapshots: List<DailyWellbeingSnapshot> = emptyList(),
    val routineInsightSummary: RoutineInsightSummary = RoutineInsightSummary(),
    val familyDailyReports: List<FamilyDailyReport> = emptyList(),
    val familyWeeklyReports: List<FamilyWeeklyReport> = emptyList(),
    val familyNotifications: List<SaathiFamilyNotification> = emptyList(),
    val familyNotificationPrefs: FamilyNotificationPreferences = FamilyNotificationPreferences()
)

class SaathiViewModel(
    private val contactsStore: CloseContactsStore,
    private val prefsGateway: SaathiPreferencesGateway? = null,
    private val remoteSync: RemoteSyncGateway? = null,
    private val authGateway: AuthGateway? = null,
    private val pairingGateway: PairingGateway? = null,
    private val familyGateway: FamilyManagementGateway? = null,
    private val elderlyGateway: ElderlyProfileGateway? = null,
    private val emergencyGateway: EmergencyBackendGateway? = null,
    private val wellbeingGateway: WellbeingGateway? = null,
    private val wellbeingLocalStore: WellbeingLocalGateway? = null,
    private val reminderScheduler: ReminderScheduleGateway? = null,
    private val locationProvider: SosLocationProvider? = null,
    private val appContext: Context? = null,
    private val photoCopier: ((String?, String) -> String?)? = null,
    private val photoDeleter: ((String?) -> Unit)? = null,
    private val missionsGateway: FamilyMissionsGateway? = null,
    private val wallpaperCopier: ((String) -> String?)? = null,
    private val wallpaperDeleter: ((String?) -> Unit)? = null,
    customScope: CoroutineScope? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val intelligenceGateway: CompanionIntelligenceGateway? = null,
    private val intelligenceLocalStore: CompanionIntelligenceLocalGateway? = null
) : ViewModel(), SmsStatusListener {

    private val scope: CoroutineScope = customScope ?: viewModelScope
    private val _uiState = MutableStateFlow(
        SaathiUiState(
            isCloudSyncActive = (authGateway?.isCloudConfigured == true) || (remoteSync?.isCloudConfigured == true)
        )
    )
    val uiState: StateFlow<SaathiUiState> = _uiState.asStateFlow()

    private val smsSender: SosSmsSender? = appContext?.let { SosSmsSender(it, this) }
    private var countdownJob: Job? = null
    private var sosDispatchJob: Job? = null
    private var pairingCodeTimerJob: Job? = null
    private var remoteConfigJob: Job? = null
    private var remoteContactsJob: Job? = null
    private var incomingPairingJob: Job? = null
    private var submittedPairingJob: Job? = null
    private var linkedFamilyMembersJob: Job? = null
    private var linkedElderlyJob: Job? = null
    private var remoteEmergencyAlertsJob: Job? = null
    private var remoteProfileAlertsJob: Job? = null
    private var wellbeingMedsJob: Job? = null
    private var wellbeingRemindersJob: Job? = null
    private var wellbeingLogsJob: Job? = null
    private var wellbeingSummaryJob: Job? = null
    private var familyMissionsJob: Job? = null
    private var memoriesJob: Job? = null
    private var privacyJob: Job? = null
    private var dailySnapshotsJob: Job? = null
    private var dailyReportsJob: Job? = null
    private var weeklyReportsJob: Job? = null
    private var familyNotificationsJob: Job? = null
    private var notificationPrefsJob: Job? = null
    private var listeningElderlyId: String? = null
    private var activeEmergencyAlertId: String? = null
    private var lastAppliedRemoteUpdateMillis: Long = 0L
    private var lastHandledLocationPingMillis: Long = 0L
    private var lastPublishedLocationAtMillis: Long = 0L
    private var lastNotifiedCheckInMillis: Long = 0L
    private var seniorLocationPublishJob: Job? = null
    private var remoteSosAlertsList: List<EmergencyAlert> = emptyList()
    private var remoteProfileAlertsList: List<EmergencyAlert> = emptyList()
    private var pendingDeletedReminderIds: Set<String> = emptySet()

    private val wellbeingSyncReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ReminderActionReceiver.ACTION_WELLBEING_SYNCED) {
                scope.launch {
                    wellbeingLocalStore?.readSnapshot()?.let { snapshot ->
                        _uiState.update { it.copy(wellbeing = snapshot) }
                    }
                }
            }
        }
    }

    init {
        appContext?.let { ctx ->
            runCatching {
                ContextCompat.registerReceiver(
                    ctx,
                    wellbeingSyncReceiver,
                    IntentFilter(ReminderActionReceiver.ACTION_WELLBEING_SYNCED),
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
            }
        }

        wellbeingLocalStore?.let { localWb ->
            scope.launch {
                val savedWb = localWb.readSnapshot()
                pendingDeletedReminderIds = localWb.readPendingDeletedReminderIds()
                _uiState.update { state ->
                    state.copy(wellbeing = savedWb)
                }
                if (_uiState.value.selectedRole != UserRole.FAMILY) {
                    reminderScheduler?.rescheduleAll(savedWb.reminders)
                }
            }
        }
        intelligenceLocalStore?.let { localIntel ->
            scope.launch {
                val savedIntel = localIntel.readSnapshot()
                val today = todayIsoDate()
                _uiState.update { state ->
                    val routine = CompanionIntelligenceEngine.analyzeRoutine(
                        snapshots = savedIntel.dailySnapshots,
                        wellbeing = state.wellbeing,
                        todayIso = today
                    )
                    state.copy(
                        companionMemories = savedIntel.memories,
                        privacySharingSettings = savedIntel.privacySettings,
                        dailySnapshots = savedIntel.dailySnapshots,
                        routineInsightSummary = routine,
                        familyDailyReports = savedIntel.dailyReports,
                        familyWeeklyReports = savedIntel.weeklyReports,
                        familyNotifications = savedIntel.familyNotifications,
                        familyNotificationPrefs = savedIntel.notificationPrefs
                    )
                }
            }
        }
        scope.launch {
            contactsStore.closeContacts.collect { savedContacts ->
                _uiState.update { state ->
                    state.copy(
                        closeContacts = savedContacts,
                        contactsLoaded = true
                    )
                }
            }
        }

        prefsGateway?.let { gateway ->
            scope.launch {
                gateway.configFlow.collect { savedConfig ->
                    lastAppliedRemoteUpdateMillis = savedConfig.updatedAtMillis
                    val checkedInToday = savedConfig.lastCheckInDate == todayIsoDate() &&
                        !savedConfig.lastCheckInTime.isNullOrBlank()
                    _uiState.update { state ->
                        state.copy(
                            remoteConfig = savedConfig,
                            seniorName = savedConfig.elderlyName,
                            remoteSettings = savedConfig.toLegacyRemoteSetup(),
                            hasCheckedInToday = checkedInToday || state.hasCheckedInToday,
                            lastCheckInTime = if (checkedInToday) savedConfig.lastCheckInTime else state.lastCheckInTime,
                            dailyPulseHistory = rebuildDailyPulseFrom(
                                config = savedConfig,
                                profileAlerts = remoteProfileAlertsList,
                                fallbackHistory = state.dailyPulseHistory
                            ),
                            elderlyProfile = state.elderlyProfile.copy(
                                fullName = savedConfig.elderlyName,
                                honorificName = savedConfig.honorificName
                            )
                        )
                    }
                    if (isCloudAvailable() && savedConfig.elderlyId.isNotBlank() && savedConfig.elderlyId != "default-appa-profile") {
                        startRealtimeListeners(savedConfig.elderlyId)
                    }
                }
            }
            scope.launch {
                gateway.homeWallpaperUriFlow.collect { savedWallpaperUri ->
                    _uiState.update { it.copy(homeWallpaperUri = savedWallpaperUri) }
                }
            }
            scope.launch {
                gateway.shakeToSosEnabledFlow.collect { enabled ->
                    _uiState.update { it.copy(shakeToSosEnabled = enabled) }
                }
            }
        }

        authGateway?.let { gateway ->
            if (gateway.isCloudConfigured) {
                scope.launch {
                    val account = gateway.restoreSignedInAccount()
                    if (account != null) {
                        onAccountSignedIn(account)
                    }
                }
            }
        }
    }

    private fun isCloudAvailable(): Boolean =
        authGateway?.isCloudConfigured == true || remoteSync?.isCloudConfigured == true

    override fun onCleared() {
        super.onCleared()
        countdownJob?.cancel()
        pairingCodeTimerJob?.cancel()
        cancelRealtimeListeners()
        smsSender?.unregister()
        appContext?.let { ctx ->
            runCatching { ctx.unregisterReceiver(wellbeingSyncReceiver) }
        }
    }

    private fun cancelRealtimeListeners() {
        remoteConfigJob?.cancel()
        remoteContactsJob?.cancel()
        incomingPairingJob?.cancel()
        submittedPairingJob?.cancel()
        linkedFamilyMembersJob?.cancel()
        linkedElderlyJob?.cancel()
        remoteEmergencyAlertsJob?.cancel()
        remoteProfileAlertsJob?.cancel()
        wellbeingMedsJob?.cancel()
        wellbeingRemindersJob?.cancel()
        wellbeingLogsJob?.cancel()
        wellbeingSummaryJob?.cancel()
        familyMissionsJob?.cancel()
        memoriesJob?.cancel()
        privacyJob?.cancel()
        dailySnapshotsJob?.cancel()
        dailyReportsJob?.cancel()
        weeklyReportsJob?.cancel()
        familyNotificationsJob?.cancel()
        notificationPrefsJob?.cancel()
        remoteSosAlertsList = emptyList()
        remoteProfileAlertsList = emptyList()
        listeningElderlyId = null
    }

    private fun todayIsoDate(): String = LocalDate.now().toString()

    private fun rebuildDailyPulseFrom(
        config: RemoteElderlyConfig,
        profileAlerts: List<EmergencyAlert>,
        fallbackHistory: List<DailyPulseEntry>
    ): List<DailyPulseEntry> {
        val checkedInToday = config.lastCheckInDate == todayIsoDate() &&
            !config.lastCheckInTime.isNullOrBlank()
        val todayEntry = if (checkedInToday) {
            DailyPulseEntry(
                dayLabel = "Today",
                checkedIn = true,
                timeLabel = config.lastCheckInTime ?: "Checked in",
                note = "Feeling good today"
            )
        } else {
            DailyPulseEntry(
                dayLabel = "Today",
                checkedIn = false,
                timeLabel = "Pending",
                note = "Waiting for today's check-in"
            )
        }
        val todayKey = SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date())
        val pastFromCloud = profileAlerts
            .filter { it.type == "checkin" && it.timestampMillis > 0L }
            .mapNotNull { alert ->
                val day = SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(alert.timestampMillis))
                if (day == todayKey) return@mapNotNull null
                val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(alert.timestampMillis))
                DailyPulseEntry(
                    dayLabel = day,
                    checkedIn = true,
                    timeLabel = time,
                    note = alert.detail.ifBlank { "Checked in" }
                )
            }
            .distinctBy { it.dayLabel }

        return listOf(todayEntry) + pastFromCloud
    }

    private fun publishMergedEmergencyAlerts() {
        val merged = (remoteSosAlertsList + remoteProfileAlertsList)
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<EmergencyAlert> { !it.isResolved && it.isCritical }
                    .thenByDescending { it.timestampMillis }
            )
        _uiState.update { state ->
            state.copy(emergencyAlerts = merged)
        }
    }

    fun selectRole(role: UserRole) {
        _uiState.update { it.copy(selectedRole = role, authErrorMessage = null) }
    }

    fun refreshLauncherState(context: Context) {
        val apps = LauncherHelper.loadInstalledApps(context)
        val pinned = LauncherHelper.getPinnedPackages(context, apps)
        val isDefault = LauncherHelper.isDefaultHomeLauncher(context)
        val battery = LauncherHelper.getDeviceBatteryPercent(context)
        val smsGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        val phoneStateGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val locationGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        _uiState.update { state ->
            state.copy(
                installedApps = apps,
                pinnedPackageNames = pinned,
                isDefaultLauncher = isDefault,
                deviceBatteryPercent = battery,
                hasSmsPermission = smsGranted,
                hasPhoneStatePermission = phoneStateGranted,
                hasLocationPermission = locationGranted,
                elderlyProfile = state.elderlyProfile.copy(batteryPercent = battery)
            )
        }
        val isSeniorActive = _uiState.value.selectedRole == UserRole.SENIOR ||
            _uiState.value.currentUser?.role == BackendUserRole.ELDERLY
        if (isSeniorActive && locationGranted && _uiState.value.remoteConfig.locationSharingEnabled) {
            publishSeniorLocation(force = false)
        }
    }

    fun publishSeniorLocation(force: Boolean = true) {
        val provider = locationProvider ?: return
        val now = System.currentTimeMillis()
        if (!force && (now - lastPublishedLocationAtMillis) < 45_000L) return
        if (!_uiState.value.remoteConfig.locationSharingEnabled) return

        lastPublishedLocationAtMillis = now
        seniorLocationPublishJob?.cancel()
        seniorLocationPublishJob = scope.launch {
            val loc = provider.fetchCurrentLocation()
            val lat = loc.latitude
            val lng = loc.longitude
            val url = loc.mapsUrl
            if (lat != null && lng != null && url != null) {
                val updatedAtMs = System.currentTimeMillis()
                val formattedTime = java.text.SimpleDateFormat("dd MMM, h:mm a", java.util.Locale.getDefault())
                    .format(java.util.Date(updatedAtMs))
                _uiState.update { state ->
                    state.copy(
                        sosLocationState = loc,
                        remoteConfig = state.remoteConfig.copy(
                            lastLatitude = lat,
                            lastLongitude = lng,
                            lastLocationUrl = url,
                            lastLocationAddress = loc.statusMessage,
                            lastLocationUpdatedAtMillis = updatedAtMs
                        ),
                        elderlyProfile = state.elderlyProfile.copy(
                            locationAddress = loc.statusMessage,
                            locationUpdatedAt = formattedTime
                        )
                    )
                }
                val elderlyId = _uiState.value.currentUser?.uid ?: _uiState.value.remoteConfig.elderlyId
                elderlyGateway?.publishLiveLocation(
                    elderlyUid = elderlyId,
                    latitude = lat,
                    longitude = lng,
                    locationUrl = url,
                    address = loc.statusMessage
                )
            }
        }
    }

    fun requestFamilyLocationRefresh() {
        val state = _uiState.value
        val elderlyId = state.remoteConfig.elderlyId
        scope.launch {
            _uiState.update { it.copy(isLocationRefreshing = true) }
            if (isCloudAvailable() && elderlyId.isNotBlank() && elderlyId != "default-appa-profile") {
                elderlyGateway?.requestLocationPing(elderlyId)
            } else if (locationProvider != null) {
                val loc = locationProvider.fetchCurrentLocation()
                if (loc.latitude != null && loc.longitude != null && loc.mapsUrl != null) {
                    val nowMs = System.currentTimeMillis()
                    _uiState.update { cur ->
                        cur.copy(
                            sosLocationState = loc,
                            remoteConfig = cur.remoteConfig.copy(
                                lastLatitude = loc.latitude,
                                lastLongitude = loc.longitude,
                                lastLocationUrl = loc.mapsUrl,
                                lastLocationAddress = loc.statusMessage,
                                lastLocationUpdatedAtMillis = nowMs
                            )
                        )
                    }
                }
            }
            delay(1_200L)
            _uiState.update { it.copy(isLocationRefreshing = false) }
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

    fun updateSeniorName(name: String) {
        _uiState.update { it.copy(seniorName = name, authErrorMessage = null) }
    }

    fun updateSeniorEmail(email: String) {
        _uiState.update { it.copy(seniorEmailInput = email, authErrorMessage = null) }
    }

    fun updateSeniorPassword(password: String) {
        _uiState.update { it.copy(seniorPasswordInput = password, authErrorMessage = null) }
    }

    fun updateSeniorPhone(phone: String) {
        _uiState.update { it.copy(seniorPhoneInput = phone) }
    }

    fun updateFamilyName(name: String) {
        _uiState.update { it.copy(familyNameInput = name, authErrorMessage = null) }
    }

    fun updateFamilyEmail(email: String) {
        _uiState.update { it.copy(familyEmailInput = email, authErrorMessage = null) }
    }

    fun updateFamilyPassword(password: String) {
        _uiState.update { it.copy(familyPasswordInput = password, authErrorMessage = null) }
    }

    fun updateFamilyPairingCode(code: String) {
        _uiState.update { it.copy(familyPairingCode = code, authErrorMessage = null) }
    }

    fun selectSeniorTab(tab: SeniorTab) {
        _uiState.update { it.copy(currentSeniorTab = tab) }
    }

    // --- Firebase Auth & Real-time Pairing ---

    fun authenticateWithCredentials(
        role: UserRole,
        createAccount: Boolean,
        name: String,
        email: String,
        password: String,
        onAuthenticated: () -> Unit
    ) {
        val gateway = authGateway
        if (gateway == null) {
            authenticateAndEnter(role, createAccount, onAuthenticated)
            return
        }

        if (_uiState.value.isAuthenticating) return

        _uiState.update { it.copy(isAuthenticating = true, authErrorMessage = null, selectedRole = role) }
        val backendRole = BackendUserRole.fromUiRole(role)
        scope.launch {
            var completedSuccess = false
            try {
                val outcome = if (createAccount) {
                    gateway.registerAccount(
                        name = name,
                        email = email,
                        password = password,
                        role = backendRole
                    )
                } else {
                    gateway.loginAccount(
                        email = email,
                        password = password,
                        expectedRole = backendRole
                    )
                }

                when (outcome) {
                    is AuthOutcome.Success -> {
                        completedSuccess = true
                        onAccountSignedIn(outcome.account)
                        onAuthenticated()
                    }
                    is AuthOutcome.Error -> {
                        _uiState.update {
                            it.copy(
                                isAuthenticating = false,
                                authErrorMessage = outcome.message
                            )
                        }
                    }
                }
            } catch (err: Throwable) {
                if (err is kotlinx.coroutines.CancellationException) throw err
                _uiState.update {
                    it.copy(
                        isAuthenticating = false,
                        authErrorMessage = err.localizedMessage ?: "Sign in failed. Please try again."
                    )
                }
            } finally {
                if (!completedSuccess && _uiState.value.isAuthenticating) {
                    _uiState.update { it.copy(isAuthenticating = false) }
                }
            }
        }
    }

    private fun onAccountSignedIn(account: UserAccount) {
        val uiRole = account.role.toUiRole()
        val currentCfg = _uiState.value.remoteConfig
        val targetElderlyId = when (account.role) {
            BackendUserRole.ELDERLY -> account.uid
            BackendUserRole.FAMILY -> account.linkedElderlyIds.firstOrNull() ?: currentCfg.elderlyId
        }
        val updatedCfg = currentCfg.copy(
            elderlyId = targetElderlyId,
            elderlyName = if (account.role == BackendUserRole.ELDERLY && account.name.isNotBlank()) {
                account.name
            } else {
                currentCfg.elderlyName
            }
        )
        _uiState.update {
            it.copy(
                selectedRole = uiRole,
                currentUser = account,
                isAuthenticating = false,
                authErrorMessage = null,
                remoteConfig = updatedCfg,
                seniorName = if (account.role == BackendUserRole.ELDERLY && account.name.isNotBlank()) {
                    account.name
                } else {
                    it.seniorName
                },
                familyNameInput = if (account.role == BackendUserRole.FAMILY && account.name.isNotBlank()) {
                    account.name
                } else {
                    it.familyNameInput
                }
            )
        }
        scope.launch { prefsGateway?.saveConfig(updatedCfg) }
        scope.launch { authGateway?.syncFcmToken() }

        if (account.role == BackendUserRole.ELDERLY) {
            startRealtimeListeners(account.uid)
        } else {
            startFamilySessionListeners(account.uid)
            if (targetElderlyId.isNotBlank() && targetElderlyId != "default-appa-profile") {
                startRealtimeListeners(targetElderlyId)
            }
        }
    }

    fun authenticateAndEnter(
        role: UserRole,
        createFamilyAccount: Boolean = false,
        onAuthenticated: () -> Unit
    ) {
        val state = _uiState.value
        val gateway = remoteSync
        if (gateway == null || !gateway.isCloudConfigured) {
            _uiState.update { it.copy(selectedRole = role, authErrorMessage = null) }
            onAuthenticated()
            return
        }

        _uiState.update { it.copy(isAuthenticating = true, authErrorMessage = null, selectedRole = role) }
        scope.launch {
            val result = if (role == UserRole.SENIOR) {
                gateway.signInSeniorSession(
                    name = state.seniorName,
                    pairingCode = state.remoteConfig.pairingCode
                )
            } else {
                gateway.signInFamilySession(
                    email = state.familyEmailInput,
                    password = state.familyPasswordInput,
                    createAccount = createFamilyAccount,
                    familyName = state.familyNameInput,
                    pairingCode = state.familyPairingCode
                )
            }

            if (result.success) {
                val targetElderlyId = result.elderlyId ?: state.remoteConfig.elderlyId
                val updatedConfig = _uiState.value.remoteConfig.copy(
                    elderlyId = targetElderlyId,
                    pairingCode = state.familyPairingCode.trim().uppercase().ifEmpty {
                        _uiState.value.remoteConfig.pairingCode
                    }
                )
                _uiState.update {
                    it.copy(
                        isAuthenticating = false,
                        remoteConfig = updatedConfig,
                        authErrorMessage = null
                    )
                }
                prefsGateway?.saveConfig(updatedConfig)
                startRealtimeListeners(targetElderlyId)
                onAuthenticated()
            } else {
                _uiState.update {
                    it.copy(
                        isAuthenticating = false,
                        authErrorMessage = result.errorMessage ?: "Sign in failed."
                    )
                }
            }
        }
    }

    fun generateNewPairingCode() {
        val gateway = pairingGateway ?: return
        if (_uiState.value.isGeneratingPairingCode) return
        _uiState.update { it.copy(isGeneratingPairingCode = true, pairingStatusMessage = null) }
        scope.launch {
            try {
                when (val res = gateway.generatePairingCode()) {
                    is PairingActionResult.Success -> {
                        val generated = res.value
                        _uiState.update {
                            it.copy(
                                isGeneratingPairingCode = false,
                                generatedPairingCode = generated,
                                pairingCodeRemainingSeconds = generated.ttlSeconds
                            )
                        }
                        startPairingCodeTimer(generated.expiresAtMillis)
                    }
                    is PairingActionResult.Error -> {
                        _uiState.update {
                            it.copy(
                                isGeneratingPairingCode = false,
                                pairingStatusMessage = res.message
                            )
                        }
                    }
                }
            } catch (err: Throwable) {
                if (err is kotlinx.coroutines.CancellationException) throw err
                _uiState.update {
                    it.copy(
                        isGeneratingPairingCode = false,
                        pairingStatusMessage = err.localizedMessage ?: "Could not generate pairing code."
                    )
                }
            } finally {
                if (_uiState.value.isGeneratingPairingCode) {
                    _uiState.update { it.copy(isGeneratingPairingCode = false) }
                }
            }
        }
    }

    private fun startPairingCodeTimer(expiresAtMillis: Long) {
        pairingCodeTimerJob?.cancel()
        pairingCodeTimerJob = scope.launch {
            while (true) {
                val remaining = ((expiresAtMillis - System.currentTimeMillis()) / 1000L).toInt()
                if (remaining <= 0) {
                    _uiState.update {
                        it.copy(pairingCodeRemainingSeconds = 0, generatedPairingCode = null)
                    }
                    break
                }
                _uiState.update { it.copy(pairingCodeRemainingSeconds = remaining) }
                delay(1_000L)
            }
        }
    }

    fun submitPairingRequest(
        codeInput: String,
        relationship: ContactRelationship = ContactRelationship.SON
    ) {
        val clean = codeInput.filter { it.isDigit() }
        if (clean.length != 8) {
            _uiState.update {
                it.copy(pairingStatusMessage = "Please enter the 8-digit pairing code shown on your parent's phone.")
            }
            return
        }
        val gateway = pairingGateway ?: run {
            linkParentByPairingCode(codeInput)
            return
        }

        scope.launch {
            _uiState.update { it.copy(pairingStatusMessage = "Sending pairing request…") }
            when (val res = gateway.submitPairingRequest(clean, relationship)) {
                is PairingActionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            familyPairingCode = "",
                            pairingStatusMessage = "Request sent! Waiting for your parent to approve on their phone."
                        )
                    }
                }
                is PairingActionResult.Error -> {
                    _uiState.update { it.copy(pairingStatusMessage = res.message) }
                }
            }
        }
    }

    fun respondToPairingRequest(requestId: String, approve: Boolean) {
        val gateway = pairingGateway ?: return
        scope.launch {
            when (val res = gateway.respondToPairingRequest(requestId, approve)) {
                is PairingActionResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            incomingPairingRequests = state.incomingPairingRequests.filterNot { it.requestId == requestId },
                            statusBannerMessage = if (approve) {
                                "Family member connected!"
                            } else {
                                "Pairing request declined."
                            }
                        )
                    }
                }
                is PairingActionResult.Error -> {
                    _uiState.update { it.copy(statusBannerMessage = res.message) }
                }
            }
        }
    }

    fun revokeLinkedFamilyMember(familyUid: String) {
        val gateway = pairingGateway ?: return
        val elderlyUid = _uiState.value.remoteConfig.elderlyId
        scope.launch {
            gateway.revokeFamilyMember(elderlyUid, familyUid)
        }
    }

    fun selectManagedElderlyProfile(elderlyUid: String) {
        val target = _uiState.value.linkedElderlyProfiles.firstOrNull { it.elderlyId == elderlyUid } ?: return
        _uiState.update { state ->
            state.copy(
                remoteConfig = target,
                seniorName = target.elderlyName,
                remoteSettings = target.toLegacyRemoteSetup(),
                elderlyProfile = state.elderlyProfile.copy(
                    fullName = target.elderlyName,
                    honorificName = target.honorificName
                )
            )
        }
        startRealtimeListeners(elderlyUid)
    }

    fun linkParentByPairingCode(codeInput: String) {
        val cleanDigits = codeInput.filter { it.isDigit() }
        if (cleanDigits.length == 8 && pairingGateway != null && isCloudAvailable()) {
            submitPairingRequest(cleanDigits, ContactRelationship.SON)
            return
        }
        val code = codeInput.trim().uppercase()
        if (code.isEmpty()) {
            _uiState.update { it.copy(pairingStatusMessage = "Please enter a pairing code.") }
            return
        }
        val gateway = remoteSync
        if (gateway == null || !gateway.isCloudConfigured) {
            val updated = _uiState.value.remoteConfig.copy(pairingCode = code)
            _uiState.update {
                it.copy(
                    remoteConfig = updated,
                    familyPairingCode = code,
                    pairingStatusMessage = "Pairing code $code saved locally."
                )
            }
            scope.launch { prefsGateway?.saveConfig(updated) }
            return
        }

        scope.launch {
            _uiState.update { it.copy(pairingStatusMessage = "Linking profile…") }
            val result = gateway.linkElderlyByPairingCode(code)
            if (result.success && !result.elderlyId.isNullOrBlank()) {
                val updated = _uiState.value.remoteConfig.copy(
                    elderlyId = result.elderlyId,
                    pairingCode = code
                )
                _uiState.update {
                    it.copy(
                        remoteConfig = updated,
                        familyPairingCode = code,
                        pairingStatusMessage = "Connected to parent's Saathi profile!"
                    )
                }
                prefsGateway?.saveConfig(updated)
                startRealtimeListeners(result.elderlyId)
            } else {
                _uiState.update {
                    it.copy(pairingStatusMessage = result.errorMessage ?: "Could not link code $code.")
                }
            }
        }
    }

    fun clearPairingStatus() {
        _uiState.update { it.copy(pairingStatusMessage = null) }
    }

    fun signOutSession() {
        cancelRealtimeListeners()
        pairingCodeTimerJob?.cancel()
        authGateway?.logout()
        remoteSync?.signOut()
        _uiState.update {
            it.copy(
                selectedRole = null,
                currentUser = null,
                showFamilyUpdatedBanner = false,
                generatedPairingCode = null,
                pairingCodeRemainingSeconds = 0,
                incomingPairingRequests = emptyList(),
                submittedPairingRequests = emptyList(),
                linkedFamilyMembers = emptyList(),
                linkedElderlyProfiles = emptyList(),
                remoteEmergencyAlerts = emptyList(),
                familyMissions = emptyList(),
                missionActionError = null,
                missionConfirmationMessage = null,
                companionMemories = emptyList(),
                privacySharingSettings = PrivacySharingSettings(),
                dailySnapshots = emptyList(),
                routineInsightSummary = RoutineInsightSummary(),
                familyDailyReports = emptyList(),
                familyWeeklyReports = emptyList(),
                familyNotifications = emptyList(),
                familyNotificationPrefs = FamilyNotificationPreferences()
            )
        }
    }

    private fun startFamilySessionListeners(familyUid: String) {
        if (!isCloudAvailable() || familyUid.isBlank()) return

        submittedPairingJob?.cancel()
        pairingGateway?.let { pGateway ->
            submittedPairingJob = scope.launch {
                pGateway.observeSubmittedPairingRequests(familyUid).collect { requests ->
                    val prevApprovedIds = _uiState.value.submittedPairingRequests
                        .filter { it.status == PairingRequestStatus.APPROVED }
                        .map { it.requestId }
                        .toSet()
                    _uiState.update { it.copy(submittedPairingRequests = requests) }

                    // On Spark plan, attach newly approved elderlyUids into users/{familyUid}.linkedElderlyIds once.
                    val alreadyLinked = _uiState.value.currentUser?.linkedElderlyIds.orEmpty().toSet() +
                        _uiState.value.linkedElderlyProfiles.map { it.elderlyId }.toSet()
                    val approved = requests.filter { it.status == PairingRequestStatus.APPROVED }
                    approved.forEach { req ->
                        if (req.elderlyUid !in alreadyLinked) {
                            familyGateway?.attachLinkedElderlyId(familyUid, req.elderlyUid)
                        }
                        if (req.requestId !in prevApprovedIds && prevApprovedIds.isNotEmpty()) {
                            appContext?.let { ctx ->
                                SaathiNotificationManager.showNotification(
                                    context = ctx,
                                    channelId = SaathiNotificationChannels.PAIRING_UPDATES,
                                    title = "Connection Approved",
                                    body = "You are now connected to your senior's Saathi."
                                )
                            }
                        }
                    }
                }
            }
        }

        linkedElderlyJob?.cancel()
        familyGateway?.let { fGateway ->
            linkedElderlyJob = scope.launch {
                fGateway.observeLinkedElderlyIds(familyUid).collect { ids ->
                    val profiles = fGateway.fetchLinkedElderlyProfiles(ids)
                    _uiState.update { state ->
                        val activeId = state.remoteConfig.elderlyId
                        val shouldSwitch = activeId.isBlank() ||
                            activeId == "default-appa-profile" ||
                            profiles.none { it.elderlyId == activeId }
                        val chosen = if (shouldSwitch) profiles.firstOrNull() else null
                        if (chosen != null) {
                            val triggerOnboarding = state.selectedRole == UserRole.FAMILY &&
                                chosen.elderlyId.isNotBlank() &&
                                chosen.elderlyId != "default-appa-profile" &&
                                !chosen.interestsSetupCompleted &&
                                !state.dismissedInterestsOnboardingInSession
                            state.copy(
                                linkedElderlyProfiles = profiles,
                                remoteConfig = chosen,
                                seniorName = chosen.elderlyName,
                                remoteSettings = chosen.toLegacyRemoteSetup(),
                                showInterestsOnboarding = state.showInterestsOnboarding || triggerOnboarding,
                                elderlyProfile = state.elderlyProfile.copy(
                                    fullName = chosen.elderlyName,
                                    honorificName = chosen.honorificName
                                )
                            )
                        } else {
                            state.copy(linkedElderlyProfiles = profiles)
                        }
                    }
                    val targetId = _uiState.value.remoteConfig.elderlyId
                    if (targetId.isNotBlank() && targetId != "default-appa-profile") {
                        startRealtimeListeners(targetId)
                    }
                }
            }
        }
    }

    fun startRealtimeListeners(elderlyId: String) {
        if (!isCloudAvailable() || elderlyId.isBlank()) return
        val profileAlertsActive = elderlyGateway == null || remoteProfileAlertsJob?.isActive == true
        if (listeningElderlyId == elderlyId &&
            remoteConfigJob?.isActive == true &&
            remoteContactsJob?.isActive == true &&
            profileAlertsActive
        ) {
            return
        }
        listeningElderlyId = elderlyId

        val configFlow = elderlyGateway?.observeElderlyProfile(elderlyId)
            ?: remoteSync?.observeElderlyConfig(elderlyId)
        remoteConfigJob?.cancel()
        if (configFlow != null) {
            remoteConfigJob = scope.launch {
                configFlow.collect { incoming ->
                    applyIncomingRemoteConfig(incoming)
                }
            }
        }

        val contactsFlow = elderlyGateway?.observeCloseContacts(elderlyId)
            ?: remoteSync?.observeRemoteContacts(elderlyId)
        remoteContactsJob?.cancel()
        if (contactsFlow != null) {
            remoteContactsJob = scope.launch {
                contactsFlow.collect { remoteList ->
                    if (remoteList != _uiState.value.closeContacts) {
                        _uiState.update { it.copy(closeContacts = remoteList, contactsLoaded = true) }
                        contactsStore.saveContacts(remoteList)
                    }
                }
            }
        }

        pairingGateway?.let { pGateway ->
            incomingPairingJob?.cancel()
            incomingPairingJob = scope.launch {
                pGateway.observeIncomingPairingRequests(elderlyId).collect { requests ->
                    val prevIds = _uiState.value.incomingPairingRequests.map { it.requestId }.toSet()
                    _uiState.update { it.copy(incomingPairingRequests = requests) }
                    requests.firstOrNull { it.requestId !in prevIds }?.let { newest ->
                        appContext?.let { ctx ->
                            SaathiNotificationManager.showNotification(
                                context = ctx,
                                channelId = SaathiNotificationChannels.PAIRING_REQUESTS,
                                title = "New Family Request",
                                body = "${newest.familyName} wants to connect to your Saathi.",
                                highPriority = true
                            )
                        }
                    }
                }
            }

            linkedFamilyMembersJob?.cancel()
            linkedFamilyMembersJob = scope.launch {
                pGateway.observeLinkedFamilyMembers(elderlyId).collect { members ->
                    _uiState.update { it.copy(linkedFamilyMembers = members) }
                }
            }
        }

        emergencyGateway?.let { eGateway ->
            remoteEmergencyAlertsJob?.cancel()
            remoteEmergencyAlertsJob = scope.launch {
                eGateway.observeEmergencyAlerts(elderlyId).collect { docs ->
                    val prevActiveIds = _uiState.value.remoteEmergencyAlerts
                        .filter { it.status != "resolved" }
                        .map { it.alertId }
                        .toSet()
                    val mapped = docs.map { doc ->
                        val ts = if (doc.timestampMillis > 0L) {
                            java.text.SimpleDateFormat("dd MMM, h:mm a", java.util.Locale.getDefault())
                                .format(java.util.Date(doc.timestampMillis))
                        } else {
                            "Just now"
                        }
                        val sentSummary = doc.recipientStatuses.joinToString(", ") {
                            "${it.contactName}: ${it.status}"
                        }
                        EmergencyAlert(
                            id = doc.alertId,
                            title = if (doc.status == "resolved") "SOS Alert resolved" else "🚨 SOS Emergency Alert",
                            detail = buildString {
                                if (doc.locationUrl.isNotBlank()) append("Location: ${doc.locationUrl}")
                                if (sentSummary.isNotBlank()) {
                                    if (isNotEmpty()) append("\n")
                                    append("SMS: $sentSummary")
                                }
                            }.ifBlank { "Emergency alert recorded." },
                            timestamp = ts,
                            isResolved = doc.status == "resolved",
                            isCritical = doc.status != "resolved",
                            type = "sos",
                            timestampMillis = doc.timestampMillis
                        )
                    }
                    remoteSosAlertsList = mapped
                    _uiState.update { it.copy(remoteEmergencyAlerts = docs) }
                    publishMergedEmergencyAlerts()
                    if (_uiState.value.selectedRole == UserRole.FAMILY) {
                        val newCritical = docs.firstOrNull {
                            it.status != "resolved" && it.alertId !in prevActiveIds
                        }
                        if (newCritical != null) {
                            appContext?.let { ctx ->
                                SaathiNotificationManager.showNotification(
                                    context = ctx,
                                    channelId = SaathiNotificationChannels.EMERGENCY_ALERTS,
                                    title = "🚨 SOS Alert from ${_uiState.value.remoteConfig.elderlyName}",
                                    body = newCritical.locationUrl.ifBlank {
                                        "Emergency SOS triggered. Open Saathi immediately."
                                    },
                                    highPriority = true
                                )
                            }
                        }
                    }
                }
            }
        }

        elderlyGateway?.let { profileGw ->
            remoteProfileAlertsJob?.cancel()
            remoteProfileAlertsJob = scope.launch {
                profileGw.observeProfileAlerts(elderlyId).collect { alerts ->
                    val prevIds = remoteProfileAlertsList.map { it.id }.toSet()
                    remoteProfileAlertsList = alerts
                    publishMergedEmergencyAlerts()
                    _uiState.update { state ->
                        state.copy(
                            dailyPulseHistory = rebuildDailyPulseFrom(
                                config = state.remoteConfig,
                                profileAlerts = alerts,
                                fallbackHistory = state.dailyPulseHistory
                            )
                        )
                    }
                    if (_uiState.value.selectedRole == UserRole.FAMILY) {
                        val newAssist = alerts.firstOrNull {
                            it.type == "assistance" && !it.isResolved && it.id !in prevIds &&
                                (System.currentTimeMillis() - it.timestampMillis) < 180_000L
                        }
                        if (newAssist != null) {
                            appContext?.let { ctx ->
                                SaathiNotificationManager.showNotification(
                                    context = ctx,
                                    channelId = SaathiNotificationChannels.EMERGENCY_ALERTS,
                                    title = newAssist.title,
                                    body = newAssist.detail.ifBlank { "Parent tapped Ask Family for Help." },
                                    highPriority = true
                                )
                            }
                        }
                    }
                }
            }
        }

        wellbeingGateway?.let { wbGw ->
            wellbeingMedsJob?.cancel()
            wellbeingMedsJob = scope.launch {
                wbGw.observeMedications(elderlyId).collect { remoteMeds ->
                    val localPending = _uiState.value.wellbeing.medications.filter { it.pendingSync }
                    localPending.forEach { med ->
                        if (wbGw.upsertMedication(elderlyId, med.copy(pendingSync = false))) {
                            _uiState.update { state ->
                                state.copy(
                                    wellbeing = state.wellbeing.copy(
                                        medications = state.wellbeing.medications.map {
                                            if (it.id == med.id) it.copy(pendingSync = false) else it
                                        }
                                    )
                                )
                            }
                        }
                    }
                    val remoteById = remoteMeds.associateBy { it.id }
                    val pendingById = localPending.associateBy { it.id }
                    val merged = (remoteMeds.map { pendingById[it.id] ?: it } +
                        localPending.filter { it.id !in remoteById })
                        .distinctBy { it.id }
                    _uiState.update { state ->
                        val next = state.wellbeing.copy(medications = merged)
                        state.copy(wellbeing = next)
                    }
                    wellbeingLocalStore?.saveState(_uiState.value.wellbeing)
                    refreshCompanionIntelligenceOnActivity(syncToCloud = false)
                }
            }

            wellbeingRemindersJob?.cancel()
            wellbeingRemindersJob = scope.launch {
                wbGw.observeReminders(elderlyId).collect { remoteReminders ->
                    // Flush offline pending deletes cleanly before merging
                    if (pendingDeletedReminderIds.isNotEmpty()) {
                        val toRemove = pendingDeletedReminderIds.toList()
                        val remainingFailed = mutableSetOf<String>()
                        toRemove.forEach { delId ->
                            if (!wbGw.deleteReminder(elderlyId, delId)) {
                                remainingFailed.add(delId)
                            }
                        }
                        pendingDeletedReminderIds = remainingFailed
                        wellbeingLocalStore?.savePendingDeletedReminderIds(remainingFailed)
                    }

                    val localReminders = _uiState.value.wellbeing.reminders
                    val remoteSignatures = remoteReminders.map { reminderSignature(it) }.toSet()
                    val remoteById = remoteReminders.associateBy { it.id }

                    // Flush offline-created/edited reminders cleanly without creating duplicates
                    val localPending = localReminders.filter { it.pendingSync && it.id !in pendingDeletedReminderIds }
                    localPending.forEach { rem ->
                        val duplicateRemote = remoteById[rem.id] ?: remoteReminders.firstOrNull {
                            reminderSignature(it) == reminderSignature(rem)
                        }
                        if (duplicateRemote != null && duplicateRemote.id != rem.id) {
                            // Remote already has an equivalent reminder; drop redundant local duplicate
                            reminderScheduler?.cancelReminder(rem.id)
                        } else {
                            val synced = wbGw.upsertReminder(elderlyId, rem.copy(pendingSync = false))
                            if (synced) {
                                _uiState.update { state ->
                                    state.copy(
                                        wellbeing = state.wellbeing.copy(
                                            reminders = state.wellbeing.reminders.map {
                                                if (it.id == rem.id) it.copy(pendingSync = false) else it
                                            }
                                        )
                                    )
                                }
                            }
                        }
                    }

                    val filteredRemote = remoteReminders.filterNot { it.id in pendingDeletedReminderIds }
                    val pendingUnique = localPending.filter { rem ->
                        rem.id !in remoteById && reminderSignature(rem) !in remoteSignatures
                    }
                    val merged = (pendingUnique + filteredRemote).distinctBy { reminderSignature(it) }

                    _uiState.update { state ->
                        state.copy(wellbeing = state.wellbeing.copy(reminders = merged))
                    }
                    wellbeingLocalStore?.saveState(_uiState.value.wellbeing)

                    if (_uiState.value.selectedRole != UserRole.FAMILY) {
                        reminderScheduler?.rescheduleAll(merged)
                    }
                }
            }

            wellbeingLogsJob?.cancel()
            wellbeingLogsJob = scope.launch {
                wbGw.observeWellbeingLogs(elderlyId).collect { rawLogs ->
                    val localWb = _uiState.value.wellbeing
                    localWb.moodHistory.filter { it.pendingSync }.forEach { wbGw.recordMood(elderlyId, it) }
                    localWb.sleepHistory.filter { it.pendingSync }.forEach { wbGw.recordSleep(elderlyId, it) }
                    localWb.activityLogs.filter { it.pendingSync }.forEach { wbGw.recordActivity(elderlyId, it) }

                    val remoteMoods = rawLogs.filter { it["type"] == "mood" }.mapNotNull { doc ->
                        val id = doc["id"] as? String ?: return@mapNotNull null
                        val mood = doc["mood"] as? String ?: return@mapNotNull null
                        WellbeingMoodEntry(
                            id = id,
                            mood = mood,
                            note = doc["note"] as? String ?: "",
                            dateIso = doc["dateIso"] as? String ?: "",
                            timeLabel = doc["timeLabel"] as? String ?: "",
                            source = RecordSource.fromRaw(doc["source"] as? String),
                            timestampMillis = (doc["timestampMillis"] as? Number)?.toLong() ?: 0L
                        )
                    }
                    val remoteSleeps = rawLogs.filter { it["type"] == "sleep" }.mapNotNull { doc ->
                        val id = doc["id"] as? String ?: return@mapNotNull null
                        val quality = doc["quality"] as? String ?: return@mapNotNull null
                        WellbeingSleepEntry(
                            id = id,
                            dateIso = doc["dateIso"] as? String ?: "",
                            quality = quality,
                            hoursSlept = (doc["hoursSlept"] as? Number)?.toDouble() ?: 7.0,
                            wakeUpTimeLabel = doc["wakeUpTimeLabel"] as? String,
                            note = doc["note"] as? String ?: "",
                            source = RecordSource.fromRaw(doc["source"] as? String),
                            timestampMillis = (doc["timestampMillis"] as? Number)?.toLong() ?: 0L
                        )
                    }
                    val remoteActivities = rawLogs.filter { it["type"] == "activity" }.mapNotNull { doc ->
                        val id = doc["id"] as? String ?: return@mapNotNull null
                        val title = doc["title"] as? String ?: return@mapNotNull null
                        WellbeingActivityEntry(
                            id = id,
                            title = title,
                            note = doc["note"] as? String ?: "",
                            category = doc["category"] as? String ?: "daily_note",
                            dateIso = doc["dateIso"] as? String ?: "",
                            timeLabel = doc["timeLabel"] as? String ?: "",
                            source = RecordSource.fromRaw(doc["source"] as? String),
                            timestampMillis = (doc["timestampMillis"] as? Number)?.toLong() ?: 0L
                        )
                    }
                    val mergedMoods = (remoteMoods + localWb.moodHistory.filter { it.pendingSync })
                        .distinctBy { it.id }
                        .sortedByDescending { it.timestampMillis }
                    val mergedSleeps = (remoteSleeps + localWb.sleepHistory.filter { it.pendingSync })
                        .distinctBy { it.id }
                        .sortedByDescending { it.timestampMillis }
                    val mergedActivities = (remoteActivities + localWb.activityLogs.filter { it.pendingSync })
                        .distinctBy { it.id }
                        .sortedByDescending { it.timestampMillis }

                    _uiState.update { state ->
                        state.copy(
                            wellbeing = state.wellbeing.copy(
                                moodHistory = mergedMoods,
                                sleepHistory = mergedSleeps,
                                activityLogs = mergedActivities
                            )
                        )
                    }
                    wellbeingLocalStore?.saveState(_uiState.value.wellbeing)
                    refreshCompanionIntelligenceOnActivity(syncToCloud = false)
                }
            }

            wellbeingSummaryJob?.cancel()
            wellbeingSummaryJob = scope.launch {
                wbGw.observeDailySummary(elderlyId).collect { summary ->
                    val today = todayIsoDate()
                    val summaryDate = summary["dateIso"] as? String
                    if (summaryDate == today) {
                        val water = (summary["waterGlassesToday"] as? Number)?.toInt() ?: 0
                        val breathing = (summary["breathingMinutesToday"] as? Number)?.toInt() ?: 0
                        val breathingSessions = (summary["breathingSessionsToday"] as? Number)?.toInt() ?: 0
                        val meditation = (summary["meditationMinutesToday"] as? Number)?.toInt() ?: 0
                        val meditationSessions = (summary["meditationSessionsToday"] as? Number)?.toInt() ?: 0
                        _uiState.update { state ->
                            val curWater = if (state.wellbeing.waterDateIso == today) state.wellbeing.waterGlassesToday else 0
                            val curBreath = if (state.wellbeing.exerciseDateIso == today) state.wellbeing.breathingMinutesToday else 0
                            val curBreathSess = if (state.wellbeing.exerciseDateIso == today) state.wellbeing.breathingSessionsToday else 0
                            val curMed = if (state.wellbeing.exerciseDateIso == today) state.wellbeing.meditationMinutesToday else 0
                            val curMedSess = if (state.wellbeing.exerciseDateIso == today) state.wellbeing.meditationSessionsToday else 0
                            state.copy(
                                wellbeing = state.wellbeing.copy(
                                    waterDateIso = today,
                                    waterGlassesToday = maxOf(water, curWater),
                                    exerciseDateIso = today,
                                    breathingMinutesToday = maxOf(breathing, curBreath),
                                    breathingSessionsToday = maxOf(breathingSessions, curBreathSess),
                                    meditationMinutesToday = maxOf(meditation, curMed),
                                    meditationSessionsToday = maxOf(meditationSessions, curMedSess)
                                )
                            )
                        }
                        wellbeingLocalStore?.saveState(_uiState.value.wellbeing)
                        refreshCompanionIntelligenceOnActivity(syncToCloud = false)
                    }
                }
            }
        }

        missionsGateway?.let { mGw ->
            familyMissionsJob?.cancel()
            val isLocalProfile = elderlyId.isBlank() || elderlyId.startsWith("local-") || elderlyId == "default-appa-profile"
            _uiState.update { it.copy(isMissionsLoading = !isLocalProfile) }
            familyMissionsJob = scope.launch {
                val loadingFallbackJob = if (!isLocalProfile) {
                    launch {
                        delay(5_000L)
                        if (_uiState.value.isMissionsLoading) {
                            _uiState.update { it.copy(isMissionsLoading = false) }
                        }
                    }
                } else {
                    null
                }
                mGw.observeMissions(elderlyId).collect { tasks ->
                    loadingFallbackJob?.cancel()
                    val topPendingTitle = tasks
                        .firstOrNull { it.status == FamilyTaskStatus.PENDING }
                        ?.title
                    _uiState.update { state ->
                        state.copy(
                            familyMissions = tasks,
                            isMissionsLoading = false,
                            familyAssignedMission = topPendingTitle
                        )
                    }
                    refreshCompanionIntelligenceOnActivity(syncToCloud = false)
                }
            }
        }

        intelligenceGateway?.let { intelGw ->
            if (_uiState.value.selectedRole != UserRole.FAMILY) {
                memoriesJob?.cancel()
                memoriesJob = scope.launch {
                    intelGw.observeMemories(elderlyId).collect { remoteMemories ->
                        val localOnly = _uiState.value.companionMemories.filter { local ->
                            remoteMemories.none { it.id == local.id }
                        }
                        val merged = (remoteMemories + localOnly)
                            .distinctBy { it.id }
                            .sortedByDescending { it.updatedAtMillis }
                        _uiState.update { it.copy(companionMemories = merged) }
                        intelligenceLocalStore?.saveMemories(merged)
                    }
                }
            }

            privacyJob?.cancel()
            privacyJob = scope.launch {
                intelGw.observePrivacySettings(elderlyId).collect { settings ->
                    _uiState.update { it.copy(privacySharingSettings = settings) }
                    intelligenceLocalStore?.savePrivacySettings(settings)
                    refreshCompanionIntelligenceOnActivity(syncToCloud = false)
                }
            }

            dailySnapshotsJob?.cancel()
            dailySnapshotsJob = scope.launch {
                intelGw.observeDailySnapshots(elderlyId).collect { snapshots ->
                    val today = todayIsoDate()
                    val merged = (snapshots + _uiState.value.dailySnapshots)
                        .distinctBy { it.dateIso }
                        .sortedByDescending { it.dateIso }
                        .take(30)
                    _uiState.update { state ->
                        state.copy(
                            dailySnapshots = merged,
                            routineInsightSummary = CompanionIntelligenceEngine.analyzeRoutine(
                                snapshots = merged,
                                wellbeing = state.wellbeing,
                                todayIso = today
                            )
                        )
                    }
                    intelligenceLocalStore?.saveDailySnapshots(merged)
                    refreshCompanionIntelligenceOnActivity(syncToCloud = false)
                }
            }

            dailyReportsJob?.cancel()
            dailyReportsJob = scope.launch {
                intelGw.observeDailyReports(elderlyId).collect { reports ->
                    val merged = (reports + _uiState.value.familyDailyReports)
                        .distinctBy { it.dateIso }
                        .sortedByDescending { it.dateIso }
                        .take(14)
                    _uiState.update { it.copy(familyDailyReports = merged) }
                    intelligenceLocalStore?.saveDailyReports(merged)
                }
            }

            weeklyReportsJob?.cancel()
            weeklyReportsJob = scope.launch {
                intelGw.observeWeeklyReports(elderlyId).collect { reports ->
                    val merged = (reports + _uiState.value.familyWeeklyReports)
                        .distinctBy { it.weekId }
                        .sortedByDescending { it.endDateIso }
                        .take(8)
                    _uiState.update { it.copy(familyWeeklyReports = merged) }
                    intelligenceLocalStore?.saveWeeklyReports(merged)
                }
            }

            familyNotificationsJob?.cancel()
            familyNotificationsJob = scope.launch {
                intelGw.observeFamilyNotifications(elderlyId).collect { notifications ->
                    val prevIds = _uiState.value.familyNotifications.map { it.id }.toSet()
                    val merged = notifications.distinctBy { it.id }.sortedByDescending { it.timestampMillis }
                    _uiState.update { it.copy(familyNotifications = merged) }
                    intelligenceLocalStore?.saveFamilyNotifications(merged)

                    if (_uiState.value.selectedRole == UserRole.FAMILY && prevIds.isNotEmpty()) {
                        val newest = merged.firstOrNull {
                            !it.isRead && it.id !in prevIds &&
                                (System.currentTimeMillis() - it.timestampMillis) < 300_000L
                        }
                        if (newest != null) {
                            appContext?.let { ctx ->
                                SaathiNotificationManager.showNotification(
                                    context = ctx,
                                    channelId = SaathiNotificationChannels.REMINDERS,
                                    title = newest.title,
                                    body = newest.message
                                )
                            }
                        }
                    }
                }
            }

            notificationPrefsJob?.cancel()
            notificationPrefsJob = scope.launch {
                intelGw.observeNotificationPrefs(elderlyId).collect { prefs ->
                    _uiState.update { it.copy(familyNotificationPrefs = prefs) }
                    intelligenceLocalStore?.saveNotificationPrefs(prefs)
                }
            }
        }
    }

    fun applyIncomingRemoteConfig(incoming: RemoteElderlyConfig) {
        val currentState = _uiState.value
        val currentCfg = currentState.remoteConfig
        // Preserve newer unsynced local interests edits when same profile receives older cloud snapshot
        val effectiveIncoming = if (
            currentCfg.elderlyId == incoming.elderlyId &&
            currentCfg.interestsUpdatedAtMillis > incoming.interestsUpdatedAtMillis
        ) {
            incoming.withInterestsPreferences(currentCfg.toInterestsPreferences())
        } else {
            incoming
        }

        val isFromFamily = effectiveIncoming.updatedByRole == UserRole.FAMILY &&
            effectiveIncoming.updatedAtMillis > lastAppliedRemoteUpdateMillis
        val notifyElder = isFromFamily && currentState.selectedRole != UserRole.FAMILY

        if (effectiveIncoming.updatedAtMillis > lastAppliedRemoteUpdateMillis) {
            lastAppliedRemoteUpdateMillis = effectiveIncoming.updatedAtMillis
        }

        val formattedLocationTime = if (effectiveIncoming.lastLocationUpdatedAtMillis > 0L) {
            java.text.SimpleDateFormat("dd MMM, h:mm a", java.util.Locale.getDefault())
                .format(java.util.Date(effectiveIncoming.lastLocationUpdatedAtMillis))
        } else {
            currentState.elderlyProfile.locationUpdatedAt
        }

        val hasNewerLocationFix = effectiveIncoming.lastLatitude != null &&
            effectiveIncoming.lastLongitude != null &&
            effectiveIncoming.lastLocationUpdatedAtMillis > currentState.remoteConfig.lastLocationUpdatedAtMillis
        val checkedInToday = effectiveIncoming.lastCheckInDate == todayIsoDate() &&
            !effectiveIncoming.lastCheckInTime.isNullOrBlank()

        val shouldPromptOnboarding = currentState.selectedRole == UserRole.FAMILY &&
            effectiveIncoming.elderlyId.isNotBlank() &&
            effectiveIncoming.elderlyId != "default-appa-profile" &&
            !effectiveIncoming.interestsSetupCompleted &&
            !currentState.dismissedInterestsOnboardingInSession

        _uiState.update { state ->
            val updatedLinked = state.linkedElderlyProfiles.map {
                if (it.elderlyId == effectiveIncoming.elderlyId) effectiveIncoming else it
            }
            state.copy(
                remoteConfig = effectiveIncoming,
                linkedElderlyProfiles = updatedLinked,
                seniorName = effectiveIncoming.elderlyName,
                remoteSettings = effectiveIncoming.toLegacyRemoteSetup(),
                hasCheckedInToday = checkedInToday,
                lastCheckInTime = if (checkedInToday) effectiveIncoming.lastCheckInTime else null,
                dailyPulseHistory = rebuildDailyPulseFrom(
                    config = effectiveIncoming,
                    profileAlerts = remoteProfileAlertsList,
                    fallbackHistory = state.dailyPulseHistory
                ),
                elderlyProfile = state.elderlyProfile.copy(
                    fullName = effectiveIncoming.elderlyName,
                    honorificName = effectiveIncoming.honorificName,
                    city = effectiveIncoming.lastLocationAddress ?: state.elderlyProfile.city,
                    locationAddress = effectiveIncoming.lastLocationAddress ?: state.elderlyProfile.locationAddress,
                    locationUpdatedAt = formattedLocationTime
                ),
                isLocationRefreshing = if (hasNewerLocationFix) false else state.isLocationRefreshing,
                showFamilyUpdatedBanner = state.showFamilyUpdatedBanner || notifyElder,
                showInterestsOnboarding = if (effectiveIncoming.interestsSetupCompleted) {
                    false
                } else {
                    state.showInterestsOnboarding || shouldPromptOnboarding
                }
            )
        }
        if (currentState.selectedRole == UserRole.FAMILY &&
            checkedInToday &&
            effectiveIncoming.lastCheckInAtMillis > lastNotifiedCheckInMillis &&
            (System.currentTimeMillis() - effectiveIncoming.lastCheckInAtMillis) < 180_000L
        ) {
            lastNotifiedCheckInMillis = effectiveIncoming.lastCheckInAtMillis
            appContext?.let { ctx ->
                SaathiNotificationManager.showNotification(
                    context = ctx,
                    channelId = SaathiNotificationChannels.REMOTE_SETTINGS,
                    title = "${effectiveIncoming.honorificName} checked in",
                    body = "Daily Check-in completed at ${effectiveIncoming.lastCheckInTime}."
                )
            }
        }
        scope.launch {
            prefsGateway?.saveConfig(effectiveIncoming)
        }

        val isSeniorDevice = currentState.selectedRole == UserRole.SENIOR ||
            currentState.currentUser?.role == BackendUserRole.ELDERLY
        if (isSeniorDevice &&
            effectiveIncoming.locationPingRequestedAtMillis > lastHandledLocationPingMillis &&
            effectiveIncoming.locationSharingEnabled
        ) {
            lastHandledLocationPingMillis = effectiveIncoming.locationPingRequestedAtMillis
            publishSeniorLocation(force = true)
        }
    }

    fun dismissFamilyUpdatedBanner() {
        _uiState.update { it.copy(showFamilyUpdatedBanner = false) }
    }

    // --- Daily Sparks: Interests & Preferences + Conflict-Safe Sync ---

    fun saveInterestsPreferences(
        edited: ElderlyInterestsPreferences,
        updatedBy: UserRole,
        baseSnapshotUpdatedAtMillis: Long = _uiState.value.remoteConfig.interestsUpdatedAtMillis,
        elderlyNameOverride: String? = null,
        honorificOverride: String? = null
    ) {
        val state = _uiState.value
        val currentCfg = state.remoteConfig
        val latestKnown = currentCfg.toInterestsPreferences()
        val (resolvedPrefs, mergedWithSenior) = ElderlyInterestsPreferences.resolveConflictSafeSave(
            latestKnown = latestKnown,
            edited = edited,
            baseSnapshotUpdatedAtMillis = baseSnapshotUpdatedAtMillis,
            editorRole = updatedBy
        )

        val cleanName = elderlyNameOverride?.trim()?.takeIf { it.isNotBlank() } ?: currentCfg.elderlyName
        val cleanHonorific = honorificOverride?.trim()?.takeIf { it.isNotBlank() } ?: currentCfg.honorificName

        val updatedConfig = currentCfg.copy(
            elderlyName = cleanName,
            honorificName = cleanHonorific,
            updatedByRole = updatedBy,
            updatedAtMillis = resolvedPrefs.interestsUpdatedAtMillis
        ).withInterestsPreferences(resolvedPrefs)

        _uiState.update { cur ->
            cur.copy(
                remoteConfig = updatedConfig,
                seniorName = cleanName,
                linkedElderlyProfiles = cur.linkedElderlyProfiles.map {
                    if (it.elderlyId == updatedConfig.elderlyId) updatedConfig else it
                },
                elderlyProfile = cur.elderlyProfile.copy(
                    fullName = cleanName,
                    honorificName = cleanHonorific
                ),
                showInterestsOnboarding = false,
                dismissedInterestsOnboardingInSession = true,
                statusBannerMessage = if (mergedWithSenior) {
                    "Saved and merged with ${cleanHonorific}'s latest updates."
                } else {
                    "Preferences saved."
                }
            )
        }

        scope.launch {
            prefsGateway?.saveConfig(updatedConfig)
            val savedRemote = elderlyGateway?.updateInterestsPreferences(
                elderlyUid = updatedConfig.elderlyId,
                preferences = resolvedPrefs,
                updatedBy = updatedBy
            ) ?: false
            if (!savedRemote) {
                remoteSync?.pushElderlyConfig(updatedConfig, updatedBy)
            }
        }
    }

    fun skipInterestsOnboarding(updatedBy: UserRole = UserRole.FAMILY) {
        val currentPrefs = _uiState.value.remoteConfig.toInterestsPreferences()
        saveInterestsPreferences(
            edited = currentPrefs.copy(interestsSetupCompleted = true),
            updatedBy = updatedBy
        )
    }

    fun dismissInterestsOnboarding() {
        _uiState.update {
            it.copy(
                showInterestsOnboarding = false,
                dismissedInterestsOnboardingInSession = true
            )
        }
    }

    fun setFamilyAssignedMission(missionText: String?) {
        _uiState.update { it.copy(familyAssignedMission = missionText?.trim()?.takeIf { m -> m.isNotBlank() }) }
    }

    fun clearMissionFeedback() {
        _uiState.update { it.copy(missionActionError = null, missionConfirmationMessage = null) }
    }

    fun assignFamilyMission(
        rawTitle: String,
        rawDescription: String = "",
        scheduledDate: String = todayIsoDate(),
        scheduledTimeLabel: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val cleanTitle = rawTitle.trim()
        if (cleanTitle.isBlank()) {
            _uiState.update { it.copy(missionActionError = "Please enter a task title.") }
            return
        }
        val state = _uiState.value
        val gateway = missionsGateway ?: run {
            _uiState.update { it.copy(missionActionError = "Tasks service is unavailable.") }
            return
        }
        val elderlyUid = state.remoteConfig.elderlyId
        val createdByUid = state.currentUser?.uid ?: ""

        scope.launch {
            _uiState.update {
                it.copy(
                    isAssigningMission = true,
                    missionActionError = null,
                    missionConfirmationMessage = null
                )
            }
            val draft = FamilyMissionTask(
                id = "",
                elderlyUid = elderlyUid,
                title = cleanTitle.take(140),
                description = rawDescription.trim().take(300),
                source = "FAMILY",
                createdBy = createdByUid,
                status = FamilyTaskStatus.PENDING,
                createdAtMillis = System.currentTimeMillis(),
                scheduledDate = scheduledDate.ifBlank { todayIsoDate() },
                scheduledTimeLabel = scheduledTimeLabel.trim()
            )
            val result = gateway.assignMission(elderlyUid, draft)
            result.onSuccess { saved ->
                _uiState.update { cur ->
                    val merged = (listOf(saved) + cur.familyMissions.filterNot { it.id == saved.id })
                    cur.copy(
                        familyMissions = merged,
                        isAssigningMission = false,
                        missionActionError = null,
                        missionConfirmationMessage = "Task assigned!",
                        familyAssignedMission = saved.title
                    )
                }
                onSuccess()
            }.onFailure { err ->
                _uiState.update { cur ->
                    cur.copy(
                        isAssigningMission = false,
                        missionActionError = err.localizedMessage ?: "Could not assign task. Check permissions and connection."
                    )
                }
            }
        }
    }

    fun updateFamilyMissionStatus(missionId: String, newStatus: FamilyTaskStatus) {
        val state = _uiState.value
        val gateway = missionsGateway ?: return
        val elderlyUid = currentTargetElderlyUid()
        val previousList = state.familyMissions
        val nowMs = System.currentTimeMillis()

        val updatedList = previousList.map { task ->
            if (task.id == missionId) {
                task.copy(
                    status = newStatus,
                    completedAtMillis = if (newStatus == FamilyTaskStatus.COMPLETED) nowMs else null,
                    skippedAtMillis = if (newStatus == FamilyTaskStatus.SKIPPED) nowMs else null
                )
            } else {
                task
            }
        }
        _uiState.update { cur ->
            cur.copy(
                familyMissions = updatedList,
                missionActionError = null
            )
        }

        scope.launch {
            val result = gateway.updateMissionStatus(elderlyUid, missionId, newStatus)
            result.onFailure { err ->
                _uiState.update { cur ->
                    cur.copy(
                        familyMissions = previousList,
                        missionActionError = err.localizedMessage ?: "Could not update task status."
                    )
                }
            }
        }
    }

    fun generateOrRefreshDailySpark(skipCurrent: Boolean = false): DailySparkMission {
        val state = _uiState.value
        val updatedHistory = if (skipCurrent && state.activeDailySpark != null) {
            (listOf(state.activeDailySpark.id) + state.recentMissionHistory).distinct().take(20)
        } else {
            state.recentMissionHistory
        }
        val mission = DailySparksEngine.generateMission(
            prefs = state.remoteConfig.toInterestsPreferences(),
            language = state.remoteConfig.preferredLanguage,
            recentMissionHistory = updatedHistory,
            familyAssignedMission = if (skipCurrent) null else state.familyAssignedMission
        )
        val recordedHistory = (listOf(mission.id) + updatedHistory).distinct().take(20)
        _uiState.update {
            it.copy(
                activeDailySpark = mission,
                recentMissionHistory = recordedHistory
            )
        }
        return mission
    }

    fun saveDiscoveredPreferenceFromCompanion(
        rawValue: String,
        kind: String = "interest"
    ): Boolean {
        val clean = rawValue.trim()
        if (clean.isBlank()) return false
        val current = _uiState.value.remoteConfig.toInterestsPreferences()
        val edited = when (kind.lowercase()) {
            "dislike", "disliked" -> current.copy(dislikedActivities = (current.dislikedActivities + clean).distinct())
            "avoid" -> current.copy(activitiesToAvoid = (current.activitiesToAvoid + clean).distinct())
            "social" -> {
                val matched = SocialPreferenceOption.fromKey(clean)?.key ?: return false
                current.copy(socialPreferences = (current.socialPreferences + matched).distinct())
            }
            "time" -> current.copy(preferredActivityTime = clean.lowercase())
            else -> {
                val matchedCategory = InterestCategory.fromKey(clean)
                if (matchedCategory != null) {
                    current.copy(interests = (current.interests + matchedCategory.key).distinct())
                } else {
                    current.copy(favoriteActivities = (current.favoriteActivities + clean).distinct())
                }
            }
        }
        saveInterestsPreferences(
            edited = edited,
            updatedBy = UserRole.SENIOR
        )
        return true
    }

    // --- Remote Language, Accessibility & Home Customization ---

    fun updateLanguage(language: AppLanguage, updatedBy: UserRole) {
        mutateRemoteConfig(updatedBy) { it.copy(preferredLanguage = language) }
    }

    fun updateTextSize(textSize: ElderlyTextSize, updatedBy: UserRole) {
        mutateRemoteConfig(updatedBy) { it.copy(textSize = textSize) }
    }

    fun toggleSimplifiedMode(updatedBy: UserRole) {
        mutateRemoteConfig(updatedBy) { it.copy(simplifiedMode = !it.simplifiedMode) }
    }

    fun toggleVoiceAssistantEnabled(updatedBy: UserRole) {
        mutateRemoteConfig(updatedBy) { it.copy(voiceAssistantEnabled = !it.voiceAssistantEnabled) }
    }

    fun toggleHomeShortcut(shortcut: HomeShortcutOption, updatedBy: UserRole) {
        mutateRemoteConfig(updatedBy) { cfg ->
            val current = cfg.enabledHomeShortcuts
            val next = if (shortcut in current && current.size > 1) {
                current - shortcut
            } else {
                current + shortcut
            }
            cfg.copy(enabledHomeShortcuts = next)
        }
    }

    fun updateSosCountdownSeconds(seconds: Int, updatedBy: UserRole) {
        mutateRemoteConfig(updatedBy) { it.copy(sosCountdownSeconds = seconds.coerceIn(0, 15)) }
    }

    fun toggleLocationSharing(updatedBy: UserRole = UserRole.SENIOR) {
        mutateRemoteConfig(updatedBy) { it.copy(locationSharingEnabled = !it.locationSharingEnabled) }
    }

    fun toggleLargeText(updatedBy: UserRole = UserRole.SENIOR) {
        mutateRemoteConfig(updatedBy) { cfg ->
            val nextSize = if (cfg.textSize == ElderlyTextSize.EXTRA_LARGE) {
                ElderlyTextSize.NORMAL
            } else {
                ElderlyTextSize.EXTRA_LARGE
            }
            cfg.copy(textSize = nextSize)
        }
    }

    fun toggleAutoCheckLinks(updatedBy: UserRole = UserRole.SENIOR) {
        mutateRemoteConfig(updatedBy) { it.copy(scamLinkWarnings = !it.scamLinkWarnings) }
    }

    fun toggleDailyReminder(updatedBy: UserRole = UserRole.SENIOR) {
        mutateRemoteConfig(updatedBy) { it.copy(dailyCheckInReminder = !it.dailyCheckInReminder) }
    }

    private fun mutateRemoteConfig(
        updatedBy: UserRole,
        transform: (RemoteElderlyConfig) -> RemoteElderlyConfig
    ) {
        val now = System.currentTimeMillis()
        lastAppliedRemoteUpdateMillis = now
        val nextConfig = transform(_uiState.value.remoteConfig).copy(
            updatedByRole = updatedBy,
            updatedAtMillis = now
        )
        _uiState.update { state ->
            state.copy(
                remoteConfig = nextConfig,
                remoteSettings = nextConfig.toLegacyRemoteSetup()
            )
        }
        scope.launch {
            prefsGateway?.saveConfig(nextConfig)
            if (elderlyGateway != null) {
                elderlyGateway.updateSettings(nextConfig, updatedBy)
            } else {
                remoteSync?.pushElderlyConfig(nextConfig, updatedBy)
            }
        }
    }

    fun requestFamilyAssistance(confirmationMessage: String) {
        val nowMs = System.currentTimeMillis()
        val nowFormatted = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
        val state = _uiState.value
        val senderName = state.remoteConfig.honorificName
            .ifBlank { state.elderlyProfile.honorificName }
            .ifBlank { "Appa" }
        val targetUid = state.currentUser?.uid ?: state.remoteConfig.elderlyId
        val detail = "Tapped 'Ask Family for Help' at $nowFormatted"
        val alert = EmergencyAlert(
            id = "assist-$nowMs",
            title = "$senderName requested help",
            detail = detail,
            timestamp = "Today, $nowFormatted",
            isResolved = false,
            isCritical = true,
            type = "assistance",
            timestampMillis = nowMs
        )
        remoteProfileAlertsList = listOf(alert) + remoteProfileAlertsList
        _uiState.update {
            it.copy(
                emergencyAlerts = listOf(alert) + it.emergencyAlerts.filterNot { existing -> existing.id == alert.id },
                lastAssistanceRequestedTime = nowFormatted,
                statusBannerMessage = confirmationMessage
            )
        }
        scope.launch {
            if (elderlyGateway != null) {
                elderlyGateway.publishAssistanceRequest(
                    elderlyUid = targetUid,
                    senderName = senderName,
                    message = detail,
                    timestampMillis = nowMs
                )
            } else {
                remoteSync?.pushAssistanceRequest(
                    elderlyId = targetUid,
                    senderName = senderName,
                    message = detail
                )
            }
        }
    }

    // --- Close Contacts CRUD (Synchronized locally & to Firestore) ---

    fun saveCloseContact(
        editingId: String?,
        name: String,
        phone: String,
        relationship: ContactRelationship,
        photoUri: String?,
        nameEmptyErr: String = "Please enter the contact's full name.",
        nameShortErr: String = "Name must be at least 2 characters.",
        phoneEmptyErr: String = "Please enter a phone number.",
        phoneInvalidErr: String = "Please enter a valid 10-digit phone number.",
        duplicateErr: String = "This phone number is already in your Close Contacts."
    ): ContactSaveResult {
        val rawNameErr = ContactValidator.validateName(name)
        val nameError = when {
            rawNameErr == null -> null
            name.trim().isEmpty() -> nameEmptyErr
            else -> nameShortErr
        }

        val rawPhoneErr = ContactValidator.validatePhone(phone)
        var phoneError = when {
            rawPhoneErr == null -> null
            phone.isBlank() -> phoneEmptyErr
            else -> phoneInvalidErr
        }

        val currentContacts = _uiState.value.closeContacts
        if (phoneError == null && ContactValidator.isDuplicatePhone(phone, currentContacts, editingId)) {
            phoneError = duplicateErr
        }

        if (nameError != null || phoneError != null) {
            return ContactSaveResult.ValidationError(nameError = nameError, phoneError = phoneError)
        }

        val contactId = editingId ?: UUID.randomUUID().toString()
        val persistedPhotoUri = photoCopier?.invoke(photoUri, contactId) ?: photoUri

        val existing = currentContacts.firstOrNull { it.id == contactId }
        if (existing != null && existing.photoUri != null && existing.photoUri != persistedPhotoUri) {
            photoDeleter?.invoke(existing.photoUri)
        }

        val newOrUpdated = CloseContact(
            id = contactId,
            name = name.trim(),
            phone = phone.trim(),
            relationship = relationship,
            photoUri = persistedPhotoUri
        )

        val updatedList = if (editingId == null) {
            currentContacts + newOrUpdated
        } else {
            currentContacts.map { if (it.id == editingId) newOrUpdated else it }
        }

        _uiState.update {
            it.copy(
                closeContacts = updatedList,
                statusBannerMessage = if (editingId == null) {
                    "${newOrUpdated.name} added to Close Contacts."
                } else {
                    "${newOrUpdated.name} updated."
                }
            )
        }

        val elderlyId = _uiState.value.remoteConfig.elderlyId
        scope.launch {
            contactsStore.saveContacts(updatedList)
            if (elderlyGateway != null) {
                elderlyGateway.syncCloseContacts(elderlyId, updatedList)
            } else {
                remoteSync?.pushContacts(elderlyId, updatedList)
            }
        }
        return ContactSaveResult.Success
    }

    fun deleteCloseContact(contactId: String) {
        val current = _uiState.value.closeContacts
        val target = current.firstOrNull { it.id == contactId } ?: return
        photoDeleter?.invoke(target.photoUri)
        val updated = current.filterNot { it.id == contactId }

        _uiState.update {
            it.copy(
                closeContacts = updated,
                statusBannerMessage = "${target.name} removed from Close Contacts."
            )
        }

        val elderlyId = _uiState.value.remoteConfig.elderlyId
        scope.launch {
            contactsStore.saveContacts(updated)
            if (elderlyGateway != null) {
                elderlyGateway.syncCloseContacts(elderlyId, updated)
            } else {
                remoteSync?.pushContacts(elderlyId, updated)
            }
        }
    }

    // --- SOS Emergency System ---

    fun toggleShakeToSos() {
        val next = !_uiState.value.shakeToSosEnabled
        _uiState.update { it.copy(shakeToSosEnabled = next) }
        scope.launch {
            prefsGateway?.saveShakeToSosEnabled(next)
        }
    }

    fun startSosCountdown() {
        val currentState = _uiState.value
        if (currentState.sosPhase == SosPhase.COUNTDOWN || currentState.isSosDispatching) {
            return
        }
        if (currentState.sosPhase == SosPhase.ACTIVE && !currentState.sosHasNoContactsError) {
            _uiState.update { it.copy(navigateToSosStatusTick = it.navigateToSosStatusTick + 1) }
            return
        }

        val totalSeconds = currentState.remoteConfig.sosCountdownSeconds.coerceAtLeast(0)
        if (totalSeconds == 0) {
            activateSosEmergency()
            return
        }

        countdownJob?.cancel()
        _uiState.update {
            it.copy(
                sosPhase = SosPhase.COUNTDOWN,
                sosCountdownSeconds = totalSeconds,
                sosHasNoContactsError = false
            )
        }

        countdownJob = scope.launch {
            for (remaining in totalSeconds downTo 1) {
                _uiState.update { it.copy(sosCountdownSeconds = remaining) }
                delay(1_000L)
            }
            activateSosEmergency()
        }
    }

    fun cancelSosCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        _uiState.update {
            it.copy(
                sosPhase = SosPhase.IDLE,
                sosCountdownSeconds = it.remoteConfig.sosCountdownSeconds
            )
        }
    }

    fun activateSosEmergency() {
        val currentState = _uiState.value
        if (currentState.isSosDispatching) return
        countdownJob?.cancel()
        countdownJob = null

        val recipients = currentState.closeContacts
        val nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
        val fullDateTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a"))

        if (recipients.isEmpty()) {
            _uiState.update {
                it.copy(
                    sosPhase = SosPhase.ACTIVE,
                    isSosActive = true,
                    isSosDispatching = false,
                    sosHasNoContactsError = true,
                    sosActivatedAt = nowTime,
                    sosRecipientStatuses = emptyList(),
                    navigateToSosStatusTick = it.navigateToSosStatusTick + 1
                )
            }
            return
        }

        val initialAttemptId = UUID.randomUUID().toString()
        val pendingStatuses = recipients.map { contact ->
            SosRecipientStatus(
                contactId = contact.id,
                contactName = contact.name,
                phone = contact.phone,
                relationship = contact.relationship.label,
                status = SmsDeliveryStatus.PENDING,
                statusDetail = "Getting GPS location before sending SMS...",
                attemptId = "$initialAttemptId-${contact.id}"
            )
        }

        val alertDocId = "sos-${System.currentTimeMillis()}"
        activeEmergencyAlertId = alertDocId
        val sosAlert = EmergencyAlert(
            id = alertDocId,
            title = "SOS Emergency Alert Triggered",
            detail = "${currentState.elderlyProfile.honorificName} triggered SOS to ${recipients.size} close contact(s).",
            timestamp = "Today, $nowTime",
            isResolved = false,
            isCritical = true
        )

        _uiState.update { state ->
            val withoutOldActiveSos = state.emergencyAlerts.filterNot { it.isCritical && !it.isResolved }
            state.copy(
                sosPhase = SosPhase.ACTIVE,
                isSosActive = true,
                isSosDispatching = true,
                sosHasNoContactsError = false,
                sosActivatedAt = nowTime,
                sosLocationState = SosLocationState(
                    status = SosLocationStatus.FETCHING,
                    statusMessage = "Retrieving your current GPS location..."
                ),
                sosRecipientStatuses = pendingStatuses,
                navigateToSosStatusTick = state.navigateToSosStatusTick + 1,
                emergencyAlerts = listOf(sosAlert) + withoutOldActiveSos
            )
        }

        val alertOwnerUid = currentState.currentUser?.uid ?: currentState.remoteConfig.elderlyId
        scope.launch {
            emergencyGateway?.recordEmergencyAlert(
                alertId = alertDocId,
                elderlyUid = alertOwnerUid,
                locationState = _uiState.value.sosLocationState,
                recipientStatuses = pendingStatuses
            )
        }

        sosDispatchJob?.cancel()
        sosDispatchJob = scope.launch {
            val locationResult = locationProvider?.fetchCurrentLocation()
                ?: SosLocationState(
                    status = SosLocationStatus.UNAVAILABLE,
                    statusMessage = "Location service unavailable — SOS sent without location."
                )

            val activeLanguage = _uiState.value.remoteConfig.preferredLanguage
            val message = buildEmergencySmsForDevice(
                userName = _uiState.value.seniorName,
                language = activeLanguage,
                locationState = locationResult,
                formattedDateTime = fullDateTime
            )

            _uiState.update { state ->
                val locTimeMs = System.currentTimeMillis()
                state.copy(
                    sosLocationState = locationResult,
                    lastSosMessage = message,
                    remoteConfig = if (locationResult.latitude != null && locationResult.longitude != null && locationResult.mapsUrl != null) {
                        state.remoteConfig.copy(
                            lastLatitude = locationResult.latitude,
                            lastLongitude = locationResult.longitude,
                            lastLocationUrl = locationResult.mapsUrl,
                            lastLocationAddress = locationResult.statusMessage,
                            lastLocationUpdatedAtMillis = locTimeMs
                        )
                    } else {
                        state.remoteConfig
                    },
                    elderlyProfile = if (locationResult.mapsUrl != null) {
                        state.elderlyProfile.copy(
                            locationAddress = locationResult.statusMessage,
                            locationUpdatedAt = "Today, $nowTime"
                        )
                    } else {
                        state.elderlyProfile
                    }
                )
            }

            if (locationResult.latitude != null && locationResult.longitude != null && locationResult.mapsUrl != null) {
                elderlyGateway?.publishLiveLocation(
                    elderlyUid = alertOwnerUid,
                    latitude = locationResult.latitude,
                    longitude = locationResult.longitude,
                    locationUrl = locationResult.mapsUrl,
                    address = locationResult.statusMessage
                )
            }

            val updatedStatuses = recipients.map { contact ->
                val attemptId = "$initialAttemptId-${contact.id}"
                smsSender?.sendAlertToContact(
                    contact = contact,
                    message = message,
                    attemptId = attemptId
                ) ?: SosRecipientStatus(
                    contactId = contact.id,
                    contactName = contact.name,
                    phone = contact.phone,
                    relationship = contact.relationship.label,
                    status = SmsDeliveryStatus.FAILED,
                    statusDetail = "SMS sender unavailable.",
                    attemptId = attemptId
                )
            }

            _uiState.update { state ->
                state.copy(
                    isSosDispatching = false,
                    sosRecipientStatuses = updatedStatuses
                )
            }

            val overallStatus = if (updatedStatuses.any { it.status != SmsDeliveryStatus.FAILED }) {
                "sending"
            } else {
                "failed"
            }
            emergencyGateway?.updateEmergencyAlertProgress(
                alertId = alertDocId,
                locationState = locationResult,
                status = overallStatus,
                recipientStatuses = updatedStatuses
            )
        }
    }

    fun retryFailedSms(contactId: String) {
        val state = _uiState.value
        val contact = state.closeContacts.firstOrNull { it.id == contactId } ?: return
        val fullDateTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a"))
        val message = state.lastSosMessage.ifEmpty {
            buildEmergencySmsForDevice(
                userName = state.seniorName,
                language = state.remoteConfig.preferredLanguage,
                locationState = state.sosLocationState,
                formattedDateTime = fullDateTime
            )
        }

        val newAttemptId = UUID.randomUUID().toString()
        val resultStatus = smsSender?.sendAlertToContact(
            contact = contact,
            message = message,
            attemptId = newAttemptId
        ) ?: SosRecipientStatus(
            contactId = contact.id,
            contactName = contact.name,
            phone = contact.phone,
            relationship = contact.relationship.label,
            status = SmsDeliveryStatus.FAILED,
            statusDetail = "SMS sender unavailable.",
            attemptId = newAttemptId
        )

        _uiState.update { current ->
            current.copy(
                sosRecipientStatuses = current.sosRecipientStatuses.map { item ->
                    if (item.contactId == contactId) resultStatus else item
                }
            )
        }
    }

    fun retryAllFailedSms() {
        val failedIds = _uiState.value.sosRecipientStatuses
            .filter { it.status == SmsDeliveryStatus.FAILED }
            .map { it.contactId }
        failedIds.forEach { retryFailedSms(it) }
    }

    fun refreshSosLocation() {
        if (locationProvider == null) return
        scope.launch {
            _uiState.update {
                it.copy(
                    sosLocationState = SosLocationState(
                        status = SosLocationStatus.FETCHING,
                        statusMessage = "Refreshing GPS location..."
                    )
                )
            }
            val refreshed = locationProvider.fetchCurrentLocation()
            val fullDateTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a"))
            _uiState.update { state ->
                state.copy(
                    sosLocationState = refreshed,
                    lastSosMessage = buildEmergencySmsForDevice(
                        userName = state.seniorName,
                        language = state.remoteConfig.preferredLanguage,
                        locationState = refreshed,
                        formattedDateTime = fullDateTime
                    )
                )
            }
        }
    }

    private fun buildEmergencySmsForDevice(
        userName: String,
        language: AppLanguage,
        locationState: SosLocationState,
        formattedDateTime: String
    ): String {
        val ctx = appContext
        return if (ctx != null) {
            SosSmsSender.buildLocalizedEmergencySmsMessage(
                context = ctx,
                language = language,
                userName = userName,
                locationState = locationState,
                formattedDateTime = formattedDateTime
            )
        } else {
            SosSmsSender.buildEmergencySmsMessage(
                userName = userName,
                locationState = locationState,
                formattedDateTime = formattedDateTime
            )
        }
    }

    override fun onRecipientStatusUpdated(
        contactId: String,
        attemptId: String,
        status: SmsDeliveryStatus,
        detail: String,
        partSentDelta: Int,
        partDeliveredDelta: Int
    ) {
        _uiState.update { state ->
            val updated = state.sosRecipientStatuses.map { item ->
                if (item.contactId != contactId || item.attemptId != attemptId) {
                    item
                } else {
                    when (status) {
                        SmsDeliveryStatus.FAILED -> item.copy(
                            status = SmsDeliveryStatus.FAILED,
                            statusDetail = detail
                        )

                        SmsDeliveryStatus.SENT -> {
                            if (item.status == SmsDeliveryStatus.FAILED || item.status == SmsDeliveryStatus.DELIVERED) {
                                item
                            } else {
                                val newSent = item.sentPartsSuccess + partSentDelta
                                val allSent = newSent >= item.totalParts
                                item.copy(
                                    sentPartsSuccess = newSent,
                                    status = if (allSent) SmsDeliveryStatus.SENT else item.status,
                                    statusDetail = if (allSent) {
                                        detail
                                    } else {
                                        "Sending message parts ($newSent/${item.totalParts})..."
                                    }
                                )
                            }
                        }

                        SmsDeliveryStatus.DELIVERED -> {
                            if (item.status == SmsDeliveryStatus.FAILED) {
                                item
                            } else {
                                val newDelivered = item.deliveredPartsSuccess + partDeliveredDelta
                                val allDelivered = newDelivered >= item.totalParts
                                item.copy(
                                    deliveredPartsSuccess = newDelivered,
                                    status = if (allDelivered) SmsDeliveryStatus.DELIVERED else item.status,
                                    statusDetail = if (allDelivered) {
                                        detail
                                    } else {
                                        "Delivered $newDelivered/${item.totalParts} message parts..."
                                    }
                                )
                            }
                        }

                        else -> item.copy(status = status, statusDetail = detail)
                    }
                }
            }
            state.copy(sosRecipientStatuses = updated)
        }

        val alertId = activeEmergencyAlertId
        val eGateway = emergencyGateway
        if (alertId != null && eGateway != null) {
            val latest = _uiState.value
            val overallStatus = when {
                latest.sosRecipientStatuses.any {
                    it.status == SmsDeliveryStatus.SENT || it.status == SmsDeliveryStatus.DELIVERED
                } -> "sent"
                latest.sosRecipientStatuses.all { it.status == SmsDeliveryStatus.FAILED } -> "failed"
                else -> "sending"
            }
            scope.launch {
                eGateway.updateEmergencyAlertProgress(
                    alertId = alertId,
                    locationState = latest.sosLocationState,
                    status = overallStatus,
                    recipientStatuses = latest.sosRecipientStatuses
                )
            }
        }
    }

    fun markSosSafeAndFinish() {
        countdownJob?.cancel()
        sosDispatchJob?.cancel()
        val resolvedId = activeEmergencyAlertId
        activeEmergencyAlertId = null
        val uid = _uiState.value.currentUser?.uid ?: _uiState.value.remoteConfig.elderlyId
        if (resolvedId != null && emergencyGateway != null) {
            scope.launch { emergencyGateway.resolveEmergencyAlert(resolvedId, uid) }
        }
        _uiState.update { state ->
            val resolvedAlerts = state.emergencyAlerts.map { alert ->
                if (alert.isCritical && !alert.isResolved) {
                    alert.copy(
                        title = "SOS Alert ended",
                        detail = "${state.elderlyProfile.honorificName} returned safely to home screen.",
                        isResolved = true,
                        isCritical = false
                    )
                } else {
                    alert
                }
            }
            state.copy(
                sosPhase = SosPhase.IDLE,
                isSosActive = false,
                isSosDispatching = false,
                sosHasNoContactsError = false,
                sosCountdownSeconds = state.remoteConfig.sosCountdownSeconds,
                sosActivatedAt = null,
                emergencyAlerts = resolvedAlerts
            )
        }
    }

    // --- Daily Check-in & Digital Guard ---

    fun completeDailyCheckIn(bannerMessage: String? = null) {
        val nowMs = System.currentTimeMillis()
        val dateIso = todayIsoDate()
        val nowFormatted = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
        val cur = _uiState.value
        val honorific = cur.remoteConfig.honorificName
            .ifBlank { cur.elderlyProfile.honorificName }
            .ifBlank { "Appa" }
        val targetUid = cur.currentUser?.uid ?: cur.remoteConfig.elderlyId
        val nextConfig = cur.remoteConfig.copy(
            lastCheckInDate = dateIso,
            lastCheckInTime = nowFormatted,
            lastCheckInAtMillis = nowMs
        )
        val checkInAlert = EmergencyAlert(
            id = "checkin-$nowMs",
            title = "$honorific completed Daily Check-in",
            detail = "$honorific tapped Daily Check-in at $nowFormatted.",
            timestamp = "Today, $nowFormatted",
            isResolved = true,
            isCritical = false,
            type = "checkin",
            timestampMillis = nowMs
        )
        remoteProfileAlertsList = listOf(checkInAlert) + remoteProfileAlertsList
        _uiState.update { state ->
            val updatedPulse = rebuildDailyPulseFrom(
                config = nextConfig,
                profileAlerts = remoteProfileAlertsList,
                fallbackHistory = state.dailyPulseHistory
            )
            val updatedAlerts = listOf(checkInAlert) + state.emergencyAlerts.filterNot {
                it.id == "a2" || it.id == checkInAlert.id
            }
            state.copy(
                remoteConfig = nextConfig,
                hasCheckedInToday = true,
                lastCheckInTime = nowFormatted,
                dailyPulseHistory = updatedPulse,
                emergencyAlerts = updatedAlerts,
                statusBannerMessage = bannerMessage ?: "Check-in sent! Family knows you are doing well."
            )
        }
        scope.launch {
            prefsGateway?.saveConfig(nextConfig)
            elderlyGateway?.publishDailyCheckIn(
                elderlyUid = targetUid,
                dateIso = dateIso,
                timeLabel = nowFormatted,
                timestampMillis = nowMs,
                honorificName = honorific
            )
        }
        refreshCompanionIntelligenceOnActivity()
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

    fun resolveAlert(alertId: String) {
        remoteSosAlertsList = remoteSosAlertsList.map { alert ->
            if (alert.id == alertId) alert.copy(isResolved = true, isCritical = false) else alert
        }
        remoteProfileAlertsList = remoteProfileAlertsList.map { alert ->
            if (alert.id == alertId) alert.copy(isResolved = true, isCritical = false) else alert
        }
        _uiState.update { state ->
            state.copy(
                emergencyAlerts = state.emergencyAlerts.map { alert ->
                    if (alert.id == alertId) alert.copy(isResolved = true, isCritical = false) else alert
                }
            )
        }
        val resolverUid = _uiState.value.currentUser?.uid ?: _uiState.value.remoteConfig.elderlyId
        val elderlyUid = _uiState.value.remoteConfig.elderlyId
        scope.launch {
            if (alertId.startsWith("assist-") || remoteProfileAlertsList.any { it.id == alertId }) {
                elderlyGateway?.resolveProfileAlert(elderlyUid, alertId)
            } else {
                emergencyGateway?.resolveEmergencyAlert(alertId, resolverUid)
            }
        }
    }

    fun showStatusBanner(message: String) {
        _uiState.update { it.copy(statusBannerMessage = message) }
    }

    fun dismissStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    // --- Medications, Wellbeing & Reminders (Reused by WellbeingScreen & Saathi Companion AI) ---

    private fun currentTargetElderlyUid(): String {
        val state = _uiState.value
        val role = state.selectedRole
        return if (role == UserRole.FAMILY || state.currentUser?.role == BackendUserRole.FAMILY) {
            state.remoteConfig.elderlyId
        } else {
            state.currentUser?.uid ?: state.remoteConfig.elderlyId
        }
    }

    private fun reminderSignature(reminder: SaathiReminder): String {
        val datePart = if (reminder.recurrence == ReminderRecurrence.DAILY) "" else reminder.dateIso
        return listOf(
            reminder.category.lowercase(),
            (reminder.medicationName ?: reminder.title).trim().lowercase(),
            reminder.hour24.toString(),
            reminder.minute.toString(),
            reminder.recurrence.name,
            datePart
        ).joinToString("|")
    }

    private fun persistWellbeingLocally() {
        val snapshot = _uiState.value.wellbeing
        scope.launch {
            wellbeingLocalStore?.saveState(snapshot)
        }
    }

    fun addMedication(
        name: String,
        dosage: String = "1 tablet",
        timeSlotLabel: String = "8:00 AM",
        instructions: String = "After food",
        source: RecordSource = RecordSource.MANUAL
    ): MedicationScheduleItem? {
        val cleanName = name.trim()
        if (cleanName.length < 2) return null
        val item = MedicationScheduleItem(
            id = "med-${System.nanoTime()}",
            name = cleanName,
            dosage = dosage.trim().ifBlank { "1 tablet" },
            timeSlotLabel = timeSlotLabel.trim().ifBlank { "8:00 AM" },
            instructions = instructions.trim().ifBlank { "As prescribed" },
            source = source,
            pendingSync = true
        )
        _uiState.update { state ->
            state.copy(
                wellbeing = state.wellbeing.copy(medications = state.wellbeing.medications + item)
            )
        }
        persistWellbeingLocally()
        val uid = currentTargetElderlyUid()
        scope.launch {
            val ok = wellbeingGateway?.upsertMedication(uid, item) == true
            if (ok) {
                _uiState.update { state ->
                    state.copy(
                        wellbeing = state.wellbeing.copy(
                            medications = state.wellbeing.medications.map {
                                if (it.id == item.id) it.copy(pendingSync = false) else it
                            }
                        )
                    )
                }
                wellbeingLocalStore?.saveState(_uiState.value.wellbeing)
            }
        }
        refreshCompanionIntelligenceOnActivity()
        return item
    }

    fun markMedicationTaken(
        medIdOrName: String,
        source: RecordSource = RecordSource.MANUAL
    ): MedicationScheduleItem? = updateMedicationStatus(medIdOrName, MedicationDoseStatus.TAKEN, source)

    fun skipMedicationDose(
        medIdOrName: String,
        source: RecordSource = RecordSource.MANUAL
    ): MedicationScheduleItem? = updateMedicationStatus(medIdOrName, MedicationDoseStatus.SKIPPED, source)

    private fun updateMedicationStatus(
        medIdOrName: String,
        newStatus: MedicationDoseStatus,
        source: RecordSource
    ): MedicationScheduleItem? {
        val today = todayIsoDate()
        val nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
        val query = medIdOrName.trim()
        val currentMeds = _uiState.value.wellbeing.medications
        val match = currentMeds.firstOrNull { it.id == query }
            ?: currentMeds.firstOrNull { it.name.equals(query, ignoreCase = true) }
            ?: currentMeds.firstOrNull {
                it.name.contains(query, ignoreCase = true) || it.timeSlotLabel.contains(query, ignoreCase = true)
            }
            ?: return null

        val updated = match.copy(
            lastStatusDate = today,
            status = newStatus,
            takenAtLabel = nowTime,
            source = source,
            pendingSync = true
        )
        val remStatus = if (newStatus == MedicationDoseStatus.TAKEN) {
            ReminderStatus.COMPLETED
        } else {
            ReminderStatus.SKIPPED
        }
        _uiState.update { state ->
            val updatedReminders = state.wellbeing.reminders.map { rem ->
                val matchesMed = rem.medicationId == match.id ||
                    rem.medicationName?.equals(match.name, ignoreCase = true) == true
                if (matchesMed) {
                    rem.copy(
                        status = if (rem.recurrence == ReminderRecurrence.DAILY) ReminderStatus.UPCOMING else remStatus,
                        statusDateIso = today,
                        pendingSync = true
                    )
                } else {
                    rem
                }
            }
            state.copy(
                wellbeing = state.wellbeing.copy(
                    medications = state.wellbeing.medications.map { if (it.id == match.id) updated else it },
                    reminders = updatedReminders
                )
            )
        }
        persistWellbeingLocally()
        val uid = currentTargetElderlyUid()
        scope.launch {
            val savedMed = wellbeingGateway?.upsertMedication(uid, updated) == true
            val savedStatus = wellbeingGateway?.updateMedicationDoseStatus(
                elderlyUid = uid,
                medId = updated.id,
                dateIso = today,
                status = newStatus,
                timeLabel = nowTime,
                source = source
            ) == true
            if (savedMed || savedStatus) {
                _uiState.update { state ->
                    state.copy(
                        wellbeing = state.wellbeing.copy(
                            medications = state.wellbeing.medications.map {
                                if (it.id == updated.id) it.copy(pendingSync = false) else it
                            }
                        )
                    )
                }
                wellbeingLocalStore?.saveState(_uiState.value.wellbeing)
            }
            _uiState.value.wellbeing.reminders
                .filter { it.medicationId == match.id || it.medicationName?.equals(match.name, ignoreCase = true) == true }
                .forEach { rem -> wellbeingGateway?.upsertReminder(uid, rem) }
        }
        refreshCompanionIntelligenceOnActivity()
        return updated
    }

    fun addReminder(
        title: String,
        timeLabel: String,
        category: String = "routine",
        createdBy: String = "senior"
    ): SaathiReminder {
        val res = createStructuredReminder(
            title = title,
            timeLabel = timeLabel,
            hour24 = 20,
            minute = 0,
            dateIso = todayIsoDate(),
            scheduledTriggerMillis = System.currentTimeMillis() + 3_600_000L,
            category = category,
            source = RecordSource.MANUAL,
            createdBy = createdBy
        )
        return res.reminder ?: SaathiReminder(
            id = "rem-${System.currentTimeMillis()}",
            title = title,
            category = category,
            timeLabel = timeLabel,
            createdAtMillis = System.currentTimeMillis()
        )
    }

    fun createStructuredReminder(
        title: String,
        timeLabel: String,
        hour24: Int,
        minute: Int,
        dateIso: String,
        scheduledTriggerMillis: Long,
        timeZoneId: String = ZoneId.systemDefault().id,
        category: String = "medication",
        medicationId: String? = null,
        medicationName: String? = null,
        dosage: String? = null,
        recurrence: ReminderRecurrence = ReminderRecurrence.DAILY,
        instructions: String = "",
        source: RecordSource = RecordSource.MANUAL,
        createdBy: String = "senior"
    ): ReminderOperationResult {
        val cleanTitle = title.trim().ifBlank { "Reminder" }
        val uid = currentTargetElderlyUid()
        val nowMs = System.currentTimeMillis()
        val draft = SaathiReminder(
            id = "rem-$nowMs-${(cleanTitle.hashCode() and 0xFFF)}",
            elderlyUid = uid,
            medicationId = medicationId,
            medicationName = medicationName,
            dosage = dosage,
            title = cleanTitle,
            category = category,
            timeLabel = timeLabel,
            hour24 = hour24,
            minute = minute,
            dateIso = dateIso,
            scheduledTriggerMillis = scheduledTriggerMillis,
            timeZoneId = timeZoneId,
            recurrence = recurrence,
            instructions = instructions,
            source = source,
            status = ReminderStatus.UPCOMING,
            notificationScheduled = false,
            pendingSync = true,
            createdBy = createdBy,
            createdAtMillis = nowMs
        )

        val sig = reminderSignature(draft)
        val existingDuplicate = _uiState.value.wellbeing.reminders.firstOrNull { existing ->
            existing.isActive && reminderSignature(existing) == sig
        }
        if (existingDuplicate != null) {
            return ReminderOperationResult(
                success = false,
                isDuplicate = true,
                reminder = existingDuplicate,
                notificationScheduled = existingDuplicate.notificationScheduled,
                message = "A reminder for '${existingDuplicate.title}' at ${existingDuplicate.timeLabel} is already scheduled."
            )
        }

        val scheduleOutcome = if (reminderScheduler != null) {
            reminderScheduler.scheduleReminder(draft)
        } else {
            ReminderScheduleOutcome(
                scheduled = appContext == null,
                exact = false,
                triggerAtMillis = scheduledTriggerMillis,
                notificationsPermitted = true
            )
        }

        val savedReminder = draft.copy(
            notificationScheduled = scheduleOutcome.scheduled,
            scheduledTriggerMillis = if (scheduleOutcome.triggerAtMillis > 0L) scheduleOutcome.triggerAtMillis else scheduledTriggerMillis
        )

        _uiState.update { state ->
            state.copy(
                wellbeing = state.wellbeing.copy(
                    reminders = listOf(savedReminder) + state.wellbeing.reminders
                )
            )
        }
        persistWellbeingLocally()

        scope.launch {
            val cloudOk = wellbeingGateway?.upsertReminder(uid, savedReminder.copy(pendingSync = false)) == true
            if (cloudOk) {
                _uiState.update { state ->
                    state.copy(
                        wellbeing = state.wellbeing.copy(
                            reminders = state.wellbeing.reminders.map {
                                if (it.id == savedReminder.id) it.copy(pendingSync = false) else it
                            }
                        )
                    )
                }
                wellbeingLocalStore?.saveState(_uiState.value.wellbeing)
            }
        }

        val detailMsg = when {
            !scheduleOutcome.scheduled ->
                "Saved '${savedReminder.title}' for ${savedReminder.timeLabel}, but local notification could not be scheduled (${scheduleOutcome.errorReason ?: "alarm error"})."
            !scheduleOutcome.notificationsPermitted ->
                "Saved '${savedReminder.title}' for ${savedReminder.timeLabel}, but Android notification permission is disabled."
            else ->
                "Saved '${savedReminder.title}' for ${savedReminder.timeLabel} and scheduled notification."
        }

        return ReminderOperationResult(
            success = scheduleOutcome.scheduled,
            reminder = savedReminder,
            notificationScheduled = scheduleOutcome.scheduled,
            notificationsPermitted = scheduleOutcome.notificationsPermitted,
            syncedToCloud = isCloudAvailable(),
            message = detailMsg
        )
    }

    fun updateStructuredReminder(
        reminderIdOrTitle: String,
        newTitle: String? = null,
        newTimeLabel: String? = null,
        newHour24: Int? = null,
        newMinute: Int? = null,
        newDateIso: String? = null,
        newTriggerMillis: Long? = null,
        newRecurrence: ReminderRecurrence? = null,
        source: RecordSource = RecordSource.MANUAL
    ): ReminderOperationResult {
        val query = reminderIdOrTitle.trim()
        val match = _uiState.value.wellbeing.reminders.firstOrNull { it.id == query }
            ?: _uiState.value.wellbeing.reminders.firstOrNull { it.title.equals(query, ignoreCase = true) }
            ?: _uiState.value.wellbeing.reminders.firstOrNull {
                it.title.contains(query, ignoreCase = true) ||
                    (it.medicationName?.contains(query, ignoreCase = true) == true)
            }
            ?: return ReminderOperationResult(success = false, message = "No reminder matching '$query' was found.")

        reminderScheduler?.cancelReminder(match.id)
        val updatedDraft = match.copy(
            title = newTitle?.trim()?.takeIf { it.isNotBlank() } ?: match.title,
            timeLabel = newTimeLabel?.trim()?.takeIf { it.isNotBlank() } ?: match.timeLabel,
            hour24 = newHour24 ?: match.hour24,
            minute = newMinute ?: match.minute,
            dateIso = newDateIso ?: match.dateIso,
            scheduledTriggerMillis = newTriggerMillis ?: match.scheduledTriggerMillis,
            recurrence = newRecurrence ?: match.recurrence,
            source = source,
            pendingSync = true
        )
        val scheduleOutcome = reminderScheduler?.scheduleReminder(updatedDraft)
            ?: ReminderScheduleOutcome(scheduled = appContext == null, exact = false, triggerAtMillis = updatedDraft.scheduledTriggerMillis, notificationsPermitted = true)
        val updated = updatedDraft.copy(notificationScheduled = scheduleOutcome.scheduled)

        _uiState.update { state ->
            state.copy(
                wellbeing = state.wellbeing.copy(
                    reminders = state.wellbeing.reminders.map { if (it.id == match.id) updated else it }
                )
            )
        }
        persistWellbeingLocally()
        val uid = currentTargetElderlyUid()
        scope.launch {
            if (wellbeingGateway?.upsertReminder(uid, updated.copy(pendingSync = false)) == true) {
                _uiState.update { state ->
                    state.copy(
                        wellbeing = state.wellbeing.copy(
                            reminders = state.wellbeing.reminders.map {
                                if (it.id == updated.id) it.copy(pendingSync = false) else it
                            }
                        )
                    )
                }
                wellbeingLocalStore?.saveState(_uiState.value.wellbeing)
            }
        }
        return ReminderOperationResult(
            success = scheduleOutcome.scheduled,
            reminder = updated,
            notificationScheduled = scheduleOutcome.scheduled,
            notificationsPermitted = scheduleOutcome.notificationsPermitted,
            message = "Updated '${updated.title}' to ${updated.timeLabel}."
        )
    }

    fun updateOrCancelReminder(
        reminderIdOrTitle: String,
        cancel: Boolean,
        newTimeLabel: String? = null,
        newTitle: String? = null
    ): SaathiReminder? {
        val query = reminderIdOrTitle.trim()
        val match = _uiState.value.wellbeing.reminders.firstOrNull { it.id == query }
            ?: _uiState.value.wellbeing.reminders.firstOrNull { it.title.equals(query, ignoreCase = true) }
            ?: _uiState.value.wellbeing.reminders.firstOrNull {
                it.title.contains(query, ignoreCase = true) ||
                    (it.medicationName?.contains(query, ignoreCase = true) == true)
            }
            ?: return null

        val uid = currentTargetElderlyUid()
        return if (cancel) {
            reminderScheduler?.cancelReminder(match.id)
            _uiState.update { state ->
                state.copy(
                    wellbeing = state.wellbeing.copy(
                        reminders = state.wellbeing.reminders.filterNot { it.id == match.id }
                    )
                )
            }
            pendingDeletedReminderIds = pendingDeletedReminderIds + match.id
            scope.launch {
                wellbeingLocalStore?.savePendingDeletedReminderIds(pendingDeletedReminderIds)
                wellbeingLocalStore?.saveState(_uiState.value.wellbeing)
                if (wellbeingGateway?.deleteReminder(uid, match.id) == true) {
                    pendingDeletedReminderIds = pendingDeletedReminderIds - match.id
                    wellbeingLocalStore?.savePendingDeletedReminderIds(pendingDeletedReminderIds)
                }
            }
            match.copy(status = ReminderStatus.COMPLETED)
        } else {
            updateStructuredReminder(
                reminderIdOrTitle = match.id,
                newTitle = newTitle,
                newTimeLabel = newTimeLabel
            ).reminder
        }
    }

    fun recordMood(
        moodRaw: String,
        note: String = "",
        source: RecordSource = RecordSource.MANUAL
    ): WellbeingMoodEntry {
        val nowMs = System.currentTimeMillis()
        val option = MoodOption.fromRaw(moodRaw)
        val entry = WellbeingMoodEntry(
            id = "mood-$nowMs",
            mood = option.label,
            note = note.trim(),
            dateIso = todayIsoDate(),
            timeLabel = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a")),
            source = source,
            pendingSync = true,
            timestampMillis = nowMs
        )
        _uiState.update { state ->
            state.copy(
                wellbeing = state.wellbeing.copy(
                    moodHistory = listOf(entry) + state.wellbeing.moodHistory
                )
            )
        }
        persistWellbeingLocally()
        val uid = currentTargetElderlyUid()
        scope.launch {
            if (wellbeingGateway?.recordMood(uid, entry) == true) {
                _uiState.update { state ->
                    state.copy(
                        wellbeing = state.wellbeing.copy(
                            moodHistory = state.wellbeing.moodHistory.map {
                                if (it.id == entry.id) it.copy(pendingSync = false) else it
                            }
                        )
                    )
                }
                wellbeingLocalStore?.saveState(_uiState.value.wellbeing)
            }
        }
        refreshCompanionIntelligenceOnActivity()
        return entry
    }

    fun recordSleep(
        qualityRaw: String,
        hoursSlept: Double = 7.0,
        wakeUpTimeLabel: String? = null,
        note: String = "",
        source: RecordSource = RecordSource.MANUAL
    ): WellbeingSleepEntry {
        val nowMs = System.currentTimeMillis()
        val quality = SleepQuality.fromRaw(qualityRaw)
        val safeHours = hoursSlept.coerceIn(0.5, 24.0)
        val entry = WellbeingSleepEntry(
            id = "sleep-$nowMs",
            dateIso = todayIsoDate(),
            quality = quality.label,
            hoursSlept = safeHours,
            wakeUpTimeLabel = wakeUpTimeLabel?.trim()?.takeIf { it.isNotBlank() },
            note = note.trim(),
            source = source,
            pendingSync = true,
            timestampMillis = nowMs
        )
        _uiState.update { state ->
            state.copy(
                wellbeing = state.wellbeing.copy(
                    sleepHistory = listOf(entry) + state.wellbeing.sleepHistory
                )
            )
        }
        persistWellbeingLocally()
        val uid = currentTargetElderlyUid()
        scope.launch {
            if (wellbeingGateway?.recordSleep(uid, entry) == true) {
                _uiState.update { state ->
                    state.copy(
                        wellbeing = state.wellbeing.copy(
                            sleepHistory = state.wellbeing.sleepHistory.map {
                                if (it.id == entry.id) it.copy(pendingSync = false) else it
                            }
                        )
                    )
                }
                wellbeingLocalStore?.saveState(_uiState.value.wellbeing)
            }
        }
        refreshCompanionIntelligenceOnActivity()
        return entry
    }

    fun recordActivity(
        title: String,
        note: String = "",
        category: String = "daily_note",
        source: RecordSource = RecordSource.MANUAL
    ): WellbeingActivityEntry {
        val nowMs = System.currentTimeMillis()
        val entry = WellbeingActivityEntry(
            id = "act-$nowMs",
            title = title.trim().ifBlank { "Daily Activity" },
            note = note.trim(),
            category = category.trim().ifBlank { "daily_note" },
            dateIso = todayIsoDate(),
            timeLabel = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a")),
            source = source,
            pendingSync = true,
            timestampMillis = nowMs
        )
        _uiState.update { state ->
            state.copy(
                wellbeing = state.wellbeing.copy(
                    activityLogs = listOf(entry) + state.wellbeing.activityLogs
                )
            )
        }
        persistWellbeingLocally()
        val uid = currentTargetElderlyUid()
        scope.launch {
            if (wellbeingGateway?.recordActivity(uid, entry) == true) {
                _uiState.update { state ->
                    state.copy(
                        wellbeing = state.wellbeing.copy(
                            activityLogs = state.wellbeing.activityLogs.map {
                                if (it.id == entry.id) it.copy(pendingSync = false) else it
                            }
                        )
                    )
                }
                wellbeingLocalStore?.saveState(_uiState.value.wellbeing)
            }
        }
        refreshCompanionIntelligenceOnActivity()
        return entry
    }

    fun incrementWaterIntake(glassesDelta: Int = 1): Int =
        setOrIncrementWaterIntake(totalGlasses = null, deltaGlasses = glassesDelta)

    fun setOrIncrementWaterIntake(totalGlasses: Int? = null, deltaGlasses: Int = 1): Int {
        val today = todayIsoDate()
        var nextWater = 0
        var breathing = 0
        var breathingSessions = 0
        var meditation = 0
        var meditationSessions = 0
        _uiState.update { state ->
            val current = if (state.wellbeing.waterDateIso == today) state.wellbeing.waterGlassesToday else 0
            nextWater = (totalGlasses ?: (current + deltaGlasses)).coerceIn(0, 20)
            val sameDayExercise = state.wellbeing.exerciseDateIso == today
            breathing = if (sameDayExercise) state.wellbeing.breathingMinutesToday else 0
            breathingSessions = if (sameDayExercise) state.wellbeing.breathingSessionsToday else 0
            meditation = if (sameDayExercise) state.wellbeing.meditationMinutesToday else 0
            meditationSessions = if (sameDayExercise) state.wellbeing.meditationSessionsToday else 0
            state.copy(
                wellbeing = state.wellbeing.copy(
                    waterDateIso = today,
                    waterGlassesToday = nextWater
                )
            )
        }
        persistWellbeingLocally()
        val uid = currentTargetElderlyUid()
        scope.launch {
            wellbeingGateway?.updateDailySummary(
                elderlyUid = uid,
                dateIso = today,
                waterGlassesToday = nextWater,
                breathingMinutesToday = breathing,
                meditationMinutesToday = meditation,
                breathingSessionsToday = breathingSessions,
                meditationSessionsToday = meditationSessions
            )
        }
        refreshCompanionIntelligenceOnActivity()
        return nextWater
    }

    fun startWellbeingExercise(type: WellbeingExerciseType, targetMinutes: Int = 5) {
        _uiState.update { state ->
            state.copy(
                wellbeing = state.wellbeing.copy(
                    activeExercise = type,
                    activeExerciseTargetMinutes = targetMinutes.coerceIn(1, 60)
                )
            )
        }
    }

    fun dismissWellbeingExercise() {
        _uiState.update { state ->
            state.copy(wellbeing = state.wellbeing.copy(activeExercise = null))
        }
    }

    fun completeWellbeingExercise(type: WellbeingExerciseType, minutes: Int = 2) {
        val today = todayIsoDate()
        val safeMins = minutes.coerceIn(1, 60)
        var nextWater = 0
        var nextBreathing = 0
        var nextBreathingSessions = 0
        var nextMeditation = 0
        var nextMeditationSessions = 0
        _uiState.update { state ->
            nextWater = if (state.wellbeing.waterDateIso == today) state.wellbeing.waterGlassesToday else 0
            val sameDay = state.wellbeing.exerciseDateIso == today
            val curBreath = if (sameDay) state.wellbeing.breathingMinutesToday else 0
            val curBreathSessions = if (sameDay) state.wellbeing.breathingSessionsToday else 0
            val curMed = if (sameDay) state.wellbeing.meditationMinutesToday else 0
            val curMedSessions = if (sameDay) state.wellbeing.meditationSessionsToday else 0
            nextBreathing = if (type == WellbeingExerciseType.BREATHING) curBreath + safeMins else curBreath
            nextBreathingSessions = if (type == WellbeingExerciseType.BREATHING) curBreathSessions + 1 else curBreathSessions
            nextMeditation = if (type == WellbeingExerciseType.MEDITATION) curMed + safeMins else curMed
            nextMeditationSessions = if (type == WellbeingExerciseType.MEDITATION) curMedSessions + 1 else curMedSessions
            state.copy(
                wellbeing = state.wellbeing.copy(
                    exerciseDateIso = today,
                    breathingMinutesToday = nextBreathing,
                    breathingSessionsToday = nextBreathingSessions,
                    meditationMinutesToday = nextMeditation,
                    meditationSessionsToday = nextMeditationSessions,
                    activeExercise = null
                )
            )
        }
        persistWellbeingLocally()
        val uid = currentTargetElderlyUid()
        scope.launch {
            wellbeingGateway?.updateDailySummary(
                elderlyUid = uid,
                dateIso = today,
                waterGlassesToday = nextWater,
                breathingMinutesToday = nextBreathing,
                meditationMinutesToday = nextMeditation,
                breathingSessionsToday = nextBreathingSessions,
                meditationSessionsToday = nextMeditationSessions
            )
        }
        refreshCompanionIntelligenceOnActivity()
    }

    // --- Companion Persistent Memory, Routine Intelligence, Privacy & Family Reports ---

    fun saveCompanionMemory(
        category: MemoryCategory,
        topicKey: String,
        fact: String,
        isConfirmed: Boolean = true,
        isEmotional: Boolean = false,
        shareWithFamily: Boolean? = null,
        source: RecordSource = RecordSource.AI_COMPANION
    ): SaathiMemoryItem? {
        val cleanFact = fact.trim().take(240)
        if (cleanFact.isBlank()) return null

        val nowMs = System.currentTimeMillis()
        val state = _uiState.value
        val uid = currentTargetElderlyUid()
        val allowedByPrivacy = state.privacySharingSettings.allowsCategory(category, isEmotional)
        val effectiveShare = (shareWithFamily ?: allowedByPrivacy) && allowedByPrivacy
        val incoming = SaathiMemoryItem(
            id = "mem-${System.nanoTime()}",
            elderlyUid = uid,
            category = category,
            topicKey = CompanionIntelligenceEngine.normalizeTopicKey(
                rawTopic = topicKey.ifBlank { cleanFact },
                fallbackCategory = category
            ),
            fact = cleanFact,
            isConfirmed = isConfirmed,
            isEmotional = isEmotional,
            shareWithFamily = effectiveShare,
            source = source,
            createdAtMillis = nowMs,
            updatedAtMillis = nowMs,
            lastReferencedAtMillis = nowMs
        )
        val (savedItem, updatedList) = CompanionIntelligenceEngine.upsertMemorySmart(
            existing = state.companionMemories,
            incoming = incoming,
            privacySettings = state.privacySharingSettings
        )
        _uiState.update { it.copy(companionMemories = updatedList) }
        scope.launch {
            intelligenceLocalStore?.saveMemories(updatedList)
            if (isCloudAvailable()) {
                intelligenceGateway?.upsertMemory(uid, savedItem)
            }
        }
        refreshCompanionIntelligenceOnActivity(syncToCloud = state.selectedRole != UserRole.FAMILY)
        return savedItem
    }

    fun updateCompanionMemory(
        memoryId: String,
        updatedFact: String,
        shareWithFamily: Boolean? = null
    ) {
        val cleanFact = updatedFact.trim().take(240)
        if (cleanFact.isBlank()) return
        val nowMs = System.currentTimeMillis()
        val state = _uiState.value
        var modified: SaathiMemoryItem? = null
        val updated = state.companionMemories.map { item ->
            if (item.id == memoryId) {
                val allowed = state.privacySharingSettings.allowsCategory(item.category, item.isEmotional)
                val nextShare = ((shareWithFamily ?: item.shareWithFamily) && allowed)
                val next = item.copy(
                    fact = cleanFact,
                    isConfirmed = true,
                    shareWithFamily = nextShare,
                    updatedAtMillis = nowMs
                )
                modified = next
                next
            } else {
                item
            }
        }
        _uiState.update { it.copy(companionMemories = updated) }
        val target = modified ?: return
        val uid = currentTargetElderlyUid()
        scope.launch {
            intelligenceLocalStore?.saveMemories(updated)
            if (isCloudAvailable()) {
                intelligenceGateway?.upsertMemory(uid, target)
            }
        }
        refreshCompanionIntelligenceOnActivity(syncToCloud = state.selectedRole != UserRole.FAMILY)
    }

    fun deleteCompanionMemory(memoryId: String) {
        val state = _uiState.value
        val updated = state.companionMemories.filterNot { it.id == memoryId }
        if (updated.size == state.companionMemories.size) return
        _uiState.update { it.copy(companionMemories = updated) }
        val uid = currentTargetElderlyUid()
        scope.launch {
            intelligenceLocalStore?.saveMemories(updated)
            if (isCloudAvailable()) {
                intelligenceGateway?.deleteMemory(uid, memoryId)
            }
        }
        refreshCompanionIntelligenceOnActivity(syncToCloud = state.selectedRole != UserRole.FAMILY)
    }

    fun updatePrivacySharingSettings(nextSettings: PrivacySharingSettings) {
        val stamped = nextSettings.copy(updatedAtMillis = System.currentTimeMillis())
        val currentMemories = _uiState.value.companionMemories
        val changedMemories = mutableListOf<SaathiMemoryItem>()
        val syncedMemories = currentMemories.map { item ->
            val allowed = stamped.allowsCategory(item.category, item.isEmotional)
            if (!allowed && item.shareWithFamily) {
                val hidden = item.copy(shareWithFamily = false, updatedAtMillis = stamped.updatedAtMillis)
                changedMemories += hidden
                hidden
            } else {
                item
            }
        }
        _uiState.update {
            it.copy(
                privacySharingSettings = stamped,
                companionMemories = syncedMemories
            )
        }
        val uid = currentTargetElderlyUid()
        scope.launch {
            intelligenceLocalStore?.savePrivacySettings(stamped)
            if (changedMemories.isNotEmpty()) {
                intelligenceLocalStore?.saveMemories(syncedMemories)
            }
            if (isCloudAvailable()) {
                intelligenceGateway?.savePrivacySettings(uid, stamped)
                changedMemories.forEach { intelligenceGateway?.upsertMemory(uid, it) }
            }
        }
        refreshCompanionIntelligenceOnActivity(syncToCloud = _uiState.value.selectedRole != UserRole.FAMILY)
    }

    fun updateFamilyNotificationPrefs(prefs: FamilyNotificationPreferences) {
        val stamped = prefs.copy(updatedAtMillis = System.currentTimeMillis())
        _uiState.update { it.copy(familyNotificationPrefs = stamped) }
        val uid = currentTargetElderlyUid()
        scope.launch {
            intelligenceLocalStore?.saveNotificationPrefs(stamped)
            if (isCloudAvailable()) {
                intelligenceGateway?.saveNotificationPrefs(uid, stamped)
            }
        }
    }

    fun markFamilyNotificationRead(notificationId: String) {
        val updated = _uiState.value.familyNotifications.map {
            if (it.id == notificationId) it.copy(isRead = true) else it
        }
        _uiState.update { it.copy(familyNotifications = updated) }
        val uid = currentTargetElderlyUid()
        scope.launch {
            intelligenceLocalStore?.saveFamilyNotifications(updated)
            if (isCloudAvailable()) {
                intelligenceGateway?.markNotificationRead(uid, notificationId)
            }
        }
    }

    fun refreshCompanionIntelligenceOnActivity(syncToCloud: Boolean = _uiState.value.selectedRole != UserRole.FAMILY) {
        val today = todayIsoDate()
        val state = _uiState.value
        val existingToday = state.dailySnapshots.firstOrNull { it.dateIso == today }
        val todaySnapshot = CompanionIntelligenceEngine.buildDailySnapshot(
            dateIso = today,
            wellbeing = state.wellbeing,
            checkedInToday = state.hasCheckedInToday,
            checkInTime = state.lastCheckInTime,
            existingSnapshot = existingToday
        )
        val nextSnapshots = (listOf(todaySnapshot) + state.dailySnapshots.filterNot { it.dateIso == today })
            .sortedByDescending { it.dateIso }
            .take(30)

        val routine = CompanionIntelligenceEngine.analyzeRoutine(
            snapshots = nextSnapshots,
            wellbeing = state.wellbeing,
            todayIso = today
        )
        val existingCloudSharedMemories = if (state.selectedRole == UserRole.FAMILY && state.companionMemories.isEmpty()) {
            state.familyDailyReports.firstOrNull { it.dateIso == today }?.sharedMemories.orEmpty()
        } else {
            emptyList()
        }
        val rawDailyReport = CompanionIntelligenceEngine.buildDailyReport(
            dateIso = today,
            snapshot = todaySnapshot,
            wellbeing = state.wellbeing,
            familyMissions = state.familyMissions,
            memories = state.companionMemories,
            routine = routine,
            privacy = state.privacySharingSettings
        )
        val dailyReport = if (existingCloudSharedMemories.isNotEmpty() && rawDailyReport.sharedMemories.isEmpty()) {
            rawDailyReport.copy(
                sharedMemories = existingCloudSharedMemories,
                hasRecordedActivity = true
            )
        } else {
            rawDailyReport
        }
        val weeklyReport = CompanionIntelligenceEngine.buildWeeklyReport(
            endDateIso = today,
            snapshots = nextSnapshots,
            wellbeing = state.wellbeing,
            routine = routine,
            privacy = state.privacySharingSettings
        )
        val newNotifications = CompanionIntelligenceEngine.evaluateFamilyNotifications(
            dateIso = today,
            snapshots = nextSnapshots,
            wellbeing = state.wellbeing,
            prefs = state.familyNotificationPrefs,
            privacy = state.privacySharingSettings,
            existingIds = state.familyNotifications.map { it.id }.toSet()
        )
        val nextNotifications = (newNotifications + state.familyNotifications)
            .distinctBy { it.id }
            .sortedByDescending { it.timestampMillis }
            .take(40)
        val nextDailyReports = (listOf(dailyReport) + state.familyDailyReports.filterNot { it.dateIso == today })
            .sortedByDescending { it.dateIso }
            .take(14)
        val nextWeeklyReports = (listOf(weeklyReport) + state.familyWeeklyReports.filterNot { it.weekId == weeklyReport.weekId })
            .sortedByDescending { it.endDateIso }
            .take(8)

        _uiState.update {
            it.copy(
                dailySnapshots = nextSnapshots,
                routineInsightSummary = routine,
                familyDailyReports = nextDailyReports,
                familyWeeklyReports = nextWeeklyReports,
                familyNotifications = nextNotifications
            )
        }

        val uid = currentTargetElderlyUid()
        scope.launch {
            intelligenceLocalStore?.saveDailySnapshots(nextSnapshots)
            intelligenceLocalStore?.saveDailyReports(nextDailyReports)
            intelligenceLocalStore?.saveWeeklyReports(nextWeeklyReports)
            if (newNotifications.isNotEmpty()) {
                intelligenceLocalStore?.saveFamilyNotifications(nextNotifications)
            }
            if (syncToCloud && isCloudAvailable()) {
                intelligenceGateway?.upsertDailySnapshot(uid, todaySnapshot)
                intelligenceGateway?.upsertDailyReport(uid, dailyReport)
                intelligenceGateway?.upsertWeeklyReport(uid, weeklyReport)
                newNotifications.forEach { intelligenceGateway?.upsertFamilyNotification(uid, it) }
            }
        }
    }

    fun buildPromptMemoryContext(queryHint: String = ""): String {
        val state = _uiState.value
        val relevant = CompanionIntelligenceEngine.retrieveRelevantMemories(
            query = queryHint,
            memories = state.companionMemories,
            maxItems = 8
        )
        if (relevant.isEmpty()) return ""
        return relevant.joinToString("; ") { mem ->
            val tag = if (mem.isConfirmed) mem.category.displayLabel else "${mem.category.displayLabel} (inferred)"
            "[$tag] ${mem.fact}"
        }
    }

    fun buildPromptRoutineContext(): String {
        val routine = _uiState.value.routineInsightSummary
        if (routine.observedDaysCount == 0 && routine.usualMedicationTimings.isEmpty()) return ""
        return buildString {
            append("Observed days: ${routine.observedDaysCount}. ")
            routine.typicalWakeTime?.let { append("Typical wake time: $it. ") }
            if (routine.usualMedicationTimings.isNotEmpty()) {
                append("Medication rhythm: ${routine.usualMedicationTimings.joinToString(", ")}. ")
            }
            routine.averageWaterGlasses?.let {
                append("Recent avg hydration: ${"%.1f".format(it)} glasses/day. ")
            }
            if (routine.positiveHighlights.isNotEmpty()) {
                append("Highlights: ${routine.positiveHighlights.joinToString(" | ")}. ")
            }
            routine.moodPatternNote?.let { append("Mood pattern: $it.") }
        }.trim()
    }

    fun buildPromptWellbeingContext(): String {
        val today = todayIsoDate()
        val state = _uiState.value
        val wb = state.wellbeing
        val medsText = if (wb.medications.isEmpty()) {
            "No medications registered yet"
        } else {
            wb.medications.joinToString("; ") { m ->
                val st = m.statusOn(today)
                val takenAt = if (st == MedicationDoseStatus.TAKEN && !m.takenAtLabel.isNullOrBlank()) " (${m.takenAtLabel})" else ""
                "${m.name} ${m.dosage} @ ${m.timeSlotLabel}: ${st.displayLabel}$takenAt"
            }
        }
        val water = if (wb.waterDateIso == today) wb.waterGlassesToday else 0
        val breathMins = if (wb.exerciseDateIso == today) wb.breathingMinutesToday else 0
        val breathSess = if (wb.exerciseDateIso == today) wb.breathingSessionsToday else 0
        val medMins = if (wb.exerciseDateIso == today) wb.meditationMinutesToday else 0
        val medSess = if (wb.exerciseDateIso == today) wb.meditationSessionsToday else 0
        val latestMood = wb.moodHistory.firstOrNull { it.dateIso == today }?.let { "${it.mood} (${it.timeLabel})" }
            ?: "Not recorded today"
        return "Check-in=${if (state.hasCheckedInToday) "Done (${state.lastCheckInTime ?: ""})" else "Pending"}; " +
            "Meds=[$medsText]; Water=$water/${wb.waterGoalGlasses}; " +
            "Breathing=$breathSess sessions ($breathMins mins); Meditation=$medSess sessions ($medMins mins); Mood today=$latestMood."
    }

    fun clearHomeWallpaper(onComplete: (() -> Unit)? = null) {
        val previous = _uiState.value.homeWallpaperUri
        scope.launch {
            withContext(ioDispatcher) {
                wallpaperDeleter?.invoke(previous)
            }
            prefsGateway?.saveHomeWallpaperUri(null)
            _uiState.update { it.copy(homeWallpaperUri = null) }
            onComplete?.invoke()
        }
    }

    fun setHomeWallpaper(sourceUriString: String?, onComplete: (Boolean) -> Unit = {}) {
        if (sourceUriString.isNullOrBlank()) {
            onComplete(false)
            return
        }
        val previous = _uiState.value.homeWallpaperUri
        scope.launch {
            val savedUri = if (wallpaperCopier != null) {
                withContext(ioDispatcher) {
                    wallpaperCopier.invoke(sourceUriString)
                }
            } else {
                sourceUriString
            }
            if (savedUri.isNullOrBlank()) {
                onComplete(false)
                return@launch
            }
            prefsGateway?.saveHomeWallpaperUri(savedUri)
            if (previous != null && previous != savedUri) {
                withContext(ioDispatcher) {
                    wallpaperDeleter?.invoke(previous)
                }
            }
            _uiState.update { it.copy(homeWallpaperUri = savedUri) }
            onComplete(true)
        }
    }

    private fun RemoteElderlyConfig.toLegacyRemoteSetup(): RemoteSetupSettings =
        RemoteSetupSettings(
            largeTextEnabled = textSize != ElderlyTextSize.NORMAL,
            autoCheckSuspiciousLinks = scamLinkWarnings,
            dailyCheckInReminder = dailyCheckInReminder,
            locationSharingEnabled = locationSharingEnabled
        )

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appContext = context.applicationContext
                    val repo = DataStoreCloseContactsRepository(appContext)
                    val prefs = DataStoreSaathiPreferences(appContext)
                    val backendClient = FirebaseBackendClient(appContext)
                    val firebaseRepo = FirebaseRemoteSyncRepository(appContext)
                    val locationProvider = SosLocationProvider(appContext)
                    return SaathiViewModel(
                        contactsStore = repo,
                        prefsGateway = prefs,
                        remoteSync = firebaseRepo,
                        authGateway = FirebaseAuthRepository(backendClient),
                        pairingGateway = FirebasePairingRepository(backendClient),
                        familyGateway = FirebaseFamilyManagementRepository(backendClient),
                        elderlyGateway = FirebaseElderlyProfileRepository(backendClient),
                        emergencyGateway = FirebaseEmergencyRepository(backendClient),
                        wellbeingGateway = FirebaseWellbeingRepository(backendClient),
                        wellbeingLocalStore = DataStoreWellbeingStore(appContext),
                        reminderScheduler = AlarmManagerReminderScheduler(appContext),
                        locationProvider = locationProvider,
                        appContext = appContext,
                        photoCopier = repo::copyPhotoToAppStorage,
                        photoDeleter = repo::deleteStoredPhotoIfOwned,
                        missionsGateway = FirebaseFamilyMissionsRepository(backendClient),
                        wallpaperCopier = { uri -> WallpaperStorage.copyWallpaperToAppStorage(appContext, uri) },
                        wallpaperDeleter = { uri -> WallpaperStorage.deleteStoredWallpaper(appContext, uri) },
                        intelligenceGateway = FirebaseCompanionIntelligenceRepository(backendClient),
                        intelligenceLocalStore = DataStoreCompanionIntelligenceStore(appContext)
                    ) as T
                }
            }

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
                        nextStepAdvice = "Delete this message right away. Do not tap the link or share any OTP. Call a family member if you are unsure."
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
