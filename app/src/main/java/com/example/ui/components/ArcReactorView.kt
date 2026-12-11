package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.LocalHudPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcReactorView(
    modifier: Modifier = Modifier,
    reactorSize: Dp = 240.dp,
    rmsLevel: Float = 0f,
    isListening: Boolean = false,
    isSpeaking: Boolean = false,
    isThinking: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "ArcReactorPulse")

    // Slow rotation for outer ring (accelerates during thinking)
    val outerDuration = if (isThinking) 3500 else 18000
    val outerRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = outerDuration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outerRotation"
    )

    // Reverse fast rotation for inner ring (accelerates during thinking)
    val innerDuration = if (isThinking) 1800 else 9000
    val innerRotation by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = innerDuration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "innerRotation"
    )

    // Breathing pulse
    val pulseDuration = if (isThinking) 650 else 2000
    val breathingPulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = if (isThinking) 1.15f else 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = pulseDuration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathingPulse"
    )

    val activeScale = when {
        isListening -> 1f + (rmsLevel * 0.35f)
        isThinking -> breathingPulse * 1.05f
        isSpeaking -> breathingPulse * 1.1f
        else -> breathingPulse
    }

    val palette = LocalHudPalette.current

    val glowColor = when {
        isThinking -> JarvisAmber
        isListening -> palette.accentLight
        isSpeaking -> Color(0xFF00FFB2)
        else -> palette.accentColor
    }

    Box(
        modifier = modifier.size(reactorSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = (size.minDimension / 2f) * 0.82f * activeScale

            // 1. Outermost Ambient Radial Glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = 0.38f),
                        palette.secondaryColor.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 1.35f
                ),
                radius = baseRadius * 1.35f,
                center = center
            )

            // 2. Rotating Outer Segmented Ring
            rotate(outerRotation, pivot = center) {
                drawCircle(
                    color = palette.accentColor.copy(alpha = 0.45f),
                    radius = baseRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                // Outer tick segments (12 segments)
                for (i in 0 until 12) {
                    val angle = (i * 30f) * (PI.toFloat() / 180f)
                    val r1 = baseRadius - 8.dp.toPx()
                    val r2 = baseRadius + 4.dp.toPx()
                    val start = Offset(center.x + r1 * cos(angle), center.y + r1 * sin(angle))
                    val end = Offset(center.x + r2 * cos(angle), center.y + r2 * sin(angle))
                    drawLine(
                        color = palette.accentColor,
                        start = start,
                        end = end,
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // 3. Rotating Middle Gear / Data Track
            rotate(innerRotation, pivot = center) {
                val midRadius = baseRadius * 0.76f
                drawCircle(
                    color = palette.secondaryColor.copy(alpha = 0.6f),
                    radius = midRadius,
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )

                // 24 small points along middle track
                val points = mutableListOf<Offset>()
                for (i in 0 until 24) {
                    val angle = (i * 15f) * (PI.toFloat() / 180f)
                    points.add(
                        Offset(center.x + midRadius * cos(angle), center.y + midRadius * sin(angle))
                    )
                }
                drawPoints(
                    points = points,
                    pointMode = PointMode.Points,
                    color = glowColor,
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 4. Inner Ring with Glow
            val innerRadius = baseRadius * 0.52f
            drawCircle(
                color = palette.accentLight,
                radius = innerRadius,
                center = center,
                style = Stroke(width = 4.dp.toPx())
            )

            // 5. Central Glowing Core (Palladium / Arc Reactor Core)
            val coreRadius = baseRadius * 0.38f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        palette.accentLight,
                        palette.accentColor,
                        palette.secondaryColor,
                        palette.surfaceTint
                    ),
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )

            // 6. Central Triangular / Hexagonal Tri-Arc Emblems
            for (i in 0 until 3) {
                val angle = (i * 120f + outerRotation) * (PI.toFloat() / 180f)
                val rA = coreRadius * 0.25f
                val rB = coreRadius * 0.85f
                val p1 = Offset(center.x + rA * cos(angle), center.y + rA * sin(angle))
                val p2 = Offset(center.x + rB * cos(angle), center.y + rB * sin(angle))
                drawLine(
                    color = Color.White.copy(alpha = 0.85f),
                    start = p1,
                    end = p2,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
