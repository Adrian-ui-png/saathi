package com.saathi.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SportsScore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saathi.app.R
import com.saathi.app.model.ActivityEnvironmentPreference
import com.saathi.app.model.ActivityIntensityPreference
import com.saathi.app.model.ElderlyInterestsPreferences
import com.saathi.app.model.InterestCategory
import com.saathi.app.model.PreferredActivityTime
import com.saathi.app.model.SocialPreferenceOption
import com.saathi.app.model.UserRole
import com.saathi.app.state.SaathiUiState
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.theme.BorderSoft
import com.saathi.app.ui.theme.CardWhite
import com.saathi.app.ui.theme.CreamBackground
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary
import com.saathi.app.ui.theme.WarmSand

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterestsPreferencesScreen(
    state: SaathiUiState,
    editorRole: UserRole,
    isOnboardingMode: Boolean,
    onSavePreferences: (
        prefs: ElderlyInterestsPreferences,
        baseSnapshotTimestampMillis: Long,
        elderlyName: String,
        honorific: String
    ) -> Unit,
    onSkipOnboarding: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.remoteConfig
    val baseSnapshotMillis = remember(cfg.elderlyId) { cfg.interestsUpdatedAtMillis }

    var elderlyNameInput by remember(cfg.elderlyId, cfg.elderlyName) {
        mutableStateOf(cfg.elderlyName)
    }
    var honorificInput by remember(cfg.elderlyId, cfg.honorificName) {
        mutableStateOf(cfg.honorificName)
    }

    var selectedInterests by remember(cfg.elderlyId, cfg.interestsUpdatedAtMillis) {
        mutableStateOf(cfg.interests.mapNotNull { InterestCategory.fromKey(it) }.toSet())
    }
    var selectedSocial by remember(cfg.elderlyId, cfg.interestsUpdatedAtMillis) {
        mutableStateOf(cfg.socialPreferences.mapNotNull { SocialPreferenceOption.fromKey(it) }.toSet())
    }
    var selectedTime by remember(cfg.elderlyId, cfg.interestsUpdatedAtMillis) {
        mutableStateOf(PreferredActivityTime.fromKey(cfg.preferredActivityTime))
    }
    var selectedEnvironment by remember(cfg.elderlyId, cfg.interestsUpdatedAtMillis) {
        mutableStateOf(ActivityEnvironmentPreference.fromKey(cfg.activityPreference))
    }
    var selectedIntensity by remember(cfg.elderlyId, cfg.interestsUpdatedAtMillis) {
        mutableStateOf(ActivityIntensityPreference.fromKey(cfg.activityIntensity))
    }
    var favoritesDraft by remember(cfg.elderlyId, cfg.interestsUpdatedAtMillis) {
        mutableStateOf(cfg.favoriteActivities.joinToString(", "))
    }
    var dislikesDraft by remember(cfg.elderlyId, cfg.interestsUpdatedAtMillis) {
        mutableStateOf(cfg.dislikedActivities.joinToString(", "))
    }
    var avoidDraft by remember(cfg.elderlyId, cfg.interestsUpdatedAtMillis) {
        mutableStateOf(cfg.activitiesToAvoid.joinToString(", "))
    }
    var notesDraft by remember(cfg.elderlyId, cfg.interestsUpdatedAtMillis) {
        mutableStateOf(cfg.familyNotes)
    }

    fun parseCsv(raw: String): List<String> =
        raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()

    fun buildPreferences(): ElderlyInterestsPreferences = ElderlyInterestsPreferences(
        interests = selectedInterests.map { it.key },
        socialPreferences = selectedSocial.map { it.key },
        preferredActivityTime = selectedTime.key,
        activityPreference = selectedEnvironment.key,
        activityIntensity = selectedIntensity.key,
        favoriteActivities = parseCsv(favoritesDraft),
        dislikedActivities = parseCsv(dislikesDraft),
        activitiesToAvoid = parseCsv(avoidDraft),
        familyNotes = notesDraft.trim().take(400),
        interestsSetupCompleted = true,
        interestsUpdatedAtMillis = System.currentTimeMillis(),
        interestsUpdatedByRole = editorRole
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreamBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (!isOnboardingMode) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        tint = TextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(12.dp))
            }

            if (isOnboardingMode) {
                TextButton(onClick = onSkipOnboarding) {
                    Text(
                        text = stringResource(R.string.interests_skip_for_now),
                        color = DeepTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Heading & Friendly Subtitle
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (editorRole == UserRole.SENIOR) {
                        stringResource(R.string.interests_senior_title)
                    } else {
                        stringResource(R.string.interests_onboarding_title)
                    },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
                Text(
                    text = if (editorRole == UserRole.SENIOR) {
                        stringResource(R.string.interests_senior_desc)
                    } else {
                        stringResource(R.string.interests_onboarding_desc)
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary)
                )
            }

            // Step 3 tie-in: Basic Profile check during onboarding or family editing
            if (editorRole == UserRole.FAMILY) {
                SaathiSurfaceCard(
                    containerColor = WarmSand,
                    borderColor = DeepTeal.copy(alpha = 0.16f),
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.interests_basic_profile_heading),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = honorificInput,
                                onValueChange = { honorificInput = it },
                                label = { Text(stringResource(R.string.interests_nickname_label)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = elderlyNameInput,
                                onValueChange = { elderlyNameInput = it },
                                label = { Text(stringResource(R.string.interests_fullname_label)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                    }
                }
            }

            // 2. Interest Selection Grid (18 curated cards with icons)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.interests_section_hobbies),
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = stringResource(R.string.interests_section_hobbies_hint),
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                )

                val allCategories = InterestCategory.entries
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    allCategories.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { category ->
                                val isSelected = category in selectedInterests
                                InterestSelectionCard(
                                    label = stringResource(category.labelRes),
                                    icon = iconForInterest(category),
                                    selected = isSelected,
                                    onClick = {
                                        selectedInterests = if (isSelected) {
                                            selectedInterests - category
                                        } else {
                                            selectedInterests + category
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 3. Social Preferences (sensible combination rules)
            SaathiSurfaceCard(
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.interests_section_social),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = stringResource(R.string.interests_section_social_hint),
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )
                    SocialPreferenceOption.entries.forEach { option ->
                        val selected = option in selectedSocial
                        Surface(
                            onClick = {
                                selectedSocial = SocialPreferenceOption.toggleWithCombinationRules(selectedSocial, option)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) DeepTealContainer else CreamBackground,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) DeepTeal else BorderSoft
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(option.labelRes),
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        color = if (selected) DeepTeal else TextPrimary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = DeepTeal,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Activity Preferences (optional)
            SaathiSurfaceCard(
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.interests_section_activity_prefs),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = stringResource(R.string.interests_optional_hint),
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )

                    Text(
                        text = stringResource(R.string.interests_pref_time_title),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PreferredActivityTime.entries.filter { it != PreferredActivityTime.UNSPECIFIED }.forEach { opt ->
                            val selected = selectedTime == opt
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedTime = if (selected) PreferredActivityTime.UNSPECIFIED else opt
                                },
                                label = { Text(stringResource(opt.labelRes), fontWeight = FontWeight.Medium) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DeepTealContainer,
                                    selectedLabelColor = DeepTeal
                                )
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.interests_pref_env_title),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ActivityEnvironmentPreference.entries.filter { it != ActivityEnvironmentPreference.UNSPECIFIED }.forEach { opt ->
                            val selected = selectedEnvironment == opt
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedEnvironment = if (selected) ActivityEnvironmentPreference.UNSPECIFIED else opt
                                },
                                label = { Text(stringResource(opt.labelRes), fontWeight = FontWeight.Medium) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DeepTealContainer,
                                    selectedLabelColor = DeepTeal
                                )
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.interests_pref_intensity_title),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ActivityIntensityPreference.entries.filter { it != ActivityIntensityPreference.UNSPECIFIED }.forEach { opt ->
                            val selected = selectedIntensity == opt
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedIntensity = if (selected) ActivityIntensityPreference.UNSPECIFIED else opt
                                },
                                label = { Text(stringResource(opt.labelRes), fontWeight = FontWeight.Medium) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DeepTealContainer,
                                    selectedLabelColor = DeepTeal
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = favoritesDraft,
                        onValueChange = { favoritesDraft = it },
                        label = { Text(stringResource(R.string.interests_favorites_label)) },
                        placeholder = { Text(stringResource(R.string.interests_favorites_hint)) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dislikesDraft,
                        onValueChange = { dislikesDraft = it },
                        label = { Text(stringResource(R.string.interests_dislikes_label)) },
                        placeholder = { Text(stringResource(R.string.interests_dislikes_hint)) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = avoidDraft,
                        onValueChange = { avoidDraft = it },
                        label = { Text(stringResource(R.string.interests_avoid_label)) },
                        placeholder = { Text(stringResource(R.string.interests_avoid_hint)) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 5. Family Customisation Notes
            SaathiSurfaceCard(
                containerColor = SoftMint.copy(alpha = 0.55f),
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.interests_anything_else_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = stringResource(R.string.interests_privacy_note),
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                    OutlinedTextField(
                        value = notesDraft,
                        onValueChange = { notesDraft = it.take(400) },
                        placeholder = { Text(stringResource(R.string.interests_anything_else_hint)) },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }

        // Fixed Bottom Action Bar
        Surface(
            color = CardWhite,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isOnboardingMode) {
                    OutlinedButton(
                        onClick = onSkipOnboarding,
                        shape = CircleShape,
                        border = BorderStroke(1.5.dp, DeepTeal),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.interests_skip_for_now),
                            color = DeepTeal,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Button(
                    onClick = {
                        onSavePreferences(
                            buildPreferences(),
                            baseSnapshotMillis,
                            elderlyNameInput,
                            honorificInput
                        )
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepTeal),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 52.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (isOnboardingMode) R.string.interests_continue else R.string.interests_save_changes
                        ),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun InterestSelectionCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) DeepTealContainer else CardWhite,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) DeepTeal else BorderSoft
        ),
        shadowElevation = if (selected) 2.dp else 1.dp,
        modifier = modifier.heightIn(min = 82.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) DeepTeal else TextSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = DeepTeal,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (selected) DeepTeal else TextPrimary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                    )
                )
            }
        }
    }
}

private fun iconForInterest(category: InterestCategory): ImageVector = when (category) {
    InterestCategory.GARDENING -> Icons.Rounded.Park
    InterestCategory.MUSIC_AND_SINGING -> Icons.Rounded.MusicNote
    InterestCategory.COOKING -> Icons.Rounded.Restaurant
    InterestCategory.READING -> Icons.AutoMirrored.Rounded.MenuBook
    InterestCategory.MOVIES -> Icons.Rounded.Movie
    InterestCategory.WALKING -> Icons.AutoMirrored.Rounded.DirectionsWalk
    InterestCategory.CHESS_AND_PUZZLES -> Icons.Rounded.Extension
    InterestCategory.PHOTOGRAPHY -> Icons.Rounded.PhotoCamera
    InterestCategory.SPORTS -> Icons.Rounded.SportsScore
    InterestCategory.SPIRITUAL_ACTIVITIES -> Icons.Rounded.SelfImprovement
    InterestCategory.TEACHING_OTHERS -> Icons.Rounded.School
    InterestCategory.STORYTELLING -> Icons.Rounded.AutoStories
    InterestCategory.FAMILY_TIME -> Icons.Rounded.Favorite
    InterestCategory.TALKING_WITH_PEOPLE -> Icons.Rounded.Forum
    InterestCategory.LEARNING_NEW_THINGS -> Icons.Rounded.Lightbulb
    InterestCategory.ART_AND_CRAFTS -> Icons.Rounded.Palette
    InterestCategory.NATURE -> Icons.Rounded.Landscape
    InterestCategory.SOCIAL_ACTIVITIES -> Icons.Rounded.Groups
}
