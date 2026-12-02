package com.saathi.app

import com.saathi.app.authentication.AuthGateway
import com.saathi.app.authentication.AuthOutcome
import com.saathi.app.data.CloseContactsStore
import com.saathi.app.data.ContactValidator
import com.saathi.app.data.SaathiPreferencesGateway
import com.saathi.app.data.models.BackendUserRole
import com.saathi.app.data.models.EmergencyAlertDocument
import com.saathi.app.data.models.FamilyMemberLink
import com.saathi.app.data.models.FamilyMemberPermissions
import com.saathi.app.data.models.GeneratedPairingCode
import com.saathi.app.data.models.PairingRequest
import com.saathi.app.data.models.PairingRequestStatus
import com.saathi.app.data.models.UserAccount
import com.saathi.app.elderly.ElderlyProfileGateway
import com.saathi.app.emergency.EmergencyBackendGateway
import com.saathi.app.firebase.AuthSessionResult
import com.saathi.app.firebase.RemoteSyncGateway
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.model.ContactRelationship
import com.saathi.app.model.ElderlyTextSize
import com.saathi.app.model.EmergencyAlert
import com.saathi.app.model.HomeShortcutOption
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.model.SafetyVerdict
import com.saathi.app.model.SmsDeliveryStatus
import com.saathi.app.model.SosLocationState
import com.saathi.app.model.SosLocationStatus
import com.saathi.app.model.SosPhase
import com.saathi.app.model.SosRecipientStatus
import com.saathi.app.model.UserRole
import com.saathi.app.pairing.PairingActionResult
import com.saathi.app.pairing.PairingGateway
import com.saathi.app.sos.SosSmsSender
import com.saathi.app.state.ContactSaveResult
import com.saathi.app.state.SaathiViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeCloseContactsStore(
    initial: List<CloseContact> = emptyList()
) : CloseContactsStore {
    private val state = MutableStateFlow(initial)
    override val closeContacts: Flow<List<CloseContact>> = state

    override suspend fun saveContacts(contacts: List<CloseContact>) {
        state.value = contacts
    }
}

private class FakePreferencesGateway(
    initial: RemoteElderlyConfig = RemoteElderlyConfig()
) : SaathiPreferencesGateway {
    val state = MutableStateFlow(initial)
    override val configFlow: Flow<RemoteElderlyConfig> = state
    var savedCount: Int = 0

    override suspend fun saveConfig(config: RemoteElderlyConfig) {
        savedCount++
        state.value = config
    }
}

private class FakeRemoteSyncGateway(
    override val isCloudConfigured: Boolean = true
) : RemoteSyncGateway {
    val remoteConfigFlow = MutableStateFlow<RemoteElderlyConfig?>(null)
    val remoteContactsFlow = MutableStateFlow<List<CloseContact>>(emptyList())
    val pushedConfigs = mutableListOf<Pair<RemoteElderlyConfig, UserRole>>()
    val pushedContacts = mutableListOf<Pair<String, List<CloseContact>>>()
    val assistanceMessages = mutableListOf<Triple<String, String, String>>()

    override fun currentUid(): String = "fake-uid"

    override suspend fun signInSeniorSession(name: String, pairingCode: String): AuthSessionResult =
        AuthSessionResult(success = true, uid = "senior-uid", elderlyId = "elder-1")

    override suspend fun signInFamilySession(
        email: String,
        password: String,
        createAccount: Boolean,
        familyName: String,
        pairingCode: String
    ): AuthSessionResult = AuthSessionResult(success = true, uid = "family-uid", elderlyId = "elder-1")

    override suspend fun linkElderlyByPairingCode(pairingCode: String): AuthSessionResult =
        AuthSessionResult(success = true, uid = "family-uid", elderlyId = "elder-1")

    override fun observeElderlyConfig(elderlyId: String): Flow<RemoteElderlyConfig> =
        remoteConfigFlow.filterNotNull()

    override fun observeRemoteContacts(elderlyId: String): Flow<List<CloseContact>> = remoteContactsFlow

    override suspend fun pushElderlyConfig(config: RemoteElderlyConfig, updatedBy: UserRole) {
        pushedConfigs.add(config to updatedBy)
    }

    override suspend fun pushContacts(elderlyId: String, contacts: List<CloseContact>) {
        pushedContacts.add(elderlyId to contacts)
    }

    override suspend fun pushAssistanceRequest(elderlyId: String, senderName: String, message: String) {
        assistanceMessages.add(Triple(elderlyId, senderName, message))
    }

    override fun signOut() {}
}

