package com.example.manager

import android.content.Context
import android.util.Log
import com.example.ai.AIEngine
import com.example.ai.GeminiConnector
import com.example.ai.PocketPalConnector
import com.example.data.ConversationRepository
import com.example.data.NegmDatabase
import com.example.model.AssistantSettings
import com.example.model.AssistantVisualState
import com.example.model.ConversationMessage
import com.example.model.IntentCategory
import com.example.model.PendingConfirmation
import com.example.model.PermissionItemStatus
import com.example.model.ServerStatus
import com.example.system.ActionEngine
import com.example.system.PermissionManager
import com.example.system.ScreenUnderstanding
import com.example.voice.VoiceEngine
import com.example.voice.VoiceOption
import com.example.voice.WakeWordService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ConversationManager"

data class AssistantRuntimeState(
    val visualState: AssistantVisualState = AssistantVisualState.STANDBY,
    val statusDetail: String = "جاهز — قول Hey NEGM أو اضغط الدائرة",
    val lastUserUtterance: String = "",
    val lastAssistantReply: String = "",
    val activeEngineBadge: String = "PocketPal",
    val pocketPalStatus: ServerStatus = ServerStatus.UNKNOWN,
    val pocketPalStatusMessage: String = "لم يُختبر بعد",
    val discoveredModels: List<String> = emptyList(),
    val pendingConfirmation: PendingConfirmation? = null,
    val errorMessage: String = "",
    val isFirebaseReady: Boolean = false,
)

/**
 * Process-scoped orchestrator connecting VoiceEngine, WakeWordService, AIEngine,
 * ActionEngine, ScreenUnderstanding, Room history, and Settings.
 * Enables seamless handoff between MainActivity and AssistantOverlayActivity.
 */
class ConversationManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val database = NegmDatabase.getInstance(appContext)
    val repository = ConversationRepository(database.negmDao())
    private val memoryManager = MemoryManager(repository)
    val permissionManager = PermissionManager(appContext)
    val screenUnderstanding = ScreenUnderstanding()
    val voiceEngine = VoiceEngine(appContext)
    private val pocketPalConnector = PocketPalConnector()
    private val geminiConnector = GeminiConnector(appContext)
    private val aiEngine = AIEngine(pocketPalConnector, geminiConnector)
    private val actionEngine = ActionEngine(appContext, screenUnderstanding, permissionManager)

    val messages: StateFlow<List<ConversationMessage>> = repository.messages
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val settings: StateFlow<AssistantSettings> = repository.settingsFlow
        .stateIn(scope, SharingStarted.Eagerly, AssistantSettings())

    private val _runtimeState = MutableStateFlow(
        AssistantRuntimeState(isFirebaseReady = geminiConnector.isAvailable()),
    )
    val runtimeState: StateFlow<AssistantRuntimeState> = _runtimeState.asStateFlow()

    private val _permissions = MutableStateFlow<List<PermissionItemStatus>>(emptyList())
    val permissions: StateFlow<List<PermissionItemStatus>> = _permissions.asStateFlow()

    val audioLevel: StateFlow<Float> = voiceEngine.audioLevel
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val availableVoices: StateFlow<List<VoiceOption>> = voiceEngine.availableVoices
    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val isWakeServiceRunning: StateFlow<Boolean> = WakeWordService.isServiceRunning
    val wakeServiceStatus: StateFlow<String> = WakeWordService.serviceStatus

    private var activeProcessingJob: Job? = null

    init {
        refreshPermissions()
        scope.launch {
            settings.collect { s ->
                voiceEngine.updateVoicePreferences(
                    localeTag = s.speechLocale,
                    rate = s.ttsRate,
                    pitch = s.ttsPitch,
                    volume = s.ttsVolume,
                    voiceName = s.ttsVoiceName,
                )
            }
        }
        scope.launch {
            WakeWordService.wakeEvents.collect { trailing ->
                onWakeWordTriggered(trailing)
            }
        }
    }

    fun refreshPermissions() {
        _permissions.value = permissionManager.buildAllStatuses()
        _runtimeState.value = _runtimeState.value.copy(
            isFirebaseReady = geminiConnector.isAvailable(),
        )
    }

    fun onWakeWordTriggered(trailingCommand: String) {
        if (settings.value.playChimeSound) {
            voiceEngine.playChime(rising = true)
        }
        if (trailingCommand.isNotBlank()) {
            submitUserInput(trailingCommand)
        } else {
            val greeting = "معاك، اتفضل."
            _runtimeState.value = _runtimeState.value.copy(
                visualState = AssistantVisualState.SPEAKING,
                statusDetail = greeting,
                lastAssistantReply = greeting,
                errorMessage = "",
            )
            voiceEngine.speak(greeting) {
                startVoiceTurn(fromContinuation = true)
            }
        }
    }

    fun toggleListeningOrInterrupt() {
        val current = _runtimeState.value.visualState
        when {
            current == AssistantVisualState.LISTENING -> {
                voiceEngine.stopListening()
                WakeWordService.resume(appContext)
                _runtimeState.value = _runtimeState.value.copy(
                    visualState = AssistantVisualState.STANDBY,
                    statusDetail = "في وضع الاستعداد",
                )
            }
            current == AssistantVisualState.SPEAKING -> {
                // Barge-in interrupt! Immediately stop speaking and listen to user.
                voiceEngine.stopSpeaking()
                startVoiceTurn(fromContinuation = true)
            }
            current == AssistantVisualState.PROCESSING || current == AssistantVisualState.EXECUTING -> {
                activeProcessingJob?.cancel()
                voiceEngine.stopSpeaking()
                _runtimeState.value = _runtimeState.value.copy(
                    visualState = AssistantVisualState.STANDBY,
                    statusDetail = "تم الإلغاء",
                )
            }
            else -> {
                startVoiceTurn(fromContinuation = false)
            }
        }
    }

    fun startVoiceTurn(fromContinuation: Boolean = false) {
        if (!permissionManager.hasMicrophonePermission()) {
            _runtimeState.value = _runtimeState.value.copy(
                visualState = AssistantVisualState.ERROR,
                statusDetail = "محتاج صلاحية الميكروفون",
                errorMessage = "امنح NEGM AI صلاحية الميكروفون عشان يسمع أوامرك.",
            )
            return
        }

        // Pause background wake word engine so Android SpeechRecognizer never clashes.
        WakeWordService.pause(appContext)
        if (!fromContinuation && settings.value.playChimeSound) {
            voiceEngine.playChime(rising = true)
        }
        _runtimeState.value = _runtimeState.value.copy(
            visualState = AssistantVisualState.LISTENING,
            statusDetail = AssistantVisualState.LISTENING.labelAr,
            errorMessage = "",
        )

        voiceEngine.startListening(
            localeTag = settings.value.speechLocale,
            onResult = { recognizedText ->
                submitUserInput(recognizedText)
            },
            onError = { errorMsg, _ ->
                _runtimeState.value = _runtimeState.value.copy(
                    visualState = AssistantVisualState.STANDBY,
                    statusDetail = errorMsg,
                )
                WakeWordService.resume(appContext)
            },
        )
    }

    fun submitUserInput(rawText: String) {
        val text = rawText.trim()
        if (text.isBlank()) return

        voiceEngine.stopSpeaking()
        voiceEngine.stopListening()
        activeProcessingJob?.cancel()

        activeProcessingJob = scope.launch {
            _runtimeState.value = _runtimeState.value.copy(
                visualState = AssistantVisualState.PROCESSING,
                lastUserUtterance = text,
                statusDetail = "بافهم طلبك...",
                errorMessage = "",
            )

            // 1. Check if responding to a pending sensitive action confirmation
            val pending = _runtimeState.value.pendingConfirmation
            val category = actionEngine.detectCategory(text)
            if (pending != null) {
                when (category) {
                    IntentCategory.CONFIRM -> {
                        memoryManager.recordTurn("user", text, IntentCategory.CONFIRM.labelAr)
                        executePendingConfirmation()
                        return@launch
                    }
                    IntentCategory.DENY -> {
                        memoryManager.recordTurn("user", text, IntentCategory.DENY.labelAr)
                        cancelPendingConfirmation()
                        return@launch
                    }
                    else -> {
                        // Clear stale confirmation and process new request normally.
                        _runtimeState.value = _runtimeState.value.copy(pendingConfirmation = null)
                    }
                }
            }

            memoryManager.recordTurn("user", text, category.labelAr)

            // 2. Screen understanding flow
            if (category == IntentCategory.SCREEN_ANALYSIS) {
                handleScreenAnalysis(text)
                return@launch
            }

            // 3. Direct Android Action Engine commands
            _runtimeState.value = _runtimeState.value.copy(
                visualState = AssistantVisualState.EXECUTING,
                statusDetail = "بأنفّذ الأمر...",
            )
            val direct = actionEngine.tryHandleDirectCommand(
                rawInput = text,
                allowWebSearch = settings.value.allowWebSearch,
                lastOpenedApp = memoryManager.lastOpenedApp,
            )
            if (direct != null) {
                if (direct.executedActionSummary.isNotBlank()) {
                    memoryManager.noteActionExecuted(direct.executedActionSummary)
                }
                if (direct.intentCategory == IntentCategory.STOP_LISTENING) {
                    WakeWordService.stop(appContext)
                }
                memoryManager.recordTurn(
                    role = "assistant",
                    content = direct.spokenResponse,
                    intentType = direct.intentCategory.labelAr,
                    engineUsed = "نظام Android",
                    actionStatus = direct.executedActionSummary,
                )
                _runtimeState.value = _runtimeState.value.copy(
                    pendingConfirmation = direct.pendingConfirmation,
                    activeEngineBadge = "Android",
                    lastAssistantReply = direct.spokenResponse,
                    statusDetail = direct.executedActionSummary.ifBlank { "تم" },
                )
                speakReplyAndContinue(
                    text = direct.spokenResponse,
                    allowContinuation = direct.keepListening && settings.value.continueConversation,
                )
                return@launch
            }

            // 4. Route to AI Engine (PocketPal local primary -> optional Gemini fallback)
            _runtimeState.value = _runtimeState.value.copy(
                visualState = AssistantVisualState.PROCESSING,
                statusDetail = "باستشير ${settings.value.aiEngineMode.labelAr}...",
            )
            val history = memoryManager.getContextWindow(12)
            val result = aiEngine.generateResponse(
                settings = settings.value,
                history = history.dropLast(1),
                prompt = text,
                onPartialText = { partial ->
                    _runtimeState.value = _runtimeState.value.copy(
                        lastAssistantReply = partial,
                        statusDetail = "جاري كتابة الرد...",
                    )
                },
            )

            result.fold(
                onSuccess = { reply ->
                    memoryManager.recordTurn(
                        role = "assistant",
                        content = reply.text,
                        intentType = category.labelAr,
                        engineUsed = reply.engineLabel,
                    )
                    _runtimeState.value = _runtimeState.value.copy(
                        activeEngineBadge = reply.engineLabel,
                        lastAssistantReply = reply.text,
                        statusDetail = if (reply.usedFallback) "رد عبر Gemini البديل" else "تم الرد عبر ${reply.engineLabel}",
                        pocketPalStatus = if (reply.engineLabel == "PocketPal") {
                            ServerStatus.ONLINE
                        } else {
                            _runtimeState.value.pocketPalStatus
                        },
                    )
                    speakReplyAndContinue(
                        text = reply.text,
                        allowContinuation = settings.value.continueConversation,
                    )
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    val message = error.localizedMessage ?: "تعذّر الوصول لمحرك الذكاء الاصطناعي."
                    Log.e(TAG, "AI generation failed", error)
                    memoryManager.recordTurn(
                        role = "system",
                        content = message,
                        intentType = "خطأ",
                        engineUsed = settings.value.aiEngineMode.labelAr,
                    )
                    _runtimeState.value = _runtimeState.value.copy(
                        visualState = AssistantVisualState.ERROR,
                        statusDetail = "تعذّر الرد",
                        errorMessage = message,
                        lastAssistantReply = message,
                        pocketPalStatus = if (message.contains("127.0.0.1") || message.contains("PocketPal")) {
                            ServerStatus.OFFLINE
                        } else {
                            _runtimeState.value.pocketPalStatus
                        },
                    )
                    WakeWordService.resume(appContext)
                },
            )
        }
    }

    private suspend fun handleScreenAnalysis(userRequest: String) {
        if (!settings.value.screenReadingEnabled) {
            val msg = "ميزة قراءة الشاشة متوقفة حالياً في الإعدادات."
            memoryManager.recordTurn("assistant", msg, IntentCategory.SCREEN_ANALYSIS.labelAr, "النظام")
            _runtimeState.value = _runtimeState.value.copy(lastAssistantReply = msg, statusDetail = msg)
            speakReplyAndContinue(msg, settings.value.continueConversation)
            return
        }

        if (!screenUnderstanding.isServiceAvailable()) {
            val msg = "عشان أقرأ وأشرح الشاشة المفتوحة، لازم الأول تفعّل خدمة إمكانية الوصول لـ NEGM AI من صفحة النظام."
            memoryManager.recordTurn("assistant", msg, IntentCategory.SCREEN_ANALYSIS.labelAr, "النظام")
            _runtimeState.value = _runtimeState.value.copy(
                visualState = AssistantVisualState.ERROR,
                lastAssistantReply = msg,
                statusDetail = "يتطلب Accessibility Service",
                errorMessage = msg,
            )
            speakReplyAndContinue(msg, allowContinuation = false)
            return
        }

        val snapshot = screenUnderstanding.captureSnapshot()
        if (snapshot == null) {
            val msg = "مقدرتش أوصل لمحتوى الشاشة دلوقتي."
            _runtimeState.value = _runtimeState.value.copy(
                visualState = AssistantVisualState.ERROR,
                lastAssistantReply = msg,
                errorMessage = msg,
            )
            return
        }

        if (snapshot.isBlockedForPrivacy) {
            memoryManager.recordTurn("assistant", snapshot.privacyReason, IntentCategory.SCREEN_ANALYSIS.labelAr, "حماية الخصوصية")
            _runtimeState.value = _runtimeState.value.copy(
                lastAssistantReply = snapshot.privacyReason,
                statusDetail = "شاشة محمية",
            )
            speakReplyAndContinue(snapshot.privacyReason, settings.value.continueConversation)
            return
        }

        val analysisPrompt = screenUnderstanding.buildAnalysisPrompt(userRequest, snapshot)
        val aiResult = aiEngine.generateResponse(
            settings = settings.value,
            history = emptyList(),
            prompt = analysisPrompt,
        )
        aiResult.fold(
            onSuccess = { reply ->
                memoryManager.recordTurn("assistant", reply.text, IntentCategory.SCREEN_ANALYSIS.labelAr, reply.engineLabel)
                _runtimeState.value = _runtimeState.value.copy(
                    activeEngineBadge = reply.engineLabel,
                    lastAssistantReply = reply.text,
                    statusDetail = "تم تحليل ${snapshot.appLabel.ifBlank { "الشاشة" }}",
                )
                speakReplyAndContinue(reply.text, settings.value.continueConversation)
            },
            onFailure = {
                val rawSummary = "محتوى الشاشة المتاح:\n${snapshot.toSummaryText(600)}"
                memoryManager.recordTurn("assistant", rawSummary, IntentCategory.SCREEN_ANALYSIS.labelAr, "Accessibility")
                _runtimeState.value = _runtimeState.value.copy(
                    activeEngineBadge = "Accessibility",
                    lastAssistantReply = rawSummary,
                    statusDetail = "قراءة مباشرة (النموذج غير متصل)",
                )
                speakReplyAndContinue(rawSummary, settings.value.continueConversation)
            },
        )
    }

    fun executePendingConfirmation() {
        val pending = _runtimeState.value.pendingConfirmation ?: return
        val result = actionEngine.executeConfirmedAction(pending)
        _runtimeState.value = _runtimeState.value.copy(
            pendingConfirmation = null,
            lastAssistantReply = result.spokenResponse,
            statusDetail = result.executedActionSummary.ifBlank { "تم" },
        )
        scope.launch {
            memoryManager.recordTurn("assistant", result.spokenResponse, "تأكيد إجراء", "Android")
        }
        speakReplyAndContinue(result.spokenResponse, allowContinuation = false)
    }

    fun cancelPendingConfirmation() {
        _runtimeState.value = _runtimeState.value.copy(
            pendingConfirmation = null,
            visualState = AssistantVisualState.STANDBY,
            lastAssistantReply = "تمام، ألغيت العملية.",
            statusDetail = "تم الإلغاء",
        )
        scope.launch {
            memoryManager.recordTurn("assistant", "تمام، ألغيت العملية.", "إلغاء إجراء", "النظام")
        }
        speakReplyAndContinue("تمام، ألغيت العملية.", allowContinuation = false)
    }

    private fun speakReplyAndContinue(text: String, allowContinuation: Boolean) {
        if (!settings.value.autoSpeakReplies) {
            _runtimeState.value = _runtimeState.value.copy(
                visualState = AssistantVisualState.STANDBY,
            )
            WakeWordService.resume(appContext)
            return
        }
        _runtimeState.value = _runtimeState.value.copy(
            visualState = AssistantVisualState.SPEAKING,
            statusDetail = AssistantVisualState.SPEAKING.labelAr,
        )
        voiceEngine.speak(text) {
            if (allowContinuation && permissionManager.hasMicrophonePermission() && !WakeWordService.isServiceRunning.value) {
                startVoiceTurn(fromContinuation = true)
            } else {
                _runtimeState.value = _runtimeState.value.copy(
                    visualState = AssistantVisualState.STANDBY,
                    statusDetail = "جاهز — قول Hey NEGM أو اضغط الدائرة",
                )
                WakeWordService.resume(appContext)
            }
        }
    }

    fun testPocketPalConnection(urlOverride: String? = null) {
        val targetUrl = urlOverride ?: settings.value.pocketPalBaseUrl
        scope.launch {
            _runtimeState.value = _runtimeState.value.copy(
                pocketPalStatus = ServerStatus.CHECKING,
                pocketPalStatusMessage = "جاري فحص $targetUrl ...",
            )
            val check = pocketPalConnector.testConnection(targetUrl)
            val currentSettings = settings.value
            if (check.models.isNotEmpty() && currentSettings.pocketPalModel.isBlank()) {
                repository.saveSettings(currentSettings.copy(pocketPalModel = check.models.first()))
            }
            _runtimeState.value = _runtimeState.value.copy(
                pocketPalStatus = check.status,
                pocketPalStatusMessage = check.message,
                discoveredModels = check.models,
            )
        }
    }

    fun saveSettings(updated: AssistantSettings) {
        scope.launch {
            repository.saveSettings(updated)
        }
    }

    fun toggleWakeWordService(enable: Boolean) {
        if (enable) {
            if (!permissionManager.hasMicrophonePermission()) {
                _runtimeState.value = _runtimeState.value.copy(
                    visualState = AssistantVisualState.ERROR,
                    errorMessage = "لازم تمنح صلاحية الميكروفون لتشغيل خدمة Hey NEGM.",
                )
                return
            }
            WakeWordService.start(appContext, settings.value.speechLocale)
            saveSettings(settings.value.copy(wakeWordEnabled = true))
        } else {
            WakeWordService.stop(appContext)
            saveSettings(settings.value.copy(wakeWordEnabled = false))
        }
    }

    fun testTtsVoice() {
        voiceEngine.speak("أهلاً بيك، أنا نجم، مساعدك الصوتي الشخصي. تحت أمرك.")
    }

    fun clearHistory() {
        scope.launch {
            repository.clearAll()
            _runtimeState.value = _runtimeState.value.copy(
                lastUserUtterance = "",
                lastAssistantReply = "",
            )
        }
    }

    fun deleteMessage(id: Long) {
        scope.launch {
            repository.deleteMessage(id)
        }
    }

    fun stopSpeakingOnly() {
        voiceEngine.stopSpeaking()
        _runtimeState.value = _runtimeState.value.copy(
            visualState = AssistantVisualState.STANDBY,
            statusDetail = "تم إيقاف الصوت",
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: ConversationManager? = null

        fun getInstance(context: Context): ConversationManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ConversationManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
