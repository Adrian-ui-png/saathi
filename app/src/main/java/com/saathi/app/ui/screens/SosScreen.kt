package com.saathi.app.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import com.saathi.app.launcher.LauncherHelper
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmsFailed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.saathi.app.R
import com.saathi.app.model.CloseContact
import com.saathi.app.model.SmsDeliveryStatus
import com.saathi.app.model.SosLocationState
import com.saathi.app.model.SosLocationStatus
import com.saathi.app.model.SosRecipientStatus
import com.saathi.app.ui.components.SaathiBackTopBar
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.components.SirenBeaconIcon
import com.saathi.app.ui.components.StatusPill
import com.saathi.app.ui.theme.CardWhite
import com.saathi.app.ui.theme.CreamBackground
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.EmergencyRed
import com.saathi.app.ui.theme.EmergencyRedDark
import com.saathi.app.ui.theme.LightBlue
import com.saathi.app.ui.theme.LightBlueAccent
import com.saathi.app.ui.theme.SaathiTheme
import com.saathi.app.ui.theme.SafeGreenAccent
import com.saathi.app.ui.theme.SafeGreenBg
import com.saathi.app.ui.theme.SoftCoralBg
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary
import com.saathi.app.ui.theme.WarmAmberAccent
import com.saathi.app.ui.theme.WarmAmberBg

