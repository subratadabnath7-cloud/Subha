package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared breathing & pulsing animation parameters for futuristic JARVIS HUD surfaces,
 * borders, live telemetry dots, and active voice/AI indicators.
 */
@Immutable
data class HudPulseState(
    val borderAlpha: Float,
    val glowAlpha: Float,
    val breathingScale: Float,
    val dotScale: Float,
    val dotAlpha: Float
)

@Composable
fun rememberHudPulseState(
    isActive: Boolean = false,
    isUrgent: Boolean = false,
    label: String = "HudBreathingPulse"
): HudPulseState {
    val transition = rememberInfiniteTransition(label = label)

    val cycleDuration = when {
        isUrgent -> 850
        isActive -> 1300
        else -> 2800
    }

    val breathProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = cycleDuration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "${label}_progress"
    )

    val borderAlpha = when {
        isUrgent -> 0.55f + (breathProgress * 0.40f)
        isActive -> 0.45f + (breathProgress * 0.42f)
        else -> 0.28f + (breathProgress * 0.34f)
    }

    val glowAlpha = when {
        isUrgent -> 0.14f + (breathProgress * 0.22f)
        isActive -> 0.10f + (breathProgress * 0.16f)
        else -> 0.04f + (breathProgress * 0.10f)
    }

    val breathingScale = when {
        isUrgent -> 1.0f + (breathProgress * 0.016f)
        isActive -> 1.0f + (breathProgress * 0.012f)
        else -> 1.0f + (breathProgress * 0.006f)
    }

    val dotScale = 0.88f + (breathProgress * 0.26f)
    val dotAlpha = 0.55f + (breathProgress * 0.45f)

    return HudPulseState(
        borderAlpha = borderAlpha,
        glowAlpha = glowAlpha,
        breathingScale = breathingScale,
        dotScale = dotScale,
        dotAlpha = dotAlpha
    )
}

/**
 * Applies a subtle non-intrusive breathing scale & ambient neon halo behind a HUD card.
 */
fun Modifier.hudAmbientGlow(
    glowColor: Color,
    glowAlpha: Float,
    cornerRadius: Dp = 14.dp,
    breathingScale: Float = 1f
): Modifier = this
    .graphicsLayer {
        scaleX = breathingScale
        scaleY = breathingScale
    }
    .drawBehind {
        val radiusPx = cornerRadius.toPx()
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = glowAlpha.coerceIn(0f, 1f)),
                    Color.Transparent
                )
            ),
            cornerRadius = CornerRadius(radiusPx, radiusPx)
        )
    }

/**
 * Applies a gentle pulsing scale and opacity for live telemetry indicator dots.
 */
fun Modifier.hudDotPulse(pulse: HudPulseState): Modifier = this.graphicsLayer {
    scaleX = pulse.dotScale
    scaleY = pulse.dotScale
    alpha = pulse.dotAlpha
}
