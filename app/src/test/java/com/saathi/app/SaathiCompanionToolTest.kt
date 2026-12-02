package com.saathi.app

import com.saathi.app.ai.AssistantToolHandler
import com.saathi.app.data.CloseContactsStore
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.model.ContactRelationship
import com.saathi.app.model.UserRole
import com.saathi.app.state.SaathiViewModel
import com.saathi.app.wellbeing.WellbeingExerciseType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryContactsStore(
    initial: List<CloseContact> = emptyList()
) : CloseContactsStore {
    private val flow = MutableStateFlow(initial)
    override val closeContacts: Flow<List<CloseContact>> = flow
    override suspend fun saveContacts(contacts: List<CloseContact>) {
        flow.value = contacts
    }
}

class SaathiCompanionToolTest {

    private fun createVm(contacts: List<CloseContact> = emptyList()): SaathiViewModel {
        val vm = SaathiViewModel(
            contactsStore = InMemoryContactsStore(contacts),
            customScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )
        vm.selectRole(UserRole.SENIOR)
        return vm
    }

    @Test
    fun medicationTools_checkAndConfirmTakenDose() = runBlocking {
        val vm = createVm()
        val handler = AssistantToolHandler(
            saathiViewModel = vm,
            onDialPhone = {},
            onNavigateToContacts = {},
            onNavigateToWellbeing = {},
            onNavigateToDigitalGuard = {},
            onNavigateToSos = {},
            onUiFeedback = { _, _, _ -> }
        )
        val tools = handler.buildClientTools()

        val initialSchedule = tools["get_medication_schedule"]!!.execute(emptyMap())
        assertTrue(initialSchedule!!.success)
        assertTrue(initialSchedule.result!!.contains("Morning Blood Pressure Tablet"))
        assertTrue(initialSchedule.result!!.contains("\"takenToday\":false"))

        // Without confirmation it must ask user first
        val needsConfirm = tools["mark_medication_taken"]!!.execute(
            mapOf("medication_name" to "Morning Blood Pressure Tablet", "confirmed" to false)
        )
        assertTrue(needsConfirm!!.result!!.contains("\"requiresConfirmation\":true"))
        assertFalse(vm.uiState.value.wellbeing.medications.first().lastTakenDate != null)

        // Confirmed marks dose taken
        val confirmed = tools["mark_medication_taken"]!!.execute(
            mapOf("medication_name" to "Morning Blood Pressure Tablet", "confirmed" to true)
        )
        assertTrue(confirmed!!.success)
        assertNotNull(vm.uiState.value.wellbeing.medications.first().lastTakenDate)
    }

    @Test
    fun wellbeingAndReminderTools_recordMoodSleepWaterBreathingAndReminders() = runBlocking {
        val vm = createVm()
        var wellbeingOpened = false
        val handler = AssistantToolHandler(
            saathiViewModel = vm,
            onDialPhone = {},
            onNavigateToContacts = {},
            onNavigateToWellbeing = { wellbeingOpened = true },
            onNavigateToDigitalGuard = {},
            onNavigateToSos = {},
            onUiFeedback = { _, _, _ -> }
        )
        val tools = handler.buildClientTools()

        val moodRes = tools["record_mood_checkin"]!!.execute(mapOf("mood" to "Lonely"))
        assertTrue(moodRes!!.success)
        assertEquals("Lonely", vm.uiState.value.wellbeing.moodHistory.first().mood)

        val sleepRes = tools["record_sleep_log"]!!.execute(
            mapOf("quality" to "Poor", "hours_slept" to 4.5)
        )
        assertTrue(sleepRes!!.success)
        assertEquals("Poor", vm.uiState.value.wellbeing.sleepHistory.first().quality)

        val waterRes = tools["record_water_intake"]!!.execute(mapOf("glasses" to 2))
        assertTrue(waterRes!!.success)
        assertEquals(2, vm.uiState.value.wellbeing.waterGlassesToday)

        val breathRes = tools["start_breathing_exercise"]!!.execute(emptyMap())
        assertTrue(breathRes!!.success)
        assertTrue(wellbeingOpened)
        assertEquals(WellbeingExerciseType.BREATHING, vm.uiState.value.wellbeing.activeExercise)

        // Reminder confirmation gate -> create -> update -> cancel
        val remAsk = tools["create_reminder"]!!.execute(
            mapOf("title" to "Take medicine", "time_label" to "8:00 PM", "confirmed" to false)
        )
        assertTrue(remAsk!!.result!!.contains("\"requiresConfirmation\":true"))
        assertTrue(vm.uiState.value.wellbeing.reminders.isEmpty())

        val remSaved = tools["create_reminder"]!!.execute(
            mapOf("title" to "Take medicine", "time_label" to "8:00 PM", "confirmed" to true)
        )
        assertTrue(remSaved!!.success)
        assertEquals(1, vm.uiState.value.wellbeing.reminders.size)

        val remCancelled = tools["manage_reminder"]!!.execute(
            mapOf("reminder_title_or_id" to "Take medicine", "action" to "cancel", "confirmed" to true)
        )
        assertTrue(remCancelled!!.success)
        assertTrue(vm.uiState.value.wellbeing.reminders.isEmpty())
    }

    @Test
    fun familyCallAndSosTools_requireCallConfirmationAndRouteSosOffline() = runBlocking {
        val son = CloseContact("c1", "Aarav", "+91 98450 11234", ContactRelationship.SON)
        val vm = createVm(listOf(son))
        var dialed: CloseContact? = null
        var sosOpened = false

        val handler = AssistantToolHandler(
            saathiViewModel = vm,
            onDialPhone = { dialed = it },
            onNavigateToContacts = {},
            onNavigateToWellbeing = {},
            onNavigateToDigitalGuard = {},
            onNavigateToSos = { sosOpened = true },
            onUiFeedback = { _, _, _ -> }
        )
        val tools = handler.buildClientTools()

        // Unconfirmed call must ask first and not dial
        val unconfirmed = tools["initiate_family_call"]!!.execute(
            mapOf("contact_name" to "son", "confirmed" to false)
        )
        assertTrue(unconfirmed!!.result!!.contains("\"requiresConfirmation\":true"))
        assertEquals(null, dialed)

        // Confirmed call dials contact
        val confirmed = tools["initiate_family_call"]!!.execute(
            mapOf("contact_name" to "Aarav", "confirmed" to true)
        )
        assertTrue(confirmed!!.success)
        assertEquals(son, dialed)

        // Multilingual offline/quota fallback for SOS and Medication
        val mlMedReply = handler.handleOfflineOrFallbackMessage("എന്റെ മരുന്ന് കഴിച്ചോ?", AppLanguage.MALAYALAM)
        assertTrue(mlMedReply.contains("Morning Blood Pressure Tablet"))

        val hiSosReply = handler.handleOfflineOrFallbackMessage("आपातकालीन मदद चाहिए", AppLanguage.HINDI)
        assertTrue(hiSosReply.contains("SOS"))
        assertTrue(sosOpened)
    }
}