private class FakeAuthGateway : AuthGateway {
    override val isCloudConfigured: Boolean = true
    var activeAccount: UserAccount? = null
    var signedOutCount = 0

    override fun currentUid(): String? = activeAccount?.uid

    override suspend fun registerAccount(
        name: String,
        email: String,
        password: String,
        role: BackendUserRole
    ): AuthOutcome {
        val acc = UserAccount(
            uid = if (role == BackendUserRole.ELDERLY) "elder-uid-1" else "family-uid-1",
            name = name,
            email = email,
            role = role
        )
        activeAccount = acc
        return AuthOutcome.Success(acc)
    }

    override suspend fun loginAccount(
        email: String,
        password: String,
        expectedRole: BackendUserRole
    ): AuthOutcome {
        val existing = activeAccount
            ?: return AuthOutcome.Error("Not registered")
        if (existing.role != expectedRole) {
            return AuthOutcome.Error("Role mismatch")
        }
        return AuthOutcome.Success(existing)
    }

    override suspend fun restoreSignedInAccount(): UserAccount? = activeAccount
    override suspend fun syncFcmToken(token: String?) {}
    override fun logout() {
        signedOutCount++
        activeAccount = null
    }
}

private class FakePairingGateway : PairingGateway {
    val incomingRequestsFlow = MutableStateFlow<List<PairingRequest>>(emptyList())
    val submittedRequestsFlow = MutableStateFlow<List<PairingRequest>>(emptyList())
    val linkedMembersFlow = MutableStateFlow<List<FamilyMemberLink>>(emptyList())
    var lastSubmittedCode: String? = null
    val responses = mutableListOf<Pair<String, Boolean>>()

    override suspend fun generatePairingCode(): PairingActionResult<GeneratedPairingCode> =
        PairingActionResult.Success(
            GeneratedPairingCode(
                code = "48291057",
                expiresAtMillis = System.currentTimeMillis() + 600_000L,
                ttlSeconds = 600
            )
        )

    override suspend fun submitPairingRequest(
        code: String,
        relationship: ContactRelationship
    ): PairingActionResult<String> {
        lastSubmittedCode = code
        return PairingActionResult.Success("req-100")
    }

    override suspend fun respondToPairingRequest(
        requestId: String,
        approve: Boolean,
        permissions: FamilyMemberPermissions
    ): PairingActionResult<PairingRequestStatus> {
        responses.add(requestId to approve)
        incomingRequestsFlow.value = incomingRequestsFlow.value.filterNot { it.requestId == requestId }
        return PairingActionResult.Success(
            if (approve) PairingRequestStatus.APPROVED else PairingRequestStatus.REJECTED
        )
    }

    override suspend fun revokeFamilyMember(elderlyUid: String, familyUid: String): PairingActionResult<Unit> =
        PairingActionResult.Success(Unit)

    override fun observeIncomingPairingRequests(elderlyUid: String): Flow<List<PairingRequest>> =
        incomingRequestsFlow

    override fun observeSubmittedPairingRequests(familyUid: String): Flow<List<PairingRequest>> =
        submittedRequestsFlow

    override fun observeLinkedFamilyMembers(elderlyUid: String): Flow<List<FamilyMemberLink>> =
        linkedMembersFlow
}

private class FakeEmergencyGateway : EmergencyBackendGateway {
    val recordedAlerts = mutableListOf<String>()
    val progressStatuses = mutableListOf<String>()
    val resolvedAlerts = mutableListOf<String>()
    val alertsFlow = MutableStateFlow<List<EmergencyAlertDocument>>(emptyList())

