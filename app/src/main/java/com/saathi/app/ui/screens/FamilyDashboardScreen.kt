package com.saathi.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.saathi.app.R
import com.saathi.app.data.models.PairingRequestStatus
import com.saathi.app.model.ActivityEnvironmentPreference
import com.saathi.app.model.ActivityIntensityPreference
import com.saathi.app.model.ContactRelationship
import com.saathi.app.model.EmergencyAlert
import com.saathi.app.model.FamilyMissionTask
import com.saathi.app.model.FamilyTaskStatus
import com.saathi.app.model.InterestCategory
import com.saathi.app.model.PreferredActivityTime
import com.saathi.app.model.SocialPreferenceOption
import com.saathi.app.model.UserRole
import com.saathi.app.state.SaathiUiState
import com.saathi.app.ui.components.ContactAvatarCircle
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.components.StatusPill
import com.saathi.app.ui.theme.CardWhite
import com.saathi.app.ui.theme.CreamBackground
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.EmergencyRed
import com.saathi.app.ui.theme.LightBlue
import com.saathi.app.ui.theme.LightBlueAccent
import com.saathi.app.ui.theme.SaathiTheme
import com.saathi.app.ui.theme.SafeGreenAccent
import com.saathi.app.ui.theme.SafeGreenBg
import com.saathi.app.ui.theme.SageWave
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.SoftMintAccent
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary
import com.saathi.app.ui.theme.WarmAmberAccent
import com.saathi.app.ui.theme.WarmAmberBg

private enum class FamilyTab {
    HOME,
    HISTORY,
    SETTINGS
}

private enum class FamilySubPage {
    NONE,
    LOCATION,
    ALERTS
}

