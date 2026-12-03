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
import java.time.ZoneId
import java.util.Date
import java.util.Locale

interface WellbeingGateway {
    fun observeMedications(elderlyUid: String): Flow<List<MedicationScheduleItem>>
    fun observeReminders(elderlyUid: String): Flow<List<SaathiReminder>>
    fun observeWellbeingLogs(elderlyUid: String): Flow<List<Map<String, Any?>>>
    fun observeDailySummary(elderlyUid: String): Flow<Map<String, Any?>>

    suspend fun upsertMedication(elderlyUid: String, item: MedicationScheduleItem): Boolean
    suspend fun updateMedicationDoseStatus(
        elderlyUid: String,
        medId: String,
        dateIso: String,
        status: MedicationDoseStatus,
        timeLabel: String,
        source: RecordSource
    ): Boolean

    suspend fun upsertReminder(elderlyUid: String, reminder: SaathiReminder): Boolean
    suspend fun deleteReminder(elderlyUid: String, reminderId: String): Boolean
    suspend fun recordMood(elderlyUid: String, entry: WellbeingMoodEntry): Boolean
    suspend fun recordSleep(elderlyUid: String, entry: WellbeingSleepEntry): Boolean
    suspend fun recordActivity(elderlyUid: String, entry: WellbeingActivityEntry): Boolean
    suspend fun updateDailySummary(
        elderlyUid: String,
        dateIso: String,
        waterGlassesToday: Int,
        breathingMinutesToday: Int,
        meditationMinutesToday: Int,
        breathingSessionsToday: Int = 0,
        meditationSessionsToday: Int = 0
    ): Boolean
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
                        val lastStatusDate = doc.getString("lastStatusDate") ?: doc.getString("lastTakenDate")
                        val statusStr = doc.getString("status")
                            ?: if (!doc.getString("lastTakenDate").isNullOrBlank()) MedicationDoseStatus.TAKEN.name else MedicationDoseStatus.UPCOMING.name
                        MedicationScheduleItem(
                            id = doc.id,
                            name = name,
                            dosage = doc.getString("dosage") ?: "1 tablet",
                            timeSlotLabel = doc.getString("timeSlotLabel") ?: "8:00 AM",
                            instructions = doc.getString("instructions") ?: "",
                            lastStatusDate = lastStatusDate,
                            status = MedicationDoseStatus.fromRaw(statusStr),
                            takenAtLabel = doc.getString("takenAtLabel"),
                            source = RecordSource.fromRaw(doc.getString("source")),
                            pendingSync = false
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
                .limit(50)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val list = snapshot.documents.mapNotNull { doc ->
                        val title = doc.getString("title") ?: return@mapNotNull null
                        val legacyActive = doc.getBoolean("isActive") ?: true
                        val status = doc.getString("status")?.let { ReminderStatus.fromRaw(it) }
                            ?: if (legacyActive) ReminderStatus.UPCOMING else ReminderStatus.COMPLETED
                        SaathiReminder(
                            id = doc.id,
                            elderlyUid = doc.getString("elderlyUid") ?: elderlyUid,
                            medicationId = doc.getString("medicationId"),
                            medicationName = doc.getString("medicationName"),
                            dosage = doc.getString("dosage"),
                            title = title,
                            category = doc.getString("category") ?: "routine",
                            timeLabel = doc.getString("timeLabel") ?: "8:00 PM",
                            hour24 = (doc.getLong("hour24") ?: 20L).toInt(),
                            minute = (doc.getLong("minute") ?: 0L).toInt(),
                            dateIso = doc.getString("dateIso") ?: "",
                            scheduledTriggerMillis = doc.getLong("scheduledTriggerMillis") ?: 0L,
                            timeZoneId = doc.getString("timeZoneId") ?: ZoneId.systemDefault().id,
                            recurrence = ReminderRecurrence.fromRaw(doc.getString("recurrence")),
                            instructions = doc.getString("instructions") ?: "",
                            source = RecordSource.fromRaw(doc.getString("source")),
                            status = status,
                            statusDateIso = doc.getString("statusDateIso") ?: doc.getString("completedDate"),
                            notificationScheduled = doc.getBoolean("notificationScheduled") ?: false,
                            pendingSync = false,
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
                .limit(40)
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

    override suspend fun upsertMedication(elderlyUid: String, item: MedicationScheduleItem): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid)) return false

        val data = mutableMapOf<String, Any>(
            "name" to item.name,
            "dosage" to item.dosage,
            "timeSlotLabel" to item.timeSlotLabel,
            "instructions" to item.instructions,
            "status" to item.status.name,
            "source" to item.source.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        item.lastStatusDate?.let { data["lastStatusDate"] = it }
        item.lastTakenDate?.let { data["lastTakenDate"] = it }
        item.takenAtLabel?.let { data["takenAtLabel"] = it }

        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("medications")
                .document(item.id)
                .set(data, SetOptions.merge())
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun updateMedicationDoseStatus(
        elderlyUid: String,
        medId: String,
        dateIso: String,
        status: MedicationDoseStatus,
        timeLabel: String,
        source: RecordSource
    ): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid)) return false