    override suspend fun recordEmergencyAlert(
        alertId: String,
        elderlyUid: String,
        locationState: SosLocationState,
        recipientStatuses: List<SosRecipientStatus>
    ) {
        recordedAlerts.add(alertId)
    }

    override suspend fun updateEmergencyAlertProgress(
        alertId: String,
        locationState: SosLocationState,
        status: String,
        recipientStatuses: List<SosRecipientStatus>
    ) {
        progressStatuses.add(status)
    }

    override suspend fun resolveEmergencyAlert(alertId: String, resolvedByUid: String) {
        resolvedAlerts.add(alertId)
    }

    override fun observeEmergencyAlerts(elderlyUid: String): Flow<List<EmergencyAlertDocument>> =
        alertsFlow
}

private class FakeElderlyProfileGateway : ElderlyProfileGateway {
    val profileFlow = MutableStateFlow<RemoteElderlyConfig?>(null)
    val contactsFlow = MutableStateFlow<List<CloseContact>>(emptyList())
    val profileAlertsFlow = MutableStateFlow<List<EmergencyAlert>>(emptyList())
    val pingedIds = mutableListOf<String>()
    val publishedLocations = mutableListOf<Triple<String, Pair<Double, Double>, String>>()
    val publishedCheckIns = mutableListOf<Triple<String, String, String>>()
    val publishedHelpRequests = mutableListOf<Pair<String, String>>()
    val resolvedProfileAlerts = mutableListOf<Pair<String, String>>()

    override fun observeElderlyProfile(elderlyUid: String): Flow<RemoteElderlyConfig> =
        profileFlow.filterNotNull()

    override fun observeCloseContacts(elderlyUid: String): Flow<List<CloseContact>> =
        contactsFlow

    override fun observeProfileAlerts(elderlyUid: String): Flow<List<EmergencyAlert>> =
        profileAlertsFlow

    override suspend fun updateSettings(config: RemoteElderlyConfig, updatedBy: UserRole) {
        profileFlow.value = config
    }

    override suspend fun syncCloseContacts(elderlyUid: String, contacts: List<CloseContact>) {
        contactsFlow.value = contacts
    }

    override suspend fun publishLiveLocation(
        elderlyUid: String,
        latitude: Double,
        longitude: Double,
        locationUrl: String,
        address: String
    ) {
        publishedLocations.add(Triple(elderlyUid, latitude to longitude, address))
    }

    override suspend fun requestLocationPing(elderlyUid: String) {
        pingedIds.add(elderlyUid)
    }

    override suspend fun publishDailyCheckIn(
        elderlyUid: String,
        dateIso: String,
        timeLabel: String,
        timestampMillis: Long,
        honorificName: String
    ) {
        publishedCheckIns.add(Triple(elderlyUid, dateIso, timeLabel))
    }

    override suspend fun publishAssistanceRequest(
        elderlyUid: String,
        senderName: String,
        message: String,
        timestampMillis: Long
    ) {
        publishedHelpRequests.add(elderlyUid to senderName)
    }

    override suspend fun resolveProfileAlert(elderlyUid: String, alertId: String) {
        resolvedProfileAlerts.add(elderlyUid to alertId)
    }
}

class SaathiViewModelTest {

    private fun createViewModel(
        initial: List<CloseContact> = emptyList(),
        prefsGateway: SaathiPreferencesGateway? = null,
        remoteSync: RemoteSyncGateway? = null,
        authGateway: AuthGateway? = null,
        pairingGateway: PairingGateway? = null,
        elderlyGateway: ElderlyProfileGateway? = null,
        emergencyGateway: EmergencyBackendGateway? = null
    ): SaathiViewModel =
        SaathiViewModel(
            contactsStore = FakeCloseContactsStore(initial),
            prefsGateway = prefsGateway,
            remoteSync = remoteSync,
            authGateway = authGateway,
            pairingGateway = pairingGateway,
            elderlyGateway = elderlyGateway,
            emergencyGateway = emergencyGateway,
            customScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )

