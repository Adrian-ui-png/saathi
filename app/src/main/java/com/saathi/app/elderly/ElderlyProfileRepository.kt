package com.saathi.app.elderly

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.saathi.app.data.remote.FirebaseBackendClient
import com.saathi.app.data.remote.awaitResult
import com.saathi.app.family.toRemoteElderlyConfig
import com.saathi.app.model.CloseContact
import com.saathi.app.model.ContactRelationship
import com.saathi.app.model.ElderlyInterestsPreferences
import com.saathi.app.model.EmergencyAlert
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.model.UserRole
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

interface ElderlyProfileGateway {
    fun observeElderlyProfile(elderlyUid: String): Flow<RemoteElderlyConfig>
    fun observeCloseContacts(elderlyUid: String): Flow<List<CloseContact>>
    fun observeProfileAlerts(elderlyUid: String): Flow<List<EmergencyAlert>>
    suspend fun updateSettings(config: RemoteElderlyConfig, updatedBy: UserRole)
    suspend fun updateInterestsPreferences(
        elderlyUid: String,
        preferences: ElderlyInterestsPreferences,
        updatedBy: UserRole
    ): Boolean = false
    suspend fun syncCloseContacts(elderlyUid: String, contacts: List<CloseContact>)
    suspend fun publishLiveLocation(
        elderlyUid: String,
        latitude: Double,
        longitude: Double,
        locationUrl: String,
        address: String
    )
    suspend fun requestLocationPing(elderlyUid: String)
    suspend fun publishDailyCheckIn(
        elderlyUid: String,
        dateIso: String,
        timeLabel: String,
        timestampMillis: Long,
        honorificName: String
    )
    suspend fun publishAssistanceRequest(
        elderlyUid: String,
        senderName: String,
        message: String,
        timestampMillis: Long
    )
    suspend fun resolveProfileAlert(elderlyUid: String, alertId: String)
}

