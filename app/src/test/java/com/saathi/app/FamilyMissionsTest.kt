package com.saathi.app

import com.saathi.app.data.CloseContactsStore
import com.saathi.app.data.models.BackendUserRole
import com.saathi.app.data.models.UserAccount
import com.saathi.app.family.FamilyMissionsGateway
import com.saathi.app.firebase.RemoteSyncGateway
import com.saathi.app.model.CloseContact
import com.saathi.app.model.FamilyMissionTask
import com.saathi.app.model.FamilyTaskStatus
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.model.UserRole
import com.saathi.app.state.SaathiViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

private class MissionsTestContactsStore : CloseContactsStore {
    private val flow = MutableStateFlow<List<CloseContact>>(emptyList())
    override val closeContacts: Flow<List<CloseContact>> = flow
    override suspend fun saveContacts(contacts: List<CloseContact>) {
        flow.value = contacts
    }
}

private class CloudEnabledStub : RemoteSyncGateway {
    override val isCloudConfigured: Boolean = true
    override fun currentUid(): String = "family-uid-1"
    override suspend fun signInSeniorSession(name: String, pairingCode: String) =
        com.saathi.app.firebase.AuthSessionResult(false)
    override suspend fun signInFamilySession(email: String, password: String, createAccount: Boolean, familyName: String, pairingCode: String) =
        com.saathi.app.firebase.AuthSessionResult(false)
    override suspend fun linkElderlyByPairingCode(pairingCode: String) =
        com.saathi.app.firebase.AuthSessionResult(false)
    override fun observeElderlyConfig(elderlyId: String): Flow<RemoteElderlyConfig> = emptyFlow()
    override fun observeRemoteContacts(elderlyId: String): Flow<List<CloseContact>> = emptyFlow()
    override suspend fun pushElderlyConfig(config: RemoteElderlyConfig, updatedBy: UserRole) {}
    override suspend fun pushContacts(elderlyId: String, contacts: List<CloseContact>) {}
    override suspend fun pushAssistanceRequest(elderlyId: String, senderName: String, message: String) {}
    override fun signOut() {}
}

private class FakeMissionsBackend(
    private val authorizedFamilyByElderly: Map<String, Set<String>>
) : FamilyMissionsGateway {
    val streamsByElderly = mutableMapOf<String, MutableStateFlow<List<FamilyMissionTask>>>()
    var activeCallerUid: String = "family-uid-1"
    var failUpdates: Boolean = false
    private var idSeq = 1

    private fun streamFor(elderlyUid: String): MutableStateFlow<List<FamilyMissionTask>> =
        streamsByElderly.getOrPut(elderlyUid) { MutableStateFlow(emptyList()) }

    override fun observeMissions(elderlyUid: String): Flow<List<FamilyMissionTask>> = streamFor(elderlyUid)

    override suspend fun assignMission(
        elderlyUid: String,
        task: FamilyMissionTask
    ): Result<FamilyMissionTask> {
        val allowed = authorizedFamilyByElderly[elderlyUid].orEmpty()
        if (activeCallerUid !in allowed) {
            return Result.failure(SecurityException("PERMISSION_DENIED: Unlinked family member cannot assign tasks."))
        }
        val saved = task.copy(
            id = "mission-${idSeq++}",
            elderlyUid = elderlyUid,
            createdBy = activeCallerUid,
            source = "FAMILY",
            status = FamilyTaskStatus.PENDING
        )
        val flow = streamFor(elderlyUid)
        flow.value = listOf(saved) + flow.value
        return Result.success(saved)
    }

    override suspend fun updateMissionStatus(
        elderlyUid: String,
        missionId: String,
        status: FamilyTaskStatus
    ): Result<Unit> {
        if (failUpdates) {
            return Result.failure(IllegalStateException("Network unavailable"))
        }
        val flow = streamFor(elderlyUid)
        val now = System.currentTimeMillis()
        flow.value = flow.value.map {
            if (it.id == missionId) {
                it.copy(
                    status = status,
                    completedAtMillis = if (status == FamilyTaskStatus.COMPLETED) now else null,
                    skippedAtMillis = if (status == FamilyTaskStatus.SKIPPED) now else null
                )
            } else {
                it
            }
        }
        return Result.success(Unit)
    }
}

class FamilyMissionsTest {

    private fun createVm(
        backend: FakeMissionsBackend,
        role: UserRole
    ): SaathiViewModel = SaathiViewModel(
        contactsStore = MissionsTestContactsStore(),
        remoteSync = CloudEnabledStub(),
        missionsGateway = backend,
        customScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    ).apply {
        selectRole(role)
        applyIncomingRemoteConfig(
            RemoteElderlyConfig(
                elderlyId = "elder-uid-1",
                elderlyName = "Appa",
                interestsSetupCompleted = true
            )
        )
        startRealtimeListeners("elder-uid-1")
    }

