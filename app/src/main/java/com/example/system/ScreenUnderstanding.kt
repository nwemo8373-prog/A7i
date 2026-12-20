package com.example.system

import android.accessibilityservice.AccessibilityService
import com.example.model.ScreenSnapshot

class ScreenUnderstanding {

    fun isServiceAvailable(): Boolean = NegmAccessibilityService.isConnected()

    fun captureSnapshot(): ScreenSnapshot? {
        return NegmAccessibilityService.instance?.captureCurrentScreen()
    }

    fun buildAnalysisPrompt(userRequest: String, snapshot: ScreenSnapshot): String {
        return buildString {
            appendLine("طلب المستخدم بخصوص الشاشة المفتوحة الآن: $userRequest")
            appendLine("بيانات الشاشة المتاحة (بعد حجب كلمات المرور والتطبيقات الحساسة):")
            appendLine(snapshot.toSummaryText())
            appendLine("اشرح للمستخدم بالعربية المصرية الواضحة وبإيجاز ما يظهر أمامه وأين يضغط إن سأل.")
        }
    }

    fun goHome(): Boolean =
        NegmAccessibilityService.instance?.performGlobalNavigation(
            AccessibilityService.GLOBAL_ACTION_HOME,
        ) ?: false

    fun goBack(): Boolean =
        NegmAccessibilityService.instance?.performGlobalNavigation(
            AccessibilityService.GLOBAL_ACTION_BACK,
        ) ?: false

    fun showRecents(): Boolean =
        NegmAccessibilityService.instance?.performGlobalNavigation(
            AccessibilityService.GLOBAL_ACTION_RECENTS,
        ) ?: false

    fun openNotificationsShade(): Boolean =
        NegmAccessibilityService.instance?.performGlobalNavigation(
            AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS,
        ) ?: false

    fun clickByText(label: String): Boolean =
        NegmAccessibilityService.instance?.clickElementByLabel(label) ?: false
}
