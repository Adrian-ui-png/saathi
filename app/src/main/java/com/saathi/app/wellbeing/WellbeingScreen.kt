package com.saathi.app.wellbeing

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SentimentSatisfied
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saathi.app.R
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.components.StatusPill
import com.saathi.app.ui.theme.BorderSoft
import com.saathi.app.ui.theme.CardWhite
import com.saathi.app.ui.theme.CreamBackground
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.EmergencyRed
import com.saathi.app.ui.theme.LightBlue
import com.saathi.app.ui.theme.LightBlueAccent
import com.saathi.app.ui.theme.SafeGreenAccent
import com.saathi.app.ui.theme.SafeGreenBg
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary
import com.saathi.app.ui.theme.WarmAmberAccent
import com.saathi.app.ui.theme.WarmAmberBg
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
private fun sourceDisplayLabel(source: RecordSource): String = when (source) {
    RecordSource.AI_COMPANION -> stringResource(R.string.wellbeing_source_saathi)
    RecordSource.MANUAL -> stringResource(R.string.wellbeing_source_manual)
    RecordSource.FAMILY -> stringResource(R.string.wellbeing_source_family)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WellbeingScreen(
    state: WellbeingState,
    onMarkMedicationTaken: (String) -> Unit,
    onSkipMedicationDose: (String) -> Unit = {},
    onAddMedication: (name: String, dosage: String, timeSlot: String) -> Unit,
    onAddReminder: (title: String, timeLabel: String, recurrence: ReminderRecurrence) -> Unit,
    onCancelReminder: (String) -> Unit,
    onRecordMood: (String) -> Unit,
    onRecordSleep: (String, Double) -> Unit,
    onAddActivity: (String) -> Unit = {},
    onDrinkWater: () -> Unit,
    onStartExercise: (WellbeingExerciseType) -> Unit,
    onCompleteExercise: (WellbeingExerciseType, Int) -> Unit,
    onDismissExercise: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayIso = remember { LocalDate.now().toString() }
    val waterToday = if (state.waterDateIso == todayIso) state.waterGlassesToday else 0
    val breathingMins = if (state.exerciseDateIso == todayIso) state.breathingMinutesToday else 0
    val meditationMins = if (state.exerciseDateIso == todayIso) state.meditationMinutesToday else 0

    var showAddMedDialog by remember { mutableStateOf(false) }
    var showAddReminderDialog by remember { mutableStateOf(false) }
    var showAddNoteDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CreamBackground,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        tint = TextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.wellbeing_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Today's Medications
            SaathiSurfaceCard(
                containerColor = CardWhite,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Medication,
                            contentDescription = null,
                            tint = DeepTeal,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.wellbeing_medications),
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    IconButton(onClick = { showAddMedDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.wellbeing_add_medicine),
                            tint = DeepTeal
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (state.medications.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CreamBackground,
                        border = BorderStroke(1.dp, BorderSoft),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "No medicines added yet",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Tap the + button above whenever you want to add your prescribed medications.",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                        }
                    }
                }

                state.medications.forEach { med ->
                    val statusToday = med.statusOn(todayIso)
                    val taken = statusToday == MedicationDoseStatus.TAKEN
                    val skipped = statusToday == MedicationDoseStatus.SKIPPED
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            taken -> SafeGreenBg
                            skipped -> WarmAmberBg.copy(alpha = 0.65f)
                            else -> CreamBackground
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                taken -> SafeGreenAccent.copy(alpha = 0.35f)
                                skipped -> WarmAmberAccent.copy(alpha = 0.35f)
                                else -> BorderSoft
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                        text = "${med.dosage} • ${med.timeSlotLabel}" +
                                            if (med.instructions.isNotBlank()) " • ${med.instructions}" else "",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                    )
                                    if (med.lastStatusDate == todayIso) {
                                        Text(
                                            text = sourceDisplayLabel(med.source),
                                            style = MaterialTheme.typography.labelSmall.copy(color = DeepTeal)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                when {
                                    taken -> StatusPill(
                                        text = med.takenAtLabel ?: stringResource(R.string.wellbeing_taken),
                                        backgroundColor = SafeGreenAccent,
                                        contentColor = Color.White,
                                        showDot = false
                                    )
                                    skipped -> StatusPill(
                                        text = stringResource(R.string.wellbeing_skipped),
                                        backgroundColor = WarmAmberAccent,
                                        contentColor = Color.White,
                                        showDot = false
                                    )
                                    else -> StatusPill(
                                        text = statusToday.displayLabel,
                                        backgroundColor = DeepTealContainer,
                                        contentColor = DeepTeal,
                                        showDot = false
                                    )
                                }
                            }
                            if (!taken) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onMarkMedicationTaken(med.id) },
                                        modifier = Modifier.weight(1f),
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.wellbeing_mark_taken),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (!skipped) {
                                        OutlinedButton(
                                            onClick = { onSkipMedicationDose(med.id) },
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = stringResource(R.string.wellbeing_skip_btn),
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Hydration & Mind Exercises
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SaathiSurfaceCard(
                    onClick = onDrinkWater,
                    containerColor = LightBlue,
                    borderColor = LightBlueAccent.copy(alpha = 0.25f),
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalDrink,
                        contentDescription = null,
                        tint = LightBlueAccent,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.wellbeing_water_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = stringResource(R.string.wellbeing_water_count, waterToday, state.waterGoalGlasses),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = LightBlueAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = stringResource(R.string.wellbeing_tap_add_glass),
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                }

                SaathiSurfaceCard(
                    onClick = { onStartExercise(WellbeingExerciseType.BREATHING) },
                    containerColor = SoftMint,
                    borderColor = DeepTeal.copy(alpha = 0.25f),
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Air,
                        contentDescription = null,
                        tint = DeepTeal,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.wellbeing_breathing_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = stringResource(R.string.wellbeing_minutes_today, breathingMins),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = DeepTeal,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = stringResource(R.string.wellbeing_start_guided),
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                }
            }

            // Guided Meditation Card
            SaathiSurfaceCard(
                onClick = { onStartExercise(WellbeingExerciseType.MEDITATION) },
                containerColor = CardWhite,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(DeepTealContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SelfImprovement,
                                contentDescription = null,
                                tint = DeepTeal,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.wellbeing_meditation_title),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = stringResource(R.string.wellbeing_minutes_today, meditationMins),
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                        }
                    }
                    StatusPill(
                        text = stringResource(R.string.wellbeing_start),
                        backgroundColor = DeepTeal,
                        contentColor = Color.White,
                        showDot = false
                    )
                }
            }

            // 3. Mood Check-in
            SaathiSurfaceCard(
                containerColor = CardWhite,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.SentimentSatisfied,
                        contentDescription = null,
                        tint = DeepTeal,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.wellbeing_mood_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                val latestMood = state.moodHistory.firstOrNull()
                if (latestMood != null) {
                    Text(
                        text = "${latestMood.mood} • ${latestMood.timeLabel} • ${sourceDisplayLabel(latestMood.source)}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = DeepTeal,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MoodOption.entries.forEach { mood ->
                        val selected = latestMood?.mood == mood.label && latestMood.dateIso == todayIso
                        FilterChip(
                            selected = selected,
                            onClick = { onRecordMood(mood.label) },
                            label = { Text("${mood.emoji} ${mood.label}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepTealContainer,
                                selectedLabelColor = DeepTeal
                            )
                        )
                    }
                }
            }

            // 4. Sleep Check-in
            SaathiSurfaceCard(
                containerColor = CardWhite,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = DeepTeal,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.wellbeing_sleep_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val latestSleep = state.sleepHistory.firstOrNull()
                if (latestSleep != null) {
                    val wakeText = latestSleep.wakeUpTimeLabel?.let { " • Woke at $it" }.orEmpty()
                    Text(
                        text = "${latestSleep.quality} (${latestSleep.hoursSlept} hrs)$wakeText • ${sourceDisplayLabel(latestSleep.source)}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = DeepTeal,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        SleepQuality.GOOD to 7.5,
                        SleepQuality.OKAY to 6.0,
                        SleepQuality.POOR to 4.5
                    ).forEach { (quality, hrs) ->
                        val selected = latestSleep?.quality == quality.label && latestSleep.dateIso == todayIso
                        FilterChip(
                            selected = selected,
                            onClick = { onRecordSleep(quality.label, hrs) },
                            label = { Text(quality.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepTealContainer,
                                selectedLabelColor = DeepTeal
                            )
                        )
                    }
                }
            }

            // 5. Scheduled Reminders (Medications, Activities & Appointments)
            SaathiSurfaceCard(
                containerColor = CardWhite,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = DeepTeal,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.wellbeing_reminders_title),
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    IconButton(onClick = { showAddReminderDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.wellbeing_add_reminder),
                            tint = DeepTeal
                        )
                    }
                }
                if (state.reminders.isEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.wellbeing_no_reminders),
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    state.reminders.forEach { reminder ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WarmAmberBg.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = reminder.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    val medMeta = buildString {
                                        append(reminder.timeLabel)
                                        append(" • ")
                                        append(reminder.recurrence.displayLabel)
                                        if (!reminder.dosage.isNullOrBlank()) {
                                            append(" • ${reminder.dosage}")
                                        }
                                    }
                                    Text(
                                        text = medMeta,
                                        style = MaterialTheme.typography.bodySmall.copy(color = WarmAmberAccent)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = sourceDisplayLabel(reminder.source),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = DeepTeal,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                        if (reminder.notificationScheduled) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Rounded.NotificationsActive,
                                                    contentDescription = null,
                                                    tint = SafeGreenAccent,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = stringResource(R.string.wellbeing_notif_on),
                                                    style = MaterialTheme.typography.labelSmall.copy(color = SafeGreenAccent)
                                                )
                                            }
                                        }
                                    }
                                }
                                IconButton(onClick = { onCancelReminder(reminder.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.common_cancel),
                                        tint = EmergencyRed
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Daily Health & Activity Notes
            SaathiSurfaceCard(
                containerColor = CardWhite,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = DeepTeal,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.wellbeing_activity_title),
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    IconButton(onClick = { showAddNoteDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.wellbeing_add_note),
                            tint = DeepTeal
                        )
                    }
                }
                if (state.activityLogs.isEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.wellbeing_no_notes),
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    state.activityLogs.take(10).forEach { entry ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SoftMint.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "${entry.dateIso} • ${entry.timeLabel} • ${sourceDisplayLabel(entry.source)}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = DeepTeal)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    val activeExercise = state.activeExercise
    if (activeExercise != null) {
        GuidedExerciseDialog(
            type = activeExercise,
            targetMinutes = state.activeExerciseTargetMinutes,
            onComplete = { mins -> onCompleteExercise(activeExercise, mins) },
            onDismiss = onDismissExercise
        )
    }

    if (showAddMedDialog) {
        AddMedicationDialog(
            onSave = { name, dosage, timeSlot ->
                onAddMedication(name, dosage, timeSlot)
                showAddMedDialog = false
            },
            onDismiss = { showAddMedDialog = false }
        )
    }

    if (showAddReminderDialog) {
        AddReminderDialog(
            onSave = { title, timeLabel, recurrence ->
                onAddReminder(title, timeLabel, recurrence)
                showAddReminderDialog = false
            },
            onDismiss = { showAddReminderDialog = false }
        )
    }

    if (showAddNoteDialog) {
        AddActivityNoteDialog(
            onSave = { title ->
                onAddActivity(title)
                showAddNoteDialog = false
            },
            onDismiss = { showAddNoteDialog = false }
        )
    }
}

