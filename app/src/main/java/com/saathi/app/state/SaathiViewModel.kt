package com.saathi.app.state

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.saathi.app.data.CloseContactsStore
import com.saathi.app.data.ContactValidator
import com.saathi.app.data.DataStoreCloseContactsRepository
import com.saathi.app.data.DataStoreSaathiPreferences
import com.saathi.app.data.SaathiPreferencesGateway
import com.saathi.app.firebase.FirebaseRemoteSyncRepository
import com.saathi.app.firebase.RemoteSyncGateway
import com.saathi.app.launcher.InstalledAppInfo
import com.saathi.app.launcher.LauncherHelper
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.model.ContactRelationship
import com.saathi.app.model.DailyPulseEntry
import com.saathi.app.model.ElderlyProfile
import com.saathi.app.model.ElderlyTextSize
import com.saathi.app.model.EmergencyAlert
import com.saathi.app.model.HomeShortcutOption
import com.saathi.app.model.LinkSafetyResult
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.model.RemoteSetupSettings
import com.saathi.app.model.SaathiSampleData
import com.saathi.app.model.SafetyVerdict
import com.saathi.app.model.SeniorTab
import com.saathi.app.model.SmsDeliveryStatus
import com.saathi.app.model.SosLocationState
import com.saathi.app.model.SosLocationStatus
import com.saathi.app.model.SosPhase
import com.saathi.app.model.SosRecipientStatus
import com.saathi.app.model.UserRole
import com.saathi.app.sos.SmsStatusListener
import com.saathi.app.sos.SosLocationProvider
import com.saathi.app.sos.SosSmsSender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

sealed interface ContactSaveResult {
    data object Success : ContactSaveResult
    data class ValidationError(
        val nameError: String? = null,
        val phoneError: String? = null
    ) : ContactSaveResult
}

@Immutable
data class SaathiUiState(
    val selectedRole: UserRole? = null,
    val seniorName: String = SaathiSampleData.elderlyProfile.fullName,
    val seniorPhoneInput: String = "+91 98450 99012",
    val familyNameInput: String = "Aarav",
    val familyEmailInput: String = "aarav.sharma@familymail.in",
    val familyPasswordInput: String = "",
    val familyPairingCode: String = "SAATHI-7429",
    val isAuthenticating: Boolean = false,
    val authErrorMessage: String? = null,
    val pairingStatusMessage: String? = null,
    val isCloudSyncActive: Boolean = false,
    val remoteConfig: RemoteElderlyConfig = RemoteElderlyConfig(),
    val showFamilyUpdatedBanner: Boolean = false,
    val currentSeniorTab: SeniorTab = SeniorTab.HOME,
    val elderlyProfile: ElderlyProfile = SaathiSampleData.elderlyProfile,
    val closeContacts: List<CloseContact> = emptyList(),
    val contactsLoaded: Boolean = false,
    val hasCheckedInToday: Boolean = false,
    val lastCheckInTime: String? = null,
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
    val emergencyAlerts: List<EmergencyAlert> = SaathiSampleData.initialAlerts,
    val dailyPulseHistory: List<DailyPulseEntry> = SaathiSampleData.dailyPulseHistory,
    val remoteSettings: RemoteSetupSettings = RemoteSetupSettings(),
    val statusBannerMessage: String? = null,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val pinnedPackageNames: Set<String> = emptySet(),
    val isDefaultLauncher: Boolean = false,
    val deviceBatteryPercent: Int = 84,
    val hasSmsPermission: Boolean = false,
    val hasPhoneStatePermission: Boolean = false,
    val hasLocationPermission: Boolean = false
)

