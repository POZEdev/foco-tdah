package com.gabriel.focotdah.ui

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.Toast
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.device.Device
import kotlin.math.abs

/**
 * Tela inicial do Android (launcher). Só cuida de navegar entre telas e das transições.
 * Cada tela está em seu próprio arquivo; para criar uma nova, registre o nome em create().
 */
class MainActivity : Activity(), Host {
    override val ui: Ui by lazy { Ui(this) }
    override val store: Store by lazy { Store(this) }
    override val activity: Activity get() = this

    private val stack = ArrayList<String>()
    private lateinit var container: FrameLayout
    private var currentView: View? = null
    private var voiceCallback: ((String) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                window.setBackgroundBlurRadius(70)
            } catch (e: Exception) { /* sem desfoque neste aparelho */ }
        }
        Device.ensureChannel(this)

        container = FrameLayout(this)
        container.setBackgroundColor(Color.parseColor("#A60E1017"))
        setContentView(container)

        // tela inteira: o vidro escuro passa por baixo das barras do sistema
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }
        container.setOnApplyWindowInsetsListener { v, insets ->
            var top = 0
            var bottom = 0
            var left = 0
            var right = 0
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                val ime = insets.getInsets(android.view.WindowInsets.Type.ime())
                top = bars.top
                left = bars.left
                right = bars.right
                bottom = maxOf(bars.bottom, ime.bottom)
            } else {
                top = insets.systemWindowInsetTop
                left = insets.systemWindowInsetLeft
                right = insets.systemWindowInsetRight
                bottom = insets.systemWindowInsetBottom
            }
            v.setPadding(left, maxOf(0, top - ui.dp(12)), right, bottom)
            insets
        }
        container.requestApplyInsets()

        stack.add("home")
        show("home", animate = false, forward = true)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
    }

    /** Girou o aparelho: reconstrói a tela atual sem perder onde você estava. */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val top = stack.lastOrNull() ?: "home"
        if (!top.startsWith("edit:")) reload()
        container.requestApplyInsets()
    }

    // ---------- deslizar para trocar de tela ----------
    private val pager = listOf("home", "wheel", "more")
    private var swX = 0f
    private var swY = 0f
    private var swOk = false

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            swX = e.rawX
            swY = e.rawY
            val top = stack.lastOrNull() ?: "home"
            swOk = !top.startsWith("edit:") && !swipeBlocked(container, e.rawX.toInt(), e.rawY.toInt())
        }
        val handled = super.dispatchTouchEvent(e)
        if (e.actionMasked == MotionEvent.ACTION_UP && swOk) {
            val dx = e.rawX - swX
            val dy = e.rawY - swY
            if (abs(dx) > ui.dp(110) && abs(dy) < abs(dx) * 0.5f) swipe(dx < 0)
        }
        return handled
    }

    /** Áreas que usam o gesto horizontal (a roda, listas que rolam de lado) não trocam de tela. */
    private fun swipeBlocked(v: View, x: Int, y: Int): Boolean {
        if (v.visibility != View.VISIBLE) return false
        if (v is SwipeGuard || v.tag == "noswipe") {
            val loc = IntArray(2)
            v.getLocationOnScreen(loc)
            val inside = x >= loc[0] && x <= loc[0] + v.width && y >= loc[1] && y <= loc[1] + v.height
            if (inside) {
                if (v is SwipeGuard) {
                    if (v.blocks(x, y)) return true
                } else {
                    return true
                }
            }
        }
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) if (swipeBlocked(v.getChildAt(i), x, y)) return true
        }
        return false
    }

    private fun swipe(left: Boolean) {
        val top = stack.lastOrNull() ?: return
        val i = pager.indexOf(top)
        if (i >= 0) {
            val n = i + (if (left) 1 else -1)
            if (n in pager.indices) goTop(pager[n], left)
        } else if (!left) {
            back()
        }
    }

    /** Troca entre as telas principais (Hoje, Roda, Mais) sem empilhar. */
    private fun goTop(name: String, forward: Boolean) {
        stack.clear()
        stack.add("home")
        if (name != "home") stack.add(name)
        show(name, animate = true, forward = forward)
    }

    override fun onResume() {
        super.onResume()
        endSession()
        val top = stack.lastOrNull() ?: "home"
        // não reconstrói o formulário de edição, para não perder o que foi digitado
        if (!top.startsWith("edit:")) reload()
    }

    /** Voltou ao Foco: o app que estava em uso foi deixado, então o aviso de tempo perde o sentido. */
    private fun endSession() {
        val app = store.sessionApp ?: return
        val minutes = ((System.currentTimeMillis() - store.sessionStart) / 60_000L).toInt()
        Device.cancelTimeUp(this, app)
        store.sessionApp = null
        toast(app + ": " + (if (minutes < 1) "menos de 1 min" else minutes.toString() + " min") + ".")
    }

    /** Botão Início pressionado com o launcher já aberto: volta para a tela principal. */
    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        val isHome = intent != null && intent.hasCategory(Intent.CATEGORY_HOME)
        if (isHome && stack.size > 1) {
            stack.clear()
            stack.add("home")
            show("home", animate = true, forward = false)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (stack.size > 1) back()
        // na tela principal, voltar não faz nada (é a tela inicial)
    }

    // ---------- Host ----------
    override fun open(screen: String) {
        stack.add(screen)
        show(screen, animate = true, forward = true)
    }

    override fun back() {
        if (stack.size <= 1) return
        stack.removeAt(stack.size - 1)
        show(stack[stack.size - 1], animate = true, forward = false)
    }

    override fun reload() {
        show(stack[stack.size - 1], animate = false, forward = true)
    }

    override fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun voice(onText: (String) -> Unit) {
        voiceCallback = onText
        try {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            startActivityForResult(i, 77)
        } catch (e: Exception) {
            toast("Reconhecimento de voz indisponível. Digite a ideia.")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 77 && resultCode == RESULT_OK && data != null) {
            val list = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val text = if (list != null && list.isNotEmpty()) list[0] else null
            if (text != null) voiceCallback?.invoke(text)
        }
    }

    // ---------- telas e transições ----------
    private fun create(name: String): Screen {
        return when {
            name == "apps" -> AppsScreen(this)
            name == "more" -> MoreScreen(this)
            name == "wheel" -> WheelScreen(this)
            name == "tasks" -> TasksScreen(this)
            name == "week" -> WeekScreen(this)
            name == "settings" -> SettingsScreen(this)
            name.startsWith("edit:") -> EditScreen(this, name.substring(5))
            else -> HomeScreen(this)
        }
    }

    private fun show(name: String, animate: Boolean, forward: Boolean) {
        val view = create(name).build(animate)
        val old = currentView

        // limpa restos de transições anteriores
        var i = container.childCount - 1
        while (i >= 0) {
            val c = container.getChildAt(i)
            if (c !== old) container.removeViewAt(i)
            i -= 1
        }

        container.addView(
            view,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        currentView = view

        if (old == null) return
        if (!animate) {
            container.removeView(old)
            return
        }

        val shift = ui.dp(36).toFloat()
        val dir = if (forward) 1f else -1f
        view.alpha = 0f
        view.translationX = dir * shift
        view.animate()
            .alpha(1f)
            .translationX(0f)
            .setDuration(280)
            .setInterpolator(DecelerateInterpolator())
            .start()
        old.animate()
            .alpha(0f)
            .translationX(-dir * shift)
            .setDuration(200)
            .withEndAction { container.removeView(old) }
            .start()
    }
}
