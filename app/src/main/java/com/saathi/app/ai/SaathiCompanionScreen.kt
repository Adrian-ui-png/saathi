package com.saathi.app.ai

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saathi.app.R
import com.saathi.app.ui.components.SaathiEmblem
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.components.StatusPill
import com.saathi.app.ui.theme.BorderSoft
import com.saathi.app.ui.theme.CardWhite
import com.saathi.app.ui.theme.CreamBackground
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.EmergencyRed
import com.saathi.app.ui.theme.SafeGreenAccent
import com.saathi.app.ui.theme.SafeGreenBg
import com.saathi.app.ui.theme.SoftCoralBg
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary

@Composable
fun SaathiCompanionScreen(
    state: AssistantUiState,
    onStartVoice: () -> Unit,
    onMicPermissionResult: (Boolean) -> Unit,
    onStopVoice: () -> Unit,
    onToggleMute: () -> Unit,
    onSendTextFallback: (String) -> Unit,
    onSaveConnectionConfig: (String) -> Unit,
    onSaveVadSilenceMs: (Int) -> Unit = {},
    onConfirmCall: () -> Unit,
    onDismissCall: () -> Unit,
    onOpenSos: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var textDraft by remember { mutableStateOf("") }
    var showSetupDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onMicPermissionResult(granted)
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val handlePrimaryMicClick = {
        if (state.isSessionActive ||
            state.phase == AssistantPhase.CONNECTING ||
            state.phase == AssistantPhase.RECONNECTING
        ) {
            onStopVoice()
        } else if (!state.hasMicPermission) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            onStartVoice()
        }
    }

    val statusHeadline = when (state.phase) {
        AssistantPhase.DISCONNECTED -> stringResource(R.string.companion_state_disconnected)
        AssistantPhase.IDLE -> stringResource(R.string.companion_state_idle)
        AssistantPhase.CONNECTING -> stringResource(R.string.companion_state_connecting)
        AssistantPhase.RECONNECTING -> stringResource(R.string.companion_state_reconnecting)
        AssistantPhase.LISTENING -> stringResource(R.string.companion_state_listening)
        AssistantPhase.PROCESSING -> stringResource(R.string.companion_state_processing)
        AssistantPhase.EXECUTING_TOOL -> stringResource(R.string.companion_state_executing_tool)
        AssistantPhase.ASSISTANT_SPEAKING -> stringResource(R.string.companion_state_speaking)
        AssistantPhase.ERROR -> stringResource(R.string.companion_state_error)
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = CreamBackground,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBackClick, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = TextPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    SaathiEmblem(size = 38.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.companion_title),
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = state.activeLanguage.nativeLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = DeepTeal,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }

                IconButton(onClick = { showSetupDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.companion_setup_title),
                        tint = TextSecondary
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // SOS shortcut card if emergency phrase detected
            AnimatedVisibility(visible = state.offerSosShortcut) {
                SaathiSurfaceCard(
                    onClick = onOpenSos,
                    containerColor = SoftCoralBg,
                    borderColor = EmergencyRed.copy(alpha = 0.4f),
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.Emergency,
                                contentDescription = null,
                                tint = EmergencyRed,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.companion_sos_prompt),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = EmergencyRed,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        StatusPill(
                            text = "SOS",
                            backgroundColor = EmergencyRed,
                            contentColor = Color.White,
                            showDot = false
                        )
                    }
                }
            }

            // Call confirmation card
            val pendingCall = state.pendingCallContact
            AnimatedVisibility(visible = pendingCall != null) {
                if (pendingCall != null) {
                    SaathiSurfaceCard(
                        containerColor = SoftMint,
                        borderColor = DeepTeal.copy(alpha = 0.35f),
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.companion_confirm_call_prompt,
                                pendingCall.name,
                                pendingCall.relationship.label
                            ),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onConfirmCall,
                                modifier = Modifier.weight(1f),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.companion_call_now), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onDismissCall,
                                modifier = Modifier.weight(1f),
                                shape = CircleShape
                            ) {
                                Text(stringResource(R.string.common_cancel), color = TextSecondary)
                            }
                        }
                    }
                }
            }

            // Central Voice Status + Giant Microphone Hero
            Spacer(modifier = Modifier.height(6.dp))
            StatusPill(
                text = when (state.phase) {
                    AssistantPhase.DISCONNECTED -> stringResource(R.string.companion_badge_disconnected)
                    AssistantPhase.LISTENING -> stringResource(R.string.companion_badge_listening)
                    AssistantPhase.PROCESSING -> stringResource(R.string.companion_badge_thinking)
                    AssistantPhase.EXECUTING_TOOL -> stringResource(R.string.companion_badge_executing_tool)
                    AssistantPhase.ASSISTANT_SPEAKING -> stringResource(R.string.companion_badge_speaking)
                    AssistantPhase.CONNECTING -> stringResource(R.string.companion_badge_connecting)
                    AssistantPhase.RECONNECTING -> stringResource(R.string.companion_badge_reconnecting)
                    AssistantPhase.ERROR -> stringResource(R.string.companion_badge_offline)
                    AssistantPhase.IDLE -> stringResource(R.string.companion_badge_ready)
                },
                backgroundColor = when (state.phase) {
                    AssistantPhase.ERROR -> SoftCoralBg
                    AssistantPhase.ASSISTANT_SPEAKING -> SafeGreenBg
                    else -> DeepTealContainer
                },
                contentColor = when (state.phase) {
                    AssistantPhase.ERROR -> EmergencyRed
                    AssistantPhase.ASSISTANT_SPEAKING -> SafeGreenAccent
                    else -> DeepTeal
                },
                showDot = state.isSessionActive
            )

            Spacer(modifier = Modifier.height(14.dp))

            val targetScale = when {
                state.phase == AssistantPhase.ASSISTANT_SPEAKING || state.phase == AssistantPhase.LISTENING ->
                    1.0f + (state.audioLevel.coerceIn(0f, 1f) * 0.16f)
                else -> 1.0f
            }
            val animatedScale by animateFloatAsState(
                targetValue = targetScale,
                animationSpec = tween(durationMillis = 160),
                label = "mic_pulse"
            )

            Box(
                modifier = Modifier
                    .size(164.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(154.dp)
                        .scale(animatedScale)
                        .clip(CircleShape)
                        .background(
                            when (state.phase) {
                                AssistantPhase.ERROR -> SoftCoralBg
                                AssistantPhase.ASSISTANT_SPEAKING -> SafeGreenBg
                                else -> DeepTealContainer.copy(alpha = 0.7f)
                            }
                        )
                )
                Surface(
                    onClick = handlePrimaryMicClick,
                    modifier = Modifier.size(122.dp),
                    shape = CircleShape,
                    shadowElevation = 6.dp,
                    color = when {
                        state.phase == AssistantPhase.ERROR -> EmergencyRed
                        state.isSessionActive && state.isMuted -> TextSecondary
                        state.isSessionActive -> DeepTeal
                        else -> DeepTeal
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when (state.phase) {
                            AssistantPhase.CONNECTING,
                            AssistantPhase.RECONNECTING,
                            AssistantPhase.PROCESSING,
                            AssistantPhase.EXECUTING_TOOL -> {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 3.5.dp,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                            AssistantPhase.ASSISTANT_SPEAKING -> {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = statusHeadline,
                                    tint = Color.White,
                                    modifier = Modifier.size(52.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = if (state.isSessionActive && state.isMuted) {
                                        Icons.Rounded.MicOff
                                    } else {
                                        Icons.Rounded.Mic
                                    },
                                    contentDescription = statusHeadline,
                                    tint = Color.White,
                                    modifier = Modifier.size(52.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = statusHeadline,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )

            if (state.liveUserTranscript.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "\"${state.liveUserTranscript}\"",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge.copy(color = DeepTeal)
                )
            }

            val errMsg = state.errorMessage
            if (!errMsg.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = errMsg,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = EmergencyRed,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            // Active Conversation Controls: Stop + Mute/Unmute
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.isSessionActive) {
                    if (!state.isTextOnlyMode) {
                        OutlinedButton(
                            onClick = onToggleMute,
                            shape = CircleShape,
                            border = BorderStroke(1.5.dp, DeepTeal),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = DeepTeal
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (state.isMuted) R.string.companion_unmute else R.string.companion_mute
                                ),
                                color = DeepTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Button(
                        onClick = onStopVoice,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.companion_stop),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Button(
                        onClick = handlePrimaryMicClick,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = DeepTeal),
                        modifier = Modifier.heightIn(min = 50.dp)
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.companion_start_talking),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Conversation transcript / Action history
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (msg.isUser) DeepTeal else CardWhite,
                            border = if (msg.isUser) null else BorderStroke(1.dp, BorderSoft),
                            modifier = Modifier.fillMaxWidth(0.86f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        color = if (msg.isUser) Color.White else TextPrimary
                                    )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = msg.timestampLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (msg.isUser) Color.White.copy(alpha = 0.78f) else TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Optional Text Fallback Input (also works offline or when quota exhausted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { textDraft = it },
                    placeholder = { Text(stringResource(R.string.companion_type_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (textDraft.isNotBlank()) {
                                onSendTextFallback(textDraft)
                                textDraft = ""
                            }
                        }
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = {
                        if (textDraft.isNotBlank()) {
                            onSendTextFallback(textDraft)
                            textDraft = ""
                        }
                    },
                    shape = CircleShape,
                    color = DeepTeal,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.companion_send),
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }

    if (showSetupDialog) {
        ConnectionSetupDialog(
            currentConfig = state.configuredTokenEndpoint,
            currentSilenceMs = state.vadSilenceDurationMs,
            onSave = { endpointOrToken, silenceMs ->
                onSaveConnectionConfig(endpointOrToken)
                onSaveVadSilenceMs(silenceMs)
                showSetupDialog = false
            },
            onDismiss = { showSetupDialog = false }
        )
    }
}

@Composable
private fun ConnectionSetupDialog(
    currentConfig: String,
    currentSilenceMs: Int,
    onSave: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember(currentConfig) { mutableStateOf(currentConfig) }
    var selectedSilenceMs by remember(currentSilenceMs) { mutableStateOf(currentSilenceMs) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = stringResource(R.string.companion_setup_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.companion_setup_hint),
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Gemini API Key / Token / URL") },
                    placeholder = { Text("AIza... / AQ.... / auth_tokens/... / https://...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Pause tolerance before Saathi replies:",
                    style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary, fontWeight = FontWeight.SemiBold)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isDefault = selectedSilenceMs < 1800
                    OutlinedButton(
                        onClick = { selectedSilenceMs = GeminiVadConfig.DEFAULT_SILENCE_DURATION_MS },
                        border = BorderStroke(1.5.dp, if (isDefault) DeepTeal else BorderSoft),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "1400 ms",
                            color = if (isDefault) DeepTeal else TextSecondary,
                            fontWeight = if (isDefault) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    OutlinedButton(
                        onClick = { selectedSilenceMs = GeminiVadConfig.EXTENDED_SILENCE_DURATION_MS },
                        border = BorderStroke(1.5.dp, if (!isDefault) DeepTeal else BorderSoft),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "2000 ms",
                            color = if (!isDefault) DeepTeal else TextSecondary,
                            fontWeight = if (!isDefault) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(input, selectedSilenceMs) },
                colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
            ) {
                Text(stringResource(R.string.common_save), color = Color.White)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
