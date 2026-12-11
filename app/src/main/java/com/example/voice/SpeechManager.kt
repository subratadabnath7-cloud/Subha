package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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

private const val TAG = "SpeechManager"

/**
 * Android SpeechRecognizer-based Speech-to-Text service supporting real-time voice commands
 * in English (en-US), Hindi (hi-IN), and Bengali (bn-IN / bn-BD) for JARVIS.
 */
class SpeechManager(private val context: Context) : SpeechToTextService {

    private var speechRecognizer: SpeechRecognizer? = null
    private var usingOnDeviceRecognizer = false
    private var currentVoiceLanguage = SupportedVoiceLanguage.ENGLISH
    private var lastPartialTranscript: String = ""
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isListening = MutableStateFlow(false)
    override val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    override val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _speechTranscript = MutableStateFlow("")
    override val speechTranscript: StateFlow<String> = _speechTranscript.asStateFlow()

    private val _activeLanguageTag = MutableStateFlow(SupportedVoiceLanguage.ENGLISH.primaryLocaleTag)
    override val activeLanguageTag: StateFlow<String> = _activeLanguageTag.asStateFlow()

    private val _recognitionState = MutableStateFlow<SpeechRecognitionState>(SpeechRecognitionState.Idle)
    override val recognitionState: StateFlow<SpeechRecognitionState> = _recognitionState.asStateFlow()

    private val _lastConfidence = MutableStateFlow(0f)
    override val lastConfidence: StateFlow<Float> = _lastConfidence.asStateFlow()

    override var onResultListener: ((String) -> Unit)? = null
    override var onErrorListener: ((String) -> Unit)? = null

    init {
        runOnMainThread {
            initializeRecognizer(preferOnDevice = false)
        }
    }

