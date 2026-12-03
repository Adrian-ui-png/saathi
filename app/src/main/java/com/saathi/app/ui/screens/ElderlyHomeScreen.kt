package com.saathi.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wallpaper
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.saathi.app.R
import com.saathi.app.data.WallpaperBitmapResult
import com.saathi.app.data.WallpaperStorage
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
import com.saathi.app.model.TimeGreetingPeriod
import com.saathi.app.model.TimeGreetingSelector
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
import com.saathi.app.ui.theme.SageWave
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.SoftMintAccent
import com.saathi.app.ui.theme.SunGold
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary
import com.saathi.app.ui.theme.WarmAmberAccent
import com.saathi.app.ui.theme.WarmAmberBg
import com.saathi.app.ui.theme.WarmSand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    onApplyWallpaper: (String) -> Unit = {},
    onResetWallpaper: () -> Unit = {},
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
    onToggleShakeToSos: () -> Unit = {},
    onGeneratePairingCode: () -> Unit = {},
    onRespondToPairingRequest: (String, Boolean) -> Unit = { _, _ -> },
    onRevokeFamilyMember: (String) -> Unit = {},
    onSaveCompanionMemory: (com.saathi.app.intelligence.MemoryCategory, String, String) -> Unit = { _, _, _ -> },
    onUpdateCompanionMemory: (String, String, Boolean?) -> Unit = { _, _, _ -> },
    onDeleteCompanionMemory: (String) -> Unit = {},
    onUpdatePrivacySettings: (com.saathi.app.intelligence.PrivacySharingSettings) -> Unit = {},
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
    var pendingWallpaperPreviewUri by remember { mutableStateOf<Uri?>(null) }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingWallpaperPreviewUri = uri
        }
    }

    val launchWallpaperPicker: () -> Unit = {
        runCatching {
            wallpaperPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    val wallpaperResult by produceState<WallpaperBitmapResult?>(
        initialValue = null,
        key1 = state.homeWallpaperUri
    ) {
        val uri = state.homeWallpaperUri
        value = if (uri.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                WallpaperStorage.decodeWallpaperWithLuminance(context, uri)
            }
        }
    }
    val showHomeWallpaper = state.currentSeniorTab == SeniorTab.HOME && wallpaperResult != null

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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        CreamBackground,
                        SageWave.copy(alpha = 0.28f),
                        CreamBackground
                    )
                )
            )
    ) {
        if (showHomeWallpaper) {
            val activeWallpaper = wallpaperResult!!
            Image(
                bitmap = activeWallpaper.imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            )
            val scrimStops = if (activeWallpaper.isTopDark) {
                arrayOf(
                    0.0f to Color.Black.copy(alpha = 0.44f),
                    0.28f to Color.Black.copy(alpha = 0.16f),
                    1.0f to Color.Black.copy(alpha = 0.08f)
                )
            } else {
                arrayOf(
                    0.0f to CreamBackground.copy(alpha = 0.56f),
                    0.28f to CreamBackground.copy(alpha = 0.16f),
                    1.0f to Color.Transparent
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(colorStops = scrimStops))
            )
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                SeniorBottomNavBar(
                    selectedTab = state.currentSeniorTab,
                    hasWallpaper = showHomeWallpaper,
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
                        hasWallpaper = showHomeWallpaper,
                        isWallpaperTopDark = wallpaperResult?.isTopDark == true,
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
                        onChangeWallpaperClick = launchWallpaperPicker,
                        onResetWallpaper = onResetWallpaper,
                        onOpenInterestsPreferences = onOpenInterestsPreferences,
                        onToggleAutoCheckLinks = onToggleAutoCheckLinks,
                        onToggleDailyReminder = onToggleDailyReminder,
                        onToggleLocationSharing = onToggleLocationSharing,
                        onToggleShakeToSos = onToggleShakeToSos,
                        onGeneratePairingCode = onGeneratePairingCode,
                        onRespondToPairingRequest = onRespondToPairingRequest,
                        onRevokeFamilyMember = onRevokeFamilyMember,
                        onSaveCompanionMemory = onSaveCompanionMemory,
                        onUpdateCompanionMemory = onUpdateCompanionMemory,
                        onDeleteCompanionMemory = onDeleteCompanionMemory,
                        onUpdatePrivacySettings = onUpdatePrivacySettings,
                        onSwitchRole = onSwitchRole
                    )
                }
            }
        }
    }

    val previewUri = pendingWallpaperPreviewUri
    if (previewUri != null) {
        WallpaperPreviewDialog(
            previewUri = previewUri,
            onApply = {
                val chosen = previewUri.toString()
                pendingWallpaperPreviewUri = null
                onApplyWallpaper(chosen)
            },
            onChooseAnother = {
                pendingWallpaperPreviewUri = null
                launchWallpaperPicker()
            },
            onDismiss = { pendingWallpaperPreviewUri = null }
        )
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

private fun glassBackgroundBrush(
    hasWallpaper: Boolean,
    tint: Color = CardWhite
): Brush {
    val topAlpha = if (hasWallpaper) 0.74f else 0.88f
    val bottomAlpha = if (hasWallpaper) 0.64f else 0.80f
    return Brush.verticalGradient(
        colors = listOf(
            tint.copy(alpha = topAlpha),
            tint.copy(alpha = bottomAlpha)
        )
    )
}

private fun glassBorderBrush(
    hasWallpaper: Boolean,
    accentBorder: Color? = null
): Brush =
    Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (hasWallpaper) 0.84f else 0.90f),
            (accentBorder ?: BorderSoft).copy(alpha = if (hasWallpaper) 0.48f else 0.62f)
        )
    )