@Composable
fun SosCountdownDialog(
    secondsRemaining: Int,
    contactsCount: Int,
    onCancelClick: () -> Unit
) {
    Dialog(
        onDismissRequest = onCancelClick,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(32.dp),
            color = Color.White,
            shadowElevation = 12.dp,
            border = BorderStroke(3.dp, EmergencyRed)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                StatusPill(
                    text = stringResource(R.string.sos_countdown_badge),
                    backgroundColor = SoftCoralBg,
                    contentColor = EmergencyRed
                )

                Box(
                    modifier = Modifier.size(144.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        progress = { (secondsRemaining / 5f).coerceIn(0f, 1f) },
                        modifier = Modifier.size(138.dp),
                        color = EmergencyRed,
                        trackColor = EmergencyRed.copy(alpha = 0.18f),
                        strokeWidth = 10.dp
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        SirenBeaconIcon(color = EmergencyRed, size = 46.dp)
                        Text(
                            text = "$secondsRemaining",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = EmergencyRedDark
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.sos_sending_in, secondsRemaining),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    ),
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (contactsCount > 0) {
                        stringResource(R.string.sos_countdown_desc, contactsCount)
                    } else {
                        stringResource(R.string.sos_countdown_checking)
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary),
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = onCancelClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.sos_cancel),
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun EmergencyStatusScreen(
    isSosActive: Boolean,
    isSosDispatching: Boolean,
    hasNoContactsError: Boolean,
    hasSmsPermission: Boolean,
    activatedAt: String?,
    locationState: SosLocationState,
    recipientStatuses: List<SosRecipientStatus>,
    closeContacts: List<CloseContact>,
    onPermissionsUpdated: () -> Unit,
    onRetryContact: (String) -> Unit,
    onRetryAllFailed: () -> Unit,
    onRefreshLocation: () -> Unit,
    onOpenCloseContacts: () -> Unit,
    onCallContact: (CloseContact) -> Unit,
    onReturnHome: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val failedCount = recipientStatuses.count { it.status == SmsDeliveryStatus.FAILED }
    val needsSmsPermission = !hasSmsPermission || recipientStatuses.any { it.isPermissionError }
    var pendingRetryContactId by remember { mutableStateOf<String?>(null) }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onPermissionsUpdated()
        val smsGranted = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val targetId = pendingRetryContactId
        pendingRetryContactId = null
        if (smsGranted) {
            permissionDeniedOnce = false
            if (targetId != null) {
                onRetryContact(targetId)
            } else {
                onRetryAllFailed()
            }
        } else {
            val activity = LauncherHelper.findActivity(context)
            val canShowRationale = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.SEND_SMS)
            if (!canShowRationale || permissionDeniedOnce) {
                LauncherHelper.openAppPermissionsSettings(context)
            }
            permissionDeniedOnce = true
        }
    }

    val requestSmsPermission: (String?) -> Unit = { retryId ->
        pendingRetryContactId = retryId
        smsPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.SEND_SMS,
                Manifest.permission.READ_PHONE_STATE
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (isSosActive) SoftCoralBg.copy(alpha = 0.55f) else CreamBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SaathiBackTopBar(
            title = stringResource(R.string.sos_status_title),
            onBackClick = onBackClick
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (hasNoContactsError) {
                NoContactsEmergencyCard(
                    onOpenCloseContacts = onOpenCloseContacts,
                    onReturnHome = onReturnHome
                )
            } else {
                // Sending Alert / Emergency Activated Ring Hero matching target UI
                SaathiSurfaceCard(
                    containerColor = CardWhite,
                    borderColor = EmergencyRed.copy(alpha = 0.25f),
                    elevation = 3.dp,
                    contentPadding = PaddingValues(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(116.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSosDispatching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(112.dp),
                                    color = EmergencyRed,
                                    trackColor = EmergencyRed.copy(alpha = 0.16f),
                                    strokeWidth = 9.dp
                                )
                            } else {
                                CircularProgressIndicator(
                                    progress = { 1f },
                                    modifier = Modifier.size(112.dp),
                                    color = EmergencyRed,
                                    trackColor = EmergencyRed.copy(alpha = 0.16f),
                                    strokeWidth = 9.dp
                                )
                            }
                            SirenBeaconIcon(color = EmergencyRed, size = 46.dp)
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(
                                if (isSosDispatching) R.string.sos_sending_alert else R.string.sos_alert_active
                            ),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isSosDispatching) {
                                stringResource(R.string.sos_alerting_contacts, recipientStatuses.size)
                            } else {
                                stringResource(
                                    R.string.sos_activated_at,
                                    activatedAt ?: "—",
                                    recipientStatuses.size
                                )
                            },
                            style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // SMS Permission Needed Banner (if denied or blocked)
                if (needsSmsPermission) {
                    SmsPermissionRequiredCard(
                        onGrantPermissionClick = { requestSmsPermission(null) },
                        onOpenAppSettingsClick = { LauncherHelper.openAppPermissionsSettings(context) }
                    )
                }

                // Current GPS Location Card
                LocationStatusCard(
                    locationState = locationState,
                    onRefreshLocation = onRefreshLocation,
                    onOpenLocationSettings = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    onOpenMaps = { url ->
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )

                // SMS Status per Close Contact
                SaathiSurfaceCard(
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.sos_emergency_contacts_header, recipientStatuses.size),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = stringResource(R.string.sos_live_sms_status),
                                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                            )
                        }

                        if (failedCount > 0) {
                            OutlinedButton(
                                onClick = {
                                    if (needsSmsPermission) {
                                        requestSmsPermission(null)
                                    } else {
                                        onRetryAllFailed()
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = EmergencyRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.sos_retry_all),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = EmergencyRed,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        recipientStatuses.forEach { recipient ->
                            val matchingContact = closeContacts.firstOrNull { it.id == recipient.contactId }
                            RecipientSmsStatusCard(
                                recipient = recipient,
                                onRetryClick = {
                                    if (!hasSmsPermission || recipient.isPermissionError) {
                                        requestSmsPermission(recipient.contactId)
                                    } else {
                                        onRetryContact(recipient.contactId)
                                    }
                                },
                                onCallClick = matchingContact?.let { { onCallContact(it) } }
                            )
                        }
                    }
                }

                // Clear option to return to home screen after alert process
                Button(
                    onClick = onReturnHome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.sos_return_home),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SmsPermissionRequiredCard(
    onGrantPermissionClick: () -> Unit,
    onOpenAppSettingsClick: () -> Unit
) {
    SaathiSurfaceCard(
        containerColor = WarmAmberBg,
        borderColor = EmergencyRed.copy(alpha = 0.45f),
        elevation = 3.dp,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(EmergencyRed),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SmsFailed,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sos_sms_permission_required),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = EmergencyRedDark,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = stringResource(R.string.sos_sms_permission_desc),
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onGrantPermissionClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed)
        ) {
            Text(
                text = stringResource(R.string.sos_allow_sms_retry),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = onOpenAppSettingsClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
        ) {
            Text(
                text = stringResource(R.string.sos_open_app_settings),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge.copy(color = DeepTeal)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.sos_android13_hint),
            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
        )
    }
}

@Composable
private fun NoContactsEmergencyCard(
    onOpenCloseContacts: () -> Unit,
    onReturnHome: () -> Unit
) {
    SaathiSurfaceCard(
        containerColor = CardWhite,
        borderColor = EmergencyRed.copy(alpha = 0.45f),
        elevation = 4.dp,
        contentPadding = PaddingValues(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(SoftCoralBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GroupAdd,
                    contentDescription = null,
                    tint = EmergencyRed,
                    modifier = Modifier.size(40.dp)
                )
            }

            Text(
                text = stringResource(R.string.sos_no_contacts_error),
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.sos_no_contacts_hint),
                style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary),
                textAlign = TextAlign.Center
            )

            Button(
                onClick = onOpenCloseContacts,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
            ) {
                Text(
                    text = stringResource(R.string.sos_go_to_contacts),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            OutlinedButton(
                onClick = onReturnHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.sos_return_home),
                    style = MaterialTheme.typography.titleSmall.copy(color = TextSecondary)
                )
            }
        }
    }
}

