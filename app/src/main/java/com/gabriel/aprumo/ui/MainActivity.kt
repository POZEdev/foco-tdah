package com.gabriel.aprumo.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.gabriel.aprumo.data.Store
import com.gabriel.aprumo.device.Device

/** Tela inicial do Android e casa de tudo: Agora, Dia, Apps, Avisos, Perfis e Fim de dia. */
class MainActivity : Activity() {
    lateinit var ui: Ui
    lateinit var store: Store
    val handler = Handler(Looper.getMainLooper())

    private lateinit var content: FrameLayout
    private lateinit var overlayHost: FrameLayout
    private lateinit var nav: LinearLayout
    private var screen = "agora"
    private var voiceCb: ((String) -> Unit)? = null

    /** Sequência do bom-dia à família: quem falta, em que posição está e quando foi aberta a última conversa. */
    var famQueue: List<com.gabriel.aprumo.domain.Contact> = emptyList()
    var famIdx = 0
    var famAt = 0L

    fun currentScreen(): String = screen

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = Ui(this)
        store = Store(this)
        Device.ensureChannels(this)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }

        val root = FrameLayout(this)
        root.setBackgroundColor(ui.bg)
        val shell = LinearLayout(this)
        shell.orientation = LinearLayout.VERTICAL
        content = FrameLayout(this)
        nav = LinearLayout(this)
        shell.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        shell.addView(nav, LinearLayout.LayoutParams(-1, -2))
        root.addView(shell, FrameLayout.LayoutParams(-1, -1))
        overlayHost = FrameLayout(this)
        overlayHost.setBackgroundColor(ui.bg)
        overlayHost.visibility = View.GONE
        overlayHost.isClickable = true
        root.addView(overlayHost, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        root.setOnApplyWindowInsetsListener { _, insets ->
            shell.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            overlayHost.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            insets
        }
        val f = android.content.IntentFilter()
        f.addAction(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED); f.addAction(Intent.ACTION_PACKAGE_CHANGED)
        f.addDataScheme("package")
        registerReceiver(object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context, i: Intent) { Device.invalidate() }
        }, f)
        // aquece a lista de apps e os ícones fora da tela, para a aba Apps abrir na hora
        Thread { try { for (ap in Device.listApps(this)) Device.icon(this, ap.pkg) } catch (e: Exception) { } }.start()
        show(intent?.getStringExtra("open") ?: "agora")
        handleExtras(intent)
    }

    /** Botões do aviso de tempo: "Fechar" encerra o app, "+5 min" pede mais tempo (com custo e limite). */
    private fun handleExtras(i: Intent?) {
        if (i == null) return
        val kill = i.getStringExtra("kill")
        if (kill != null) {
            i.removeExtra("kill")
            Gates.kill(this, kill)
            return
        }
        val ext = i.getStringExtra("extend")
        if (ext != null) {
            val label = i.getStringExtra("label") ?: ext
            i.removeExtra("extend")
            Gates.extend(this, ext, label)
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        closeOverlay()
        show(intent?.getStringExtra("open") ?: screen)
        handleExtras(intent)
    }

    override fun onResume() {
        super.onResume()
        if (overlayHost.visibility != View.VISIBLE) show(screen)
        FamilyFlow.onResume(this)
    }

    override fun onBackPressed() {
        if (overlayHost.visibility == View.VISIBLE) closeOverlay()
        else if (screen != "agora") show("agora")
    }

    fun toast(s: String) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }

    fun show(name: String) {
        screen = name
        content.removeAllViews()
        val body = when (name) {
            "dia" -> Screens.dia(this)
            "apps" -> AppsGrid.screen(this)
            "falar" -> Screens2.falar(this)
            "rotinas" -> Screens2.rotinas(this)
            "familia" -> Screens2.familia(this)
            "tempo" -> TempoScreens.tempo(this)
            "comparar" -> TempoScreens.comparar(this)
            "avisos" -> Screens.avisos(this)
            "perfis" -> Screens.perfis(this)
            "fimdia" -> Screens.fimDia(this)
            else -> Screens.agora(this)
        }
        val sv = ScrollView(this)
        sv.isFillViewport = true
        sv.addView(body)
        content.addView(sv, FrameLayout.LayoutParams(-1, -1))
        buildNav()
    }

    private fun buildNav() {
        nav.removeAllViews()
        nav.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(12))
        val bar = ui.row()
        bar.background = ui.shape(Color.parseColor("#F01C212E"), 34, ui.line)
        bar.setPadding(ui.dp(10), ui.dp(8), ui.dp(8), ui.dp(8))
        fun tab(label: String, key: String) {
            val active = screen == key || (key == "dia" && (screen == "rotinas" || screen == "familia")) || (key == "agora" && (screen == "tempo" || screen == "comparar"))
            val t = ui.text(label, 12f, if (active) ui.bg else ui.dim, true)
            t.gravity = Gravity.CENTER
            t.minHeight = ui.dp(52)
            if (active) t.background = ui.shape(ui.accent, 26)
            t.setOnClickListener { show(key) }
            bar.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        }
        tab("Agora", "agora")
        tab("Dia", "dia")
        tab("Apps", "apps")
        val mic = ui.text("Falar", 12f, if (screen == "falar") ui.bg else ui.ink, true)
        mic.gravity = Gravity.CENTER
        mic.background = if (screen == "falar") ui.shape(ui.ink, 26) else ui.shape(Color.parseColor("#14FFFFFF"), 26, Color.parseColor("#33FFFFFF"))
        mic.contentDescription = "Falar com o Aprumo"
        mic.setOnClickListener { show("falar") }
        bar.addView(mic, LinearLayout.LayoutParams(ui.dp(64), ui.dp(52)))
        nav.addView(bar, LinearLayout.LayoutParams(-1, -2))
    }

    // ---- sobreposições (pausas e captura) ----
    fun overlay(v: View) {
        handler.removeCallbacksAndMessages(null)
        overlayHost.removeAllViews()
        val sv = ScrollView(this)
        sv.isFillViewport = true
        sv.addView(v)
        overlayHost.addView(sv, FrameLayout.LayoutParams(-1, -1))
        overlayHost.visibility = View.VISIBLE
    }

    fun closeOverlay() {
        handler.removeCallbacksAndMessages(null)
        overlayHost.removeAllViews()
        overlayHost.visibility = View.GONE
    }

    // ---- voz e Claude ----
    fun startVoice(cb: (String) -> Unit) {
        voiceCb = cb
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale a ideia")
        try {
            startActivityForResult(i, 77)
        } catch (e: Exception) {
            toast("Este aparelho não tem reconhecimento de voz.")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 77 && resultCode == RESULT_OK) {
            val list = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val t = list?.firstOrNull()
            if (t != null) voiceCb?.invoke(t)
        }
    }

    /** Abre uma conversa nova no Claude com o texto já na caixa. Você só toca em enviar. */
    fun sendToClaude(text: String) {
        val i = Intent(Intent.ACTION_SEND)
        i.type = "text/plain"
        i.putExtra(Intent.EXTRA_TEXT, text)
        try {
            if (Device.has(this, "com.anthropic.claude")) {
                i.setPackage("com.anthropic.claude")
                startActivity(i)
            } else {
                startActivity(Intent.createChooser(i, "Enviar ideia"))
            }
        } catch (e: Exception) {
            try {
                i.setPackage(null)
                startActivity(Intent.createChooser(i, "Enviar ideia"))
            } catch (e2: Exception) {
                toast("Não consegui abrir o Claude.")
            }
        }
    }
}