class FirebaseElderlyProfileRepository(
    private val backend: FirebaseBackendClient
) : ElderlyProfileGateway {

    override fun observeElderlyProfile(elderlyUid: String): Flow<RemoteElderlyConfig> {
        val db = backend.firestore ?: return emptyFlow()
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                    trySend(snapshot.toRemoteElderlyConfig(elderlyUid))
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observeCloseContacts(elderlyUid: String): Flow<List<CloseContact>> {
        val db = backend.firestore ?: return emptyFlow()
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("contacts")
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val list = snapshot.documents.mapNotNull { doc ->
                        val name = doc.getString("name") ?: return@mapNotNull null
                        val phone = doc.getString("phoneNumber") ?: return@mapNotNull null
                        CloseContact(
                            id = doc.id,
                            name = name,
                            phone = phone,
                            relationship = ContactRelationship.fromString(doc.getString("relationship")),
                            photoUri = doc.getString("photoUrl") ?: doc.getString("photoUri")
                        )
                    }
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    override suspend fun updateSettings(config: RemoteElderlyConfig, updatedBy: UserRole) {
        val db = backend.firestore ?: return
        if (config.elderlyId.isBlank() || config.elderlyId.startsWith("local-")) return

        val settingsMap = mapOf(
            "preferredLanguage" to config.preferredLanguage.code,
            "textSize" to config.textSize.name,
            "simplifiedMode" to config.simplifiedMode,
            "voiceAssistantEnabled" to config.voiceAssistantEnabled,
            "homeShortcuts" to config.enabledHomeShortcuts.map { it.name },
            "scamLinkWarnings" to config.scamLinkWarnings,
            "dailyCheckInReminder" to config.dailyCheckInReminder,
            "locationSharingEnabled" to config.locationSharingEnabled,
            "sosCountdownSeconds" to config.sosCountdownSeconds
        )

        val directRes = runCatching {
            db.collection("elderlyProfiles")
                .document(config.elderlyId)
                .set(
                    settingsMap + mapOf(
                        "updatedByRole" to updatedBy.name,
                        "updatedAtMillis" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .awaitResult()
        }

        if (directRes.isFailure) {
            runCatching {
                backend.callFunction(
                    "updateElderlyRemoteSettings",
                    mapOf(
                        "elderlyUid" to config.elderlyId,
                        "settings" to settingsMap
                    )
                )
            }
        }
    }

    override suspend fun updateInterestsPreferences(
        elderlyUid: String,
        preferences: ElderlyInterestsPreferences,
        updatedBy: UserRole
    ): Boolean {
        val db = backend.firestore ?: return false
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return false

        val payload = mapOf(
            "interests" to preferences.interests,
            "socialPreferences" to preferences.socialPreferences,
            "preferredActivityTime" to preferences.preferredActivityTime,
            "activityPreference" to preferences.activityPreference,
            "activityIntensity" to preferences.activityIntensity,
            "favoriteActivities" to preferences.favoriteActivities,
            "dislikedActivities" to preferences.dislikedActivities,
            "activitiesToAvoid" to preferences.activitiesToAvoid,
            "familyNotes" to preferences.familyNotes,
            "interestsSetupCompleted" to preferences.interestsSetupCompleted,
            "interestsUpdatedAtMillis" to preferences.interestsUpdatedAtMillis,
            "interestsUpdatedByRole" to updatedBy.name,
            "interestsUpdatedAt" to FieldValue.serverTimestamp(),
            "updatedByRole" to updatedBy.name,
            "updatedAtMillis" to preferences.interestsUpdatedAtMillis,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .set(payload, SetOptions.merge())
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun syncCloseContacts(elderlyUid: String, contacts: List<CloseContact>) {
        val db = backend.firestore ?: return
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return

        runCatching {
            val contactsRef = db.collection("elderlyProfiles").document(elderlyUid).collection("contacts")
            val existing = contactsRef.get().awaitResult().documents.map { it.id }
            val currentIds = contacts.map { it.id }.toSet()

            existing.filter { it !in currentIds }.forEach { removedId ->
                contactsRef.document(removedId).delete().awaitResult()
            }

            contacts.forEach { contact ->
                val data = mutableMapOf<String, Any>(
                    "name" to contact.name,
                    "phoneNumber" to contact.phone,
                    "relationship" to contact.relationship.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!contact.photoUri.isNullOrBlank()) {
                    data["photoUrl"] = contact.photoUri
                }
                contactsRef.document(contact.id).set(data, SetOptions.merge()).awaitResult()
            }
        }
    }

    override suspend fun publishLiveLocation(
        elderlyUid: String,
        latitude: Double,
        longitude: Double,
        locationUrl: String,
        address: String
    ) {
        val db = backend.firestore ?: return
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return

        val now = System.currentTimeMillis()
        runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .set(
                    mapOf(
                        "lastLatitude" to latitude,
                        "lastLongitude" to longitude,
                        "lastLocationUrl" to locationUrl,
                        "lastLocationAddress" to address,
                        "lastLocationUpdatedAtMillis" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .awaitResult()
        }
    }

    override suspend fun requestLocationPing(elderlyUid: String) {
        val db = backend.firestore ?: return
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return

        runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .update(
                    mapOf(
                        "locationPingRequestedAtMillis" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitResult()
        }
    }

    override fun observeProfileAlerts(elderlyUid: String): Flow<List<EmergencyAlert>> {
        val db = backend.firestore ?: return emptyFlow()
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("alerts")
                .orderBy("timestampMillis", Query.Direction.DESCENDING)
                .limit(30)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val formatter = SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault())
                    val alerts = snapshot.documents.mapNotNull { doc ->
                        val title = doc.getString("title") ?: return@mapNotNull null
                        val detail = doc.getString("detail").orEmpty()
                        val tsMillis = doc.getLong("timestampMillis") ?: 0L
                        val resolved = doc.getBoolean("isResolved") ?: false
                        val inferredType = doc.getString("type") ?: when {
                            doc.id.startsWith("assist-") -> "assistance"
                            doc.id.startsWith("checkin-") -> "checkin"
                            else -> "general"
                        }
                        EmergencyAlert(
                            id = doc.id,
                            title = title,
                            detail = detail,
                            timestamp = if (tsMillis > 0L) formatter.format(Date(tsMillis)) else "Just now",
                            isResolved = resolved,
                            isCritical = inferredType == "assistance" && !resolved,
                            type = inferredType,
                            timestampMillis = tsMillis
                        )
                    }
                    trySend(alerts)
                }
            awaitClose { reg.remove() }
        }
    }

    override suspend fun publishDailyCheckIn(
        elderlyUid: String,
        dateIso: String,
        timeLabel: String,
        timestampMillis: Long,
        honorificName: String
    ) {
        val db = backend.firestore ?: return
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return

        val profileRef = db.collection("elderlyProfiles").document(elderlyUid)
        runCatching {
            profileRef.set(
                mapOf(
                    "lastCheckInDate" to dateIso,
                    "lastCheckInTime" to timeLabel,
                    "lastCheckInAtMillis" to timestampMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).awaitResult()
        }
        runCatching {
            profileRef.collection("alerts")
                .document("checkin-$timestampMillis")
                .set(
                    mapOf(
                        "type" to "checkin",
                        "title" to "$honorificName completed Daily Check-in",
                        "detail" to "$honorificName tapped Daily Check-in at $timeLabel.",
                        "timestampMillis" to timestampMillis,
                        "isResolved" to true
                    )
                )
                .awaitResult()
        }
    }

    override suspend fun publishAssistanceRequest(
        elderlyUid: String,
        senderName: String,
        message: String,
        timestampMillis: Long
    ) {
        val db = backend.firestore ?: return
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return

        runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("alerts")
                .document("assist-$timestampMillis")
                .set(
                    mapOf(
                        "type" to "assistance",
                        "title" to "$senderName requested help",
                        "detail" to message,
                        "timestampMillis" to timestampMillis,
                        "isResolved" to false
                    )
                )
                .awaitResult()
        }
    }

    override suspend fun resolveProfileAlert(elderlyUid: String, alertId: String) {
        val db = backend.firestore ?: return
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-") || alertId.isBlank()) return

        runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("alerts")
                .document(alertId)
                .update(
                    mapOf(
                        "isResolved" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitResult()
        }
    }
}
