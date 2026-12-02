package com.saathi.app.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.saathi.app.R

enum class InterestCategory(
    val key: String,
    @param:StringRes val labelRes: Int
) {
    GARDENING("gardening", R.string.interest_gardening),
    MUSIC_AND_SINGING("music_and_singing", R.string.interest_music),
    COOKING("cooking", R.string.interest_cooking),
    READING("reading", R.string.interest_reading),
    MOVIES("movies", R.string.interest_movies),
    WALKING("walking", R.string.interest_walking),
    CHESS_AND_PUZZLES("chess_and_puzzles", R.string.interest_chess_puzzles),
    PHOTOGRAPHY("photography", R.string.interest_photography),
    SPORTS("sports", R.string.interest_sports),
    SPIRITUAL_ACTIVITIES("spiritual_activities", R.string.interest_spiritual),
    TEACHING_OTHERS("teaching_others", R.string.interest_teaching),
    STORYTELLING("storytelling", R.string.interest_storytelling),
    FAMILY_TIME("family_time", R.string.interest_family_time),
    TALKING_WITH_PEOPLE("talking_with_people", R.string.interest_talking),
    LEARNING_NEW_THINGS("learning_new_things", R.string.interest_learning),
    ART_AND_CRAFTS("art_and_crafts", R.string.interest_art_crafts),
    NATURE("nature", R.string.interest_nature),
    SOCIAL_ACTIVITIES("social_activities", R.string.interest_social);

    companion object {
        fun fromKey(raw: String?): InterestCategory? =
            entries.firstOrNull {
                it.key.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            }
    }
}

enum class SocialPreferenceOption(
    val key: String,
    @param:StringRes val labelRes: Int
) {
    ENJOYS_NEW_PEOPLE("enjoys_new_people", R.string.social_new_people),
    PREFERS_FAMILY("prefers_family", R.string.social_family),
    ENJOYS_FAMILIAR_NEIGHBORS("enjoys_neighbors", R.string.social_neighbors),
    PREFERS_INDIVIDUAL("prefers_individual", R.string.social_individual),
    MIXED_SOCIAL_INDIVIDUAL("mixed_social_individual", R.string.social_mixed),
    NOT_SURE("not_sure", R.string.social_not_sure);

    companion object {
        fun fromKey(raw: String?): SocialPreferenceOption? =
            entries.firstOrNull {
                it.key.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            }

        /**
         * Keeps combinations logical and avoids contradicting individual-only vs social-open options.
         */
        fun toggleWithCombinationRules(
            current: Set<SocialPreferenceOption>,
            clicked: SocialPreferenceOption
        ): Set<SocialPreferenceOption> {
            if (clicked in current) return current - clicked

            return when (clicked) {
                NOT_SURE -> setOf(NOT_SURE)
                PREFERS_INDIVIDUAL -> (current - NOT_SURE - ENJOYS_NEW_PEOPLE - MIXED_SOCIAL_INDIVIDUAL) + PREFERS_INDIVIDUAL
                ENJOYS_NEW_PEOPLE -> (current - NOT_SURE - PREFERS_INDIVIDUAL) + ENJOYS_NEW_PEOPLE
                MIXED_SOCIAL_INDIVIDUAL -> (current - NOT_SURE - PREFERS_INDIVIDUAL) + MIXED_SOCIAL_INDIVIDUAL
                PREFERS_FAMILY, ENJOYS_FAMILIAR_NEIGHBORS -> (current - NOT_SURE) + clicked
            }
        }
    }
}

enum class PreferredActivityTime(
    val key: String,
    @param:StringRes val labelRes: Int
) {
    UNSPECIFIED("", R.string.pref_not_specified),
    MORNING("morning", R.string.pref_time_morning),
    AFTERNOON("afternoon", R.string.pref_time_afternoon),
    EVENING("evening", R.string.pref_time_evening),
    FLEXIBLE("flexible", R.string.pref_time_flexible);

    companion object {
        fun fromKey(raw: String?): PreferredActivityTime =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: UNSPECIFIED
    }
}

