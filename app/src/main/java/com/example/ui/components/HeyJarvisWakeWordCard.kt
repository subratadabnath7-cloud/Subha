package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SettingsVoice
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette
import com.example.voice.WakeWordState

/**
 * Futuristic HUD control panel for the "Hey Jarvis" hands-free keyword detection system
 * and Android VoiceInteractionService Assistant Role integration.
 */
@Composable
fun HeyJarvisWakeWordCard(
    wakeWordEnabled: Boolean,
    wakeWordState: WakeWordState,
    isSystemAssistantActive: Boolean,
    detectionCount: Int,
    lastDetectedPhrase: String?,
    onToggleWakeWord: (Boolean) -> Unit,
    onRequestAssistantRole: () -> Unit,
    onTriggerWakeWord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val pulse = rememberHudPulseState(
        isActive = wakeWordEnabled || wakeWordState is WakeWordState.WakeWordDetected,
        isUrgent = wakeWordState is WakeWordState.Error,
        label = "WakeWordCardPulse"
    )

    val statusColor = when (wakeWordState) {
        is WakeWordState.WakeWordDetected -> JarvisGreen
        is WakeWordState.StandbyListening -> palette.accentColor
        is WakeWordState.PausedForCommandCapture -> JarvisAmber
        is WakeWordState.Error -> JarvisRed
        WakeWordState.Disabled -> if (isSystemAssistantActive) JarvisGreen else JarvisTextSecondary
    }

    val statusLabel = when (wakeWordState) {
        is WakeWordState.WakeWordDetected -> "TRIGGERED (${wakeWordState.matchedPhrase.uppercase()})"
        is WakeWordState.StandbyListening -> "STANDBY • ${wakeWordState.language.primaryLocaleTag}"
        is WakeWordState.PausedForCommandCapture -> "ACTIVE COMMAND SESSION"
        is WakeWordState.Error -> "ATTENTION NEEDED"
        WakeWordState.Disabled -> if (isSystemAssistantActive) "SYSTEM ASSIST ACTIVE" else "STANDBY OFF"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hey_jarvis_wake_word_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceTint),
        border = BorderStroke(1.dp, statusColor.copy(alpha = pulse.borderAlpha))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "\"HEY JARVIS\" // VOICE INTERACTION API",
                            color = palette.accentLight,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = statusLabel,
                            color = statusColor,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("hey_jarvis_status_label")
                        )
                    }
                }

                Switch(
                    checked = wakeWordEnabled,
                    onCheckedChange = onToggleWakeWord,
                    modifier = Modifier.testTag("hey_jarvis_wake_word_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF040812),
                        checkedTrackColor = palette.accentColor
                    )
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val detailText = when (wakeWordState) {
                is WakeWordState.Error -> wakeWordState.message
                is WakeWordState.WakeWordDetected -> {
                    val cmd = wakeWordState.inlineCommand
                    if (!cmd.isNullOrBlank()) "Detected \"${wakeWordState.matchedPhrase}\" -> \"$cmd\""
                    else "Detected \"${wakeWordState.matchedPhrase}\" — listening for command..."
                }
                else -> buildString {
                    append("Say \"Hey Jarvis\" (EN / हिंदी / বাংলা) for hands-free trigger")
                    if (detectionCount > 0) {
                        append(" • Triggers: $detectionCount")
                    }
                    if (!lastDetectedPhrase.isNullOrBlank()) {
                        append(" • Last: \"$lastDetectedPhrase\"")
                    }
                }
            }

            Text(
                text = detailText,
                color = if (wakeWordState is WakeWordState.Error) JarvisRed else JarvisTextSecondary,
                fontSize = 11.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTriggerWakeWord,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentColor,
                        contentColor = Color(0xFF040812)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("trigger_hey_jarvis_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = "Activate Hey Jarvis Hands-Free",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "HEY JARVIS",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                OutlinedButton(
                    onClick = onRequestAssistantRole,
                    border = BorderStroke(
                        1.dp,
                        if (isSystemAssistantActive) JarvisGreen else palette.borderTint
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("set_default_assistant_button")
                ) {
                    Icon(
                        imageVector = if (isSystemAssistantActive) Icons.Default.GraphicEq else Icons.Default.SettingsVoice,
                        contentDescription = "Set System Voice Assistant",
                        tint = if (isSystemAssistantActive) JarvisGreen else palette.accentLight,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isSystemAssistantActive) "ASSIST READY" else "SYSTEM ASSIST",
                        color = if (isSystemAssistantActive) JarvisGreen else palette.accentLight,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