@Composable
fun FamilyDashboardScreen(
    state: SaathiUiState,
    onResolveAlert: (String) -> Unit,
    onRefreshLocation: () -> Unit = {},
    onOpenManageFather: () -> Unit,
    onOpenCloseContacts: () -> Unit,
    onLinkPairingCode: (String) -> Unit,
    onSubmitPairingRequest: (String, ContactRelationship) -> Unit = { code, _ -> onLinkPairingCode(code) },
    onSelectElderlyProfile: (String) -> Unit = {},
    onToggleLargeText: () -> Unit,
    onToggleAutoCheckLinks: () -> Unit,
    onToggleDailyReminder: () -> Unit,
    onToggleLocationSharing: () -> Unit,
    onOpenDigitalGuard: () -> Unit,
    onOpenEditInterests: () -> Unit = {},
    onAssignMission: (title: String, scheduledDate: String, scheduledTime: String, onSuccess: () -> Unit) -> Unit = { _, _, _, _ -> },
    onMarkNotificationRead: (String) -> Unit = {},
    onUpdateNotificationPrefs: (com.saathi.app.intelligence.FamilyNotificationPreferences) -> Unit = {},
    onSwitchRole: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(FamilyTab.HOME) }
    var subPage by remember { mutableStateOf(FamilySubPage.NONE) }
    var showProfileDialog by remember { mutableStateOf(false) }

    LaunchedEffect(subPage) {
        if (subPage == FamilySubPage.LOCATION) {
            onRefreshLocation()
        }
    }

    BackHandler(enabled = subPage != FamilySubPage.NONE || selectedTab != FamilyTab.HOME) {
        if (subPage != FamilySubPage.NONE) {
            subPage = FamilySubPage.NONE
        } else {
            selectedTab = FamilyTab.HOME
        }
    }

    when (subPage) {
        FamilySubPage.LOCATION -> {
            FamilyLocationView(
                state = state,
                onRefreshLocation = onRefreshLocation,
                onToggleLocationSharing = onToggleLocationSharing,
                onBackClick = { subPage = FamilySubPage.NONE },
                modifier = modifier
            )
            return
        }

        FamilySubPage.ALERTS -> {
            FamilyAlertsView(
                alerts = state.emergencyAlerts,
                patternNotifications = state.familyNotifications,
                onResolveAlert = onResolveAlert,
                onMarkNotificationRead = onMarkNotificationRead,
                onBackClick = { subPage = FamilySubPage.NONE },
                modifier = modifier
            )
            return
        }

        FamilySubPage.NONE -> Unit
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CreamBackground,
        bottomBar = {
            FamilyBottomNavBar(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            when (selectedTab) {
                FamilyTab.HOME -> FamilyHomeTabContent(
                    state = state,
                    onSelectElderlyProfile = onSelectElderlyProfile,
                    onFatherCardClick = onOpenManageFather,
                    onLocationClick = { subPage = FamilySubPage.LOCATION },
                    onAlertsClick = { subPage = FamilySubPage.ALERTS },
                    onContactsClick = onOpenCloseContacts,
                    onRemoteSetupClick = onOpenManageFather,
                    onEditInterestsClick = onOpenEditInterests,
                    onAssignMission = onAssignMission,
                    onOpenProfile = { showProfileDialog = true }
                )

                FamilyTab.HISTORY -> FamilyHistoryTabContent(state = state)

                FamilyTab.SETTINGS -> FamilySettingsTabContent(
                    state = state,
                    onOpenManageFather = onOpenManageFather,
                    onSubmitPairingRequest = onSubmitPairingRequest,
                    onToggleLargeText = onToggleLargeText,
                    onToggleAutoCheckLinks = onToggleAutoCheckLinks,
                    onToggleDailyReminder = onToggleDailyReminder,
                    onToggleLocationSharing = onToggleLocationSharing,
                    onOpenDigitalGuard = onOpenDigitalGuard,
                    onUpdateNotificationPrefs = onUpdateNotificationPrefs,
                    onSwitchRole = onSwitchRole
                )
            }
        }
    }

    if (showProfileDialog) {
        val displayName = state.currentUser?.name?.ifBlank { state.familyNameInput }
            ?: state.familyNameInput.ifBlank { "Family Member" }
        val displayEmail = state.currentUser?.email?.ifBlank { state.familyEmailInput }
            ?: state.familyEmailInput
        val connectedSenior = state.remoteConfig.elderlyName
            .ifBlank { state.remoteConfig.honorificName }
            .ifBlank { "Not paired yet" }
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Family Profile",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (displayEmail.isNotBlank()) {
                        Text(
                            text = displayEmail,
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                        )
                    }
                    Text(
                        text = "Connected senior: $connectedSenior",
                        style = MaterialTheme.typography.bodyMedium.copy(color = DeepTeal)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            showProfileDialog = false
                            onOpenManageFather()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(R.string.family_manage_father_cta))
                    }
                    OutlinedButton(
                        onClick = {
                            showProfileDialog = false
                            onSwitchRole()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_switch_role),
                            color = EmergencyRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProfileDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FamilyHomeTabContent(
    state: SaathiUiState,
    onSelectElderlyProfile: (String) -> Unit,
    onFatherCardClick: () -> Unit,
    onLocationClick: () -> Unit,
    onAlertsClick: () -> Unit,
    onContactsClick: () -> Unit,
    onRemoteSetupClick: () -> Unit,
    onEditInterestsClick: () -> Unit,
    onAssignMission: (title: String, scheduledDate: String, scheduledTime: String, onSuccess: () -> Unit) -> Unit,
    onOpenProfile: () -> Unit
) {
    val activeAlertCount = state.emergencyAlerts.count { !it.isResolved }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val greetingName = state.currentUser?.name?.ifBlank { state.familyNameInput }
                ?: state.familyNameInput.ifBlank { "Family" }
            Text(
                text = stringResource(R.string.family_greeting, greetingName),
                style = MaterialTheme.typography.headlineLarge.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
            )

            Surface(
                onClick = onOpenProfile,
                modifier = Modifier.size(46.dp),
                shape = CircleShape,
                color = DeepTealContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Family Profile",
                        tint = DeepTeal,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // Multi-senior switcher when family member manages multiple connected elderly profiles
        if (state.linkedElderlyProfiles.size > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.pairing_manage_profiles),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.linkedElderlyProfiles.forEach { profile ->
                        val selected = profile.elderlyId == state.remoteConfig.elderlyId
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectElderlyProfile(profile.elderlyId) },
                            label = {
                                Text(
                                    text = profile.elderlyName.ifBlank { profile.honorificName },
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepTealContainer,
                                selectedLabelColor = DeepTeal
                            )
                        )
                    }
                }
            }
        }

        // Connected Elder Profile Card ("Appa • Online • Last active 2 min ago") -> Opens Manage Father's Saathi
        SaathiSurfaceCard(
            onClick = onFatherCardClick,
            contentPadding = PaddingValues(18.dp),
            cornerRadius = 24.dp,
            elevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val elderDisplayName = state.remoteConfig.elderlyName.ifBlank { state.remoteConfig.honorificName }
                val elderInitials = elderDisplayName.split(Regex("\\s+"))
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.take(1).uppercase() }
                    .ifBlank { "S" }
                ContactAvatarCircle(
                    initials = elderInitials,
                    backgroundColor = DeepTealContainer,
                    contentColor = DeepTeal,
                    size = 60.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.remoteConfig.elderlyName.isNotBlank() &&
                            !state.remoteConfig.elderlyName.equals(state.remoteConfig.honorificName, ignoreCase = true)
                        ) {
                            "${state.remoteConfig.honorificName} (${state.remoteConfig.elderlyName})"
                        } else {
                            elderDisplayName.ifBlank { "Connected Senior" }
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(SafeGreenAccent)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.family_online_status, state.elderlyProfile.lastActive),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TextSecondary
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.family_manage_father_cta) + " →",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = DeepTeal,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = DeepTeal,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // 2x2 Quick Action Cards matching Screen 6: Location, Alerts, Contacts, Remote Setup
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FamilyGridCard(
                title = stringResource(R.string.family_location),
                icon = Icons.Rounded.LocationOn,
                iconTint = DeepTeal,
                onClick = onLocationClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            FamilyGridCard(
                title = if (activeAlertCount > 0) {
                    "${stringResource(R.string.family_alerts)} ($activeAlertCount)"
                } else {
                    stringResource(R.string.family_alerts)
                },
                icon = Icons.Rounded.Notifications,
                iconTint = EmergencyRed,
                onClick = onAlertsClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FamilyGridCard(
                title = stringResource(R.string.family_contacts),
                icon = Icons.Rounded.Groups,
                iconTint = DeepTeal,
                onClick = onContactsClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            FamilyGridCard(
                title = stringResource(R.string.family_remote_setup),
                icon = Icons.Rounded.Settings,
                iconTint = DeepTeal,
                onClick = onRemoteSetupClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // Minimal "Give Grandpa a task" assignment card
        GiveGrandpaTaskCard(
            state = state,
            onAssignMission = onAssignMission
        )

        // Editable "Grandpa's Interests" Card (Daily Sparks onboarding & management)
        GrandpaInterestsSummaryCard(
            state = state,
            onEditClick = onEditInterestsClick
        )

        // Latest Alert Summary Preview
        val topAlert = state.emergencyAlerts.firstOrNull()
        if (topAlert != null) {
            AlertListRowCard(
                alert = topAlert,
                onClick = onAlertsClick
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GiveGrandpaTaskCard(
    state: SaathiUiState,
    onAssignMission: (title: String, scheduledDate: String, scheduledTime: String, onSuccess: () -> Unit) -> Unit
) {
    var taskDraft by remember { mutableStateOf("") }
    var isTomorrow by remember { mutableStateOf(false) }
    var selectedTimeOpt by remember { mutableStateOf("") }

    val todayIso = remember { java.time.LocalDate.now().toString() }
    val tomorrowIso = remember { java.time.LocalDate.now().plusDays(1).toString() }

    SaathiSurfaceCard(
        contentPadding = PaddingValues(16.dp),
        cornerRadius = 22.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.family_give_task_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )

            OutlinedTextField(
                value = taskDraft,
                onValueChange = { taskDraft = it.take(140) },
                placeholder = { Text(stringResource(R.string.family_task_placeholder)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Compact optional date/time chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = !isTomorrow,
                    onClick = { isTomorrow = false },
                    label = { Text(stringResource(R.string.family_task_today)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DeepTealContainer,
                        selectedLabelColor = DeepTeal
                    )
                )
                FilterChip(
                    selected = isTomorrow,
                    onClick = { isTomorrow = true },
                    label = { Text(stringResource(R.string.family_task_tomorrow)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DeepTealContainer,
                        selectedLabelColor = DeepTeal
                    )
                )
                listOf(
                    "Morning" to R.string.pref_time_morning,
                    "Evening" to R.string.pref_time_evening
                ).forEach { (key, resId) ->
                    val chosen = selectedTimeOpt == key
                    FilterChip(
                        selected = chosen,
                        onClick = { selectedTimeOpt = if (chosen) "" else key },
                        label = { Text(stringResource(resId)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepTealContainer,
                            selectedLabelColor = DeepTeal
                        )
                    )
                }
            }

            Button(
                onClick = {
                    val chosenDate = if (isTomorrow) tomorrowIso else todayIso
                    onAssignMission(taskDraft, chosenDate, selectedTimeOpt) {
                        taskDraft = ""
                        selectedTimeOpt = ""
                        isTomorrow = false
                    }
                },
                enabled = taskDraft.isNotBlank() && !state.isAssigningMission,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = DeepTeal),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                if (state.isAssigningMission) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.family_assign_task_btn),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!state.missionConfirmationMessage.isNullOrBlank()) {
                Text(
                    text = state.missionConfirmationMessage,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = SafeGreenAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
            if (!state.missionActionError.isNullOrBlank()) {
                Text(
                    text = state.missionActionError,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = EmergencyRed,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            if (state.familyMissions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.familyMissions.take(4).forEach { mission ->
                        FamilyRecentMissionRow(mission = mission, todayIso = todayIso)
                    }
                }
            }
        }
    }
}

@Composable
private fun FamilyRecentMissionRow(
    mission: FamilyMissionTask,
    todayIso: String
) {
    val (bg, fg, labelRes) = when (mission.status) {
        FamilyTaskStatus.COMPLETED -> Triple(SafeGreenBg, SafeGreenAccent, R.string.task_status_done)
        FamilyTaskStatus.SKIPPED -> Triple(WarmAmberBg, TextSecondary, R.string.task_status_skipped)
        FamilyTaskStatus.PENDING -> Triple(DeepTealContainer, DeepTeal, R.string.task_status_pending)
    }
    val subMeta = buildList {
        if (mission.scheduledDate.isNotBlank() && mission.scheduledDate != todayIso) {
            add(mission.scheduledDate)
        }
        if (mission.scheduledTimeLabel.isNotBlank()) {
            add(mission.scheduledTimeLabel)
        }
    }.joinToString(" • ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CreamBackground)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = mission.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
            if (subMeta.isNotBlank()) {
                Text(
                    text = subMeta,
                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                )
            }
        }
        StatusPill(
            text = stringResource(labelRes),
            backgroundColor = bg,
            contentColor = fg,
            showDot = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrandpaInterestsSummaryCard(
    state: SaathiUiState,
    onEditClick: () -> Unit
) {
    val cfg = state.remoteConfig
    val prefs = cfg.toInterestsPreferences()
    val updatedDateLabel = remember(prefs.interestsUpdatedAtMillis) {
        if (prefs.interestsUpdatedAtMillis > 0L) {
            SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault())
                .format(Date(prefs.interestsUpdatedAtMillis))
        } else {
            null
        }
    }

    SaathiSurfaceCard(
        contentPadding = PaddingValues(18.dp),
        cornerRadius = 22.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.family_interests_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.material3.OutlinedButton(
                    onClick = onEditClick,
                    shape = CircleShape
                ) {
                    Text(
                        text = stringResource(
                            if (prefs.hasAnyContent || prefs.interestsSetupCompleted) R.string.common_edit
                            else R.string.family_interests_setup
                        ),
                        color = DeepTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!prefs.hasAnyContent) {
                Text(
                    text = stringResource(R.string.family_interests_empty),
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                )
            } else {
                val resolvedInterestCategories = prefs.interests.mapNotNull { InterestCategory.fromKey(it) }
                if (resolvedInterestCategories.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        resolvedInterestCategories.take(8).forEach { cat ->
                            StatusPill(
                                text = stringResource(cat.labelRes),
                                backgroundColor = DeepTealContainer,
                                contentColor = DeepTeal,
                                showDot = false
                            )
                        }
                    }
                }

                val socialLabels = prefs.socialPreferences
                    .mapNotNull { SocialPreferenceOption.fromKey(it) }
                    .map { stringResource(it.labelRes) }
                if (socialLabels.isNotEmpty()) {
                    Text(
                        text = "${stringResource(R.string.interests_section_social)}: ${socialLabels.joinToString(", ")}",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary)
                    )
                }

                val actParts = buildList {
                    val time = PreferredActivityTime.fromKey(prefs.preferredActivityTime)
                    if (time != PreferredActivityTime.UNSPECIFIED) add(stringResource(time.labelRes))
                    val env = ActivityEnvironmentPreference.fromKey(prefs.activityPreference)
                    if (env != ActivityEnvironmentPreference.UNSPECIFIED) add(stringResource(env.labelRes))
                    val intensity = ActivityIntensityPreference.fromKey(prefs.activityIntensity)
                    if (intensity != ActivityIntensityPreference.UNSPECIFIED) add(stringResource(intensity.labelRes))
                }
                if (actParts.isNotEmpty()) {
                    Text(
                        text = "${stringResource(R.string.interests_section_activity_prefs)}: ${actParts.joinToString(" • ")}",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )
                }

                val avoided = (prefs.dislikedActivities + prefs.activitiesToAvoid).distinct()
                if (avoided.isNotEmpty()) {
                    Text(
                        text = "${stringResource(R.string.interests_dislikes_label)}: ${avoided.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                }
            }

            if (updatedDateLabel != null) {
                val byRole = if (prefs.interestsUpdatedByRole == UserRole.SENIOR) {
                    " (${cfg.honorificName})"
                } else {
                    ""
                }
                Text(
                    text = stringResource(R.string.family_interests_last_updated, "$updatedDateLabel$byRole"),
                    style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary)
                )
            }
        }
    }
}

@Composable
private fun FamilyGridCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SaathiSurfaceCard(
        onClick = onClick,
        containerColor = CardWhite,
        elevation = 3.dp,
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 18.dp),
        modifier = modifier.heightIn(min = 142.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

private fun parseCoordinatesFromUrl(url: String?): Pair<Double, Double>? {
    if (url.isNullOrBlank()) return null
    val match = Regex("q=(-?\\d+(?:\\.\\d+)?),(-?\\d+(?:\\.\\d+)?)").find(url) ?: return null
    val lat = match.groupValues[1].toDoubleOrNull() ?: return null
    val lng = match.groupValues[2].toDoubleOrNull() ?: return null
    return lat to lng
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun FamilyLocationView(
    state: SaathiUiState,
    onRefreshLocation: () -> Unit,
    onToggleLocationSharing: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sharingEnabled = state.remoteConfig.locationSharingEnabled && state.remoteSettings.locationSharingEnabled
    val latestAlertWithLocation = remember(state.remoteEmergencyAlerts) {
        state.remoteEmergencyAlerts.firstOrNull {
            (it.latitude != null && it.longitude != null) || it.locationUrl.isNotBlank()
        }
    }
    val parsedAlertCoords = remember(latestAlertWithLocation) {
        parseCoordinatesFromUrl(latestAlertWithLocation?.locationUrl)
    }
    val parsedConfigCoords = remember(state.remoteConfig.lastLocationUrl) {
        parseCoordinatesFromUrl(state.remoteConfig.lastLocationUrl)
    }

    val resolvedLat = state.remoteConfig.lastLatitude
        ?: parsedConfigCoords?.first
        ?: latestAlertWithLocation?.latitude
        ?: parsedAlertCoords?.first
        ?: state.sosLocationState.latitude
    val resolvedLng = state.remoteConfig.lastLongitude
        ?: parsedConfigCoords?.second
        ?: latestAlertWithLocation?.longitude
        ?: parsedAlertCoords?.second
        ?: state.sosLocationState.longitude

    val resolvedMapsUrl = state.remoteConfig.lastLocationUrl?.takeIf { it.isNotBlank() }
        ?: resolvedLat?.let { lat ->
            resolvedLng?.let { lng ->
                String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lng)
            }
        }
        ?: latestAlertWithLocation?.locationUrl?.takeIf { it.isNotBlank() }
        ?: state.sosLocationState.mapsUrl

    val formattedCoords = if (resolvedLat != null && resolvedLng != null) {
        String.format(Locale.US, "%.5f, %.5f", resolvedLat, resolvedLng)
    } else {
        null
    }

    val locationLine = when {
        !sharingEnabled && resolvedLat == null -> stringResource(R.string.location_paused)
        !state.remoteConfig.lastLocationAddress.isNullOrBlank() -> state.remoteConfig.lastLocationAddress
        formattedCoords != null -> formattedCoords
        state.sosLocationState.mapsUrl != null -> state.sosLocationState.statusMessage
        else -> stringResource(R.string.location_waiting)
    }

    val updatedLine = when {
        !sharingEnabled -> stringResource(R.string.location_paused)
        state.remoteConfig.lastLocationUpdatedAtMillis > 0L -> {
            val formatted = remember(state.remoteConfig.lastLocationUpdatedAtMillis) {
                SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault())
                    .format(Date(state.remoteConfig.lastLocationUpdatedAtMillis))
            }
            stringResource(R.string.location_updated_time, formatted)
        }
        latestAlertWithLocation != null -> {
            if (latestAlertWithLocation.timestampMillis > 0L) {
                val formatted = remember(latestAlertWithLocation.timestampMillis) {
                    SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault())
                        .format(Date(latestAlertWithLocation.timestampMillis))
                }
                stringResource(R.string.location_updated_time, formatted)
            } else {
                stringResource(R.string.location_from_sos)
            }
        }
        state.sosLocationState.mapsUrl != null -> state.sosLocationState.statusMessage
        else -> stringResource(R.string.location_waiting)
    }

    val parentHonorific = state.remoteConfig.honorificName
        .ifBlank { state.elderlyProfile.honorificName }
        .ifBlank { "Appa" }

    val osmUrl = remember(resolvedLat, resolvedLng) {
        if (resolvedLat != null && resolvedLng != null) {
            val delta = 0.008
            String.format(
                Locale.US,
                "https://www.openstreetmap.org/export/embed.html?bbox=%.6f%%2C%.6f%%2C%.6f%%2C%.6f&layer=mapnik&marker=%.6f%%2C%.6f",
                resolvedLng - delta,
                resolvedLat - delta,
                resolvedLng + delta,
                resolvedLat + delta,
                resolvedLat,
                resolvedLng
            )
        } else {
            null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreamBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header: "<  Location  [Refresh]"
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                    tint = TextPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = stringResource(R.string.family_location),
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.align(Alignment.Center)
            )
            IconButton(
                onClick = onRefreshLocation,
                enabled = !state.isLocationRefreshing && sharingEnabled,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(48.dp)
            ) {
                if (state.isLocationRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = DeepTeal
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.location_refresh),
                        tint = if (sharingEnabled) DeepTeal else TextSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // Live OpenStreetMap View + Floating Card
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFFECEBE4))
        ) {
            if (osmUrl != null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            webViewClient = WebViewClient()
                            tag = osmUrl
                            loadUrl(osmUrl)
                        }
                    },
                    update = { webView ->
                        if (webView.tag as? String != osmUrl) {
                            webView.tag = osmUrl
                            webView.loadUrl(osmUrl)
                        }
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp)
                        .padding(bottom = 84.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(72.dp),
                        shape = CircleShape,
                        color = DeepTealContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (sharingEnabled) Icons.Rounded.LocationOn else Icons.Rounded.LocationOff,
                                contentDescription = null,
                                tint = DeepTeal,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(
                            if (sharingEnabled) R.string.location_waiting else R.string.location_paused
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = {
                            if (sharingEnabled) onRefreshLocation() else onToggleLocationSharing()
                        },
                        enabled = !state.isLocationRefreshing,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DeepTeal,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = stringResource(
                                if (sharingEnabled) R.string.location_request_live else R.string.family_location
                            ),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Floating bottom Location card
            SaathiSurfaceCard(
                contentPadding = PaddingValues(18.dp),
                cornerRadius = 24.dp,
                elevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.location_parent_title, parentHonorific),
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = locationLine,
                            style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary)
                        )
                        Text(
                            text = updatedLine,
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Surface(
                        onClick = {
                            if (resolvedMapsUrl != null) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(resolvedMapsUrl))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            } else if (sharingEnabled) {
                                onRefreshLocation()
                            } else {
                                onToggleLocationSharing()
                            }
                        },
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = SoftMint
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (resolvedMapsUrl != null) Icons.Rounded.NearMe else Icons.Rounded.Refresh,
                                contentDescription = stringResource(
                                    if (resolvedMapsUrl != null) R.string.location_open_maps else R.string.location_refresh
                                ),
                                tint = DeepTeal,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FamilyAlertsView(
    alerts: List<EmergencyAlert>,
    patternNotifications: List<com.saathi.app.intelligence.SaathiFamilyNotification>,
    onResolveAlert: (String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreamBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header matching Screen 8: "<  Alerts"
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = stringResource(R.string.family_alerts),
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FamilyPatternNotificationsSection(
                notifications = patternNotifications,
                onMarkNotificationRead = onMarkNotificationRead
            )
            alerts.forEach { alert ->
                AlertListRowCard(
                    alert = alert,
                    onClick = {
                        if (!alert.isResolved) onResolveAlert(alert.id)
                    }
                )
            }
        }
    }
}

@Composable
private fun AlertListRowCard(
    alert: EmergencyAlert,
    onClick: () -> Unit
) {
    val isCriticalActive = alert.isCritical && !alert.isResolved
    val badgeColor = when {
        isCriticalActive -> EmergencyRed
        alert.isResolved -> SafeGreenAccent
        else -> WarmAmberAccent
    }

    SaathiSurfaceCard(
        onClick = onClick,
        containerColor = CardWhite,
        cornerRadius = 22.dp,
        elevation = 2.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                if (isCriticalActive && alert.type == "sos") {
                    Text(
                        text = "SOS",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                } else {
                    Icon(
                        imageVector = if (alert.isResolved) Icons.Rounded.Check else Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                if (alert.detail.isNotBlank()) {
                    Text(
                        text = alert.detail,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                }
                Text(
                    text = alert.timestamp,
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                )
                if (!alert.isResolved) {
                    Text(
                        text = stringResource(R.string.family_alert_tap_resolve),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = badgeColor,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun FamilyHistoryTabContent(state: SaathiUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FamilyReportsHistorySection(state = state)

        Text(
            text = stringResource(R.string.family_checkin_history),
            style = MaterialTheme.typography.headlineMedium.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )

        state.dailyPulseHistory.forEach { entry ->
            SaathiSurfaceCard(
                contentPadding = PaddingValues(16.dp),
                cornerRadius = 22.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = entry.dayLabel,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = entry.note,
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                        )
                    }
                    StatusPill(
                        text = entry.timeLabel,
                        backgroundColor = if (entry.checkedIn) SafeGreenBg else WarmAmberBg,
                        contentColor = if (entry.checkedIn) SafeGreenAccent else WarmAmberAccent
                    )
                }
            }
        }

        // Synced Medication & Wellbeing Summary (strictly governed by Grandpa's privacy settings; never exposes private transcripts)
        val todayIso = remember { java.time.LocalDate.now().toString() }
        val wb = state.wellbeing
        if (state.privacySharingSettings.shareWellbeingSummary) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.wellbeing_medications),
                style = MaterialTheme.typography.titleLarge.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            wb.medications.forEach { med ->
                val st = med.statusOn(todayIso)
                val isTaken = st == com.saathi.app.wellbeing.MedicationDoseStatus.TAKEN
                val isSkipped = st == com.saathi.app.wellbeing.MedicationDoseStatus.SKIPPED
                SaathiSurfaceCard(
                    contentPadding = PaddingValues(14.dp),
                    cornerRadius = 20.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = med.name,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "${med.dosage} • ${med.timeSlotLabel}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                        }
                        StatusPill(
                            text = if (isTaken) (med.takenAtLabel ?: st.displayLabel) else st.displayLabel,
                            backgroundColor = when {
                                isTaken -> SafeGreenBg
                                isSkipped -> WarmAmberBg
                                else -> DeepTealContainer
                            },
                            contentColor = when {
                                isTaken -> SafeGreenAccent
                                isSkipped -> WarmAmberAccent
                                else -> DeepTeal
                            }
                        )
                    }
                }
            }

            val water = if (wb.waterDateIso == todayIso) wb.waterGlassesToday else 0
            val latestMood = if (state.privacySharingSettings.shareEmotionalInsights) wb.moodHistory.firstOrNull() else null
            SaathiSurfaceCard(
                contentPadding = PaddingValues(14.dp),
                cornerRadius = 20.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.wellbeing_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "${stringResource(R.string.wellbeing_water_title)}: $water / ${wb.waterGoalGlasses}",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )
                    if (latestMood != null) {
                        Text(
                            text = "${stringResource(R.string.wellbeing_mood_title)}: ${latestMood.mood} (${latestMood.timeLabel})",
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                        )
                    }
                    Text(
                        text = "${stringResource(R.string.wellbeing_reminders_title)}: ${wb.reminders.count { it.isActive }} active",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FamilySettingsTabContent(
    state: SaathiUiState,
    onOpenManageFather: () -> Unit,
    onSubmitPairingRequest: (String, ContactRelationship) -> Unit,
    onToggleLargeText: () -> Unit,
    onToggleAutoCheckLinks: () -> Unit,
    onToggleDailyReminder: () -> Unit,
    onToggleLocationSharing: () -> Unit,
    onOpenDigitalGuard: () -> Unit,
    onUpdateNotificationPrefs: (com.saathi.app.intelligence.FamilyNotificationPreferences) -> Unit,
    onSwitchRole: () -> Unit
) {
    var pairingCodeInput by remember { mutableStateOf(state.familyPairingCode) }
    var selectedRelationship by remember { mutableStateOf(ContactRelationship.SON) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.family_remote_setup),
            style = MaterialTheme.typography.headlineMedium.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )

        Button(
            onClick = onOpenManageFather,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
        ) {
            Text(
                text = stringResource(R.string.family_manage_father_cta),
                color = Color.White,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
        }

        // Secure 8-Digit Pairing Request Card
        SaathiSurfaceCard(
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.family_pair_title),
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = pairingCodeInput,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it.isLetter() || it == '-' }.take(12)
                    pairingCodeInput = filtered
                },
                label = { Text(stringResource(R.string.pairing_enter_8_digit)) },
                placeholder = { Text("12345678") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ContactRelationship.entries.forEach { rel ->
                    val selected = selectedRelationship == rel
                    FilterChip(
                        selected = selected,
                        onClick = { selectedRelationship = rel },
                        label = {
                            Text(
                                text = rel.localizedLabel(),
                                maxLines = 1,
                                softWrap = false,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepTealContainer,
                            selectedLabelColor = DeepTeal
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { onSubmitPairingRequest(pairingCodeInput, selectedRelationship) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
            ) {
                Text(
                    text = stringResource(R.string.pairing_send_request),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                )
            }
            if (state.pairingStatusMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = state.pairingStatusMessage,
                    style = MaterialTheme.typography.bodySmall.copy(color = DeepTeal)
                )
            }

            if (state.submittedPairingRequests.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                state.submittedPairingRequests.take(3).forEach { req ->
                    val (bg, fg, statusText) = when (req.status) {
                        PairingRequestStatus.PENDING -> Triple(
                            WarmAmberBg,
                            WarmAmberAccent,
                            stringResource(R.string.pairing_waiting_approval)
                        )
                        PairingRequestStatus.APPROVED -> Triple(
                            SafeGreenBg,
                            SafeGreenAccent,
                            stringResource(R.string.pairing_approved_status)
                        )
                        PairingRequestStatus.REJECTED, PairingRequestStatus.EXPIRED -> Triple(
                            WarmAmberBg,
                            EmergencyRed,
                            stringResource(R.string.pairing_rejected_status)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = fg,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }

        RemoteSwitchCard(stringResource(R.string.settings_large_text), state.remoteSettings.largeTextEnabled, onToggleLargeText)
        RemoteSwitchCard(stringResource(R.string.settings_scam_warn), state.remoteSettings.autoCheckSuspiciousLinks, onToggleAutoCheckLinks)
        RemoteSwitchCard(stringResource(R.string.settings_daily_reminder), state.remoteSettings.dailyCheckInReminder, onToggleDailyReminder)
        RemoteSwitchCard(stringResource(R.string.settings_location_sharing), state.remoteSettings.locationSharingEnabled, onToggleLocationSharing)

        SaathiSurfaceCard(
            onClick = onOpenDigitalGuard,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = DeepTeal, modifier = Modifier.size(26.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(stringResource(R.string.home_digital_guard), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(stringResource(R.string.guard_subheader), style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                }
            }
        }

        FamilyNotificationPreferencesCard(
            prefs = state.familyNotificationPrefs,
            onUpdatePrefs = onUpdateNotificationPrefs
        )

        Button(
            onClick = onSwitchRole,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
        ) {
            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.settings_switch_role), color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RemoteSwitchCard(
    title: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    SaathiSurfaceCard(onClick = onToggle, contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Switch(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(checkedTrackColor = DeepTeal)
            )
        }
    }
}

@Composable
private fun FamilyBottomNavBar(
    selectedTab: FamilyTab,
    onSelectTab: (FamilyTab) -> Unit
) {
    Surface(
        color = CardWhite,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val items = listOf(
                Triple(FamilyTab.HOME, stringResource(R.string.nav_home), Icons.Rounded.Home),
                Triple(FamilyTab.HISTORY, stringResource(R.string.family_history), Icons.Rounded.History),
                Triple(FamilyTab.SETTINGS, stringResource(R.string.nav_settings), Icons.Rounded.Settings)
            )
            items.forEach { (tab, label, icon) ->
                val selected = selectedTab == tab
                Surface(
                    onClick = { onSelectTab(tab) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) DeepTeal else Color.Transparent,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) Color.White else TextSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = if (selected) Color.White else TextSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FamilyDashboardPreview() {
    SaathiTheme {
        FamilyDashboardScreen(
            state = SaathiUiState(),
            onResolveAlert = {},
            onOpenManageFather = {},
            onOpenCloseContacts = {},
            onLinkPairingCode = {},
            onToggleLargeText = {},
            onToggleAutoCheckLinks = {},
            onToggleDailyReminder = {},
            onToggleLocationSharing = {},
            onOpenDigitalGuard = {},
            onSwitchRole = {}
        )
    }
}
