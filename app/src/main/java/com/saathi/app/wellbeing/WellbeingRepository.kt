package com.saathi.app.wellbeing

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.saathi.app.data.remote.FirebaseBackendClient
import com.saathi.app.data.remote.awaitResult
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

interface WellbeingGateway {
    fun observeMedications(elderlyUid: String): Flow<List<MedicationScheduleItem>>
    fun observeReminders(elderlyUid: String): Flow<List<SaathiReminder>>
    fun observeWellbeingLogs(elderlyUid: String): Flow<List<Map<String, Any?>>>
    fun observeDailySummary(elderlyUid: String): Flow<Map<String, Any?>>

    suspend fun upsertMedication(elderlyUid: String, item: MedicationScheduleItem)
    suspend fun markMedicationTaken(elderlyUid: String, medId: String, dateIso: String, timeLabel: String)
    suspend fun upsertReminder(elderlyUid: String, reminder: SaathiReminder)
    suspend fun deleteReminder(elderlyUid: String, reminderId: String)
    suspend fun recordMood(elderlyUid: String, entry: WellbeingMoodEntry)
    suspend fun recordSleep(elderlyUid: String, entry: WellbeingSleepEntry)
    suspend fun updateDailySummary(
        elderlyUid: String,
        dateIso: String,
        waterGlassesToday: Int,
        breathingMinutesToday: Int,
        meditationMinutesToday: Int
    )
}

