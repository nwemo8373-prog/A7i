package com.example.system

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.model.ScreenElement
import com.example.model.ScreenSnapshot

/**
 * User-enabled AccessibilityService providing explicit on-demand Screen Understanding
 * and simple navigation actions (Back, Home, Recents, Notifications, Click button by label).
 *
 * Privacy guardrails: Never reads password fields, masked inputs, or known banking/wallet apps.
 */
class NegmAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Strictly on-demand reading when requested by the user; no passive logging.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun captureCurrentScreen(): ScreenSnapshot {
        val root = rootInActiveWindow ?: return ScreenSnapshot(
            packageName = "",
            appLabel = "",
            isBlockedForPrivacy = false,
            privacyReason = "مفيش نافذة نشطة حالياً للقراءة.",
        )

        val pkg = root.packageName?.toString().orEmpty()
        if (isSensitivePackage(pkg)) {
            return ScreenSnapshot(
                packageName = pkg,
                appLabel = resolveAppLabel(pkg),
                isBlockedForPrivacy = true,
                privacyReason = "لحمايتك، مش باقرأ محتوى التطبيقات البنكية أو المحافظ أو شاشات الحماية وكلمات المرور.",
            )
        }

        val collected = mutableListOf<ScreenElement>()
        traverseNode(root, collected, depth = 0, maxNodes = 80)

        return ScreenSnapshot(
            packageName = pkg,
            appLabel = resolveAppLabel(pkg),
            isBlockedForPrivacy = false,
            elements = collected,
        )
    }

    fun performGlobalNavigation(actionId: Int): Boolean {
        return runCatching { performGlobalAction(actionId) }.getOrDefault(false)
    }

    fun clickElementByLabel(query: String): Boolean {
        val normalizedQuery = query.trim().lowercase()
        if (normalizedQuery.isBlank()) return false
        val root = rootInActiveWindow ?: return false
        val pkg = root.packageName?.toString().orEmpty()
        if (isSensitivePackage(pkg)) return false
        return findAndClick(root, normalizedQuery)
    }

    private fun traverseNode(
        node: AccessibilityNodeInfo?,
        out: MutableList<ScreenElement>,
        depth: Int,
        maxNodes: Int,
    ) {
        if (node == null || depth > 14 || out.size >= maxNodes) return
        val isPassword = node.isPassword
        if (!isPassword) {
            val txt = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            if (txt.isNotBlank() || desc.isNotBlank()) {
                out.add(
                    ScreenElement(
                        text = txt,
                        contentDescription = desc,
                        className = node.className?.toString().orEmpty(),
                        isClickable = node.isClickable,
                        isEditable = node.isEditable,
                        isPasswordProtected = false,
                    ),
                )
            }
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxNodes) break
            traverseNode(node.getChild(i), out, depth + 1, maxNodes)
        }
    }

    private fun findAndClick(node: AccessibilityNodeInfo, query: String): Boolean {
        if (node.isPassword) return false
        val txt = node.text?.toString()?.lowercase().orEmpty()
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        if ((txt.contains(query) || desc.contains(query)) && node.isClickable) {
            return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (findAndClick(child, query)) return true
        }
        return false
    }

    private fun resolveAppLabel(pkg: String): String {
        if (pkg.isBlank()) return ""
        return runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg)
    }

    companion object {
        @Volatile
        var instance: NegmAccessibilityService? = null
            private set

        private val SENSITIVE_PACKAGE_KEYWORDS = listOf(
            "bank",
            "pay",
            "wallet",
            "paypal",
            "instapay",
            "vodafonecash",
            "fawry",
            "cib",
            "nbe",
            "qnb",
            "banquemisr",
            "authenticator",
            "bitwarden",
            "lastpass",
            "1password",
            "keepass",
            "keystore",
            "biometric",
            "lockscreen",
        )

        fun isConnected(): Boolean = instance != null

        internal fun isSensitivePackage(packageName: String): Boolean {
            val lower = packageName.lowercase()
            return SENSITIVE_PACKAGE_KEYWORDS.any { lower.contains(it) }
        }
    }
}
