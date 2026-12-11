package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.HudThemeStyle
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisRed
import kotlin.math.abs

/**
 * Non-touch-blocking futuristic sci-fi scan-line animation overlay rendered with Compose [Canvas].
 *
 * Visual layers:
 * 1. Fine horizontal CRT raster lines scaled dynamically inside DrawScope.
 * 2. Primary animated vertical neon laser sweep with fading phosphor wake & edge emitter notches.
 * 3. Secondary counter-phase telemetry scan wave.
 * 4. Peripheral optical calibration tick rulers & micro corner brackets.
 *
 * No pointer/clickable modifiers are attached so gestures and taps beneath pass through seamlessly.
 */
@Composable
fun HudScanLineOverlay(
    visible: Boolean = true,
    themeStyle: HudThemeStyle = HudThemeStyle.CYBER_CYAN,
    isActiveMode: Boolean = false,
    isAlertMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(240)),
        exit = fadeOut(animationSpec = tween(200)),
        modifier = modifier
    ) {
        val transition = rememberInfiniteTransition(label = "HudScanLineOverlay")

        val primarySweepDuration = if (isActiveMode) 2600 else 3800
        val primaryProgress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = primarySweepDuration, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "PrimaryLaserSweep"
        )

        val secondaryProgress by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "SecondaryCounterSweep"
        )

        val flickerAlpha by transition.animateFloat(
            initialValue = 0.78f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ScanLineFlicker"
        )

        val targetBeamColor = when {
            isAlertMode -> JarvisRed
            isActiveMode -> themeStyle.accentLight
            else -> themeStyle.accentColor
        }
        val beamColor by animateColorAsState(
            targetValue = targetBeamColor,
            animationSpec = tween(durationMillis = 280),
            label = "ScanBeamColor"
        )
        val secondaryBeamColor = if (isAlertMode) JarvisAmber else themeStyle.secondaryColor

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("hud_scan_line_overlay")
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val rasterStep = 4.dp.toPx().coerceAtLeast(3f)
            val rasterAlpha = (if (isActiveMode) 0.048f else 0.032f) * flickerAlpha

            // 1. Fine horizontal CRT raster lines across viewport
            var rasterY = 0f
            var lineIdx = 0
            while (rasterY < h) {
                if (lineIdx % 2 == 0) {
                    drawLine(
                        color = beamColor.copy(alpha = rasterAlpha),
                        start = Offset(0f, rasterY),
                        end = Offset(w, rasterY),
                        strokeWidth = 1f
                    )
                }
                rasterY += rasterStep
                lineIdx++
            }

            // 2. Primary downward vertical laser scan sweep + soft phosphor wake
            val wakeHeight = (h * 0.14f).coerceIn(48.dp.toPx(), 160.dp.toPx())
            val primaryY = h * primaryProgress
            val wakeTop = primaryY - wakeHeight
            val wakeAlpha = (if (isActiveMode || isAlertMode) 0.24f else 0.16f) * flickerAlpha

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        secondaryBeamColor.copy(alpha = wakeAlpha * 0.35f),
                        beamColor.copy(alpha = wakeAlpha)
                    ),
                    startY = wakeTop,
                    endY = primaryY
                ),
                topLeft = Offset(0f, wakeTop.coerceAtLeast(0f)),
                size = Size(w, (primaryY - wakeTop.coerceAtLeast(0f)).coerceAtLeast(0f))
            )

            // Wide soft bloom along the leading laser edge
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        beamColor.copy(alpha = 0.22f * flickerAlpha),
                        themeStyle.accentLight.copy(alpha = 0.36f * flickerAlpha),
                        beamColor.copy(alpha = 0.22f * flickerAlpha),
                        Color.Transparent
                    )
                ),
                start = Offset(0f, primaryY),
                end = Offset(w, primaryY),
                strokeWidth = 6.dp.toPx()
            )

            // Crisp bright laser core
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        beamColor.copy(alpha = 0.65f * flickerAlpha),
                        Color.White.copy(alpha = 0.78f * flickerAlpha),
                        beamColor.copy(alpha = 0.65f * flickerAlpha),
                        Color.Transparent
                    )
                ),
                start = Offset(0f, primaryY),
                end = Offset(w, primaryY),
                strokeWidth = 1.6.dp.toPx()
            )

            // Left & right laser emitter brackets tracking primaryY
            val notchLen = 10.dp.toPx()
            val edgeInset = 6.dp.toPx()
            drawLine(
                color = beamColor.copy(alpha = 0.85f),
                start = Offset(edgeInset, primaryY),
                end = Offset(edgeInset + notchLen, primaryY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = beamColor.copy(alpha = 0.85f),
                start = Offset(w - edgeInset - notchLen, primaryY),
                end = Offset(w - edgeInset, primaryY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )

            // 3. Secondary counter-phase telemetry wave
            val secondaryY = h * secondaryProgress
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        secondaryBeamColor.copy(alpha = 0.26f * flickerAlpha),
                        secondaryBeamColor.copy(alpha = 0.42f * flickerAlpha),
                        secondaryBeamColor.copy(alpha = 0.26f * flickerAlpha),
                        Color.Transparent
                    )
                ),
                start = Offset(0f, secondaryY),
                end = Offset(w, secondaryY),
                strokeWidth = 1.dp.toPx()
            )

            // 4. Peripheral optical calibration tick rulers along left/right margins
            val rulerStartY = h * 0.18f
            val rulerEndY = h * 0.82f
            val tickCount = 16
            val tickSpacing = (rulerEndY - rulerStartY) / tickCount
            for (i in 0..tickCount) {
                val ty = rulerStartY + i * tickSpacing
                val distToBeam = abs(ty - primaryY)
                val highlightFactor = (1f - (distToBeam / (h * 0.12f)).coerceIn(0f, 1f))
                val isMajor = i % 4 == 0
                val tickLen = (if (isMajor) 8.dp.toPx() else 4.dp.toPx()) + (4.dp.toPx() * highlightFactor)
                val tickAlpha = (if (isMajor) 0.26f else 0.14f) + (0.55f * highlightFactor)

                drawLine(
                    color = beamColor.copy(alpha = tickAlpha.coerceAtMost(0.9f)),
                    start = Offset(edgeInset, ty),
                    end = Offset(edgeInset + tickLen, ty),
                    strokeWidth = if (highlightFactor > 0.4f) 1.5.dp.toPx() else 1f
                )
                drawLine(
                    color = beamColor.copy(alpha = tickAlpha.coerceAtMost(0.9f)),
                    start = Offset(w - edgeInset - tickLen, ty),
                    end = Offset(w - edgeInset, ty),
                    strokeWidth = if (highlightFactor > 0.4f) 1.5.dp.toPx() else 1f
                )
            }

            // 5. Subtle outer HUD corner reticle marks
            val cornerMargin = 10.dp.toPx()
            val cornerSpan = 16.dp.toPx()
            val cornerAlpha = (if (isActiveMode) 0.42f else 0.26f) * flickerAlpha
            val cornerStroke = 1.4.dp.toPx()

            // Top-Left
            drawLine(beamColor.copy(alpha = cornerAlpha), Offset(cornerMargin, cornerMargin), Offset(cornerMargin + cornerSpan, cornerMargin), cornerStroke)
            drawLine(beamColor.copy(alpha = cornerAlpha), Offset(cornerMargin, cornerMargin), Offset(cornerMargin, cornerMargin + cornerSpan), cornerStroke)
            // Top-Right
            drawLine(beamColor.copy(alpha = cornerAlpha), Offset(w - cornerMargin, cornerMargin), Offset(w - cornerMargin - cornerSpan, cornerMargin), cornerStroke)
            drawLine(beamColor.copy(alpha = cornerAlpha), Offset(w - cornerMargin, cornerMargin), Offset(w - cornerMargin, cornerMargin + cornerSpan), cornerStroke)
            // Bottom-Left
            drawLine(beamColor.copy(alpha = cornerAlpha), Offset(cornerMargin, h - cornerMargin), Offset(cornerMargin + cornerSpan, h - cornerMargin), cornerStroke)
            drawLine(beamColor.copy(alpha = cornerAlpha), Offset(cornerMargin, h - cornerMargin), Offset(cornerMargin, h - cornerMargin - cornerSpan), cornerStroke)
            // Bottom-Right
            drawLine(beamColor.copy(alpha = cornerAlpha), Offset(w - cornerMargin, h - cornerMargin), Offset(w - cornerMargin - cornerSpan, h - cornerMargin), cornerStroke)
            drawLine(beamColor.copy(alpha = cornerAlpha), Offset(w - cornerMargin, h - cornerMargin), Offset(w - cornerMargin, h - cornerMargin - cornerSpan), cornerStroke)
        }
    }
}
