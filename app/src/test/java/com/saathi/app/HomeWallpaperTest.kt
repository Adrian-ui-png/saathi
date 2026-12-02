package com.saathi.app

import com.saathi.app.data.CloseContactsStore
import com.saathi.app.data.SaathiPreferencesGateway
import com.saathi.app.model.CloseContact
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.state.SaathiViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class WallpaperTestContactsStore : CloseContactsStore {
    private val flow = MutableStateFlow<List<CloseContact>>(emptyList())
    override val closeContacts: Flow<List<CloseContact>> = flow
    override suspend fun saveContacts(contacts: List<CloseContact>) {
        flow.value = contacts
    }
}

private class InMemoryWallpaperPrefsGateway(
    initialUri: String? = null
) : SaathiPreferencesGateway {
    private val configState = MutableStateFlow(RemoteElderlyConfig())
    private val wallpaperState = MutableStateFlow(initialUri)

    override val configFlow: Flow<RemoteElderlyConfig> = configState
    override suspend fun saveConfig(config: RemoteElderlyConfig) {
        configState.value = config
    }

    override val homeWallpaperUriFlow: Flow<String?> = wallpaperState
    override suspend fun saveHomeWallpaperUri(uri: String?) {
        wallpaperState.value = uri
    }

    fun currentPersistedWallpaper(): String? = wallpaperState.value
}

class HomeWallpaperTest {

    @Test
    fun setAndRestoreWallpaper_persistsLocallyAcrossAppRestarts() {
        val prefs = InMemoryWallpaperPrefsGateway()
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var copyCount = 0

        val vm1 = SaathiViewModel(
            contactsStore = WallpaperTestContactsStore(),
            prefsGateway = prefs,
            wallpaperCopier = { picked ->
                copyCount++
                "file:///data/user/0/com.saathi.app/files/home_wallpapers/wp_$copyCount.jpg?src=$picked"
            },
            customScope = scope1,
            ioDispatcher = Dispatchers.Unconfined
        )

        var applySucceeded = false
        vm1.setHomeWallpaper("content://media/picker/0/photo1") { ok ->
            applySucceeded = ok
        }

        assertTrue(applySucceeded)
        val expectedUri = "file:///data/user/0/com.saathi.app/files/home_wallpapers/wp_1.jpg?src=content://media/picker/0/photo1"
        assertEquals(expectedUri, vm1.uiState.value.homeWallpaperUri)
        assertEquals(expectedUri, prefs.currentPersistedWallpaper())

        // Simulate closing and reopening the app with a fresh ViewModel reading the same store
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm2 = SaathiViewModel(
            contactsStore = WallpaperTestContactsStore(),
            prefsGateway = prefs,
            customScope = scope2,
            ioDispatcher = Dispatchers.Unconfined
        )

        assertEquals(expectedUri, vm2.uiState.value.homeWallpaperUri)
    }

    @Test
    fun replaceAndResetWallpaper_deletesPreviousLocalFileAndHandlesInvalidInput() {
        val prefs = InMemoryWallpaperPrefsGateway()
        val deletedUris = mutableListOf<String?>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var seq = 0

        val vm = SaathiViewModel(
            contactsStore = WallpaperTestContactsStore(),
            prefsGateway = prefs,
            wallpaperCopier = { picked ->
                if (picked == "content://corrupt") null else {
                    seq++
                    "file:///app/home_wallpapers/wall_$seq.jpg"
                }
            },
            wallpaperDeleter = { deletedUris.add(it) },
            customScope = scope,
            ioDispatcher = Dispatchers.Unconfined
        )

        vm.setHomeWallpaper("content://gallery/first")
        val firstSaved = vm.uiState.value.homeWallpaperUri
        assertEquals("file:///app/home_wallpapers/wall_1.jpg", firstSaved)

        // Corrupt image should fail gracefully without overwriting the current wallpaper
        var corruptOk = true
        vm.setHomeWallpaper("content://corrupt") { corruptOk = it }
        assertFalse(corruptOk)
        assertEquals(firstSaved, vm.uiState.value.homeWallpaperUri)

        // Replacing with a second image cleans up the first stored file
        vm.setHomeWallpaper("content://gallery/second")
        val secondSaved = vm.uiState.value.homeWallpaperUri
        assertEquals("file:///app/home_wallpapers/wall_2.jpg", secondSaved)
        assertEquals(listOf<String?>(firstSaved), deletedUris)

        // Resetting restores default background and removes stored wallpaper
        var resetCalled = false
        vm.clearHomeWallpaper { resetCalled = true }
        assertTrue(resetCalled)
        assertNull(vm.uiState.value.homeWallpaperUri)
        assertNull(prefs.currentPersistedWallpaper())
        assertEquals(listOf<String?>(firstSaved, secondSaved), deletedUris)
    }
}
