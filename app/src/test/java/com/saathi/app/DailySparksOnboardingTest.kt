package com.saathi.app

import com.saathi.app.ai.AssistantToolHandler
import com.saathi.app.ai.GeminiLiveService
import com.saathi.app.data.CloseContactsStore
import com.saathi.app.data.SaathiPreferencesGateway
import com.saathi.app.elderly.ElderlyProfileGateway
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.model.DailySparksEngine
import com.saathi.app.model.ElderlyInterestsPreferences
import com.saathi.app.model.EmergencyAlert
import com.saathi.app.model.InterestCategory
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.model.SocialPreferenceOption
import com.saathi.app.model.UserRole
import com.saathi.app.state.SaathiViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemorySparksContactsStore : CloseContactsStore {
    private val flow = MutableStateFlow<List<CloseContact>>(emptyList())
    override val closeContacts: Flow<List<CloseContact>> = flow
    override suspend fun saveContacts(contacts: List<CloseContact>) {
        flow.value = contacts
    }
}

private class InMemorySparksPrefsStore : SaathiPreferencesGateway {
    val flow = MutableStateFlow(RemoteElderlyConfig())
    override val configFlow: Flow<RemoteElderlyConfig> = flow
    override suspend fun saveConfig(config: RemoteElderlyConfig) {
        flow.value = config
    }
}

private class FakeSparksElderlyRepo(
    var isOnline: Boolean = true
) : ElderlyProfileGateway {
    val remoteProfileFlow = MutableStateFlow(RemoteElderlyConfig(elderlyId = "elder-uid-99"))
    val savedPreferencesHistory = mutableListOf<Pair<String, ElderlyInterestsPreferences>>()
    val savedByRoles = mutableListOf<UserRole>()

    override fun observeElderlyProfile(elderlyUid: String): Flow<RemoteElderlyConfig> = remoteProfileFlow
    override fun observeCloseContacts(elderlyUid: String): Flow<List<CloseContact>> = emptyFlow()
    override fun observeProfileAlerts(elderlyUid: String): Flow<List<EmergencyAlert>> = emptyFlow()
    override suspend fun updateSettings(config: RemoteElderlyConfig, updatedBy: UserRole) {
        if (isOnline) remoteProfileFlow.value = config
    }

    override suspend fun updateInterestsPreferences(
        elderlyUid: String,
        preferences: ElderlyInterestsPreferences,
        updatedBy: UserRole
    ): Boolean {
        if (!isOnline) return false
        savedPreferencesHistory.add(elderlyUid to preferences)
        savedByRoles.add(updatedBy)
        remoteProfileFlow.value = remoteProfileFlow.value.withInterestsPreferences(preferences)
        return true
    }

    override suspend fun syncCloseContacts(elderlyUid: String, contacts: List<CloseContact>) {}
    override suspend fun publishLiveLocation(elderlyUid: String, latitude: Double, longitude: Double, locationUrl: String, address: String) {}
    override suspend fun requestLocationPing(elderlyUid: String) {}
    override suspend fun publishDailyCheckIn(elderlyUid: String, dateIso: String, timeLabel: String, timestampMillis: Long, honorificName: String) {}
    override suspend fun publishAssistanceRequest(elderlyUid: String, senderName: String, message: String, timestampMillis: Long) {}
    override suspend fun resolveProfileAlert(elderlyUid: String, alertId: String) {}
}

class DailySparksOnboardingTest {

    private fun createVm(
        prefsStore: InMemorySparksPrefsStore = InMemorySparksPrefsStore(),
        elderlyRepo: FakeSparksElderlyRepo = FakeSparksElderlyRepo(),
        role: UserRole = UserRole.FAMILY
    ): SaathiViewModel {
        val vm = SaathiViewModel(
            contactsStore = InMemorySparksContactsStore(),
            prefsGateway = prefsStore,
            elderlyGateway = elderlyRepo,
            customScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )
        vm.selectRole(role)
        return vm
    }

