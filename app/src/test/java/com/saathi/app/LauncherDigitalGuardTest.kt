package com.saathi.app

import com.saathi.app.launcher.LauncherHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LauncherDigitalGuardTest {

    @Test
    fun findMatchingDigitalGuardPackage_prefersDigitalGuardShieldOverGenericMatches() {
        val candidates = listOf(
            "com.saathi.app" to "Saathi",
            "com.example.digitalguard" to "Digital Guard",
            "com.example.shield" to "Digital Guard Shield",
            "com.android.chrome" to "Chrome"
        )
        assertEquals(
            "com.example.shield",
            LauncherHelper.findMatchingDigitalGuardPackage(candidates, ownPackage = "com.saathi.app")
        )
    }

    @Test
    fun findMatchingDigitalGuardPackage_fallsBackToDigitalGuardOrPackageAndIgnoresSelf() {
        val selfOnly = listOf("com.saathi.app" to "Digital Guard")
        assertNull(LauncherHelper.findMatchingDigitalGuardPackage(selfOnly, ownPackage = "com.saathi.app"))

        val generic = listOf("org.custom.dgshield" to "Digital Guard")
        assertEquals(
            "org.custom.dgshield",
            LauncherHelper.findMatchingDigitalGuardPackage(generic, ownPackage = "com.saathi.app")
        )

        val pkgMatch = listOf("com.vendor.digitalguardshield" to "My Guard")
        assertEquals(
            "com.vendor.digitalguardshield",
            LauncherHelper.findMatchingDigitalGuardPackage(pkgMatch, ownPackage = "com.saathi.app")
        )
    }
}