    @Test
    fun endToEndFamilyAssign_elderlyDoneAndSkip_syncBetweenBothDashboards() {
        val sharedBackend = FakeMissionsBackend(
            authorizedFamilyByElderly = mapOf("elder-uid-1" to setOf("family-uid-1"))
        )
        val familyVm = createVm(sharedBackend, UserRole.FAMILY)
        val grandpaVm = createVm(sharedBackend, UserRole.SENIOR)

        // 1. Family member assigns "Water the plants" -> clears field callback & shows confirmation
        var inputCleared = false
        familyVm.assignFamilyMission(
            rawTitle = "Water the plants",
            scheduledDate = LocalDate.now().toString(),
            scheduledTimeLabel = "Morning"
        ) {
            inputCleared = true
        }
        assertTrue(inputCleared)
        assertEquals("Task assigned!", familyVm.uiState.value.missionConfirmationMessage)
        assertNull(familyVm.uiState.value.missionActionError)

        // 2. Task immediately syncs to Grandpa's Home screen state
        assertEquals(1, grandpaVm.uiState.value.familyMissions.size)
        val taskOnGrandpa = grandpaVm.uiState.value.familyMissions.first()
        assertEquals("Water the plants", taskOnGrandpa.title)
        assertEquals(FamilyTaskStatus.PENDING, taskOnGrandpa.status)

        // 3. Grandpa marks it Done -> Family Dashboard sees COMPLETED + timestamp
        grandpaVm.updateFamilyMissionStatus(taskOnGrandpa.id, FamilyTaskStatus.COMPLETED)
        val updatedOnFamily = familyVm.uiState.value.familyMissions.first()
        assertEquals(FamilyTaskStatus.COMPLETED, updatedOnFamily.status)
        assertNotNull(updatedOnFamily.completedAtMillis)

        // 4. Family assigns a second task and Grandpa skips it
        familyVm.assignFamilyMission("Call your grandson")
        val secondTask = grandpaVm.uiState.value.familyMissions.first { it.title == "Call your grandson" }
        grandpaVm.updateFamilyMissionStatus(secondTask.id, FamilyTaskStatus.SKIPPED)
        val skippedOnFamily = familyVm.uiState.value.familyMissions.first { it.id == secondTask.id }
        assertEquals(FamilyTaskStatus.SKIPPED, skippedOnFamily.status)
        assertNotNull(skippedOnFamily.skippedAtMillis)
    }

    @Test
    fun unauthorizedFamilyMemberCannotAssign_andFailedStatusUpdateRevertsCleanly() {
        val sharedBackend = FakeMissionsBackend(
            authorizedFamilyByElderly = mapOf("elder-uid-1" to setOf("family-uid-1"))
        )
        val unrelatedFamilyVm = createVm(sharedBackend, UserRole.FAMILY)
        sharedBackend.activeCallerUid = "stranger-family-999"

        var clearedOnFailure = false
        unrelatedFamilyVm.assignFamilyMission("Spend money") {
            clearedOnFailure = true
        }
        assertFalse(clearedOnFailure)
        assertTrue(unrelatedFamilyVm.uiState.value.familyMissions.isEmpty())
        assertTrue(unrelatedFamilyVm.uiState.value.missionActionError.orEmpty().contains("PERMISSION_DENIED"))

        // Verify valid task revert when updateMissionStatus fails remotely
        sharedBackend.activeCallerUid = "family-uid-1"
        unrelatedFamilyVm.assignFamilyMission("Read for 15 minutes")
        val task = unrelatedFamilyVm.uiState.value.familyMissions.first()
        sharedBackend.failUpdates = true
        unrelatedFamilyVm.updateFamilyMissionStatus(task.id, FamilyTaskStatus.COMPLETED)

        assertEquals(FamilyTaskStatus.PENDING, unrelatedFamilyVm.uiState.value.familyMissions.first().status)
        assertNotNull(unrelatedFamilyVm.uiState.value.missionActionError)
    }

    @Test
    fun taskDates_classifyOverdueTodayAndUpcomingAccurately() {
        val today = LocalDate.of(2026, 12, 3)
        val todayIso = today.toString()

        val overdue = FamilyMissionTask(
            id = "m1",
            elderlyUid = "e1",
            title = "Water plants",
            scheduledDate = today.minusDays(1).toString()
        )
        val upcoming = FamilyMissionTask(
            id = "m2",
            elderlyUid = "e1",
            title = "Evening walk",
            scheduledDate = today.plusDays(1).toString()
        )
        val completedYesterday = overdue.copy(status = FamilyTaskStatus.COMPLETED)

        assertTrue(overdue.isOverdueOn(todayIso))
        assertFalse(upcoming.isOverdueOn(todayIso))
        assertTrue(upcoming.isUpcomingAfter(todayIso))
        assertFalse(completedYesterday.isOverdueOn(todayIso))
    }
}