    @Test
    fun digitalGuard_detectsDangerousScamMessage() {
        val result = SaathiViewModel.evaluateLinkSafety(
            "BESCOM: Your power will be cut tonight. Pay Rs 12 immediately at http://bescom-kyc-pay.xyz"
        )
        assertEquals(SafetyVerdict.DANGEROUS, result.verdict)
    }

    @Test
    fun digitalGuard_detectsSuspiciousShortLink() {
        val result = SaathiViewModel.evaluateLinkSafety(
            "Claim your reward here: https://bit.ly/claim-now"
        )
        assertEquals(SafetyVerdict.SUSPICIOUS, result.verdict)
    }

    @Test
    fun digitalGuard_detectsSafeOfficialLink() {
        val result = SaathiViewModel.evaluateLinkSafety(
            "https://www.irctc.co.in/nget/train-search"
        )
        assertEquals(SafetyVerdict.SAFE, result.verdict)
    }

    @Test
    fun closeContacts_addEditDeleteAndDuplicateValidation() {
        val vm = createViewModel()

        // Invalid name & short phone rejected
        val invalid = vm.saveCloseContact(null, "A", "123", ContactRelationship.SON, null)
        assertTrue(invalid is ContactSaveResult.ValidationError)

        // Valid add
        val added = vm.saveCloseContact(
            null,
            "Aarav Sharma",
            "+91 98450 11234",
            ContactRelationship.SON,
            null
        )
        assertEquals(ContactSaveResult.Success, added)
        assertEquals(1, vm.uiState.value.closeContacts.size)

        // Duplicate normalized phone rejected (09845011234 matches +91 98450 11234)
        val duplicate = vm.saveCloseContact(
            null,
            "Duplicate Entry",
            "09845011234",
            ContactRelationship.OTHER,
            null
        )
        assertTrue(duplicate is ContactSaveResult.ValidationError)
        assertEquals(1, vm.uiState.value.closeContacts.size)

        // Edit existing contact succeeds with same phone
        val id = vm.uiState.value.closeContacts.first().id
        val edited = vm.saveCloseContact(
            id,
            "Aarav Kumar",
            "+91 98450 11234",
            ContactRelationship.SON,
            null
        )
        assertEquals(ContactSaveResult.Success, edited)
        assertEquals("Aarav Kumar", vm.uiState.value.closeContacts.first().name)

        // Delete removes contact
        vm.deleteCloseContact(id)
        assertTrue(vm.uiState.value.closeContacts.isEmpty())
    }

    @Test
    fun sosActivation_withEmptyContacts_flagsNoContactsError() {
        val vm = createViewModel()

        vm.activateSosEmergency()

        assertTrue(vm.uiState.value.isSosActive)
        assertTrue(vm.uiState.value.sosHasNoContactsError)
        assertTrue(vm.uiState.value.sosRecipientStatuses.isEmpty())
    }

    @Test
    fun sosActivation_andSmsBroadcastStatusTransitions_distinguishSubmittedSentDelivered() {
        val contacts = listOf(
            CloseContact("c1", "Aarav Sharma", "+91 98450 11234", ContactRelationship.SON),
            CloseContact("c2", "Meera Nair", "+91 98201 44519", ContactRelationship.DAUGHTER)
        )
        val vm = createViewModel(contacts)

        vm.activateSosEmergency()
        val recipients = vm.uiState.value.sosRecipientStatuses
        assertEquals(2, recipients.size)

        val firstAttempt = recipients.first().attemptId
        // Simulate SUBMITTED -> SENT -> DELIVERED via BroadcastReceiver listener
        vm.onRecipientStatusUpdated(
            contactId = "c1",
            attemptId = firstAttempt,
            status = SmsDeliveryStatus.SUBMITTED,
            detail = "Submitted"
        )
        assertEquals(SmsDeliveryStatus.SUBMITTED, vm.uiState.value.sosRecipientStatuses[0].status)

        vm.onRecipientStatusUpdated(
            contactId = "c1",
            attemptId = firstAttempt,
            status = SmsDeliveryStatus.SENT,
            detail = "Sent",
            partSentDelta = 1
        )
        assertEquals(SmsDeliveryStatus.SENT, vm.uiState.value.sosRecipientStatuses[0].status)

        vm.onRecipientStatusUpdated(
            contactId = "c1",
            attemptId = firstAttempt,
            status = SmsDeliveryStatus.DELIVERED,
            detail = "Delivered",
            partDeliveredDelta = 1
        )
        assertEquals(SmsDeliveryStatus.DELIVERED, vm.uiState.value.sosRecipientStatuses[0].status)

        vm.markSosSafeAndFinish()
        assertFalse(vm.uiState.value.isSosActive)
        assertEquals(SosPhase.IDLE, vm.uiState.value.sosPhase)
    }

