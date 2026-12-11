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
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette

/**
 * One-tap Tactical Quick Actions HUD Grid complementing voice interaction.
 * Exposes high-frequency commands including Toggle Flashlight, Open Maps, Set Timer,
 * Wi-Fi Panel, Set Alarm, Calendar, Battery Saver, and Daily Briefing Readout.
 */
@Composable
fun HudQuickActionsGrid(
    isFlashlightOn: Boolean,
    isBatterySaverActive: Boolean,
    lastActionFeedback: String? = null,
    onToggleFlashlight: () -> Unit,
    onOpenMaps: () -> Unit,
    onSetTimer: (minutes: Int) -> Unit,
    onWifiClick: () -> Unit,
    onAlarmClick: () -> Unit,
    onCalendarClick: () -> Unit,
    onBatterySaverClick: () -> Unit,
    onSpeakBriefing: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    var selectedTimerMinutes by remember { mutableIntStateOf(5) }
    val timerPresets = listOf(5, 10, 15, 30)

    if (compact) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .testTag("hud_overlay_quick_actions_row")
        ) {
            Text(
                text = "QUICK COMMAND DECK",
                color = palette.accentLight.copy(alpha = 0.85f),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overlay_quick_action_flashlight"),
                    title = if (isFlashlightOn) "Torch ON" else "Flashlight",
                    badgeText = if (isFlashlightOn) "ON" else "OFF",
                    icon = if (isFlashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                    accentColor = if (isFlashlightOn) JarvisAmber else palette.accentColor,
                    isActive = isFlashlightOn,
                    compact = true,
                    onClick = onToggleFlashlight
                )
                QuickActionTile(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overlay_quick_action_maps"),
                    title = "Maps",
                    badgeText = "NAV",
                    icon = Icons.Default.Map,
                    accentColor = JarvisGreen,
                    compact = true,
                    onClick = onOpenMaps
                )
                QuickActionTile(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overlay_quick_action_timer"),
                    title = "Timer ${selectedTimerMinutes}m",
                    badgeText = "${selectedTimerMinutes}M",
                    icon = Icons.Default.Timer,
                    accentColor = palette.accentLight,
                    compact = true,
                    onClick = { onSetTimer(selectedTimerMinutes) }
                )
                QuickActionTile(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overlay_quick_action_wifi"),
                    title = "Wi-Fi",
                    badgeText = "NET",
                    icon = Icons.Default.Wifi,
                    accentColor = palette.accentColor,
                    compact = true,
                    onClick = onWifiClick
                )
            }
        }
        return
    }

    val pulse = rememberHudPulseState(
        isActive = isFlashlightOn || isBatterySaverActive,
        label = "QuickActionsPulse"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = palette.accentColor,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 16.dp,
                breathingScale = 1f
            )
            .testTag("hud_quick_actions_grid"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceTint),
        border = BorderStroke(1.2.dp, palette.accentColor.copy(alpha = pulse.borderAlpha))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            palette.accentColor.copy(alpha = 0.09f),
                            Color.Transparent,
                            palette.secondaryColor.copy(alpha = 0.07f)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            // Header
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
                            .size(8.dp)
                            .hudDotPulse(pulse)
                            .clip(CircleShape)
                            .background(palette.accentColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = palette.accentLight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "QUICK ACTIONS",
                            color = palette.accentLight,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp
                        )
                        Text(
                            text = "ONE-TAP TACTICAL COMMAND DECK",
                            color = JarvisTextSecondary,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.accentColor.copy(alpha = 0.14f))
                        .border(1.dp, palette.accentColor.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("quick_actions_feedback_badge")
                ) {
                    Text(
                        text = lastActionFeedback?.take(22) ?: "READY",
                        color = palette.accentLight,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Row 1: High-Frequency Instant Commands (Flashlight, Maps, Timer, Wi-Fi)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_flashlight"),
                    title = if (isFlashlightOn) "Torch ON" else "Flashlight",
                    badgeText = if (isFlashlightOn) "ON" else "OFF",
                    icon = if (isFlashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                    accentColor = if (isFlashlightOn) JarvisAmber else palette.accentColor,
                    isActive = isFlashlightOn,
                    onClick = onToggleFlashlight
                )
                QuickActionTile(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_maps"),
                    title = "Open Maps",
                    badgeText = "NAV",
                    icon = Icons.Default.Map,
                    accentColor = JarvisGreen,
                    onClick = onOpenMaps
                )
                QuickActionTile(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_timer"),
                    title = "Set Timer",
                    badgeText = "${selectedTimerMinutes}M",
                    icon = Icons.Default.Timer,
                    accentColor = palette.accentLight,
                    onClick = { onSetTimer(selectedTimerMinutes) }
                )
                QuickActionTile(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_wifi"),
                    title = "Wi-Fi",
                    badgeText = "NET",
                    icon = Icons.Default.Wifi,
                    accentColor = palette.accentColor,
                    onClick = onWifiClick
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Row 2: System & Assistant Actions (Set Alarm, Calendar, Battery Saver, Briefing)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_alarm"),
                    title = "Set Alarm",
                    badgeText = "CLK",
                    icon = Icons.Default.Alarm,
                    accentColor = palette.accentColor,
                    onClick = onAlarmClick
                )
                QuickActionTile(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_calendar"),
                    title = "Calendar",
                    badgeText = "DAY",
                    icon = Icons.Default.CalendarMonth,
                    accentColor = palette.secondaryColor,
                    onClick = onCalendarClick
                )
                QuickActionTile(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_battery_saver"),
                    title = if (isBatterySaverActive) "Saver ON" else "Saver",
                    badgeText = if (isBatterySaverActive) "ON" else "ECO",
                    icon = Icons.Default.BatterySaver,
                    accentColor = if (isBatterySaverActive) JarvisAmber else JarvisTextSecondary,
                    isActive = isBatterySaverActive,
                    onClick = onBatterySaverClick
                )
                QuickActionTile(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_briefing"),
                    title = "Briefing",
                    badgeText = "TTS",
                    icon = Icons.Default.RecordVoiceOver,
                    accentColor = palette.accentLight,
                    onClick = onSpeakBriefing
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Timer Duration Selector Strip (Tap to launch timer immediately with chosen duration)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.backgroundTint.copy(alpha = 0.65f))
                    .border(1.dp, palette.borderTint, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TIMER PRESET:",
                    color = JarvisTextSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    timerPresets.forEach { mins ->
                        val isSelected = selectedTimerMinutes == mins
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) palette.accentColor.copy(alpha = 0.24f)
                                    else palette.surfaceVariantTint.copy(alpha = 0.7f)
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) palette.accentColor else palette.borderTint,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    selectedTimerMinutes = mins
                                    onSetTimer(mins)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("quick_timer_chip_$mins")
                        ) {
                            Text(
                                text = "${mins}m",
                                color = if (isSelected) palette.accentLight else JarvisTextPrimary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    badgeText: String,
    icon: ImageVector,
    accentColor: Color,
    isActive: Boolean = false,
    compact: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val containerBrush = if (isActive) {
        Brush.verticalGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.24f),
                palette.surfaceVariantTint.copy(alpha = 0.92f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                palette.surfaceVariantTint.copy(alpha = 0.95f),
                palette.backgroundTint.copy(alpha = 0.78f)
            )
        )
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = if (compact) 60.dp else 72.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(containerBrush)
            .border(
                width = if (isActive) 1.4.dp else 1.dp,
                color = if (isActive) accentColor else palette.borderTint,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = if (compact) 7.dp else 9.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(accentColor.copy(alpha = if (isActive) 0.24f else 0.14f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = accentColor,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(if (compact) 5.dp else 7.dp))
            Text(
                text = title,
                color = JarvisTextPrimary,
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