enum class ActivityEnvironmentPreference(
    val key: String,
    @param:StringRes val labelRes: Int
) {
    UNSPECIFIED("", R.string.pref_not_specified),
    MOSTLY_INDOOR("indoor", R.string.pref_env_indoor),
    LIGHT_OUTDOOR("light_outdoor", R.string.pref_env_outdoor),
    BOTH("both", R.string.pref_env_both);

    companion object {
        fun fromKey(raw: String?): ActivityEnvironmentPreference =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: UNSPECIFIED
    }
}

enum class ActivityIntensityPreference(
    val key: String,
    @param:StringRes val labelRes: Int
) {
    UNSPECIFIED("", R.string.pref_not_specified),
    RELAXED("relaxed", R.string.pref_intensity_relaxed),
    LIGHT("light", R.string.pref_intensity_light),
    MODERATELY_ACTIVE("moderately_active", R.string.pref_intensity_moderate),
    NOT_SURE("not_sure", R.string.social_not_sure);

    companion object {
        fun fromKey(raw: String?): ActivityIntensityPreference =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: UNSPECIFIED
    }
}

@Immutable
data class ElderlyInterestsPreferences(
    val interests: List<String> = emptyList(),
    val socialPreferences: List<String> = emptyList(),
    val preferredActivityTime: String = "",
    val activityPreference: String = "",
    val activityIntensity: String = "",
    val favoriteActivities: List<String> = emptyList(),
    val dislikedActivities: List<String> = emptyList(),
    val activitiesToAvoid: List<String> = emptyList(),
    val familyNotes: String = "",
    val interestsSetupCompleted: Boolean = false,
    val interestsUpdatedAtMillis: Long = 0L,
    val interestsUpdatedByRole: UserRole? = null
) {
    val hasAnyContent: Boolean
        get() = interests.isNotEmpty() ||
            socialPreferences.isNotEmpty() ||
            preferredActivityTime.isNotBlank() ||
            activityPreference.isNotBlank() ||
            activityIntensity.isNotBlank() ||
            favoriteActivities.isNotEmpty() ||
            dislikedActivities.isNotEmpty() ||
            activitiesToAvoid.isNotEmpty() ||
            familyNotes.isNotBlank()

    companion object {
        /**
         * Resolves concurrent updates sensibly so Family edits never silently overwrite
         * newer changes Grandpa made directly on his device.
         */
        fun resolveConflictSafeSave(
            latestKnown: ElderlyInterestsPreferences,
            edited: ElderlyInterestsPreferences,
            baseSnapshotUpdatedAtMillis: Long,
            editorRole: UserRole,
            nowMillis: Long = System.currentTimeMillis()
        ): Pair<ElderlyInterestsPreferences, Boolean> {
            val grandpaEditedMoreRecently = editorRole == UserRole.FAMILY &&
                latestKnown.interestsUpdatedByRole == UserRole.SENIOR &&
                latestKnown.interestsUpdatedAtMillis > baseSnapshotUpdatedAtMillis

            val merged = if (grandpaEditedMoreRecently) {
                ElderlyInterestsPreferences(
                    interests = (latestKnown.interests + edited.interests).map { it.trim() }.filter { it.isNotBlank() }.distinct(),
                    socialPreferences = if (latestKnown.socialPreferences.isNotEmpty()) latestKnown.socialPreferences else edited.socialPreferences,
                    preferredActivityTime = latestKnown.preferredActivityTime.ifBlank { edited.preferredActivityTime },
                    activityPreference = latestKnown.activityPreference.ifBlank { edited.activityPreference },
                    activityIntensity = latestKnown.activityIntensity.ifBlank { edited.activityIntensity },
                    favoriteActivities = (latestKnown.favoriteActivities + edited.favoriteActivities).distinct(),
                    dislikedActivities = (latestKnown.dislikedActivities + edited.dislikedActivities).distinct(),
                    activitiesToAvoid = (latestKnown.activitiesToAvoid + edited.activitiesToAvoid).distinct(),
                    familyNotes = edited.familyNotes.trim().ifBlank { latestKnown.familyNotes },
                    interestsSetupCompleted = true,
                    interestsUpdatedAtMillis = nowMillis,
                    interestsUpdatedByRole = editorRole
                )
            } else {
                edited.copy(
                    interests = edited.interests.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(30),
                    socialPreferences = edited.socialPreferences.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(6),
                    favoriteActivities = edited.favoriteActivities.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20),
                    dislikedActivities = edited.dislikedActivities.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20),
                    activitiesToAvoid = edited.activitiesToAvoid.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20),
                    familyNotes = edited.familyNotes.trim().take(400),
                    interestsSetupCompleted = true,
                    interestsUpdatedAtMillis = nowMillis,
                    interestsUpdatedByRole = editorRole
                )
            }
            return merged to grandpaEditedMoreRecently
        }
    }
}

