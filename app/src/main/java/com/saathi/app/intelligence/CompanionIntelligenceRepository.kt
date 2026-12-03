package com.saathi.app.intelligence

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.saathi.app.data.remote.FirebaseBackendClient
import com.saathi.app.data.remote.awaitResult
import com.saathi.app.wellbeing.RecordSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.intelligenceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "saathi_companion_intelligence_store"
)

data class CompanionIntelligenceLocalState(
    val memories: List<SaathiMemoryItem> = emptyList(),
    val privacySettings: PrivacySharingSettings = PrivacySharingSettings(),
    val dailySnapshots: List<DailyWellbeingSnapshot> = emptyList(),
    val dailyReports: List<FamilyDailyReport> = emptyList(),
    val weeklyReports: List<FamilyWeeklyReport> = emptyList(),
    val familyNotifications: List<SaathiFamilyNotification> = emptyList(),
    val notificationPrefs: FamilyNotificationPreferences = FamilyNotificationPreferences()
)

interface CompanionIntelligenceLocalGateway {
    val stateFlow: Flow<CompanionIntelligenceLocalState>
    suspend fun readSnapshot(): CompanionIntelligenceLocalState
    suspend fun saveMemories(memories: List<SaathiMemoryItem>)
    suspend fun savePrivacySettings(settings: PrivacySharingSettings)
    suspend fun saveDailySnapshots(snapshots: List<DailyWellbeingSnapshot>)
    suspend fun saveDailyReports(reports: List<FamilyDailyReport>)
    suspend fun saveWeeklyReports(reports: List<FamilyWeeklyReport>)
    suspend fun saveFamilyNotifications(notifications: List<SaathiFamilyNotification>)
    suspend fun saveNotificationPrefs(prefs: FamilyNotificationPreferences)
}

interface CompanionIntelligenceGateway {
    fun observeMemories(elderlyUid: String): Flow<List<SaathiMemoryItem>>
    fun observePrivacySettings(elderlyUid: String): Flow<PrivacySharingSettings>
    fun observeDailySnapshots(elderlyUid: String): Flow<List<DailyWellbeingSnapshot>>
    fun observeDailyReports(elderlyUid: String): Flow<List<FamilyDailyReport>>
    fun observeWeeklyReports(elderlyUid: String): Flow<List<FamilyWeeklyReport>>
    fun observeFamilyNotifications(elderlyUid: String): Flow<List<SaathiFamilyNotification>>
    fun observeNotificationPrefs(elderlyUid: String): Flow<FamilyNotificationPreferences>

    suspend fun upsertMemory(elderlyUid: String, item: SaathiMemoryItem): Boolean
    suspend fun deleteMemory(elderlyUid: String, memoryId: String): Boolean
    suspend fun savePrivacySettings(elderlyUid: String, settings: PrivacySharingSettings): Boolean
    suspend fun upsertDailySnapshot(elderlyUid: String, snapshot: DailyWellbeingSnapshot): Boolean
    suspend fun upsertDailyReport(elderlyUid: String, report: FamilyDailyReport): Boolean
    suspend fun upsertWeeklyReport(elderlyUid: String, report: FamilyWeeklyReport): Boolean
    suspend fun upsertFamilyNotification(elderlyUid: String, notification: SaathiFamilyNotification): Boolean
    suspend fun markNotificationRead(elderlyUid: String, notificationId: String): Boolean
    suspend fun saveNotificationPrefs(elderlyUid: String, prefs: FamilyNotificationPreferences): Boolean
}

