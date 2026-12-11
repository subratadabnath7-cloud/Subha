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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.service.ProactiveContextSnapshot
import com.example.service.ProactiveSuggestion
import com.example.service.ProactiveSuggestionType
import com.example.service.ProactiveUrgency
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisSurfaceBorder
import com.example.ui.theme.JarvisSurfaceVariant
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Proactive Context Engine HUD Card that displays upcoming calendar events,
 * incoming message analyzer, and context-aware Quick Reply & JARVIS Voice Prompt suggestions.
 */
@Composable
fun ProactiveContextCard(
    snapshot: ProactiveContextSnapshot,
    onRequestCalendarPermission: () -> Unit,
    onRefreshContext: () -> Unit,
    onAnalyzeIncomingMessage: (sender: String, body: String) -> Unit,
    onExecuteSuggestion: (ProactiveSuggestion) -> Unit,
    onDismissSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    var senderInput by remember { mutableStateOf("") }
    var messageBodyInput by remember { mutableStateOf("") }

    val hasHighUrgency = snapshot.suggestions.any { it.urgency == ProactiveUrgency.HIGH }
    val pulse = rememberHudPulseState(
        isActive = snapshot.isAnalyzing || snapshot.suggestions.isNotEmpty(),
        isUrgent = hasHighUrgency,
        label = "ProactiveContextPulse"
    )
    val accent = if (hasHighUrgency) JarvisAmber else palette.accentColor

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = accent,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 14.dp,
                breathingScale = 1f
            )
            .testTag("proactive_context_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceTint),
        border = BorderStroke(1.dp, accent.copy(alpha = pulse.borderAlpha))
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
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .hudDotPulse(pulse)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = palette.accentLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "PROACTIVE CONTEXT ENGINE",
                            color = palette.accentLight,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "${snapshot.upcomingEvents.size} Events • ${snapshot.incomingMessages.size} Messages",
                            color = JarvisTextSecondary,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!snapshot.hasCalendarPermission) {
                        TextButton(
                            onClick = onRequestCalendarPermission,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("grant_calendar_permission_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Link Calendar",
                                tint = JarvisAmber,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "LINK CAL",
                                color = JarvisAmber,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(JarvisGreen.copy(alpha = 0.16f))
                                .border(1.dp, JarvisGreen.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                .testTag("calendar_linked_badge")
                        ) {
                            Text(
                                text = "CAL LINKED",
                                color = JarvisGreen,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefreshContext,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_proactive_context_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Scan Calendar and Context",
                            tint = palette.accentLight,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Upcoming Next Calendar Event Pill (if any)
            snapshot.upcomingEvents.firstOrNull()?.let { nextEvent ->
                Spacer(modifier = Modifier.height(6.dp))
                val timeStr = SimpleDateFormat("h:mm a", Locale.US).format(Date(nextEvent.startMillis))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceVariantTint)
                        .border(1.dp, palette.borderTint, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("next_calendar_event_banner"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = JarvisCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "NEXT: ${nextEvent.title} ($timeStr)",
                        color = JarvisTextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quick Incoming Message Analyzer Composer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = senderInput,
                    onValueChange = { senderInput = it },
                    placeholder = { Text("Sender", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.36f)
                        .testTag("incoming_msg_sender_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accentColor,
                        unfocusedBorderColor = JarvisSurfaceBorder,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary,
                        focusedContainerColor = JarvisSurfaceVariant,
                        unfocusedContainerColor = JarvisSurfaceVariant
                    ),
                    shape = RoundedCornerShape(8.dp)
                )
                OutlinedTextField(
                    value = messageBodyInput,
                    onValueChange = { messageBodyInput = it },
                    placeholder = { Text("Paste or enter incoming message...", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.64f)
                        .testTag("incoming_msg_body_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accentColor,
                        unfocusedBorderColor = JarvisSurfaceBorder,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary,
                        focusedContainerColor = JarvisSurfaceVariant,
                        unfocusedContainerColor = JarvisSurfaceVariant
                    ),
                    shape = RoundedCornerShape(8.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = {
                        if (messageBodyInput.isNotBlank()) {
                            onAnalyzeIncomingMessage(
                                senderInput.trim().ifBlank { "Contact" },
                                messageBodyInput.trim()
                            )
                            senderInput = ""
                            messageBodyInput = ""
                        }
                    },
                    enabled = messageBodyInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentColor,
                        contentColor = Color(0xFF00141A)
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("analyze_incoming_msg_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MarkChatRead,
                        contentDescription = "Analyze Incoming Message",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ANALYZE MESSAGE",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Suggestions Feed or Helpful Empty State
            if (snapshot.suggestions.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceVariantTint.copy(alpha = 0.65f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = palette.accentLight.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = snapshot.statusMessage,
                        color = JarvisTextSecondary,
                        fontSize = 11.sp
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("proactive_suggestions_list")
                ) {
                    snapshot.suggestions.forEach { suggestion ->
                        androidx.compose.runtime.key(suggestion.id) {
                            SwipeToDismissHudBanner(
                                onDismiss = { onDismissSuggestion(suggestion.id) },
                                modifier = Modifier.testTag("swipe_dismiss_proactive_${suggestion.id}")
                            ) {
                                ProactiveSuggestionRow(
                                    suggestion = suggestion,
                                    onExecute = { onExecuteSuggestion(suggestion) },
                                    onDismiss = { onDismissSuggestion(suggestion.id) }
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
private fun ProactiveSuggestionRow(
    suggestion: ProactiveSuggestion,
    onExecute: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalHudPalette.current
    val isReply = suggestion.type == ProactiveSuggestionType.QUICK_REPLY
    val badgeColor = when {
        suggestion.urgency == ProactiveUrgency.HIGH -> JarvisAmber
        isReply -> JarvisGreen
        else -> palette.accentLight
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceVariantTint)
            .border(1.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(10.dp)
            .testTag("proactive_suggestion_${suggestion.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(badgeColor.copy(alpha = 0.18f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isReply) "QUICK REPLY" else "VOICE PROMPT",
                        color = badgeColor,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = suggestion.sourceTag,
                    color = JarvisTextSecondary,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dismiss_suggestion_${suggestion.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss suggestion",
                    tint = JarvisTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Text(
            text = suggestion.title,
            color = JarvisTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = suggestion.rationale,
            color = JarvisTextSecondary,
            fontSize = 10.sp
        )

        val previewText = if (isReply) "\"${suggestion.replyText}\"" else "Prompt: \"${suggestion.voicePrompt}\""
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = previewText,
            color = palette.accentLight,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(badgeColor.copy(alpha = 0.2f))
                    .border(1.dp, badgeColor.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onExecute)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag(
                        if (isReply) "execute_quick_reply_${suggestion.id}"
                        else "execute_voice_prompt_${suggestion.id}"
                    )
            ) {
                Icon(
                    imageVector = if (isReply) Icons.AutoMirrored.Filled.Reply else Icons.Default.Mic,
                    contentDescription = if (isReply) "Send Quick Reply" else "Run Voice Prompt",
                    tint = badgeColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isReply) "SEND REPLY" else "RUN PROMPT",
                    color = badgeColor,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

/**
 * Compact proactive suggestion strip rendered inside FuturisticHudOverlay when active suggestions exist.
 */
@Composable
fun ProactiveContextOverlayStrip(
    suggestions: List<ProactiveSuggestion>,
    onExecuteTopSuggestion: (ProactiveSuggestion) -> Unit,
    modifier: Modifier = Modifier
) {
    val top = suggestions.firstOrNull() ?: return
    val palette = LocalHudPalette.current
    val isReply = top.type == ProactiveSuggestionType.QUICK_REPLY
    val accent = if (top.urgency == ProactiveUrgency.HIGH) JarvisAmber else palette.accentLight

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceTint.copy(alpha = 0.78f))
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("hud_overlay_proactive_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (isReply) Icons.AutoMirrored.Filled.Reply else Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = top.title,
                    color = JarvisTextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isReply) top.replyText else top.voicePrompt,
                    color = JarvisTextSecondary,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))
        TextButton(
            onClick = { onExecuteTopSuggestion(top) },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("hud_overlay_proactive_action_btn")
        ) {
            Text(
                text = if (isReply) "REPLY" else "RUN",
                color = accent,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