    @Test
    fun test1_pairedFamilyCompletesOnboardingAndSavesToProfileAndOfflineStore() {
        val prefsStore = InMemorySparksPrefsStore()
        val repo = FakeSparksElderlyRepo()
        val vm = createVm(prefsStore, repo, UserRole.FAMILY)

        // Paired elderly profile arrives without interestsSetupCompleted -> triggers onboarding once
        vm.applyIncomingRemoteConfig(
            RemoteElderlyConfig(
                elderlyId = "elder-uid-99",
                elderlyName = "Raghavan Nair",
                honorificName = "Appa",
                interestsSetupCompleted = false
            )
        )
        assertTrue(vm.uiState.value.showInterestsOnboarding)

        val edited = ElderlyInterestsPreferences(
            interests = listOf(InterestCategory.GARDENING.key, InterestCategory.MUSIC_AND_SINGING.key),
            socialPreferences = listOf(SocialPreferenceOption.PREFERS_FAMILY.key),
            preferredActivityTime = "morning",
            activityPreference = "light_outdoor",
            activityIntensity = "light",
            dislikedActivities = listOf("loud games"),
            activitiesToAvoid = listOf("stairs"),
            familyNotes = "Loves old Malayalam songs"
        )
        vm.saveInterestsPreferences(
            edited = edited,
            updatedBy = UserRole.FAMILY,
            elderlyNameOverride = "Raghavan Nair",
            honorificOverride = "Grandpa"
        )

        assertFalse(vm.uiState.value.showInterestsOnboarding)
        assertTrue(vm.uiState.value.remoteConfig.interestsSetupCompleted)
        assertEquals(2, vm.uiState.value.remoteConfig.interests.size)
        assertEquals("Grandpa", vm.uiState.value.remoteConfig.honorificName)
        assertEquals(1, repo.savedPreferencesHistory.size)
        assertEquals("elder-uid-99", repo.savedPreferencesHistory.first().first)
        assertTrue(prefsStore.flow.value.interestsSetupCompleted)
    }

    @Test
    fun test2_skipOnboardingPersistsCompletionWithoutReprompting() {
        val prefsStore = InMemorySparksPrefsStore()
        val repo = FakeSparksElderlyRepo()
        val vm = createVm(prefsStore, repo, UserRole.FAMILY)

        val pairedProfile = RemoteElderlyConfig(
            elderlyId = "elder-uid-99",
            interestsSetupCompleted = false
        )
        vm.applyIncomingRemoteConfig(pairedProfile)
        assertTrue(vm.uiState.value.showInterestsOnboarding)

        vm.skipInterestsOnboarding(UserRole.FAMILY)
        assertFalse(vm.uiState.value.showInterestsOnboarding)
        assertTrue(vm.uiState.value.remoteConfig.interestsSetupCompleted)
        assertTrue(vm.uiState.value.remoteConfig.interests.isEmpty())

        // Subsequent snapshot update with interestsSetupCompleted=true stays suppressed
        vm.applyIncomingRemoteConfig(vm.uiState.value.remoteConfig)
        assertFalse(vm.uiState.value.showInterestsOnboarding)
    }

    @Test
    fun test3_multipleInterestsAndSocialCombinationRulesWorkPredictably() {
        var social = emptySet<SocialPreferenceOption>()
        social = SocialPreferenceOption.toggleWithCombinationRules(social, SocialPreferenceOption.ENJOYS_NEW_PEOPLE)
        social = SocialPreferenceOption.toggleWithCombinationRules(social, SocialPreferenceOption.PREFERS_FAMILY)
        assertTrue(SocialPreferenceOption.ENJOYS_NEW_PEOPLE in social && SocialPreferenceOption.PREFERS_FAMILY in social)

        // Selecting individual-only removes ENJOYS_NEW_PEOPLE without contradiction
        social = SocialPreferenceOption.toggleWithCombinationRules(social, SocialPreferenceOption.PREFERS_INDIVIDUAL)
        assertTrue(SocialPreferenceOption.PREFERS_INDIVIDUAL in social)
        assertFalse(SocialPreferenceOption.ENJOYS_NEW_PEOPLE in social)

        // Selecting NOT_SURE clears specific social flags
        social = SocialPreferenceOption.toggleWithCombinationRules(social, SocialPreferenceOption.NOT_SURE)
        assertEquals(setOf(SocialPreferenceOption.NOT_SURE), social)
    }

