package com.example.system

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.model.PermissionItemStatus

class PermissionManager(private val context: Context) {

    fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun hasOverlayPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(context) else true

    fun hasWriteSettingsPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.System.canWrite(context) else true

    fun isBatteryOptimizationIgnored(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm.isIgnoringBatteryOptimizations(context.packageName)
        } else {
            true
        }
    }

    fun isAccessibilityEnabled(): Boolean {
        val expected = ComponentName(context, NegmAccessibilityService::class.java).flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return NegmAccessibilityService.isConnected()
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val component = splitter.next()
            if (component.equals(expected, ignoreCase = true)) return true
        }
        return NegmAccessibilityService.isConnected()
    }

    fun isNotificationListenerEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners",
        ) ?: return NegmNotificationListenerService.isConnected()
        return enabled.contains(context.packageName) || NegmNotificationListenerService.isConnected()
    }

    fun isDefaultAssistantRoleHeld(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            roleManager?.isRoleHeld(RoleManager.ROLE_ASSISTANT) ?: false
        } else {
            val setting = Settings.Secure.getString(context.contentResolver, "assistant")
            setting?.contains(context.packageName) == true
        }
    }

    fun buildAllStatuses(): List<PermissionItemStatus> = listOf(
        PermissionItemStatus(
            key = KEY_MIC,
            titleAr = "الميكروفون (Record Audio)",
            descriptionAr = "مطلوب للاستماع لأوامرك الصوتية واكتشاف كلمة Hey NEGM.",
            isGranted = hasMicrophonePermission(),
            isRequired = true,
        ),
        PermissionItemStatus(
            key = KEY_NOTIF,
            titleAr = "الإشعارات",
            descriptionAr = "لعرض مؤشر الميكروفون الواضح أثناء تشغيل خدمة الاستماع في الخلفية.",
            isGranted = hasNotificationPermission(),
            isRequired = true,
        ),
        PermissionItemStatus(
            key = KEY_ACCESSIBILITY,
            titleAr = "خدمة إمكانية الوصول (قراءة الشاشة)",
            descriptionAr = "لقراءة النصوص والأزرار الظاهرة عند طلبك وتنفيذ التنقل (بدون كلمات مرور أو تطبيقات بنكية).",
            isGranted = isAccessibilityEnabled(),
            isRequired = false,
            restrictionNoteAr = "تفعيل يدوي من إعدادات Android → إمكانية الوصول.",
        ),
        PermissionItemStatus(
            key = KEY_ASSISTANT_ROLE,
            titleAr = "المساعد الافتراضي (ROLE_ASSISTANT)",
            descriptionAr = "يسمح باستدعاء NEGM AI من إيماءة أو زر المساعد بدلاً من Google Assistant.",
            isGranted = isDefaultAssistantRoleHeld(),
            isRequired = false,
            restrictionNoteAr = "يعتمد دعم الدور على إصدار Android وواجهة الشركة المصنّعة.",
        ),
        PermissionItemStatus(
            key = KEY_NOTIF_LISTENER,
            titleAr = "قارئ الإشعارات",
            descriptionAr = "اختياري: يتيح لك قول \"اقرأ الإشعارات\" مع تجاهل أكواد التحقق OTP.",
            isGranted = isNotificationListenerEnabled(),
            isRequired = false,
        ),
        PermissionItemStatus(
            key = KEY_OVERLAY,
            titleAr = "العرض فوق التطبيقات الأخرى",
            descriptionAr = "لإظهار نافذة NEGM AI العائمة الصغيرة فوق أي تطبيق مفتوح.",
            isGranted = hasOverlayPermission(),
            isRequired = false,
        ),
        PermissionItemStatus(
            key = KEY_BATTERY,
            titleAr = "استثناء تحسين البطارية",
            descriptionAr = "يساعد في منع إيقاف خدمة Hey NEGM في الخلفية (تظل قيود المصنّعين مثل Xiaomi/Samsung سارية).",
            isGranted = isBatteryOptimizationIgnored(),
            isRequired = false,
        ),
        PermissionItemStatus(
            key = KEY_WRITE_SETTINGS,
            titleAr = "تعديل سطوع الشاشة وإعدادات النظام",
            descriptionAr = "مطلوب لأوامر مثل \"قلّل الإضاءة\" أو \"ارفع السطوع\".",
            isGranted = hasWriteSettingsPermission(),
            isRequired = false,
        ),
    )

    fun createRoleAssistantIntent(): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) &&
                !rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)
            ) {
                rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
            } else {
                Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
            }
        } else {
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
        }
    }

    fun openSystemSettingFor(key: String) {
        val intent = when (key) {
            KEY_ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            KEY_NOTIF_LISTENER -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            KEY_ASSISTANT_ROLE -> createRoleAssistantIntent() ?: Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
            KEY_OVERLAY -> Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            )
            KEY_BATTERY -> Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}"),
            )
            KEY_WRITE_SETTINGS -> Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            )
            KEY_NOTIF -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            else -> Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            )
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    companion object {
        const val KEY_MIC = "mic"
        const val KEY_NOTIF = "notif"
        const val KEY_ACCESSIBILITY = "accessibility"
        const val KEY_ASSISTANT_ROLE = "assistant_role"
        const val KEY_NOTIF_LISTENER = "notif_listener"
        const val KEY_OVERLAY = "overlay"
        const val KEY_BATTERY = "battery"
        const val KEY_WRITE_SETTINGS = "write_settings"
    }
}