class DataStoreCompanionIntelligenceStore(
    private val context: Context
) : CompanionIntelligenceLocalGateway {

    private object Keys {
        val MEMORIES_JSON = stringPreferencesKey("memories_json")
        val PRIVACY_JSON = stringPreferencesKey("privacy_json")
        val SNAPSHOTS_JSON = stringPreferencesKey("snapshots_json")
        val DAILY_REPORTS_JSON = stringPreferencesKey("daily_reports_json")
        val WEEKLY_REPORTS_JSON = stringPreferencesKey("weekly_reports_json")
        val NOTIFICATIONS_JSON = stringPreferencesKey("notifications_json")
        val NOTIFICATION_PREFS_JSON = stringPreferencesKey("notification_prefs_json")
    }

    override val stateFlow: Flow<CompanionIntelligenceLocalState> =
        context.intelligenceDataStore.data.map(::decodeState)

    override suspend fun readSnapshot(): CompanionIntelligenceLocalState =
        decodeState(context.intelligenceDataStore.data.first())

    override suspend fun saveMemories(memories: List<SaathiMemoryItem>) {
        context.intelligenceDataStore.edit { prefs ->
            prefs[Keys.MEMORIES_JSON] = encodeMemories(memories)
        }
    }

    override suspend fun savePrivacySettings(settings: PrivacySharingSettings) {
        context.intelligenceDataStore.edit { prefs ->
            prefs[Keys.PRIVACY_JSON] = encodePrivacy(settings)
        }
    }

    override suspend fun saveDailySnapshots(snapshots: List<DailyWellbeingSnapshot>) {
        context.intelligenceDataStore.edit { prefs ->
            prefs[Keys.SNAPSHOTS_JSON] = encodeSnapshots(snapshots)
        }
    }

    override suspend fun saveDailyReports(reports: List<FamilyDailyReport>) {
        context.intelligenceDataStore.edit { prefs ->
            prefs[Keys.DAILY_REPORTS_JSON] = encodeDailyReports(reports)
        }
    }

    override suspend fun saveWeeklyReports(reports: List<FamilyWeeklyReport>) {
        context.intelligenceDataStore.edit { prefs ->
            prefs[Keys.WEEKLY_REPORTS_JSON] = encodeWeeklyReports(reports)
        }
    }

    override suspend fun saveFamilyNotifications(notifications: List<SaathiFamilyNotification>) {
        context.intelligenceDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_JSON] = encodeNotifications(notifications)
        }
    }

    override suspend fun saveNotificationPrefs(prefs: FamilyNotificationPreferences) {
        context.intelligenceDataStore.edit { data ->
            data[Keys.NOTIFICATION_PREFS_JSON] = encodeNotificationPrefs(prefs)
        }
    }

    private fun decodeState(prefs: Preferences): CompanionIntelligenceLocalState {
        return CompanionIntelligenceLocalState(
            memories = decodeMemories(prefs[Keys.MEMORIES_JSON]),
            privacySettings = decodePrivacy(prefs[Keys.PRIVACY_JSON]),
            dailySnapshots = decodeSnapshots(prefs[Keys.SNAPSHOTS_JSON]),
            dailyReports = decodeDailyReports(prefs[Keys.DAILY_REPORTS_JSON]),
            weeklyReports = decodeWeeklyReports(prefs[Keys.WEEKLY_REPORTS_JSON]),
            familyNotifications = decodeNotifications(prefs[Keys.NOTIFICATIONS_JSON]),
            notificationPrefs = decodeNotificationPrefs(prefs[Keys.NOTIFICATION_PREFS_JSON])
        )
    }

    private fun encodeMemories(list: List<SaathiMemoryItem>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("elderlyUid", item.elderlyUid)
                    .put("category", item.category.name)
                    .put("topicKey", item.topicKey)
                    .put("fact", item.fact)
                    .put("isConfirmed", item.isConfirmed)
                    .put("isEmotional", item.isEmotional)
                    .put("shareWithFamily", item.shareWithFamily)
                    .put("source", item.source.name)
                    .put("createdAtMillis", item.createdAtMillis)
                    .put("updatedAtMillis", item.updatedAtMillis)
                    .put("lastReferencedAtMillis", item.lastReferencedAtMillis)
            )
        }
        return arr.toString()
    }

    private fun decodeMemories(raw: String?): List<SaathiMemoryItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val fact = obj.optString("fact")
                    if (id.isBlank() || fact.isBlank()) continue
                    add(
                        SaathiMemoryItem(
                            id = id,
                            elderlyUid = obj.optString("elderlyUid"),
                            category = MemoryCategory.fromRaw(obj.optString("category")),
                            topicKey = obj.optString("topicKey"),
                            fact = fact,
                            isConfirmed = obj.optBoolean("isConfirmed", true),
                            isEmotional = obj.optBoolean("isEmotional", false),
                            shareWithFamily = obj.optBoolean("shareWithFamily", false),
                            source = RecordSource.fromRaw(obj.optString("source")),
                            createdAtMillis = obj.optLong("createdAtMillis", 0L),
                            updatedAtMillis = obj.optLong("updatedAtMillis", 0L),
                            lastReferencedAtMillis = obj.optLong("lastReferencedAtMillis", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodePrivacy(settings: PrivacySharingSettings): String = JSONObject()
        .put("shareWellbeingSummary", settings.shareWellbeingSummary)
        .put("shareDailyRoutine", settings.shareDailyRoutine)
        .put("sharePersonalPreferences", settings.sharePersonalPreferences)
        .put("shareImportantConversations", settings.shareImportantConversations)
        .put("shareEmotionalInsights", settings.shareEmotionalInsights)
        .put("updatedAtMillis", settings.updatedAtMillis)
        .toString()

    private fun decodePrivacy(raw: String?): PrivacySharingSettings {
        if (raw.isNullOrBlank()) return PrivacySharingSettings()
        return runCatching {
            val obj = JSONObject(raw)
            PrivacySharingSettings(
                shareWellbeingSummary = obj.optBoolean("shareWellbeingSummary", true),
                shareDailyRoutine = obj.optBoolean("shareDailyRoutine", true),
                sharePersonalPreferences = obj.optBoolean("sharePersonalPreferences", true),
                shareImportantConversations = obj.optBoolean("shareImportantConversations", false),
                shareEmotionalInsights = obj.optBoolean("shareEmotionalInsights", false),
                updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
            )
        }.getOrDefault(PrivacySharingSettings())
    }

    private fun encodeSnapshots(list: List<DailyWellbeingSnapshot>): String {
        val arr = JSONArray()
        list.forEach { snap ->
            arr.put(
                JSONObject()
                    .put("dateIso", snap.dateIso)
                    .put("waterGlasses", snap.waterGlasses)
                    .put("waterGoalGlasses", snap.waterGoalGlasses)
                    .put("breathingMinutes", snap.breathingMinutes)
                    .put("breathingSessions", snap.breathingSessions)
                    .put("meditationMinutes", snap.meditationMinutes)
                    .put("meditationSessions", snap.meditationSessions)
                    .put("medicationsTaken", snap.medicationsTaken)
                    .put("medicationsSkipped", snap.medicationsSkipped)
                    .put("medicationsScheduled", snap.medicationsScheduled)
                    .put("checkedIn", snap.checkedIn)
                    .put("checkInTime", snap.checkInTime ?: "")
                    .put("moodLabels", JSONArray(snap.moodLabels))
                    .put("sleepHours", snap.sleepHours ?: JSONObject.NULL)
                    .put("wakeUpTimeLabel", snap.wakeUpTimeLabel ?: "")
                    .put("completedActivities", JSONArray(snap.completedActivities))
                    .put("updatedAtMillis", snap.updatedAtMillis)
            )
        }
        return arr.toString()
    }

    private fun decodeSnapshots(raw: String?): List<DailyWellbeingSnapshot> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val dateIso = obj.optString("dateIso")
                    if (dateIso.isBlank()) continue
                    add(
                        DailyWellbeingSnapshot(
                            dateIso = dateIso,
                            waterGlasses = obj.optInt("waterGlasses", 0),
                            waterGoalGlasses = obj.optInt("waterGoalGlasses", 8),
                            breathingMinutes = obj.optInt("breathingMinutes", 0),
                            breathingSessions = obj.optInt("breathingSessions", 0),
                            meditationMinutes = obj.optInt("meditationMinutes", 0),
                            meditationSessions = obj.optInt("meditationSessions", 0),
                            medicationsTaken = obj.optInt("medicationsTaken", 0),
                            medicationsSkipped = obj.optInt("medicationsSkipped", 0),
                            medicationsScheduled = obj.optInt("medicationsScheduled", 0),
                            checkedIn = obj.optBoolean("checkedIn", false),
                            checkInTime = obj.optString("checkInTime").takeIf { it.isNotBlank() },
                            moodLabels = jsonArrayToStrings(obj.optJSONArray("moodLabels")),
                            sleepHours = if (obj.isNull("sleepHours")) null else obj.optDouble("sleepHours"),
                            wakeUpTimeLabel = obj.optString("wakeUpTimeLabel").takeIf { it.isNotBlank() },
                            completedActivities = jsonArrayToStrings(obj.optJSONArray("completedActivities")),
                            updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeDailyReports(list: List<FamilyDailyReport>): String {
        val arr = JSONArray()
        list.forEach { report ->
            arr.put(
                JSONObject()
                    .put("dateIso", report.dateIso)
                    .put("hasRecordedActivity", report.hasRecordedActivity)
                    .put("medicationsTaken", report.medicationsTaken)
                    .put("medicationsSkipped", report.medicationsSkipped)
                    .put("medicationsScheduled", report.medicationsScheduled)
                    .put("medicationSummaryText", report.medicationSummaryText)
                    .put("waterGlasses", report.waterGlasses)
                    .put("waterGoalGlasses", report.waterGoalGlasses)
                    .put("breathingSessions", report.breathingSessions)
                    .put("breathingMinutes", report.breathingMinutes)
                    .put("meditationSessions", report.meditationSessions)
                    .put("meditationMinutes", report.meditationMinutes)
                    .put("recordedMoods", JSONArray(report.recordedMoods))
                    .put("completedActivities", JSONArray(report.completedActivities))
                    .put("pendingOrMissedItems", JSONArray(report.pendingOrMissedItems))
                    .put("routineObservation", report.routineObservation)
                    .put("positiveInsights", JSONArray(report.positiveInsights))
                    .put("sharedMemories", JSONArray(report.sharedMemories))
                    .put("generatedAtMillis", report.generatedAtMillis)
            )
        }
        return arr.toString()
    }

    private fun decodeDailyReports(raw: String?): List<FamilyDailyReport> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val dateIso = obj.optString("dateIso")
                    if (dateIso.isBlank()) continue
                    add(
                        FamilyDailyReport(
                            dateIso = dateIso,
                            hasRecordedActivity = obj.optBoolean("hasRecordedActivity", false),
                            medicationsTaken = obj.optInt("medicationsTaken", 0),
                            medicationsSkipped = obj.optInt("medicationsSkipped", 0),
                            medicationsScheduled = obj.optInt("medicationsScheduled", 0),
                            medicationSummaryText = obj.optString("medicationSummaryText"),
                            waterGlasses = obj.optInt("waterGlasses", 0),
                            waterGoalGlasses = obj.optInt("waterGoalGlasses", 8),
                            breathingSessions = obj.optInt("breathingSessions", 0),
                            breathingMinutes = obj.optInt("breathingMinutes", 0),
                            meditationSessions = obj.optInt("meditationSessions", 0),
                            meditationMinutes = obj.optInt("meditationMinutes", 0),
                            recordedMoods = jsonArrayToStrings(obj.optJSONArray("recordedMoods")),
                            completedActivities = jsonArrayToStrings(obj.optJSONArray("completedActivities")),
                            pendingOrMissedItems = jsonArrayToStrings(obj.optJSONArray("pendingOrMissedItems")),
                            routineObservation = obj.optString("routineObservation"),
                            positiveInsights = jsonArrayToStrings(obj.optJSONArray("positiveInsights")),
                            sharedMemories = jsonArrayToStrings(obj.optJSONArray("sharedMemories")),
                            generatedAtMillis = obj.optLong("generatedAtMillis", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeWeeklyReports(list: List<FamilyWeeklyReport>): String {
        val arr = JSONArray()
        list.forEach { report ->
            arr.put(
                JSONObject()
                    .put("weekId", report.weekId)
                    .put("startDateIso", report.startDateIso)
                    .put("endDateIso", report.endDateIso)
                    .put("daysWithRecordedData", report.daysWithRecordedData)
                    .put("moodTrendsSummary", report.moodTrendsSummary)
                    .put("medicationAdherenceSummary", report.medicationAdherenceSummary)
                    .put("waterConsistencySummary", report.waterConsistencySummary)
                    .put("exerciseSummary", report.exerciseSummary)
                    .put("routineChangesSummary", report.routineChangesSummary)
                    .put("positiveImprovements", JSONArray(report.positiveImprovements))
                    .put("familyAttentionNotes", JSONArray(report.familyAttentionNotes))
                    .put("generatedAtMillis", report.generatedAtMillis)
            )
        }
        return arr.toString()
    }

    private fun decodeWeeklyReports(raw: String?): List<FamilyWeeklyReport> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val weekId = obj.optString("weekId")
                    if (weekId.isBlank()) continue
                    add(
                        FamilyWeeklyReport(
                            weekId = weekId,
                            startDateIso = obj.optString("startDateIso"),
                            endDateIso = obj.optString("endDateIso"),
                            daysWithRecordedData = obj.optInt("daysWithRecordedData", 0),
                            moodTrendsSummary = obj.optString("moodTrendsSummary"),
                            medicationAdherenceSummary = obj.optString("medicationAdherenceSummary"),
                            waterConsistencySummary = obj.optString("waterConsistencySummary"),
                            exerciseSummary = obj.optString("exerciseSummary"),
                            routineChangesSummary = obj.optString("routineChangesSummary"),
                            positiveImprovements = jsonArrayToStrings(obj.optJSONArray("positiveImprovements")),
                            familyAttentionNotes = jsonArrayToStrings(obj.optJSONArray("familyAttentionNotes")),
                            generatedAtMillis = obj.optLong("generatedAtMillis", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeNotifications(list: List<SaathiFamilyNotification>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("category", item.category)
                    .put("title", item.title)
                    .put("message", item.message)
                    .put("dateIso", item.dateIso)
                    .put("isRead", item.isRead)
                    .put("timestampMillis", item.timestampMillis)
            )
        }
        return arr.toString()
    }

    private fun decodeNotifications(raw: String?): List<SaathiFamilyNotification> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val title = obj.optString("title")
                    if (id.isBlank() || title.isBlank()) continue
                    add(
                        SaathiFamilyNotification(
                            id = id,
                            category = obj.optString("category"),
                            title = title,
                            message = obj.optString("message"),
                            dateIso = obj.optString("dateIso"),
                            isRead = obj.optBoolean("isRead", false),
                            timestampMillis = obj.optLong("timestampMillis", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeNotificationPrefs(prefs: FamilyNotificationPreferences): String = JSONObject()
        .put("notifyRepeatedMissedMeds", prefs.notifyRepeatedMissedMeds)
        .put("notifyPersistentMoodShift", prefs.notifyPersistentMoodShift)
        .put("notifyLowWaterHabit", prefs.notifyLowWaterHabit)
        .put("notifyRoutineChanges", prefs.notifyRoutineChanges)
        .put("missedMedThresholdCount", prefs.missedMedThresholdCount)
        .put("lowWaterStreakDays", prefs.lowWaterStreakDays)
        .put("moodShiftStreakCount", prefs.moodShiftStreakCount)
        .put("updatedAtMillis", prefs.updatedAtMillis)
        .toString()

    private fun decodeNotificationPrefs(raw: String?): FamilyNotificationPreferences {
        if (raw.isNullOrBlank()) return FamilyNotificationPreferences()
        return runCatching {
            val obj = JSONObject(raw)
            FamilyNotificationPreferences(
                notifyRepeatedMissedMeds = obj.optBoolean("notifyRepeatedMissedMeds", true),
                notifyPersistentMoodShift = obj.optBoolean("notifyPersistentMoodShift", true),
                notifyLowWaterHabit = obj.optBoolean("notifyLowWaterHabit", true),
                notifyRoutineChanges = obj.optBoolean("notifyRoutineChanges", true),
                missedMedThresholdCount = obj.optInt("missedMedThresholdCount", 2),
                lowWaterStreakDays = obj.optInt("lowWaterStreakDays", 3),
                moodShiftStreakCount = obj.optInt("moodShiftStreakCount", 3),
                updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
            )
        }.getOrDefault(FamilyNotificationPreferences())
    }

    private fun jsonArrayToStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val value = arr.optString(i)
                if (value.isNotBlank()) add(value)
            }
        }
    }
}

class FirebaseCompanionIntelligenceRepository(
    private val backend: FirebaseBackendClient
) : CompanionIntelligenceGateway {

    private fun isCloudUid(uid: String): Boolean =
        uid.isNotBlank() && uid != "default-appa-profile" && !uid.startsWith("local-")

    override fun observeMemories(elderlyUid: String): Flow<List<SaathiMemoryItem>> {
        val db = backend.firestore ?: return emptyFlow()
        if (!isCloudUid(elderlyUid)) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("memories")
                .orderBy("updatedAtMillis", Query.Direction.DESCENDING)
                .limit(120)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val items = snapshot.documents.mapNotNull { doc ->
                        val fact = doc.getString("fact") ?: return@mapNotNull null
                        SaathiMemoryItem(
                            id = doc.id,
                            elderlyUid = doc.getString("elderlyUid") ?: elderlyUid,
                            category = MemoryCategory.fromRaw(doc.getString("category")),
                            topicKey = doc.getString("topicKey") ?: "",
                            fact = fact,
                            isConfirmed = doc.getBoolean("isConfirmed") ?: true,
                            isEmotional = doc.getBoolean("isEmotional") ?: false,
                            shareWithFamily = doc.getBoolean("shareWithFamily") ?: false,
                            source = RecordSource.fromRaw(doc.getString("source")),
                            createdAtMillis = doc.getLong("createdAtMillis") ?: 0L,
                            updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L,
                            lastReferencedAtMillis = doc.getLong("lastReferencedAtMillis") ?: 0L
                        )
                    }
                    trySend(items)
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observePrivacySettings(elderlyUid: String): Flow<PrivacySharingSettings> {
        val db = backend.firestore ?: return emptyFlow()
        if (!isCloudUid(elderlyUid)) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("privacySettings")
                .document("default")
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                    trySend(
                        PrivacySharingSettings(
                            shareWellbeingSummary = snapshot.getBoolean("shareWellbeingSummary") ?: true,
                            shareDailyRoutine = snapshot.getBoolean("shareDailyRoutine") ?: true,
                            sharePersonalPreferences = snapshot.getBoolean("sharePersonalPreferences") ?: true,
                            shareImportantConversations = snapshot.getBoolean("shareImportantConversations") ?: false,
                            shareEmotionalInsights = snapshot.getBoolean("shareEmotionalInsights") ?: false,
                            updatedAtMillis = snapshot.getLong("updatedAtMillis") ?: 0L
                        )
                    )
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observeDailySnapshots(elderlyUid: String): Flow<List<DailyWellbeingSnapshot>> {
        val db = backend.firestore ?: return emptyFlow()
        if (!isCloudUid(elderlyUid)) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("wellbeingDaily")
                .orderBy("dateIso", Query.Direction.DESCENDING)
                .limit(30)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val items = snapshot.documents.mapNotNull { doc ->
                        val dateIso = doc.getString("dateIso") ?: doc.id
                        if (dateIso.isBlank()) return@mapNotNull null
                        DailyWellbeingSnapshot(
                            dateIso = dateIso,
                            waterGlasses = (doc.getLong("waterGlasses") ?: 0L).toInt(),
                            waterGoalGlasses = (doc.getLong("waterGoalGlasses") ?: 8L).toInt(),
                            breathingMinutes = (doc.getLong("breathingMinutes") ?: 0L).toInt(),
                            breathingSessions = (doc.getLong("breathingSessions") ?: 0L).toInt(),
                            meditationMinutes = (doc.getLong("meditationMinutes") ?: 0L).toInt(),
                            meditationSessions = (doc.getLong("meditationSessions") ?: 0L).toInt(),
                            medicationsTaken = (doc.getLong("medicationsTaken") ?: 0L).toInt(),
                            medicationsSkipped = (doc.getLong("medicationsSkipped") ?: 0L).toInt(),
                            medicationsScheduled = (doc.getLong("medicationsScheduled") ?: 0L).toInt(),
                            checkedIn = doc.getBoolean("checkedIn") ?: false,
                            checkInTime = doc.getString("checkInTime")?.takeIf { it.isNotBlank() },
                            moodLabels = stringList(doc.get("moodLabels")),
                            sleepHours = doc.getDouble("sleepHours"),
                            wakeUpTimeLabel = doc.getString("wakeUpTimeLabel")?.takeIf { it.isNotBlank() },
                            completedActivities = stringList(doc.get("completedActivities")),
                            updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
                        )
                    }
                    trySend(items)
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observeDailyReports(elderlyUid: String): Flow<List<FamilyDailyReport>> {
        val db = backend.firestore ?: return emptyFlow()
        if (!isCloudUid(elderlyUid)) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("dailyReports")
                .orderBy("dateIso", Query.Direction.DESCENDING)
                .limit(14)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val items = snapshot.documents.mapNotNull { doc ->
                        val dateIso = doc.getString("dateIso") ?: doc.id
                        if (dateIso.isBlank()) return@mapNotNull null
                        FamilyDailyReport(
                            dateIso = dateIso,
                            hasRecordedActivity = doc.getBoolean("hasRecordedActivity") ?: false,
                            medicationsTaken = (doc.getLong("medicationsTaken") ?: 0L).toInt(),
                            medicationsSkipped = (doc.getLong("medicationsSkipped") ?: 0L).toInt(),
                            medicationsScheduled = (doc.getLong("medicationsScheduled") ?: 0L).toInt(),
                            medicationSummaryText = doc.getString("medicationSummaryText") ?: "",
                            waterGlasses = (doc.getLong("waterGlasses") ?: 0L).toInt(),
                            waterGoalGlasses = (doc.getLong("waterGoalGlasses") ?: 8L).toInt(),
                            breathingSessions = (doc.getLong("breathingSessions") ?: 0L).toInt(),
                            breathingMinutes = (doc.getLong("breathingMinutes") ?: 0L).toInt(),
                            meditationSessions = (doc.getLong("meditationSessions") ?: 0L).toInt(),
                            meditationMinutes = (doc.getLong("meditationMinutes") ?: 0L).toInt(),
                            recordedMoods = stringList(doc.get("recordedMoods")),
                            completedActivities = stringList(doc.get("completedActivities")),
                            pendingOrMissedItems = stringList(doc.get("pendingOrMissedItems")),
                            routineObservation = doc.getString("routineObservation") ?: "",
                            positiveInsights = stringList(doc.get("positiveInsights")),
                            sharedMemories = stringList(doc.get("sharedMemories")),
                            generatedAtMillis = doc.getLong("generatedAtMillis") ?: 0L
                        )
                    }
                    trySend(items)
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observeWeeklyReports(elderlyUid: String): Flow<List<FamilyWeeklyReport>> {
        val db = backend.firestore ?: return emptyFlow()
        if (!isCloudUid(elderlyUid)) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("weeklyReports")
                .orderBy("endDateIso", Query.Direction.DESCENDING)
                .limit(8)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val items = snapshot.documents.mapNotNull { doc ->
                        val weekId = doc.getString("weekId") ?: doc.id
                        if (weekId.isBlank()) return@mapNotNull null
                        FamilyWeeklyReport(
                            weekId = weekId,
                            startDateIso = doc.getString("startDateIso") ?: "",
                            endDateIso = doc.getString("endDateIso") ?: "",
                            daysWithRecordedData = (doc.getLong("daysWithRecordedData") ?: 0L).toInt(),
                            moodTrendsSummary = doc.getString("moodTrendsSummary") ?: "",
                            medicationAdherenceSummary = doc.getString("medicationAdherenceSummary") ?: "",
                            waterConsistencySummary = doc.getString("waterConsistencySummary") ?: "",
                            exerciseSummary = doc.getString("exerciseSummary") ?: "",
                            routineChangesSummary = doc.getString("routineChangesSummary") ?: "",
                            positiveImprovements = stringList(doc.get("positiveImprovements")),
                            familyAttentionNotes = stringList(doc.get("familyAttentionNotes")),
                            generatedAtMillis = doc.getLong("generatedAtMillis") ?: 0L
                        )
                    }
                    trySend(items)
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observeFamilyNotifications(elderlyUid: String): Flow<List<SaathiFamilyNotification>> {
        val db = backend.firestore ?: return emptyFlow()
        if (!isCloudUid(elderlyUid)) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("familyNotifications")
                .orderBy("timestampMillis", Query.Direction.DESCENDING)
                .limit(40)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val items = snapshot.documents.mapNotNull { doc ->
                        val title = doc.getString("title") ?: return@mapNotNull null
                        SaathiFamilyNotification(
                            id = doc.id,
                            category = doc.getString("category") ?: "routine_change",
                            title = title,
                            message = doc.getString("message") ?: "",
                            dateIso = doc.getString("dateIso") ?: "",
                            isRead = doc.getBoolean("isRead") ?: false,
                            timestampMillis = doc.getLong("timestampMillis") ?: 0L
                        )
                    }
                    trySend(items)
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observeNotificationPrefs(elderlyUid: String): Flow<FamilyNotificationPreferences> {
        val db = backend.firestore ?: return emptyFlow()
        if (!isCloudUid(elderlyUid)) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("notificationPrefs")
                .document("default")
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                    trySend(
                        FamilyNotificationPreferences(
                            notifyRepeatedMissedMeds = snapshot.getBoolean("notifyRepeatedMissedMeds") ?: true,
                            notifyPersistentMoodShift = snapshot.getBoolean("notifyPersistentMoodShift") ?: true,
                            notifyLowWaterHabit = snapshot.getBoolean("notifyLowWaterHabit") ?: true,
                            notifyRoutineChanges = snapshot.getBoolean("notifyRoutineChanges") ?: true,
                            missedMedThresholdCount = (snapshot.getLong("missedMedThresholdCount") ?: 2L).toInt(),
                            lowWaterStreakDays = (snapshot.getLong("lowWaterStreakDays") ?: 3L).toInt(),
                            moodShiftStreakCount = (snapshot.getLong("moodShiftStreakCount") ?: 3L).toInt(),
                            updatedAtMillis = snapshot.getLong("updatedAtMillis") ?: 0L
                        )
                    )
                }
            awaitClose { reg.remove() }
        }
    }

    override suspend fun upsertMemory(elderlyUid: String, item: SaathiMemoryItem): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid)) return false

        val payload = hashMapOf<String, Any>(
            "elderlyUid" to elderlyUid,
            "category" to item.category.firestoreValue,
            "topicKey" to item.topicKey,
            "fact" to item.fact,
            "isConfirmed" to item.isConfirmed,
            "isEmotional" to item.isEmotional,
            "shareWithFamily" to item.shareWithFamily,
            "source" to item.source.name,
            "createdAtMillis" to item.createdAtMillis,
            "updatedAtMillis" to item.updatedAtMillis,
            "lastReferencedAtMillis" to item.lastReferencedAtMillis
        )
        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("memories")
                .document(item.id)
                .set(payload, SetOptions.merge())
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun deleteMemory(elderlyUid: String, memoryId: String): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid) || memoryId.isBlank()) return false

        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("memories")
                .document(memoryId)
                .delete()
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun savePrivacySettings(elderlyUid: String, settings: PrivacySharingSettings): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid)) return false

        val payload = hashMapOf<String, Any>(
            "shareWellbeingSummary" to settings.shareWellbeingSummary,
            "shareDailyRoutine" to settings.shareDailyRoutine,
            "sharePersonalPreferences" to settings.sharePersonalPreferences,
            "shareImportantConversations" to settings.shareImportantConversations,
            "shareEmotionalInsights" to settings.shareEmotionalInsights,
            "updatedAtMillis" to settings.updatedAtMillis
        )
        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("privacySettings")
                .document("default")
                .set(payload, SetOptions.merge())
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun upsertDailySnapshot(elderlyUid: String, snapshot: DailyWellbeingSnapshot): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid) || snapshot.dateIso.isBlank()) return false

        val payload = hashMapOf<String, Any>(
            "dateIso" to snapshot.dateIso,
            "waterGlasses" to snapshot.waterGlasses,
            "waterGoalGlasses" to snapshot.waterGoalGlasses,
            "breathingMinutes" to snapshot.breathingMinutes,
            "breathingSessions" to snapshot.breathingSessions,
            "meditationMinutes" to snapshot.meditationMinutes,
            "meditationSessions" to snapshot.meditationSessions,
            "medicationsTaken" to snapshot.medicationsTaken,
            "medicationsSkipped" to snapshot.medicationsSkipped,
            "medicationsScheduled" to snapshot.medicationsScheduled,
            "checkedIn" to snapshot.checkedIn,
            "checkInTime" to (snapshot.checkInTime ?: ""),
            "moodLabels" to snapshot.moodLabels,
            "wakeUpTimeLabel" to (snapshot.wakeUpTimeLabel ?: ""),
            "completedActivities" to snapshot.completedActivities,
            "updatedAtMillis" to snapshot.updatedAtMillis
        )
        snapshot.sleepHours?.let { payload["sleepHours"] = it }

        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("wellbeingDaily")
                .document(snapshot.dateIso)
                .set(payload, SetOptions.merge())
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun upsertDailyReport(elderlyUid: String, report: FamilyDailyReport): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid) || report.dateIso.isBlank()) return false

        val payload = hashMapOf<String, Any>(
            "dateIso" to report.dateIso,
            "hasRecordedActivity" to report.hasRecordedActivity,
            "medicationsTaken" to report.medicationsTaken,
            "medicationsSkipped" to report.medicationsSkipped,
            "medicationsScheduled" to report.medicationsScheduled,
            "medicationSummaryText" to report.medicationSummaryText,
            "waterGlasses" to report.waterGlasses,
            "waterGoalGlasses" to report.waterGoalGlasses,
            "breathingSessions" to report.breathingSessions,
            "breathingMinutes" to report.breathingMinutes,
            "meditationSessions" to report.meditationSessions,
            "meditationMinutes" to report.meditationMinutes,
            "recordedMoods" to report.recordedMoods,
            "completedActivities" to report.completedActivities,
            "pendingOrMissedItems" to report.pendingOrMissedItems,
            "routineObservation" to report.routineObservation,
            "positiveInsights" to report.positiveInsights,
            "sharedMemories" to report.sharedMemories,
            "generatedAtMillis" to report.generatedAtMillis
        )
        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("dailyReports")
                .document(report.dateIso)
                .set(payload, SetOptions.merge())
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun upsertWeeklyReport(elderlyUid: String, report: FamilyWeeklyReport): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid) || report.weekId.isBlank()) return false

        val payload = hashMapOf<String, Any>(
            "weekId" to report.weekId,
            "startDateIso" to report.startDateIso,
            "endDateIso" to report.endDateIso,
            "daysWithRecordedData" to report.daysWithRecordedData,
            "moodTrendsSummary" to report.moodTrendsSummary,
            "medicationAdherenceSummary" to report.medicationAdherenceSummary,
            "waterConsistencySummary" to report.waterConsistencySummary,
            "exerciseSummary" to report.exerciseSummary,
            "routineChangesSummary" to report.routineChangesSummary,
            "positiveImprovements" to report.positiveImprovements,
            "familyAttentionNotes" to report.familyAttentionNotes,
            "generatedAtMillis" to report.generatedAtMillis
        )
        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("weeklyReports")
                .document(report.weekId)
                .set(payload, SetOptions.merge())
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun upsertFamilyNotification(
        elderlyUid: String,
        notification: SaathiFamilyNotification
    ): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid) || notification.id.isBlank()) return false

        val payload = hashMapOf<String, Any>(
            "category" to notification.category,
            "title" to notification.title,
            "message" to notification.message,
            "dateIso" to notification.dateIso,
            "isRead" to notification.isRead,
            "timestampMillis" to notification.timestampMillis
        )
        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("familyNotifications")
                .document(notification.id)
                .set(payload, SetOptions.merge())
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun markNotificationRead(elderlyUid: String, notificationId: String): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid) || notificationId.isBlank()) return false

        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("familyNotifications")
                .document(notificationId)
                .set(mapOf("isRead" to true), SetOptions.merge())
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    override suspend fun saveNotificationPrefs(
        elderlyUid: String,
        prefs: FamilyNotificationPreferences
    ): Boolean {
        val db = backend.firestore ?: return false
        if (!isCloudUid(elderlyUid)) return false

        val payload = hashMapOf<String, Any>(
            "notifyRepeatedMissedMeds" to prefs.notifyRepeatedMissedMeds,
            "notifyPersistentMoodShift" to prefs.notifyPersistentMoodShift,
            "notifyLowWaterHabit" to prefs.notifyLowWaterHabit,
            "notifyRoutineChanges" to prefs.notifyRoutineChanges,
            "missedMedThresholdCount" to prefs.missedMedThresholdCount,
            "lowWaterStreakDays" to prefs.lowWaterStreakDays,
            "moodShiftStreakCount" to prefs.moodShiftStreakCount,
            "updatedAtMillis" to prefs.updatedAtMillis
        )
        return runCatching {
            db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("notificationPrefs")
                .document("default")
                .set(payload, SetOptions.merge())
                .awaitResult()
            true
        }.getOrDefault(false)
    }

    private fun stringList(raw: Any?): List<String> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { it?.toString()?.takeIf(String::isNotBlank) }
    }
}
