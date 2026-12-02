package com.saathi.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saathi.app.model.FamilyContact
import com.saathi.app.model.SeniorTab
import com.saathi.app.state.SaathiUiState
import com.saathi.app.ui.components.ContactAvatarCircle
import com.saathi.app.ui.components.FamilyShortcutTile
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.components.SectionHeader
import com.saathi.app.ui.components.SosHeroBannerButton
import com.saathi.app.ui.components.StatusPill
import com.saathi.app.ui.theme.BorderSoft
import com.saathi.app.ui.theme.CardWhite
import com.saathi.app.ui.theme.CreamBackground
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.LightBlue
import com.saathi.app.ui.theme.LightBlueAccent
import com.saathi.app.ui.theme.SaathiTheme
import com.saathi.app.ui.theme.SafeGreenAccent
import com.saathi.app.ui.theme.SafeGreenBg
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.SoftMintAccent
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary
import com.saathi.app.ui.theme.WarmAmberAccent
import com.saathi.app.ui.theme.WarmAmberBg
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElderlyHomeScreen(
    state: SaathiUiState,
    onSelectTab: (SeniorTab) -> Unit,
    onOpenSos: () -> Unit,
    onOpenMyApps: () -> Unit,
    onOpenDigitalGuard: () -> Unit,
    onDailyCheckIn: () -> Unit,
    onCallContact: (FamilyContact) -> Unit,
    onSetDefaultLauncher: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onToggleLargeText: () -> Unit,
    onToggleAutoCheckLinks: () -> Unit,
    onToggleDailyReminder: () -> Unit,
    onToggleLocationSharing: () -> Unit,
    onSwitchRole: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showVoiceSheet by remember { mutableStateOf(false) }
    var voiceReply by remember { mutableStateOf("Tap a question below or speak naturally.") }
    val snackbarHostState = remember { SnackbarHostState() }

    // Act as a real Android Home Launcher: Back from Contacts/Settings returns to Home; Back on Home stays on Home.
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
                    onOpenSos = onOpenSos,
                    onCallFamilyClick = { onSelectTab(SeniorTab.CONTACTS) },
                    onMyAppsClick = onOpenMyApps,
                    onOpenDigitalGuard = onOpenDigitalGuard,
                    onDailyCheckIn = onDailyCheckIn,
                    onVoiceAssistantClick = { showVoiceSheet = true },
                    onSetDefaultLauncher = onSetDefaultLauncher,
                    onCallContact = onCallContact
                )

                SeniorTab.CONTACTS -> SeniorContactsTabContent(
                    contacts = state.familyContacts,
                    onCallContact = onCallContact
                )

                SeniorTab.SETTINGS -> SeniorSettingsTabContent(
                    state = state,
                    onSetDefaultLauncher = onSetDefaultLauncher,
                    onOpenSystemSettings = onOpenSystemSettings,
                    onToggleLargeText = onToggleLargeText,
                    onToggleAutoCheckLinks = onToggleAutoCheckLinks,
                    onToggleDailyReminder = onToggleDailyReminder,
                    onToggleLocationSharing = onToggleLocationSharing,
                    onSwitchRole = onSwitchRole
                )
            }
        }
    }

    if (showVoiceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showVoiceSheet = false },
            containerColor = CreamBackground,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            VoiceAssistantSheetContent(
                voiceReply = voiceReply,
                onPromptSelect = { prompt ->
                    when (prompt) {
                        "Call Aarav" -> {
                            voiceReply = "Calling Aarav Sharma (Son) now..."
                            state.familyContacts.firstOrNull()?.let(onCallContact)
                            showVoiceSheet = false
                        }
                        "Check a suspicious message" -> {
                            showVoiceSheet = false
                            onOpenDigitalGuard()
                        }
                        "Send my Daily Check-in" -> {
                            onDailyCheckIn()
                            voiceReply = "Done! Aarav and Meera know you are doing well today."
                        }
                    }
                },
                onClose = { showVoiceSheet = false }
            )
        }
    }
}

