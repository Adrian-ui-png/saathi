package com.saathi.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.saathi.app.R
import com.saathi.app.launcher.LauncherHelper
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.model.DailyQuoteSelector
import com.saathi.app.model.ElderlyTextSize
import com.saathi.app.model.FamilyMissionTask
import com.saathi.app.model.FamilyTaskStatus
import com.saathi.app.model.HomeShortcutOption
import com.saathi.app.model.SeniorTab
import com.saathi.app.model.SosPhase
import com.saathi.app.state.SaathiUiState
import com.saathi.app.ui.components.ContactAvatarCircle
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.components.SosHeroBannerButton
import com.saathi.app.ui.components.StatusPill
import com.saathi.app.ui.theme.BorderSoft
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
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.SoftMintAccent
import com.saathi.app.ui.theme.SunGold
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary
import com.saathi.app.ui.theme.WarmAmberAccent
import com.saathi.app.ui.theme.WarmAmberBg
import com.saathi.app.ui.theme.WarmSand
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElderlyHomeScreen(
    state: SaathiUiState,
    onSelectTab: (SeniorTab) -> Unit,
    onStartSosCountdown: () -> Unit,
    onCancelSosCountdown: () -> Unit,
    onOpenSosStatus: () -> Unit,
    onOpenCloseContacts: () -> Unit,
    onOpenMyApps: () -> Unit,
    onOpenDigitalGuard: () -> Unit,
    onOpenCompanion: (() -> Unit)? = null,
    onOpenWellbeing: () -> Unit = {},
    onOpenInterestsPreferences: () -> Unit = {},
    onUpdateMissionStatus: (String, FamilyTaskStatus) -> Unit = { _, _ -> },
    onDailyCheckIn: () -> Unit,
    onRequestAssistance: () -> Unit,
    onDismissFamilyUpdatedBanner: () -> Unit,
    onCallContact: (CloseContact) -> Unit,
    onPermissionsUpdated: () -> Unit,
    onSetDefaultLauncher: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTextSize: (ElderlyTextSize) -> Unit,
    onToggleAutoCheckLinks: () -> Unit,
    onToggleDailyReminder: () -> Unit,
    onToggleLocationSharing: () -> Unit,
    onGeneratePairingCode: () -> Unit = {},
    onRespondToPairingRequest: (String, Boolean) -> Unit = { _, _ -> },
    onRevokeFamilyMember: (String) -> Unit = {},
    onSwitchRole: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showVoiceSheet by remember { mutableStateOf(false) }
    var showSmsPermissionDialog by remember { mutableStateOf(false) }
    var startSosAfterPermission by remember { mutableStateOf(false) }
    val defaultVoiceReply = stringResource(R.string.voice_initial_reply)
    var voiceReply by remember(defaultVoiceReply) { mutableStateOf(defaultVoiceReply) }
    val snackbarHostState = remember { SnackbarHostState() }

    val sosPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        onPermissionsUpdated()
        val smsGranted = results[Manifest.permission.SEND_SMS] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        val launchedFromSos = startSosAfterPermission
        startSosAfterPermission = false

        if (smsGranted) {
            showSmsPermissionDialog = false
            if (launchedFromSos) {
                onStartSosCountdown()
            }
        } else {
            showSmsPermissionDialog = true
        }
    }

    val requestAllSosPermissions: (Boolean) -> Unit = { launchCountdownOnSuccess ->
        startSosAfterPermission = launchCountdownOnSuccess
        sosPermissionsLauncher.launch(
            arrayOf(
                Manifest.permission.SEND_SMS,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    val handleSosPressed: () -> Unit = {
        if (state.sosPhase == SosPhase.ACTIVE) {
            onOpenSosStatus()
        } else if (state.sosPhase == SosPhase.IDLE) {
            val requiredPermissions = arrayOf(
                Manifest.permission.SEND_SMS,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
            val missing = requiredPermissions.any { perm ->
                ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
            }
            if (missing) {
                requestAllSosPermissions(true)
            } else {
                onStartSosCountdown()
            }
        }
    }

    BackHandler {
        if (state.currentSeniorTab != SeniorTab.HOME) {
            onSelectTab(SeniorTab.HOME)
        }
    }

    LaunchedEffect(state.statusBannerMessage) {
        val message = state.statusBannerMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onDismissBanner()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CreamBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            SeniorBottomNavBar(
                selectedTab = state.currentSeniorTab,
                onSelectTab = onSelectTab
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            when (state.currentSeniorTab) {
                SeniorTab.HOME -> SeniorHomeTabContent(
                    state = state,
                    onSosClick = handleSosPressed,
                    onRequestSosPermissions = { requestAllSosPermissions(false) },
                    onCallFamilyClick = {
                        val first = state.closeContacts.firstOrNull()
                        if (first != null && state.closeContacts.size == 1) {
                            onCallContact(first)
                        } else if (state.closeContacts.isNotEmpty()) {
                            onSelectTab(SeniorTab.CONTACTS)
                        } else {
                            onOpenCloseContacts()
                        }
                    },
                    onOpenCloseContacts = onOpenCloseContacts,
                    onMyAppsClick = onOpenMyApps,
                    onVoiceAssistantClick = {
                        if (onOpenCompanion != null) onOpenCompanion() else showVoiceSheet = true
                    },
                    onOpenDigitalGuard = onOpenDigitalGuard,
                    onOpenWellbeing = onOpenWellbeing,
                    onUpdateMissionStatus = onUpdateMissionStatus,
                    onDailyCheckIn = onDailyCheckIn,
                    onRequestAssistance = onRequestAssistance,
                    onDismissFamilyUpdatedBanner = onDismissFamilyUpdatedBanner,
                    onRespondToPairingRequest = onRespondToPairingRequest,
                    onSetDefaultLauncher = onSetDefaultLauncher
                )

                SeniorTab.CONTACTS -> SeniorContactsTabContent(
                    contacts = state.closeContacts,
                    onOpenCloseContacts = onOpenCloseContacts,
                    onCallContact = onCallContact
                )

                SeniorTab.SETTINGS -> SeniorSettingsTabContent(
                    state = state,
                    onRequestSosPermissions = { requestAllSosPermissions(false) },
                    onOpenAppPermissionsSettings = { LauncherHelper.openAppPermissionsSettings(context) },
                    onSetDefaultLauncher = onSetDefaultLauncher,
                    onOpenSystemSettings = onOpenSystemSettings,
                    onSelectLanguage = onSelectLanguage,
                    onSelectTextSize = onSelectTextSize,
                    onOpenInterestsPreferences = onOpenInterestsPreferences,
                    onToggleAutoCheckLinks = onToggleAutoCheckLinks,
                    onToggleDailyReminder = onToggleDailyReminder,
                    onToggleLocationSharing = onToggleLocationSharing,
                    onGeneratePairingCode = onGeneratePairingCode,
                    onRespondToPairingRequest = onRespondToPairingRequest,
                    onRevokeFamilyMember = onRevokeFamilyMember,
                    onSwitchRole = onSwitchRole
                )
            }
        }
    }

    if (showSmsPermissionDialog) {
        val activity = LauncherHelper.findActivity(context)
        val canAskSystemDialog = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.SEND_SMS)

        AlertDialog(
            onDismissRequest = { showSmsPermissionDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    text = stringResource(R.string.sos_perm_dialog_title),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.sos_perm_dialog_body) + "\n\n" +
                        stringResource(R.string.sos_android13_hint),
                    style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSmsPermissionDialog = false
                        if (canAskSystemDialog) {
                            requestAllSosPermissions(true)
                        } else {
                            LauncherHelper.openAppPermissionsSettings(context)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
                ) {
                    Text(
                        text = if (canAskSystemDialog) {
                            stringResource(R.string.common_allow)
                        } else {
                            stringResource(R.string.sos_open_app_settings)
                        },
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showSmsPermissionDialog = false
                        onStartSosCountdown()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                    shape = CircleShape
                ) {
                    Text(
                        text = stringResource(R.string.sos_perm_continue_anyway),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleSmall.copy(color = TextSecondary)
                    )
                }
            }
        )
    }

    if (state.sosPhase == SosPhase.COUNTDOWN) {
        SosCountdownDialog(
            secondsRemaining = state.sosCountdownSeconds,
            contactsCount = state.closeContacts.size,
            onCancelClick = onCancelSosCountdown
        )
    }

    if (showVoiceSheet) {
        val checkInDoneMsg = stringResource(R.string.home_checkin_snackbar)
        ModalBottomSheet(
            onDismissRequest = { showVoiceSheet = false },
            containerColor = CreamBackground,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            VoiceAssistantSheetContent(
                voiceReply = voiceReply,
                onCallFirstContact = {
                    val first = state.closeContacts.firstOrNull()
                    if (first != null) {
                        onCallContact(first)
                        showVoiceSheet = false
                    } else {
                        showVoiceSheet = false
                        onOpenCloseContacts()
                    }
                },
                onOpenGuard = {
                    showVoiceSheet = false
                    onOpenDigitalGuard()
                },
                onSendCheckIn = {
                    onDailyCheckIn()
                    voiceReply = checkInDoneMsg
                },
                onClose = { showVoiceSheet = false }
            )
        }
    }
}

@Composable
private fun SeniorHomeTabContent(
    state: SaathiUiState,
    onSosClick: () -> Unit,
    onRequestSosPermissions: () -> Unit,
    onCallFamilyClick: () -> Unit,
    onOpenCloseContacts: () -> Unit,
    onMyAppsClick: () -> Unit,
    onVoiceAssistantClick: () -> Unit,
    onOpenDigitalGuard: () -> Unit,
    onOpenWellbeing: () -> Unit = {},
    onUpdateMissionStatus: (String, FamilyTaskStatus) -> Unit = { _, _ -> },
    onDailyCheckIn: () -> Unit,
    onRequestAssistance: () -> Unit,
    onDismissFamilyUpdatedBanner: () -> Unit,
    onRespondToPairingRequest: (String, Boolean) -> Unit,
    onSetDefaultLauncher: () -> Unit
) {
    val cfg = state.remoteConfig
    val enabled = cfg.enabledHomeShortcuts
    val showApps = !cfg.simplifiedMode && (HomeShortcutOption.MY_APPS in enabled)
    val showVoice = !cfg.simplifiedMode && cfg.voiceAssistantEnabled && (HomeShortcutOption.TALK_TO_SAATHI in enabled)
    val showCheckIn = !cfg.simplifiedMode && (HomeShortcutOption.DAILY_CHECKIN in enabled)
    val showGuard = !cfg.simplifiedMode && (HomeShortcutOption.DIGITAL_GUARD in enabled)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting Header: Sun icon + "Good Morning!"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.WbSunny,
                contentDescription = null,
                tint = SunGold,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.home_good_morning),
                style = MaterialTheme.typography.headlineLarge.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        // Daily inspirational thought directly beneath the greeting
        DailyQuoteCard(
            userKey = cfg.elderlyId.ifBlank { state.currentUser?.uid.orEmpty() }
        )

        // Friendly remote-update notification banner when family updates settings
        AnimatedVisibility(visible = state.showFamilyUpdatedBanner) {
            SaathiSurfaceCard(
                containerColor = SoftMint,
                borderColor = SoftMintAccent.copy(alpha = 0.35f),
                elevation = 1.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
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
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = SoftMintAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.home_family_updated_settings),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                    IconButton(onClick = onDismissFamilyUpdatedBanner, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.common_close),
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Incoming family pairing approval card (visible on Home when a family member submits code)
        if (state.incomingPairingRequests.isNotEmpty()) {
            state.incomingPairingRequests.forEach { req ->
                SaathiSurfaceCard(
                    containerColor = LightBlue.copy(alpha = 0.72f),
                    borderColor = LightBlueAccent.copy(alpha = 0.45f),
                    elevation = 3.dp,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.pairing_pending_requests),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = LightBlueAccent,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            R.string.pairing_wants_to_connect,
                            req.familyName,
                            req.relationship.localizedLabel()
                        ),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onRespondToPairingRequest(req.requestId, true) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
                        ) {
                            Text(
                                text = stringResource(R.string.pairing_approve),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        OutlinedButton(
                            onClick = { onRespondToPairingRequest(req.requestId, false) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.pairing_reject),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = EmergencyRed,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }

        // Giant Red SOS Card
        SosHeroBannerButton(
            isSosActive = state.isSosActive,
            onClick = onSosClick
        )

        // Prominent "Today's Tasks" Card assigned by Family
        TodaysTasksCard(
            state = state,
            onMarkDone = { taskId -> onUpdateMissionStatus(taskId, FamilyTaskStatus.COMPLETED) },
            onSkipTask = { taskId -> onUpdateMissionStatus(taskId, FamilyTaskStatus.SKIPPED) }
        )

        // Row 1: Call Family + My Contacts (always accessible, respecting remote shortcuts)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (HomeShortcutOption.CALL_FAMILY in enabled) {
                CenteredActionSquareCard(
                    title = stringResource(R.string.home_call_family),
                    icon = Icons.Rounded.Call,
                    onClick = onCallFamilyClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
            if (HomeShortcutOption.MY_CONTACTS in enabled) {
                CenteredActionSquareCard(
                    title = stringResource(R.string.home_my_contacts),
                    icon = Icons.Rounded.Groups,
                    onClick = onOpenCloseContacts,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // Row 2: My Apps + Talk to Saathi (hidden automatically if simplifiedMode or disabled remotely)
        if (showApps || showVoice) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (showApps) {
                    CenteredActionSquareCard(
                        title = stringResource(R.string.home_my_apps),
                        icon = Icons.Rounded.GridView,
                        onClick = onMyAppsClick,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                if (showVoice) {
                    CenteredActionSquareCard(
                        title = stringResource(R.string.home_talk_to_saathi),
                        icon = Icons.Rounded.Mic,
                        onClick = onVoiceAssistantClick,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }

        // Row 3: Daily Check-in + Digital Guard
        if (showCheckIn || showGuard) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (showCheckIn) {
                    SaathiSurfaceCard(
                        onClick = onDailyCheckIn,
                        containerColor = if (state.hasCheckedInToday) SafeGreenBg else CardWhite,
                        borderColor = if (state.hasCheckedInToday) SafeGreenAccent.copy(alpha = 0.35f) else BorderSoft,
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (state.hasCheckedInToday) Icons.Rounded.CheckCircle else Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = if (state.hasCheckedInToday) SafeGreenAccent else DeepTeal,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_daily_checkin),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = stringResource(
                                        if (state.hasCheckedInToday) R.string.home_done_today else R.string.home_im_okay
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = if (state.hasCheckedInToday) SafeGreenAccent else TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }

                if (showGuard) {
                    SaathiSurfaceCard(
                        onClick = onOpenDigitalGuard,
                        containerColor = CardWhite,
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = DeepTeal,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_digital_guard),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = stringResource(R.string.home_check_links),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Health & Wellbeing Hub Card (Medications, Water, Mood, Sleep, Breathing & Reminders)
        if (!cfg.simplifiedMode) {
            SaathiSurfaceCard(
                onClick = onOpenWellbeing,
                containerColor = SoftMint,
                borderColor = DeepTeal.copy(alpha = 0.28f),
                elevation = 2.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = DeepTeal,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.home_wellbeing_card),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = stringResource(R.string.home_wellbeing_subtitle),
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = DeepTeal,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // Request Assistance from Family button
        SaathiSurfaceCard(
            onClick = onRequestAssistance,
            containerColor = if (state.lastAssistanceRequestedTime != null) SoftMint else LightBlue,
            borderColor = if (state.lastAssistanceRequestedTime != null) {
                DeepTeal.copy(alpha = 0.35f)
            } else {
                LightBlueAccent.copy(alpha = 0.35f)
            },
            elevation = 2.dp,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SupportAgent,
                    contentDescription = null,
                    tint = if (state.lastAssistanceRequestedTime != null) DeepTeal else LightBlueAccent,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.home_request_assistance),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = if (state.lastAssistanceRequestedTime != null) DeepTeal else LightBlueAccent,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    val sentAt = state.lastAssistanceRequestedTime
                    if (sentAt != null) {
                        Text(
                            text = stringResource(R.string.home_help_sent_time, sentAt),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = DeepTeal,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }

        // Setup helpers (only visible when needed)
        if (!state.hasSmsPermission || !state.hasPhoneStatePermission || !state.hasLocationPermission) {
            SaathiSurfaceCard(
                onClick = onRequestSosPermissions,
                containerColor = WarmAmberBg.copy(alpha = 0.8f),
                borderColor = WarmAmberAccent.copy(alpha = 0.4f),
                elevation = 1.dp,
                contentPadding = PaddingValues(14.dp),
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
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            tint = WarmAmberAccent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.home_allow_sos_permissions),
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    StatusPill(
                        text = stringResource(R.string.common_allow),
                        backgroundColor = WarmAmberAccent,
                        contentColor = Color.White,
                        showDot = false
                    )
                }
            }
        }

        if (!state.isDefaultLauncher) {
            SaathiSurfaceCard(
                onClick = onSetDefaultLauncher,
                containerColor = DeepTealContainer.copy(alpha = 0.65f),
                borderColor = DeepTeal.copy(alpha = 0.3f),
                elevation = 1.dp,
                contentPadding = PaddingValues(14.dp),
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
                        Icon(
                            imageVector = Icons.Rounded.HomeWork,
                            contentDescription = null,
                            tint = DeepTeal,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.home_set_default_launcher),
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    StatusPill(
                        text = stringResource(R.string.home_set_button),
                        backgroundColor = DeepTeal,
                        contentColor = Color.White,
                        showDot = false
                    )
                }
            }
        }

        AnimatedVisibility(visible = state.hasCheckedInToday) {
            SaathiSurfaceCard(
                containerColor = SafeGreenBg,
                borderColor = SafeGreenAccent.copy(alpha = 0.3f),
                elevation = 0.dp,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = SafeGreenAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.home_checkin_banner, state.lastCheckInTime ?: ""),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = SafeGreenAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun CenteredActionSquareCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SaathiSurfaceCard(
        onClick = onClick,
        containerColor = CardWhite,
        elevation = 3.dp,
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 18.dp),
        modifier = modifier.heightIn(min = 148.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = DeepTeal,
                modifier = Modifier.size(42.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SeniorContactsTabContent(
    contacts: List<CloseContact>,
    onOpenCloseContacts: () -> Unit,
    onCallContact: (CloseContact) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.contacts_title),
            style = MaterialTheme.typography.headlineLarge.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = stringResource(R.string.contacts_subtitle),
            style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary)
        )

        Button(
            onClick = onOpenCloseContacts,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.contacts_add_edit_button),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        if (contacts.isEmpty()) {
            SaathiSurfaceCard(
                contentPadding = PaddingValues(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.contacts_empty_message),
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.contacts_empty_hint),
                    style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary)
                )
            }
        }

        contacts.forEach { contact ->
            val (bg, tint) = contact.avatarColors
            SaathiSurfaceCard(
                contentPadding = PaddingValues(16.dp),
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
                        ContactAvatarCircle(
                            initials = contact.initials,
                            backgroundColor = bg,
                            contentColor = tint,
                            photoUri = contact.photoUri,
                            size = 58.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = contact.name,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "${contact.relationship.localizedLabel()} • ${contact.phone}",
                                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                            )
                        }
                    }

                    Surface(
                        onClick = { onCallContact(contact) },
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = DeepTeal
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = stringResource(R.string.common_call),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeniorSettingsTabContent(
    state: SaathiUiState,
    onRequestSosPermissions: () -> Unit,
    onOpenAppPermissionsSettings: () -> Unit,
    onSetDefaultLauncher: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTextSize: (ElderlyTextSize) -> Unit,
    onToggleAutoCheckLinks: () -> Unit,
    onToggleDailyReminder: () -> Unit,
    onToggleLocationSharing: () -> Unit,
    onGeneratePairingCode: () -> Unit,
    onRespondToPairingRequest: (String, Boolean) -> Unit,
    onRevokeFamilyMember: (String) -> Unit,
    onOpenInterestsPreferences: () -> Unit,
    onSwitchRole: () -> Unit
) {
    val cfg = state.remoteConfig
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = stringResource(R.string.settings_subtitle),
            style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary)
        )

        // Language selector (elderly user can also change their own language anytime)
        SaathiSurfaceCard(
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Language, contentDescription = null, tint = DeepTeal, modifier = Modifier.size(26.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.lang_section_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    val selected = cfg.preferredLanguage == lang
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectLanguage(lang) },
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
                                text = lang.nativeLabel,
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
        }

        // Senior's own Interests & Preferences view/edit entry point
        SaathiSurfaceCard(
            onClick = onOpenInterestsPreferences,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.interests_senior_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = if (cfg.interests.isNotEmpty()) {
                            stringResource(R.string.interests_senior_count, cfg.interests.size)
                        } else {
                            stringResource(R.string.interests_senior_desc)
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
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

        // Text Size selector
        SaathiSurfaceCard(
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.settings_text_size),
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElderlyTextSize.entries.forEach { size ->
                    val selected = cfg.textSize == size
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
        }

        val allSosPermissionsGranted = state.hasSmsPermission &&
            state.hasPhoneStatePermission &&
            state.hasLocationPermission

        SaathiSurfaceCard(
            onClick = {
                if (!allSosPermissionsGranted) {
                    onRequestSosPermissions()
                } else {
                    onOpenAppPermissionsSettings()
                }
            },
            containerColor = if (allSosPermissionsGranted) SafeGreenBg else WarmAmberBg,
            borderColor = if (allSosPermissionsGranted) {
                SafeGreenAccent.copy(alpha = 0.35f)
            } else {
                WarmAmberAccent.copy(alpha = 0.4f)
            },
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
                    Icon(
                        imageVector = Icons.Rounded.Sms,
                        contentDescription = null,
                        tint = if (allSosPermissionsGranted) SafeGreenAccent else WarmAmberAccent,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.settings_sos_permissions_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = stringResource(
                                if (allSosPermissionsGranted) {
                                    R.string.settings_sos_permissions_ok
                                } else {
                                    R.string.settings_sos_permissions_needed
                                }
                            ),
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                StatusPill(
                    text = stringResource(
                        if (allSosPermissionsGranted) R.string.common_allowed else R.string.common_allow
                    ),
                    backgroundColor = if (allSosPermissionsGranted) SafeGreenAccent else WarmAmberAccent,
                    contentColor = Color.White,
                    showDot = false
                )
            }
        }

        SaathiSurfaceCard(
            onClick = onSetDefaultLauncher,
            containerColor = if (state.isDefaultLauncher) SafeGreenBg else DeepTealContainer.copy(alpha = 0.65f),
            borderColor = if (state.isDefaultLauncher) SafeGreenAccent.copy(alpha = 0.35f) else DeepTeal.copy(alpha = 0.35f),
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
                    Icon(
                        imageVector = Icons.Rounded.HomeWork,
                        contentDescription = null,
                        tint = if (state.isDefaultLauncher) SafeGreenAccent else DeepTeal,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(
                                if (state.isDefaultLauncher) R.string.settings_launcher_active else R.string.settings_launcher_set
                            ),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = stringResource(
                                if (state.isDefaultLauncher) R.string.settings_launcher_active_desc else R.string.settings_launcher_set_desc
                            ),
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                StatusPill(
                    text = stringResource(if (state.isDefaultLauncher) R.string.common_active else R.string.common_enable),
                    backgroundColor = if (state.isDefaultLauncher) SafeGreenAccent else DeepTeal,
                    contentColor = Color.White,
                    showDot = false
                )
            }
        }

        SeniorToggleCard(
            title = stringResource(R.string.settings_scam_warn),
            description = stringResource(R.string.settings_scam_warn_desc),
            checked = cfg.scamLinkWarnings,
            onToggle = onToggleAutoCheckLinks
        )
        SeniorToggleCard(
            title = stringResource(R.string.settings_daily_reminder),
            description = stringResource(R.string.settings_daily_reminder_desc),
            checked = cfg.dailyCheckInReminder,
            onToggle = onToggleDailyReminder
        )
        SeniorToggleCard(
            title = stringResource(R.string.settings_location_sharing),
            description = stringResource(R.string.settings_location_sharing_desc),
            checked = cfg.locationSharingEnabled,
            onToggle = onToggleLocationSharing
        )

        SaathiSurfaceCard(
            onClick = onOpenSystemSettings,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneAndroid,
                    contentDescription = null,
                    tint = DeepTeal,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.settings_system_settings),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = stringResource(R.string.settings_system_settings_desc),
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )
                }
            }
        }

        // Secure 8-Digit Family Pairing (Code Generator, Pending Approvals & Linked Family)
        SaathiSurfaceCard(
            contentPadding = PaddingValues(18.dp),
            borderColor = DeepTeal.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Groups, contentDescription = null, tint = DeepTeal, modifier = Modifier.size(26.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.pairing_section_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            val generatedCode = state.generatedPairingCode
            if (generatedCode != null && state.pairingCodeRemainingSeconds > 0) {
                val mins = state.pairingCodeRemainingSeconds / 60
                val secs = state.pairingCodeRemainingSeconds % 60
                val formattedCode = generatedCode.code.chunked(4).joinToString(" ")
                val formattedTimer = String.format("%02d:%02d", mins, secs)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(DeepTealContainer)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formattedCode,
                            style = MaterialTheme.typography.displaySmall.copy(
                                color = DeepTeal,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        StatusPill(
                            text = stringResource(R.string.pairing_expires_in, formattedTimer),
                            backgroundColor = Color.White,
                            contentColor = DeepTeal,
                            showDot = false
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.pairing_share_hint),
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            Button(
                onClick = onGeneratePairingCode,
                enabled = !state.isGeneratingPairingCode,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
            ) {
                Text(
                    text = stringResource(R.string.pairing_generate_code),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            if (state.pairingStatusMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = state.pairingStatusMessage,
                    style = MaterialTheme.typography.bodySmall.copy(color = EmergencyRed)
                )
            }

            if (state.incomingPairingRequests.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.pairing_pending_requests),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                state.incomingPairingRequests.forEach { req ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(LightBlue.copy(alpha = 0.55f))
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.pairing_wants_to_connect,
                                    req.familyName,
                                    req.relationship.localizedLabel()
                                ),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onRespondToPairingRequest(req.requestId, true) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
                                ) {
                                    Text(stringResource(R.string.pairing_approve), color = Color.White)
                                }
                                OutlinedButton(
                                    onClick = { onRespondToPairingRequest(req.requestId, false) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.pairing_reject), color = EmergencyRed)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.pairing_linked_family, state.linkedFamilyMembers.size),
                style = MaterialTheme.typography.titleSmall.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            if (state.linkedFamilyMembers.isEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.pairing_no_family_yet),
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                state.linkedFamilyMembers.forEach { member ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.familyName,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = member.relationship.localizedLabel(),
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                        }
                        TextButton(onClick = { onRevokeFamilyMember(member.familyUid) }) {
                            Text(stringResource(R.string.pairing_remove), color = EmergencyRed)
                        }
                    }
                }
            }
        }

        SaathiSurfaceCard(
            onClick = onSwitchRole,
            containerColor = LightBlue.copy(alpha = 0.65f),
            borderColor = LightBlueAccent.copy(alpha = 0.35f),
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = LightBlueAccent,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.settings_switch_role),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = stringResource(R.string.settings_switch_role_desc),
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )
                }
            }
        }
    }
}

@Composable
private fun SeniorToggleCard(
    title: String,
    description: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    SaathiSurfaceCard(
        onClick = onToggle,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(checkedTrackColor = DeepTeal)
            )
        }
    }
}