    @Test
    fun test4_to_6_syncToGrandpaAndProtectAgainstConflictingFamilyOverwrite() {
        val repo = FakeSparksElderlyRepo()
        val grandpaVm = createVm(elderlyRepo = repo, role = UserRole.SENIOR)

        // Family update arrives on Grandpa's device
        grandpaVm.applyIncomingRemoteConfig(
            RemoteElderlyConfig(
                elderlyId = "elder-uid-99",
                interests = listOf(InterestCategory.COOKING.key),
                dislikedActivities = listOf("crowds"),
                interestsSetupCompleted = true,
                interestsUpdatedAtMillis = 1000L,
                interestsUpdatedByRole = UserRole.FAMILY,
                updatedByRole = UserRole.FAMILY,
                updatedAtMillis = 1000L
            )
        )
        assertTrue(InterestCategory.COOKING.key in grandpaVm.uiState.value.remoteConfig.interests)

        // Grandpa adds GARDENING at t=2000; an older Family edit based on t=1000 must merge, not wipe GARDENING
        val grandpaLater = ElderlyInterestsPreferences(
            interests = listOf(InterestCategory.COOKING.key, InterestCategory.GARDENING.key),
            dislikedActivities = listOf("crowds", "heavy lifting"),
            interestsSetupCompleted = true,
            interestsUpdatedAtMillis = 2000L,
            interestsUpdatedByRole = UserRole.SENIOR
        )
        val staleFamilyEdit = ElderlyInterestsPreferences(
            interests = listOf(InterestCategory.COOKING.key, InterestCategory.READING.key),
            familyNotes = "Loves history books",
            interestsSetupCompleted = true
        )
        val (merged, conflictDetected) = ElderlyInterestsPreferences.resolveConflictSafeSave(
            latestKnown = grandpaLater,
            edited = staleFamilyEdit,
            baseSnapshotUpdatedAtMillis = 1000L,
            editorRole = UserRole.FAMILY,
            nowMillis = 3000L
        )
        assertTrue(conflictDetected)
        assertTrue(InterestCategory.GARDENING.key in merged.interests)
        assertTrue(InterestCategory.READING.key in merged.interests)
        assertTrue("heavy lifting" in merged.dislikedActivities)
        assertEquals("Loves history books", merged.familyNotes)
    }

