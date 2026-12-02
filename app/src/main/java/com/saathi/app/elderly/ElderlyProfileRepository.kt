package com.saathi.app.elderly

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.saathi.app.data.remote.FirebaseBackendClient
import com.saathi.app.data.remote.awaitResult
import com.saathi.app.family.toRemoteElderlyConfig
import com.saathi.app.model.CloseContact
import com.saathi.app.model.ContactRelationship
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.model.UserRole
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

interface ElderlyProfileGateway {
    fun observeElderlyProfile(elderlyUid: String): Flow<RemoteElderlyConfig>
    fun observeCloseContacts(elderlyUid: String): Flow<List<CloseContact>>
    suspend fun updateSettings(config: RemoteElderlyConfig, updatedBy: UserRole)
    suspend fun syncCloseContacts(elderlyUid: String, contacts: List<CloseContact>)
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
}