@Composable
private fun GuidedExerciseDialog(
    type: WellbeingExerciseType,
    targetMinutes: Int,
    onComplete: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var inhalePhase by remember { mutableStateOf(true) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    val targetTotalSeconds = (targetMinutes.coerceIn(1, 30) * 60)

    LaunchedEffect(type, targetMinutes) {
        while (true) {
            delay(1_000L)
            elapsedSeconds++
            if (elapsedSeconds % 4 == 0) {
                inhalePhase = !inhalePhase
            }
        }
    }

    val bubbleScale by animateFloatAsState(
        targetValue = if (inhalePhase) 1.18f else 0.85f,
        animationSpec = tween(durationMillis = 3600),
        label = "breath_scale"
    )

    val phaseText = if (type == WellbeingExerciseType.BREATHING) {
        if (inhalePhase) "Breathe in slowly..." else "Breathe out gently..."
    } else {
        "Relax your shoulders. Focus on your breath."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = if (type == WellbeingExerciseType.BREATHING) {
                    stringResource(R.string.wellbeing_breathing_title)
                } else {
                    stringResource(R.string.wellbeing_meditation_title)
                },
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .scale(bubbleScale)
                        .clip(CircleShape)
                        .background(DeepTealContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (type == WellbeingExerciseType.BREATHING) Icons.Rounded.Air else Icons.Rounded.SelfImprovement,
                        contentDescription = null,
                        tint = DeepTeal,
                        modifier = Modifier.size(56.dp)
                    )
                }
                Text(
                    text = phaseText,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = DeepTeal,
                        fontWeight = FontWeight.Bold
                    )
                )
                val remaining = (targetTotalSeconds - elapsedSeconds).coerceAtLeast(0)
                Text(
                    text = "${elapsedSeconds / 60}:${(elapsedSeconds % 60).toString().padStart(2, '0')} / $targetMinutes:00" +
                        if (remaining == 0) " • Goal Reached!" else "",
                    style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onComplete(((elapsedSeconds + 59) / 60).coerceAtLeast(1)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.wellbeing_finish_session),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape
            ) {
                Text(stringResource(R.string.common_cancel), color = TextSecondary)
            }
        }
    )
}