@Immutable
data class DailySparkMission(
    val id: String,
    val title: String,
    val description: String,
    val matchedInterestKey: String? = null,
    val fromFamilyMission: Boolean = false,
    val isGenericFallback: Boolean = false
)

/**
 * Safe offline/fallback Daily Sparks generator honoring Grandpa's selected interests,
 * social comfort level, activity timing/environment/intensity, disliked & avoided items,
 * and mission history without ever inventing facts or assuming physical presence.
 */
object DailySparksEngine {

    private data class CandidateSpark(
        val id: String,
        val interestKey: String?,
        val keywords: List<String>,
        val requiresSocial: Boolean = false,
        val requiresOutdoor: Boolean = false,
        val highIntensity: Boolean = false,
        val textEn: String,
        val textMl: String,
        val textHi: String
    )

    private val curatedCatalog = listOf(
        CandidateSpark(
            id = "spark_gardening_1",
            interestKey = InterestCategory.GARDENING.key,
            keywords = listOf("garden", "plant", "flower", "leaf"),
            textEn = "Spend a few minutes looking after your favourite plant. If someone is around, you could share a simple gardening tip.",
            textMl = "നിങ്ങൾക്ക് ഇഷ്ടമുള്ള ചെടിയെ കുറച്ചുനേരം പരിചരിക്കൂ. വീട്ടിൽ ആരെങ്കിലുമുണ്ടെങ്കിൽ ചെടി വളർത്തുന്ന ഒരു ചെറിയ ടിപ്പ് പങ്കുവെയ്ക്കാം.",
            textHi = "अपने पसंदीदा पौधे की थोड़ी देखभाल करें। अगर घर में कोई पास हो, तो बागवानी से जुड़ा कोई छोटा-सा सुझाव साझा करें।"
        ),
        CandidateSpark(
            id = "spark_music_1",
            interestKey = InterestCategory.MUSIC_AND_SINGING.key,
            keywords = listOf("music", "song", "sing", "melody", "malayalam"),
            textEn = "Listen to one of your favourite songs and enjoy a calm musical moment today.",
            textMl = "നിങ്ങൾക്ക് പ്രിയപ്പെട്ട ഒരു പാട്ട് കേട്ട് മനസ്സിന് സന്തോഷം പകരൂ.",
            textHi = "आज अपना कोई पसंदीदा गाना सुनें और सुकून भरे संगीत का आनंद लें।"
        ),
        CandidateSpark(
            id = "spark_cooking_1",
            interestKey = InterestCategory.COOKING.key,
            keywords = listOf("cook", "recipe", "kitchen", "dish"),
            textEn = "Think of a simple dish you enjoy preparing, or share a favourite recipe tip if someone is at home.",
            textMl = "നിങ്ങൾക്ക് ഇഷ്ടമുള്ള ഒരു ലളിതമായ വിഭവത്തെക്കുറിച്ച് ഓർക്കുക, വീട്ടിൽ ആരെങ്കിലുമുണ്ടെങ്കിൽ അതിന്റെ കൂട്ട് പങ്കുവെയ്ക്കാം.",
            textHi = "अपनी किसी पसंदीदा आसान डिश के बारे में सोचें, या घर में किसी के साथ उसकी रेसिपी साझा करें।"
        ),
        CandidateSpark(
            id = "spark_reading_1",
            interestKey = InterestCategory.READING.key,
            keywords = listOf("read", "book", "article", "story"),
            textEn = "Spend ten peaceful minutes reading a favourite story, article, or book chapter.",
            textMl = "നിങ്ങൾക്ക് ഇഷ്ടമുള്ള ഒരു കഥയോ പുസ്തകത്തിലെ ഒരു അധ്യായമോ പത്ത് മിനിറ്റ് സമാധാനത്തോടെ വായിക്കൂ.",
            textHi = "आज दस मिनट शांति से अपनी कोई पसंदीदा कहानी या किताब का पन्ना पढ़ें।"
        ),
        CandidateSpark(
            id = "spark_walking_1",
            interestKey = InterestCategory.WALKING.key,
            keywords = listOf("walk", "stroll", "fresh air"),
            requiresOutdoor = true,
            textEn = "Enjoy a gentle walk in a comfortable space and take in some fresh air.",
            textMl = "സുഖകരമായ ഒരിടത്ത് കുറച്ചുനേരം പതിയെ നടന്ന് ശുദ്ധവായു ആസ്വദിക്കൂ.",
            textHi = "किसी आरामदायक जगह पर हल्की टहल का आनंद लें और ताज़ी हवा महसूस करें।"
        ),
        CandidateSpark(
            id = "spark_chess_1",
            interestKey = InterestCategory.CHESS_AND_PUZZLES.key,
            keywords = listOf("chess", "puzzle", "crossword", "game"),
            textEn = "Try a relaxing puzzle, word game, or chess move for a few minutes today.",
            textMl = "കുറച്ചുനേരം മനസ്സിന് രസകരമായ ഒരു പസിലോ ചെസ്സ് നീക്കമോ പരീക്ഷിച്ചുനോക്കൂ.",
            textHi = "आज कुछ मिनट कोई पहेली, शब्द खेल या शतरंज की चाल सुलझाकर देखें।"
        ),
        CandidateSpark(
            id = "spark_nature_1",
            interestKey = InterestCategory.NATURE.key,
            keywords = listOf("nature", "bird", "sky", "tree", "breeze"),
            textEn = "Notice the sky, trees, or birds outside for a couple of quiet minutes today.",
            textMl = "ഇന്ന് കുറച്ചുനേരം പുറത്തെ ആകാശത്തെയും മരങ്ങളെയും പക്ഷികളെയും ശാന്തമായി നോക്കിനിൽക്കൂ.",
            textHi = "आज कुछ पल शांत होकर बाहर के आसमान, पेड़ों या पक्षियों को निहारें।"
        ),
        CandidateSpark(
            id = "spark_family_1",
            interestKey = InterestCategory.FAMILY_TIME.key,
            keywords = listOf("family", "grandchild", "call"),
            requiresSocial = true,
            textEn = "Send a warm greeting or have a short chat with someone in the family today.",
            textMl = "ഇന്ന് കുടുംബത്തിലെ ഒരാളോട് സ്നേഹപൂർണ്ണമായ ഒരു സന്ദേശം അയക്കുകയോ കുറച്ചുനേരം സംസാരിക്കുകയോ ചെയ്യൂ.",
            textHi = "आज परिवार के किसी सदस्य से थोड़ी देर प्यार से बात करें या उन्हें प्यारा संदेश भेजें।"
        ),
        CandidateSpark(
            id = "spark_talking_1",
            interestKey = InterestCategory.TALKING_WITH_PEOPLE.key,
            keywords = listOf("talk", "chat", "conversation", "friend", "neighbor"),
            requiresSocial = true,
            textEn = "Have a short, warm chat with someone you know and ask how their day is going.",
            textMl = "നിങ്ങൾക്ക് പരിചയമുള്ള ഒരാളോട് അവരുടെ വിശേഷങ്ങൾ ചോദിച്ച് കുറച്ചുനേരം സൗഹൃദസംഭാഷണം നടത്തൂ.",
            textHi = "अपने किसी परिचित से थोड़ी देर बात करें और पूछें कि उनका दिन कैसा जा रहा है।"
        ),
        CandidateSpark(
            id = "spark_storytelling_1",
            interestKey = InterestCategory.STORYTELLING.key,
            keywords = listOf("story", "memory", "history"),
            textEn = "Recall a happy memory or favourite story from earlier days—maybe jot down a quick note about it.",
            textMl = "പഴയ കാലത്തെ സന്തോഷമുള്ള ഒരു ഓർമ്മയോ പ്രിയപ്പെട്ട കഥയോ ഓർത്തെടുക്കൂ—വേണമെങ്കിൽ ചെറിയൊരു കുറിപ്പായി എഴുതിവെയ്ക്കാം.",
            textHi = "पुराने दिनों की कोई प्यारी याद या पसंदीदा कहानी याद करें—चाहें तो उसका एक छोटा-सा नोट लिखें।"
        ),
        CandidateSpark(
            id = "spark_art_1",
            interestKey = InterestCategory.ART_AND_CRAFTS.key,
            keywords = listOf("art", "craft", "draw", "sketch", "paint"),
            textEn = "Spend ten quiet minutes sketching, writing, or enjoying a favourite creative hobby.",
            textMl = "പത്ത് മിനിറ്റ് ശാന്തമായി വരയ്ക്കാനോ എഴുതാനോ നിങ്ങൾക്ക് ഇഷ്ടമുള്ള ഒരു കലാവിനോദത്തിനോ മാറ്റിവെയ്ക്കൂ.",
            textHi = "दस मिनट शांति से अपनी किसी पसंदीदा रचनात्मक हॉबी, चित्रकारी या लेखन का आनंद लें।"
        ),
        CandidateSpark(
            id = "spark_spiritual_1",
            interestKey = InterestCategory.SPIRITUAL_ACTIVITIES.key,
            keywords = listOf("prayer", "meditate", "spiritual", "calm", "devotion"),
            textEn = "Take five calm minutes for quiet reflection, gratitude, or a peaceful chant you love.",
            textMl = "അഞ്ച് മിനിറ്റ് ശാന്തമായ പ്രാർത്ഥനയ്ക്കും നന്ദിസ്മരണയ്ക്കുമായി മാറ്റിവെയ്ക്കൂ.",
            textHi = "पाँच मिनट शांत मन से प्रार्थना, आभार या अपनी पसंदीदा आध्यात्मिक शांति का अनुभव करें।"
        )
    )