@Composable
private fun SeniorHomeTabContent(
    state: SaathiUiState,
    hasWallpaper: Boolean,
    isWallpaperTopDark: Boolean,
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

    val useLightHeaderInk = hasWallpaper && isWallpaperTopDark
    val headerTextColor = if (useLightHeaderInk) Color(0xFFFFFCF7) else TextPrimary
    val quoteHeadingColor = if (useLightHeaderInk) Color(0xFFDCECE4) else DeepTeal
    val headerShadow = when {
        useLightHeaderInk -> Shadow(
            color = Color.Black.copy(alpha = 0.50f),
            offset = Offset(0f, 1.5f),
            blurRadius = 6f
        )
        hasWallpaper -> Shadow(
            color = CreamBackground.copy(alpha = 0.80f),
            offset = Offset(0f, 1f),
            blurRadius = 5f
        )
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting + Daily Inspirational Quote: left-aligned directly over the wallpaper (no surrounding box)
        var currentHour by remember { mutableIntStateOf(LocalTime.now().hour) }
        val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    currentHour = LocalTime.now().hour
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        LaunchedEffect(Unit) {
            while (true) {
                currentHour = LocalTime.now().hour
                delay(30_000L)
            }
        }
        val greetingPeriod = TimeGreetingSelector.periodForHour(currentHour)
        val greetingRes = when (greetingPeriod) {
            TimeGreetingPeriod.MORNING -> R.string.home_good_morning
            TimeGreetingPeriod.AFTERNOON -> R.string.home_good_afternoon
            TimeGreetingPeriod.EVENING -> R.string.home_good_evening
            TimeGreetingPeriod.NIGHT -> R.string.home_good_night
        }
        val greetingIcon = when (greetingPeriod) {
            TimeGreetingPeriod.MORNING, TimeGreetingPeriod.AFTERNOON -> Icons.Rounded.WbSunny
            TimeGreetingPeriod.EVENING, TimeGreetingPeriod.NIGHT -> Icons.Rounded.NightsStay
        }
        val greetingIconTint = when (greetingPeriod) {
            TimeGreetingPeriod.MORNING, TimeGreetingPeriod.AFTERNOON -> SunGold
            TimeGreetingPeriod.EVENING -> WarmAmberAccent
            TimeGreetingPeriod.NIGHT -> LightBlueAccent
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 2.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = greetingIcon,
                    contentDescription = null,
                    tint = greetingIconTint,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(greetingRes),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        color = headerTextColor,
                        fontWeight = FontWeight.Bold,
                        shadow = headerShadow
                    )
                )
            }

            DailyQuoteSection(
                userKey = cfg.elderlyId.ifBlank { state.currentUser?.uid.orEmpty() },
                headingColor = quoteHeadingColor,
                quoteColor = headerTextColor.copy(alpha = 0.94f),
                textShadow = headerShadow
            )
        }

        // Friendly remote-update notification banner when family updates settings
        AnimatedVisibility(visible = state.showFamilyUpdatedBanner) {
            SaathiSurfaceCard(
                backgroundBrush = glassBackgroundBrush(hasWallpaper, SoftMint),
                borderBrush = glassBorderBrush(hasWallpaper, SoftMintAccent),
                elevation = 0.dp,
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
                    backgroundBrush = glassBackgroundBrush(hasWallpaper, LightBlue),
                    borderBrush = glassBorderBrush(hasWallpaper, LightBlueAccent),
                    elevation = 0.dp,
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

        // Giant Red SOS Card (translucent warm emergency red)
        SosHeroBannerButton(
            isSosActive = state.isSosActive,
            onClick = onSosClick,
            containerAlpha = if (hasWallpaper) 0.88f else 0.94f,
            borderStroke = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.36f))
        )

        // Prominent "Today's Tasks" Card assigned by Family
        TodaysTasksCard(
            state = state,
            hasWallpaper = hasWallpaper,
            onMarkDone = { taskId -> onUpdateMissionStatus(taskId, FamilyTaskStatus.COMPLETED) },
            onSkipTask = { taskId -> onUpdateMissionStatus(taskId, FamilyTaskStatus.SKIPPED) }
        )

        // Row 1: Call Family + Live Digital Clock (Contacts remain directly accessible in the bottom dock)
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
                    hasWallpaper = hasWallpaper,
                    onClick = onCallFamilyClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
            DigitalClockSquareCard(
                hasWallpaper = hasWallpaper,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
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
                        hasWallpaper = hasWallpaper,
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
                        hasWallpaper = hasWallpaper,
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
                        backgroundBrush = glassBackgroundBrush(
                            hasWallpaper,
                            if (state.hasCheckedInToday) SafeGreenBg else CardWhite
                        ),
                        borderBrush = glassBorderBrush(
                            hasWallpaper,
                            if (state.hasCheckedInToday) SafeGreenAccent else null
                        ),
                        elevation = 0.dp,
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
                        backgroundBrush = glassBackgroundBrush(hasWallpaper, CardWhite),
                        borderBrush = glassBorderBrush(hasWallpaper),
                        elevation = 0.dp,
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
                backgroundBrush = glassBackgroundBrush(hasWallpaper, SoftMint),
                borderBrush = glassBorderBrush(hasWallpaper, DeepTeal),
                elevation = 0.dp,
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
            backgroundBrush = glassBackgroundBrush(
                hasWallpaper,
                if (state.lastAssistanceRequestedTime != null) SoftMint else LightBlue
            ),
            borderBrush = glassBorderBrush(
                hasWallpaper,
                if (state.lastAssistanceRequestedTime != null) DeepTeal else LightBlueAccent
            ),
            elevation = 0.dp,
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
                backgroundBrush = glassBackgroundBrush(hasWallpaper, WarmAmberBg),
                borderBrush = glassBorderBrush(hasWallpaper, WarmAmberAccent),
                elevation = 0.dp,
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
                backgroundBrush = glassBackgroundBrush(hasWallpaper, DeepTealContainer),
                borderBrush = glassBorderBrush(hasWallpaper, DeepTeal),
                elevation = 0.dp,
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
                backgroundBrush = glassBackgroundBrush(hasWallpaper, SafeGreenBg),
                borderBrush = glassBorderBrush(hasWallpaper, SafeGreenAccent),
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
    hasWallpaper: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SaathiSurfaceCard(
        onClick = onClick,
        backgroundBrush = glassBackgroundBrush(hasWallpaper, CardWhite),
        borderBrush = glassBorderBrush(hasWallpaper),
        elevation = 0.dp,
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
private fun DigitalClockSquareCard(
    hasWallpaper: Boolean = false,
    modifier: Modifier = Modifier
) {
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                now = ZonedDateTime.now()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val current = ZonedDateTime.now()
            now = current
            val msToNextMinuteOrSecond = 1_000L - (current.nano / 1_000_000L)
            delay(msToNextMinuteOrSecond.coerceIn(200L, 1_000L))
        }
    }

    val locale = Locale.getDefault()
    val timeText = remember(now.hour, now.minute, locale) {
        now.format(DateTimeFormatter.ofPattern("h:mm", locale))
    }
    val amPmText = remember(now.hour, locale) {
        now.format(DateTimeFormatter.ofPattern("a", locale)).uppercase(locale)
    }
    val secondsText = remember(now.second, locale) {
        String.format(locale, ":%02d", now.second)
    }
    val dateText = remember(now.toLocalDate(), locale) {
        now.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))
    }

    SaathiSurfaceCard(
        backgroundBrush = glassBackgroundBrush(hasWallpaper, CardWhite),
        borderBrush = glassBorderBrush(hasWallpaper),
        elevation = 0.dp,
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 16.dp),
        modifier = modifier.heightIn(min = 148.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = timeText,
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 32.sp,
                        lineHeight = 36.sp,
                        color = DeepTeal,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    )
                )
                Spacer(modifier = Modifier.width(3.dp))
                Column(
                    modifier = Modifier.padding(bottom = 3.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = amPmText,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = DeepTeal,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    Text(
                        text = secondsText,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = dateText,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall.copy(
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
    onChangeWallpaperClick: () -> Unit = {},
    onResetWallpaper: () -> Unit = {},
    onToggleAutoCheckLinks: () -> Unit,
    onToggleDailyReminder: () -> Unit,
    onToggleLocationSharing: () -> Unit,
    onToggleShakeToSos: () -> Unit,
    onGeneratePairingCode: () -> Unit,
    onRespondToPairingRequest: (String, Boolean) -> Unit,
    onRevokeFamilyMember: (String) -> Unit,
    onOpenInterestsPreferences: () -> Unit,
    onSaveCompanionMemory: (com.saathi.app.intelligence.MemoryCategory, String, String) -> Unit,
    onUpdateCompanionMemory: (String, String, Boolean?) -> Unit,
    onDeleteCompanionMemory: (String) -> Unit,
    onUpdatePrivacySettings: (com.saathi.app.intelligence.PrivacySharingSettings) -> Unit,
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

        // Custom Home Screen Wallpaper card (Grandpa can change or reset anytime independently)
        HomeWallpaperSettingsCard(
            wallpaperUri = state.homeWallpaperUri,
            onChangeWallpaper = onChangeWallpaperClick,
            onResetWallpaper = onResetWallpaper
        )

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
        SeniorToggleCard(
            title = stringResource(R.string.settings_shake_sos),
            description = stringResource(R.string.settings_shake_sos_desc),
            checked = state.shakeToSosEnabled,
            onToggle = onToggleShakeToSos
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
                if (state.isGeneratingPairingCode) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = stringResource(R.string.pairing_generate_code),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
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

        SeniorMemoryAndPrivacySection(
            state = state,
            onSaveMemory = onSaveCompanionMemory,
            onUpdateMemory = onUpdateCompanionMemory,
            onDeleteMemory = onDeleteCompanionMemory,
            onUpdatePrivacySettings = onUpdatePrivacySettings
        )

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
    hasWallpaper: Boolean = false,
    onSelectTab: (SeniorTab) -> Unit
) {
    val dockShape = CircleShape
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp)
    ) {
        Surface(
            color = CardWhite.copy(alpha = if (hasWallpaper) 0.78f else 0.90f),
            shape = dockShape,
            shadowElevation = 0.dp,
            border = BorderStroke(
                width = 1.dp,
                color = if (hasWallpaper) Color.White.copy(alpha = 0.70f) else BorderSoft.copy(alpha = 0.85f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 12.dp,
                    shape = dockShape,
                    clip = false,
                    ambientColor = Color(0xFF0B4934).copy(alpha = 0.16f),
                    spotColor = Color(0xFF0B4934).copy(alpha = 0.20f)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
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
                    val inactiveColor = TextPrimary.copy(alpha = 0.78f)
                    Surface(
                        onClick = { onSelectTab(tab) },
                        shape = dockShape,
                        color = if (selected) DeepTeal else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (selected) Color.White else inactiveColor,
                                modifier = Modifier.size(23.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    color = if (selected) Color.White else inactiveColor,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                )
                            )
                        }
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
private fun DailyQuoteSection(
    userKey: String,
    headingColor: Color,
    quoteColor: Color,
    textShadow: Shadow?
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stringResource(R.string.home_thought_for_today),
            textAlign = TextAlign.Start,
            style = MaterialTheme.typography.titleSmall.copy(
                color = headingColor,
                fontWeight = FontWeight.Bold,
                shadow = textShadow
            )
        )
        Text(
            text = "“$dailyQuote”",
            textAlign = TextAlign.Start,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                lineHeight = 26.sp,
                color = quoteColor,
                fontWeight = FontWeight.Medium,
                shadow = textShadow
            )
        )
    }
}

@Composable
private fun TodaysTasksCard(
    state: SaathiUiState,
    hasWallpaper: Boolean = false,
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
        backgroundBrush = glassBackgroundBrush(hasWallpaper, CardWhite),
        borderBrush = glassBorderBrush(hasWallpaper, DeepTeal),
        elevation = 0.dp,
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
        task.status == FamilyTaskStatus.COMPLETED -> SafeGreenBg.copy(alpha = 0.68f)
        task.status == FamilyTaskStatus.SKIPPED -> CreamBackground.copy(alpha = 0.68f)
        isOverdue -> WarmAmberBg.copy(alpha = 0.72f)
        else -> WarmSand.copy(alpha = 0.72f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(rowBg)
            .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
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

@Composable
private fun HomeWallpaperSettingsCard(
    wallpaperUri: String?,
    onChangeWallpaper: () -> Unit,
    onResetWallpaper: () -> Unit
) {
    val context = LocalContext.current
    val thumbResult by produceState<WallpaperBitmapResult?>(
        initialValue = null,
        key1 = wallpaperUri
    ) {
        value = if (wallpaperUri.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                WallpaperStorage.decodeWallpaperWithLuminance(context, wallpaperUri, maxDimensionPx = 320)
            }
        }
    }

    SaathiSurfaceCard(
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 56.dp, height = 78.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(WarmSand)
                        .border(1.dp, BorderSoft, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val thumb = thumbResult
                    if (thumb != null) {
                        Image(
                            bitmap = thumb.imageBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Wallpaper,
                            contentDescription = null,
                            tint = DeepTeal,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_wallpaper_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = stringResource(
                            if (wallpaperUri.isNullOrBlank()) {
                                R.string.settings_wallpaper_desc_default
                            } else {
                                R.string.settings_wallpaper_desc_custom
                            }
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onChangeWallpaper,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepTeal),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wallpaper,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_change_wallpaper),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!wallpaperUri.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onResetWallpaper,
                        shape = CircleShape,
                        border = BorderStroke(1.2.dp, BorderSoft),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_reset_wallpaper),
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperPreviewDialog(
    previewUri: Uri,
    onApply: () -> Unit,
    onChooseAnother: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val previewResult by produceState<WallpaperBitmapResult?>(
        initialValue = null,
        key1 = previewUri
    ) {
        value = withContext(Dispatchers.IO) {
            WallpaperStorage.decodeWallpaperWithLuminance(
                context = context,
                uriString = previewUri.toString(),
                maxDimensionPx = 1280
            )
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = CreamBackground,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.wallpaper_preview_title),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = stringResource(R.string.wallpaper_preview_hint),
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                )

                val decoded = previewResult
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(WarmSand)
                        .border(1.5.dp, BorderSoft, RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (decoded != null) {
                        Image(
                            bitmap = decoded.imageBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        val scrim = if (decoded.isTopDark) {
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.10f))
                            )
                        } else {
                            Brush.verticalGradient(
                                listOf(CreamBackground.copy(alpha = 0.55f), Color.Transparent)
                            )
                        }
                        Box(modifier = Modifier.fillMaxSize().background(scrim))

                        val headerColor = if (decoded.isTopDark) Color(0xFFFFFCF7) else TextPrimary
                        val quoteSubColor = if (decoded.isTopDark) Color(0xFFDCECE4) else DeepTeal
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Preview left-aligned greeting + boxless quote
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.WbSunny,
                                        contentDescription = null,
                                        tint = SunGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.home_good_morning),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = headerColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.home_thought_for_today),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = quoteSubColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "“Let today surprise you with something beautiful.”",
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = headerColor.copy(alpha = 0.94f),
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }

                            // Miniature translucent glass cards preview
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(EmergencyRed.copy(alpha = 0.88f))
                                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_sos),
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(glassBackgroundBrush(hasWallpaper = true, tint = CardWhite))
                                        .border(1.dp, glassBorderBrush(hasWallpaper = true), RoundedCornerShape(14.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_todays_tasks_title),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    } else {
                        androidx.compose.material3.CircularProgressIndicator(color = DeepTeal)
                    }
                }

                Button(
                    onClick = onApply,
                    enabled = decoded != null,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepTeal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Text(
                        text = stringResource(R.string.wallpaper_apply_button),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onChooseAnother,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.wallpaper_choose_another),
                            color = DeepTeal,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 46.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.common_cancel),
                            color = TextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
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
