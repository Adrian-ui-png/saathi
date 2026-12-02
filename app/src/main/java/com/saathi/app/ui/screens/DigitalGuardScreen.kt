package com.saathi.app.ui.screens

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Dangerous
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.saathi.app.R
import com.saathi.app.model.LinkSafetyResult
import com.saathi.app.model.SaathiSampleData
import com.saathi.app.model.SafetyVerdict
import com.saathi.app.ui.components.SaathiBackTopBar
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.theme.BorderSoft
import com.saathi.app.ui.theme.CardWhite
import com.saathi.app.ui.theme.CreamBackground
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.EmergencyRed
import com.saathi.app.ui.theme.SaathiTheme
import com.saathi.app.ui.theme.SafeGreenAccent
import com.saathi.app.ui.theme.SafeGreenBg
import com.saathi.app.ui.theme.SoftCoralBg
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary
import com.saathi.app.ui.theme.WarmAmberAccent
import com.saathi.app.ui.theme.WarmAmberBg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DigitalGuardScreen(
    inputText: String,
    result: LinkSafetyResult?,
    onInputChange: (String) -> Unit,
    onCheckClick: (String) -> Unit,
    onClearClick: () -> Unit,
    onCallFamilyHelp: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreamBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SaathiBackTopBar(
            title = stringResource(R.string.guard_title),
            onBackClick = onBackClick
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            SaathiSurfaceCard(
                containerColor = DeepTealContainer.copy(alpha = 0.55f),
                borderColor = Color.Transparent,
                elevation = 0.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(DeepTeal),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.guard_header),
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.guard_subheader),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TextSecondary
                            )
                        )
                    }
                }
            }

            SaathiSurfaceCard(
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.guard_input_label),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.guard_input_placeholder),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = TextSecondary.copy(alpha = 0.7f)
                            )
                        )
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DeepTeal,
                        unfocusedBorderColor = BorderSoft,
                        focusedContainerColor = CreamBackground.copy(alpha = 0.5f),
                        unfocusedContainerColor = CreamBackground.copy(alpha = 0.5f)
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipText = clipboardManager.getText()?.text.orEmpty()
                            if (clipText.isNotBlank()) {
                                onInputChange(clipText)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            tint = DeepTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.guard_paste),
                            style = MaterialTheme.typography.labelLarge.copy(color = DeepTeal)
                        )
                    }

                    if (inputText.isNotBlank()) {
                        OutlinedButton(
                            onClick = onClearClick,
                            modifier = Modifier.height(50.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.guard_clear),
                                style = MaterialTheme.typography.labelLarge.copy(color = TextSecondary)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { onCheckClick(inputText) },
                    enabled = inputText.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
                ) {
                    Text(
                        text = stringResource(R.string.guard_check_button),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.guard_try_samples),
                    style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary)
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SampleGuardChip(stringResource(R.string.guard_sample_power)) {
                        onCheckClick(SaathiSampleData.sampleGuardExamples[0])
                    }
                    SampleGuardChip(stringResource(R.string.guard_sample_kyc)) {
                        onCheckClick(SaathiSampleData.sampleGuardExamples[1])
                    }
                    SampleGuardChip(stringResource(R.string.guard_sample_irctc)) {
                        onCheckClick(SaathiSampleData.sampleGuardExamples[2])
                    }
                }
            }

            AnimatedContent(targetState = result, label = "guard_result_anim") { safetyResult ->
                if (safetyResult != null) {
                    GuardResultCard(
                        result = safetyResult,
                        onCallFamilyHelp = onCallFamilyHelp
                    )
                } else {
                    SaathiSurfaceCard(
                        containerColor = CardWhite,
                        elevation = 1.dp,
                        contentPadding = PaddingValues(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.guard_signs_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        VerdictMiniLegend(
                            label = stringResource(R.string.guard_safe),
                            description = stringResource(R.string.guard_safe_desc),
                            bg = SafeGreenBg,
                            accent = SafeGreenAccent
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        VerdictMiniLegend(
                            label = stringResource(R.string.guard_suspicious),
                            description = stringResource(R.string.guard_suspicious_desc),
                            bg = WarmAmberBg,
                            accent = WarmAmberAccent
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        VerdictMiniLegend(
                            label = stringResource(R.string.guard_dangerous),
                            description = stringResource(R.string.guard_dangerous_desc),
                            bg = SoftCoralBg,
                            accent = EmergencyRed
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SampleGuardChip(
    label: String,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = DeepTeal,
                    fontWeight = FontWeight.SemiBold
                )
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = DeepTealContainer.copy(alpha = 0.55f)
        ),
        border = null
    )
}

@Composable
private fun GuardResultCard(
    result: LinkSafetyResult,
    onCallFamilyHelp: () -> Unit
) {
    val (bgColor, accentColor, icon, badgeLabel) = when (result.verdict) {
        SafetyVerdict.SAFE -> Quad(
            SafeGreenBg,
            SafeGreenAccent,
            Icons.Rounded.CheckCircle,
            stringResource(R.string.guard_badge_safe)
        )
        SafetyVerdict.SUSPICIOUS -> Quad(
            WarmAmberBg,
            WarmAmberAccent,
            Icons.Rounded.Warning,
            stringResource(R.string.guard_badge_suspicious)
        )
        SafetyVerdict.DANGEROUS -> Quad(
            SoftCoralBg,
            EmergencyRed,
            Icons.Rounded.Dangerous,
            stringResource(R.string.guard_badge_dangerous)
        )
    }

    SaathiSurfaceCard(
        containerColor = bgColor,
        borderColor = accentColor.copy(alpha = 0.45f),
        elevation = 4.dp,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(accentColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = badgeLabel,
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = accentColor,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
                Text(
                    text = result.headline,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = result.plainExplanation,
            style = MaterialTheme.typography.bodyLarge.copy(
                color = TextPrimary
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.78f))
                .padding(14.dp)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.guard_what_next),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = result.nextStepAdvice,
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary)
                )
            }
        }

        if (result.verdict != SafetyVerdict.SAFE) {
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onCallFamilyHelp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.guard_ask_family),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

@Composable
private fun VerdictMiniLegend(
    label: String,
    description: String,
    bg: Color,
    accent: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
        )
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

@Preview(showBackground = true)
@Composable
private fun DigitalGuardPreview() {
    SaathiTheme {
        DigitalGuardScreen(
            inputText = SaathiSampleData.sampleGuardExamples[0],
            result = LinkSafetyResult(
                input = SaathiSampleData.sampleGuardExamples[0],
                verdict = SafetyVerdict.DANGEROUS,
                headline = "Dangerous — Do Not Open",
                plainExplanation = "This message uses urgent fear tactics to steal money.",
                nextStepAdvice = "Delete this message right away."
            ),
            onInputChange = {},
            onCheckClick = {},
            onClearClick = {},
            onCallFamilyHelp = {},
            onBackClick = {}
        )
    }
}