    @Test
    fun sosMessageFormat_matchesRequiredTemplate() {
        val location = SosLocationState(
            status = SosLocationStatus.ATTACHED,
            latitude = 12.9716,
            longitude = 77.5946,
            mapsUrl = "https://maps.google.com/?q=12.971600,77.594600",
            statusMessage = "GPS fixed"
        )
        val msg = SosSmsSender.buildEmergencySmsMessage(
            userName = "Ramesh Sharma",
            locationState = location,
            formattedDateTime = "02 Dec 2026, 2:55 PM"
        )
        assertTrue(msg.contains("🚨 SAATHI EMERGENCY ALERT 🚨"))
        assertTrue(msg.contains("Name: Ramesh Sharma"))
        assertTrue(msg.contains("Location: https://maps.google.com/?q=12.971600,77.594600"))
        assertTrue(msg.contains("Time: 02 Dec 2026, 2:55 PM"))
    }

    @Test
    fun phoneSanitizer_rejectsInvalidCharacters() {
        assertEquals("", ContactValidator.sanitizeForSms("abc123"))
        assertEquals("+919845011234", ContactValidator.sanitizeForSms("+91 98450-11234"))
    }

    @Test
    fun splitSmsSafely_preservesFullMessageAndEmojiSurrogates() {
        val location = SosLocationState(
            status = SosLocationStatus.ATTACHED,
            latitude = 10.030271,
            longitude = 76.325950,
            mapsUrl = "https://maps.google.com/?q=10.030271,76.325950",
            statusMessage = "GPS fixed"
        )
        val msg = SosSmsSender.buildEmergencySmsMessage(
            userName = "Ramesh Sharma",
            locationState = location,
            formattedDateTime = "02 Dec 2026, 3:27 PM"
        )
        val parts = SosSmsSender.splitSmsSafely(msg)
        assertTrue(parts.size > 1)
        assertEquals(msg, parts.joinToString(""))
        parts.forEach { part ->
            assertFalse(Character.isHighSurrogate(part.last()))
            assertFalse(Character.isLowSurrogate(part.first()))
        }
    }

    @Test
    fun remoteLanguageUpdate_persistsToDataStoreAndSyncsToCloud() {
        val prefs = FakePreferencesGateway()
        val sync = FakeRemoteSyncGateway()
        val vm = createViewModel(prefsGateway = prefs, remoteSync = sync)

        vm.updateLanguage(AppLanguage.MALAYALAM, UserRole.FAMILY)
        assertEquals(AppLanguage.MALAYALAM, vm.uiState.value.remoteConfig.preferredLanguage)
        assertEquals(AppLanguage.MALAYALAM, prefs.state.value.preferredLanguage)
        assertEquals(1, sync.pushedConfigs.size)
        assertEquals(UserRole.FAMILY, sync.pushedConfigs.last().second)

        vm.updateLanguage(AppLanguage.HINDI, UserRole.FAMILY)
        assertEquals(AppLanguage.HINDI, vm.uiState.value.remoteConfig.preferredLanguage)
        assertEquals(AppLanguage.HINDI, prefs.state.value.preferredLanguage)
        assertEquals(2, sync.pushedConfigs.size)
    }