    private val universalSafeSparks = listOf(
        CandidateSpark(
            id = "spark_generic_breath",
            interestKey = null,
            keywords = emptyList(),
            textEn = "Take three slow, relaxing breaths and enjoy a favourite cup of tea or water.",
            textMl = "സാവധാനം മൂന്ന് ദീർഘശ്വാസങ്ങളെടുത്ത് ഇഷ്ടമുള്ള ഒരു കപ്പ് ചായയോ വെള്ളമോ സമാധാനത്തോടെ കുടിക്കൂ.",
            textHi = "तीन धीमी गहरी सांसें लें और अपनी पसंदीदा चाय या पानी का सुकून से आनंद लें।"
        ),
        CandidateSpark(
            id = "spark_generic_hobby",
            interestKey = null,
            keywords = emptyList(),
            textEn = "Spend ten relaxed minutes doing something simple you naturally enjoy today.",
            textMl = "ഇന്ന് പത്ത് മിനിറ്റ് നിങ്ങൾക്ക് സന്തോഷം നൽകുന്ന ലളിതമായ എന്തെങ്കിലും കാര്യം ചെയ്ത് വിശ്രമിക്കൂ.",
            textHi = "आज दस मिनट आराम से कोई ऐसा सरल काम करें जिससे आपको स्वाभाविक खुशी मिले।"
        ),
        CandidateSpark(
            id = "spark_generic_gratitude",
            interestKey = null,
            keywords = emptyList(),
            textEn = "Pause for a moment today to notice one small thing around the home that makes you smile.",
            textMl = "വീട്ടിൽ ചുറ്റും കണ്ട് പുഞ്ചിരി തോന്നുന്ന ചെറിയൊരു കാര്യം ഇന്ന് ശ്രദ്ധിക്കൂ.",
            textHi = "आज घर के आसपास की किसी एक छोटी-सी बात पर ध्यान दें जो आपके चेहरे पर मुस्कान लाए।"
        )
    )

