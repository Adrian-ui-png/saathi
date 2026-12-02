package com.saathi.app.emergency

import com.google.firebase.firestore.FieldValue
import com.saathi.app.data.models.EmergencyAlertDocument
import com.saathi.app.data.models.EmergencyRecipientSmsRecord
import com.saathi.app.data.remote.FirebaseBackendClient
import com.saathi.app.data.remote.awaitResult
import com.saathi.app.model.SosLocationState
import com.saathi.app.model.SosRecipientStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

interface EmergencyBackendGateway {
    suspend fun recordEmergencyAlert(
        alertId: String,
        elderlyUid: String,
        locationState: SosLocationState,
        recipientStatuses: List<SosRecipientStatus>
    )

    suspend fun updateEmergencyAlertProgress(
        alertId: String,
        locationState: SosLocationState,
        status: String,
        recipientStatuses: List<SosRecipientStatus>
    )

    suspend fun resolveEmergencyAlert(alertId: String, resolvedByUid: String)

    fun observeEmergencyAlerts(elderlyUid: String): Flow<List<EmergencyAlertDocument>>
}

class FirebaseEmergencyRepository(
    private val backend: FirebaseBackendClient
) : EmergencyBackendGateway {

    override suspend fun recordEmergencyAlert(
        alertId: String,
        elderlyUid: String,
        locationState: SosLocationState,
        recipientStatuses: List<SosRecipientStatus>
    ) {
        val db = backend.firestore ?: return
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return

        val payload = hashMapOf<String, Any>(
            "elderlyUid" to elderlyUid,
            "locationUrl" to (locationState.mapsUrl ?: ""),
            "timestamp" to FieldValue.serverTimestamp(),
            "status" to "active",
            "recipientStatuses" to recipientStatuses.map {
                EmergencyRecipientSmsRecord.fromSosStatus(it).toMap()
            }
        )
        locationState.latitude?.let { payload["latitude"] = it }
        locationState.longitude?.let { payload["longitude"] = it }

        runCatching {
            db.collection("emergencyAlerts").document(alertId).set(payload).awaitResult()
        }
    }

    override suspend fun updateEmergencyAlertProgress(
        alertId: String,
        locationState: SosLocationState,
        status: String,
        recipientStatuses: List<SosRecipientStatus>
    ) {
        val db = backend.firestore ?: return
        if (alertId.isBlank()) return

        val updates = hashMapOf<String, Any>(
            "locationUrl" to (locationState.mapsUrl ?: ""),
            "status" to status,
            "recipientStatuses" to recipientStatuses.map {
                EmergencyRecipientSmsRecord.fromSosStatus(it).toMap()
            },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        locationState.latitude?.let { updates["latitude"] = it }
        locationState.longitude?.let { updates["longitude"] = it }

        runCatching {
            db.collection("emergencyAlerts").document(alertId).update(updates).awaitResult()
        }
    }

    override suspend fun resolveEmergencyAlert(alertId: String, resolvedByUid: String) {
        val db = backend.firestore ?: return
        if (alertId.isBlank()) return

        runCatching {
            db.collection("emergencyAlerts").document(alertId).update(
                mapOf(
                    "status" to "resolved",
                    "resolvedBy" to resolvedByUid,
                    "resolvedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
        }
    }

    override fun observeEmergencyAlerts(elderlyUid: String): Flow<List<EmergencyAlertDocument>> {
        val db = backend.firestore ?: return emptyFlow()
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("emergencyAlerts")
                .whereEqualTo("elderlyUid", elderlyUid)
                .addSnapshotListener { snap, err ->
                    if (err != null || snap == null) return@addSnapshotListener
                    val alerts = snap.documents.map { doc ->
                        val rawRecipients = (doc.get("recipientStatuses") as? List<*>)
                            ?.mapNotNull { EmergencyRecipientSmsRecord.fromMap(it as? Map<*, *>) }
                            .orEmpty()

                        EmergencyAlertDocument(
                            alertId = doc.id,
                            elderlyUid = doc.getString("elderlyUid") ?: elderlyUid,
                            latitude = doc.getDouble("latitude"),
                            longitude = doc.getDouble("longitude"),
                            locationUrl = doc.getString("locationUrl") ?: "",
                            timestampMillis = doc.getTimestamp("timestamp")?.toDate()?.time ?: 0L,
                            status = doc.getString("status") ?: "active",
                            recipientStatuses = rawRecipients
                        )
                    }
                        .sortedByDescending { it.timestampMillis }
                        .take(25)
                    trySend(alerts)
                }
            awaitClose { reg.remove() }
        }
    }
}
