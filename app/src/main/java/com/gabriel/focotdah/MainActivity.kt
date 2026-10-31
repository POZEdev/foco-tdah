package com.gabriel.focotdah

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var statusView: TextView
    private lateinit var serviceBtn: Button
    private lateinit var endBtn: Button
    private lateinit var scheduleCheck: CheckBox
    private lateinit var startEdit: EditText
    private lateinit var endEdit: EditText
    private lateinit var pinEdit: EditText

    // Controles que ficam travados enquanto o foco está ativo.
    private val lockable = mutableListOf<View>()
    private val appChecks = mutableListOf<Pair<String, CheckBox>>()
    private val watchedChecks = mutableListOf<Pair<String, CheckBox>>()

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(40))
        }
        scroll.addView(col)
        setContentView(scroll)

        // ---- Cabeçalho com a logo ----
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = ImageView(this).apply { setImageResource(R.drawable.logo_flor) }
        header.addView(logo, LinearLayout.LayoutParams(dp(72), dp(72)))
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), 0, 0, 0)
        }
        titles.addView(label("Foco Maria Flor", 26f, true))
        titles.addView(label("Foco pra estar presente e ser o melhor pai.", 13f, false))
        header.addView(titles)
        col.addView(header)

        statusView = label("", 18f, true)
        col.addView(statusView, lp(18))

        serviceBtn = Button(this).apply {
            text = "Ativar bloqueio (Acessibilidade)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        col.addView(serviceBtn, lp())
        col.addView(
            label(
                "Se o Android não deixar ativar: Configurações > Apps > Foco Maria Flor > menu ⋮ > " +
                    "Permitir configurações restritas. Depois vá em Acessibilidade > Apps instalados > Foco Maria Flor.",
                13f, false
            ), lp()
        )

        // ---- Sessão de foco ----
        col.addView(label("Sessão de foco", 20f, true), lp(26))
        col.addView(label("Depois de iniciada, não dá para cancelar antes do fim.", 13f, false), lp(4))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (m in listOf(25, 50, 90)) {
            val b = Button(this).apply {
                text = "$m min"
                setOnClickListener { confirmSession(m) }
            }
            row.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        col.addView(row, lp())

        endBtn = Button(this).apply {
            text = "Encerrar sessão (precisa do PIN)"
            visibility = View.GONE
            setOnClickListener {
                askPin {
                    prefs.sessionEnd = 0L
                    refresh()
                    if (isServiceEnabled()) Notif.update(this@MainActivity, prefs)
                }
            }
        }
        col.addView(endBtn, lp())

        // ---- Horário automático ----
        col.addView(label("Horário de trabalho automático", 20f, true), lp(26))
        scheduleCheck = CheckBox(this).apply {
            text = "Ativar de segunda a sexta"
            isChecked = prefs.scheduleOn
        }
        startEdit = numField("Início (hora, 0 a 23)", prefs.startHour.toString())
        endEdit = numField("Fim (hora, 0 a 23)", prefs.endHour.toString())
        val saveSched = Button(this).apply {
            text = "Salvar horário"
            setOnClickListener {
                requirePin {
                    val s = (startEdit.text.toString().toIntOrNull() ?: 8).coerceIn(0, 23)
                    val e = (endEdit.text.toString().toIntOrNull() ?: 17).coerceIn(0, 24)
                    prefs.startHour = s
                    prefs.endHour = e
                    prefs.scheduleOn = scheduleCheck.isChecked
                    toast("Horário salvo")
                    refresh()
                    if (isServiceEnabled()) Notif.update(this@MainActivity, prefs)
                }
            }
        }
        col.addView(scheduleCheck, lp())
        col.addView(startEdit, lp())
        col.addView(endEdit, lp())
        col.addView(saveSched, lp())
        lockable.addAll(listOf(scheduleCheck, startEdit, endEdit, saveSched))

        // ---- PIN ----
        col.addView(label("PIN de segurança", 20f, true), lp(26))
        col.addView(
            label(
                "Peça para outra pessoa (sua esposa) definir o PIN sem você ver. " +
                    "Com PIN, mudar horário, apps ou encerrar sessão exige o PIN.",
                13f, false
            ), lp(4)
        )
        pinEdit = EditText(this).apply {
            hint = "Novo PIN (vazio remove)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val savePin = Button(this).apply {
            text = "Salvar PIN"
            setOnClickListener {
                requirePin {
                    prefs.pin = pinEdit.text.toString().trim()
                    pinEdit.setText("")
                    toast("PIN salvo")
                    refresh()
                }
            }
        }
        col.addView(pinEdit, lp())
        col.addView(savePin, lp())
        lockable.addAll(listOf(pinEdit, savePin))

        // Lista de apps instalados (usada nas duas listas abaixo).
        val pm = packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcherIntent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }

        // ---- Apps que distraem (alerta a cada 3 min) ----
        col.addView(label("Apps que distraem", 20f, true), lp(26))
        col.addView(
            label(
                "Fora do foco, a cada 3 minutos num desses apps aparece a pergunta: " +
                    "estou estudando (para de perguntar por 25 min), estou procrastinando " +
                    "(bloqueia o app por 25 min) ou dispensar (pergunta de novo em 3 min).",
                13f, false
            ), lp(4)
        )
        val watchedNow = prefs.watched
        for ((pkg, name) in apps) {
            val cb = CheckBox(this).apply {
                text = name
                isChecked = pkg in watchedNow
            }
            watchedChecks.add(pkg to cb)
            lockable.add(cb)
            col.addView(cb)
        }
        val saveWatched = Button(this).apply {
            text = "Salvar apps que distraem"
            setOnClickListener {
                requirePin {
                    prefs.watched = watchedChecks.filter { it.second.isChecked }.map { it.first }.toSet()
                    toast("Apps salvos")
                }
            }
        }
        col.addView(saveWatched, lp(16))
        lockable.add(saveWatched)

        // ---- Apps permitidos ----
        col.addView(label("Apps permitidos durante o foco", 20f, true), lp(26))
        col.addView(
            label("Marque só o que é necessário para o trabalho (ex.: WhatsApp de trabalho, e-mail, Teams).", 13f, false),
            lp(4)
        )
        val allowedNow = prefs.allowed
        for ((pkg, name) in apps) {
            val cb = CheckBox(this).apply {
                text = name
                isChecked = pkg in allowedNow
            }
            appChecks.add(pkg to cb)
            lockable.add(cb)
            col.addView(cb)
        }

        val saveApps = Button(this).apply {
            text = "Salvar apps permitidos"
            setOnClickListener {
                requirePin {
                    prefs.allowed = appChecks.filter { it.second.isChecked }.map { it.first }.toSet()
                    toast("Apps salvos")
                }
            }
        }
        col.addView(saveApps, lp(16))
        lockable.add(saveApps)
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
        if (isServiceEnabled()) Notif.update(this, prefs)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (isServiceEnabled()) Notif.update(this, prefs)
    }

    private fun refresh() {
        val enabled = isServiceEnabled()
        val sb = StringBuilder()
        if (prefs.sessionActive()) {
            val left = ((prefs.sessionEnd - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
            sb.append(String.format("🔒 Foco ativo: faltam %02d:%02d", left / 60, left % 60))
        } else if (prefs.scheduleActive()) {
            sb.append("🔒 Horário de trabalho ativo (até " + prefs.endHour + "h)")
        } else {
            sb.append("🔓 Livre")
        }
        if (!enabled) sb.append("\n⚠️ Bloqueio desligado: ative a Acessibilidade")
        statusView.text = sb.toString()

        serviceBtn.visibility = if (enabled) View.GONE else View.VISIBLE
        val active = prefs.focusActive()
        lockable.forEach { it.isEnabled = !active }
        endBtn.visibility =
            if (prefs.sessionActive() && prefs.pin.isNotEmpty()) View.VISIBLE else View.GONE
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.contains(packageName + "/")
    }

    private fun confirmSession(minutes: Int) {
        AlertDialog.Builder(this)
            .setTitle("Começar foco de $minutes min?")
            .setMessage("Não dá para cancelar antes do fim. Apps não permitidos ficam bloqueados.")
            .setPositiveButton("Começar") { _, _ ->
                val end = System.currentTimeMillis() + minutes * 60_000L
                if (end > prefs.sessionEnd) prefs.sessionEnd = end
                refresh()
                if (isServiceEnabled()) Notif.update(this, prefs)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun requirePin(onOk: () -> Unit) {
        if (prefs.pin.isEmpty()) onOk() else askPin(onOk)
    }

    private fun askPin(onOk: () -> Unit) {
        val et = EditText(this).apply {
            hint = "PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("Digite o PIN")
            .setView(et)
            .setPositiveButton("OK") { _, _ ->
                if (et.text.toString() == prefs.pin) onOk() else toast("PIN incorreto")
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun numField(hintText: String, value: String): EditText =
        EditText(this).apply {
            hint = hintText
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(value)
        }

    private fun label(text: String, size: Float, bold: Boolean): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun lp(top: Int = 10): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(top) }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