    fun generateMission(
        prefs: ElderlyInterestsPreferences,
        language: AppLanguage,
        recentMissionHistory: List<String> = emptyList(),
        familyAssignedMission: String? = null
    ): DailySparkMission {
        val blockedTerms = (prefs.dislikedActivities + prefs.activitiesToAvoid)
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }

        val assignedClean = familyAssignedMission?.trim().orEmpty()
        if (assignedClean.isNotBlank() &&
            assignedClean !in recentMissionHistory &&
            blockedTerms.none { assignedClean.lowercase().contains(it) }
        ) {
            return DailySparkMission(
                id = "family_assigned_${assignedClean.hashCode()}",
                title = assignedClean,
                description = assignedClean,
                fromFamilyMission = true,
                isGenericFallback = false
            )
        }

        val prefersIndividualOnly = SocialPreferenceOption.PREFERS_INDIVIDUAL.key in prefs.socialPreferences
        val prefersIndoorOnly = ActivityEnvironmentPreference.fromKey(prefs.activityPreference) == ActivityEnvironmentPreference.MOSTLY_INDOOR
        val wantsRelaxedOnly = ActivityIntensityPreference.fromKey(prefs.activityIntensity) == ActivityIntensityPreference.RELAXED

        val allowedCatalog = curatedCatalog.filter { candidate ->
            if (candidate.requiresSocial && prefersIndividualOnly) return@filter false
            if (candidate.requiresOutdoor && prefersIndoorOnly) return@filter false
            if (candidate.highIntensity && wantsRelaxedOnly) return@filter false
            val textLower = candidate.textEn.lowercase()
            blockedTerms.none { blocked ->
                textLower.contains(blocked) ||
                    candidate.interestKey?.contains(blocked) == true ||
                    candidate.keywords.any { it.contains(blocked) || blocked.contains(it) }
            }
        }

