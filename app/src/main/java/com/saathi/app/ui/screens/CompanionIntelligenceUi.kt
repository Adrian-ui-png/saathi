package com.saathi.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saathi.app.R
import com.saathi.app.intelligence.FamilyNotificationPreferences
import com.saathi.app.intelligence.MemoryCategory
import com.saathi.app.intelligence.PrivacySharingSettings
import com.saathi.app.intelligence.SaathiFamilyNotification
import com.saathi.app.intelligence.SaathiMemoryItem
import com.saathi.app.state.SaathiUiState
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.components.StatusPill
import com.saathi.app.ui.theme.BorderSoft
import com.saathi.app.ui.theme.CreamBackground
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.EmergencyRed
import com.saathi.app.ui.theme.SafeGreenAccent
import com.saathi.app.ui.theme.SafeGreenBg
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary
import com.saathi.app.ui.theme.WarmAmberAccent
import com.saathi.app.ui.theme.WarmAmberBg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeniorMemoryAndPrivacySection(
    state: SaathiUiState,
    onSaveMemory: (MemoryCategory, String, String) -> Unit,
    onUpdateMemory: (String, String, Boolean?) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onUpdatePrivacySettings: (PrivacySharingSettings) -> Unit
) {
    var selectedCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var editingMemory by remember { mutableStateOf<SaathiMemoryItem?>(null) }
    var showAddMemoryDialog by remember { mutableStateOf(false) }

    val privacy = state.privacySharingSettings
    val memories = state.companionMemories
    val filteredMemories = remember(memories, selectedCategory) {
        if (selectedCategory == null) memories else memories.filter { it.category == selectedCategory }
    }

    // What Saathi Remembers Card
    SaathiSurfaceCard(
        contentPadding = PaddingValues(18.dp),
        borderColor = DeepTeal.copy(alpha = 0.28f),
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
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = null,
                    tint = DeepTeal,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(R.string.memory_section_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = stringResource(R.string.memory_section_subtitle),
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                }
            }
            IconButton(onClick = { showAddMemoryDialog = true }) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.memory_add_cta),
                    tint = DeepTeal
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text(stringResource(R.string.memory_filter_all), maxLines = 1, softWrap = false) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = DeepTealContainer,
                    selectedLabelColor = DeepTeal
                )
            )
            MemoryCategory.entries.forEach { cat ->
                val label = when (cat) {
                    MemoryCategory.PERSONAL_PREFERENCES -> stringResource(R.string.memory_cat_preferences)
                    MemoryCategory.DAILY_ROUTINE -> stringResource(R.string.memory_cat_routine)
                    MemoryCategory.IMPORTANT_CONVERSATIONS -> stringResource(R.string.memory_cat_conversations)
                    MemoryCategory.WELLBEING_PATTERNS -> stringResource(R.string.memory_cat_patterns)
                }
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(label, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DeepTealContainer,
                        selectedLabelColor = DeepTeal
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (filteredMemories.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CreamBackground,
                border = BorderStroke(1.dp, BorderSoft),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.memory_empty_message),
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filteredMemories.take(15).forEach { mem ->
                    val categoryLabel = when (mem.category) {
                        MemoryCategory.PERSONAL_PREFERENCES -> stringResource(R.string.memory_cat_preferences)
                        MemoryCategory.DAILY_ROUTINE -> stringResource(R.string.memory_cat_routine)
                        MemoryCategory.IMPORTANT_CONVERSATIONS -> stringResource(R.string.memory_cat_conversations)
                        MemoryCategory.WELLBEING_PATTERNS -> stringResource(R.string.memory_cat_patterns)
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CreamBackground,
                        border = BorderStroke(1.dp, BorderSoft),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = categoryLabel,
                                    backgroundColor = DeepTealContainer,
                                    contentColor = DeepTeal,
                                    showDot = false
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { editingMemory = mem },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.memory_edit),
                                            tint = DeepTeal,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteMemory(mem.id) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.memory_delete),
                                            tint = EmergencyRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = mem.fact,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            val categoryAllowed = privacy.allowsCategory(mem.category, mem.isEmotional)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (!mem.isConfirmed) {
                                        stringResource(R.string.memory_inferred_note)
                                    } else if (!categoryAllowed) {
                                        stringResource(R.string.memory_private_category_locked)
                                    } else {
                                        stringResource(R.string.memory_share_with_family)
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = mem.shareWithFamily && categoryAllowed,
                                    enabled = categoryAllowed,
                                    onCheckedChange = { checked ->
                                        onUpdateMemory(mem.id, mem.fact, checked)
                                    },
                                    colors = SwitchDefaults.colors(checkedTrackColor = DeepTeal)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Privacy & Family Sharing Permissions Card
    SaathiSurfaceCard(
        contentPadding = PaddingValues(18.dp),
        borderColor = SafeGreenAccent.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = DeepTeal,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = stringResource(R.string.privacy_section_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = stringResource(R.string.privacy_transcripts_guarantee),
                    style = MaterialTheme.typography.bodySmall.copy(color = SafeGreenAccent)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        PrivacyToggleRow(
            title = stringResource(R.string.privacy_share_wellbeing),
            subtitle = stringResource(R.string.privacy_share_wellbeing_desc),
            checked = privacy.shareWellbeingSummary,
            onToggle = {
                onUpdatePrivacySettings(privacy.copy(shareWellbeingSummary = !privacy.shareWellbeingSummary))
            }
        )
        PrivacyToggleRow(
            title = stringResource(R.string.privacy_share_routine),
            subtitle = stringResource(R.string.privacy_share_routine_desc),
            checked = privacy.shareDailyRoutine,
            onToggle = {
                onUpdatePrivacySettings(privacy.copy(shareDailyRoutine = !privacy.shareDailyRoutine))
            }
        )
        PrivacyToggleRow(
            title = stringResource(R.string.privacy_share_preferences),
            subtitle = stringResource(R.string.privacy_share_preferences_desc),
            checked = privacy.sharePersonalPreferences,
            onToggle = {
                onUpdatePrivacySettings(privacy.copy(sharePersonalPreferences = !privacy.sharePersonalPreferences))
            }
        )
        PrivacyToggleRow(
            title = stringResource(R.string.privacy_share_conversations),
            subtitle = stringResource(R.string.privacy_share_conversations_desc),
            checked = privacy.shareImportantConversations,
            onToggle = {
                onUpdatePrivacySettings(
                    privacy.copy(shareImportantConversations = !privacy.shareImportantConversations)
                )
            }
        )
        PrivacyToggleRow(
            title = stringResource(R.string.privacy_share_emotional),
            subtitle = stringResource(R.string.privacy_share_emotional_desc),
            checked = privacy.shareEmotionalInsights,
            onToggle = {
                onUpdatePrivacySettings(privacy.copy(shareEmotionalInsights = !privacy.shareEmotionalInsights))
            }
        )
    }

    editingMemory?.let { target ->
        var draftFact by remember(target.id) { mutableStateOf(target.fact) }
        AlertDialog(
            onDismissRequest = { editingMemory = null },
            containerColor = Color.White,
            title = { Text(stringResource(R.string.memory_edit_title), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = draftFact,
                    onValueChange = { draftFact = it.take(240) },
                    label = { Text(stringResource(R.string.memory_fact_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (draftFact.isNotBlank()) {
                            onUpdateMemory(target.id, draftFact.trim(), target.shareWithFamily)
                            editingMemory = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
                ) {
                    Text(stringResource(R.string.memory_save_btn), color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMemory = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (showAddMemoryDialog) {
        var newFact by remember { mutableStateOf("") }
        var chosenCategory by remember { mutableStateOf(MemoryCategory.PERSONAL_PREFERENCES) }
        AlertDialog(
            onDismissRequest = { showAddMemoryDialog = false },
            containerColor = Color.White,
            title = { Text(stringResource(R.string.memory_add_cta), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MemoryCategory.entries.forEach { cat ->
                            val label = when (cat) {
                                MemoryCategory.PERSONAL_PREFERENCES -> stringResource(R.string.memory_cat_preferences)
                                MemoryCategory.DAILY_ROUTINE -> stringResource(R.string.memory_cat_routine)
                                MemoryCategory.IMPORTANT_CONVERSATIONS -> stringResource(R.string.memory_cat_conversations)
                                MemoryCategory.WELLBEING_PATTERNS -> stringResource(R.string.memory_cat_patterns)
                            }
                            FilterChip(
                                selected = chosenCategory == cat,
                                onClick = { chosenCategory = cat },
                                label = { Text(label, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newFact,
                        onValueChange = { newFact = it.take(240) },
                        label = { Text(stringResource(R.string.memory_fact_hint)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newFact.isNotBlank()) {
                            onSaveMemory(chosenCategory, "", newFact.trim())
                            showAddMemoryDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
                ) {
                    Text(stringResource(R.string.memory_save_btn), color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMemoryDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun PrivacyToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedTrackColor = DeepTeal)
        )
    }
}

@Composable
fun FamilyReportsHistorySection(state: SaathiUiState) {
    val privacy = state.privacySharingSettings
    val dailyReport = state.familyDailyReports.firstOrNull()
    val weeklyReport = state.familyWeeklyReports.firstOrNull()
    val routine = state.routineInsightSummary

    // Daily Summary Report Card
    SaathiSurfaceCard(
        contentPadding = PaddingValues(16.dp),
        cornerRadius = 22.dp,
        borderColor = DeepTeal.copy(alpha = 0.25f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = DeepTeal, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.family_daily_report_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (!privacy.shareWellbeingSummary) {
            Text(
                text = stringResource(R.string.family_report_private_notice),
                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
            )
        } else if (dailyReport == null || !dailyReport.hasRecordedActivity) {
            Text(
                text = stringResource(R.string.family_daily_report_empty),
                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
            )
        } else {
            Text(
                text = dailyReport.medicationSummaryText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(
                    R.string.family_report_water_exercise,
                    dailyReport.waterGlasses,
                    dailyReport.waterGoalGlasses,
                    dailyReport.breathingSessions,
                    dailyReport.meditationSessions
                ),
                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
            )
            if (dailyReport.recordedMoods.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${stringResource(R.string.wellbeing_mood_title)}: ${dailyReport.recordedMoods.joinToString(", ")}",
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                )
            }
            if (dailyReport.routineObservation.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = dailyReport.routineObservation,
                    style = MaterialTheme.typography.bodySmall.copy(color = DeepTeal)
                )
            }
            if (dailyReport.positiveInsights.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                dailyReport.positiveInsights.forEach { note ->
                    Text(
                        text = "• $note",
                        style = MaterialTheme.typography.bodySmall.copy(color = SafeGreenAccent)
                    )
                }
            }
            if (dailyReport.pendingOrMissedItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                dailyReport.pendingOrMissedItems.forEach { item ->
                    Text(
                        text = "• $item",
                        style = MaterialTheme.typography.bodySmall.copy(color = WarmAmberAccent)
                    )
                }
            }
            if (dailyReport.sharedMemories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.family_shared_notes_title),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                dailyReport.sharedMemories.forEach { shared ->
                    Text(
                        text = "• $shared",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                }
            }
        }
    }

    // Weekly Trend Report Card
    SaathiSurfaceCard(
        contentPadding = PaddingValues(16.dp),
        cornerRadius = 22.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = DeepTeal, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.family_weekly_report_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (!privacy.shareWellbeingSummary) {
            Text(
                text = stringResource(R.string.family_report_private_notice),
                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
            )
        } else if (weeklyReport == null || weeklyReport.daysWithRecordedData == 0) {
            Text(
                text = stringResource(R.string.family_weekly_report_empty),
                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
            )
        } else {
            Text(
                text = "${weeklyReport.startDateIso} – ${weeklyReport.endDateIso} (${weeklyReport.daysWithRecordedData} days recorded)",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = DeepTeal,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = weeklyReport.medicationAdherenceSummary, style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary))
            Text(text = weeklyReport.waterConsistencySummary, style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary))
            Text(text = weeklyReport.exerciseSummary, style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary))
            Text(text = weeklyReport.moodTrendsSummary, style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary))
            if (weeklyReport.routineChangesSummary.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = weeklyReport.routineChangesSummary, style = MaterialTheme.typography.bodySmall.copy(color = DeepTeal))
            }
            if (routine.observedDaysCount >= 2 && privacy.shareDailyRoutine && routine.typicalWakeTime != null) {
                Text(
                    text = "Typical wake time: ${routine.typicalWakeTime}",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
            }
            weeklyReport.positiveImprovements.forEach { improvement ->
                Text(text = "• $improvement", style = MaterialTheme.typography.bodySmall.copy(color = SafeGreenAccent))
            }
            weeklyReport.familyAttentionNotes.forEach { note ->
                Text(text = "• $note", style = MaterialTheme.typography.bodySmall.copy(color = WarmAmberAccent))
            }
        }
    }
}

@Composable
fun FamilyPatternNotificationsSection(
    notifications: List<SaathiFamilyNotification>,
    onMarkNotificationRead: (String) -> Unit
) {
    if (notifications.isEmpty()) return

    Text(
        text = stringResource(R.string.family_pattern_alerts_title),
        style = MaterialTheme.typography.titleMedium.copy(
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        ),
        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
    )

    notifications.forEach { item ->
        SaathiSurfaceCard(
            containerColor = if (item.isRead) Color.White else WarmAmberBg.copy(alpha = 0.7f),
            borderColor = if (item.isRead) BorderSoft else WarmAmberAccent.copy(alpha = 0.45f),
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (item.isRead) DeepTeal else WarmAmberAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.message,
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                    if (item.timestampMillis > 0L) {
                        val timeText = SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault())
                            .format(Date(item.timestampMillis))
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                        )
                    }
                }
                if (!item.isRead) {
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { onMarkNotificationRead(item.id) },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(R.string.family_mark_read), maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
fun FamilyNotificationPreferencesCard(
    prefs: FamilyNotificationPreferences,
    onUpdatePrefs: (FamilyNotificationPreferences) -> Unit
) {
    SaathiSurfaceCard(
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.family_notif_prefs_title),
            style = MaterialTheme.typography.titleMedium.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = stringResource(R.string.family_notif_prefs_subtitle),
            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
        )
        Spacer(modifier = Modifier.height(8.dp))
        PrivacyToggleRow(
            title = stringResource(R.string.family_notif_missed_meds),
            subtitle = stringResource(R.string.family_notif_missed_meds_desc),
            checked = prefs.notifyRepeatedMissedMeds,
            onToggle = {
                onUpdatePrefs(prefs.copy(notifyRepeatedMissedMeds = !prefs.notifyRepeatedMissedMeds))
            }
        )
        PrivacyToggleRow(
            title = stringResource(R.string.family_notif_mood_shift),
            subtitle = stringResource(R.string.family_notif_mood_shift_desc),
            checked = prefs.notifyPersistentMoodShift,
            onToggle = {
                onUpdatePrefs(prefs.copy(notifyPersistentMoodShift = !prefs.notifyPersistentMoodShift))
            }
        )
        PrivacyToggleRow(
            title = stringResource(R.string.family_notif_low_water),
            subtitle = stringResource(R.string.family_notif_low_water_desc),
            checked = prefs.notifyLowWaterHabit,
            onToggle = {
                onUpdatePrefs(prefs.copy(notifyLowWaterHabit = !prefs.notifyLowWaterHabit))
            }
        )
        PrivacyToggleRow(
            title = stringResource(R.string.family_notif_routine_change),
            subtitle = stringResource(R.string.family_notif_routine_change_desc),
            checked = prefs.notifyRoutineChanges,
            onToggle = {
                onUpdatePrefs(prefs.copy(notifyRoutineChanges = !prefs.notifyRoutineChanges))
            }
        )
    }
}
