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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FirestoreVoiceInteraction
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanLight
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisSurfaceBorder
import com.example.ui.theme.JarvisSurfaceVariant
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class VoiceHistoryFilter(val label: String) {
    ALL("ALL"),
    PINNED("PINNED"),
    EN("EN"),
    HI("HI"),
    BN("BN")
}

/**
 * Firestore-backed 'Voice Interaction History' HUD Tab showing paired transcripts
 * of past user commands and JARVIS responses with search, language/pin filtering,
 * TTS playback, 1-tap replay, pin toggling, and cloud deletion.
 */
@Composable
fun VoiceInteractionHistoryCard(
    interactions: List<FirestoreVoiceInteraction>,
    isSyncing: Boolean = false,
    errorMessage: String? = null,
    onReplayCommand: (FirestoreVoiceInteraction) -> Unit,
    onSpeakResponse: (FirestoreVoiceInteraction) -> Unit,
    onTogglePin: (FirestoreVoiceInteraction) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismissError: () -> Unit = {},
    expanded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val pulse = rememberHudPulseState(
        isActive = isSyncing || interactions.isNotEmpty(),
        label = "VoiceInteractionHistoryPulse"
    )
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(VoiceHistoryFilter.ALL) }

    val filtered = remember(interactions, searchQuery, activeFilter) {
        interactions
            .filter { item ->
                when (activeFilter) {
                    VoiceHistoryFilter.ALL -> true
                    VoiceHistoryFilter.PINNED -> item.isPinned
                    VoiceHistoryFilter.EN -> item.language.equals("en", ignoreCase = true)
                    VoiceHistoryFilter.HI -> item.language.equals("hi", ignoreCase = true)
                    VoiceHistoryFilter.BN -> item.language.equals("bn", ignoreCase = true)
                }
            }
            .filter { item ->
                val q = searchQuery.trim()
                if (q.isEmpty()) true
                else item.commandTranscript.contains(q, ignoreCase = true) ||
                    item.jarvisResponse.contains(q, ignoreCase = true) ||
                    item.actionCategory.contains(q, ignoreCase = true)
            }
            .sortedWith(compareByDescending<FirestoreVoiceInteraction> { it.isPinned })
    }

    val visibleItems = if (expanded) filtered.take(30) else filtered.take(8)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = palette.accentColor,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 14.dp,
                breathingScale = 1f
            )
            .testTag("voice_interaction_history_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceTint),
        border = BorderStroke(1.dp, palette.accentColor.copy(alpha = pulse.borderAlpha))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = "Voice Interaction History",
                        tint = palette.accentLight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "VOICE INTERACTION HISTORY",
                            color = palette.accentLight,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isSyncing) Icons.Default.CloudSync else Icons.Default.CloudDone,
                                contentDescription = "Cloud Sync Status",
                                tint = if (isSyncing) JarvisAmber else JarvisGreen,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isSyncing) "SYNCING FIRESTORE..." else "FIRESTORE SYNCED • ${interactions.size} LOGS",
                                color = if (isSyncing) JarvisAmber else JarvisGreen,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("voice_history_sync_badge")
                            )
                        }
                    }
                }

                if (interactions.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAll,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_firestore_voice_history_button")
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

            // Error Banner
            AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(JarvisRed.copy(alpha = 0.14f))
                        .border(1.dp, JarvisRed.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("voice_history_error_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = JarvisRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = errorMessage.orEmpty(),
                            color = JarvisTextPrimary,
                            fontSize = 10.sp
                        )
                    }
                    TextButton(
                        onClick = onDismissError,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("DISMISS", color = JarvisRed, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Transcript Search Field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search command transcripts or Jarvis replies...", fontSize = 11.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Transcripts",
                        tint = palette.accentLight,
                        modifier = Modifier.size(18.dp)
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_history_search_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accentColor,
                    unfocusedBorderColor = JarvisSurfaceBorder,
                    focusedTextColor = JarvisTextPrimary,
                    unfocusedTextColor = JarvisTextPrimary,
                    focusedContainerColor = JarvisSurfaceVariant,
                    unfocusedContainerColor = JarvisSurfaceVariant
                ),
                shape = RoundedCornerShape(10.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Filter Pills (ALL / PINNED / EN / HI / BN)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoiceHistoryFilter.entries.forEach { filter ->
                    val selected = filter == activeFilter
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) palette.accentColor.copy(alpha = 0.24f)
                                else JarvisSurfaceVariant
                            )
                            .border(
                                1.dp,
                                if (selected) palette.accentColor else JarvisSurfaceBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { activeFilter = filter }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("voice_history_filter_${filter.name.lowercase()}")
                    ) {
                        Text(
                            text = filter.label,
                            color = if (selected) palette.accentLight else JarvisTextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (visibleItems.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(JarvisSurfaceVariant.copy(alpha = 0.7f))
                        .padding(12.dp)
                        .testTag("voice_history_empty_state"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        tint = palette.accentLight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (interactions.isEmpty()) {
                            "No cloud voice interactions logged yet. Issue any voice or text command to record transcripts here."
                        } else {
                            "No interactions match the current search or filter."
                        },
                        color = JarvisTextSecondary,
                        fontSize = 11.sp
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("firestore_voice_interactions_list")
                ) {
                    visibleItems.forEach { entry ->
                        FirestoreVoiceInteractionRow(
                            interaction = entry,
                            accentColor = palette.accentColor,
                            accentLight = palette.accentLight,
                            onReplay = { onReplayCommand(entry) },
                            onSpeak = { onSpeakResponse(entry) },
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
private fun FirestoreVoiceInteractionRow(
    interaction: FirestoreVoiceInteraction,
    accentColor: Color,
    accentLight: Color,
    onReplay: () -> Unit,
    onSpeak: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val (categoryLabel, categoryColor) = when (interaction.actionCategory) {
        "device_control" -> "DEVICE" to JarvisCyanLight
        "stock_analysis" -> "MARKET" to JarvisGreen
        "pomodoro" -> "FOCUS" to JarvisAmber
        "goal" -> "GOAL" to JarvisGreen
        "reminder" -> "REMINDER" to JarvisAmber
        "contact_call" -> "CALL" to JarvisCyanLight
        "contact_message" -> "MSG" to JarvisCyan
        "memory" -> "MEMORY" to JarvisAmber
        "web_search" -> "WEB" to JarvisCyan
        "error" -> "NOTICE" to JarvisRed
        else -> "AI" to accentColor
    }

    val timestampLabel = remember(interaction.createdAt) {
        interaction.createdAt?.toDate()?.let { date ->
            SimpleDateFormat("MMM d, h:mm a", Locale.US).format(date)
        } ?: "Just synced"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(JarvisSurfaceVariant)
            .border(
                width = 1.dp,
                color = if (interaction.isPinned) JarvisAmber.copy(alpha = 0.65f) else JarvisSurfaceBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(10.dp)
            .testTag("firestore_voice_interaction_${interaction.id}")
    ) {
        // Metadata bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(categoryColor.copy(alpha = 0.18f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = categoryLabel,
                        color = categoryColor,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = interaction.language.uppercase(),
                    color = accentLight,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                if (interaction.isPinned) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PINNED",
                        color = JarvisAmber,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Text(
                text = timestampLabel,
                color = JarvisTextSecondary,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // User Command Transcript
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = "User Command",
                tint = accentLight,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = interaction.commandTranscript,
                color = JarvisTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // JARVIS Response Transcript
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(accentColor.copy(alpha = 0.08f))
                .padding(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "Jarvis Response",
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = interaction.jarvisResponse,
                color = JarvisTextSecondary,
                fontSize = 11.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Action Bar (>= 48dp accessible touch targets)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onTogglePin,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("pin_voice_interaction_${interaction.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = if (interaction.isPinned) "Unpin interaction" else "Pin interaction",
                    tint = if (interaction.isPinned) JarvisAmber else JarvisTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            IconButton(
                onClick = onSpeak,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("speak_voice_interaction_${interaction.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Speak Jarvis response",
                    tint = accentLight,
                    modifier = Modifier.size(17.dp)
                )
            }

            IconButton(
                onClick = onReplay,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("replay_voice_interaction_${interaction.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Replay,
                    contentDescription = "Replay voice command",
                    tint = JarvisGreen,
                    modifier = Modifier.size(17.dp)
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_voice_interaction_${interaction.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete interaction from history",
                    tint = JarvisTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Compact Firestore Voice Interaction strip shown inside FuturisticHudOverlay visor.
 */
@Composable
fun VoiceInteractionOverlayStrip(
    interactions: List<FirestoreVoiceInteraction>,
    onReplayLatest: (FirestoreVoiceInteraction) -> Unit,
    onSpeakLatest: (FirestoreVoiceInteraction) -> Unit,
    modifier: Modifier = Modifier
) {
    val latest = interactions.firstOrNull()
    val palette = LocalHudPalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceTint.copy(alpha = 0.72f))
            .border(1.dp, palette.accentColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("hud_overlay_voice_history_strip")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (latest != null) JarvisGreen else palette.accentColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "CLOUD VOICE LOGS (${interactions.size})",
                    color = palette.accentLight,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            if (latest != null) {
                Text(
                    text = latest.language.uppercase(),
                    color = JarvisTextSecondary,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        if (latest == null) {
            Text(
                text = "No Firestore voice interactions logged yet.",
                color = JarvisTextSecondary,
                fontSize = 10.sp
            )
        } else {
            Text(
                text = "YOU: \"${latest.commandTranscript}\"",
                color = JarvisTextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "JARVIS: ${latest.jarvisResponse}",
                color = JarvisTextSecondary,
                fontSize = 10.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { onSpeakLatest(latest) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("overlay_speak_latest_interaction_btn")
                ) {
                    Text(
                        text = "SPEAK",
                        color = palette.accentLight,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(
                    onClick = { onReplayLatest(latest) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("overlay_replay_latest_interaction_btn")
                ) {
                    Text(
                        text = "REPLAY",
                        color = JarvisGreen,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
