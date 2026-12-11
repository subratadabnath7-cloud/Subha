package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.launch

/**
 * HUD Panel modes cycled via quick horizontal left/right swipe gestures
 * so the user can jump between focused modules without aiming for small buttons.
 */
enum class HudPanelMode(val shortLabel: String, val displayName: String) {
    OVERVIEW("ALL", "Full HUD Overview"),
    BRIEFING_CONTEXT("BRIEF", "Briefing & Context"),
    MEDIA_FOCUS("DECK", "Quick & Media Deck"),
    TASKS_COMMS("TASKS", "Tasks & Comms"),
    SMART_HOME("HOME", "Smart Home Controls"),
    VOICE_HISTORY("VOICE HISTORY", "Voice Interaction History"),
    MARKETS("MARKETS", "Markets & Telemetry");

    fun next(): HudPanelMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    fun previous(): HudPanelMode {
        val all = entries
        return all[(ordinal - 1 + all.size) % all.size]
    }
}

enum class HudSwipeDirection {
    LEFT, RIGHT, UP, DOWN
}

/**
 * Pure directional classifier for touch drags so both UI pointer gestures and unit tests
 * share exact, predictable thresholds.
 */
fun classifySwipeGesture(
    totalDragX: Float,
    totalDragY: Float,
    thresholdPx: Float = 64f,
    verticalThresholdPx: Float = thresholdPx
): HudSwipeDirection? {
    val absX = abs(totalDragX)
    val absY = abs(totalDragY)
    val isHorizontal = absX >= absY
    if (isHorizontal && absX < thresholdPx) return null
    if (!isHorizontal && absY < verticalThresholdPx) return null
    return if (isHorizontal) {
        if (totalDragX < 0f) HudSwipeDirection.LEFT else HudSwipeDirection.RIGHT
    } else {
        if (totalDragY < 0f) HudSwipeDirection.UP else HudSwipeDirection.DOWN
    }
}

/**
 * Wraps any HUD alert banner so the user can eyes-free swipe left or right to dismiss it,
 * while passing vertical drags cleanly through to parent scrolling containers.
 */
@Composable
fun SwipeToDismissHudBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = LocalHudPalette.current
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val minThresholdPx = with(density) { 104.dp.toPx() }
    val dismissThresholdPx = if (containerWidthPx > 0f) {
        maxOf(minThresholdPx, containerWidthPx * 0.30f)
    } else {
        minThresholdPx
    }

    val swipeProgress = (abs(offsetX.value) / dismissThresholdPx).coerceIn(0f, 1f)
    val contentAlpha = (1f - swipeProgress * 0.65f).coerceIn(0.25f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { size -> containerWidthPx = size.width.toFloat() }
            .pointerInput(enabled, dismissThresholdPx) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val currentOffset = offsetX.value
                        if (abs(currentOffset) >= dismissThresholdPx) {
                            scope.launch {
                                val exitTarget = sign(currentOffset).let {
                                    if (it == 0f) 1f else it
                                } * maxOf(containerWidthPx, 900f)
                                offsetX.animateTo(
                                    targetValue = exitTarget,
                                    animationSpec = tween(durationMillis = 150)
                                )
                                onDismiss()
                            }
                        } else {
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            offsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            offsetX.snapTo(offsetX.value + dragAmount)
                        }
                    }
                )
            }
    ) {
        if (abs(offsetX.value) > 12f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.accentColor.copy(alpha = 0.14f * swipeProgress))
                    .border(1.dp, palette.accentColor.copy(alpha = 0.45f * swipeProgress), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp),
                contentAlignment = if (offsetX.value >= 0f) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Text(
                    text = "SWIPE DISMISS",
                    color = palette.accentLight.copy(alpha = (0.4f + swipeProgress * 0.6f).coerceIn(0f, 1f)),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .alpha(contentAlpha)
        ) {
            content()
        }
    }
}

/**
 * Eyes-free HUD Touch-Gesture Controller Bar & Tactile Trackpad:
 * - Swipe Left / Right: Cycle next / previous HUD panel
 * - Swipe Down: Dismiss topmost active notification (or collapse visor)
 * - Swipe Up: Expand futuristic HUD visor overlay
 * Includes accessible tap fallbacks for single-handed or assistive use.
 */
