package com.example.system

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import com.example.model.ActionResult
import com.example.model.IntentCategory
import com.example.model.PendingConfirmation
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Separates Egyptian Arabic & English intent detection from real Android system execution.
 * Sensitive actions (calls, messages, deletions, financial ops) ALWAYS require explicit confirmation.
 */
class ActionEngine(
    private val context: Context,
    private val screenUnderstanding: ScreenUnderstanding,
    private val permissionManager: PermissionManager,
) {
    private val appAliases = mapOf(
        "واتساب" to "com.whatsapp",
        "واتس" to "com.whatsapp",
        "whatsapp" to "com.whatsapp",
        "يوتيوب" to "com.google.android.youtube",
        "youtube" to "com.google.android.youtube",
        "تليجرام" to "org.telegram.messenger",
        "telegram" to "org.telegram.messenger",
        "فيسبوك" to "com.facebook.katana",
        "facebook" to "com.facebook.katana",
        "انستجرام" to "com.instagram.android",
        "إنستجرام" to "com.instagram.android",
        "instagram" to "com.instagram.android",
        "كروم" to "com.android.chrome",
        "chrome" to "com.android.chrome",
        "خرائط" to "com.google.android.apps.maps",
        "maps" to "com.google.android.apps.maps",
        "سبوتيفاي" to "com.spotify.music",
        "spotify" to "com.spotify.music",
        "تيك توك" to "com.zhiliaoapp.musically",
        "tiktok" to "com.zhiliaoapp.musically",
        "pocketpal" to "com.pocketpalai",
        "بوكت بال" to "com.pocketpalai",
    )

    fun detectCategory(rawInput: String): IntentCategory {
        val text = normalize(rawInput)
        if (matchesAny(text, STOP_LISTENING_WORDS)) return IntentCategory.STOP_LISTENING
        if (matchesAny(text, CONFIRM_WORDS) && text.split(" ").size <= 3) return IntentCategory.CONFIRM
        if (matchesAny(text, DENY_WORDS) && text.split(" ").size <= 3) return IntentCategory.DENY
        if (matchesAny(text, SCREEN_KEYWORDS)) return IntentCategory.SCREEN_ANALYSIS
        if (matchesAny(text, NOTIFICATION_KEYWORDS)) return IntentCategory.NOTIFICATIONS
        if (matchesAny(text, COMMAND_KEYWORDS)) return IntentCategory.COMMAND
        if (matchesAny(text, SEARCH_KEYWORDS)) return IntentCategory.SEARCH
        if (text.length < 2) return IntentCategory.CLARIFICATION
        return IntentCategory.QUESTION
    }

    /**
     * Tries to handle local/system Android commands directly without waiting for the LLM.
     * Returns null when the input should be routed to PocketPal/Gemini AI reasoning.
     */
    fun tryHandleDirectCommand(
        rawInput: String,
        allowWebSearch: Boolean,
        lastOpenedApp: String = "",
    ): ActionResult? {
        val text = normalize(rawInput)

        // 1. Stop listening / mute voice command
        if (matchesAny(text, STOP_LISTENING_WORDS)) {
            return ActionResult(
                success = true,
                spokenResponse = "تمام، وقّفت الاستماع. اضغط الدائرة أو قول Hey NEGM لما تحتاجني.",
                intentCategory = IntentCategory.STOP_LISTENING,
                executedActionSummary = "تم إيقاف الاستماع",
                keepListening = false,
            )
        }

        // 2. Time & Date
        if (matchesAny(text, listOf("الساعة كام", "الساعه كام", "الوقت كام", "التاريخ كام", "النهارده كام", "what time", "what date"))) {
            val now = Date()
            val timeStr = SimpleDateFormat("hh:mm a", Locale("ar", "EG")).format(now)
            val dateStr = SimpleDateFormat("EEEE d MMMM yyyy", Locale("ar", "EG")).format(now)
            return ActionResult(
                success = true,
                spokenResponse = "الساعة دلوقتي $timeStr، والنهارده $dateStr.",
                intentCategory = IntentCategory.COMMAND,
                executedActionSummary = "عرض الوقت والتاريخ",
            )
        }

        // 3. Volume controls
        if (matchesAny(text, listOf("ارفع الصوت", "علي الصوت", "علّي الصوت", "زود الصوت", "volume up"))) {
            adjustVolume(AudioManager.ADJUST_RAISE)
            return ActionResult(
                success = true,
                spokenResponse = "حاضر، عليت الصوت.",
                intentCategory = IntentCategory.COMMAND,
                executedActionSummary = "رفع مستوى الصوت",
            )
        }
        if (matchesAny(text, listOf("خفض الصوت", "وطي الصوت", "وطّي الصوت", "قلل الصوت", "volume down"))) {
            adjustVolume(AudioManager.ADJUST_LOWER)
            return ActionResult(
                success = true,
                spokenResponse = "تمام، وطيت الصوت.",
                intentCategory = IntentCategory.COMMAND,
                executedActionSummary = "خفض مستوى الصوت",
            )
        }
        if (matchesAny(text, listOf("اكتم الصوت", "mute", "أوقف صوت الوسائط", "وقف الصوت", "اقفل الصوت", "وقف الموسيقى", "وقف الاغنية", "pause media"))) {
            pauseMediaPlayback()
            return ActionResult(
                success = true,
                spokenResponse = "تم إيقاف تشغيل الوسائط.",
                intentCategory = IntentCategory.COMMAND,
                executedActionSummary = "إيقاف الوسائط",
            )
        }

        // 4. Brightness control
        if (matchesAny(text, listOf("قلل الإضاءة", "قلل الاضاءة", "وطي الإضاءة", "خفض السطوع", "ارفع الإضاءة", "علي السطوع", "dim screen", "brightness"))) {
            val lower = text.contains("قلل") || text.contains("وطي") || text.contains("خفض") || text.contains("dim")
            val adjusted = adjustBrightness(if (lower) -45 else 45)
            return if (adjusted) {
                ActionResult(
                    success = true,
                    spokenResponse = if (lower) "قلّلت سطوع الشاشة." else "زوّدت سطوع الشاشة.",
                    intentCategory = IntentCategory.COMMAND,
                    executedActionSummary = "تعديل السطوع",
                )
            } else {
                openIntentSafe(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                ActionResult(
                    success = false,
                    spokenResponse = "محتاج صلاحية تعديل إعدادات النظام عشان أغيّر السطوع مباشرة، ففتحتلك إعدادات الشاشة.",
                    intentCategory = IntentCategory.COMMAND,
                    executedActionSummary = "فتح إعدادات الشاشة",
                )
            }
        }

        // 5. System navigation
        if (matchesAny(text, listOf("ارجع للرئيسية", "ارجع إلى الشاشة الرئيسية", "الشاشة الرئيسية", "روح الرئيسية", "go home", "home screen"))) {
            val usedA11y = screenUnderstanding.goHome()
            if (!usedA11y) {
                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                openIntentSafe(homeIntent)
            }
            return ActionResult(
                success = true,
                spokenResponse = "رجعتلك للشاشة الرئيسية.",
                intentCategory = IntentCategory.COMMAND,
                executedActionSummary = "الانتقال للرئيسية",
            )
        }
        if (matchesAny(text, listOf("ارجع", "رجوع", "الصفحة السابقة", "go back"))) {
            return if (screenUnderstanding.goBack()) {
                ActionResult(true, "رجعت خطوة لورا.", IntentCategory.COMMAND, "رجوع")
            } else {
                ActionResult(
                    false,
                    "الرجوع التلقائي محتاج تفعيل خدمة إمكانية الوصول لـ NEGM AI.",
                    IntentCategory.COMMAND,
                    "يتطلب Accessibility",
                )
            }
        }
        if (matchesAny(text, listOf("التطبيقات الأخيرة", "التطبيقات المفتوحة", "انتقل بين التطبيقات", "recents", "recent apps"))) {
            return if (screenUnderstanding.showRecents()) {
                ActionResult(true, "فتحتلك التطبيقات الأخيرة.", IntentCategory.COMMAND, "عرض الأخيرة")
            } else {
                ActionResult(
                    false,
                    "عرض التطبيقات الأخيرة محتاج تفعيل خدمة إمكانية الوصول لـ NEGM AI.",
                    IntentCategory.COMMAND,
                    "يتطلب Accessibility",
                )
            }
        }
        if (matchesAny(text, listOf("لوحة الإشعارات", "افتح الإشعارات", "نزل الإشعارات", "open notifications"))) {
            return if (screenUnderstanding.openNotificationsShade()) {
                ActionResult(true, "فتحتلك لوحة الإشعارات.", IntentCategory.COMMAND, "لوحة الإشعارات")
            } else {
                ActionResult(
                    false,
                    "فتح لوحة الإشعارات محتاج تفعيل خدمة إمكانية الوصول.",
                    IntentCategory.COMMAND,
                    "يتطلب Accessibility",
                )
            }
        }

        // 6. Read Notifications
        if (matchesAny(text, NOTIFICATION_KEYWORDS)) {
            if (!NegmNotificationListenerService.isConnected()) {
                return ActionResult(
                    success = false,
                    spokenResponse = "عشان أقرأ إشعاراتك، لازم الأول تفعّل صلاحية قارئ الإشعارات لـ NEGM AI من صفحة النظام.",
                    intentCategory = IntentCategory.NOTIFICATIONS,
                    executedActionSummary = "يتطلب Notification Listener",
                )
            }
            val list = NegmNotificationListenerService.instance?.readRecentNotifications(6).orEmpty()
            val summary = if (list.isEmpty()) {
                "مفيش إشعارات جديدة غير حساسة حالياً."
            } else {
                val lines = list.mapIndexed { idx, n ->
                    "${idx + 1}. ${n.title}: ${n.text}"
                }
                "آخر الإشعارات:\n${lines.joinToString("\n")}"
            }
            return ActionResult(
                success = true,
                spokenResponse = summary,
                intentCategory = IntentCategory.NOTIFICATIONS,
                executedActionSummary = "قراءة ${list.size} إشعار",
            )
        }

        // 7. Wi-Fi & Bluetooth panels (official Android 10+ compliant way)
        if (matchesAny(text, listOf("شغل الواي فاي", "افتح الواي فاي", "اقفل الواي فاي", "واي فاي", "wifi", "wi-fi"))) {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_WIFI)
            } else {
                Intent(Settings.ACTION_WIFI_SETTINGS)
            }
            val ok = openIntentSafe(intent)
            return ActionResult(
                success = ok,
                spokenResponse = "Android بيمنع تغيير الواي فاي سراً، ففتحتلك لوحة الواي فاي عشان تشغله أو تقفله بضغطة واحدة.",
                intentCategory = IntentCategory.COMMAND,
                executedActionSummary = "فتح لوحة الواي فاي",
            )
        }
        if (matchesAny(text, listOf("شغل البلوتوث", "افتح البلوتوث", "اقفل البلوتوث", "بلوتوث", "bluetooth"))) {
            val ok = openIntentSafe(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            return ActionResult(
                success = ok,
                spokenResponse = "فتحتلك إعدادات البلوتوث مباشرة.",
                intentCategory = IntentCategory.COMMAND,
                executedActionSummary = "فتح إعدادات البلوتوث",
            )
        }

        // 8. Alarm creation
        if (matchesAny(text, listOf("اضبط منبه", "اضبط منبهًا", "اعملي منبه", "منبه الساعة", "set alarm"))) {
            val hourMin = extractHourMinute(text)
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_MESSAGE, "منبه NEGM AI")
                if (hourMin != null) {
                    putExtra(AlarmClock.EXTRA_HOUR, hourMin.first)
                    putExtra(AlarmClock.EXTRA_MINUTES, hourMin.second)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                }
            }
            val ok = openIntentSafe(intent)
            val label = if (hourMin != null) {
                "الساعة ${hourMin.first}:${hourMin.second.toString().padStart(2, '0')}"
            } else {
                "الوقت اللي هتحدده"
            }
            return ActionResult(
                success = ok,
                spokenResponse = if (ok) "حاضر، فتحتلك المنبه على $label." else "تعذّر فتح تطبيق الساعة.",
                intentCategory = IntentCategory.COMMAND,
                executedActionSummary = "ضبط منبه",
            )
        }

        // 9. Sensitive Actions -> Confirmation Gate!
        if (matchesAny(text, listOf("اتصل ب", "كلم ", "اعمل مكالمة", "call "))) {
            val target = extractAfterPrefixes(text, listOf("اتصل بـ", "اتصل ب", "كلم", "اعمل مكالمة ل", "call"))
                .ifBlank { "الرقم المطلوب" }
            return ActionResult(
                success = true,
                spokenResponse = "ده إجراء حساس. متأكد إنك عايز تفتح الاتصال بـ $target؟ قول أيوه أو اضغط تأكيد.",
                intentCategory = IntentCategory.COMMAND,
                pendingConfirmation = PendingConfirmation(
                    id = UUID.randomUUID().toString(),
                    titleAr = "تأكيد إجراء مكالمة",
                    descriptionAr = "سيتم فتح تطبيق الهاتف للاتصال بـ: $target",
                    actionType = ACTION_DIAL,
                    targetLabel = target,
                    payload = target,
                ),
            )
        }
        if (matchesAny(text, listOf("ابعت رسالة", "ارسل رسالة", "بعت رسالة", "send message", "sms"))) {
            val target = extractAfterPrefixes(text, listOf("ابعت رسالة لـ", "ابعت رسالة ل", "ارسل رسالة ل", "send message to", "sms"))
                .ifBlank { "جهة الاتصال" }
            return ActionResult(
                success = true,
                spokenResponse = "ده إجراء حساس. تأكد إني أفتح تطبيق الرسائل لإرسال رسالة إلى $target؟",
                intentCategory = IntentCategory.COMMAND,
                pendingConfirmation = PendingConfirmation(
                    id = UUID.randomUUID().toString(),
                    titleAr = "تأكيد فتح الرسائل",
                    descriptionAr = "سيتم تجهيز رسالة نصية إلى: $target (الإرسال يتم بيدك داخل تطبيق الرسائل).",
                    actionType = ACTION_SMS,
                    targetLabel = target,
                    payload = target,
                ),
            )
        }
        if (matchesAny(text, listOf("احذف", "امسح الملف", "تحويل فلوس", "دفع", "انشر", "delete file", "transfer money"))) {
            return ActionResult(
                success = false,
                spokenResponse = "العمليات الحساسة زي الحذف أو المعاملات المالية أو النشر مش بأنفذها تلقائي لحماية خصوصيتك وأمانك.",
                intentCategory = IntentCategory.COMMAND,
                executedActionSummary = "حظر إجراء حساس",
            )
        }

        // 10. System Shortcuts: Settings, Camera, Gallery
        if (matchesAny(text, listOf("افتح الإعدادات", "افتح الاعدادات", "الإعدادات", "open settings"))) {
            val ok = openIntentSafe(Intent(Settings.ACTION_SETTINGS))
            return ActionResult(ok, if (ok) "حاضر، بفتح الإعدادات." else "مقدرتش أفتح الإعدادات.", IntentCategory.COMMAND, "فتح الإعدادات")
        }
        if (matchesAny(text, listOf("افتح الكاميرا", "الكاميرا", "صور", "open camera"))) {
            val ok = openIntentSafe(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            return ActionResult(ok, if (ok) "حاضر، بفتح الكاميرا." else "مقدرتش أفتح الكاميرا.", IntentCategory.COMMAND, "فتح الكاميرا")
        }
        if (matchesAny(text, listOf("افتح المعرض", "المعرض", "الصور", "open gallery", "photos"))) {
            val galleryIntent = Intent(Intent.ACTION_VIEW).apply {
                type = "image/*"
            }
            val ok = openIntentSafe(galleryIntent)
            return ActionResult(ok, if (ok) "حاضر، بفتح المعرض." else "مقدرتش أفتح المعرض.", IntentCategory.COMMAND, "فتح المعرض")
        }

        // 11. Click button on screen explicitly
        if (text.startsWith("اضغط ") || text.startsWith("دوس ")) {
            val label = text.removePrefix("اضغط ").removePrefix("دوس ").trim()
            if (label.isNotBlank()) {
                if (!screenUnderstanding.isServiceAvailable()) {
                    return ActionResult(
                        false,
                        "عشان أضغط على \"$label\" محتاج تفعيل خدمة إمكانية الوصول الأول.",
                        IntentCategory.COMMAND,
                        "يتطلب Accessibility",
                    )
                }
                val clicked = screenUnderstanding.clickByText(label)
                return ActionResult(
                    clicked,
                    if (clicked) "ضغطت على $label." else "ملقتش زر باسم $label على الشاشة الحالية.",
                    IntentCategory.COMMAND,
                    if (clicked) "نقر: $label" else "لم يُعثر على العنصر",
                )
            }
        }

        // 12. Open installed apps by Arabic/English alias or fuzzy label match
        if (text.startsWith("افتح ") || text.startsWith("شغل ") || text.startsWith("open ")) {
            val targetName = extractAfterPrefixes(text, listOf("افتح تطبيق", "افتح", "شغل", "open")).trim()
            if (targetName.isNotBlank()) {
                val launchResult = launchAppByName(targetName)
                if (launchResult != null) return launchResult
            }
        }

        // 13. Contextual search ("ابحث عن الذكاء الاصطناعي" -> YouTube or Web)
        if (text.startsWith("ابحث عن ") || text.startsWith("دور على ") || text.startsWith("search for ") || text.startsWith("search ")) {
            val query = extractAfterPrefixes(text, listOf("ابحث عن", "دور على", "search for", "search")).trim()
            if (query.isNotBlank()) {
                if (lastOpenedApp.contains("youtube", true) || lastOpenedApp.contains("يوتيوب")) {
                    val ytIntent = Intent(Intent.ACTION_SEARCH).apply {
                        setPackage("com.google.android.youtube")
                        putExtra("query", query)
                    }
                    if (openIntentSafe(ytIntent)) {
                        return ActionResult(
                            true,
                            "ببحثلك في يوتيوب عن $query.",
                            IntentCategory.SEARCH,
                            "بحث يوتيوب: $query",
                        )
                    }
                }
                if (allowWebSearch) {
                    val webIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}"),
                    )
                    val ok = openIntentSafe(webIntent)
                    return ActionResult(
                        ok,
                        if (ok) "فتحتلك البحث على الإنترنت عن $query." else "تعذّر فتح المتصفح.",
                        IntentCategory.SEARCH,
                        "بحث ويب: $query",
                    )
                } else {
                    return ActionResult(
                        true,
                        "البحث على الإنترنت متوقف حالياً للحفاظ على خصوصيتك. تقدر تفعّله من الإعدادات، أو تحب أجاوبك من النموذج المحلي؟",
                        IntentCategory.SEARCH,
                        "بانتظار موافقة البحث",
                    )
                }
            }
        }

        return null
    }

    fun executeConfirmedAction(confirmation: PendingConfirmation): ActionResult {
        return when (confirmation.actionType) {
            ACTION_DIAL -> {
                val rawPhone = confirmation.payload.filter { it.isDigit() || it == '+' }
                val uri = if (rawPhone.isNotBlank()) Uri.parse("tel:$rawPhone") else Uri.parse("tel:")
                val ok = openIntentSafe(Intent(Intent.ACTION_DIAL, uri))
                ActionResult(
                    ok,
                    if (ok) "فتحتلك شاشة الاتصال لـ ${confirmation.targetLabel}." else "تعذّر فتح تطبيق الهاتف.",
                    IntentCategory.COMMAND,
                    "فتح الاتصال",
                )
            }
            ACTION_SMS -> {
                val rawPhone = confirmation.payload.filter { it.isDigit() || it == '+' }
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$rawPhone"))
                val ok = openIntentSafe(intent)
                ActionResult(
                    ok,
                    if (ok) "فتحتلك تطبيق الرسائل لـ ${confirmation.targetLabel}." else "تعذّر فتح تطبيق الرسائل.",
                    IntentCategory.COMMAND,
                    "فتح الرسائل",
                )
            }
            else -> ActionResult(
                false,
                "نوع الإجراء غير مدعوم.",
                IntentCategory.COMMAND,
            )
        }
    }

    private fun launchAppByName(rawTarget: String): ActionResult? {
        val target = normalize(rawTarget)
        val pm = context.packageManager

        // 1. Check direct known alias map first
        val mappedPkg = appAliases.entries.firstOrNull { target.contains(it.key) }?.value
        if (mappedPkg != null) {
            val launchIntent = pm.getLaunchIntentForPackage(mappedPkg)
            if (launchIntent != null) {
                val ok = openIntentSafe(launchIntent)
                return ActionResult(
                    success = ok,
                    spokenResponse = if (ok) "حاضر، بفتح $rawTarget." else "مقدرتش أفتح $rawTarget.",
                    intentCategory = IntentCategory.COMMAND,
                    executedActionSummary = "فتح $rawTarget",
                )
            } else {
                return ActionResult(
                    success = false,
                    spokenResponse = "تطبيق $rawTarget مش مثبت على الهاتف ده.",
                    intentCategory = IntentCategory.COMMAND,
                    executedActionSummary = "تطبيق غير مثبت",
                )
            }
        }

        // 2. Fuzzy match against installed launcher apps discovered via <queries>
        val mainIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrDefault(emptyList())
        val match = resolved.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            label.contains(target) || target.contains(label)
        }
        if (match != null) {
            val pkg = match.activityInfo.packageName
            val label = match.loadLabel(pm).toString()
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null && openIntentSafe(launchIntent)) {
                return ActionResult(
                    success = true,
                    spokenResponse = "حاضر، بفتح $label.",
                    intentCategory = IntentCategory.COMMAND,
                    executedActionSummary = "فتح $label",
                )
            }
        }

        return ActionResult(
            success = false,
            spokenResponse = "ملقتش تطبيق باسم \"$rawTarget\" على هاتفك.",
            intentCategory = IntentCategory.COMMAND,
            executedActionSummary = "لم يُعثر على التطبيق",
        )
    }

    private fun openIntentSafe(intent: Intent): Boolean {
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun adjustVolume(direction: Int) {
        runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audio.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI,
            )
        }
    }

    private fun pauseMediaPlayback() {
        runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val down = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)
            val up = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE)
            audio.dispatchMediaKeyEvent(down)
            audio.dispatchMediaKeyEvent(up)
        }
    }

    private fun adjustBrightness(delta: Int): Boolean {
        if (!permissionManager.hasWriteSettingsPermission()) return false
        return runCatching {
            val resolver = context.contentResolver
            val current = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            val next = (current + delta).coerceIn(12, 255)
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, next)
            true
        }.getOrDefault(false)
    }

    internal fun extractHourMinute(text: String): Pair<Int, Int>? {
        val colonMatch = Regex("(\\d{1,2})[:.](\\d{2})").find(text)
        if (colonMatch != null) {
            val h = colonMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return null
            val m = colonMatch.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: return null
            return h to m
        }
        val singleMatch = Regex("\\b(\\d{1,2})\\b").find(text)
        if (singleMatch != null) {
            val rawHour = singleMatch.groupValues[1].toIntOrNull() ?: return null
            val isPm = text.contains("بالليل") || text.contains("مساء") || text.contains("العصر") || text.contains("الظهر")
            val adjustedHour = when {
                isPm && rawHour in 1..11 -> rawHour + 12
                else -> rawHour.coerceIn(0, 23)
            }
            return adjustedHour to 0
        }
        return null
    }

    private fun extractAfterPrefixes(text: String, prefixes: List<String>): String {
        for (prefix in prefixes) {
            val idx = text.indexOf(prefix)
            if (idx != -1) {
                return text.substring(idx + prefix.length).trim()
            }
        }
        return text
    }

    private fun matchesAny(text: String, keywords: List<String>): Boolean =
        keywords.any { text.contains(it) }

    private fun normalize(input: String): String =
        input.lowercase()
            .replace(Regex("[,،.!؟?]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    companion object {
        const val ACTION_DIAL = "dial"
        const val ACTION_SMS = "sms"

        private val STOP_LISTENING_WORDS = listOf(
            "وقف الاستماع",
            "أوقف الاستماع",
            "اقفل المايك",
            "اقفل الاستماع",
            "اسكت",
            "خلاص اسكت",
            "stop listening",
            "mute yourself",
        )

        private val CONFIRM_WORDS = listOf("أيوه", "ايوه", "أيوة", "ايوة", "نعم", "تمام", "نفذ", "نفّذ", "موافق", "yes", "confirm", "ok")
        private val DENY_WORDS = listOf("لا", "لأ", "الغي", "ألغي", "إلغاء", "الغاء", "بلاش", "no", "cancel")

        private val SCREEN_KEYWORDS = listOf(
            "اقرأ الشاشة",
            "اقرا الشاشة",
            "اشرح الشاشة",
            "اشرح لي الموجود هنا",
            "اشرحلي الصفحة",
            "اشرح لي الصفحة",
            "ايه اللي على الشاشة",
            "ما الذي يظهر أمامي",
            "أين أضغط",
            "فين اضغط",
            "لخص الصفحة",
            "لخّص الصفحة",
            "read screen",
            "what is on my screen",
            "explain this page",
        )

        private val NOTIFICATION_KEYWORDS = listOf(
            "اقرأ الإشعارات",
            "اقرا الاشعارات",
            "ايه الاشعارات",
            "إيه الإشعارات",
            "في إشعارات",
            "read notifications",
        )

        private val COMMAND_KEYWORDS = listOf(
            "افتح ",
            "شغل ",
            "ارجع",
            "ارفع الصوت",
            "علي الصوت",
            "وطي الصوت",
            "خفض الصوت",
            "اكتم",
            "الساعة كام",
            "اتصل ",
            "ابعت رسالة",
            "اضبط منبه",
            "قلل الإضاءة",
            "اضغط ",
            "open ",
            "call ",
            "volume ",
        )

        private val SEARCH_KEYWORDS = listOf("ابحث عن", "دور على", "search for", "search ")
    }
}
