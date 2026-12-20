package com.example.model

enum class AssistantVisualState(val labelAr: String, val subtitleAr: String) {
    STANDBY("في وضع الاستعداد", "قول \"Hey NEGM\" أو اضغط الدائرة"),
    LISTENING("بأسمعك الآن...", "اتكلم بحريتك بالمصري أو الإنجليزي"),
    PROCESSING("بافكّر في طلبك...", "جاري التحليل وتحديد المطلوب"),
    SPEAKING("باتكلّم الآن...", "اضغط أو اتكلم لمقاطعة الصوت"),
    EXECUTING("بأنفّذ الأمر...", "جاري التفاعل مع نظام Android"),
    ERROR("حصل خطأ", "راجع الحالة أو جرب تاني"),
}

enum class AiEngineMode(val labelAr: String, val descAr: String) {
    POCKETPAL_LOCAL("PocketPal محلي", "خصوصية كاملة عبر 127.0.0.1:8080/v1"),
    GEMINI_CLOUD("Gemini (بديل)", "عبر Firebase AI Logic عند الحاجة"),
    AUTO_FALLBACK("تلقائي ذكي", "PocketPal أولاً ثم Gemini لو غير متصل"),
}

enum class ServerStatus(val labelAr: String) {
    UNKNOWN("لم يُختبر"),
    CHECKING("جاري الفحص..."),
    ONLINE("متصل"),
    OFFLINE("غير متصل"),
    ERROR("خطأ بالاتصال"),
}

enum class IntentCategory(val labelAr: String) {
    QUESTION("سؤال معرفي"),
    COMMAND("أمر نظام"),
    SEARCH("بحث ومعلومات"),
    SCREEN_ANALYSIS("تحليل الشاشة"),
    NOTIFICATIONS("الإشعارات"),
    CLARIFICATION("استفسار توضيحي"),
    STOP_LISTENING("إيقاف الاستماع"),
    CONFIRM("تأكيد"),
    DENY("إلغاء"),
}

data class ConversationMessage(
    val id: Long = 0,
    val role: String, // "user", "assistant", "system"
    val content: String,
    val intentType: String = "",
    val engineUsed: String = "",
    val actionStatus: String = "",
    val timestamp: Long = System.currentTimeMillis(),
)

data class AssistantSettings(
    val pocketPalBaseUrl: String = "http://127.0.0.1:8080/v1",
    val pocketPalModel: String = "",
    val aiEngineMode: AiEngineMode = AiEngineMode.AUTO_FALLBACK,
    val speechLocale: String = "ar-EG",
    val ttsRate: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val ttsVolume: Float = 1.0f,
    val ttsVoiceName: String = "",
    val autoSpeakReplies: Boolean = true,
    val continueConversation: Boolean = true,
    val wakeWordEnabled: Boolean = false,
    val playChimeSound: Boolean = true,
    val allowWebSearch: Boolean = false,
    val screenReadingEnabled: Boolean = true,
    val wakeSensitivity: Float = 0.55f,
    val systemPrompt: String = DEFAULT_NEGM_SYSTEM_PROMPT,
)

const val DEFAULT_NEGM_SYSTEM_PROMPT =
    "أنت NEGM AI، مساعد صوتي شخصي ذكي ومباشر داخل هاتف Android الخاص بالمستخدم. " +
        "بتفهم وترد باللهجة العربية المصرية الطبيعية الواضحة (وبالإنجليزية لو المستخدم كلمك بالإنجليزي). " +
        "خليك مختصر وعملي في الردود الصوتية (1-3 جمل مباشرة) إلا لو المستخدم طلب شرح مفصل. " +
        "لا تخترع معلومات لو مش عارفها. احترم الخصوصية ولا تطلب كلمات مرور أو بيانات بنكية."

data class PendingConfirmation(
    val id: String,
    val titleAr: String,
    val descriptionAr: String,
    val actionType: String,
    val targetLabel: String,
    val payload: String,
)

data class ScreenElement(
    val text: String,
    val contentDescription: String,
    val className: String,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val isPasswordProtected: Boolean,
)

data class ScreenSnapshot(
    val packageName: String,
    val appLabel: String,
    val isBlockedForPrivacy: Boolean,
    val privacyReason: String = "",
    val elements: List<ScreenElement> = emptyList(),
    val capturedAt: Long = System.currentTimeMillis(),
) {
    fun toSummaryText(maxChars: Int = 2400): String {
        if (isBlockedForPrivacy) return privacyReason
        val lines = mutableListOf<String>()
        lines.add("التطبيق المفتوح: ${appLabel.ifBlank { packageName }}")
        val readable = elements.filter { !it.isPasswordProtected }
        val textItems = readable.mapNotNull {
            val combined = it.text.ifBlank { it.contentDescription }.trim()
            if (combined.isBlank()) null
            else if (it.isClickable) "[زر] $combined" else combined
        }.distinct()
        if (textItems.isEmpty()) {
            lines.add("مفيش نصوص واضحة متاحة للقراءة على الشاشة الحالية.")
        } else {
            lines.addAll(textItems.take(40))
        }
        return lines.joinToString("\n").take(maxChars)
    }
}

data class NotificationDigest(
    val packageName: String,
    val title: String,
    val text: String,
    val postTime: Long,
)

data class PermissionItemStatus(
    val key: String,
    val titleAr: String,
    val descriptionAr: String,
    val isGranted: Boolean,
    val isRequired: Boolean,
    val restrictionNoteAr: String = "",
)

data class ActionResult(
    val success: Boolean,
    val spokenResponse: String,
    val intentCategory: IntentCategory,
    val executedActionSummary: String = "",
    val pendingConfirmation: PendingConfirmation? = null,
    val keepListening: Boolean = true,
)

data class PocketPalCheckResult(
    val status: ServerStatus,
    val models: List<String> = emptyList(),
    val message: String = "",
    val latencyMs: Long = 0L,
)
