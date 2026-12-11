package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette
import com.example.voice.SpeechRecognitionState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val WAVEFORM_SAMPLE_COUNT = 32

/**
 * Real-time neon audio visualization waveform for the futuristic JARVIS HUD.
 * Reacts dynamically to live RMS voice input levels emitted by SpeechToTextService
 * while speech recognition is active, combining mirrored spectrum bars and a
 * dual oscilloscope wave trace.
 */
@Composable
fun HudAudioWaveform(
    rmsLevel: Float,
    isListening: Boolean,
    isSpeaking: Boolean = false,
    isProcessing: Boolean = false,
    recognitionState: SpeechRecognitionState = SpeechRecognitionState.Idle,
    modifier: Modifier = Modifier
) {
    val sttActive = isListening || recognitionState is SpeechRecognitionState.Listening
    val clampedRms = rmsLevel.coerceIn(0f, 1f)

    val effectiveLevel = when {
        sttActive -> clampedRms.coerceAtLeast(0.08f)
        isProcessing -> 0.42f
        isSpeaking -> 0.56f
        else -> 0.05f
    }

    val smoothedGain by animateFloatAsState(
        targetValue = effectiveLevel,
        animationSpec = tween(durationMillis = 85, easing = FastOutSlowInEasing),
        label = "WaveformSmoothedGain"
    )

    // Rolling amplitude buffer updated in real time as SpeechRecognizer reports RMS changes
    val amplitudeHistory = remember {
        mutableStateListOf<Float>().apply {
            repeat(WAVEFORM_SAMPLE_COUNT) { add(0.05f) }
        }
    }

    LaunchedEffect(clampedRms, sttActive, isSpeaking, isProcessing) {
        if (amplitudeHistory.size >= WAVEFORM_SAMPLE_COUNT) {
            amplitudeHistory.removeAt(0)
        }
        amplitudeHistory.add(effectiveLevel)
    }

    val phaseTransition = rememberInfiniteTransition(label = "HudWaveformPhase")
    val wavePhase by phaseTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (sttActive) 900 else 2200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "WaveformOscillatorPhase"
    )

    val palette = LocalHudPalette.current
    val pulse = rememberHudPulseState(
        isActive = sttActive || isProcessing || isSpeaking,
        label = "AudioWaveformPulse"
    )
    val accentColor = when {
        sttActive -> palette.accentLight
        isProcessing -> JarvisAmber
        isSpeaking -> JarvisGreen
        else -> palette.accentColor
    }

    val stateLabel = when {
        sttActive -> "STT STREAM ACTIVE"
        isProcessing -> "NEURAL PARSING"
        isSpeaking -> "VOCAL SYNTHESIS"
        else -> "AUDIO STANDBY"
    }

    val gainPercent = (smoothedGain * 100f).toInt().coerceIn(0, 100)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = accentColor,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 12.dp,
                breathingScale = 1f
            )
            .semantics {
                contentDescription = "$stateLabel, voice input level $gainPercent percent"
            }
            .testTag("hud_audio_waveform"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = palette.surfaceTint.copy(alpha = 0.58f)
        ),
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (sttActive) 0.85f else pulse.borderAlpha))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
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
                            .background(accentColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stateLabel,
                        color = accentColor,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }

                Text(
                    text = if (sttActive) "INPUT GAIN: $gainPercent%" else "GAIN: $gainPercent%",
                    color = if (sttActive) palette.accentLight else JarvisTextSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .testTag("hud_audio_waveform_canvas")
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                val centerY = h / 2f

                // Center horizontal neon baseline
                drawLine(
                    color = accentColor.copy(alpha = 0.25f),
                    start = Offset(0f, centerY),
                    end = Offset(w, centerY),
                    strokeWidth = 1.dp.toPx()
                )

                // 1. Mirrored real-time spectrum bars modulated by rolling RMS history & phase
                val barCount = WAVEFORM_SAMPLE_COUNT
                val slotWidth = w / barCount
                val barWidth = (slotWidth * 0.54f).coerceAtLeast(2.dp.toPx())
                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

                for (i in 0 until barCount) {
                    val normPos = i.toFloat() / (barCount - 1).coerceAtLeast(1)
                    // Bell-curve spatial envelope so center bars flare highest
                    val spatialEnvelope = sin(normPos * PI).toFloat().coerceIn(0.22f, 1f)
                    val harmonic = if (sttActive || isSpeaking || isProcessing) {
                        0.55f + 0.45f * abs(sin(wavePhase + i * 0.45f))
                    } else {
                        0.35f + 0.15f * abs(sin(wavePhase + i * 0.3f))
                    }

                    val sample = amplitudeHistory.getOrElse(i) { effectiveLevel }
                    // Blend instantaneous RMS and rolling buffer so every voice spike pops immediately
                    val energy = ((smoothedGain * 0.65f) + (sample * 0.35f)) * spatialEnvelope * harmonic
                    val barHeight = (h * energy.coerceIn(0.08f, 0.96f)).coerceAtLeast(3.dp.toPx())

                    val xLeft = i * slotWidth + (slotWidth - barWidth) / 2f
                    val yTop = centerY - barHeight / 2f

                    // Outer soft neon glow when Speech-to-Text is actively capturing
                    if (sttActive && energy > 0.25f) {
                        drawRoundRect(
                            color = accentColor.copy(alpha = 0.22f),
                            topLeft = Offset(xLeft - 1.5.dp.toPx(), yTop - 1.5.dp.toPx()),
                            size = Size(barWidth + 3.dp.toPx(), barHeight + 3.dp.toPx()),
                            cornerRadius = corner
                        )
                    }

                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.95f),
                                palette.secondaryColor.copy(alpha = 0.7f),
                                accentColor.copy(alpha = 0.95f)
                            ),
                            startY = yTop,
                            endY = yTop + barHeight
                        ),
                        topLeft = Offset(xLeft, yTop),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner
                    )
                }

                // 2. Continuous neon oscilloscope trace synced to live voice amplitude
                val tracePath = Path()
                val traceAmplitude = (h * 0.40f) * smoothedGain.coerceIn(0.04f, 1f)
                val traceSegments = 48
                for (s in 0..traceSegments) {
                    val t = s.toFloat() / traceSegments
                    val x = w * t
                    val envelope = sin(t * PI).toFloat()
                    val yOffset = sin((t * 4f * PI).toFloat() + wavePhase) * traceAmplitude * envelope
                    val y = centerY + yOffset
                    if (s == 0) tracePath.moveTo(x, y) else tracePath.lineTo(x, y)
                }

                drawPath(
                    path = tracePath,
                    color = Color.White.copy(alpha = if (sttActive) 0.78f else 0.28f),
                    style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
    }
}

