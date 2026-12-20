package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "WakeWordEngine"

/**
 * Local on-device Wake Word detector listening for "Hey NEGM" / "يا نجم" / "هاي نجم".
 * Uses EXTRA_PREFER_OFFLINE=true so Android routes audio through the on-device speech
 * recognizer whenever an offline language pack is installed, avoiding constant cloud streaming.
 *
 * Important Android limitation: OEM battery savers and Android 14+ foreground microphone rules
 * can restrict or pause continuous background recognition while another app holds the mic or
 * when the screen locks for extended periods.
 */
class WakeWordEngine(
    private val context: Context,
    private val onWakeDetected: (trailingCommand: String) -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var isRunning = false
    private var isPausedForCommand = false
    private var currentLocale = "ar-EG"
    private var restartDelayMs = 450L

    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val _lastStatus = MutableStateFlow("متوقف")
    val lastStatus: StateFlow<String> = _lastStatus.asStateFlow()

    private val _lastHeardPhrase = MutableStateFlow("")
    val lastHeardPhrase: StateFlow<String> = _lastHeardPhrase.asStateFlow()

    private val restartRunnable = Runnable {
        if (isRunning && !isPausedForCommand) {
            beginCycle()
        }
    }

    fun start(localeTag: String = "ar-EG") {
        currentLocale = localeTag
        handler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _lastStatus.value = "التعرف المحلي غير متاح على هذا الجهاز"
                _isActive.value = false
                return@post
            }
            isRunning = true
            isPausedForCommand = false
            _isActive.value = true
            _lastStatus.value = "يستمع محلياً لكلمة Hey NEGM"
            beginCycle()
        }
    }

    fun pauseForActiveCommand() {
        handler.post {
            isPausedForCommand = true
            handler.removeCallbacks(restartRunnable)
            destroyRecognizer()
            if (isRunning) {
                _lastStatus.value = "موقوف مؤقتاً أثناء تنفيذ أمرك"
            }
        }
    }

    fun resumeAfterCommand() {
        handler.post {
            if (isRunning) {
                isPausedForCommand = false
                _lastStatus.value = "يستمع محلياً لكلمة Hey NEGM"
                scheduleRestart(500L)
            }
        }
    }

    fun stop() {
        handler.post {
            isRunning = false
            isPausedForCommand = false
            handler.removeCallbacks(restartRunnable)
            destroyRecognizer()
            _isActive.value = false
            _lastStatus.value = "متوقف"
        }
    }

    private fun beginCycle() {
        if (!isRunning || isPausedForCommand) return
        try {
            destroyRecognizer()
            val sr = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    restartDelayMs = 450L
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    if (!isRunning || isPausedForCommand) return
                    val delay = when (error) {
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1500L
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            _lastStatus.value = "محتاج صلاحية الميكروفون"
                            stop()
                            return
                        }
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> 2200L
                        else -> restartDelayMs
                    }
                    scheduleRestart(delay)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    handleMatches(
                        partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION),
                        isFinal = false,
                    )
                }

                override fun onResults(results: Bundle?) {
                    val matched = handleMatches(
                        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION),
                        isFinal = true,
                    )
                    if (!matched && isRunning && !isPausedForCommand) {
                        scheduleRestart(350L)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLocale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
            }
            sr.startListening(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Wake cycle error", e)
            scheduleRestart(1800L)
        }
    }

    private fun handleMatches(matches: ArrayList<String>?, isFinal: Boolean): Boolean {
        val list = matches.orEmpty()
        for (phrase in list) {
            val wakeMatch = extractTrailingAfterWakeWord(phrase)
            if (wakeMatch != null) {
                _lastHeardPhrase.value = phrase
                _lastStatus.value = "تم التقاط كلمة التنبيه!"
                pauseForActiveCommand()
                onWakeDetected(wakeMatch)
                return true
            }
        }
        if (isFinal && list.isNotEmpty()) {
            _lastHeardPhrase.value = list.first()
        }
        return false
    }

    private fun scheduleRestart(delayMs: Long) {
        handler.removeCallbacks(restartRunnable)
        if (isRunning && !isPausedForCommand) {
            handler.postDelayed(restartRunnable, delayMs)
        }
    }

    private fun destroyRecognizer() {
        try {
            recognizer?.stopListening()
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    companion object {
        private val WAKE_PATTERNS = listOf(
            "hey negm",
            "hey negem",
            "hey nejem",
            "hey najm",
            "hi negm",
            "ok negm",
            "هاي نجم",
            "هي نجم",
            "يا نجم",
            "اوكي نجم",
            "اهلا نجم",
            "أهلا نجم",
            "نجم",
        )

        /**
         * Returns the trailing command (empty string if user only said the wake phrase),
         * or null if no wake phrase was detected.
         */
        fun extractTrailingAfterWakeWord(rawInput: String): String? {
            val normalized = rawInput.lowercase()
                .replace(Regex("[,،.!؟?]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (normalized.isBlank()) return null

            for (pattern in WAKE_PATTERNS) {
                val idx = normalized.indexOf(pattern)
                if (idx != -1) {
                    val endIdx = idx + pattern.length
                    // Guard against matching inside an unrelated Arabic word for short "نجم"
                    if (pattern == "نجم") {
                        val beforeOk = idx == 0 || normalized[idx - 1] == ' '
                        val afterOk = endIdx == normalized.length || normalized[endIdx] == ' '
                        if (!beforeOk || !afterOk) continue
                    }
                    return normalized.substring(endIdx).trim()
                }
            }
            return null
        }
    }
}
