package com.saathi.app.family

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.saathi.app.data.remote.FirebaseBackendClient
import com.saathi.app.data.remote.awaitResult
import com.saathi.app.model.FamilyMissionTask
import com.saathi.app.model.FamilyTaskStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

interface FamilyMissionsGateway {
    fun observeMissions(elderlyUid: String): Flow<List<FamilyMissionTask>>
    suspend fun assignMission(elderlyUid: String, task: FamilyMissionTask): Result<FamilyMissionTask>
    suspend fun updateMissionStatus(
        elderlyUid: String,
        missionId: String,
        status: FamilyTaskStatus
    ): Result<Unit>
}

class FirebaseFamilyMissionsRepository(
    private val backend: FirebaseBackendClient
) : FamilyMissionsGateway {

    override fun observeMissions(elderlyUid: String): Flow<List<FamilyMissionTask>> {
        val db = backend.firestore ?: return emptyFlow()
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-") || elderlyUid == "default-appa-profile") {
            return emptyFlow()
        }

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("missions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    val tasks = snapshot.documents.mapNotNull { it.toFamilyMissionTask(elderlyUid) }
                    trySend(tasks)
                }
            awaitClose { reg.remove() }
        }
    }

    override suspend fun assignMission(
        elderlyUid: String,
        task: FamilyMissionTask
    ): Result<FamilyMissionTask> {
        val db = backend.firestore
            ?: return Result.failure(IllegalStateException("Cloud database is not configured."))
        val authUid = backend.auth?.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Please sign in to assign a task."))

        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-") || elderlyUid == "default-appa-profile") {
            return Result.failure(IllegalStateException("Please pair with Grandpa's account before assigning tasks."))
        }

        val docRef = if (task.id.isNotBlank()) {
            db.collection("elderlyProfiles").document(elderlyUid).collection("missions").document(task.id)
        } else {
            db.collection("elderlyProfiles").document(elderlyUid).collection("missions").document()
        }

        val createdMs = System.currentTimeMillis()
        val payload = hashMapOf<String, Any>(
            "title" to task.title.trim(),
            "description" to task.description.trim(),
            "source" to "FAMILY",
            "createdBy" to authUid,
            "status" to FamilyTaskStatus.PENDING.firestoreValue,
            "createdAt" to FieldValue.serverTimestamp(),
            "createdAtMillis" to createdMs,
            "scheduledDate" to task.scheduledDate,
            "scheduledTimeLabel" to task.scheduledTimeLabel
        )

        return runCatching {
            docRef.set(payload).awaitResult()
            task.copy(
                id = docRef.id,
                elderlyUid = elderlyUid,
                createdBy = authUid,
                source = "FAMILY",
                status = FamilyTaskStatus.PENDING,
                createdAtMillis = createdMs
            )
        }
    }

    override suspend fun updateMissionStatus(
        elderlyUid: String,
        missionId: String,
        status: FamilyTaskStatus
    ): Result<Unit> {
        val db = backend.firestore
            ?: return Result.failure(IllegalStateException("Cloud database is not configured."))
        if (backend.auth?.currentUser == null) {
            return Result.failure(IllegalStateException("Please sign in to update tasks."))
        }
        if (elderlyUid.isBlank() || missionId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid task reference."))
        }

        val nowMs = System.currentTimeMillis()
        val updates = hashMapOf<String, Any?>(
            "status" to status.firestoreValue,
            "completedAt" to if (status == FamilyTaskStatus.COMPLETED) FieldValue.serverTimestamp() else null,
            "skippedAt" to if (status == FamilyTaskStatus.SKIPPED) FieldValue.serverTimestamp() else null,
            "completedAtMillis" to if (status == FamilyTaskStatus.COMPLETED) nowMs else null,
            "skippedAtMillis" to if (status == FamilyTaskStatus.SKIPPED) nowMs else null
        )

        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("missions")
                .document(missionId)
                .update(updates)
                .awaitResult()
            Unit
        }
    }
}

private fun DocumentSnapshot.toFamilyMissionTask(elderlyUid: String): FamilyMissionTask? {
    val title = getString("title")?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val createdTs = (get("createdAt") as? Timestamp)?.toDate()?.time
    val completedTs = (get("completedAt") as? Timestamp)?.toDate()?.time
    val skippedTs = (get("skippedAt") as? Timestamp)?.toDate()?.time

    return FamilyMissionTask(
        id = id,
        elderlyUid = elderlyUid,
        title = title,
        description = getString("description").orEmpty(),
        source = getString("source") ?: "FAMILY",
        createdBy = getString("createdBy").orEmpty(),
        status = FamilyTaskStatus.fromRaw(getString("status")),
        createdAtMillis = createdTs ?: getLong("createdAtMillis") ?: 0L,
        scheduledDate = getString("scheduledDate").orEmpty(),
        scheduledTimeLabel = getString("scheduledTimeLabel").orEmpty(),
        completedAtMillis = completedTs ?: getLong("completedAtMillis"),
        skippedAtMillis = skippedTs ?: getLong("skippedAtMillis")
    )
}
