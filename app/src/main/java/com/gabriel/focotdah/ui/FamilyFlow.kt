package com.gabriel.focotdah.ui

import android.os.Handler
import android.os.Looper
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.device.Quicks
import com.gabriel.focotdah.domain.Family
import com.gabriel.focotdah.domain.Quick

/**
 * Bom-dia e pausas da família: abre a conversa de cada pessoa (com o texto pronto, se for o caso) e,
 * quando você volta ao Foco, segue sozinho para a próxima. O Android não deixa enviar sozinho: você só toca em enviar.
 * Os contatos e as mensagens vêm de Ajustes, Família. Passa por cima da espera do WhatsApp porque abre pelo Foco.
 */
object FamilyFlow {
    private val handler = Handler(Looper.getMainLooper())
    private const val EXPIRES_MS = 20 * 60_000L

    private fun keys(s: Store): List<String> = s.famQueue.split(",").filter { it.isNotEmpty() }

    /** O contato escolhido em Ajustes, Família (separado dos favoritos). */
    private fun resolve(s: Store, key: String): Quick? {
        val phone = s.famPhone(key)
        if (phone.isBlank()) return null
        return Quick("conversa", Quicks.WHATSAPP, phone, s.famName(key).ifBlank { Family.term(key) })
    }

    private fun active(s: Store): Boolean =
        s.famQueue.isNotEmpty() && System.currentTimeMillis() - s.famAt < EXPIRES_MS

    /** Começa uma sequência: bom-dia (mãe, pai, avô, avó) ou uma pausa (duas pessoas, sem texto pronto). */
    fun start(host: Host, wanted: List<String>, withText: Boolean) {
        val s = host.store
        val found = wanted.filter { resolve(s, it) != null }
        val missing = wanted.filter { resolve(s, it) == null && it != "irmao" }
        if (found.isEmpty()) {
            host.toast("Escolha os contatos em Ajustes, Família.")
            return
        }
        if (missing.isNotEmpty()) host.toast("Sem contato para " + Family.terms(missing) + ". Sigo com os outros.")
        s.famQueue = found.joinToString(",")
        s.famIdx = 0
        s.famText = withText
        openAt(host, 0)
    }

    private fun openAt(host: Host, idx: Int) {
        val s = host.store
        val key = keys(s).getOrNull(idx) ?: return
        val q = resolve(s, key) ?: return
        val text = if (s.famText) Family.textFor(key, s.famMsg(key)) else ""
        val id = if (text.isEmpty()) q.id else q.id + "?text=" + java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20")
        s.famIdx = idx
        s.famAt = System.currentTimeMillis()
        Quicks.open(host.activity, s, Quick("conversa", q.pkg, id, q.label))
    }

    /** Voltou ao Foco no meio da sequência: mostra quem é o próximo e abre sozinho em 1,6 s (dá para pular ou parar). */
    fun onResume(host: Host) {
        val s = host.store
        if (s.famQueue.isEmpty()) return
        if (!active(s)) { s.famQueue = ""; return }
        if (System.currentTimeMillis() - s.famAt < 2500L) return
        ask(host, s.famIdx + 1)
    }

    private fun finish(host: Host) {
        host.store.famQueue = ""
        host.toast("Pronto. Tudo enviado.")
    }

    private fun ask(host: Host, idx: Int) {
        val s = host.store
        val list = keys(s)
        if (idx >= list.size) { finish(host); return }
        val label = resolve(s, list[idx])?.label ?: Family.term(list[idx])
        val ui = host.ui
        var done = false
        var close: () -> Unit = { }
        ui.dialog { box, d ->
            close = { try { d.dismiss() } catch (e: Exception) { } }
            box.addView(ui.text("Próximo: " + label, 20f, ui.ink, true))
            box.addView(ui.text((idx + 1).toString() + " de " + list.size + ". Abrindo já.", 14f, ui.dim), ui.lp(top = 8))
            val r = ui.row()
            r.addView(ui.pill("Pular", small = true) {
                if (!done) { done = true; close(); ask(host, idx + 1) }
            }, ui.lp(weight = 1f, end = 8))
            r.addView(ui.pill("Parar", accent = true, small = true) {
                done = true
                close()
                s.famQueue = ""
            }, ui.lp(weight = 1f))
            box.addView(r, ui.lp(top = 16))
        }
        handler.postDelayed({
            if (!done) { done = true; close(); openAt(host, idx) }
        }, 1600)
    }

    /** Botão do coração, na tela Hoje. */
    fun onTap(host: Host) {
        val s = host.store
        if (active(s)) {
            val ui = host.ui
            ui.dialog { box, d ->
                box.addView(ui.text("Bom-dia em andamento", 20f, ui.ink, true))
                box.addView(ui.text("Já foram " + (s.famIdx + 1) + " de " + keys(s).size + ".", 14f, ui.dim), ui.lp(top = 8))
                box.addView(ui.pill("Continuar", accent = true) { d.dismiss(); ask(host, s.famIdx + 1) }, ui.lp(top = 16))
                box.addView(ui.pill("Recomeçar do início", small = true) { d.dismiss(); start(host, Family.MORNING, true) }, ui.lp(top = 10))
                box.addView(ui.pill("Parar", small = true) { d.dismiss(); s.famQueue = "" }, ui.lp(top = 10))
            }
            return
        }
        start(host, Family.MORNING, true)
    }
}
