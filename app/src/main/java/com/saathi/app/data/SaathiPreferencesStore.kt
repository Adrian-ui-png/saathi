package com.saathi.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.ElderlyTextSize
import com.saathi.app.model.HomeShortcutOption
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

private val Context.saathiConfigDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "saathi_remote_config_store"
)

interface SaathiPreferencesGateway {
    val configFlow: Flow<RemoteElderlyConfig>
    suspend fun saveConfig(config: RemoteElderlyConfig)
    val homeWallpaperUriFlow: Flow<String?> get() = flowOf(null)
    suspend fun saveHomeWallpaperUri(uri: String?) {}
    val shakeToSosEnabledFlow: Flow<Boolean> get() = flowOf(true)
    suspend fun saveShakeToSosEnabled(enabled: Boolean) {}
}

class DataStoreSaathiPreferences(
    private val context: Context
) : SaathiPreferencesGateway {

    private object Keys {
        val ELDERLY_ID = stringPreferencesKey("elderly_id")
        val ELDERLY_NAME = stringPreferencesKey("elderly_name")
        val HONORIFIC_NAME = stringPreferencesKey("honorific_name")
        val PAIRING_CODE = stringPreferencesKey("pairing_code")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val SIMPLIFIED_MODE = booleanPreferencesKey("simplified_mode")
        val VOICE_ASSISTANT_ENABLED = booleanPreferencesKey("voice_assistant_enabled")
        val ENABLED_SHORTCUTS = stringSetPreferencesKey("enabled_home_shortcuts")
        val SCAM_WARNINGS = booleanPreferencesKey("scam_warnings")
        val DAILY_REMINDER = booleanPreferencesKey("daily_reminder")
        val LOCATION_SHARING = booleanPreferencesKey("location_sharing")
        val SOS_COUNTDOWN_SECS = intPreferencesKey("sos_countdown_secs")
        val LINKED_FAMILY_MEMBERS = stringSetPreferencesKey("linked_family_members")
        val LAST_CHECKIN_DATE = stringPreferencesKey("last_checkin_date")
        val LAST_CHECKIN_TIME = stringPreferencesKey("last_checkin_time")
        val LAST_CHECKIN_AT_MILLIS = longPreferencesKey("last_checkin_at_millis")
        val UPDATED_BY_ROLE = stringPreferencesKey("updated_by_role")
        val UPDATED_AT_MILLIS = longPreferencesKey("updated_at_millis")
        val INTERESTS_LIST = stringPreferencesKey("interests_list_joined")
        val SOCIAL_PREFS = stringPreferencesKey("social_prefs_joined")
        val PREFERRED_ACTIVITY_TIME = stringPreferencesKey("preferred_activity_time")
        val ACTIVITY_PREFERENCE = stringPreferencesKey("activity_preference")
        val ACTIVITY_INTENSITY = stringPreferencesKey("activity_intensity")
        val FAVORITE_ACTIVITIES = stringPreferencesKey("favorite_activities_joined")
        val DISLIKED_ACTIVITIES = stringPreferencesKey("disliked_activities_joined")
        val ACTIVITIES_TO_AVOID = stringPreferencesKey("activities_to_avoid_joined")
        val FAMILY_NOTES = stringPreferencesKey("family_notes")
        val INTERESTS_SETUP_COMPLETED = booleanPreferencesKey("interests_setup_completed")
        val INTERESTS_UPDATED_AT_MILLIS = longPreferencesKey("interests_updated_at_millis")
        val INTERESTS_UPDATED_BY_ROLE = stringPreferencesKey("interests_updated_by_role")
        val HOME_WALLPAPER_URI = stringPreferencesKey("elderly_home_wallpaper_uri")
        val SHAKE_TO_SOS_ENABLED = booleanPreferencesKey("shake_to_sos_enabled")
    }

    private fun decodeDelimitedList(raw: String?): List<String> =
        raw?.split("\u001F")?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()

    private fun encodeDelimitedList(items: List<String>): String =
        items.map { it.replace("\u001F", " ").trim() }.filter { it.isNotBlank() }.joinToString("\u001F")

    override val configFlow: Flow<RemoteElderlyConfig> =
        context.saathiConfigDataStore.data.map { prefs ->
            val shortcutNames = prefs[Keys.ENABLED_SHORTCUTS]
            val shortcuts = if (shortcutNames == null) {
                HomeShortcutOption.defaultAll
            } else {
                shortcutNames.mapNotNull { name ->
                    runCatching { HomeShortcutOption.valueOf(name) }.getOrNull()
                }.toSet()
            }

            RemoteElderlyConfig(
                elderlyId = prefs[Keys.ELDERLY_ID] ?: "",
                elderlyName = prefs[Keys.ELDERLY_NAME] ?: "",
                honorificName = prefs[Keys.HONORIFIC_NAME] ?: "Appa",
                pairingCode = prefs[Keys.PAIRING_CODE] ?: "",
                preferredLanguage = AppLanguage.fromCode(prefs[Keys.PREFERRED_LANGUAGE]),
                textSize = ElderlyTextSize.fromString(prefs[Keys.TEXT_SIZE]),
                simplifiedMode = prefs[Keys.SIMPLIFIED_MODE] ?: false,
                voiceAssistantEnabled = prefs[Keys.VOICE_ASSISTANT_ENABLED] ?: true,
                enabledHomeShortcuts = shortcuts,
                scamLinkWarnings = prefs[Keys.SCAM_WARNINGS] ?: true,
                dailyCheckInReminder = prefs[Keys.DAILY_REMINDER] ?: true,
                locationSharingEnabled = prefs[Keys.LOCATION_SHARING] ?: true,
                sosCountdownSeconds = prefs[Keys.SOS_COUNTDOWN_SECS] ?: 5,
                lastCheckInDate = prefs[Keys.LAST_CHECKIN_DATE],
                lastCheckInTime = prefs[Keys.LAST_CHECKIN_TIME],
                lastCheckInAtMillis = prefs[Keys.LAST_CHECKIN_AT_MILLIS] ?: 0L,
                linkedFamilyMembers = prefs[Keys.LINKED_FAMILY_MEMBERS]?.toList().orEmpty(),
                updatedByRole = prefs[Keys.UPDATED_BY_ROLE]?.let { raw ->
                    runCatching { UserRole.valueOf(raw) }.getOrNull()
                },
                updatedAtMillis = prefs[Keys.UPDATED_AT_MILLIS] ?: 0L,
                interests = decodeDelimitedList(prefs[Keys.INTERESTS_LIST]),
                socialPreferences = decodeDelimitedList(prefs[Keys.SOCIAL_PREFS]),
                preferredActivityTime = prefs[Keys.PREFERRED_ACTIVITY_TIME] ?: "",
                activityPreference = prefs[Keys.ACTIVITY_PREFERENCE] ?: "",
                activityIntensity = prefs[Keys.ACTIVITY_INTENSITY] ?: "",
                favoriteActivities = decodeDelimitedList(prefs[Keys.FAVORITE_ACTIVITIES]),
                dislikedActivities = decodeDelimitedList(prefs[Keys.DISLIKED_ACTIVITIES]),
                activitiesToAvoid = decodeDelimitedList(prefs[Keys.ACTIVITIES_TO_AVOID]),
                familyNotes = prefs[Keys.FAMILY_NOTES] ?: "",
                interestsSetupCompleted = prefs[Keys.INTERESTS_SETUP_COMPLETED] ?: false,
                interestsUpdatedAtMillis = prefs[Keys.INTERESTS_UPDATED_AT_MILLIS] ?: 0L,
                interestsUpdatedByRole = prefs[Keys.INTERESTS_UPDATED_BY_ROLE]?.let { raw ->
                    runCatching { UserRole.valueOf(raw) }.getOrNull()
                }
            )
        }

    override suspend fun saveConfig(config: RemoteElderlyConfig) {
        context.saathiConfigDataStore.edit { prefs ->
            prefs[Keys.ELDERLY_ID] = config.elderlyId
            prefs[Keys.ELDERLY_NAME] = config.elderlyName
            prefs[Keys.HONORIFIC_NAME] = config.honorificName
            prefs[Keys.PAIRING_CODE] = config.pairingCode
            prefs[Keys.PREFERRED_LANGUAGE] = config.preferredLanguage.code
            prefs[Keys.TEXT_SIZE] = config.textSize.name
            prefs[Keys.SIMPLIFIED_MODE] = config.simplifiedMode
            prefs[Keys.VOICE_ASSISTANT_ENABLED] = config.voiceAssistantEnabled
            prefs[Keys.ENABLED_SHORTCUTS] = config.enabledHomeShortcuts.map { it.name }.toSet()
            prefs[Keys.SCAM_WARNINGS] = config.scamLinkWarnings
            prefs[Keys.DAILY_REMINDER] = config.dailyCheckInReminder
            prefs[Keys.LOCATION_SHARING] = config.locationSharingEnabled
            prefs[Keys.SOS_COUNTDOWN_SECS] = config.sosCountdownSeconds
            prefs[Keys.LINKED_FAMILY_MEMBERS] = config.linkedFamilyMembers.toSet()
            if (config.lastCheckInDate != null) {
                prefs[Keys.LAST_CHECKIN_DATE] = config.lastCheckInDate
            } else {
                prefs.remove(Keys.LAST_CHECKIN_DATE)
            }
            if (config.lastCheckInTime != null) {
                prefs[Keys.LAST_CHECKIN_TIME] = config.lastCheckInTime
            } else {
                prefs.remove(Keys.LAST_CHECKIN_TIME)
            }
            prefs[Keys.LAST_CHECKIN_AT_MILLIS] = config.lastCheckInAtMillis
            if (config.updatedByRole != null) {
                prefs[Keys.UPDATED_BY_ROLE] = config.updatedByRole.name
            } else {
                prefs.remove(Keys.UPDATED_BY_ROLE)
            }
            prefs[Keys.UPDATED_AT_MILLIS] = config.updatedAtMillis
            prefs[Keys.INTERESTS_LIST] = encodeDelimitedList(config.interests)
            prefs[Keys.SOCIAL_PREFS] = encodeDelimitedList(config.socialPreferences)
            prefs[Keys.PREFERRED_ACTIVITY_TIME] = config.preferredActivityTime
            prefs[Keys.ACTIVITY_PREFERENCE] = config.activityPreference
            prefs[Keys.ACTIVITY_INTENSITY] = config.activityIntensity
            prefs[Keys.FAVORITE_ACTIVITIES] = encodeDelimitedList(config.favoriteActivities)
            prefs[Keys.DISLIKED_ACTIVITIES] = encodeDelimitedList(config.dislikedActivities)
            prefs[Keys.ACTIVITIES_TO_AVOID] = encodeDelimitedList(config.activitiesToAvoid)
            prefs[Keys.FAMILY_NOTES] = config.familyNotes
            prefs[Keys.INTERESTS_SETUP_COMPLETED] = config.interestsSetupCompleted
            prefs[Keys.INTERESTS_UPDATED_AT_MILLIS] = config.interestsUpdatedAtMillis
            if (config.interestsUpdatedByRole != null) {
                prefs[Keys.INTERESTS_UPDATED_BY_ROLE] = config.interestsUpdatedByRole.name
            } else {
                prefs.remove(Keys.INTERESTS_UPDATED_BY_ROLE)
            }
        }
    }

    override val homeWallpaperUriFlow: Flow<String?> =
        context.saathiConfigDataStore.data.map { prefs ->
            prefs[Keys.HOME_WALLPAPER_URI]?.takeIf { it.isNotBlank() }
        }

    override suspend fun saveHomeWallpaperUri(uri: String?) {
        context.saathiConfigDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(Keys.HOME_WALLPAPER_URI)
            } else {
                prefs[Keys.HOME_WALLPAPER_URI] = uri
            }
        }
    }

    override val shakeToSosEnabledFlow: Flow<Boolean> =
        context.saathiConfigDataStore.data.map { prefs ->
            prefs[Keys.SHAKE_TO_SOS_ENABLED] ?: true
        }

    override suspend fun saveShakeToSosEnabled(enabled: Boolean) {
        context.saathiConfigDataStore.edit { prefs ->
            prefs[Keys.SHAKE_TO_SOS_ENABLED] = enabled
        }
    }
}
