package com.example.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "JarvisTtsManager"

data class VoiceProfile(
    val id: String,
    val name: String,
    val description: String,
    val pitch: Float,
    val rate: Float
)

class JarvisTtsManager(private val context: Context) : TextToSpeech.OnInitListener {

    companion object {
        val PROFILES = listOf(
            VoiceProfile(
                id = "JARVIS_CLASSIC",
                name = "JARVIS Classic",
                description = "Deep, calm and sophisticated British AI cadence",
                pitch = 0.95f,
                rate = 1.02f
            ),
            VoiceProfile(
                id = "FRIDAY_AI",
                name = "F.R.I.D.A.Y.",
                description = "Clear, sharp, friendly synthetic assistant",
                pitch = 1.18f,
                rate = 1.05f
            ),
            VoiceProfile(
                id = "TITAN_CORE",
                name = "Titan Core",
                description = "Resonant deep robotic cybernetic resonance",
                pitch = 0.76f,
                rate = 0.94f
            ),
            VoiceProfile(
                id = "CYBER_PULSE",
                name = "Cyber Pulse",
                description = "High efficiency, ultra-fast tactical communications",
                pitch = 1.02f,
                rate = 1.25f
            )
        )
    }

    private var tts: TextToSpeech? = null
    private var isInitialized = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _currentProfile = MutableStateFlow(PROFILES[0])
    val currentProfile: StateFlow<VoiceProfile> = _currentProfile.asStateFlow()

    private val _customPitch = MutableStateFlow(0.95f)
    val customPitch: StateFlow<Float> = _customPitch.asStateFlow()

    private val _customRate = MutableStateFlow(1.02f)
    val customRate: StateFlow<Float> = _customRate.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isInitialized = true
            applyVoiceSettings()
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _isSpeaking.value = false
                    Log.w(TAG, "TTS Utterance error code: $errorCode")
                }
            })
            Log.d(TAG, "Jarvis TTS initialized successfully")
        } else {
            Log.e(TAG, "Failed to initialize TextToSpeech engine: $status")
        }
    }

    fun setProfile(profile: VoiceProfile) {
        _currentProfile.value = profile
        _customPitch.value = profile.pitch
        _customRate.value = profile.rate
        applyVoiceSettings()
    }

    fun setPitch(pitch: Float) {
        _customPitch.value = pitch.coerceIn(0.5f, 2.0f)
        applyVoiceSettings()
    }

    fun setSpeechRate(rate: Float) {
        _customRate.value = rate.coerceIn(0.5f, 2.0f)
        applyVoiceSettings()
    }

    private fun applyVoiceSettings() {
        if (!isInitialized || tts == null) return
        tts?.setPitch(_customPitch.value)
        tts?.setSpeechRate(_customRate.value)
    }

    fun setMuted(muted: Boolean) {
        _isMuted.value = muted
        if (muted) {
            stop()
        }
    }

    fun speak(text: String, languageCode: String = "en") {
        if (_isMuted.value) {
            Log.d(TAG, "TTS is muted, skipping speech output")
            return
        }

        if (!isInitialized || tts == null) {
            Log.w(TAG, "TTS not initialized yet")
            return
        }

        applyVoiceSettings()

        val targetLocale = when (languageCode) {
            "hi" -> Locale("hi", "IN")
            "bn" -> Locale("bn", "IN")
            else -> Locale.US
        }

        val result = tts?.setLanguage(targetLocale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.w(TAG, "Locale $targetLocale not supported on this TTS engine, falling back to US")
            tts?.setLanguage(Locale.US)
        }

        // Clean markdown symbols for cleaner pronunciation
        val cleanSpeech = text
            .replace(Regex("[*#`_~>]"), "")
            .replace(Regex("\\bhttp\\S+"), "web link")
            .take(600)

        val utteranceId = "jarvis_voice_${System.currentTimeMillis()}"
        tts?.speak(cleanSpeech, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun previewVoice(languageCode: String) {
        val previewPhrase = when (languageCode) {
            "hi" -> "नमस्ते सुब्रता! मैं जार्विस हूँ, आपका एआई सहायक।"
            "bn" -> "নমস্কার সুব্রত! আমি জার্ভিস, আপনার কৃত্রিম বুদ্ধিমত্তা সহকারী।"
            else -> "Voice synthesis test initialized. JARVIS personality online and ready."
        }
        speak(previewPhrase, languageCode)
    }

    fun stop() {
        try {
            tts?.stop()
            _isSpeaking.value = false
        } catch (_: Exception) {}
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
            isInitialized = false
        } catch (_: Exception) {}
    }
}
