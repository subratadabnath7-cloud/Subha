package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FirestoreDailyGoal
import com.example.data.model.FirestoreReminder
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanLight
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisSurfaceBorder
import com.example.ui.theme.JarvisSurfaceVariant
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class TaskDashboardSection(val label: String) {
    GOALS("DAILY GOALS"),
    REMINDERS("REMINDERS")
}

/**
 * Persistent Cloud Firestore-backed Task Dashboard in the JARVIS HUD.
 * Tracks Daily Goals and Upcoming Reminders with real-time snapshot sync,
 * priority levels, quick creation composers, and completion toggles.
 */
@Composable
fun TaskDashboardCard(
    goals: List<FirestoreDailyGoal>,
    reminders: List<FirestoreReminder>,
    isSyncing: Boolean = false,
    errorMessage: String? = null,
    onAddGoal: (title: String, category: String, priority: String) -> Unit,
    onToggleGoal: (goalId: String, completed: Boolean) -> Unit,
    onDeleteGoal: (goalId: String) -> Unit,
    onAddReminder: (title: String, notes: String, dueAtMillis: Long, priority: String) -> Unit,
    onToggleReminder: (reminderId: String, completed: Boolean) -> Unit,
    onDeleteReminder: (reminderId: String) -> Unit,
    onDismissError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val pulse = rememberHudPulseState(isActive = isSyncing, label = "TaskDashboardPulse")

    var activeSection by remember { mutableStateOf(TaskDashboardSection.GOALS) }
    var goalTitle by remember { mutableStateOf("") }
    var goalPriority by remember { mutableStateOf("medium") }

    var reminderTitle by remember { mutableStateOf("") }
    var reminderNotes by remember { mutableStateOf("") }
    var reminderPriority by remember { mutableStateOf("medium") }
    var reminderOffsetIndex by remember { mutableIntStateOf(1) } // default +1h
    var customDueMillis by remember { mutableLongStateOf(0L) }

    val completedGoals = goals.count { it.isCompleted }
    val totalGoals = goals.size
    val goalProgress = if (totalGoals > 0) completedGoals.toFloat() / totalGoals else 0f
    val pendingReminders = reminders.count { !it.isCompleted }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = palette.accentColor,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 14.dp,
                breathingScale = 1f
            )
            .testTag("task_dashboard_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceTint),
        border = BorderStroke(1.dp, palette.accentColor.copy(alpha = pulse.borderAlpha))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.EventNote,
                        contentDescription = "Task Dashboard",
                        tint = palette.accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "TASK DASHBOARD",
                            color = palette.accentLight,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "$completedGoals/$totalGoals GOALS • $pendingReminders UPCOMING",
                            color = JarvisTextSecondary,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // Firestore Live Sync Indicator Badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(JarvisGreen.copy(alpha = 0.14f))
                        .border(1.dp, JarvisGreen.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                        .testTag("task_dashboard_sync_badge")
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .hudDotPulse(pulse)
                            .clip(CircleShape)
                            .background(if (errorMessage != null) JarvisAmber else JarvisGreen)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = "Firestore Synced",
                        tint = if (errorMessage != null) JarvisAmber else JarvisGreen,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isSyncing) "SYNCING" else "FIRESTORE",
                        color = if (errorMessage != null) JarvisAmber else JarvisGreen,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Goal Progress Bar
            LinearProgressIndicator(
                progress = { goalProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (totalGoals > 0 && completedGoals == totalGoals) JarvisGreen else palette.accentColor,
                trackColor = palette.borderTint
            )

            AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(JarvisAmber.copy(alpha = 0.14f))
                        .border(1.dp, JarvisAmber.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("task_dashboard_error_banner"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = JarvisAmber,
                        fontSize = 10.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "DISMISS",
                        color = JarvisTextPrimary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(onClick = onDismissError)
                            .padding(start = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Section Toggle Tabs (Daily Goals / Upcoming Reminders)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceVariantTint)
                    .border(1.dp, palette.borderTint, RoundedCornerShape(10.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TaskDashboardSection.entries.forEach { section ->
                    val selected = activeSection == section
                    val count = if (section == TaskDashboardSection.GOALS) totalGoals else reminders.size
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (selected) palette.accentColor.copy(alpha = 0.22f) else Color.Transparent
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) palette.accentColor else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { activeSection = section }
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .testTag("task_dashboard_tab_${section.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${section.label} ($count)",
                            color = if (selected) palette.accentLight else JarvisTextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (activeSection) {
                TaskDashboardSection.GOALS -> {
                    // Goal Input & Priority
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = goalTitle,
                            onValueChange = { goalTitle = it },
                            placeholder = {
                                Text(
                                    "Add cloud daily goal...",
                                    fontSize = 11.sp,
                                    color = JarvisTextSecondary
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("task_goal_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accentColor,
                                unfocusedBorderColor = palette.borderTint,
                                focusedTextColor = JarvisTextPrimary,
                                unfocusedTextColor = JarvisTextPrimary,
                                focusedContainerColor = palette.surfaceVariantTint,
                                unfocusedContainerColor = palette.surfaceVariantTint
                            ),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (goalTitle.isNotBlank()) {
                                    onAddGoal(goalTitle.trim(), "Productivity", goalPriority)
                                    goalTitle = ""
                                }
                            },
                            enabled = goalTitle.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentColor,
                                contentColor = Color(0xFF040812)
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("add_task_goal_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Daily Goal",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    PrioritySelectorRow(
                        selectedPriority = goalPriority,
                        onSelectPriority = { goalPriority = it },
                        tagPrefix = "goal"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (goals.isEmpty()) {
                        Text(
                            text = "No daily goals synced yet. Add one above or say \"Add goal...\" in EN/HI/BN.",
                            color = JarvisTextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.testTag("task_goals_empty_state")
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            goals.forEach { goal ->
                                FirestoreGoalRow(
                                    goal = goal,
                                    accentColor = palette.accentColor,
                                    onToggle = { onToggleGoal(goal.id, !goal.isCompleted) },
                                    onDelete = { onDeleteGoal(goal.id) }
                                )
                            }
                        }
                    }
                }

                TaskDashboardSection.REMINDERS -> {
                    val presetOffsets = remember {
                        listOf(
                            30 * 60_000L to "+30m",
                            60 * 60_000L to "+1h",
                            3 * 3_600_000L to "+3h",
                            24 * 3_600_000L to "Tomorrow"
                        )
                    }

                    OutlinedTextField(
                        value = reminderTitle,
                        onValueChange = { reminderTitle = it },
                        placeholder = {
                            Text(
                                "Reminder title (or voice: 'Remind me to...')",
                                fontSize = 11.sp,
                                color = JarvisTextSecondary
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_reminder_title_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accentColor,
                            unfocusedBorderColor = palette.borderTint,
                            focusedTextColor = JarvisTextPrimary,
                            unfocusedTextColor = JarvisTextPrimary,
                            focusedContainerColor = palette.surfaceVariantTint,
                            unfocusedContainerColor = palette.surfaceVariantTint
                        ),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = reminderNotes,
                            onValueChange = { reminderNotes = it },
                            placeholder = {
                                Text("Notes (optional)", fontSize = 11.sp, color = JarvisTextSecondary)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("task_reminder_notes_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accentColor,
                                unfocusedBorderColor = palette.borderTint,
                                focusedTextColor = JarvisTextPrimary,
                                unfocusedTextColor = JarvisTextPrimary,
                                focusedContainerColor = palette.surfaceVariantTint,
                                unfocusedContainerColor = palette.surfaceVariantTint
                            ),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (reminderTitle.isNotBlank()) {
                                    val dueAt = if (customDueMillis > 0L) {
                                        customDueMillis
                                    } else if (reminderOffsetIndex == 3) {
                                        tomorrowMorningMillis()
                                    } else {
                                        System.currentTimeMillis() + presetOffsets[reminderOffsetIndex].first
                                    }
                                    onAddReminder(
                                        reminderTitle.trim(),
                                        reminderNotes.trim(),
                                        dueAt,
                                        reminderPriority
                                    )
                                    reminderTitle = ""
                                    reminderNotes = ""
                                    customDueMillis = 0L
                                }
                            },
                            enabled = reminderTitle.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentColor,
                                contentColor = Color(0xFF040812)
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("add_task_reminder_button")
                        ) {
                            Text(
                                text = "SET",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Time offset + Priority row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        presetOffsets.forEachIndexed { idx, (_, label) ->
                            val selected = reminderOffsetIndex == idx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (selected) palette.accentColor.copy(alpha = 0.22f)
                                        else palette.surfaceVariantTint
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) palette.accentColor else palette.borderTint,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { reminderOffsetIndex = idx }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("reminder_offset_$idx")
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) palette.accentLight else JarvisTextSecondary,
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    PrioritySelectorRow(
                        selectedPriority = reminderPriority,
                        onSelectPriority = { reminderPriority = it },
                        tagPrefix = "reminder"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (reminders.isEmpty()) {
                        Text(
                            text = "No upcoming reminders scheduled. Schedule one above or via voice command.",
                            color = JarvisTextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.testTag("task_reminders_empty_state")
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            reminders.forEach { reminder ->
                                FirestoreReminderRow(
                                    reminder = reminder,
                                    accentColor = palette.accentColor,
                                    onToggle = { onToggleReminder(reminder.id, !reminder.isCompleted) },
                                    onDelete = { onDeleteReminder(reminder.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact HUD Visor summary strip for FuturisticHudOverlay showing active goals & next reminder.
 */
@Composable
fun TaskDashboardOverlaySummary(
    goals: List<FirestoreDailyGoal>,
    reminders: List<FirestoreReminder>,
    onToggleTopGoal: (FirestoreDailyGoal) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val pulse = rememberHudPulseState(isActive = reminders.any { !it.isCompleted }, label = "OverlayTasksPulse")
    val completedGoals = goals.count { it.isCompleted }
    val nextGoal = goals.firstOrNull { !it.isCompleted } ?: goals.firstOrNull()
    val nextReminder = reminders.firstOrNull { !it.isCompleted }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hud_overlay_task_dashboard_summary"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceTint.copy(alpha = 0.62f)),
        border = BorderStroke(1.dp, palette.accentColor.copy(alpha = pulse.borderAlpha))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .hudDotPulse(pulse)
                            .clip(CircleShape)
                            .background(JarvisGreen)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "CLOUD TASK DASHBOARD",
                        color = palette.accentLight,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = "$completedGoals/${goals.size} GOALS • ${reminders.count { !it.isCompleted }} REM",
                    color = JarvisTextSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            if (nextGoal != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(JarvisSurfaceVariant.copy(alpha = 0.6f))
                        .clickable { onToggleTopGoal(nextGoal) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (nextGoal.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = "Toggle Top Goal",
                        tint = if (nextGoal.isCompleted) JarvisGreen else palette.accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = nextGoal.title,
                        color = JarvisTextPrimary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (nextReminder != null) {
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(JarvisAmber.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Next Reminder",
                            tint = JarvisAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = nextReminder.title,
                            color = JarvisTextPrimary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = formatReminderTimeCompact(nextReminder.dueAtMillis),
                        color = JarvisAmber,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (nextGoal == null && nextReminder == null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "All cloud tasks & reminders clear.",
                    color = JarvisTextSecondary,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun PrioritySelectorRow(
    selectedPriority: String,
    onSelectPriority: (String) -> Unit,
    tagPrefix: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "PRIORITY:",
            color = JarvisTextSecondary,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
        listOf("low", "medium", "high").forEach { priority ->
            val selected = selectedPriority == priority
            val color = priorityColor(priority)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) color.copy(alpha = 0.22f) else JarvisSurfaceVariant)
                    .border(
                        1.dp,
                        if (selected) color else JarvisSurfaceBorder,
                        RoundedCornerShape(6.dp)
                    )
                    .clickable { onSelectPriority(priority) }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("${tagPrefix}_priority_$priority")
            ) {
                Text(
                    text = priority.uppercase(),
                    color = if (selected) color else JarvisTextSecondary,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun FirestoreGoalRow(
    goal: FirestoreDailyGoal,
    accentColor: Color,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val pColor = priorityColor(goal.priority)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(JarvisSurfaceVariant.copy(alpha = if (goal.isCompleted) 0.5f else 0.88f))
            .border(
                1.dp,
                if (goal.isCompleted) JarvisGreen.copy(alpha = 0.35f) else JarvisSurfaceBorder,
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onToggle)
            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            .testTag("task_goal_item_${goal.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (goal.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = if (goal.isCompleted) "Goal Completed" else "Mark Goal Complete",
            tint = if (goal.isCompleted) JarvisGreen else accentColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = goal.title,
                color = if (goal.isCompleted) JarvisTextSecondary else JarvisTextPrimary,
                fontSize = 12.sp,
                fontWeight = if (goal.isCompleted) FontWeight.Normal else FontWeight.SemiBold,
                textDecoration = if (goal.isCompleted) TextDecoration.LineThrough else TextDecoration.None
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Flag,
                    contentDescription = null,
                    tint = pColor,
                    modifier = Modifier.size(10.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "${goal.priority.uppercase()} • ${goal.category}",
                    color = pColor,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("delete_task_goal_${goal.id}")
        ) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Delete Goal",
                tint = JarvisTextSecondary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun FirestoreReminderRow(
    reminder: FirestoreReminder,
    accentColor: Color,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val isOverdue = !reminder.isCompleted && reminder.dueAtMillis > 0L && reminder.dueAtMillis < System.currentTimeMillis()
    val statusColor = when {
        reminder.isCompleted -> JarvisGreen
        isOverdue -> JarvisRed
        else -> JarvisAmber
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(JarvisSurfaceVariant.copy(alpha = if (reminder.isCompleted) 0.5f else 0.88f))
            .border(
                1.dp,
                if (isOverdue) JarvisRed.copy(alpha = 0.55f) else JarvisSurfaceBorder,
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onToggle)
            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            .testTag("task_reminder_item_${reminder.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (reminder.isCompleted) Icons.Default.CheckCircle else Icons.Default.NotificationsActive,
            contentDescription = if (reminder.isCompleted) "Reminder Completed" else "Mark Reminder Done",
            tint = if (reminder.isCompleted) JarvisGreen else accentColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = reminder.title,
                color = if (reminder.isCompleted) JarvisTextSecondary else JarvisTextPrimary,
                fontSize = 12.sp,
                fontWeight = if (reminder.isCompleted) FontWeight.Normal else FontWeight.SemiBold,
                textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None
            )
            if (reminder.notes.isNotBlank()) {
                Text(
                    text = reminder.notes,
                    color = JarvisTextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(10.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "${formatReminderTimeCompact(reminder.dueAtMillis)} • ${reminder.priority.uppercase()}",
                    color = statusColor,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("delete_task_reminder_${reminder.id}")
        ) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Delete Reminder",
                tint = JarvisTextSecondary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

private fun priorityColor(priority: String): Color = when (priority.lowercase()) {
    "high" -> JarvisRed
    "low" -> JarvisGreen
    else -> JarvisAmber
}

private fun tomorrowMorningMillis(): Long {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, 1)
    cal.set(Calendar.HOUR_OF_DAY, 9)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun formatReminderTimeCompact(dueAtMillis: Long): String {
    if (dueAtMillis <= 0L) return "Anytime"
    val diffMin = (dueAtMillis - System.currentTimeMillis()) / 60_000L
    val timeFmt = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(dueAtMillis))
    val relative = when {
        diffMin < -60L -> "Overdue"
        diffMin < 0L -> "Overdue (${-diffMin}m)"
        diffMin < 60L -> "In ${diffMin.coerceAtLeast(1)}m"
        diffMin < 24 * 60L -> "In ${diffMin / 60L}h"
        else -> "In ${diffMin / (24 * 60L)}d"
    }
    return "$relative ($timeFmt)"
}