    private fun runOnMainThread(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post(action)
        }
    }

    override fun isAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    override fun setLanguage(languageCode: String) {
        val resolved = SupportedVoiceLanguage.fromCode(languageCode)
        currentVoiceLanguage = resolved
        _activeLanguageTag.value = resolved.primaryLocaleTag
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun initializeRecognizer(preferOnDevice: Boolean = false) {
        try {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                Log.w(TAG, "SpeechRecognizer service is not available on this device.")
                return
            }

            speechRecognizer?.destroy()

            if (preferOnDevice &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                Log.d(TAG, "Creating On-Device SpeechRecognizer")
                usingOnDeviceRecognizer = true
                speechRecognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                Log.d(TAG, "Creating Standard SpeechRecognizer")
                usingOnDeviceRecognizer = false
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            }
            speechRecognizer?.setRecognitionListener(createListener())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize SpeechRecognizer: ${e.message}", e)
        }
    }

    private fun createListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
                lastPartialTranscript = ""
                _speechTranscript.value = ""
                _recognitionState.value = SpeechRecognitionState.Listening(currentVoiceLanguage)
                Log.d(TAG, "SpeechRecognizer ready in ${_activeLanguageTag.value}")
            }

            override fun onBeginningOfSpeech() {
                _isListening.value = true
                Log.d(TAG, "User began speaking (${currentVoiceLanguage.displayLabel})")
            }

            override fun onRmsChanged(rmsdB: Float) {
                // Normalize RMS dB (typically -2 to 10) to 0.0..1.0 for Arc Reactor HUD visuals
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _rmsLevel.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _isListening.value = false
                _rmsLevel.value = 0f
                _recognitionState.value = SpeechRecognitionState.Processing
                Log.d(TAG, "User stopped speaking")
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _rmsLevel.value = 0f

                // Recover any partial Hindi/Bengali/English utterance captured before a trailing timeout
                val recoveredPartial = lastPartialTranscript.trim()
                if (recoveredPartial.isNotBlank() &&
                    (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_NO_MATCH)
                ) {
                    lastPartialTranscript = ""
                    submitExternalRecognitionResult(listOf(recoveredPartial), floatArrayOf(0.82f))
                    return
                }
                lastPartialTranscript = ""

                val (message, isRecoverable) = mapError(error)
                Log.w(TAG, "SpeechRecognizer error ($error): $message")
                _speechTranscript.value = ""
                _recognitionState.value = SpeechRecognitionState.Error(error, message, isRecoverable)

                // Fallback to standard network-capable recognizer if on-device lacks Hindi/Bengali pack
                if (usingOnDeviceRecognizer &&
                    (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
                ) {
                    Log.i(TAG, "On-device pack unavailable for ${currentVoiceLanguage.primaryLocaleTag}; falling back to standard recognizer")
                    initializeRecognizer(preferOnDevice = false)
                } else if (isRecoverable &&
                    (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        error == SpeechRecognizer.ERROR_CLIENT)
                ) {
                    initializeRecognizer(preferOnDevice = false)
                }

                onErrorListener?.invoke(message)
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _rmsLevel.value = 0f
                lastPartialTranscript = ""
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val confidenceScores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                submitExternalRecognitionResult(matches, confidenceScores)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull()?.trim().orEmpty()
                if (partial.isNotBlank()) {
                    lastPartialTranscript = partial
                    _speechTranscript.value = partial
                    Log.d(TAG, "SpeechRecognizer partial: '$partial'")
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    private fun mapError(error: Int): Pair<String, Boolean> {
        val lang = currentVoiceLanguage.code
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> when (lang) {
                "hi" -> "ऑडियो रिकॉर्डिंग हार्डवेयर त्रुटि"
                "bn" -> "অডিও রেকর্ডিং হার্ডওয়্যার ত্রুটি"
                else -> "Audio recording hardware error"
            } to true
            SpeechRecognizer.ERROR_CLIENT -> when (lang) {
                "hi" -> "स्पीच रिकग्निशन क्लाइंट त्रुटि"
                "bn" -> "স্পিচ রিকগনিশন ক্লায়েন্ট ত্রুটি"
                else -> "Speech recognition client error"
            } to true
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> when (lang) {
                "hi" -> "वॉयस कमांड के लिए माइक्रोफ़ोन अनुमति आवश्यक है"
                "bn" -> "ভয়েস কমান্ডের জন্য মাইক্রোফোন অনুমতি প্রয়োজন"
                else -> "Microphone permission required"
            } to false
            SpeechRecognizer.ERROR_NETWORK -> when (lang) {
                "hi" -> "वॉयस रिकग्निशन के लिए नेटवर्क कनेक्शन आवश्यक है"
                "bn" -> "ভয়েস রিকগনিশনের জন্য নেটওয়ার্ক সংযোগ প্রয়োজন"
                else -> "Network connection needed for voice recognition"
            } to true
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Voice network request timed out" to true
            SpeechRecognizer.ERROR_NO_MATCH -> when (lang) {
                "hi" -> "आवाज़ स्पष्ट नहीं मिली, कृपया दोबारा बोलें।"
                "bn" -> "কথা স্পষ্ট বোঝা যায়নি, অনুগ্রহ করে আবার বলুন।"
                else -> "No speech recognized. Please speak clearly."
            } to false
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Resetting..." to true
            SpeechRecognizer.ERROR_SERVER -> "Recognition server error" to true
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> when (lang) {
                "hi" -> "कोई आवाज़ सुनाई नहीं दी, कृपया पुनः प्रयास करें।"
                "bn" -> "কোনো কথা শোনা যায়নি, অনুগ্রহ করে আবার চেষ্টা করুন।"
                else -> "No speech input detected."
            } to false
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
                "${currentVoiceLanguage.displayLabel} voice pack not supported on this engine" to true
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                "${currentVoiceLanguage.displayLabel} language pack unavailable offline" to true
            SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> "Too many speech requests. Please wait a moment." to true
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> "Speech recognition service disconnected" to true
            else -> "Speech recognition error ($error)" to true
        }
    }

    /**
     * Builds the RecognizerIntent configured for English (en-US), Hindi (hi-IN), or Bengali (bn-IN / bn-BD).
     */
    override fun createSpeechIntent(languageCode: String, preferOffline: Boolean): Intent {
        val voiceLang = SupportedVoiceLanguage.fromCode(languageCode)
        currentVoiceLanguage = voiceLang
        _activeLanguageTag.value = voiceLang.primaryLocaleTag

        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLang.primaryLocaleTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, voiceLang.primaryLocaleTag)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
            putExtra("android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES", voiceLang.fallbackLocaleTags)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_PROMPT, voiceLang.listeningPrompt)
            if (preferOffline) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
    }

    /**
     * Starts listening via Android SpeechRecognizer in English, Hindi, or Bengali.
     */
    override fun startListening(languageCode: String) {
        val voiceLang = SupportedVoiceLanguage.fromCode(languageCode)
        currentVoiceLanguage = voiceLang
        _activeLanguageTag.value = voiceLang.primaryLocaleTag

        if (!hasRecordAudioPermission()) {
            val msg = "Microphone permission required for voice commands."
            _isListening.value = false
            _recognitionState.value = SpeechRecognitionState.Error(
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                msg,
                isRecoverable = false
            )
            onErrorListener?.invoke(msg)
            return
        }

        if (!isAvailable()) {
            val msg = "Speech recognition service is unavailable on this device."
            _isListening.value = false
            _recognitionState.value = SpeechRecognitionState.Error(-1, msg, isRecoverable = false)
            onErrorListener?.invoke(msg)
            return
        }

        val intent = createSpeechIntent(voiceLang.code, preferOffline = false)
        lastPartialTranscript = ""
        runOnMainThread {
            try {
                if (speechRecognizer == null) {
                    initializeRecognizer(preferOnDevice = false)
                } else if (_isListening.value) {
                    speechRecognizer?.cancel()
                }
                speechRecognizer?.startListening(intent)
                _isListening.value = true
                _speechTranscript.value = ""
                _recognitionState.value = SpeechRecognitionState.Listening(voiceLang)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start SpeechRecognizer: ${e.message}", e)
                _isListening.value = false
                val msg = "Unable to activate speech recognizer: ${e.message}"
                _recognitionState.value = SpeechRecognitionState.Error(-1, msg, isRecoverable = true)
                onErrorListener?.invoke(msg)
            }
        }
    }

    override fun stopListening() {
        runOnMainThread {
            val wasListening = _isListening.value || _recognitionState.value is SpeechRecognitionState.Listening
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping SpeechRecognizer: ${e.message}")
            }
            _isListening.value = false
            _rmsLevel.value = 0f
            if (wasListening) {
                _recognitionState.value = SpeechRecognitionState.Processing
            }
        }
    }

    override fun cancelListening() {
        lastPartialTranscript = ""
        runOnMainThread {
            try {
                speechRecognizer?.cancel()
            } catch (e: Exception) {
                Log.e(TAG, "Error cancelling SpeechRecognizer: ${e.message}")
            }
            _isListening.value = false
            _rmsLevel.value = 0f
            _speechTranscript.value = ""
            _recognitionState.value = SpeechRecognitionState.Idle
        }
    }

    override fun submitExternalRecognitionResult(matches: List<String>?, confidences: FloatArray?) {
        val transcribedText = matches?.firstOrNull()?.trim().orEmpty()
        val confidence = confidences?.firstOrNull()?.coerceIn(0f, 1f) ?: 0.9f
        _isListening.value = false
        _rmsLevel.value = 0f
        lastPartialTranscript = ""

        if (transcribedText.isBlank()) {
            _recognitionState.value = SpeechRecognitionState.Idle
            return
        }

        val resolvedLang = SupportedVoiceLanguage.detectFromText(transcribedText, currentVoiceLanguage.code)
        currentVoiceLanguage = resolvedLang
        _activeLanguageTag.value = resolvedLang.primaryLocaleTag
        _lastConfidence.value = confidence
        _speechTranscript.value = transcribedText
        _recognitionState.value = SpeechRecognitionState.Result(
            transcript = transcribedText,
            language = resolvedLang,
            confidence = confidence
        )
        Log.d(TAG, "SpeechRecognizer resolved [$resolvedLang]: '$transcribedText' (conf=$confidence)")
        onResultListener?.invoke(transcribedText)
    }

    fun clearTranscript() {
        lastPartialTranscript = ""
        _speechTranscript.value = ""
        if (_recognitionState.value is SpeechRecognitionState.Result ||
            _recognitionState.value is SpeechRecognitionState.Error
        ) {
            _recognitionState.value = SpeechRecognitionState.Idle
        }
    }

    override fun destroy() {
        runOnMainThread {
            try {
                speechRecognizer?.destroy()
                speechRecognizer = null
            } catch (e: Exception) {
                Log.e(TAG, "Error destroying SpeechRecognizer: ${e.message}")
            }
        }
    }
}