        val updates = mutableMapOf<String, Any>(
            "lastStatusDate" to dateIso,
            "status" to status.name,
            "takenAtLabel" to timeLabel,
            "source" to source.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (status == MedicationDoseStatus.TAKEN) {
            updates["lastTakenDate"] = dateIso
        }

        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("medications")
                .document(medId)
                .set(updates, SetOptions.merge())
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun upsertReminder(elderlyUid: String, reminder: SaathiReminder): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid)) return false

        val data = mutableMapOf<String, Any>(
            "elderlyUid" to (reminder.elderlyUid.ifBlank { elderlyUid }),
            "title" to reminder.title,
            "category" to reminder.category,
            "timeLabel" to reminder.timeLabel,
            "hour24" to reminder.hour24,
            "minute" to reminder.minute,
            "dateIso" to reminder.dateIso,
            "scheduledTriggerMillis" to reminder.scheduledTriggerMillis,
            "timeZoneId" to reminder.timeZoneId,
            "recurrence" to reminder.recurrence.name,
            "instructions" to reminder.instructions,
            "source" to reminder.source.name,
            "status" to reminder.status.name,
            "isActive" to reminder.isActive,
            "notificationScheduled" to reminder.notificationScheduled,
            "createdBy" to reminder.createdBy,
            "createdAtMillis" to reminder.createdAtMillis,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        reminder.medicationId?.let { data["medicationId"] = it }
        reminder.medicationName?.let { data["medicationName"] = it }
        reminder.dosage?.let { data["dosage"] = it }
        reminder.statusDateIso?.let { data["statusDateIso"] = it }

        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("reminders")
                .document(reminder.id)
                .set(data, SetOptions.merge())
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun deleteReminder(elderlyUid: String, reminderId: String): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid)) return false

        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("reminders")
                .document(reminderId)
                .delete()
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun recordMood(elderlyUid: String, entry: WellbeingMoodEntry): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid)) return false

        return runCatching {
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
                        "source" to entry.source.name,
                        "timestampMillis" to entry.timestampMillis
                    )
                )
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun recordSleep(elderlyUid: String, entry: WellbeingSleepEntry): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid)) return false

        val payload = mutableMapOf<String, Any>(
            "type" to "sleep",
            "quality" to entry.quality,
            "hoursSlept" to entry.hoursSlept,
            "note" to entry.note,
            "dateIso" to entry.dateIso,
            "source" to entry.source.name,
            "timeLabel" to SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(entry.timestampMillis)),
            "timestampMillis" to entry.timestampMillis
        )
        entry.wakeUpTimeLabel?.let { payload["wakeUpTimeLabel"] = it }

        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("wellbeingLogs")
                .document(entry.id)
                .set(payload)
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun recordActivity(elderlyUid: String, entry: WellbeingActivityEntry): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid)) return false

        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("wellbeingLogs")
                .document(entry.id)
                .set(
                    mapOf(
                        "type" to "activity",
                        "title" to entry.title,
                        "note" to entry.note,
                        "category" to entry.category,
                        "dateIso" to entry.dateIso,
                        "timeLabel" to entry.timeLabel,
                        "source" to entry.source.name,
                        "timestampMillis" to entry.timestampMillis
                    )
                )
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun updateDailySummary(
        elderlyUid: String,
        dateIso: String,
        waterGlassesToday: Int,
        breathingMinutesToday: Int,
        meditationMinutesToday: Int,
        breathingSessionsToday: Int,
        meditationSessionsToday: Int
    ): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid)) return false

        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("wellbeingSummary")
                .document("today")
                .set(
                    mapOf(
                        "dateIso" to dateIso,
                        "waterGlassesToday" to waterGlassesToday,
                        "breathingMinutesToday" to breathingMinutesToday,
                        "breathingSessionsToday" to breathingSessionsToday,
                        "meditationMinutesToday" to meditationMinutesToday,
                        "meditationSessionsToday" to meditationSessionsToday,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .awaitResult()
            true
        }.getOrDefault(false)
    }
}
