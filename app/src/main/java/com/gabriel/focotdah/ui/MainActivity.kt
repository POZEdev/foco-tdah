package com.gabriel.focotdah.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.device.AppInfo
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Defaults
import com.gabriel.focotdah.domain.DoneEntry
import com.gabriel.focotdah.domain.Entry
import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Mode
import com.gabriel.focotdah.domain.Planner
import com.gabriel.focotdah.domain.Postpone
import com.gabriel.focotdah.domain.Rules
import com.gabriel.focotdah.domain.Todo
import java.time.LocalDateTime
import java.time.ZoneId

/** Tela inicial (launcher). Duas telas: "Hoje" (principal, enxuta) e "Apps". */
class MainActivity : Activity() {
    private lateinit var store: Store
    private lateinit var root: LinearLayout
    private var screen = "home"
    private val zone: ZoneId = ZoneId.systemDefault()
    private val handler = Handler(Looper.getMainLooper())

    private val bg = Color.parseColor("#14161C")
    private val card = Color.parseColor("#20232D")
    private val accent = Color.parseColor("#F2A7C3")
    private val textMain = Color.parseColor("#F3F3F5")
    private val textDim = Color.parseColor("#A4A8B5")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        Device.ensureChannel(this)
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(bg)
        root.setPadding(dp(18), dp(40), dp(18), dp(18))
        setContentView(root)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        screen = "home"
        render()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (screen != "home") { screen = "home"; render() }
        // na tela inicial, voltar não faz nada (é a home)
    }

    // ---------- helpers de interface ----------
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun text(s: String, size: Float, color: Int = textMain, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(null, Typeface.BOLD)
        return t
    }

    private fun box(color: Int = card): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(16).toFloat()
        l.background = g
        l.setPadding(dp(16), dp(14), dp(16), dp(14))
        return l
    }

    private fun btn(label: String, filled: Boolean = false, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = label
        b.isAllCaps = false
        b.setTextColor(if (filled) Color.parseColor("#14161C") else textMain)
        val g = GradientDrawable()
        g.setColor(if (filled) accent else Color.parseColor("#2C3040"))
        g.cornerRadius = dp(22).toFloat()
        b.background = g
        b.setOnClickListener { onClick() }
        return b
    }

    private fun lp(w: Int = ViewGroup.LayoutParams.MATCH_PARENT, h: Int = ViewGroup.LayoutParams.WRAP_CONTENT, top: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h)
        p.topMargin = dp(top)
        return p
    }

    private fun row(): LinearLayout {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        return r
    }

    private fun weight(): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        p.marginEnd = dp(6)
        return p
    }

    // ---------- estado do dia ----------
    private fun now(): LocalDateTime = LocalDateTime.now(zone)

    private fun workTime(): Boolean = Rules.isWorkTime(now(), store.workStartHour, store.workEndHour)

    private fun babyActive(): Boolean = System.currentTimeMillis() < store.babyUntil

    private fun effective(): Mode = Rules.effectiveMode(store.mode, workTime(), babyActive())

    private fun dayState() = Planner.stateFrom(store.log(), store.skips(), now(), zone)

    private fun render() {
        root.removeAllViews()
        if (screen == "apps") renderApps() else renderHome()
    }

    // ---------- tela principal ----------
    private fun renderHome() {
        val n = now()
        val st = dayState()
        val ms = System.currentTimeMillis()
        val work = workTime()
        val todos = Defaults.todos()
        val queue = Planner.queue(todos, n, st, ms, work)

        val mode = effective()
        val top = row()
        top.addView(text(modeLine(mode), 14f, textDim), weight())
        top.addView(btn(if (babyActive()) "Bebê: ligado" else "Bebê", babyActive()) { toggleBaby() })
        root.addView(top, lp())

        val nowCard = box()
        if (queue.isEmpty()) {
            nowCard.addView(text("Agora", 13f, textDim))
            nowCard.addView(text("Nada pendente. Está tudo certo.", 20f, textMain, true), lp(top = 6))
            nowCard.addView(text("Se quiser, aproveite a Maria Flor.", 14f, textDim), lp(top = 4))
        } else {
            val t = queue[0]
            nowCard.addView(text("Agora · ${t.minutes} min", 13f, textDim))
            nowCard.addView(text(t.title, 22f, textMain, true), lp(top = 6))
            nowCard.addView(text("Primeiro passo: ${t.firstStep}", 15f, accent), lp(top = 8))
            val r = row()
            r.addView(btn("Começar", true) { startTodo(t) }, weight())
            r.addView(btn("Feito") { finishTodo(t) }, weight())
            r.addView(btn("Remarcar") { postponeTodo(t) }, weight())
            nowCard.addView(r, lp(top = 12))
        }
        root.addView(nowCard, lp(top = 16))

        if (queue.size > 1) {
            val next = box()
            next.addView(text("Depois", 13f, textDim))
            for (t in queue.drop(1).take(2)) {
                next.addView(text("• ${t.title} (${t.minutes} min)", 15f, textMain), lp(top = 6))
            }
            root.addView(next, lp(top = 10))
        }

        val spacer = View(this)
        root.addView(spacer, LinearLayout.LayoutParams(0, 0, 1f))

        val bottom = row()
        bottom.addView(btn("Ideia") { ideaDialog() }, weight())
        bottom.addView(btn("Claude") { Device.openClaude(this) }, weight())
        bottom.addView(btn("Modo") { modeDialog() }, weight())
        bottom.addView(btn("Apps", true) { screen = "apps"; render() }, weight())
        root.addView(bottom, lp())
    }

    private fun modeLine(effective: Mode): String {
        val base = when {
            babyActive() -> "Pausa do bebê: tudo liberado"
            else -> "Modo: ${store.mode.label}" + if (store.mode == Mode.AUTO) " (agora: ${effective.label})" else ""
        }
        return base
    }

    private fun toggleBaby() {
        if (babyActive()) {
            store.babyUntil = 0L
        } else {
            store.babyUntil = System.currentTimeMillis() + 2 * 60 * 60_000L
            Toast.makeText(this, "Bebê primeiro. Tudo liberado por 2 horas, sem culpa.", Toast.LENGTH_LONG).show()
        }
        render()
    }

    private fun startTodo(t: Todo) {
        Device.scheduleTimeUp(this, t.title, t.minutes)
        Toast.makeText(this, "${t.minutes} min. Eu aviso quando acabar.", Toast.LENGTH_LONG).show()
    }

    private fun finishTodo(t: Todo) {
        store.addDone(DoneEntry(t.id, System.currentTimeMillis(), t.minutes))
        Toast.makeText(this, "Feito. Bom trabalho.", Toast.LENGTH_SHORT).show()
        render()
    }

    private fun postponeTodo(t: Todo) {
        val labels = arrayOf("Mais tarde hoje", "Amanhã", "Daqui a 2 dias")
        AlertDialog.Builder(this)
            .setTitle("Remarcar sem culpa")
            .setItems(labels) { _, which ->
                val p = when (which) { 0 -> Postpone.LATER; 1 -> Postpone.TOMORROW; else -> Postpone.OTHER_DAY }
                store.setSkip(t.id, Planner.skipUntil(p, now(), zone))
                render()
            }
            .show()
    }

    private fun modeDialog() {
        val modes = arrayOf(Mode.AUTO, Mode.FOCUS, Mode.FREE)
        val labels = arrayOf(
            "Automático (foco no trabalho, livre fora)",
            "Foco (esconde o que distrai)",
            "Livre (com um pouco de fricção)"
        )
        AlertDialog.Builder(this)
            .setTitle("Modo")
            .setItems(labels) { _, which -> store.mode = modes[which]; render() }
            .show()
    }

    private fun ideaDialog() {
        val et = EditText(this)
        et.hint = "Anote e volte ao que fazia"
        et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        val count = store.ideas().size
        AlertDialog.Builder(this)
            .setTitle("Ideia ($count guardadas)")
            .setView(et)
            .setPositiveButton("Guardar") { _, _ ->
                val s = et.text.toString().trim()
                if (s.isNotEmpty()) {
                    store.addIdea(s, System.currentTimeMillis())
                    Toast.makeText(this, "Guardado. Volte ao que fazia.", Toast.LENGTH_SHORT).show()
                }
            }
            .setNeutralButton("Enviar ao Claude") { _, _ ->
                val all = store.ideas().joinToString("\n") { "- " + it.second }
                if (all.isEmpty()) {
                    Toast.makeText(this, "Nenhuma ideia guardada ainda.", Toast.LENGTH_SHORT).show()
                } else {
                    Device.shareText(this, "Minhas ideias da semana:\n$all")
                }
            }
            .setNegativeButton("Fechar", null)
            .show()
    }

    // ---------- tela de apps ----------
    private var apps: List<AppInfo> = emptyList()
    private var filter = ""

    private fun groupOf(pkg: String): Group = store.groupOverride(pkg) ?: Rules.classify(pkg)

    private fun renderApps() {
        if (apps.isEmpty()) apps = Device.listApps(this)
        val head = row()
        head.addView(btn("‹ Hoje") { screen = "home"; render() }, weight())
        head.addView(text(modeLine(effective()), 13f, textDim), weight())
        root.addView(head, lp())

        val search = EditText(this)
        search.hint = "Buscar app"
        search.setHintTextColor(textDim)
        search.setTextColor(textMain)
        search.setSingleLine(true)
        search.setText(filter)
        root.addView(search, lp(top = 8))

        val sv = ScrollView(this)
        val list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        sv.addView(list)
        root.addView(sv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        fun fill() {
            list.removeAllViews()
            val mode = effective()
            val work = workTime()
            val q = filter.trim().lowercase()
            for (g in Group.values()) {
                val hidden = Rules.isHidden(g, mode, work)
                val items = apps.filter { groupOf(it.pkg) == g && (q.isEmpty() || it.label.lowercase().contains(q)) }
                if (items.isEmpty()) continue
                if (hidden && q.isEmpty()) {
                    list.addView(text("${g.label}: escondido no modo atual (${items.size})", 13f, textDim), lp(top = 14))
                    continue
                }
                list.addView(text(g.label, 13f, accent, true), lp(top = 14))
                for (a in items) {
                    val t = text(a.label, 18f, if (hidden) textDim else textMain)
                    t.setPadding(0, dp(10), 0, dp(10))
                    t.setOnClickListener { openApp(a, g) }
                    t.setOnLongClickListener { changeGroup(a); true }
                    list.addView(t, lp())
                }
            }
        }
        fill()

        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { filter = s?.toString() ?: ""; fill() }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })
        root.addView(text("Toque longo em um app para mudar o grupo.", 12f, textDim), lp(top = 6))
    }

    private fun openApp(a: AppInfo, g: Group) {
        val mode = effective()
        val hiddenNow = Rules.isHidden(g, mode, workTime())
        when (Rules.entry(g)) {
            Entry.DIRECT -> Device.launch(this, a.pkg)
            Entry.DIRECT_WITH_LIMIT -> {
                val min = Rules.commLimitMinutes(workTime())
                Device.scheduleTimeUp(this, a.label, min)
                Toast.makeText(this, "${a.label}: aviso em $min min.", Toast.LENGTH_SHORT).show()
                Device.launch(this, a.pkg)
            }
            Entry.PURPOSE -> purposeDialog(a, g, hiddenNow)
        }
    }

    private fun purposeDialog(a: AppInfo, g: Group, hidden: Boolean) {
        val et = EditText(this)
        et.hint = "Para que você vai abrir? (1 frase)"
        et.setSingleLine(true)
        val wait = Rules.purposeDelaySeconds(g)
        val dlg = AlertDialog.Builder(this)
            .setTitle(a.label)
            .setMessage(if (hidden) "Você está em modo foco. Vale mesmo abrir agora?" else "Antes de abrir:")
            .setView(et)
            .setPositiveButton("Abrir 10 min", null)
            .setNeutralButton("Abrir 20 min", null)
            .setNegativeButton("Voltar", null)
            .create()
        dlg.show()
        val b10 = dlg.getButton(AlertDialog.BUTTON_POSITIVE)
        val b20 = dlg.getButton(AlertDialog.BUTTON_NEUTRAL)
        b10.isEnabled = false
        b20.isEnabled = false
        fun go(min: Int) {
            if (et.text.toString().trim().isEmpty()) {
                Toast.makeText(this, "Escreva o propósito primeiro.", Toast.LENGTH_SHORT).show()
                return
            }
            Device.scheduleTimeUp(this, a.label, min)
            dlg.dismiss()
            Device.launch(this, a.pkg)
        }
        b10.setOnClickListener { go(10) }
        b20.setOnClickListener { go(20) }
        var left = wait
        val tick = object : Runnable {
            override fun run() {
                if (!dlg.isShowing) return
                if (left > 0) {
                    dlg.setMessage("Respire. Libera em $left s.")
                    left -= 1
                    handler.postDelayed(this, 1000)
                } else {
                    dlg.setMessage("Escreva o propósito e escolha o tempo.")
                    b10.isEnabled = true
                    b20.isEnabled = true
                }
            }
        }
        tick.run()
    }

    private fun changeGroup(a: AppInfo) {
        val groups = Group.values()
        val labels = Array(groups.size) { groups[it].label + " · " + groups[it].hint }
        AlertDialog.Builder(this)
            .setTitle("Grupo de ${a.label}")
            .setItems(labels) { _, which -> store.setGroup(a.pkg, groups[which]); render() }
            .show()
    }
}