@Composable
private fun SeniorBottomNavBar(
    selectedTab: SeniorTab,
    onSelectTab: (SeniorTab) -> Unit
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
                Triple(SeniorTab.HOME, stringResource(R.string.nav_home), Icons.Rounded.Home),
                Triple(SeniorTab.CONTACTS, stringResource(R.string.nav_contacts), Icons.Rounded.Contacts),
                Triple(SeniorTab.SETTINGS, stringResource(R.string.nav_settings), Icons.Rounded.Settings)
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

@Composable
private fun VoiceAssistantSheetContent(
    voiceReply: String,
    onCallFirstContact: () -> Unit,
    onOpenGuard: () -> Unit,
    onSendCheckIn: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 12.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(DeepTeal),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(36.dp)
            )
        }

        Text(
            text = stringResource(R.string.voice_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(DeepTealContainer.copy(alpha = 0.5f))
                .padding(16.dp)
        ) {
            Text(
                text = voiceReply,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium
                )
            )
        }

        listOf(
            stringResource(R.string.voice_prompt_call) to onCallFirstContact,
            stringResource(R.string.voice_prompt_guard) to onOpenGuard,
            stringResource(R.string.voice_prompt_checkin) to onSendCheckIn
        ).forEach { (prompt, action) ->
            Button(
                onClick = action,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CardWhite,
                    contentColor = DeepTeal
                ),
                border = BorderStroke(1.dp, BorderSoft)
            ) {
                Text(
                    text = "\"$prompt\"",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = DeepTeal,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        OutlinedButton(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
            shape = CircleShape
        ) {
            Text(stringResource(R.string.common_done), color = TextSecondary, textAlign = TextAlign.Center)
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun DailyQuoteCard(
    userKey: String
) {
    var currentDate by remember { mutableStateOf(LocalDate.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            val now = ZonedDateTime.now(ZoneId.systemDefault())
            val nextMidnight = currentDate.plusDays(1).atStartOfDay(ZoneId.systemDefault())
            val delayMs = Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L)
            delay(delayMs)
            currentDate = LocalDate.now()
        }
    }

    val quotes = stringArrayResource(R.array.daily_inspirational_quotes)
    val quoteIndex = remember(userKey, currentDate, quotes.size) {
        DailyQuoteSelector.selectIndex(
            userKey = userKey,
            date = currentDate,
            quoteCount = quotes.size
        )
    }
    val dailyQuote = quotes.getOrElse(quoteIndex) {
        "Let today surprise you with something beautiful."
    }

    SaathiSurfaceCard(
        containerColor = WarmSand,
        borderColor = DeepTeal.copy(alpha = 0.16f),
        elevation = 1.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(DeepTeal)
                )
                Text(
                    text = stringResource(R.string.home_thought_for_today),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = DeepTeal,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Text(
                text = "“$dailyQuote”",
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }
}

@Composable
private fun TodaysTasksCard(
    state: SaathiUiState,
    onMarkDone: (String) -> Unit,
    onSkipTask: (String) -> Unit
) {
    val todayIso = remember { LocalDate.now().toString() }
    val allTasks = state.familyMissions
    val pendingOverdue = allTasks.filter { it.isOverdueOn(todayIso) }
    val pendingToday = allTasks.filter {
        it.status == FamilyTaskStatus.PENDING && !it.isOverdueOn(todayIso) && it.isDueTodayOrBefore(todayIso)
    }
    val pendingUpcoming = allTasks.filter { it.isUpcomingAfter(todayIso) }
    val finishedToday = allTasks.filter {
        it.status != FamilyTaskStatus.PENDING &&
            (it.scheduledDate.isBlank() || it.scheduledDate == todayIso)
    }

    val orderedDisplayTasks = pendingOverdue + pendingToday + pendingUpcoming + finishedToday
    val pendingCount = pendingOverdue.size + pendingToday.size + pendingUpcoming.size

    SaathiSurfaceCard(
        containerColor = CardWhite,
        borderColor = DeepTeal.copy(alpha = 0.28f),
        elevation = 3.dp,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.home_todays_tasks_title),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    text = if (pendingCount > 0) {
                        stringResource(R.string.home_tasks_pending_count, pendingCount)
                    } else {
                        stringResource(R.string.task_status_done)
                    },
                    backgroundColor = if (pendingCount > 0) DeepTealContainer else SafeGreenBg,
                    contentColor = if (pendingCount > 0) DeepTeal else SafeGreenAccent,
                    showDot = pendingCount > 0
                )
            }

            if (!state.missionActionError.isNullOrBlank()) {
                Text(
                    text = state.missionActionError,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = EmergencyRed,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            if (state.isMissionsLoading && orderedDisplayTasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.CircularProgressIndicator(color = DeepTeal)
                }
            } else if (orderedDisplayTasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SafeGreenBg.copy(alpha = 0.7f))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_todays_tasks_empty),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = DeepTeal,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            } else {
                orderedDisplayTasks.forEachIndexed { index, task ->
                    SeniorMissionTaskRow(
                        number = index + 1,
                        task = task,
                        todayIso = todayIso,
                        onMarkDone = { onMarkDone(task.id) },
                        onSkip = { onSkipTask(task.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SeniorMissionTaskRow(
    number: Int,
    task: FamilyMissionTask,
    todayIso: String,
    onMarkDone: () -> Unit,
    onSkip: () -> Unit
) {
    val isPending = task.status == FamilyTaskStatus.PENDING
    val isOverdue = task.isOverdueOn(todayIso)
    val isUpcoming = task.isUpcomingAfter(todayIso)

    val rowBg = when {
        task.status == FamilyTaskStatus.COMPLETED -> SafeGreenBg.copy(alpha = 0.65f)
        task.status == FamilyTaskStatus.SKIPPED -> CreamBackground
        isOverdue -> WarmAmberBg.copy(alpha = 0.75f)
        else -> WarmSand
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(rowBg)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "$number. ${task.title}",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                if (task.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary)
                    )
                }
                val scheduleText = buildList {
                    if (isOverdue) {
                        add(stringResource(R.string.task_overdue_label, task.scheduledDate))
                    } else if (isUpcoming) {
                        add(stringResource(R.string.task_upcoming_label, task.scheduledDate))
                    }
                    if (task.scheduledTimeLabel.isNotBlank()) {
                        add(task.scheduledTimeLabel)
                    }
                }.joinToString(" • ")

                if (scheduleText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = scheduleText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = if (isOverdue) WarmAmberAccent else DeepTeal,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }

            if (!isPending) {
                StatusPill(
                    text = stringResource(
                        if (task.status == FamilyTaskStatus.COMPLETED) R.string.task_status_done
                        else R.string.task_status_skipped
                    ),
                    backgroundColor = if (task.status == FamilyTaskStatus.COMPLETED) SafeGreenBg else DeepTealContainer,
                    contentColor = if (task.status == FamilyTaskStatus.COMPLETED) SafeGreenAccent else TextSecondary,
                    showDot = false
                )
            }
        }

        if (isPending) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onMarkDone,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepTeal),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.task_action_done),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onSkip,
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, BorderSoft),
                    modifier = Modifier
                        .weight(0.85f)
                        .heightIn(min = 50.dp)
                ) {
                    Text(
                        text = stringResource(R.string.task_action_skip),
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ElderlyHomePreview() {
    SaathiTheme {
        ElderlyHomeScreen(
            state = SaathiUiState(hasSmsPermission = true, hasPhoneStatePermission = true, hasLocationPermission = true, isDefaultLauncher = true),
            onSelectTab = {},
            onStartSosCountdown = {},
            onCancelSosCountdown = {},
            onOpenSosStatus = {},
            onOpenCloseContacts = {},
            onOpenMyApps = {},
            onOpenDigitalGuard = {},
            onDailyCheckIn = {},
            onRequestAssistance = {},
            onDismissFamilyUpdatedBanner = {},
            onCallContact = {},
            onPermissionsUpdated = {},
            onSetDefaultLauncher = {},
            onOpenSystemSettings = {},
            onSelectLanguage = {},
            onSelectTextSize = {},
            onToggleAutoCheckLinks = {},
            onToggleDailyReminder = {},
            onToggleLocationSharing = {},
            onSwitchRole = {},
            onDismissBanner = {}
        )
    }
}
