package com.saathi.app.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.saathi.app.R
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.ElderlyTextSize
import com.saathi.app.model.HomeShortcutOption
import com.saathi.app.state.SaathiUiState
import com.saathi.app.ui.components.ContactAvatarCircle
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.components.StatusPill
import com.saathi.app.ui.theme.CreamBackground
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.EmergencyRed
import com.saathi.app.ui.theme.SaathiTheme
import com.saathi.app.ui.theme.SafeGreenAccent
import com.saathi.app.ui.theme.SafeGreenBg
import com.saathi.app.ui.theme.SoftCoralBg
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.SoftMintAccent
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary
import com.saathi.app.ui.theme.WarmAmberAccent
import com.saathi.app.ui.theme.WarmAmberBg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManageFatherScreen(
    state: SaathiUiState,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTextSize: (ElderlyTextSize) -> Unit,
    onToggleSimplifiedMode: () -> Unit,
    onToggleVoiceAssistant: () -> Unit,
    onToggleHomeShortcut: (HomeShortcutOption) -> Unit,
    onSelectSosCountdown: (Int) -> Unit,
    onToggleLocationSharing: () -> Unit,
    onToggleScamWarnings: () -> Unit,
    onToggleDailyReminder: () -> Unit,
    onOpenCloseContacts: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = state.remoteConfig

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreamBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header: < Manage Father's Saathi
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.family_manage_father_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Father's Profile + Connection Status Card
            SaathiSurfaceCard(
                contentPadding = PaddingValues(18.dp),
                elevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        val displayName = config.elderlyName.ifBlank { config.honorificName }
                        val initials = displayName.split(Regex("\\s+"))
                            .filter { it.isNotBlank() }
                            .take(2)
                            .joinToString("") { it.take(1).uppercase() }
                            .ifBlank { "S" }
                        ContactAvatarCircle(
                            initials = initials,
                            backgroundColor = DeepTealContainer,
                            contentColor = DeepTeal,
                            size = 64.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = if (config.elderlyName.isNotBlank() && !config.elderlyName.equals(config.honorificName, ignoreCase = true)) {
                                    "${config.honorificName} (${config.elderlyName})"
                                } else {
                                    displayName.ifBlank { "Grandpa Profile" }
                                },
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = stringResource(R.string.family_online_status, state.elderlyProfile.lastActive),
                                style = MaterialTheme.typography.bodyMedium.copy(color = SafeGreenAccent)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.settings_pairing_code_label, config.pairingCode),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = DeepTeal,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(
                        text = stringResource(
                            if (state.isCloudSyncActive) R.string.family_sync_cloud else R.string.family_sync_local_badge
                        ),
                        backgroundColor = if (state.isCloudSyncActive) SafeGreenBg else WarmAmberBg,
                        contentColor = if (state.isCloudSyncActive) SafeGreenAccent else WarmAmberAccent
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (state.isCloudSyncActive) SoftMint else WarmAmberBg.copy(alpha = 0.6f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (state.isCloudSyncActive) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = if (state.isCloudSyncActive) SoftMintAccent else WarmAmberAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (state.isCloudSyncActive) R.string.family_sync_live else R.string.family_sync_local
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }

            // 1. LANGUAGE SETTINGS (Highest Priority)
            SaathiSurfaceCard(
                contentPadding = PaddingValues(18.dp),
                borderColor = DeepTeal.copy(alpha = 0.35f),
                elevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                SectionIconHeader(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.lang_section_title),
                    subtitle = stringResource(R.string.lang_choose_desc),
                    iconBg = DeepTealContainer,
                    iconTint = DeepTeal
                )
                Spacer(modifier = Modifier.height(14.dp))

                AppLanguage.entries.forEach { lang ->
                    val selected = config.preferredLanguage == lang
                    SaathiSurfaceCard(
                        onClick = { onSelectLanguage(lang) },
                        containerColor = if (selected) DeepTealContainer else CreamBackground,
                        borderColor = if (selected) DeepTeal else Color.Transparent,
                        elevation = 0.dp,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = when (lang) {
                                    AppLanguage.ENGLISH -> stringResource(R.string.lang_english)
                                    AppLanguage.MALAYALAM -> stringResource(R.string.lang_malayalam)
                                    AppLanguage.HINDI -> stringResource(R.string.lang_hindi)
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = if (selected) DeepTeal else TextPrimary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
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

            // 2. CLOSE CONTACTS (Remote Management)
            SaathiSurfaceCard(
                onClick = onOpenCloseContacts,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SoftMint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = SoftMintAccent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.family_contacts),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = stringResource(R.string.family_contacts_synced, state.closeContacts.size),
                                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // 3. ACCESSIBILITY SETTINGS
            SaathiSurfaceCard(
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SectionIconHeader(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = stringResource(R.string.family_accessibility_settings),
                    subtitle = stringResource(R.string.settings_text_size),
                    iconBg = SoftMint,
                    iconTint = SoftMintAccent
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.settings_text_size),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ElderlyTextSize.entries.forEach { size ->
                        val selected = config.textSize == size
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectTextSize(size) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            label = {
                                Text(
                                    text = when (size) {
                                        ElderlyTextSize.NORMAL -> stringResource(R.string.text_size_normal)
                                        ElderlyTextSize.LARGE -> stringResource(R.string.text_size_large)
                                        ElderlyTextSize.EXTRA_LARGE -> stringResource(R.string.text_size_extra_large)
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepTealContainer,
                                selectedLabelColor = DeepTeal,
                                selectedLeadingIconColor = DeepTeal
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                ManageSwitchRow(
                    title = stringResource(R.string.family_simplified_mode),
                    subtitle = stringResource(R.string.family_simplified_mode_desc),
                    checked = config.simplifiedMode,
                    onToggle = onToggleSimplifiedMode
                )
                Spacer(modifier = Modifier.height(8.dp))
                ManageSwitchRow(
                    title = stringResource(R.string.family_voice_enabled),
                    subtitle = stringResource(R.string.family_voice_enabled_desc),
                    checked = config.voiceAssistantEnabled,
                    onToggle = onToggleVoiceAssistant
                )
            }

            // 4. HOME SCREEN CUSTOMIZATION
            SaathiSurfaceCard(
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SectionIconHeader(
                    icon = Icons.Rounded.DashboardCustomize,
                    title = stringResource(R.string.family_home_customization),
                    subtitle = stringResource(R.string.family_shortcuts_subtitle),
                    iconBg = DeepTealContainer,
                    iconTint = DeepTeal
                )
                Spacer(modifier = Modifier.height(12.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HomeShortcutOption.entries.forEach { shortcut ->
                        val enabled = shortcut in config.enabledHomeShortcuts
                        FilterChip(
                            selected = enabled,
                            onClick = { onToggleHomeShortcut(shortcut) },
                            leadingIcon = if (enabled) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            label = {
                                Text(
                                    text = shortcutLabel(shortcut),
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = if (enabled) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepTealContainer,
                                selectedLabelColor = DeepTeal,
                                selectedLeadingIconColor = DeepTeal
                            )
                        )
                    }
                }
            }

            // 5. EMERGENCY & REMOTE SETUP
            SaathiSurfaceCard(
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SectionIconHeader(
                    icon = Icons.Rounded.Emergency,
                    title = stringResource(R.string.family_emergency_settings),
                    subtitle = stringResource(R.string.family_emergency_subtitle),
                    iconBg = SoftCoralBg,
                    iconTint = EmergencyRed
                )
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.family_sos_timer_label),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        0 to stringResource(R.string.family_sos_instant),
                        5 to stringResource(R.string.family_sos_seconds, 5),
                        10 to stringResource(R.string.family_sos_seconds, 10)
                    ).forEach { (secs, label) ->
                        val selected = config.sosCountdownSeconds == secs
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSosCountdown(secs) },
                            label = {
                                Text(
                                    label,
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SoftCoralBg,
                                selectedLabelColor = EmergencyRed
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                ManageSwitchRow(
                    title = stringResource(R.string.settings_location_sharing),
                    subtitle = stringResource(R.string.settings_location_sharing_desc),
                    checked = config.locationSharingEnabled,
                    onToggle = onToggleLocationSharing
                )
                Spacer(modifier = Modifier.height(8.dp))
                ManageSwitchRow(
                    title = stringResource(R.string.settings_scam_warn),
                    subtitle = stringResource(R.string.settings_scam_warn_desc),
                    checked = config.scamLinkWarnings,
                    onToggle = onToggleScamWarnings
                )
                Spacer(modifier = Modifier.height(8.dp))
                ManageSwitchRow(
                    title = stringResource(R.string.settings_daily_reminder),
                    subtitle = stringResource(R.string.settings_daily_reminder_desc),
                    checked = config.dailyCheckInReminder,
                    onToggle = onToggleDailyReminder
                )
            }

            // 6. REMOTE SETUP SUMMARY
            SaathiSurfaceCard(
                containerColor = SoftMint.copy(alpha = 0.55f),
                borderColor = Color.Transparent,
                elevation = 0.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.SettingsSuggest,
                        contentDescription = null,
                        tint = DeepTeal,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.family_remote_setup) + " • " +
                            stringResource(R.string.family_remote_setup_note),
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SectionIconHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconBg: Color,
    iconTint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
            )
        }
    }
}

@Composable
private fun ManageSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CreamBackground)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedTrackColor = DeepTeal)
        )
    }
}

@Composable
private fun shortcutLabel(option: HomeShortcutOption): String = when (option) {
    HomeShortcutOption.CALL_FAMILY -> stringResource(R.string.home_call_family).replace("\n", " ")
    HomeShortcutOption.MY_CONTACTS -> stringResource(R.string.home_my_contacts).replace("\n", " ")
    HomeShortcutOption.MY_APPS -> stringResource(R.string.home_my_apps)
    HomeShortcutOption.TALK_TO_SAATHI -> stringResource(R.string.home_talk_to_saathi).replace("\n", " ")
    HomeShortcutOption.DAILY_CHECKIN -> stringResource(R.string.home_daily_checkin)
    HomeShortcutOption.DIGITAL_GUARD -> stringResource(R.string.home_digital_guard)
}

@Preview(showBackground = true)
@Composable
private fun ManageFatherPreview() {
    SaathiTheme {
        ManageFatherScreen(
            state = SaathiUiState(),
            onSelectLanguage = {},
            onSelectTextSize = {},
            onToggleSimplifiedMode = {},
            onToggleVoiceAssistant = {},
            onToggleHomeShortcut = {},
            onSelectSosCountdown = {},
            onToggleLocationSharing = {},
            onToggleScamWarnings = {},
            onToggleDailyReminder = {},
            onOpenCloseContacts = {},
            onBackClick = {}
        )
    }
}
