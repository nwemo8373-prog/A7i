package com.example.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "VoiceEngine"

data class VoiceOption(
    val name: String,
    val displayLabel: String,
    val localeTag: String,
)

class VoiceEngine(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val ttsReady = AtomicBoolean(false)
    private var lastUtteranceId: String = ""
    private var onSpeechCompleteCallback: (() -> Unit)? = null
    private var isListeningActive = false

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isTtsReady = MutableStateFlow(false)
    val isTtsReady: StateFlow<Boolean> = _isTtsReady.asStateFlow()

    private var currentVolume = 1.0f
    private var currentRate = 1.0f
    private var currentPitch = 1.0f
    private var preferredVoiceName = ""
    private var currentLocaleTag = "ar-EG"

    init {
        initTts()
    }

    private fun initTts() {
        mainHandler.post {
            try {
                tts = TextToSpeech(context.applicationContext) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        ttsReady.set(true)
                        _isTtsReady.value = true
                        tts?.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build(),
                        )
                        applyTtsVoiceConfig()
                        refreshAvailableVoices()
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                if (utteranceId == lastUtteranceId) {
                                    _isSpeaking.value = true
                                }
                            }

                            override fun onDone(utteranceId: String?) {
                                if (utteranceId == lastUtteranceId) {
                                    _isSpeaking.value = false
                                    mainHandler.post {
                                        val cb = onSpeechCompleteCallback
                                        onSpeechCompleteCallback = null
                                        cb?.invoke()
                                    }
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                if (utteranceId == lastUtteranceId) {
                                    _isSpeaking.value = false
                                    mainHandler.post { onSpeechCompleteCallback = null }
                                }
                            }

                            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                                if (utteranceId == lastUtteranceId) {
                                    _isSpeaking.value = false
                                }
                            }
                        })
                    } else {
                        Log.w(TAG, "TTS initialization returned status=$status")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize TTS", e)
            }
        }
    }

    fun updateVoicePreferences(
        localeTag: String,
        rate: Float,
        pitch: Float,
        volume: Float,
        voiceName: String,
    ) {
        currentLocaleTag = localeTag
        currentRate = rate.coerceIn(0.6f, 1.8f)
        currentPitch = pitch.coerceIn(0.6f, 1.5f)
        currentVolume = volume.coerceIn(0.1f, 1.0f)
        preferredVoiceName = voiceName
        applyTtsVoiceConfig()
    }

    private fun applyTtsVoiceConfig() {
        val engine = tts ?: return
        if (!ttsReady.get()) return
        try {
            engine.setSpeechRate(currentRate)
            engine.setPitch(currentPitch)
            val voices = engine.voices.orEmpty()
            val chosen: Voice? = if (preferredVoiceName.isNotBlank()) {
                voices.firstOrNull { it.name == preferredVoiceName }
            } else {
                // Prioritize Egyptian Arabic, then generic Arabic, then English.
                voices.firstOrNull { it.locale.toLanguageTag().equals("ar-EG", true) }
                    ?: voices.firstOrNull { it.locale.language.equals("ar", true) && !it.isNetworkConnectionRequired }
                    ?: voices.firstOrNull { it.locale.language.equals("ar", true) }
            }
            if (chosen != null) {
                engine.voice = chosen
            } else {
                engine.language = Locale.forLanguageTag(currentLocaleTag)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed applying TTS voice settings", e)
        }
    }

    private fun refreshAvailableVoices() {
        val engine = tts ?: return
        val filtered = engine.voices.orEmpty()
            .filter {
                it.locale.language.equals("ar", true) || it.locale.language.equals("en", true)
            }
            .sortedByDescending { it.locale.toLanguageTag().equals("ar-EG", true) }
            .take(18)
            .map { v ->
                val lang = v.locale.displayName
                val mode = if (v.isNetworkConnectionRequired) "أونلاين" else "محلي"
                VoiceOption(
                    name = v.name,
                    displayLabel = "$lang ($mode)",
                    localeTag = v.locale.toLanguageTag(),
                )
            }
        _availableVoices.value = filtered
    }

    fun speak(text: String, onDone: (() -> Unit)? = null) {
        val clean = text.trim()
            .replace(Regex("[*_`#]+"), "")
            .replace(Regex("\\s+"), " ")
        if (clean.isBlank()) {
            onDone?.invoke()
            return
        }
        stopListening()
        if (!ttsReady.get()) {
            onDone?.invoke()
            return
        }
        mainHandler.post {
            try {
                // Stop previous utterance cleanly so audio never plays twice.
                tts?.stop()
                val id = UUID.randomUUID().toString()
                lastUtteranceId = id
                onSpeechCompleteCallback = onDone
                _isSpeaking.value = true
                val params = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, currentVolume)
                    putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
                }
                tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, params, id)
            } catch (e: Exception) {
                Log.e(TAG, "TTS speak failed", e)
                _isSpeaking.value = false
                onDone?.invoke()
            }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            try {
                onSpeechCompleteCallback = null
                lastUtteranceId = ""
                tts?.stop()
                _isSpeaking.value = false
            } catch (e: Exception) {
                Log.w(TAG, "stopSpeaking error", e)
            }
        }
    }

    fun playChime(rising: Boolean = true) {
        try {
            val tone = if (rising) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_PROP_ACK
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 45)
            tg.startTone(tone, 110)
            mainHandler.postDelayed({ tg.release() }, 200)
        } catch (_: Exception) {
            // Audio tone optional on headless/emulated devices.
        }
    }

    fun startListening(
        localeTag: String = currentLocaleTag,
        onResult: (String) -> Unit,
        onError: (String, Int) -> Unit,
    ) {
        // Barge-in: stop TTS immediately when the user starts speaking.
        stopSpeaking()
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onError("خدمة التعرف على الصوت غير متاحة على الجهاز ده.", SpeechRecognizer.ERROR_CLIENT)
                return@post
            }
            try {
                destroyRecognizerLocked()
                isListeningActive = true
                _partialTranscript.value = ""
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
                speechRecognizer = recognizer

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _audioLevel.value = 0.08f
                    }

                    override fun onBeginningOfSpeech() {
                        _audioLevel.value = 0.35f
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                        _audioLevel.value = normalized
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        _audioLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        isListeningActive = false
                        _audioLevel.value = 0f
                        onError(mapSpeechError(error), error)
                    }

                    override fun onResults(results: Bundle?) {
                        isListeningActive = false
                        _audioLevel.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val best = matches?.firstOrNull()?.trim().orEmpty()
                        _partialTranscript.value = best
                        if (best.isNotBlank()) {
                            onResult(best)
                        } else {
                            onError("مسمعتش كلام واضح، جرّب تاني.", SpeechRecognizer.ERROR_NO_MATCH)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            _partialTranscript.value = partial
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
                }
                recognizer.startListening(intent)
            } catch (e: Exception) {
                isListeningActive = false
                _audioLevel.value = 0f
                onError("تعذّر تشغيل الميكروفون: ${e.localizedMessage}", SpeechRecognizer.ERROR_CLIENT)
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            isListeningActive = false
            _audioLevel.value = 0f
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }
            destroyRecognizerLocked()
        }
    }

    fun isListening(): Boolean = isListeningActive

    private fun destroyRecognizerLocked() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    fun release() {
        stopListening()
        stopSpeaking()
        mainHandler.post {
            tts?.shutdown()
            tts = null
            ttsReady.set(false)
            _isTtsReady.value = false
        }
    }

    private fun mapSpeechError(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "مشكلة في تسجيل الصوت من الميكروفون."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "لازم تمنح صلاحية الميكروفون الأول."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "خدمة التعرف الصوتي محتاجة اتصال بالإنترنت أو حزمة لغة عربية محلية."
        SpeechRecognizer.ERROR_NO_MATCH -> "مسمعتش أمر واضح."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "الميكروفون مشغول مؤقتاً."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "انتهى وقت الاستماع من غير صوت."
        else -> "تعذّر فهم الصوت (كود $code)."
    }
}
