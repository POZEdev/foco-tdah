package com.gabriel.focotdah

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class FocusService : AccessibilityService() {

    private var prefs: Prefs? = null
    private val handler = Handler(Looper.getMainLooper())

    private var lastToast = 0L
    private var currentPkg: String? = null
    private var checkRunnable: Runnable? = null

    private var overlay: View? = null
    private var overlayPkg: String? = null
    private var overlayTimeout: Runnable? = null

    private var lastNotifKey = ""

    private val statusTick = object : Runnable {
        override fun run() {
            refreshNotification(false)
            handler.postDelayed(this, 15_000L)
        }
    }

    override fun onServiceConnected() {
        prefs = Prefs(this)
        refreshNotification(true)
        handler.removeCallbacks(statusTick)
        handler.post(statusTick)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    override fun onInterrupt() {}

    private fun cleanup() {
        handler.removeCallbacksAndMessages(null)
        checkRunnable = null
        dismissOverlay()
    }

    // ------------------------------------------------------------------
    // Eventos de janela
    // ------------------------------------------------------------------

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        val p = prefs ?: Prefs(this).also { prefs = it }

        if (shouldBlock(pkg, p)) {
            cancelCheck()
            dismissOverlay()
            currentPkg = null
            performGlobalAction(GLOBAL_ACTION_HOME)
            showBlockedToast(pkg, p)
            return
        }

        // Barra de status, teclado e telas do sistema não contam como "mudar de app".
        if (pkg in SYSTEM_OK || pkg in keyboardPackages()) return

        if (overlay != null && pkg != overlayPkg) dismissOverlay()

        if (pkg != currentPkg) {
            currentPkg = pkg
            cancelCheck()
            if (pkg in p.watched && !p.focusActive()) scheduleCheck(pkg, p)
        }
    }

    private fun shouldBlock(pkg: String, p: Prefs): Boolean {
        if (pkg == packageName) return false
        if (pkg in SYSTEM_OK) return false
        // Bloqueio temporário depois de "estou procrastinando" vale a qualquer hora.
        if (p.blockedUntil(pkg) > System.currentTimeMillis()) return true
        if (!p.focusActive()) return false
        // Durante o foco: impede desativar o bloqueio ou desinstalar o app.
        if (pkg in ALWAYS_BLOCKED) return true
        if (pkg in p.allowed) return false
        if (pkg in launcherPackages()) return false
        if (pkg in keyboardPackages()) return false
        return true
    }

    private fun showBlockedToast(pkg: String, p: Prefs) {
        val now = System.currentTimeMillis()
        if (now - lastToast < 3000) return
        lastToast = now
        val until = p.blockedUntil(pkg)
        val msg = if (until > now) {
            val min = ((until - now) / 60_000L) + 1
            "Bloqueado por mais " + min + " min. Esse tempo é da Maria Flor."
        } else {
            "Modo foco ativo. Volte ao trabalho."
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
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

    // ------------------------------------------------------------------
    // Perguntas de 3 em 3 minutos
    // ------------------------------------------------------------------

    private fun scheduleCheck(pkg: String, p: Prefs) {
        cancelCheck()
        val now = System.currentTimeMillis()
        val study = p.studyUntil(pkg)
        val delay = if (study > now) study - now else Prefs.CHECK_MS
        val r = Runnable { onCheckDue(pkg) }
        checkRunnable = r
        handler.postDelayed(r, delay)
    }

    private fun cancelCheck() {
        checkRunnable?.let { handler.removeCallbacks(it) }
        checkRunnable = null
    }

    private fun onCheckDue(pkg: String) {
        val p = prefs ?: return
        if (currentPkg != pkg || p.focusActive() || pkg !in p.watched) return
        val now = System.currentTimeMillis()
        if (p.studyUntil(pkg) > now || !isScreenOn()) {
            scheduleCheck(pkg, p)
            return
        }
        showOverlay(pkg)
    }

    private fun isScreenOn(): Boolean {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        return pm.isInteractive
    }

    private fun onStudying(pkg: String) {
        val p = prefs ?: return
        p.setStudy(pkg, System.currentTimeMillis() + Prefs.STUDY_MS)
        dismissOverlay()
        scheduleCheck(pkg, p)
    }

    private fun onProcrastinating(pkg: String) {
        val p = prefs ?: return
        p.setBlocked(pkg, System.currentTimeMillis() + Prefs.BLOCK_MS)
        dismissOverlay()
        cancelCheck()
        currentPkg = null
        performGlobalAction(GLOBAL_ACTION_HOME)
        lastToast = System.currentTimeMillis()
        Toast.makeText(this, "Bloqueado por 25 min. Respira e volta pro que importa.", Toast.LENGTH_LONG).show()
    }

    private fun onDismissed(pkg: String) {
        val p = prefs ?: return
        dismissOverlay()
        if (currentPkg == pkg) scheduleCheck(pkg, p)
    }

    private fun showOverlay(pkg: String) {
        dismissOverlay()
        val label = appLabel(pkg)

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER_HORIZONTAL
        card.setPadding(dp(22), dp(22), dp(22), dp(18))
        card.background = rounded(Color.WHITE, 24)

        val logo = ImageView(this)
        logo.setImageResource(R.drawable.logo_flor)
        card.addView(logo, LinearLayout.LayoutParams(dp(64), dp(64)))

        card.addView(
            makeText("Era pra você estar fazendo isso?", 20f, "#3E2723", true),
            topMargin(12)
        )
        card.addView(
            makeText("Faz uns minutos que você está no " + label + ". O que está acontecendo?", 15f, "#5D4037", false),
            topMargin(8)
        )
        card.addView(
            makeButton("Estou estudando / trabalhando a sério", "#2E7D32") { onStudying(pkg) },
            topMargin(16)
        )
        card.addView(
            makeButton("Estou procrastinando (bloquear 25 min)", "#C62828") { onProcrastinating(pkg) },
            topMargin(10)
        )
        card.addView(
            makeButton("Dispensar (perguntar de novo em 3 min)", "#757575") { onDismissed(pkg) },
            topMargin(10)
        )

        val root = FrameLayout(this)
        root.setBackgroundColor(Color.parseColor("#B3000000"))
        root.setPadding(dp(24), 0, dp(24), 0)
        root.addView(
            card,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )

        val params = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            wm.addView(root, params)
        } catch (e: Exception) {
            return
        }
        overlay = root
        overlayPkg = pkg

        // Segurança: se ninguém responder em 90 s, trata como "dispensar".
        val t = Runnable { onDismissed(pkg) }
        overlayTimeout = t
        handler.postDelayed(t, 90_000L)
    }

    private fun dismissOverlay() {
        overlayTimeout?.let { handler.removeCallbacks(it) }
        overlayTimeout = null
        val v = overlay ?: return
        overlay = null
        overlayPkg = null
        try {
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            wm.removeView(v)
        } catch (e: Exception) {
            // já removido
        }
    }

    private fun appLabel(pkg: String): String {
        return try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg
        }
    }

    // ------------------------------------------------------------------
    // Notificação de status
    // ------------------------------------------------------------------

    private fun refreshNotification(force: Boolean) {
        val p = prefs ?: Prefs(this).also { prefs = it }
        val key = p.sessionActive().toString() + "|" +
            (if (p.sessionActive()) p.sessionEnd else 0L).toString() + "|" +
            p.scheduleActive().toString() + "|" + p.endHour.toString()
        if (force || key != lastNotifKey) {
            lastNotifKey = key
            Notif.update(this, p)
        }
    }

    // ------------------------------------------------------------------
    // Utilidades de interface
    // ------------------------------------------------------------------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(radiusDp).toFloat()
        return g
    }

    private fun topMargin(top: Int): LinearLayout.LayoutParams {
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(top)
        return lp
    }

    private fun makeText(content: String, size: Float, colorHex: String, bold: Boolean): TextView {
        val tv = TextView(this)
        tv.text = content
        tv.textSize = size
        tv.setTextColor(Color.parseColor(colorHex))
        tv.gravity = Gravity.CENTER
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD)
        return tv
    }

    private fun makeButton(content: String, colorHex: String, onClick: () -> Unit): TextView {
        val tv = TextView(this)
        tv.text = content
        tv.textSize = 15f
        tv.setTextColor(Color.WHITE)
        tv.setTypeface(Typeface.DEFAULT_BOLD)
        tv.gravity = Gravity.CENTER
        tv.setPadding(dp(14), dp(14), dp(14), dp(14))
        tv.background = rounded(Color.parseColor(colorHex), 14)
        tv.isClickable = true
        tv.setOnClickListener { onClick() }
        return tv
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
