package com.example.voice

import android.content.Intent
import kotlinx.coroutines.flow.StateFlow

/**
 * Supported JARVIS voice command languages mapped to BCP-47 speech recognition locales.
 */
enum class SupportedVoiceLanguage(
    val code: String,
    val primaryLocaleTag: String,
    val fallbackLocaleTags: Array<String>,
    val displayLabel: String,
    val listeningPrompt: String
) {
    ENGLISH(
        code = "en",
        primaryLocaleTag = "en-US",
        fallbackLocaleTags = arrayOf("en-US", "en-IN", "en-GB"),
        displayLabel = "English",
        listeningPrompt = "Jarvis is listening (English)..."
    ),
    HINDI(
        code = "hi",
        primaryLocaleTag = "hi-IN",
        fallbackLocaleTags = arrayOf("hi-IN", "hi_IN", "hi"),
        displayLabel = "हिंदी (Hindi)",
        listeningPrompt = "जार्विस सुन रहा है (Hindi)..."
    ),
    BENGALI(
        code = "bn",
        primaryLocaleTag = "bn-IN",
        fallbackLocaleTags = arrayOf("bn-IN", "bn-BD", "bn_IN", "bn"),
        displayLabel = "বাংলা (Bengali)",
        listeningPrompt = "জার্ভিস শুনছে (Bengali)..."
    );

    companion object {
        fun fromCode(languageCode: String): SupportedVoiceLanguage {
            return when (languageCode.trim().lowercase()) {
                "hi", "hi-in", "hindi" -> HINDI
                "bn", "bn-in", "bn-bd", "bengali", "bangla" -> BENGALI
                else -> ENGLISH
            }
        }

        /**
         * Auto-detects Hindi (Devanagari script) or Bengali (Bengali script) from recognized speech,
         * falling back to the user's currently selected SpeechRecognizer language.
         */
        fun detectFromText(text: String, fallbackCode: String): SupportedVoiceLanguage {
            var hasDevanagari = false
            var hasBengali = false
            for (ch in text) {
                when (ch.code) {
                    in 0x0900..0x097F -> hasDevanagari = true
                    in 0x0980..0x09FF -> hasBengali = true
                }
            }
            return when {
                hasBengali && !hasDevanagari -> BENGALI
                hasDevanagari && !hasBengali -> HINDI
                else -> fromCode(fallbackCode)
            }
        }
    }
}

/**
 * Lifecycle state of the Speech-to-Text recognition engine.
 */
sealed interface SpeechRecognitionState {
    object Idle : SpeechRecognitionState
    data class Listening(val language: SupportedVoiceLanguage) : SpeechRecognitionState
    object Processing : SpeechRecognitionState
    data class Result(
        val transcript: String,
        val language: SupportedVoiceLanguage,
        val confidence: Float
    ) : SpeechRecognitionState
    data class Error(
        val errorCode: Int,
        val message: String,
        val isRecoverable: Boolean
    ) : SpeechRecognitionState
}

/**
 * Contract for the JARVIS multilingual Speech-to-Text service backed by Android SpeechRecognizer.
 */
interface SpeechToTextService {
    val isListening: StateFlow<Boolean>
    val rmsLevel: StateFlow<Float>
    val speechTranscript: StateFlow<String>
    val activeLanguageTag: StateFlow<String>
    val recognitionState: StateFlow<SpeechRecognitionState>
    val lastConfidence: StateFlow<Float>

    var onResultListener: ((String) -> Unit)?
    var onErrorListener: ((String) -> Unit)?

    fun isAvailable(): Boolean
    fun setLanguage(languageCode: String)
    fun createSpeechIntent(languageCode: String, preferOffline: Boolean = false): Intent
    fun startListening(languageCode: String = "en")
    fun stopListening()
    fun cancelListening()
    fun submitExternalRecognitionResult(matches: List<String>?, confidences: FloatArray? = null)
    fun destroy()
}
