package com.saathi.app.wellbeing

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.wellbeingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "saathi_wellbeing_store"
)

interface WellbeingLocalGateway {
    val stateFlow: Flow<WellbeingState>
    val pendingDeletedReminderIdsFlow: Flow<Set<String>>
    suspend fun readSnapshot(): WellbeingState
    suspend fun readPendingDeletedReminderIds(): Set<String>
    suspend fun saveState(state: WellbeingState)
    suspend fun savePendingDeletedReminderIds(ids: Set<String>)
}

/**
 * Offline-first persistence for Medications, Reminders, Mood, Sleep, Water, and Daily Notes.
 * Ensures offline changes survive restarts and sync safely without duplicates on reconnect.
 */
class DataStoreWellbeingStore(
    private val context: Context
) : WellbeingLocalGateway {

    private object Keys {
        val MEDICATIONS_JSON = stringPreferencesKey("medications_json")
        val REMINDERS_JSON = stringPreferencesKey("reminders_json")
        val MOODS_JSON = stringPreferencesKey("moods_json")
        val SLEEPS_JSON = stringPreferencesKey("sleeps_json")
        val ACTIVITIES_JSON = stringPreferencesKey("activities_json")
        val WATER_DATE = stringPreferencesKey("water_date_iso")
        val WATER_COUNT = intPreferencesKey("water_glasses_today")
        val EXERCISE_DATE = stringPreferencesKey("exercise_date_iso")
        val BREATHING_MINS = intPreferencesKey("breathing_minutes_today")
        val BREATHING_SESSIONS = intPreferencesKey("breathing_sessions_today")
        val MEDITATION_MINS = intPreferencesKey("meditation_minutes_today")
        val MEDITATION_SESSIONS = intPreferencesKey("meditation_sessions_today")
        val PENDING_DELETED_REMINDER_IDS = stringSetPreferencesKey("pending_deleted_reminders")
    }

    override val stateFlow: Flow<WellbeingState> = context.wellbeingDataStore.data.map { prefs ->
        decodeState(prefs)
    }

    override val pendingDeletedReminderIdsFlow: Flow<Set<String>> =
        context.wellbeingDataStore.data.map { prefs ->
            prefs[Keys.PENDING_DELETED_REMINDER_IDS].orEmpty()
        }

    override suspend fun readSnapshot(): WellbeingState =
        decodeState(context.wellbeingDataStore.data.first())

    override suspend fun readPendingDeletedReminderIds(): Set<String> =
        context.wellbeingDataStore.data.first()[Keys.PENDING_DELETED_REMINDER_IDS].orEmpty()

    override suspend fun saveState(state: WellbeingState) {
        context.wellbeingDataStore.edit { prefs ->
            prefs[Keys.MEDICATIONS_JSON] = encodeMedications(state.medications)
            prefs[Keys.REMINDERS_JSON] = encodeReminders(state.reminders)
            prefs[Keys.MOODS_JSON] = encodeMoods(state.moodHistory)
            prefs[Keys.SLEEPS_JSON] = encodeSleeps(state.sleepHistory)
            prefs[Keys.ACTIVITIES_JSON] = encodeActivities(state.activityLogs)
            if (state.waterDateIso != null) prefs[Keys.WATER_DATE] = state.waterDateIso
            prefs[Keys.WATER_COUNT] = state.waterGlassesToday
            if (state.exerciseDateIso != null) prefs[Keys.EXERCISE_DATE] = state.exerciseDateIso
            prefs[Keys.BREATHING_MINS] = state.breathingMinutesToday
            prefs[Keys.BREATHING_SESSIONS] = state.breathingSessionsToday
            prefs[Keys.MEDITATION_MINS] = state.meditationMinutesToday
            prefs[Keys.MEDITATION_SESSIONS] = state.meditationSessionsToday
        }
    }

    override suspend fun savePendingDeletedReminderIds(ids: Set<String>) {
        context.wellbeingDataStore.edit { prefs ->
            prefs[Keys.PENDING_DELETED_REMINDER_IDS] = ids
        }
    }

    private fun decodeState(prefs: Preferences): WellbeingState {
        val medsRaw = prefs[Keys.MEDICATIONS_JSON]
        val meds = if (medsRaw != null) decodeMedications(medsRaw) else emptyList()
        return WellbeingState(
            medications = meds,
            reminders = prefs[Keys.REMINDERS_JSON]?.let(::decodeReminders).orEmpty(),
            moodHistory = prefs[Keys.MOODS_JSON]?.let(::decodeMoods).orEmpty(),
            sleepHistory = prefs[Keys.SLEEPS_JSON]?.let(::decodeSleeps).orEmpty(),
            activityLogs = prefs[Keys.ACTIVITIES_JSON]?.let(::decodeActivities).orEmpty(),
            waterDateIso = prefs[Keys.WATER_DATE],
            waterGlassesToday = prefs[Keys.WATER_COUNT] ?: 0,
            exerciseDateIso = prefs[Keys.EXERCISE_DATE],
            breathingMinutesToday = prefs[Keys.BREATHING_MINS] ?: 0,
            breathingSessionsToday = prefs[Keys.BREATHING_SESSIONS] ?: 0,
            meditationMinutesToday = prefs[Keys.MEDITATION_MINS] ?: 0,
            meditationSessionsToday = prefs[Keys.MEDITATION_SESSIONS] ?: 0
        )
    }

    private fun encodeMedications(list: List<MedicationScheduleItem>): String = JSONArray().apply {
        list.forEach { m ->
            put(
                JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("dosage", m.dosage)
                    put("timeSlotLabel", m.timeSlotLabel)
                    put("instructions", m.instructions)
                    put("lastStatusDate", m.lastStatusDate)
                    put("status", m.status.name)
                    put("takenAtLabel", m.takenAtLabel)
                    put("source", m.source.name)
                    put("pendingSync", m.pendingSync)
                }
            )
        }
    }.toString()

    private fun decodeMedications(raw: String): List<MedicationScheduleItem> =
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                MedicationScheduleItem(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    dosage = o.optString("dosage", "1 tablet"),
                    timeSlotLabel = o.optString("timeSlotLabel", "8:00 AM"),
                    instructions = o.optString("instructions", ""),
                    lastStatusDate = o.optString("lastStatusDate").takeIf { it.isNotBlank() && it != "null" },
                    status = MedicationDoseStatus.fromRaw(o.optString("status")),
                    takenAtLabel = o.optString("takenAtLabel").takeIf { it.isNotBlank() && it != "null" },
                    source = RecordSource.fromRaw(o.optString("source")),
                    pendingSync = o.optBoolean("pendingSync", false)
                )
            }
        }.getOrElse { emptyList() }

    private fun encodeReminders(list: List<SaathiReminder>): String = JSONArray().apply {
        list.forEach { r ->
            put(
                JSONObject().apply {
                    put("id", r.id)
                    put("elderlyUid", r.elderlyUid)
                    put("medicationId", r.medicationId)
                    put("medicationName", r.medicationName)
                    put("dosage", r.dosage)
                    put("title", r.title)
                    put("category", r.category)
                    put("timeLabel", r.timeLabel)
                    put("hour24", r.hour24)
                    put("minute", r.minute)
                    put("dateIso", r.dateIso)
                    put("scheduledTriggerMillis", r.scheduledTriggerMillis)
                    put("timeZoneId", r.timeZoneId)
                    put("recurrence", r.recurrence.name)
                    put("instructions", r.instructions)
                    put("source", r.source.name)
                    put("status", r.status.name)
                    put("statusDateIso", r.statusDateIso)
                    put("notificationScheduled", r.notificationScheduled)
                    put("pendingSync", r.pendingSync)
                    put("createdBy", r.createdBy)
                    put("createdAtMillis", r.createdAtMillis)
                }
            )
        }
    }.toString()

    private fun decodeReminders(raw: String): List<SaathiReminder> =
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                SaathiReminder(
                    id = o.getString("id"),
                    elderlyUid = o.optString("elderlyUid", ""),
                    medicationId = o.optString("medicationId").takeIf { it.isNotBlank() && it != "null" },
                    medicationName = o.optString("medicationName").takeIf { it.isNotBlank() && it != "null" },
                    dosage = o.optString("dosage").takeIf { it.isNotBlank() && it != "null" },
                    title = o.getString("title"),
                    category = o.optString("category", "medication"),
                    timeLabel = o.optString("timeLabel", "8:00 PM"),
                    hour24 = o.optInt("hour24", 20),
                    minute = o.optInt("minute", 0),
                    dateIso = o.optString("dateIso", ""),
                    scheduledTriggerMillis = o.optLong("scheduledTriggerMillis", 0L),
                    timeZoneId = o.optString("timeZoneId").takeIf { it.isNotBlank() }
                        ?: java.time.ZoneId.systemDefault().id,
                    recurrence = ReminderRecurrence.fromRaw(o.optString("recurrence")),
                    instructions = o.optString("instructions", ""),
                    source = RecordSource.fromRaw(o.optString("source")),
                    status = ReminderStatus.fromRaw(o.optString("status")),
                    statusDateIso = o.optString("statusDateIso").takeIf { it.isNotBlank() && it != "null" },
                    notificationScheduled = o.optBoolean("notificationScheduled", false),
                    pendingSync = o.optBoolean("pendingSync", false),
                    createdBy = o.optString("createdBy", "senior"),
                    createdAtMillis = o.optLong("createdAtMillis", 0L)
                )
            }
        }.getOrDefault(emptyList())

    private fun encodeMoods(list: List<WellbeingMoodEntry>): String = JSONArray().apply {
        list.take(30).forEach { e ->
            put(
                JSONObject().apply {
                    put("id", e.id)
                    put("mood", e.mood)
                    put("note", e.note)
                    put("dateIso", e.dateIso)
                    put("timeLabel", e.timeLabel)
                    put("source", e.source.name)
                    put("pendingSync", e.pendingSync)
                    put("timestampMillis", e.timestampMillis)
                }
            )
        }
    }.toString()

    private fun decodeMoods(raw: String): List<WellbeingMoodEntry> =
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                WellbeingMoodEntry(
                    id = o.getString("id"),
                    mood = o.getString("mood"),
                    note = o.optString("note", ""),
                    dateIso = o.optString("dateIso", ""),
                    timeLabel = o.optString("timeLabel", ""),
                    source = RecordSource.fromRaw(o.optString("source")),
                    pendingSync = o.optBoolean("pendingSync", false),
                    timestampMillis = o.optLong("timestampMillis", 0L)
                )
            }
        }.getOrDefault(emptyList())

    private fun encodeSleeps(list: List<WellbeingSleepEntry>): String = JSONArray().apply {
        list.take(30).forEach { e ->
            put(
                JSONObject().apply {
                    put("id", e.id)
                    put("dateIso", e.dateIso)
                    put("quality", e.quality)
                    put("hoursSlept", e.hoursSlept)
                    put("wakeUpTimeLabel", e.wakeUpTimeLabel)
                    put("note", e.note)
                    put("source", e.source.name)
                    put("pendingSync", e.pendingSync)
                    put("timestampMillis", e.timestampMillis)
                }
            )
        }
    }.toString()

    private fun decodeSleeps(raw: String): List<WellbeingSleepEntry> =
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                WellbeingSleepEntry(
                    id = o.getString("id"),
                    dateIso = o.optString("dateIso", ""),
                    quality = o.optString("quality", "Okay"),
                    hoursSlept = o.optDouble("hoursSlept", 7.0),
                    wakeUpTimeLabel = o.optString("wakeUpTimeLabel").takeIf { it.isNotBlank() && it != "null" },
                    note = o.optString("note", ""),
                    source = RecordSource.fromRaw(o.optString("source")),
                    pendingSync = o.optBoolean("pendingSync", false),
                    timestampMillis = o.optLong("timestampMillis", 0L)
                )
            }
        }.getOrDefault(emptyList())

    private fun encodeActivities(list: List<WellbeingActivityEntry>): String = JSONArray().apply {
        list.take(30).forEach { e ->
            put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("note", e.note)
                    put("category", e.category)
                    put("dateIso", e.dateIso)
                    put("timeLabel", e.timeLabel)
                    put("source", e.source.name)
                    put("pendingSync", e.pendingSync)
                    put("timestampMillis", e.timestampMillis)
                }
            )
        }
    }.toString()

    private fun decodeActivities(raw: String): List<WellbeingActivityEntry> =
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                WellbeingActivityEntry(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    note = o.optString("note", ""),
                    category = o.optString("category", "daily_note"),
                    dateIso = o.optString("dateIso", ""),
                    timeLabel = o.optString("timeLabel", ""),
                    source = RecordSource.fromRaw(o.optString("source")),
                    pendingSync = o.optBoolean("pendingSync", false),
                    timestampMillis = o.optLong("timestampMillis", 0L)
                )
            }
        }.getOrDefault(emptyList())
}