@Composable
private fun AddMedicationDialog(
    onSave: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("1 tablet") }
    var timeSlot by remember { mutableStateOf("8:00 AM") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text(stringResource(R.string.wellbeing_add_medicine), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Medicine Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dosage,
                    onValueChange = { dosage = it },
                    label = { Text("Dosage") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = timeSlot,
                    onValueChange = { timeSlot = it },
                    label = { Text("Time (e.g. 8:00 AM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.trim().length >= 2) onSave(name, dosage, timeSlot) },
                enabled = name.trim().length >= 2,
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

@Composable
private fun AddReminderDialog(
    onSave: (String, String, ReminderRecurrence) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var timeLabel by remember { mutableStateOf("5:30 PM") }
    var recurrence by remember { mutableStateOf(ReminderRecurrence.DAILY) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text(stringResource(R.string.wellbeing_add_reminder), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Reminder (e.g. Take evening medicine)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { timeLabel = it },
                    label = { Text("Time with AM/PM (e.g. 5:30 PM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderRecurrence.entries.forEach { rec ->
                        FilterChip(
                            selected = recurrence == rec,
                            onClick = { recurrence = rec },
                            label = { Text(rec.displayLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepTealContainer,
                                selectedLabelColor = DeepTeal
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.trim().length >= 2) onSave(title, timeLabel, recurrence) },
                enabled = title.trim().length >= 2,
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

@Composable
private fun AddActivityNoteDialog(
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text(stringResource(R.string.wellbeing_add_note), fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Note (e.g. Morning walk / Visited daughter)") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (title.trim().length >= 2) onSave(title) },
                enabled = title.trim().length >= 2,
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