class FirebaseWellbeingRepository(
    private val backend: FirebaseBackendClient
) : WellbeingGateway {

    private fun isCloudUid(uid: String): Boolean =
        uid.isNotBlank() && uid != "default-appa-profile" && !uid.startsWith("local-")

    override fun observeMedications(elderlyUid: String): Flow<List<MedicationScheduleItem>> {
        val db = backend.firestore ?: return emptyFlow()
        if (!isCloudUid(elderlyUid)) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("medications")
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val list = snapshot.documents.mapNotNull { doc ->
                        val name = doc.getString("name") ?: return@mapNotNull null
                        MedicationScheduleItem(
                            id = doc.id,
                            name = name,
                            dosage = doc.getString("dosage") ?: "1 tablet",
                            timeSlotLabel = doc.getString("timeSlotLabel") ?: "8:00 AM",
                            instructions = doc.getString("instructions") ?: "",
                            lastTakenDate = doc.getString("lastTakenDate"),
                            takenAtLabel = doc.getString("takenAtLabel")
                        )
                    }
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observeReminders(elderlyUid: String): Flow<List<SaathiReminder>> {
        val db = backend.firestore ?: return emptyFlow()
        if (!isCloudUid(elderlyUid)) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("reminders")
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .limit(40)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val list = snapshot.documents.mapNotNull { doc ->
                        val title = doc.getString("title") ?: return@mapNotNull null
                        SaathiReminder(
                            id = doc.id,
                            title = title,
                            category = doc.getString("category") ?: "routine",
                            timeLabel = doc.getString("timeLabel") ?: "8:00 PM",
                            dateIso = doc.getString("dateIso") ?: "",
                            isActive = doc.getBoolean("isActive") ?: true,
                            completedDate = doc.getString("completedDate"),
                            createdBy = doc.getString("createdBy") ?: "senior",
                            createdAtMillis = doc.getLong("createdAtMillis") ?: 0L
                        )
                    }
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observeWellbeingLogs(elderlyUid: String): Flow<List<Map<String, Any?>>> {
        val db = backend.firestore ?: return emptyFlow()
        if (!isCloudUid(elderlyUid)) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("wellbeingLogs")
                .orderBy("timestampMillis", Query.Direction.DESCENDING)
                .limit(30)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val items = snapshot.documents.map { doc ->
                        doc.data.orEmpty() + ("id" to doc.id)
                    }
                    trySend(items)
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observeDailySummary(elderlyUid: String): Flow<Map<String, Any?>> {
        val db = backend.firestore ?: return emptyFlow()
        if (!isCloudUid(elderlyUid)) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("wellbeingSummary")
                .document("today")
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                    trySend(snapshot.data.orEmpty())
                }
            awaitClose { reg.remove() }
        }
    }

    override suspend fun upsertMedication(elderlyUid: String, item: MedicationScheduleItem) {
        val db = backend.firestore ?: return
        if (!isCloudUid(elderlyUid)) return

        val data = mutableMapOf<String, Any>(
            "name" to item.name,
            "dosage" to item.dosage,
            "timeSlotLabel" to item.timeSlotLabel,
            "instructions" to item.instructions,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        item.lastTakenDate?.let { data["lastTakenDate"] = it }
        item.takenAtLabel?.let { data["takenAtLabel"] = it }

        runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("medications")
                .document(item.id)
                .set(data, SetOptions.merge())
                .awaitResult()
        }
    }

    override suspend fun markMedicationTaken(
        elderlyUid: String,
        medId: String,
        dateIso: String,
        timeLabel: String
    ) {
        val db = backend.firestore ?: return
        if (!isCloudUid(elderlyUid)) return

        runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("medications")
                .document(medId)
                .set(
                    mapOf(
                        "lastTakenDate" to dateIso,
                        "takenAtLabel" to timeLabel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .awaitResult()
        }
    }

    override suspend fun upsertReminder(elderlyUid: String, reminder: SaathiReminder) {
        val db = backend.firestore ?: return
        if (!isCloudUid(elderlyUid)) return

        val data = mutableMapOf<String, Any>(
            "title" to reminder.title,
            "category" to reminder.category,
            "timeLabel" to reminder.timeLabel,
            "dateIso" to reminder.dateIso,
            "isActive" to reminder.isActive,
            "createdBy" to reminder.createdBy,
            "createdAtMillis" to reminder.createdAtMillis,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        reminder.completedDate?.let { data["completedDate"] = it }

        runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("reminders")
                .document(reminder.id)
                .set(data, SetOptions.merge())
                .awaitResult()
        }
    }

    override suspend fun deleteReminder(elderlyUid: String, reminderId: String) {
        val db = backend.firestore ?: return
        if (!isCloudUid(elderlyUid)) return

        runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("reminders")
                .document(reminderId)
                .delete()
                .awaitResult()
        }
    }

    override suspend fun recordMood(elderlyUid: String, entry: WellbeingMoodEntry) {
        val db = backend.firestore ?: return
        if (!isCloudUid(elderlyUid)) return

        runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("wellbeingLogs")
                .document(entry.id)
                .set(
                    mapOf(
                        "type" to "mood",
                        "mood" to entry.mood,
                        "note" to entry.note,
                        "dateIso" to entry.dateIso,
                        "timeLabel" to entry.timeLabel,
                        "timestampMillis" to entry.timestampMillis
                    )
                )
                .awaitResult()
        }
    }

    override suspend fun recordSleep(elderlyUid: String, entry: WellbeingSleepEntry) {
        val db = backend.firestore ?: return
        if (!isCloudUid(elderlyUid)) return

        runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("wellbeingLogs")
                .document(entry.id)
                .set(
                    mapOf(
                        "type" to "sleep",
                        "quality" to entry.quality,
                        "hoursSlept" to entry.hoursSlept,
                        "note" to entry.note,
                        "dateIso" to entry.dateIso,
                        "timeLabel" to SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(entry.timestampMillis)),
                        "timestampMillis" to entry.timestampMillis
                    )
                )
                .awaitResult()
        }
    }

    override suspend fun updateDailySummary(
        elderlyUid: String,
        dateIso: String,
        waterGlassesToday: Int,
        breathingMinutesToday: Int,
        meditationMinutesToday: Int
    ) {
        val db = backend.firestore ?: return
        if (!isCloudUid(elderlyUid)) return

        runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("wellbeingSummary")
                .document("today")
                .set(
                    mapOf(
                        "dateIso" to dateIso,
                        "waterGlassesToday" to waterGlassesToday,
                        "breathingMinutesToday" to breathingMinutesToday,
                        "meditationMinutesToday" to meditationMinutesToday,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .awaitResult()
        }
    }
}