@Composable
fun HudGestureControllerBar(
    activePanel: HudPanelMode,
    activeNotificationCount: Int,
    lastGestureFeedback: String?,
    onSelectPanel: (HudPanelMode) -> Unit,
    onSwipeGesture: (HudSwipeDirection) -> Unit,
    onDismissTopNotification: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val palette = LocalHudPalette.current
    val pulse = rememberHudPulseState(
        isActive = lastGestureFeedback != null,
        isUrgent = activeNotificationCount > 0,
        label = "HudGestureDeckPulse"
    )
    val density = LocalDensity.current
    val horizontalThresholdPx = with(density) { 36.dp.toPx() }
    val verticalThresholdPx = with(density) { 20.dp.toPx() }
    var cumulativeDragX by remember { mutableFloatStateOf(0f) }
    var cumulativeDragY by remember { mutableFloatStateOf(0f) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = palette.accentColor,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 14.dp,
                breathingScale = 1f
            )
            .testTag("hud_gesture_controller_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceTint.copy(alpha = if (compact) 0.72f else 0.96f)),
        border = BorderStroke(1.dp, palette.accentColor.copy(alpha = pulse.borderAlpha))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 10.dp)) {
            // Header row: Mode, Active Panel Name & Notification Count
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
                        imageVector = Icons.Default.Swipe,
                        contentDescription = "HUD Touch Gesture Deck",
                        tint = palette.accentLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "GESTURE DECK • ${activePanel.displayName.uppercase()}",
                            color = palette.accentLight,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("hud_active_panel_label")
                        )
                        AnimatedVisibility(
                            visible = !lastGestureFeedback.isNullOrBlank(),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Text(
                                text = lastGestureFeedback.orEmpty(),
                                color = JarvisGreen,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("hud_gesture_feedback_label")
                            )
                        }
                    }
                }

                if (activeNotificationCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(JarvisAmber.copy(alpha = 0.18f))
                            .border(1.dp, JarvisAmber.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .clickable { onDismissTopNotification() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("hud_dismiss_top_notification_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsOff,
                            contentDescription = "Dismiss top alert",
                            tint = JarvisAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "CLR ($activeNotificationCount)",
                            color = JarvisAmber,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Dedicated Wide Eyes-Free Touch Trackpad Surface (Captures L/R/U/D swipes cleanly)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = if (compact) 72.dp else 84.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceVariantTint.copy(alpha = 0.85f))
                    .border(
                        width = 1.dp,
                        color = palette.accentColor.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .pointerInput(horizontalThresholdPx, verticalThresholdPx) {
                        detectDragGestures(
                            onDragStart = {
                                cumulativeDragX = 0f
                                cumulativeDragY = 0f
                            },
                            onDragEnd = {
                                classifySwipeGesture(
                                    totalDragX = cumulativeDragX,
                                    totalDragY = cumulativeDragY,
                                    thresholdPx = horizontalThresholdPx,
                                    verticalThresholdPx = verticalThresholdPx
                                )?.let { direction ->
                                    onSwipeGesture(direction)
                                }
                                cumulativeDragX = 0f
                                cumulativeDragY = 0f
                            },
                            onDragCancel = {
                                cumulativeDragX = 0f
                                cumulativeDragY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                cumulativeDragX += dragAmount.x
                                cumulativeDragY += dragAmount.y
                            }
                        )
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("hud_gesture_trackpad"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { onSwipeGesture(HudSwipeDirection.RIGHT) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("hud_gesture_prev_panel_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous HUD Panel",
                        tint = palette.accentLight
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = null,
                            tint = palette.accentLight.copy(alpha = 0.7f),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "SWIPE ⇄ CYCLE PANEL  •  ↓ DISMISS  •  ↑ VISOR",
                            color = JarvisTextPrimary,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = if (activeNotificationCount > 0) JarvisAmber else palette.accentLight.copy(alpha = 0.7f),
                            modifier = Modifier.size(12.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(5.dp))

                    // Panel Indicator Dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HudPanelMode.entries.forEach { panel ->
                            val isSelected = panel == activePanel
                            Box(
                                modifier = Modifier
                                    .width(if (isSelected) 18.dp else 6.dp)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) palette.accentLight
                                        else JarvisTextSecondary.copy(alpha = 0.45f)
                                    )
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { onSwipeGesture(HudSwipeDirection.LEFT) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("hud_gesture_next_panel_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next HUD Panel",
                        tint = palette.accentLight
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quick Panel Filter Chips (Accessible Fallback alongside Eyes-Free Swiping)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudPanelMode.entries.forEach { panel ->
                    val selected = panel == activePanel
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) palette.accentColor.copy(alpha = 0.24f)
                                else palette.surfaceVariantTint
                            )
                            .border(
                                1.dp,
                                if (selected) palette.accentColor else palette.borderTint,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectPanel(panel) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("hud_panel_chip_${panel.name.lowercase()}")
                    ) {
                        Text(
                            text = panel.shortLabel,
                            color = if (selected) palette.accentLight else JarvisTextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        }
    }
}