@Composable
private fun SeniorHomeTabContent(
    state: SaathiUiState,
    onOpenSos: () -> Unit,
    onCallFamilyClick: () -> Unit,
    onMyAppsClick: () -> Unit,
    onOpenDigitalGuard: () -> Unit,
    onDailyCheckIn: () -> Unit,
    onVoiceAssistantClick: () -> Unit,
    onSetDefaultLauncher: () -> Unit,
    onCallContact: (FamilyContact) -> Unit
) {
    val now = remember { LocalDateTime.now() }
    val dateLabel = remember(now) {
        now.format(DateTimeFormatter.ofPattern("EEEE, d MMM"))
    }
    val timeLabel = remember(now) {
        now.format(DateTimeFormatter.ofPattern("h:mm a"))
    }
    val titleScale = if (state.remoteSettings.largeTextEnabled) 1.06f else 1f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Greeting + Date, Time & Battery Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Good morning!",
                    style = MaterialTheme.typography.displaySmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = (32 * titleScale).sp
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Namaste, ${state.elderlyProfile.honorificName}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = DeepTeal,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, BorderSoft),
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = DeepTeal,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = "Battery",
                            tint = SoftMintAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${state.deviceBatteryPercent}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = SoftMintAccent,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }

        // Default Phone Launcher Prompt (shown until Saathi is active Home App)
        if (!state.isDefaultLauncher) {
            SaathiSurfaceCard(
                onClick = onSetDefaultLauncher,
                containerColor = DeepTealContainer.copy(alpha = 0.65f),
                borderColor = DeepTeal.copy(alpha = 0.35f),
                elevation = 2.dp,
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
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(DeepTeal),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HomeWork,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Use Saathi as Your Home Screen",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Tap here to set Saathi as your phone launcher",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                        }
                    }
                    StatusPill(
                        text = "Set",
                        backgroundColor = DeepTeal,
                        contentColor = Color.White,
                        showDot = false
                    )
                }
            }
        }

        // Prominent SOS Emergency Button
        SosHeroBannerButton(
            isSosActive = state.isSosActive,
            onClick = onOpenSos
        )

        // Photo-based Family Contact Shortcuts
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(
                title = "Family Shortcuts",
                actionText = "See all",
                onActionClick = onCallFamilyClick
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(state.familyContacts, key = { it.id }) { contact ->
                    FamilyShortcutTile(
                        contact = contact,
                        onClick = { onCallContact(contact) }
                    )
                }
            }
        }

        // Large Action Cards
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(title = "Easy Actions")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SeniorActionCard(
                    title = "Call Family",
                    subtitle = "Tap to dial",
                    icon = Icons.Rounded.Call,
                    iconBg = SoftMint,
                    iconTint = SoftMintAccent,
                    onClick = onCallFamilyClick,
                    modifier = Modifier.weight(1f)
                )
                SeniorActionCard(
                    title = "My Apps",
                    subtitle = "Simple icons",
                    icon = Icons.Rounded.Apps,
                    iconBg = LightBlue,
                    iconTint = LightBlueAccent,
                    onClick = onMyAppsClick,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SeniorActionCard(
                    title = "Digital Guard",
                    subtitle = "Check links",
                    icon = Icons.Rounded.Shield,
                    iconBg = DeepTealContainer,
                    iconTint = DeepTeal,
                    onClick = onOpenDigitalGuard,
                    modifier = Modifier.weight(1f)
                )
                SeniorActionCard(
                    title = "Daily Check-in",
                    subtitle = if (state.hasCheckedInToday) {
                        "Done at ${state.lastCheckInTime ?: "Today"}"
                    } else {
                        "Tap: I'm okay"
                    },
                    icon = if (state.hasCheckedInToday) Icons.Rounded.CheckCircle else Icons.Rounded.Favorite,
                    iconBg = if (state.hasCheckedInToday) SafeGreenBg else WarmAmberBg,
                    iconTint = if (state.hasCheckedInToday) SafeGreenAccent else WarmAmberAccent,
                    cardBg = if (state.hasCheckedInToday) SafeGreenBg.copy(alpha = 0.55f) else CardWhite,
                    onClick = onDailyCheckIn,
                    modifier = Modifier.weight(1f)
                )
            }

            // Full-width Voice Assistant Card
            SaathiSurfaceCard(
                onClick = onVoiceAssistantClick,
                containerColor = CardWhite,
                borderColor = DeepTeal.copy(alpha = 0.25f),
                elevation = 3.dp,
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
                                .size(58.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(DeepTeal),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Voice Assistant",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "Voice Assistant",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Tap and speak — \"Call Aarav\" or \"Is this safe?\"",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = TextSecondary
                                )
                            )
                        }
                    }

                    StatusPill(
                        text = "Speak",
                        backgroundColor = DeepTealContainer,
                        contentColor = DeepTeal,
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
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Morning check-in sent at ${state.lastCheckInTime}. Your family is reassured.",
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
private fun SeniorActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardBg: Color = CardWhite
) {
    SaathiSurfaceCard(
        onClick = onClick,
        containerColor = cardBg,
        elevation = 3.dp,
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(18.dp),
        modifier = modifier.height(150.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(30.dp)
                )
            }

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = TextSecondary
                    )
                )
            }
        }
    }
}

