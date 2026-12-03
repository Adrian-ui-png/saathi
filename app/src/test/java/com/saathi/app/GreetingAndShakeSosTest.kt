package com.saathi.app

import com.saathi.app.data.CloseContactsStore
import com.saathi.app.data.SaathiPreferencesGateway
import com.saathi.app.model.CloseContact
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.model.TimeGreetingPeriod
import com.saathi.app.model.TimeGreetingSelector
import com.saathi.app.sos.ShakeDetectorState
import com.saathi.app.state.SaathiViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GreetingAndShakeSosTest {

    private class FakeContactsRepo : CloseContactsStore {
        override val closeContacts: Flow<List<CloseContact>> = MutableStateFlow(emptyList())
        override suspend fun saveContacts(contacts: List<CloseContact>) = Unit
    }

    private class FakePrefsGateway : SaathiPreferencesGateway {
        private val cfg = MutableStateFlow(RemoteElderlyConfig())
        private val shakeFlow = MutableStateFlow(true)
        override val configFlow: Flow<RemoteElderlyConfig> = cfg
        override suspend fun saveConfig(config: RemoteElderlyConfig) {
            cfg.value = config
        }
        override val shakeToSosEnabledFlow: Flow<Boolean> = shakeFlow
        override suspend fun saveShakeToSosEnabled(enabled: Boolean) {
            shakeFlow.value = enabled
        }
    }

    @Test
    fun timeGreetingSelector_mapsDeviceHoursToExpectedPeriods() {
        for (h in 5..11) assertEquals(TimeGreetingPeriod.MORNING, TimeGreetingSelector.periodForHour(h))
        for (h in 12..16) assertEquals(TimeGreetingPeriod.AFTERNOON, TimeGreetingSelector.periodForHour(h))
        for (h in 17..20) assertEquals(TimeGreetingPeriod.EVENING, TimeGreetingSelector.periodForHour(h))
        for (h in listOf(21, 22, 23, 0, 1, 2, 3, 4)) {
            assertEquals(TimeGreetingPeriod.NIGHT, TimeGreetingSelector.periodForHour(h))
        }
    }

    @Test
    fun shakeDetector_ignoresBumpsAndTriggersOnThreeDeliberateShakesWithCooldown() {
        val detector = ShakeDetectorState()

        // Normal resting gravity (1g) & walking (1.5g) never trigger
        assertFalse(detector.onAccelerationSample(0f, 9.81f, 0f, 1_000L))
        assertFalse(detector.onAccelerationSample(0f, 14.7f, 0f, 1_200L))

        // Single accidental bump (~3g) does not trigger
        assertFalse(detector.onAccelerationSample(29.5f, 0f, 0f, 2_000L))

        // Two peaks too far apart reset old peak (> 1,100ms)
        assertFalse(detector.onAccelerationSample(29.5f, 0f, 0f, 3_500L))
        assertFalse(detector.onAccelerationSample(29.5f, 0f, 0f, 3_750L))

        // 3rd deliberate peak (~3g) within window triggers SOS
        assertTrue(detector.onAccelerationSample(29.5f, 0f, 0f, 4_000L))

        // Cooldown prevents double trigger immediately after
        assertFalse(detector.onAccelerationSample(29.5f, 0f, 0f, 4_200L))
        assertFalse(detector.onAccelerationSample(29.5f, 0f, 0f, 4_400L))
        assertFalse(detector.onAccelerationSample(29.5f, 0f, 0f, 4_600L))

        // After 4s cooldown passes, a new deliberate shake triggers again
        assertFalse(detector.onAccelerationSample(29.5f, 0f, 0f, 8_200L))
        assertFalse(detector.onAccelerationSample(29.5f, 0f, 0f, 8_400L))
        assertTrue(detector.onAccelerationSample(29.5f, 0f, 0f, 8_600L))
    }

    @Test
    fun viewModel_togglesAndPersistsShakeToSosSetting() {
        val prefs = FakePrefsGateway()
        val vm = SaathiViewModel(
            contactsStore = FakeContactsRepo(),
            prefsGateway = prefs,
            customScope = kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined),
            ioDispatcher = Dispatchers.Unconfined
        )

        assertTrue(vm.uiState.value.shakeToSosEnabled)
        vm.toggleShakeToSos()
        assertFalse(vm.uiState.value.shakeToSosEnabled)
        vm.toggleShakeToSos()
        assertTrue(vm.uiState.value.shakeToSosEnabled)
    }
}