@Composable
private fun LocationStatusCard(
    locationState: SosLocationState,
    onRefreshLocation: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenMaps: (String) -> Unit
) {
    val isAttached = locationState.status == SosLocationStatus.ATTACHED
    val isFetching = locationState.status == SosLocationStatus.FETCHING
    val bgColor = when {
        isAttached -> LightBlue.copy(alpha = 0.65f)
        isFetching -> DeepTealContainer.copy(alpha = 0.55f)
        else -> WarmAmberBg.copy(alpha = 0.7f)
    }
    val accent = when {
        isAttached -> LightBlueAccent
        isFetching -> DeepTeal
        else -> WarmAmberAccent
    }

    SaathiSurfaceCard(
        containerColor = bgColor,
        borderColor = accent.copy(alpha = 0.35f),
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                if (isFetching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = DeepTeal,
                        strokeWidth = 3.dp
                    )
                } else {
                    Icon(
                        imageVector = if (isAttached) Icons.Rounded.LocationOn else Icons.Rounded.LocationOff,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sos_current_gps),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = locationState.statusMessage,
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                )
            }
        }

        if (locationState.mapsUrl != null) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { onOpenMaps(locationState.mapsUrl) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = LightBlueAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = locationState.mapsUrl,
                    style = MaterialTheme.typography.labelMedium.copy(color = LightBlueAccent)
                )
            }
        } else if (!isFetching) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (locationState.status == SosLocationStatus.GPS_DISABLED) {
                    OutlinedButton(
                        onClick = onOpenLocationSettings,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
                    ) {
                        Text(
                            stringResource(R.string.sos_turn_on_gps),
                            color = WarmAmberAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRefreshLocation,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
                ) {
                    Text(
                        stringResource(R.string.sos_retry_gps),
                        color = DeepTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun RecipientSmsStatusCard(
    recipient: SosRecipientStatus,
    onRetryClick: () -> Unit,
    onCallClick: (() -> Unit)?
) {
    val statusColors = statusStyle(recipient.status)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CreamBackground)
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = recipient.contactName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "${recipient.relationship} • ${recipient.phone}",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(statusColors.bg)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    val localizedStatus = recipient.status.localizedLabel()
                    Icon(
                        imageVector = statusColors.icon,
                        contentDescription = localizedStatus,
                        tint = statusColors.tint,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = localizedStatus,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = statusColors.tint,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Text(
                text = recipient.statusDetail,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = if (recipient.status == SmsDeliveryStatus.FAILED) EmergencyRed else TextSecondary
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (recipient.status == SmsDeliveryStatus.FAILED) {
                    Button(
                        onClick = onRetryClick,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.sos_retry_sms),
                            style = MaterialTheme.typography.labelLarge.copy(color = Color.White)
                        )
                    }
                }
                if (onCallClick != null) {
                    OutlinedButton(
                        onClick = onCallClick,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "${stringResource(R.string.common_call)} ${recipient.contactName}",
                            tint = DeepTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.common_call),
                            style = MaterialTheme.typography.labelLarge.copy(color = DeepTeal)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmsDeliveryStatus.localizedLabel(): String = when (this) {
    SmsDeliveryStatus.PENDING -> stringResource(R.string.sms_status_pending)
    SmsDeliveryStatus.SUBMITTED -> stringResource(R.string.sms_status_submitted)
    SmsDeliveryStatus.SENT -> stringResource(R.string.sms_status_sent)
    SmsDeliveryStatus.DELIVERED -> stringResource(R.string.sms_status_delivered)
    SmsDeliveryStatus.FAILED -> stringResource(R.string.sms_status_failed)
}

private data class StatusVisual(
    val bg: Color,
    val tint: Color,
    val icon: ImageVector
)

private fun statusStyle(status: SmsDeliveryStatus): StatusVisual = when (status) {
    SmsDeliveryStatus.PENDING -> StatusVisual(WarmAmberBg, WarmAmberAccent, Icons.Rounded.HourglassTop)
    SmsDeliveryStatus.SUBMITTED -> StatusVisual(LightBlue, LightBlueAccent, Icons.AutoMirrored.Rounded.Send)
    SmsDeliveryStatus.SENT -> StatusVisual(DeepTealContainer, DeepTeal, Icons.Rounded.CheckCircle)
    SmsDeliveryStatus.DELIVERED -> StatusVisual(SafeGreenBg, SafeGreenAccent, Icons.Rounded.DoneAll)
    SmsDeliveryStatus.FAILED -> StatusVisual(SoftCoralBg, EmergencyRed, Icons.Rounded.ErrorOutline)
}

@Preview(showBackground = true)
@Composable
private fun EmergencyStatusPreview() {
    SaathiTheme {
        EmergencyStatusScreen(
            isSosActive = true,
            isSosDispatching = false,
            hasNoContactsError = false,
            hasSmsPermission = true,
            activatedAt = "2:55 PM",
            locationState = SosLocationState(
                status = SosLocationStatus.ATTACHED,
                latitude = 12.9716,
                longitude = 77.5946,
                mapsUrl = "https://maps.google.com/?q=12.971600,77.594600",
                statusMessage = "GPS fixed (12.97160, 77.59460)"
            ),
            recipientStatuses = listOf(
                SosRecipientStatus(
                    contactId = "1",
                    contactName = "Aarav Sharma",
                    phone = "+91 98450 11234",
                    relationship = "Son",
                    status = SmsDeliveryStatus.DELIVERED,
                    statusDetail = "Delivered to recipient's phone",
                    attemptId = "a1"
                ),
                SosRecipientStatus(
                    contactId = "2",
                    contactName = "Meera Nair",
                    phone = "+91 98201 44519",
                    relationship = "Daughter",
                    status = SmsDeliveryStatus.FAILED,
                    statusDetail = "No cellular signal / network service.",
                    attemptId = "a2"
                )
            ),
            closeContacts = emptyList(),
            onPermissionsUpdated = {},
            onRetryContact = {},
            onRetryAllFailed = {},
            onRefreshLocation = {},
            onOpenCloseContacts = {},
            onCallContact = {},
            onReturnHome = {},
            onBackClick = {}
        )
    }
}