@Composable
private fun SeniorContactsTabContent(
    contacts: List<FamilyContact>,
    onCallContact: (FamilyContact) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Family Contacts",
            style = MaterialTheme.typography.headlineLarge.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = "Tap the green Call button next to anyone you want to talk to.",
            style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary)
        )

        contacts.forEach { contact ->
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
                            backgroundColor = contact.avatarBg,
                            contentColor = contact.avatarTint,
                            size = 62.dp,
                            isAvailable = contact.isAvailable,
                            isPrimaryEmergency = contact.isPrimaryEmergency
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
                                text = contact.relation,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    color = DeepTeal,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            Text(
                                text = contact.phone,
                                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                            )
                        }
                    }

                    Button(
                        onClick = { onCallContact(contact) },
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SafeGreenAccent),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "Call ${contact.name}",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Call",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeniorSettingsTabContent(
    state: SaathiUiState,
    onSetDefaultLauncher: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onToggleLargeText: () -> Unit,
    onToggleAutoCheckLinks: () -> Unit,
    onToggleDailyReminder: () -> Unit,
    onToggleLocationSharing: () -> Unit,
    onSwitchRole: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Easy Settings",
            style = MaterialTheme.typography.headlineLarge.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = "Large, clear controls managed by you and your family.",
            style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary)
        )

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
                            text = if (state.isDefaultLauncher) {
                                "Saathi is Your Default Home"
                            } else {
                                "Set Saathi as Default Home"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = if (state.isDefaultLauncher) {
                                "Pressing the Home button opens Saathi"
                            } else {
                                "Tap to make Saathi your phone launcher"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                        )
                    }
                }
                StatusPill(
                    text = if (state.isDefaultLauncher) "Active" else "Enable",
                    backgroundColor = if (state.isDefaultLauncher) SafeGreenAccent else DeepTeal,
                    contentColor = Color.White,
                    showDot = false
                )
            }
        }

        SeniorToggleCard(
            title = "Extra Large Text",
            description = "Makes greetings and buttons easier to read",
            checked = state.remoteSettings.largeTextEnabled,
            onToggle = onToggleLargeText
        )
        SeniorToggleCard(
            title = "Scam Link Warnings",
            description = "Warn me before opening unknown links",
            checked = state.remoteSettings.autoCheckSuspiciousLinks,
            onToggle = onToggleAutoCheckLinks
        )
        SeniorToggleCard(
            title = "Daily Check-in Reminder",
            description = "Gentle reminder at 8:30 AM every morning",
            checked = state.remoteSettings.dailyCheckInReminder,
            onToggle = onToggleDailyReminder
        )
        SeniorToggleCard(
            title = "Family Location Sharing",
            description = "Lets Aarav & Meera know you are safe",
            checked = state.remoteSettings.locationSharingEnabled,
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
                        text = "Phone Wi-Fi & Sound Settings",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Open Android system settings",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        SaathiSurfaceCard(
            onClick = onSwitchRole,
            containerColor = LightBlue.copy(alpha = 0.65f),
            borderColor = LightBlueAccent.copy(alpha = 0.35f),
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
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = LightBlueAccent,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Switch Role / Sign Out",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Return to Welcome screen or open Family View",
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                        )
                    }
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
    NavigationBar(
        containerColor = CardWhite,
        tonalElevation = 6.dp,
        modifier = Modifier.navigationBarsPadding()
    ) {
        val items = listOf(
            Triple(SeniorTab.HOME, "Home", Icons.Rounded.Home),
            Triple(SeniorTab.CONTACTS, "Contacts", Icons.Rounded.Contacts),
            Triple(SeniorTab.SETTINGS, "Settings", Icons.Rounded.Settings)
        )
        items.forEach { (tab, label, icon) ->
            val selected = selectedTab == tab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        modifier = Modifier.size(28.dp)
                    )
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = DeepTeal,
                    selectedTextColor = DeepTeal,
                    indicatorColor = DeepTealContainer,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                )
            )
        }
    }
}

@Composable
private fun VoiceAssistantSheetContent(
    voiceReply: String,
    onPromptSelect: (String) -> Unit,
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
            text = "Saathi Voice Helper",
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

        val prompts = listOf(
            "Call Aarav",
            "Check a suspicious message",
            "Send my Daily Check-in"
        )
        prompts.forEach { prompt ->
            Button(
                onClick = { onPromptSelect(prompt) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CardWhite,
                    contentColor = DeepTeal
                ),
                border = BorderStroke(1.dp, BorderSoft)
            ) {
                Text(
                    text = "\"$prompt\"",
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
                .height(50.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Done", color = TextSecondary)
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun ElderlyHomePreview() {
    SaathiTheme {
        ElderlyHomeScreen(
            state = SaathiUiState(),
            onSelectTab = {},
            onOpenSos = {},
            onOpenMyApps = {},
            onOpenDigitalGuard = {},
            onDailyCheckIn = {},
            onCallContact = {},
            onSetDefaultLauncher = {},
            onOpenSystemSettings = {},
            onToggleLargeText = {},
            onToggleAutoCheckLinks = {},
            onToggleDailyReminder = {},
            onToggleLocationSharing = {},
            onSwitchRole = {},
            onDismissBanner = {}
        )
    }
}