    @Test
    fun incomingRemoteConfig_fromFamilyWhileSeniorActive_showsBannerAndUpdatesConfig() {
        val prefs = FakePreferencesGateway()
        val sync = FakeRemoteSyncGateway()
        val vm = createViewModel(prefsGateway = prefs, remoteSync = sync)

        vm.selectRole(UserRole.SENIOR)
        val incoming = RemoteElderlyConfig(
            elderlyId = "elder-1",
            preferredLanguage = AppLanguage.MALAYALAM,
            textSize = ElderlyTextSize.EXTRA_LARGE,
            simplifiedMode = true,
            updatedByRole = UserRole.FAMILY,
            updatedAtMillis = System.currentTimeMillis() + 5_000L
        )

        vm.applyIncomingRemoteConfig(incoming)

        assertEquals(AppLanguage.MALAYALAM, vm.uiState.value.remoteConfig.preferredLanguage)
        assertEquals(ElderlyTextSize.EXTRA_LARGE, vm.uiState.value.remoteConfig.textSize)
        assertTrue(vm.uiState.value.remoteConfig.simplifiedMode)
        assertTrue(vm.uiState.value.showFamilyUpdatedBanner)
        assertEquals(AppLanguage.MALAYALAM, prefs.state.value.preferredLanguage)

        vm.dismissFamilyUpdatedBanner()
        assertFalse(vm.uiState.value.showFamilyUpdatedBanner)
    }

    @Test
    fun remoteAccessibilityAndAssistance_updateStateAndPushToSyncGateway() {
        val prefs = FakePreferencesGateway()
        val sync = FakeRemoteSyncGateway()
        val vm = createViewModel(prefsGateway = prefs, remoteSync = sync)

        vm.updateTextSize(ElderlyTextSize.LARGE, UserRole.FAMILY)
        vm.toggleSimplifiedMode(UserRole.FAMILY)
        vm.toggleVoiceAssistantEnabled(UserRole.FAMILY)
        vm.toggleHomeShortcut(HomeShortcutOption.MY_APPS, UserRole.FAMILY)
        vm.updateSosCountdownSeconds(8, UserRole.FAMILY)

        val cfg = vm.uiState.value.remoteConfig
        assertEquals(ElderlyTextSize.LARGE, cfg.textSize)
        assertTrue(cfg.simplifiedMode)
        assertFalse(cfg.voiceAssistantEnabled)
        assertFalse(HomeShortcutOption.MY_APPS in cfg.enabledHomeShortcuts)
        assertEquals(8, cfg.sosCountdownSeconds)

        val initialAlertCount = vm.uiState.value.emergencyAlerts.size
        vm.requestFamilyAssistance("Assistance requested")
        assertEquals(initialAlertCount + 1, vm.uiState.value.emergencyAlerts.size)
        assertEquals("Assistance requested", vm.uiState.value.statusBannerMessage)
        assertEquals(1, sync.assistanceMessages.size)
    }

    @Test
    fun realtimeRemoteContactsSync_updatesLocalCloseContactsForSos() {
        val contactsStore = FakeCloseContactsStore()
        val prefs = FakePreferencesGateway()
        val sync = FakeRemoteSyncGateway()
        val vm = SaathiViewModel(
            contactsStore = contactsStore,
            prefsGateway = prefs,
            remoteSync = sync,
            customScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )

        vm.startRealtimeListeners("elder-1")
        val remoteContacts = listOf(
            CloseContact("r1", "Aarav Son", "+91 98450 11234", ContactRelationship.SON),
            CloseContact("r2", "Meera Daughter", "+91 98201 44519", ContactRelationship.DAUGHTER)
        )
        sync.remoteContactsFlow.value = remoteContacts

        assertEquals(2, vm.uiState.value.closeContacts.size)
        assertEquals("Aarav Son", vm.uiState.value.closeContacts[0].name)
        vm.activateSosEmergency()
        assertFalse(vm.uiState.value.sosHasNoContactsError)
        assertEquals(2, vm.uiState.value.sosRecipientStatuses.size)
    }