    @Test
    fun test7_and_8_geminiDailySparksRespectsPreferencesAvoidanceAndIncompleteProfiles() = runBlocking {
        val repo = FakeSparksElderlyRepo()
        val vm = createVm(elderlyRepo = repo, role = UserRole.SENIOR)
        vm.applyIncomingRemoteConfig(
            RemoteElderlyConfig(
                elderlyId = "elder-uid-99",
                interests = listOf(InterestCategory.GARDENING.key),
                socialPreferences = listOf(SocialPreferenceOption.PREFERS_INDIVIDUAL.key),
                dislikedActivities = listOf("loud games"),
                activitiesToAvoid = listOf("stairs"),
                familyNotes = "Loves jasmine plants",
                interestsSetupCompleted = true
            )
        )

        val personalizedPrompt = GeminiLiveService.buildSystemPrompt(
            language = AppLanguage.ENGLISH,
            userName = "Appa",
            contactCount = 1,
            interestsPrefs = vm.uiState.value.remoteConfig.toInterestsPreferences()
        )
        assertTrue(personalizedPrompt.contains("gardening"))
        assertTrue(personalizedPrompt.contains("stairs"))
        assertTrue(personalizedPrompt.contains("Loves jasmine plants"))

        val toolHandler = AssistantToolHandler(vm, {}, {}, {}, {}, {}, { _, _, _ -> })
        val sparkRes = toolHandler.executeFunctionCall("getDailySparkMission", mapOf("action" to "get"))
        assertTrue(sparkRes.success)
        assertTrue(sparkRes.result.orEmpty().contains("plant", ignoreCase = true))

        // Swap / skip produces another mission instead of repeating same ID
        val firstId = vm.uiState.value.activeDailySpark!!.id
        val skippedRes = toolHandler.executeFunctionCall("getDailySparkMission", mapOf("action" to "another"))
        assertTrue(skippedRes.success)
        assertNotEquals(firstId, vm.uiState.value.activeDailySpark!!.id)

        // Discovery through Companion requires confirmation before saving
        val unconfirmed = toolHandler.executeFunctionCall(
            "saveElderlyPreference",
            mapOf("preference" to "photography", "category" to "interest", "confirmed" to false)
        )
        assertTrue(unconfirmed.result.orEmpty().contains("\"requiresConfirmation\":true"))
        assertFalse(InterestCategory.PHOTOGRAPHY.key in vm.uiState.value.remoteConfig.interests)

        val confirmed = toolHandler.executeFunctionCall(
            "saveElderlyPreference",
            mapOf("preference" to "photography", "category" to "interest", "confirmed" to true)
        )
        assertTrue(confirmed.success)
        assertTrue(InterestCategory.PHOTOGRAPHY.key in vm.uiState.value.remoteConfig.interests)

        // Incomplete / skipped profile never invents hobbies in prompt or offline generator
        val emptyPrefs = ElderlyInterestsPreferences(interestsSetupCompleted = true)
        val incompletePrompt = GeminiLiveService.buildSystemPrompt(
            language = AppLanguage.MALAYALAM,
            userName = "Appa",
            contactCount = 1,
            interestsPrefs = emptyPrefs
        )
        assertTrue(incompletePrompt.contains("NEVER pretend to know hobbies"))

        val fallbackSparkMl = DailySparksEngine.generateMission(emptyPrefs, AppLanguage.MALAYALAM)
        assertTrue(fallbackSparkMl.isGenericFallback)
        assertTrue(fallbackSparkMl.description.isNotBlank())
    }

    @Test
    fun test10_offlineNetworkDisconnectionSavesLocallyAndPreservesNewerEditsOnReconnect() {
        val prefsStore = InMemorySparksPrefsStore()
        val offlineRepo = FakeSparksElderlyRepo(isOnline = false)
        val vm = createVm(prefsStore, offlineRepo, UserRole.FAMILY)

        vm.applyIncomingRemoteConfig(
            RemoteElderlyConfig(elderlyId = "elder-uid-99", interestsUpdatedAtMillis = 500L)
        )
        vm.saveInterestsPreferences(
            edited = ElderlyInterestsPreferences(
                interests = listOf(InterestCategory.WALKING.key),
                interestsSetupCompleted = true
            ),
            updatedBy = UserRole.FAMILY
        )
        // Offline write persisted locally despite cloud unavailable
        assertTrue(InterestCategory.WALKING.key in prefsStore.flow.value.interests)
        assertTrue(offlineRepo.savedPreferencesHistory.isEmpty())

        // Stale remote snapshot arriving upon reconnect must not clobber newer offline timestamp
        vm.applyIncomingRemoteConfig(
            RemoteElderlyConfig(
                elderlyId = "elder-uid-99",
                interests = emptyList(),
                interestsUpdatedAtMillis = 500L
            )
        )
        assertTrue(InterestCategory.WALKING.key in vm.uiState.value.remoteConfig.interests)
    }
}