/**
 * Displays live Android SpeechRecognizer transcription (Hindi, Bengali, English),
 * confidence, error recovery, and Gemini 3.8 Flash routing status in the HUD.
 */
@Composable
fun VoiceGeminiCommandStatusCard(
    selectedLanguage: String,
    isListening: Boolean,
    speechTranscript: String,
    recognitionState: SpeechRecognitionState,
    routeState: com.example.ui.VoiceGeminiRouteState,
    onRetryMic: () -> Unit,
    modifier: Modifier = Modifier,
    onStopListening: (() -> Unit)? = null,
    onLaunchSystemVoiceDialog: (() -> Unit)? = null
) {
    val hasError = recognitionState is SpeechRecognitionState.Error ||
        routeState is com.example.ui.VoiceGeminiRouteState.Error
    val isActive = isListening ||
        speechTranscript.isNotBlank() ||
        recognitionState is SpeechRecognitionState.Processing ||
        routeState is com.example.ui.VoiceGeminiRouteState.RoutingToGemini ||
        routeState is com.example.ui.VoiceGeminiRouteState.StreamingResponse ||
        hasError

    if (!isActive) return

    val palette = LocalHudPalette.current
    val activeLang = com.example.voice.SupportedVoiceLanguage.fromCode(selectedLanguage)
    val accent = when {
        hasError -> com.example.ui.theme.JarvisRed
        routeState is com.example.ui.VoiceGeminiRouteState.RoutingToGemini ||
            routeState is com.example.ui.VoiceGeminiRouteState.StreamingResponse -> JarvisAmber
        else -> palette.accentColor
    }

    val stageLabel = when {
        hasError -> "VOICE RECOGNITION ERROR"
        routeState is com.example.ui.VoiceGeminiRouteState.RoutingToGemini ->
            "ROUTING TO GEMINI (${routeState.language.primaryLocaleTag})"
        routeState is com.example.ui.VoiceGeminiRouteState.StreamingResponse ->
            "GEMINI STREAMING (${routeState.language.primaryLocaleTag})"
        isListening -> when (activeLang.code) {
            "hi" -> "लाइव वॉयस ट्रांसक्रिप्शन (${activeLang.primaryLocaleTag})"
            "bn" -> "লাইভ ভয়েস প্রতিলিপি (${activeLang.primaryLocaleTag})"
            else -> "LIVE VOICE TRANSCRIPTION (${activeLang.primaryLocaleTag})"
        }
        recognitionState is SpeechRecognitionState.Processing -> "PROCESSING SPEECH..."
        else -> "GEMINI VOICE PIPELINE (${activeLang.primaryLocaleTag})"
    }

    val bodyText = when {
        recognitionState is SpeechRecognitionState.Error -> recognitionState.message
        routeState is com.example.ui.VoiceGeminiRouteState.Error -> routeState.message
        speechTranscript.isNotBlank() -> "\"$speechTranscript\""
        routeState is com.example.ui.VoiceGeminiRouteState.RoutingToGemini -> "\"${routeState.transcript}\""
        routeState is com.example.ui.VoiceGeminiRouteState.StreamingResponse -> "\"${routeState.transcript}\""
        else -> when (activeLang.code) {
            "hi" -> "अब हिंदी में बोलें..."
            "bn" -> "এখন বাংলায় বলুন..."
            else -> "Speak command now..."
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("voice_gemini_status_card"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceVariantTint),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.85f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stageLabel,
                    color = accent,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("voice_gemini_stage_label")
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = bodyText,
                    color = com.example.ui.theme.JarvisTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("voice_gemini_body_text")
                )
            }

            if (isListening && onStopListening != null) {
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onStopListening,
                    border = BorderStroke(1.dp, com.example.ui.theme.JarvisRed),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("voice_stop_listening_button")
                ) {
                    Text(
                        text = "STOP",
                        color = com.example.ui.theme.JarvisRed,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (hasError) {
                Spacer(modifier = Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (onLaunchSystemVoiceDialog != null) {
                        OutlinedButton(
                            onClick = onLaunchSystemVoiceDialog,
                            border = BorderStroke(1.dp, JarvisAmber),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("voice_system_dialog_button")
                        ) {
                            Text(
                                text = "VOICE UI",
                                color = JarvisAmber,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onRetryMic,
                        border = BorderStroke(1.dp, palette.accentColor),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("voice_retry_mic_button")
                    ) {
                        Text(
                            text = "RETRY",
                            color = palette.accentLight,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

