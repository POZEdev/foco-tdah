package com.gabriel.focotdah

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import android.widget.Toast

class FocusService : AccessibilityService() {

    private var prefs: Prefs? = null
    private var lastToast = 0L

    override fun onServiceConnected() {
        prefs = Prefs(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        val p = prefs ?: Prefs(this).also { prefs = it }
        if (!p.focusActive()) return

        if (shouldBlock(pkg, p)) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            val now = System.currentTimeMillis()
            if (now - lastToast > 3000) {
                lastToast = now
                Toast.makeText(this, "Modo foco ativo. Volte ao trabalho.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onInterrupt() {}

    private fun shouldBlock(pkg: String, p: Prefs): Boolean {
        // Sempre bloqueados no foco: impedem que você desative o bloqueio ou desinstale o app.
        if (pkg in ALWAYS_BLOCKED) return true
        if (pkg == packageName) return false
        if (pkg in SYSTEM_OK) return false
        if (pkg in p.allowed) return false
        if (pkg in launcherPackages()) return false
        if (pkg in keyboardPackages()) return false
        return true
    }

    private fun launcherPackages(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName }
            .toSet()
    }

    private fun keyboardPackages(): Set<String> {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        return imm.enabledInputMethodList.map { it.packageName }.toSet()
    }

    companion object {
        private val ALWAYS_BLOCKED = setOf(
            "com.android.settings",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            "com.samsung.android.packageinstaller"
        )

        private val SYSTEM_OK = setOf(
            "android",
            "com.android.systemui",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.incallui",
            "com.samsung.android.incallui",
            "com.samsung.android.app.telephonyui",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller"
        )
    }
}
