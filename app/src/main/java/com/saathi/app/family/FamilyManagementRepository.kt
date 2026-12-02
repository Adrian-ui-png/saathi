package com.saathi.app.family

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.saathi.app.data.remote.FirebaseBackendClient
import com.saathi.app.data.remote.awaitResult
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.ElderlyTextSize
import com.saathi.app.model.HomeShortcutOption
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.model.UserRole
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

interface FamilyManagementGateway {
    fun observeLinkedElderlyIds(familyUid: String): Flow<List<String>>
    suspend fun fetchLinkedElderlyProfiles(elderlyIds: List<String>): List<RemoteElderlyConfig>
    suspend fun attachLinkedElderlyId(familyUid: String, elderlyUid: String) {}
}

class FirebaseFamilyManagementRepository(
    private val backend: FirebaseBackendClient
) : FamilyManagementGateway {

    override fun observeLinkedElderlyIds(familyUid: String): Flow<List<String>> {
        val db = backend.firestore ?: return emptyFlow()
        if (familyUid.isBlank() || familyUid.startsWith("local-")) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("users")
                .document(familyUid)
                .addSnapshotListener { snap, err ->
                    if (err != null || snap == null || !snap.exists()) return@addSnapshotListener
                    val ids = (snap.get("linkedElderlyIds") as? List<*>)
                        ?.mapNotNull { it?.toString()?.takeIf { id -> id.isNotBlank() } }
                        .orEmpty()
                    trySend(ids)
                }
            awaitClose { reg.remove() }
        }
    }

    override suspend fun fetchLinkedElderlyProfiles(elderlyIds: List<String>): List<RemoteElderlyConfig> {
        val db = backend.firestore ?: return emptyList()
        return elderlyIds.distinct().mapNotNull { elderlyId ->
            runCatching {
                val snap = db.collection("elderlyProfiles").document(elderlyId).get().awaitResult()
                if (snap.exists()) snap.toRemoteElderlyConfig(elderlyId) else null
            }.getOrNull()
        }
    }

    override suspend fun attachLinkedElderlyId(familyUid: String, elderlyUid: String) {
        val db = backend.firestore ?: return
        if (familyUid.isBlank() || elderlyUid.isBlank()) return
        runCatching {
            db.collection("users")
                .document(familyUid)
                .update("linkedElderlyIds", FieldValue.arrayUnion(elderlyUid))
                .awaitResult()
        }
    }
}

internal fun DocumentSnapshot.toRemoteElderlyConfig(elderlyId: String): RemoteElderlyConfig {
    val shortcutsRaw = (get("homeShortcuts") as? List<*>)
        ?.mapNotNull { item ->
            runCatching { HomeShortcutOption.valueOf(item.toString()) }.getOrNull()
        }?.toSet()
        ?: HomeShortcutOption.defaultAll

    val linkedMembers = (get("linkedFamilyMembers") as? List<*>)
        ?.mapNotNull { it?.toString() }
        .orEmpty()

    fun stringListField(field: String): List<String> =
        (get(field) as? List<*>)?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }.orEmpty()

    return RemoteElderlyConfig(
        elderlyId = elderlyId,
        elderlyName = getString("name") ?: "Parent",
        honorificName = getString("honorificName") ?: "Appa",
        pairingCode = getString("pairingCode") ?: "",
        preferredLanguage = AppLanguage.fromCode(getString("preferredLanguage")),
        textSize = ElderlyTextSize.fromString(getString("textSize")),
        simplifiedMode = getBoolean("simplifiedMode") ?: false,
        voiceAssistantEnabled = getBoolean("voiceAssistantEnabled") ?: true,
        enabledHomeShortcuts = shortcutsRaw,
        scamLinkWarnings = getBoolean("scamLinkWarnings") ?: true,
        dailyCheckInReminder = getBoolean("dailyCheckInReminder") ?: true,
        locationSharingEnabled = getBoolean("locationSharingEnabled") ?: true,
        sosCountdownSeconds = (getLong("sosCountdownSeconds") ?: 5L).toInt(),
        lastLatitude = getDouble("lastLatitude"),
        lastLongitude = getDouble("lastLongitude"),
        lastLocationUrl = getString("lastLocationUrl"),
        lastLocationAddress = getString("lastLocationAddress"),
        lastLocationUpdatedAtMillis = getLong("lastLocationUpdatedAtMillis") ?: 0L,
        locationPingRequestedAtMillis = getLong("locationPingRequestedAtMillis") ?: 0L,
        lastCheckInDate = getString("lastCheckInDate"),
        lastCheckInTime = getString("lastCheckInTime"),
        lastCheckInAtMillis = getLong("lastCheckInAtMillis") ?: 0L,
        linkedFamilyMembers = linkedMembers,
        updatedByRole = getString("updatedByRole")?.let { raw ->
            runCatching { UserRole.valueOf(raw) }.getOrNull()
        },
        updatedAtMillis = getLong("updatedAtMillis") ?: 0L,
        interests = stringListField("interests"),
        socialPreferences = stringListField("socialPreferences"),
        preferredActivityTime = getString("preferredActivityTime") ?: "",
        activityPreference = getString("activityPreference") ?: "",
        activityIntensity = getString("activityIntensity") ?: "",
        favoriteActivities = stringListField("favoriteActivities"),
        dislikedActivities = stringListField("dislikedActivities"),
        activitiesToAvoid = stringListField("activitiesToAvoid"),
        familyNotes = getString("familyNotes") ?: "",
        interestsSetupCompleted = getBoolean("interestsSetupCompleted") ?: false,
        interestsUpdatedAtMillis = getLong("interestsUpdatedAtMillis") ?: 0L,
        interestsUpdatedByRole = getString("interestsUpdatedByRole")?.let { raw ->
            runCatching { UserRole.valueOf(raw) }.getOrNull()
        }
    )
}
