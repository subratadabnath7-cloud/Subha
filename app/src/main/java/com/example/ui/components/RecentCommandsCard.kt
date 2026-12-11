package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VoiceCommandHistoryEntity
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanLight
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisSurfaceBorder
import com.example.ui.theme.JarvisSurfaceVariant
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary

/**
 * Displays the user's recent voice command history stored in Room,
 * allowing instant one-tap replay, pinning, or deletion directly from the HUD.
 */
@Composable
fun RecentCommandsCard(
    commands: List<VoiceCommandHistoryEntity>,
    onRepeatCommand: (VoiceCommandHistoryEntity) -> Unit,
    onTogglePin: (VoiceCommandHistoryEntity) -> Unit = {},
    onDeleteEntry: (Long) -> Unit = {},
    onClearAll: () -> Unit = {},
    accentColor: Color = JarvisCyan,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val displayedCommands = if (compact) commands.take(4) else commands.take(12)
    val pulse = rememberHudPulseState(isActive = commands.isNotEmpty(), label = "RecentCommandsPulse")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = accentColor,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 14.dp,
                breathingScale = 1f
            )
            .testTag("recent_voice_commands_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (compact) JarvisSurface.copy(alpha = 0.56f) else JarvisSurface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = accentColor.copy(alpha = if (compact) pulse.borderAlpha else (pulse.borderAlpha * 0.85f))
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = "Recent Voice Commands",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "RECENT VOICE COMMANDS",
                        color = JarvisCyanLight,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    if (commands.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(accentColor.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "${commands.size}",
                                color = accentColor,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (commands.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAll,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_voice_history_button")
                    ) {
                        Text(
                            text = "CLEAR",
                            color = JarvisTextSecondary,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (displayedCommands.isEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "No recent voice commands recorded yet. Speak or send a command to log history.",
                    color = JarvisTextSecondary,
                    fontSize = 11.sp
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    displayedCommands.forEach { entry ->
                        VoiceCommandHistoryRow(
                            entry = entry,
                            accentColor = accentColor,
                            compact = compact,
                            onRepeat = { onRepeatCommand(entry) },
                            onTogglePin = { onTogglePin(entry) },
                            onDelete = { onDeleteEntry(entry.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceCommandHistoryRow(
    entry: VoiceCommandHistoryEntity,
    accentColor: Color,
    compact: Boolean,
    onRepeat: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val (categoryLabel, categoryColor) = when (entry.actionCategory) {
        "device_control" -> "DEVICE" to JarvisCyanLight
        "stock_analysis" -> "MARKET" to JarvisGreen
        "pomodoro" -> "FOCUS" to JarvisAmber
        "goal" -> "GOAL" to JarvisGreen
        "memory" -> "MEMORY" to JarvisAmber
        "web_search" -> "WEB" to JarvisCyan
        else -> "AI" to accentColor
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (compact) JarvisSurfaceVariant.copy(alpha = 0.65f) else JarvisSurfaceVariant)
            .border(
                width = 1.dp,
                color = if (entry.isPinned) JarvisAmber.copy(alpha = 0.5f) else JarvisSurfaceBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onRepeat)
            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            .testTag("voice_history_item_${entry.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(categoryColor.copy(alpha = 0.16f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = categoryLabel,
                        color = categoryColor,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = entry.language.uppercase(),
                    color = JarvisTextSecondary,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                if (entry.executedCount > 1) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "×${entry.executedCount}",
                        color = accentColor,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = formatRelativeHistoryTime(entry.executedAt),
                    color = JarvisTextSecondary,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = entry.commandText,
                color = JarvisTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (entry.responseSummary.isNotBlank() && !compact) {
                Text(
                    text = entry.responseSummary,
                    color = JarvisTextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onTogglePin,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("pin_history_button_${entry.id}")
        ) {
            Icon(
                imageVector = Icons.Default.PushPin,
                contentDescription = if (entry.isPinned) "Unpin Command" else "Pin Command",
                tint = if (entry.isPinned) JarvisAmber else JarvisTextSecondary.copy(alpha = 0.65f),
                modifier = Modifier.size(16.dp)
            )
        }

        IconButton(
            onClick = onRepeat,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("repeat_history_button_${entry.id}")
        ) {
            Icon(
                imageVector = Icons.Default.Replay,
                contentDescription = "Repeat Voice Command",
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
        }

        if (!compact) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_history_button_${entry.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete Command History",
                    tint = JarvisTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private fun formatRelativeHistoryTime(timestampMillis: Long): String {
    val diffSec = ((System.currentTimeMillis() - timestampMillis) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86400L -> "${diffSec / 3600L}h ago"
        else -> "${diffSec / 86400L}d ago"
    }
}