    @Test
    fun authFlow_registersElderlyAndFamilyRolesAndHandlesSignOut() {
        val auth = FakeAuthGateway()
        val vm = createViewModel(authGateway = auth)

        var entered = false
        vm.authenticateWithCredentials(
            role = UserRole.SENIOR,
            createAccount = true,
            name = "Ramesh Sharma",
            email = "ramesh@saathi.in",
            password = "password123"
        ) {
            entered = true
        }

        assertTrue(entered)
        assertEquals(BackendUserRole.ELDERLY, vm.uiState.value.currentUser?.role)
        assertEquals("elder-uid-1", vm.uiState.value.remoteConfig.elderlyId)

        // Role mismatch check on login
        var wrongEntered = false
        vm.authenticateWithCredentials(
            role = UserRole.FAMILY,
            createAccount = false,
            name = "Ramesh",
            email = "ramesh@saathi.in",
            password = "password123"
        ) {
            wrongEntered = true
        }
        assertFalse(wrongEntered)
        assertEquals("Role mismatch", vm.uiState.value.authErrorMessage)

        vm.signOutSession()
        assertEquals(1, auth.signedOutCount)
        assertEquals(null, vm.uiState.value.currentUser)
    }

    @Test
    fun pairingFlow_generatesCodeSubmitsRequestAndApprovesLink() {
        val pairing = FakePairingGateway()
        val sync = FakeRemoteSyncGateway()
        val vm = createViewModel(remoteSync = sync, pairingGateway = pairing)

        vm.generateNewPairingCode()
        assertEquals("48291057", vm.uiState.value.generatedPairingCode?.code)
        assertTrue(vm.uiState.value.pairingCodeRemainingSeconds in 595..600)
        vm.clearPairingStatus()
        vm.cancelSosCountdown()

        vm.submitPairingRequest("4829 1057", ContactRelationship.SON)
        assertEquals("48291057", pairing.lastSubmittedCode)

        vm.startRealtimeListeners("elder-uid-1")
        pairing.incomingRequestsFlow.value = listOf(
            PairingRequest(
                requestId = "req-100",
                elderlyUid = "elder-uid-1",
                familyUid = "family-uid-1",
                familyName = "Aarav",
                relationship = ContactRelationship.SON
            )
        )
        assertEquals(1, vm.uiState.value.incomingPairingRequests.size)

        vm.respondToPairingRequest("req-100", approve = true)
        assertEquals(listOf("req-100" to true), pairing.responses)
        assertTrue(vm.uiState.value.incomingPairingRequests.isEmpty())
        vm.signOutSession()
    }

    @Test
    fun sosEmergency_recordsAndResolvesAlertInBackend() {
        val emergency = FakeEmergencyGateway()
        val contacts = listOf(
            CloseContact("c1", "Aarav Son", "+91 98450 11234", ContactRelationship.SON)
        )
        val vm = createViewModel(initial = contacts, emergencyGateway = emergency)

        vm.activateSosEmergency()
        assertEquals(1, emergency.recordedAlerts.size)
        assertEquals(1, emergency.progressStatuses.size)

        vm.markSosSafeAndFinish()
        assertEquals(1, emergency.resolvedAlerts.size)
        assertEquals(emergency.recordedAlerts.first(), emergency.resolvedAlerts.first())
    }