class SaathiViewModel(
    private val contactsStore: CloseContactsStore,
    private val prefsGateway: SaathiPreferencesGateway? = null,
    private val remoteSync: RemoteSyncGateway? = null,
    private val locationProvider: SosLocationProvider? = null,
    private val appContext: Context? = null,
    private val photoCopier: ((String?, String) -> String?)? = null,
    private val photoDeleter: ((String?) -> Unit)? = null,
    customScope: CoroutineScope? = null
) : ViewModel(), SmsStatusListener {

    private val scope: CoroutineScope = customScope ?: viewModelScope
    private val _uiState = MutableStateFlow(
        SaathiUiState(isCloudSyncActive = remoteSync?.isCloudConfigured == true)
    )
    val uiState: StateFlow<SaathiUiState> = _uiState.asStateFlow()

    private val smsSender: SosSmsSender? = appContext?.let { SosSmsSender(it, this) }
    private var countdownJob: Job? = null
    private var sosDispatchJob: Job? = null
    private var remoteConfigJob: Job? = null
    private var remoteContactsJob: Job? = null
    private var listeningElderlyId: String? = null
    private var lastAppliedRemoteUpdateMillis: Long = 0L

    init {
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
                    _uiState.update { state ->
                        state.copy(
                            remoteConfig = savedConfig,
                            seniorName = savedConfig.elderlyName,
                            familyPairingCode = savedConfig.pairingCode,
                            remoteSettings = savedConfig.toLegacyRemoteSetup(),
                            elderlyProfile = state.elderlyProfile.copy(
                                fullName = savedConfig.elderlyName,
                                honorificName = savedConfig.honorificName
                            )
                        )
                    }
                    if (remoteSync?.isCloudConfigured == true && savedConfig.elderlyId != "default-appa-profile") {
                        startRealtimeListeners(savedConfig.elderlyId)
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        countdownJob?.cancel()
        remoteConfigJob?.cancel()
        remoteContactsJob?.cancel()
        smsSender?.unregister()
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

    fun linkParentByPairingCode(codeInput: String) {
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
        remoteConfigJob?.cancel()
        remoteContactsJob?.cancel()
        listeningElderlyId = null
        remoteSync?.signOut()
        _uiState.update { it.copy(selectedRole = null, showFamilyUpdatedBanner = false) }
    }

    fun startRealtimeListeners(elderlyId: String) {
        val gateway = remoteSync ?: return
        if (!gateway.isCloudConfigured || elderlyId.isBlank()) return
        if (listeningElderlyId == elderlyId &&
            remoteConfigJob?.isActive == true &&
            remoteContactsJob?.isActive == true
        ) {
            return
        }
        listeningElderlyId = elderlyId

        remoteConfigJob?.cancel()
        remoteConfigJob = scope.launch {
            gateway.observeElderlyConfig(elderlyId).collect { incoming ->
                applyIncomingRemoteConfig(incoming)
            }
        }

        remoteContactsJob?.cancel()
        remoteContactsJob = scope.launch {
            gateway.observeRemoteContacts(elderlyId).collect { remoteList ->
                if (remoteList != _uiState.value.closeContacts) {
                    _uiState.update { it.copy(closeContacts = remoteList, contactsLoaded = true) }
                    contactsStore.saveContacts(remoteList)
                }
            }
        }
    }

    fun applyIncomingRemoteConfig(incoming: RemoteElderlyConfig) {
        val currentState = _uiState.value
        val isFromFamily = incoming.updatedByRole == UserRole.FAMILY &&
            incoming.updatedAtMillis > lastAppliedRemoteUpdateMillis
        val notifyElder = isFromFamily && currentState.selectedRole != UserRole.FAMILY

        if (incoming.updatedAtMillis > lastAppliedRemoteUpdateMillis) {
            lastAppliedRemoteUpdateMillis = incoming.updatedAtMillis
        }

        _uiState.update { state ->
            state.copy(
                remoteConfig = incoming,
                seniorName = incoming.elderlyName,
                remoteSettings = incoming.toLegacyRemoteSetup(),
                elderlyProfile = state.elderlyProfile.copy(
                    fullName = incoming.elderlyName,
                    honorificName = incoming.honorificName
                ),
                showFamilyUpdatedBanner = state.showFamilyUpdatedBanner || notifyElder
            )
        }
        scope.launch {
            prefsGateway?.saveConfig(incoming)
        }
    }

    fun dismissFamilyUpdatedBanner() {
        _uiState.update { it.copy(showFamilyUpdatedBanner = false) }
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
            remoteSync?.pushElderlyConfig(nextConfig, updatedBy)
        }
    }

    fun requestFamilyAssistance(confirmationMessage: String) {
        val nowFormatted = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
        val state = _uiState.value
        val alert = EmergencyAlert(
            id = "assist-${System.currentTimeMillis()}",
            title = "${state.elderlyProfile.honorificName} requested assistance",
            detail = "Tapped 'Ask Family for Help' on the home screen.",
            timestamp = "Today, $nowFormatted",
            isResolved = false,
            isCritical = false
        )
        _uiState.update {
            it.copy(
                emergencyAlerts = listOf(alert) + it.emergencyAlerts,
                statusBannerMessage = confirmationMessage
            )
        }
        scope.launch {
            remoteSync?.pushAssistanceRequest(
                elderlyId = state.remoteConfig.elderlyId,
                senderName = state.elderlyProfile.honorificName,
                message = "Requested help from home screen at $nowFormatted"
            )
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
            remoteSync?.pushContacts(elderlyId, updatedList)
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
            remoteSync?.pushContacts(elderlyId, updated)
        }
    }

    // --- SOS Emergency System ---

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

        val sosAlert = EmergencyAlert(
            id = "sos-${System.currentTimeMillis()}",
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
                state.copy(
                    sosLocationState = locationResult,
                    lastSosMessage = message,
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
    }

    fun markSosSafeAndFinish() {
        countdownJob?.cancel()
        sosDispatchJob?.cancel()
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
                statusBannerMessage = bannerMessage ?: "Check-in sent! Family knows you are doing well."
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
                    val firebaseRepo = FirebaseRemoteSyncRepository(appContext)
                    val locationProvider = SosLocationProvider(appContext)
                    return SaathiViewModel(
                        contactsStore = repo,
                        prefsGateway = prefs,
                        remoteSync = firebaseRepo,
                        locationProvider = locationProvider,
                        appContext = appContext,
                        photoCopier = repo::copyPhotoToAppStorage,
                        photoDeleter = repo::deleteStoredPhotoIfOwned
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
