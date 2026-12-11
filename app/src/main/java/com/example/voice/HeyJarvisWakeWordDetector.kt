package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "HeyJarvisWakeWord"

data class WakeWordMatchResult(
    val matched: Boolean,
    val matchedPhrase: String = "",
    val remainingCommand: String = "",
    val detectedLanguage: SupportedVoiceLanguage = SupportedVoiceLanguage.ENGLISH
)

sealed interface WakeWordState {
    object Disabled : WakeWordState
    data class StandbyListening(val language: SupportedVoiceLanguage) : WakeWordState
    object PausedForCommandCapture : WakeWordState
    data class WakeWordDetected(
        val matchedPhrase: String,
        val inlineCommand: String?,
        val detectedAt: Long = System.currentTimeMillis()
    ) : WakeWordState
    data class Error(val message: String) : WakeWordState
}

/**
 * Multilingual keyword matcher for "Hey Jarvis" wake phrases across English, Hindi, and Bengali,
 * supporting both standalone wake-up ("Hey Jarvis") and one-shot commands ("Hey Jarvis turn on Wi-Fi").
 */
object WakeWordMatcher {

    private val wakePatterns = listOf(
        // English & phonetic variants
        Regex("""^\s*(hey|ok|okay|hi|hello|yo)\s+j\.?\s*a\.?\s*r\.?\s*v\.?\s*i\.?\s*s\b[,.:!?\s]*(.*)$""", RegexOption.IGNORE_CASE),
        Regex("""^\s*(hey|ok|okay|hi)\s+(jarvis|jervis|jarvish|jarves)\b[,.:!?\s]*(.*)$""", RegexOption.IGNORE_CASE),
        Regex("""\b(hey|ok|okay)\s+(jarvis|jervis|jarvish)\b[,.:!?\s]*(.*)$""", RegexOption.IGNORE_CASE),
        Regex("""^\s*(jarvis|j\.a\.r\.v\.i\.s)\b[,.:!?\s]*(.*)$""", RegexOption.IGNORE_CASE),
        // Hindi (Devanagari)
        Regex("""^\s*(हे|अरे|ओके|ओह)\s*जार्विस[,.:!?\s।]*(.*)$"""),
        Regex("""^\s*जार्विस[,.:!?\s।]*(.*)$"""),
        // Bengali
        Regex("""^\s*(হে|ওহে|ওকে)\s*জার্ভিস[,.:!?\s।]*(.*)$"""),
        Regex("""^\s*জার্ভিস[,.:!?\s।]*(.*)$""")
    )

    fun match(transcript: String, fallbackLanguageCode: String = "en"): WakeWordMatchResult {
        val cleaned = transcript.trim()
        if (cleaned.isBlank()) {
            return WakeWordMatchResult(matched = false)
        }

        val lang = SupportedVoiceLanguage.detectFromText(cleaned, fallbackLanguageCode)

        for (pattern in wakePatterns) {
            val match = pattern.find(cleaned)
            if (match != null) {
                val remainder = match.groupValues.lastOrNull()?.trim().orEmpty()
                val rawFull = match.value.trim()
                val phrase = if (remainder.isNotEmpty() && rawFull.endsWith(remainder)) {
                    rawFull.removeSuffix(remainder).trim().trimEnd(',', '.', ':', '!', '?', '।')
                } else {
                    rawFull.trimEnd(',', '.', ':', '!', '?', '।')
                }.ifBlank { "Hey Jarvis" }

                return WakeWordMatchResult(
                    matched = true,
                    matchedPhrase = phrase,
                    remainingCommand = remainder,
                    detectedLanguage = lang
                )
            }
        }

        val normalizedLower = cleaned.lowercase(Locale.US)
        if (normalizedLower.contains("hey jarvis") ||
            normalizedLower.contains("ok jarvis") ||
            normalizedLower.contains("okay jarvis")
        ) {
            val after = normalizedLower
                .substringAfter("hey jarvis", "")
                .ifBlank { normalizedLower.substringAfter("ok jarvis", "") }
                .ifBlank { normalizedLower.substringAfter("okay jarvis", "") }
                .trim()
            return WakeWordMatchResult(
                matched = true,
                matchedPhrase = "Hey Jarvis",
                remainingCommand = after,
                detectedLanguage = lang
            )
        }

        return WakeWordMatchResult(matched = false, detectedLanguage = lang)
    }
}

/**
 * Hands-free 'Hey Jarvis' wake-word detection controller pairing continuous keyword monitoring
 * (via Android SpeechRecognizer when enabled and RECORD_AUDIO is granted) with Android's
 * [VoiceInteractionService] / Assist system role.
 */