        val matchingPreferences = if (prefs.interests.isNotEmpty() || prefs.favoriteActivities.isNotEmpty()) {
            val interestKeys = prefs.interests.toSet()
            val favTerms = (prefs.favoriteActivities + prefs.familyNotes)
                .joinToString(" ")
                .lowercase()
            allowedCatalog.filter { candidate ->
                candidate.interestKey in interestKeys ||
                    candidate.keywords.any { kw -> favTerms.contains(kw) }
            }
        } else {
            emptyList()
        }

        val preferredNonRepeated = matchingPreferences.filterNot { it.id in recentMissionHistory }
        val pool = when {
            preferredNonRepeated.isNotEmpty() -> preferredNonRepeated
            !prefs.interestsSetupCompleted || !prefs.hasAnyContent -> universalSafeSparks
            else -> allowedCatalog.ifEmpty { universalSafeSparks }
        }

        val nonRepeated = pool.filterNot { it.id in recentMissionHistory }
        val chosen = (nonRepeated.ifEmpty { pool }).first()

        val localized = when (language) {
            AppLanguage.MALAYALAM -> chosen.textMl
            AppLanguage.HINDI -> chosen.textHi
            AppLanguage.ENGLISH -> chosen.textEn
        }

        return DailySparkMission(
            id = chosen.id,
            title = localized,
            description = localized,
            matchedInterestKey = chosen.interestKey,
            fromFamilyMission = false,
            isGenericFallback = chosen.interestKey == null
        )
    }
}
