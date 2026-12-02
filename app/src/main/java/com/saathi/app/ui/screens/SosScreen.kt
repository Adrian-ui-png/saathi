package com.saathi.app.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.saathi.app.model.ElderlyProfile
import com.saathi.app.model.FamilyContact
import com.saathi.app.model.SaathiSampleData
import com.saathi.app.ui.components.ContactAvatarCircle
import com.saathi.app.ui.components.SaathiBackTopBar
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.components.SosLargeTriggerButton
import com.saathi.app.ui.components.StatusPill
import com.saathi.app.ui.theme.CreamBackground
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.EmergencyRed
import com.saathi.app.ui.theme.LightBlue
import com.saathi.app.ui.theme.LightBlueAccent
import com.saathi.app.ui.theme.SaathiTheme
import com.saathi.app.ui.theme.SafeGreenAccent
import com.saathi.app.ui.theme.SafeGreenBg
import com.saathi.app.ui.theme.SoftCoralBg
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary

@Composable
fun SosScreen(
    isSosActive: Boolean,
    sosActivatedAt: String?,
    locationSharingEnabled: Boolean,
    elderlyProfile: ElderlyProfile,
    emergencyContacts: List<FamilyContact>,
    onTriggerSos: () -> Unit,
    onMarkSafe: () -> Unit,
    onToggleLocationSharing: () -> Unit,
    onCallContact: (FamilyContact) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showConfirmDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (isSosActive) SoftCoralBg.copy(alpha = 0.6f) else CreamBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SaathiBackTopBar(
            title = "Emergency SOS",
            onBackClick = onBackClick
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            SaathiSurfaceCard(
                containerColor = if (isSosActive) SoftCoralBg else Color.White,
                borderColor = if (isSosActive) EmergencyRed.copy(alpha = 0.45f) else DeepTeal.copy(alpha = 0.2f),
                elevation = 3.dp,
                contentPadding = PaddingValues(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StatusPill(
                        text = if (isSosActive) {
                            "Help Alert Active • ${sosActivatedAt ?: "Now"}"
                        } else {
                            "Ready if you need urgent help"
                        },
                        backgroundColor = if (isSosActive) EmergencyRed else SafeGreenBg,
                        contentColor = if (isSosActive) Color.White else SafeGreenAccent
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    SosLargeTriggerButton(
                        isSosActive = isSosActive,
                        onClick = {
                            if (!isSosActive) {
                                showConfirmDialog = true
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = if (isSosActive) {
                            "Aarav & Meera have received your emergency alert and live location."
                        } else {
                            "Tap the red button if you feel unwell, fell down, or need immediate family help."
                        },
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium
                        ),
                        textAlign = TextAlign.Center
                    )

                    if (isSosActive) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onMarkSafe,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SafeGreenAccent)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "I'm Safe Now — Cancel Alert",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }

            // Location sharing status card
            SaathiSurfaceCard(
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
                                .background(LightBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = LightBlueAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Location Sharing",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = if (locationSharingEnabled) {
                                    "On • ${elderlyProfile.city}"
                                } else {
                                    "Paused — turns on automatically for SOS"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                            )
                        }
                    }
                    Switch(
                        checked = locationSharingEnabled,
                        onCheckedChange = { onToggleLocationSharing() },
                        colors = SwitchDefaults.colors(checkedTrackColor = DeepTeal)
                    )
                }

                if (locationSharingEnabled) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(LightBlue.copy(alpha = 0.55f))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "${elderlyProfile.locationAddress} (${elderlyProfile.locationUpdatedAt})",
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary)
                        )
                    }
                }
            }

            // Emergency contacts card
            SaathiSurfaceCard(
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Who Gets Notified",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap Call anytime to speak directly.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                )

                Spacer(modifier = Modifier.height(14.dp))

                emergencyContacts.take(3).forEachIndexed { index, contact ->
                    if (index > 0) Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(CreamBackground)
                            .padding(12.dp),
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
                                size = 50.dp,
                                isAvailable = contact.isAvailable,
                                isPrimaryEmergency = contact.isPrimaryEmergency
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = contact.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "${contact.relation} • ${contact.phone}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                )
                            }
                        }

                        Button(
                            onClick = { onCallContact(contact) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepTeal),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = "Call ${contact.name}",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Call",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    text = "Send Emergency Help Alert?",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = EmergencyRed,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Text(
                    text = "This will immediately notify Aarav and Meera with your live location so they can call and reach you right away.",
                    style = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onTriggerSos()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed)
                ) {
                    Text(
                        text = "Yes, Send Help Now",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = "No, Go Back",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = TextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SosScreenPreview() {
    SaathiTheme {
        SosScreen(
            isSosActive = false,
            sosActivatedAt = null,
            locationSharingEnabled = true,
            elderlyProfile = SaathiSampleData.elderlyProfile,
            emergencyContacts = SaathiSampleData.familyContacts,
            onTriggerSos = {},
            onMarkSafe = {},
            onToggleLocationSharing = {},
            onCallContact = {},
            onBackClick = {}
        )
    }
}