class HeyJarvisWakeWordDetector(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var hotwordRecognizer: SpeechRecognizer? = null
    private var isEnabled = false
    private var isPaused = false
    private var currentLanguage = SupportedVoiceLanguage.ENGLISH
    private var consecutiveErrors = 0
    private var lastTriggerAtMs = 0L

    private val _wakeWordState = MutableStateFlow<WakeWordState>(WakeWordState.Disabled)
    val wakeWordState: StateFlow<WakeWordState> = _wakeWordState.asStateFlow()

    private val _detectionCount = MutableStateFlow(0)
    val detectionCount: StateFlow<Int> = _detectionCount.asStateFlow()

    private val _lastDetectedPhrase = MutableStateFlow<String?>(null)
    val lastDetectedPhrase: StateFlow<String?> = _lastDetectedPhrase.asStateFlow()

    var onWakeWordDetected: ((WakeWordMatchResult) -> Unit)? = null

    private val restartRunnable = Runnable {
        if (isEnabled && !isPaused) {
            startHotwordCycle()
        }
    }

    fun isHotwordHardwareSupported(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun setLanguage(languageCode: String) {
        val next = SupportedVoiceLanguage.fromCode(languageCode)
        val changed = next != currentLanguage
        currentLanguage = next
        if (changed && isEnabled && !isPaused) {
            restartHotwordLoopSoon(delayMs = 150L)
        }
    }

    fun setEnabled(enabled: Boolean) {
        if (isEnabled == enabled) return
        isEnabled = enabled
        consecutiveErrors = 0
        if (enabled) {
            if (!hasAudioPermission()) {
                isEnabled = false
                _wakeWordState.value = WakeWordState.Error("Microphone permission required for 'Hey Jarvis' standby.")
                return
            }
            if (!isHotwordHardwareSupported()) {
                _wakeWordState.value = WakeWordState.Error("Speech recognition unavailable on this device.")
                return
            }
            if (!isPaused) {
                runOnMain { startHotwordCycle() }
            }
        } else {
            mainHandler.removeCallbacks(restartRunnable)
            runOnMain { stopRecognizerInternal() }
            _wakeWordState.value = WakeWordState.Disabled
        }
    }

    /**
     * Pauses passive keyword monitoring while JARVIS performs primary voice command capture or TTS output,
     * preventing audio focus / SpeechRecognizer conflicts.
     */
    fun pauseForPrimaryInteraction() {
        isPaused = true
        mainHandler.removeCallbacks(restartRunnable)
        runOnMain { stopRecognizerInternal() }
        if (isEnabled) {
            _wakeWordState.value = WakeWordState.PausedForCommandCapture
        }
    }

    fun resumeStandby() {
        isPaused = false
        if (isEnabled && hasAudioPermission() && isHotwordHardwareSupported()) {
            restartHotwordLoopSoon(delayMs = 450L)
        }
    }

    /**
     * Processes a recognized or simulated utterance through [WakeWordMatcher] and triggers
     * hands-free JARVIS activation if "Hey Jarvis" (EN/HI/BN) matches.
     */
    fun evaluateTranscriptForWakeWord(transcript: String): WakeWordMatchResult {
        val match = WakeWordMatcher.match(transcript, currentLanguage.code)
        if (match.matched) {
            val now = System.currentTimeMillis()
            // 1.5s debounce to prevent partial + final double triggers for the same utterance
            if (now - lastTriggerAtMs < 1500L) {
                return match
            }
            lastTriggerAtMs = now
            _detectionCount.value = _detectionCount.value + 1
            _lastDetectedPhrase.value = match.matchedPhrase
            _wakeWordState.value = WakeWordState.WakeWordDetected(
                matchedPhrase = match.matchedPhrase,
                inlineCommand = match.remainingCommand.takeIf { it.isNotBlank() },
                detectedAt = now
            )
            // Pause passive listener immediately so primary SpeechManager/TTS takes over cleanly
            pauseForPrimaryInteraction()
            onWakeWordDetected?.invoke(match)
        }
        return match
    }

    private fun startHotwordCycle() {
        if (!isEnabled || isPaused || !hasAudioPermission()) return
        try {
            if (hotwordRecognizer == null) {
                hotwordRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(createHotwordListener())
                }
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguage.primaryLocaleTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 2)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            }
            hotwordRecognizer?.startListening(intent)
            _wakeWordState.value = WakeWordState.StandbyListening(currentLanguage)
        } catch (e: Exception) {
            Log.w(TAG, "Hotword start failed: ${e.message}")
            _wakeWordState.value = WakeWordState.Error("Wake-word standby failed: ${e.message}")
        }
    }

    private fun createHotwordListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                consecutiveErrors = 0
                if (isEnabled && !isPaused) {
                    _wakeWordState.value = WakeWordState.StandbyListening(currentLanguage)
                }
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                if (!isEnabled || isPaused) return
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    isEnabled = false
                    _wakeWordState.value = WakeWordState.Error("Microphone permission denied for 'Hey Jarvis'.")
                    return
                }
                consecutiveErrors++
                if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || error == SpeechRecognizer.ERROR_CLIENT) {
                    stopRecognizerInternal()
                }
                val backoffMs = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 350L
                    SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> 4000L
                    else -> (600L * consecutiveErrors.coerceAtMost(5))
                }
                restartHotwordLoopSoon(delayMs = backoffMs)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                for (candidate in matches) {
                    val result = evaluateTranscriptForWakeWord(candidate)
                    if (result.matched) return
                }
                if (isEnabled && !isPaused) {
                    restartHotwordLoopSoon(delayMs = 300L)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    evaluateTranscriptForWakeWord(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    private fun restartHotwordLoopSoon(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private fun stopRecognizerInternal() {
        try {
            hotwordRecognizer?.cancel()
            hotwordRecognizer?.destroy()
            hotwordRecognizer = null
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping hotword recognizer: ${e.message}")
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    fun destroy() {
        isEnabled = false
        mainHandler.removeCallbacks(restartRunnable)
        runOnMain { stopRecognizerInternal() }
        _wakeWordState.value = WakeWordState.Disabled
    }
}
