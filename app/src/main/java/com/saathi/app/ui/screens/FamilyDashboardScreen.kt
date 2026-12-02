package com.saathi.app.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.saathi.app.model.EmergencyAlert
import com.saathi.app.model.FamilyContact
import com.saathi.app.model.FamilyQuickAction
import com.saathi.app.state.SaathiUiState
import com.saathi.app.ui.components.ContactAvatarCircle
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.components.SaathiWordmarkHeader
import com.saathi.app.ui.components.SectionHeader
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
import com.saathi.app.ui.theme.SoftCoralBg
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.SoftMintAccent
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary
import com.saathi.app.ui.theme.WarmAmberAccent
import com.saathi.app.ui.theme.WarmAmberBg

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyDashboardScreen(
    state: SaathiUiState,
    onResolveAlert: (String) -> Unit,
    onSetPrimaryEmergency: (String) -> Unit,
    onAddFamilyContact: (name: String, relation: String, phone: String) -> Unit,
    onToggleLargeText: () -> Unit,
    onToggleAutoCheckLinks: () -> Unit,
    onToggleDailyReminder: () -> Unit,
    onToggleLocationSharing: () -> Unit,
    onOpenDigitalGuard: () -> Unit,
    onSwitchRole: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSheet by remember { mutableStateOf<FamilyQuickAction?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreamBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SaathiWordmarkHeader(compact = true)
            Surface(
                onClick = onSwitchRole,
                shape = RoundedCornerShape(14.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, BorderSoft),
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "Switch role",
                        tint = DeepTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Switch Role",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = DeepTeal,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        // Welcome Greeting
        Column {
            Text(
                text = "Welcome back, Aarav",
                style = MaterialTheme.typography.headlineLarge.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Here is how ${state.elderlyProfile.honorificName} is doing today.",
                style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary)
            )
        }

        // Connected Elderly Profile Card
        SaathiSurfaceCard(
            contentPadding = PaddingValues(20.dp),
            borderColor = DeepTeal.copy(alpha = 0.25f),
            elevation = 4.dp,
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
                        initials = "RS",
                        backgroundColor = DeepTealContainer,
                        contentColor = DeepTeal,
                        size = 66.dp,
                        isAvailable = state.elderlyProfile.isConnected
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = state.elderlyProfile.fullName,
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "${state.elderlyProfile.age} yrs • ${state.elderlyProfile.city}",
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                        )
                    }
                }

                StatusPill(
                    text = if (state.elderlyProfile.isConnected) "Connected" else "Offline",
                    backgroundColor = if (state.elderlyProfile.isConnected) SafeGreenBg else SoftCoralBg,
                    contentColor = if (state.elderlyProfile.isConnected) SafeGreenAccent else EmergencyRed
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileMetricChip(
                    icon = Icons.Rounded.Schedule,
                    label = state.elderlyProfile.lastActive,
                    bg = CreamBackground,
                    tint = DeepTeal,
                    modifier = Modifier.weight(1.3f)
                )
                ProfileMetricChip(
                    icon = Icons.Rounded.BatteryChargingFull,
                    label = "${state.elderlyProfile.batteryPercent}%",
                    bg = SoftMint,
                    tint = SoftMintAccent,
                    modifier = Modifier.weight(0.7f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (state.hasCheckedInToday) SafeGreenBg else WarmAmberBg)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (state.hasCheckedInToday) Icons.Rounded.CheckCircle else Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = if (state.hasCheckedInToday) SafeGreenAccent else WarmAmberAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.hasCheckedInToday) {
                            "Daily Check-in completed at ${state.lastCheckInTime}"
                        } else {
                            "Daily Check-in: Waiting for morning tap"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (state.hasCheckedInToday) SafeGreenAccent else WarmAmberAccent
                        )
                    )
                }
            }
        }

        // Quick Actions (2x2 Grid)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(title = "Quick Actions")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FamilyQuickActionTile(
                    title = "Manage Contacts",
                    subtitle = "${state.familyContacts.size} trusted people",
                    icon = Icons.Rounded.Contacts,
                    bg = SoftMint,
                    tint = SoftMintAccent,
                    onClick = { activeSheet = FamilyQuickAction.MANAGE_CONTACTS },
                    modifier = Modifier.weight(1f)
                )
                FamilyQuickActionTile(
                    title = "Remote Setup",
                    subtitle = "Text, guard & reminders",
                    icon = Icons.Rounded.SettingsSuggest,
                    bg = LightBlue,
                    tint = LightBlueAccent,
                    onClick = { activeSheet = FamilyQuickAction.REMOTE_SETUP },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FamilyQuickActionTile(
                    title = "Daily Pulse",
                    subtitle = if (state.hasCheckedInToday) "Checked in today" else "View 5-day log",
                    icon = Icons.Rounded.Favorite,
                    bg = WarmAmberBg,
                    tint = WarmAmberAccent,
                    onClick = { activeSheet = FamilyQuickAction.DAILY_PULSE },
                    modifier = Modifier.weight(1f)
                )
                FamilyQuickActionTile(
                    title = "Location",
                    subtitle = if (state.remoteSettings.locationSharingEnabled) "Live GPS On" else "Sharing paused",
                    icon = Icons.Rounded.LocationOn,
                    bg = DeepTealContainer,
                    tint = DeepTeal,
                    onClick = { activeSheet = FamilyQuickAction.LOCATION },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Emergency Alerts Section
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                title = "Emergency Alerts",
                actionText = "Check Link",
                onActionClick = onOpenDigitalGuard
            )

            state.emergencyAlerts.forEach { alert ->
                EmergencyAlertCard(
                    alert = alert,
                    onResolve = { onResolveAlert(alert.id) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    when (activeSheet) {
        FamilyQuickAction.MANAGE_CONTACTS -> {
            ModalBottomSheet(
                onDismissRequest = { activeSheet = null },
                containerColor = CreamBackground,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            ) {
                ManageContactsSheet(
                    contacts = state.familyContacts,
                    onSetPrimaryEmergency = onSetPrimaryEmergency,
                    onAddContact = onAddFamilyContact,
                    onClose = { activeSheet = null }
                )
            }
        }

        FamilyQuickAction.REMOTE_SETUP -> {
            ModalBottomSheet(
                onDismissRequest = { activeSheet = null },
                containerColor = CreamBackground,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            ) {
                RemoteSetupSheet(
                    state = state,
                    onToggleLargeText = onToggleLargeText,
                    onToggleAutoCheckLinks = onToggleAutoCheckLinks,
                    onToggleDailyReminder = onToggleDailyReminder,
                    onToggleLocationSharing = onToggleLocationSharing,
                    onClose = { activeSheet = null }
                )
            }
        }

        FamilyQuickAction.DAILY_PULSE -> {
            ModalBottomSheet(
                onDismissRequest = { activeSheet = null },
                containerColor = CreamBackground,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            ) {
                DailyPulseSheet(
                    state = state,
                    onClose = { activeSheet = null }
                )
            }
        }

        FamilyQuickAction.LOCATION -> {
            ModalBottomSheet(
                onDismissRequest = { activeSheet = null },
                containerColor = CreamBackground,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            ) {
                LocationSheet(
                    state = state,
                    onToggleLocationSharing = onToggleLocationSharing,
                    onClose = { activeSheet = null }
                )
            }
        }

        null -> Unit
    }
}

@Composable
private fun ProfileMetricChip(
    icon: ImageVector,
    label: String,
    bg: Color,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}

@Composable
private fun FamilyQuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    bg: Color,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SaathiSurfaceCard(
        onClick = onClick,
        contentPadding = PaddingValues(16.dp),
        elevation = 3.dp,
        modifier = modifier.height(132.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
            }
        }
    }
}

@Composable
private fun EmergencyAlertCard(
    alert: EmergencyAlert,
    onResolve: () -> Unit
) {
    val bgColor = when {
        alert.isCritical && !alert.isResolved -> SoftCoralBg
        !alert.isResolved -> WarmAmberBg.copy(alpha = 0.7f)
        else -> CardWhite
    }
    val accentColor = when {
        alert.isCritical && !alert.isResolved -> EmergencyRed
        !alert.isResolved -> WarmAmberAccent
        else -> SafeGreenAccent
    }
    val icon = when {
        alert.isCritical && !alert.isResolved -> Icons.Rounded.NotificationsActive
        !alert.isResolved -> Icons.Rounded.Warning
        else -> Icons.Rounded.Shield
    }

    SaathiSurfaceCard(
        containerColor = bgColor,
        borderColor = if (alert.isResolved) BorderSoft else accentColor.copy(alpha = 0.4f),
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = alert.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = alert.timestamp,
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = alert.detail,
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                )

                if (!alert.isResolved) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onResolve,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Mark Resolved",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        if (alert.isCritical) {
                            OutlinedButton(
                                onClick = onResolve,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = null,
                                    tint = EmergencyRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Call Now",
                                    style = MaterialTheme.typography.labelMedium.copy(color = EmergencyRed)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageContactsSheet(
    contacts: List<FamilyContact>,
    onSetPrimaryEmergency: (String) -> Unit,
    onAddContact: (name: String, relation: String, phone: String) -> Unit,
    onClose: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var relation by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var showAddForm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Manage Trusted Contacts",
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            OutlinedButton(
                onClick = { showAddForm = !showAddForm },
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    tint = DeepTeal,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (showAddForm) "Cancel" else "Add")
            }
        }

        if (showAddForm) {
            SaathiSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = relation,
                    onValueChange = { relation = it },
                    label = { Text("Relation (e.g. Niece, Neighbour)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onAddContact(name, relation, phone)
                        name = ""
                        relation = ""
                        phone = ""
                        showAddForm = false
                    },
                    enabled = name.isNotBlank() && phone.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
                ) {
                    Text("Save Contact to Ramesh ji's Home")
                }
            }
        }

        contacts.forEach { contact ->
            SaathiSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        ContactAvatarCircle(
                            initials = contact.initials,
                            backgroundColor = contact.avatarBg,
                            contentColor = contact.avatarTint,
                            size = 46.dp,
                            isAvailable = contact.isAvailable,
                            isPrimaryEmergency = contact.isPrimaryEmergency
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = contact.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${contact.relation} • ${contact.phone}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                        }
                    }

                    if (contact.isPrimaryEmergency) {
                        StatusPill(
                            text = "Primary SOS",
                            backgroundColor = WarmAmberBg,
                            contentColor = WarmAmberAccent,
                            showDot = false
                        )
                    } else {
                        OutlinedButton(
                            onClick = { onSetPrimaryEmergency(contact.id) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = DeepTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Make Primary", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Done")
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun RemoteSetupSheet(
    state: SaathiUiState,
    onToggleLargeText: () -> Unit,
    onToggleAutoCheckLinks: () -> Unit,
    onToggleDailyReminder: () -> Unit,
    onToggleLocationSharing: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Remote Phone Setup",
            style = MaterialTheme.typography.headlineSmall.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = "Changes update ${state.elderlyProfile.honorificName}'s phone automatically.",
            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
        )

        RemoteSwitchRow("Extra Large Text", state.remoteSettings.largeTextEnabled, onToggleLargeText)
        RemoteSwitchRow("Auto-Warn on Scam Links", state.remoteSettings.autoCheckSuspiciousLinks, onToggleAutoCheckLinks)
        RemoteSwitchRow("8:30 AM Daily Check-in Reminder", state.remoteSettings.dailyCheckInReminder, onToggleDailyReminder)
        RemoteSwitchRow("Share Live Location", state.remoteSettings.locationSharingEnabled, onToggleLocationSharing)

        OutlinedButton(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Done")
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun RemoteSwitchRow(
    title: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    SaathiSurfaceCard(onClick = onToggle, contentPadding = PaddingValues(14.dp)) {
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
private fun DailyPulseSheet(
    state: SaathiUiState,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Daily Pulse History",
            style = MaterialTheme.typography.headlineSmall.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        state.dailyPulseHistory.forEach { entry ->
            SaathiSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = entry.dayLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = entry.note,
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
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
        OutlinedButton(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Close")
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun LocationSheet(
    state: SaathiUiState,
    onToggleLocationSharing: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "${state.elderlyProfile.honorificName}'s Location",
            style = MaterialTheme.typography.headlineSmall.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )

        SaathiSurfaceCard(
            containerColor = LightBlue.copy(alpha = 0.6f),
            borderColor = LightBlueAccent.copy(alpha = 0.3f),
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(LightBlueAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = state.elderlyProfile.locationAddress,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = state.elderlyProfile.locationUpdatedAt,
                        style = MaterialTheme.typography.bodySmall.copy(color = LightBlueAccent)
                    )
                }
            }
        }

        RemoteSwitchRow(
            title = "Live Location Sharing Enabled",
            checked = state.remoteSettings.locationSharingEnabled,
            onToggle = onToggleLocationSharing
        )

        OutlinedButton(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Close")
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun FamilyDashboardPreview() {
    SaathiTheme {
        FamilyDashboardScreen(
            state = SaathiUiState(),
            onResolveAlert = {},
            onSetPrimaryEmergency = {},
            onAddFamilyContact = { _, _, _ -> },
            onToggleLargeText = {},
            onToggleAutoCheckLinks = {},
            onToggleDailyReminder = {},
            onToggleLocationSharing = {},
            onOpenDigitalGuard = {},
            onSwitchRole = {}
        )
    }
}