    @Test
    fun locationSync_familyPingAndIncomingLocationUpdateState() {
        val prefs = FakePreferencesGateway(
            RemoteElderlyConfig(
                elderlyId = "elder-uid-1",
                elderlyName = "Ramesh",
                honorificName = "Appa",
                locationSharingEnabled = true
            )
        )
        val sync = FakeRemoteSyncGateway(isCloudConfigured = true)
        val elderlyGateway = FakeElderlyProfileGateway()
        val vm = createViewModel(
            prefsGateway = prefs,
            remoteSync = sync,
            elderlyGateway = elderlyGateway
        )

        vm.requestFamilyLocationRefresh()
        assertEquals(listOf("elder-uid-1"), elderlyGateway.pingedIds)
        assertTrue(vm.uiState.value.isLocationRefreshing)

        vm.startRealtimeListeners("elder-uid-1")
        elderlyGateway.profileFlow.value = RemoteElderlyConfig(
            elderlyId = "elder-uid-1",
            elderlyName = "Ramesh",
            honorificName = "Appa",
            locationSharingEnabled = true,
            lastLatitude = 10.5276,
            lastLongitude = 76.2144,
            lastLocationUrl = "https://maps.google.com/?q=10.5276,76.2144",
            lastLocationAddress = "Thrissur, Kerala",
            lastLocationUpdatedAtMillis = 1_700_000_000_000L
        )

        assertEquals(10.5276, vm.uiState.value.remoteConfig.lastLatitude!!, 0.0001)
        assertEquals(76.2144, vm.uiState.value.remoteConfig.lastLongitude!!, 0.0001)
        assertEquals("Thrissur, Kerala", vm.uiState.value.remoteConfig.lastLocationAddress)
        assertEquals("Thrissur, Kerala", vm.uiState.value.elderlyProfile.city)
        assertEquals("Thrissur, Kerala", vm.uiState.value.elderlyProfile.locationAddress)
        assertFalse(vm.uiState.value.isLocationRefreshing)
        vm.signOutSession()
    }

    @Test
    fun dailyCheckInAndHelpRequest_publishSyncAndMergeWithSos() {
        val prefs = FakePreferencesGateway(
            RemoteElderlyConfig(
                elderlyId = "elder-uid-1",
                elderlyName = "Ramesh",
                honorificName = "Appa"
            )
        )
        val sync = FakeRemoteSyncGateway(isCloudConfigured = true)
        val elderlyGateway = FakeElderlyProfileGateway()
        val emergencyGateway = FakeEmergencyGateway()
        val vm = createViewModel(
            prefsGateway = prefs,
            remoteSync = sync,
            elderlyGateway = elderlyGateway,
            emergencyGateway = emergencyGateway
        )

        vm.completeDailyCheckIn("Checked in!")
        assertTrue(vm.uiState.value.hasCheckedInToday)
        assertTrue(vm.uiState.value.dailyPulseHistory.first().checkedIn)
        assertEquals(1, elderlyGateway.publishedCheckIns.size)
        assertEquals("elder-uid-1", elderlyGateway.publishedCheckIns.first().first)
        assertEquals("Checked in!", vm.uiState.value.statusBannerMessage)

        vm.requestFamilyAssistance("Help sent!")
        assertEquals("Help sent!", vm.uiState.value.statusBannerMessage)
        assertTrue(vm.uiState.value.lastAssistanceRequestedTime != null)
        assertEquals(listOf("elder-uid-1" to "Appa"), elderlyGateway.publishedHelpRequests)

        vm.startRealtimeListeners("elder-uid-1")
        emergencyGateway.alertsFlow.value = listOf(
            EmergencyAlertDocument(
                alertId = "sos-1",
                elderlyUid = "elder-uid-1",
                locationUrl = "https://maps.google.com/?q=10.5,76.2",
                timestampMillis = 2_000L,
                status = "active"
            )
        )
        elderlyGateway.profileAlertsFlow.value = listOf(
            EmergencyAlert(
                id = "assist-99",
                title = "Appa requested help",
                detail = "Tapped Ask Family for Help",
                timestamp = "Today, 9:00 PM",
                isResolved = false,
                isCritical = true,
                type = "assistance",
                timestampMillis = 3_000L
            )
        )

        val mergedIds = vm.uiState.value.emergencyAlerts.map { it.id }
        assertTrue("sos-1" in mergedIds)
        assertTrue("assist-99" in mergedIds)

        vm.resolveAlert("assist-99")
        assertTrue(listOf("elder-uid-1" to "assist-99") == elderlyGateway.resolvedProfileAlerts)
        vm.signOutSession()
    }
}
