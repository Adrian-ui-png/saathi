package com.saathi.app

import com.saathi.app.model.SafetyVerdict
import com.saathi.app.state.SaathiViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaathiViewModelTest {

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
    fun dailyCheckIn_updatesPulseAndAlerts() {
        val vm = SaathiViewModel()
        assertFalse(vm.uiState.value.hasCheckedInToday)

        vm.completeDailyCheckIn()

        assertTrue(vm.uiState.value.hasCheckedInToday)
        assertTrue(vm.uiState.value.dailyPulseHistory.first().checkedIn)
    }

    @Test
    fun sosTriggerAndMarkSafe_updatesActiveStateAndAlerts() {
        val vm = SaathiViewModel()
        vm.triggerSos()

        assertTrue(vm.uiState.value.isSosActive)
        assertTrue(vm.uiState.value.emergencyAlerts.any { it.isCritical && !it.isResolved })

        vm.markSosSafe()

        assertFalse(vm.uiState.value.isSosActive)
        assertFalse(vm.uiState.value.emergencyAlerts.any { it.isCritical && !it.isResolved })
    }
}
