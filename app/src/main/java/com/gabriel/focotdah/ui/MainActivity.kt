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
    private lateinit var dock: android.widget.LinearLayout
    private var imeOpen = false
    private var currentView: View? = null
    private var voiceCallback: ((String) -> Unit)? = null
    private var contactCallback: ((String, String) -> Unit)? = null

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
        store.migrate69()
        store.migrate612()
        store.migrate630()
        // o Relógio (com o despertador) entra uma vez nos favoritos; sempre liberado
        if (!store.clockFav) {
            store.clockFav = true
            for (p in listOf("com.sec.android.app.clockpackage", "com.google.android.deskclock")) {
                if (packageManager.getLaunchIntentForPackage(p) != null) {
                    store.addQuick(com.gabriel.focotdah.domain.Quick("app", p, "", "Relógio"))
                    break
                }
            }
        }

        container = FrameLayout(this)
        dock = android.widget.LinearLayout(this)
        val shell = android.widget.LinearLayout(this)
        shell.orientation = android.widget.LinearLayout.VERTICAL
        shell.setBackgroundColor(Color.parseColor("#A60E1017"))
        shell.addView(container, android.widget.LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        shell.addView(dock, android.widget.LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(shell)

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
        shell.setOnApplyWindowInsetsListener { v, insets ->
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
                val open = ime.bottom > 0
                if (open != imeOpen) {
                    imeOpen = open
                    updateDock()
                }
            } else {
                top = insets.systemWindowInsetTop
                left = insets.systemWindowInsetLeft
                right = insets.systemWindowInsetRight
                bottom = insets.systemWindowInsetBottom
            }
            v.setPadding(left, maxOf(0, top - ui.dp(12)), right, bottom)
            insets
        }
        shell.requestApplyInsets()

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
    private val pager = listOf("home", "ideas", "wheel", "more")
    private var swX = 0f
    private var swY = 0f
    private var swOk = false

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            swX = e.rawX
            swY = e.rawY
            val top = stack.lastOrNull() ?: "home"
            // só troca de tela deslizando em cima do próprio menu de baixo (a roda e os grupos ficam livres)
            swOk = !top.startsWith("edit:") && inSwipeZone(e.rawY)
        }
        val handled = super.dispatchTouchEvent(e)
        if (e.actionMasked == MotionEvent.ACTION_UP && swOk) {
            val dx = e.rawX - swX
            val dy = e.rawY - swY
            if (abs(dx) > ui.dp(70) && abs(dy) < abs(dx) * 0.6f) swipe(dx < 0)
        }
        return handled
    }

    private fun inSwipeZone(rawY: Float): Boolean {
        if (dock.visibility != View.VISIBLE || dock.height == 0) return false
        val loc = IntArray(2)
        dock.getLocationOnScreen(loc)
        return rawY >= loc[1]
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
        val i = pager.indexOf(if (top == "apps") "wheel" else top)
        if (i >= 0) {
            val n = i + (if (left) 1 else -1)
            if (n in pager.indices) goTop(pager[n], left)
        } else if (!left) {
            back()
        }
    }

    /** Troca entre as telas principais (Hoje, Roda, Mais) sem empilhar. */
    private fun goTop(name0: String, forward: Boolean) {
        val name = if (name0 == "wheel") appsTarget() else name0
        stack.clear()
        stack.add("home")
        if (name != "home") stack.add(name)
        show(name, animate = true, forward = forward)
    }

    /** Apps abre no último modo escolhido: roda ou lista. */
    private fun appsTarget(): String =
        if (getSharedPreferences("ui615", MODE_PRIVATE).getBoolean("appsList", false)) "apps" else "wheel"

    fun setAppsList(on: Boolean) {
        getSharedPreferences("ui615", MODE_PRIVATE).edit().putBoolean("appsList", on).apply()
        goTop(appsTarget(), true)
    }

    override fun onResume() {
        super.onResume()
        com.gabriel.focotdah.device.Cover.hide(this)
        com.gabriel.focotdah.device.Floaters.hideAll(this)
        endSession()
        startTilt()
        com.gabriel.focotdah.device.EndDayAlarm.schedule(this)
        val top = stack.lastOrNull() ?: "home"
        // não reconstrói o formulário de edição, para não perder o que foi digitado
        if (!top.startsWith("edit:")) reload()
        FamilyFlow.onResume(this)
    }

    // ---------- efeito flutuante: o menu e o fundo acompanham a inclinação do aparelho ----------
    private var tiltX = 0f
    private var tiltOn = false
    private val tiltListener = object : android.hardware.SensorEventListener {
        override fun onSensorChanged(e: android.hardware.SensorEvent) {
            val nx = (-e.values[0] / 9.8f).coerceIn(-1f, 1f)
            tiltX += (nx - tiltX) * 0.06f
            dock.translationX = tiltX * ui.dp(6)
            container.translationX = -tiltX * ui.dp(3)
        }
        override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}
    }

    private fun startTilt() {
        if (tiltOn) return
        try {
            // quem desliga as animações do sistema também fica sem o efeito
            val scale = android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            if (scale == 0f) return
            val sm = getSystemService(android.content.Context.SENSOR_SERVICE) as android.hardware.SensorManager
            val acc = sm.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER) ?: return
            tiltOn = sm.registerListener(tiltListener, acc, android.hardware.SensorManager.SENSOR_DELAY_UI)
        } catch (e: Exception) { }
    }

    private fun stopTilt() {
        if (!tiltOn) return
        tiltOn = false
        try {
            (getSystemService(android.content.Context.SENSOR_SERVICE) as android.hardware.SensorManager).unregisterListener(tiltListener)
        } catch (e: Exception) { }
        dock.animate().translationX(0f).setDuration(200).start()
        container.animate().translationX(0f).setDuration(200).start()
    }

    override fun onPause() {
        stopTilt()
        super.onPause()
    }

    /** Voltou ao Foco: o app que estava em uso foi deixado, então o aviso de tempo perde o sentido. */
    private fun endSession() {
        store.closeGoal(System.currentTimeMillis())
        val app = store.sessionApp ?: return
        // o fim real é a última vez que o app estava na frente (e não a hora em que você voltou ao Foco)
        val nowMs = System.currentTimeMillis()
        val endMs = if (com.gabriel.focotdah.device.Watcher.accessOn(this)) minOf(nowMs, maxOf(store.sessionSeen, store.sessionStart) + 2_500L) else nowMs
        val minutes = ((endMs - store.sessionStart) / 60_000L).toInt().coerceAtLeast(0)
        // registra o uso (previsto x real) para os avisos rápidos que vêm depois
        if (store.sessionStart > 0L && minutes in 0..600) {
            val planned = if (store.sessionEnd > store.sessionStart) ((store.sessionEnd - store.sessionStart) / 60_000L).toInt() else 0
            store.logSession(app, planned, minutes, store.sessionStart)
        }
        Device.cancelTimeUp(this, app)
        com.gabriel.focotdah.device.Live.hide(this)
        store.sessionApp = null
        toast(app + ": " + (if (minutes < 1) "menos de 1 min" else minutes.toString() + " min") + ".")
    }

    /** Botão Início pressionado com o launcher já aberto: volta para a tela principal. */
    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        // trava forte do fim do tempo: o Foco cobre o app
        if (intent != null && intent.getStringExtra("open") == "timeup") {
            val pkg = intent.getStringExtra("pkg")
            val label = intent.getStringExtra("label") ?: "App"
            com.gabriel.focotdah.device.Cover.hide(this)
            stack.clear()
            stack.add("home")
            show("home", animate = false, forward = true)
            if (pkg != null) Dialogs.timeUp(this, pkg, label)
            return
        }
        // app aberto por fora do Foco: "Dizer o objetivo" abre a pergunta de sempre
        if (intent != null && intent.getStringExtra("open") == "purpose") {
            val pkg = intent.getStringExtra("pkg")
            com.gabriel.focotdah.device.Watcher.dismissAsk(this)
            stack.clear()
            stack.add("home")
            show("home", animate = false, forward = true)
            val app = if (pkg == null) null else Device.listApps(this).firstOrNull { it.pkg == pkg }
            if (app != null) {
                val g = com.gabriel.focotdah.data.Groups(store).of(app.pkg).base
                val t = Today(store)
                Dialogs.purpose(this, app, g, com.gabriel.focotdah.domain.Rules.isHidden(g, t.mode(), t.work()), store.limit(app.pkg))
            }
            return
        }
        // toque no aviso de fim de dia: abre a tela de fim de dia
        if (intent != null && intent.getStringExtra("open") == "endday") {
            stack.clear()
            stack.add("home")
            stack.add("endday")
            show("endday", animate = true, forward = true)
            return
        }
        // toque no aviso discreto do Foco: abre direto a central de avisos
        if (intent != null && intent.getStringExtra("open") == "notices") {
            stack.clear()
            stack.add("home")
            stack.add("more")
            stack.add("notices")
            show("notices", animate = true, forward = true)
            return
        }
        // aviso da pausa da água de hora em hora: abre o registro de água
        if (intent != null && intent.getStringExtra("open") == "water") {
            stack.clear()
            stack.add("home")
            show("home", animate = false, forward = true)
            WaterUi.show(this)
            return
        }
        // aviso do bom-dia (8h) ou da pausa da família: abre as conversas em sequência
        if (intent != null && intent.getStringExtra("open") == "family") {
            val who = (intent.getStringExtra("who") ?: "").split(",").filter { it.isNotEmpty() }
            stack.clear()
            stack.add("home")
            show("home", animate = false, forward = true)
            FamilyFlow.start(this, if (who.isEmpty()) com.gabriel.focotdah.domain.Family.MORNING else who, intent.getBooleanExtra("text", true))
            return
        }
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
        // ao mudar algo, a tela é refeita no mesmo lugar (não volta para o topo)
        val ys = ArrayList<Int>()
        currentView?.let { collectScroll(it, ys) }
        show(stack[stack.size - 1], animate = false, forward = true)
        val v = currentView ?: return
        if (ys.isEmpty() || ys.all { it == 0 }) return
        v.post { restoreScroll(v, ys, intArrayOf(0)) }
    }

    private fun collectScroll(v: android.view.View, out: ArrayList<Int>) {
        if (v is android.widget.ScrollView) out.add(v.scrollY)
        if (v is ViewGroup) for (k in 0 until v.childCount) collectScroll(v.getChildAt(k), out)
    }

    private fun restoreScroll(v: android.view.View, ys: List<Int>, idx: IntArray) {
        if (v is android.widget.ScrollView && idx[0] < ys.size) {
            v.scrollTo(0, ys[idx[0]])
            idx[0] += 1
        }
        if (v is ViewGroup) for (k in 0 until v.childCount) restoreScroll(v.getChildAt(k), ys, idx)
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

    /** Escolher um contato. Sem pedir acesso aos contatos: o Android libera só o escolhido. */
    fun pickContact(onPicked: (String, String) -> Unit) {
        contactCallback = onPicked
        try {
            startActivityForResult(Intent(Intent.ACTION_PICK, android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI), 78)
        } catch (e: Exception) {
            toast("Não deu para abrir os contatos.")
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
        val picked = data?.data
        if (requestCode == 78 && resultCode == RESULT_OK && picked != null) {
            try {
                val cols = arrayOf(
                    android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER
                )
                contentResolver.query(picked, cols, null, null, null)?.use { c ->
                    if (c.moveToFirst()) contactCallback?.invoke(c.getString(0) ?: "", c.getString(1) ?: "")
                }
            } catch (e: Exception) {
                toast("Não deu para ler o contato.")
            }
        }
    }

    /**
     * Botão do Claude no menu: abre liberado (sem pedir objetivo e sem a pausa do foco),
     * mas com o tempo contando; quando acaba, a trava do fim do tempo aparece como nos outros apps.
     */
    fun openClaudeGated() {
        val pkg = "com.anthropic.claude"
        val min = store.limit(pkg)?.takeIf { it > 0 } ?: 10
        store.sessionApp?.let { Device.cancelTimeUp(this, it) }
        Device.scheduleTimeUp(this, "Claude", min)
        store.sessionApp = "Claude"
        store.sessionStart = System.currentTimeMillis()
        store.sessionPkg = pkg
        store.sessionGoal = "Claude"
        store.sessionNext = null
        com.gabriel.focotdah.device.Live.show(this, pkg, "Claude", "Claude", min)
        Device.openClaude(this, store.claudeLink)
    }

    // ---------- assistente de voz ----------
    private var micCallback: ((Boolean) -> Unit)? = null

    /** Pede o microfone (uma vez) e avisa se foi liberado. */
    fun ensureMic(onResult: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT < 23 || checkSelfPermission("android.permission.RECORD_AUDIO") == PackageManager.PERMISSION_GRANTED) {
            onResult(true)
            return
        }
        micCallback = onResult
        requestPermissions(arrayOf("android.permission.RECORD_AUDIO"), 79)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 79) {
            val cb = micCallback
            micCallback = null
            cb?.invoke(grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED)
        }
    }

    /** Vai para uma tela pelo nome (usado pelo assistente de voz). */
    fun navigate(name: String) {
        when {
            name == "home" || name == "wheel" || name == "more" -> goTop(name, true)
            name == "notices" -> {
                stack.clear()
                stack.add("home")
                stack.add("more")
                stack.add("notices")
                show("notices", animate = true, forward = true)
            }
            else -> {
                stack.clear()
                stack.add("home")
                stack.add(name)
                show(name, animate = true, forward = true)
            }
        }
    }

    // ---------- menu fixo ----------
    /** Menu flutuante de baixo, igual em todas as telas. Some com o teclado e nos formulários. */
    private fun updateDock() {
        val top = stack.lastOrNull() ?: "home"
        com.gabriel.focotdah.device.Notif.badge(this, store.held().size)
        dock.removeAllViews()
        if (imeOpen || top.startsWith("edit:")) {
            dock.visibility = View.GONE
            return
        }
        dock.visibility = View.VISIBLE
        val land = ui.landscape()
        dock.setPadding(ui.dp(16), ui.dp(4), ui.dp(16), ui.dp(if (land) 4 else 10))
        val bar = ui.row()
        bar.background = ui.glass(30, strong = true)
        bar.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6))
        val section = when (top) {
            "home" -> 0
            "ideas" -> 1
            "wheel", "apps", "appsgroups" -> 3
            else -> 4
        }
        val icons = Icons(ui)
        fun tab(label: String, icon: String, index: Int, target: String) {
            val on = section == index
            val color = if (on) ui.dark else ui.dim
            val col = ui.column()
            col.gravity = android.view.Gravity.CENTER
            col.setPadding(ui.dp(2), ui.dp(7), ui.dp(2), ui.dp(7))
            if (on) col.background = ui.accentBg(22)
            val ip = android.widget.LinearLayout.LayoutParams(ui.dp(22), ui.dp(22))
            ip.gravity = android.view.Gravity.CENTER_HORIZONTAL
            col.addView(icons.view(icon, color), ip)
            val t = ui.text(label, 11f, color, on)
            t.gravity = android.view.Gravity.CENTER
            t.setSingleLine(true)
            col.addView(t, ui.lp(top = 2))
            ui.press(col)
            col.setOnClickListener {
                if ((stack.lastOrNull() ?: "home") != target) goTop(target, index >= section)
            }
            bar.addView(col, ui.lp(weight = 1f))
        }
        tab("Hoje", "home", 0, "home")
        tab("Ideias", "bulb", 1, "ideas")
        // assistente: sempre à mão, em qualquer tela (toque = voz, toque longo = texto)
        val ai = android.widget.FrameLayout(this)
        ai.background = ui.accentBg(30)
        ai.addView(icons.view("sparkle", ui.dark), android.widget.FrameLayout.LayoutParams(ui.dp(26), ui.dp(26), android.view.Gravity.CENTER))
        ui.press(ai)
        ai.setOnClickListener { AssistantSheet.show(this) }
        ai.setOnLongClickListener { AssistantSheet.show(this, true); true }
        val ap = android.widget.LinearLayout.LayoutParams(ui.dp(56), ui.dp(56))
        ap.setMargins(ui.dp(6), 0, ui.dp(6), 0)
        bar.addView(ai, ap)
        tab("Apps", "apps", 3, appsTarget())
        tab("Mais", "more", 4, "more")
        dock.addView(bar, android.widget.LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    // ---------- telas e transições ----------
    private fun create(name: String): Screen {
        return when {
            name == "apps" -> AppsListScreen(this)
            name == "appsgroups" -> AppsScreen(this)
            name == "more" -> MoreScreen(this)
            name == "notices" -> NoticesScreen(this)
            name == "endday" -> EndDayScreen(this)
            name == "wheel" -> WheelScreen(this)
            name == "tasks" -> TasksScreen(this)
            name == "week" -> WeekScreen(this)
            name == "ideas" -> IdeasScreen(this)
            name == "settings" -> SettingsScreen(this)
            name.startsWith("settings:") -> SettingsScreen(this, name.substring(9))
            name.startsWith("edit:") -> EditScreen(this, name.substring(5))
            else -> HomeScreen(this)
        }
    }

    private fun show(name: String, animate: Boolean, forward: Boolean) {
        updateDock()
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
        view.scaleX = 0.96f
        view.scaleY = 0.96f
        view.animate()
            .alpha(1f)
            .translationX(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(380)
            .setInterpolator(android.view.animation.OvershootInterpolator(0.8f))
            .start()
        old.animate()
            .alpha(0f)
            .translationX(-dir * shift)
            .scaleX(0.97f)
            .scaleY(0.97f)
            .setDuration(200)
            .withEndAction { container.removeView(old) }
            .start()
    }
}
