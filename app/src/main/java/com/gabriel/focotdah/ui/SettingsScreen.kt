package com.gabriel.focotdah.ui

import android.content.Intent
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.ScrollView
import android.widget.TextView
import com.gabriel.focotdah.domain.Mode

/** Configurações: horário de trabalho, modo e atalho para definir como tela inicial. */
class SettingsScreen(host: Host) : Screen(host) {

    override fun build(animate: Boolean): View {
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.dp(34), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.pill("‹ Voltar", small = true) { host.back() }, ui.lpWrap())
        head.addView(ui.text("  Configurações", 22f, ui.ink, true), ui.lp(weight = 1f))
        root.addView(head, ui.lp())

        // modo
        val modeCard = ui.card(strong = true, padDp = 20)
        modeCard.addView(ui.text("Modo", 13f, ui.dim))
        val modes = listOf(Mode.AUTO, Mode.FOCUS, Mode.FREE)
        val chips = ArrayList<Chip>()
        val r = ui.row()
        for (m in modes) {
            val c = ui.chip(if (m == Mode.AUTO) "Auto" else m.label, store.mode == m) { tapped ->
                store.mode = m
                for (x in chips) x.selected = (x === tapped)
            }
            chips.add(c)
            r.addView(c.view, ui.lp(weight = 1f, end = 6))
        }
        modeCard.addView(r, ui.lp(top = 10))
        modeCard.addView(ui.text("Automático: foco no horário de trabalho, livre fora dele.", 12f, ui.faint), ui.lp(top = 8))
        root.addView(modeCard, ui.lp(top = 16))

        // trava de propósito
        val lock = ui.card(padDp = 20)
        lock.addView(ui.text("Trava de propósito", 13f, ui.dim))
        lock.addView(ui.text("Antes de abrir um app, escreva para quê. Bancos ficam sempre livres.", 14f, ui.ink), ui.lp(top = 8))
        val lockChips = ArrayList<Chip>()
        val lr = ui.row()
        val lockNames = listOf("Todos os apps", "Só distrações")
        for (i in lockNames.indices) {
            val on = (i == 0) == store.purposeAll
            val c = ui.chip(lockNames[i], on) { tapped ->
                store.purposeAll = (i == 0)
                for (x in lockChips) x.selected = (x === tapped)
            }
            lockChips.add(c)
            lr.addView(c.view, ui.lp(weight = 1f, end = 6))
        }
        lock.addView(lr, ui.lp(top = 12))
        root.addView(lock, ui.lp(top = 12))

        // trabalho
        val work = ui.card(padDp = 20)
        work.addView(ui.text("Horário de trabalho (dias úteis)", 13f, ui.dim))
        work.addView(stepper("Começa às", { store.workStartHour.toString() + "h" }, {
            store.workStartHour = clamp(store.workStartHour - 1, 0, store.workEndHour - 1)
        }, {
            store.workStartHour = clamp(store.workStartHour + 1, 0, store.workEndHour - 1)
        }), ui.lp(top = 10))
        work.addView(stepper("Termina às", { store.workEndHour.toString() + "h" }, {
            store.workEndHour = clamp(store.workEndHour - 1, store.workStartHour + 1, 24)
        }, {
            store.workEndHour = clamp(store.workEndHour + 1, store.workStartHour + 1, 24)
        }), ui.lp(top = 10))
        root.addView(work, ui.lp(top = 12))

        // lista de apps
        val appsCard = ui.card(padDp = 20)
        appsCard.addView(ui.text("Lista de apps", 13f, ui.dim))
        val iconNames = listOf("Ícones: coloridos", "Ícones: preto e branco", "Ícones: nenhum")
        appsCard.addView(ui.pill(iconNames[store.iconMode.coerceIn(0, 2)], small = true) {
            store.iconMode = (store.iconMode + 1) % 3
            host.reload()
        }, ui.lp(top = 10))
        appsCard.addView(ui.pill(if (store.grouped) "Lista: por grupos" else "Lista: ordem alfabética", small = true) {
            store.grouped = !store.grouped
            host.reload()
        }, ui.lp(top = 10))
        appsCard.addView(ui.pill("Gerenciar grupos", small = true) {
            GroupDialogs.manageAll(host) { host.reload() }
        }, ui.lp(top = 10))
        appsCard.addView(ui.pill("Copiar grupos e limites", small = true) {
            val out = org.json.JSONObject(store.exportPrefs())
            val gs = com.gabriel.focotdah.data.Groups(store)
            val glist = org.json.JSONArray()
            for (g in gs.all()) {
                glist.put(org.json.JSONObject().put("key", g.key).put("nome", g.label).put("regra", g.base.name).put("criado", g.custom))
            }
            out.put("todosGrupos", glist)
            val alist = org.json.JSONArray()
            for (a in com.gabriel.focotdah.device.Device.listApps(host.activity)) {
                val g = gs.of(a.pkg)
                val o = org.json.JSONObject().put("app", a.label).put("pkg", a.pkg).put("grupo", g.label).put("key", g.key)
                val lim = store.limit(a.pkg)
                if (lim != null) o.put("limite", lim)
                alist.put(o)
            }
            out.put("todosApps", alist)
            com.gabriel.focotdah.device.Device.copyText(host.activity, out.toString(2))
            host.toast("Copiado. Cole na conversa com o Claude.")
        }, ui.lp(top = 10))
        appsCard.addView(ui.pill("Restaurar organização padrão", small = true) {
            ui.confirmDialog("Restaurar grupos?", "Os apps voltam para a organização padrão salva no app (a de 12/11) e grupos excluídos voltam. Limites e nomes continuam.", "Restaurar") {
                store.restorePreset()
                host.toast("Grupos restaurados.")
                host.reload()
            }
        }, ui.lp(top = 10))
        root.addView(appsCard, ui.lp(top = 12))

        // tela inicial
        val home = ui.card(padDp = 20)
        home.addView(ui.text("Tela inicial", 13f, ui.dim))
        home.addView(ui.text("Para usar este app no lugar da One UI, escolha \"Foco Maria Flor\" como tela inicial padrão.", 14f, ui.ink), ui.lp(top = 8))
        home.addView(ui.pill("Abrir ajustes da tela inicial", accent = true, small = true) {
            try {
                host.activity.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            } catch (e: Exception) {
                host.toast("Abra Configurações, Apps, Apps padrão, Tela inicial.")
            }
        }, ui.lp(top = 12))
        root.addView(home, ui.lp(top = 12))

        // central de avisos
        val nc = ui.card(padDp = 20)
        nc.addView(ui.text("Central de avisos", 13f, ui.dim))
        val ncOn = com.gabriel.focotdah.device.Notif.accessOn(host.activity)
        nc.addView(ui.text(if (ncOn) "Ligada: nenhum app interrompe. Tudo fica guardado em Mais › Avisos e o Foco só mostra quantos são, sem dizer o quê. Ligações e alarmes sempre passam." else "Desligada. Com o acesso às notificações, o Foco guarda os avisos que distraem para você ver quando decidir. Nada sai do aparelho.", 14f, ui.ink), ui.lp(top = 8))
        if (!ncOn) {
            nc.addView(ui.pill("Permitir acesso às notificações", accent = true, small = true) {
                com.gabriel.focotdah.device.Notif.openAccess(host.activity)
            }, ui.lp(top = 12))
        }
        nc.addView(ui.pill("Grupos que guardam ou passam", small = true) {
            val gs = com.gabriel.focotdah.data.Groups(store).all()
            val labels = gs.map { it.label + (if (com.gabriel.focotdah.domain.NotifPolicy.holds(it.base, store.notifHold(it.key))) " — guarda" else " — passa") }
            ui.listDialog("Toque para trocar", labels) { idx ->
                val g = gs[idx]
                val now = !com.gabriel.focotdah.domain.NotifPolicy.holds(g.base, store.notifHold(g.key))
                store.setNotifHold(g.key, now)
                host.toast(g.label + ": " + (if (now) "guarda" else "passa"))
            }
        }, ui.lp(top = 10))
        val passing = store.passApps()
        if (passing.isNotEmpty()) {
            nc.addView(ui.pill("Apps que sempre passam · " + passing.size, small = true) {
                val apps = com.gabriel.focotdah.device.Device.listApps(host.activity).filter { it.pkg in store.passApps() }
                ui.listDialog("Toque para voltar a guardar", apps.map { it.label }) { idx ->
                    store.setAppPass(apps[idx].pkg, false)
                    host.toast(apps[idx].label + ": volta a guardar.")
                    host.reload()
                }
            }, ui.lp(top = 10))
        }
        val people = store.passPeople()
        nc.addView(ui.pill(if (people.isEmpty()) "Pessoas que sempre passam" else "Sempre passam: " + people.joinToString(", "), small = true) {
            ui.dialog { box, d ->
                box.addView(ui.text("Pessoas que sempre passam", 20f, ui.ink, true))
                box.addView(ui.text("Mensagens dessas pessoas (WhatsApp e outros) aparecem na hora. Escreva o nome como aparece no aviso, separado por vírgula. Ex.: Meu Amor. Ligações já passam sempre.", 14f, ui.dim), ui.lp(top = 8))
                var typed = store.passPeople().joinToString(", ")
                box.addView(ui.input("Meu Amor, Vovó", typed) { typed = it }, ui.lp(top = 12))
                box.addView(ui.pill("Salvar", accent = true) {
                    store.setPassPeople(typed)
                    d.dismiss()
                    host.reload()
                }, ui.lp(top = 14))
            }
        }, ui.lp(top = 10))
        root.addView(nc, ui.lp(top = 12))

        // botão do Claude
        val cl = ui.card(padDp = 20)
        cl.addView(ui.text("Botão do Claude", 13f, ui.dim))
        cl.addView(ui.text(if (store.claudeLink.isBlank()) "Abre uma conversa nova." else "Abre a conversa do Foco.", 14f, ui.ink), ui.lp(top = 8))
        cl.addView(ui.pill("Escolher a conversa", small = true) {
            ui.dialog { box, d ->
                box.addView(ui.text("Link da conversa", 20f, ui.ink, true))
                box.addView(ui.text("No Claude, abra a conversa, copie o link (https://claude.ai/chat/...) e cole aqui.", 14f, ui.dim), ui.lp(top = 8))
                var typed = store.claudeLink
                box.addView(ui.input("https://claude.ai/chat/...", typed) { typed = it }, ui.lp(top = 12))
                val r = ui.row()
                r.addView(ui.pill("Nova sempre", small = true) { store.claudeLink = ""; d.dismiss(); host.reload() }, ui.lp(weight = 1f, end = 8))
                r.addView(ui.pill("Salvar", accent = true, small = true) {
                    val t = typed.trim()
                    if (t.startsWith("https://claude.ai/")) { store.claudeLink = t; d.dismiss(); host.reload() }
                    else host.toast("O link precisa começar com https://claude.ai/")
                }, ui.lp(weight = 1f))
                box.addView(r, ui.lp(top = 16))
            }
        }, ui.lp(top = 10))
        root.addView(cl, ui.lp(top = 12))

        // distrações fora do Foco
        val dist = ui.card(padDp = 20)
        dist.addView(ui.text("Apps abertos fora do Foco", 13f, ui.dim))
        val watchOn = com.gabriel.focotdah.device.Watcher.accessOn(host.activity)
        val listenerOn = com.gabriel.focotdah.device.Notif.accessOn(host.activity)
        dist.addView(ui.text(
            if (watchOn && listenerOn) "Ligado: quando um app abre sem passar pelo Foco (recentes, busca, link), as mesmas regras valem: o tempo conta e, nas distrações, um aviso pede o objetivo. O Foco não fecha o app."
            else "O Foco pode perceber apps abertos por fora (recentes, busca, link) e aplicar as mesmas regras. Precisa do Acesso ao uso e da central de avisos ligada. Não é acessibilidade.",
            14f, ui.ink), ui.lp(top = 8))
        if (!watchOn) {
            dist.addView(ui.pill("Permitir acesso ao uso", accent = true, small = true) {
                com.gabriel.focotdah.device.Watcher.openAccess(host.activity)
            }, ui.lp(top = 12))
        }
        if (!listenerOn) {
            dist.addView(ui.pill("Ligar a central de avisos", small = true) {
                com.gabriel.focotdah.device.Notif.openAccess(host.activity)
            }, ui.lp(top = 10))
        }
        // trava forte: o Foco cobre o app
        val W = com.gabriel.focotdah.device.Watcher
        val canCover = android.provider.Settings.canDrawOverlays(host.activity)
        dist.addView(ui.text("Trava forte", 13f, ui.dim), ui.lp(top = 16))
        dist.addView(ui.text(
            if (!canCover) "Desligada. Com a permissão Aparecer por cima, o Foco cobre o app: ao abrir uma distração por fora, a pergunta do objetivo toma a tela; quando o tempo acaba, a tela do fim do tempo também."
            else if (store.strongLock) "Ligada: distrações abertas por fora e o fim do tempo cobrem a tela com o Foco."
            else "Pausada: só os avisos, sem cobrir a tela.",
            14f, ui.ink), ui.lp(top = 6))
        if (!canCover) {
            dist.addView(ui.pill("Permitir aparecer por cima", accent = true, small = true) { W.openOverlayAccess(host.activity) }, ui.lp(top = 10))
        } else {
            dist.addView(ui.pill(if (store.strongLock) "Pausar a trava forte" else "Ligar a trava forte", small = true) {
                store.strongLock = !store.strongLock
                host.reload()
            }, ui.lp(top = 10))
        }
        if (canCover) {
            dist.addView(ui.pill(if (store.floatOn) "Objetivo flutuante e bolinha: ligados" else "Objetivo flutuante e bolinha: desligados", small = true) {
                store.floatOn = !store.floatOn
                host.reload()
            }, ui.lp(top = 10))
        }
        dist.addView(ui.pill("Previsão do tempo: " + store.weatherCity, small = true) {
            val names = com.gabriel.focotdah.domain.Weather.CITIES.map { it.name }
            ui.listDialog("Cidade da previsão", names) { i ->
                store.weatherCity = names[i]
                store.weatherAt = 0L
                host.reload()
            }
        }, ui.lp(top = 10))
        dist.addView(ui.pill("Bem-estar digital (timers)", small = true) {
            val d = com.gabriel.focotdah.device.Device
            val ctx = host.activity
            if (!d.launch(ctx, "com.samsung.android.forest") && !d.launch(ctx, "com.google.android.apps.wellbeing")) {
                d.openSettings(ctx, "android.settings.ALL_APPS_NOTIFICATION_SETTINGS")
            }
        }, ui.lp(top = 12))
        dist.addView(ui.pill("Silenciar notificações de um app", small = true) {
            val g = com.gabriel.focotdah.data.Groups(store)
            val apps = com.gabriel.focotdah.device.Device.listApps(host.activity)
                .filter { g.of(it.pkg).base in listOf(com.gabriel.focotdah.domain.Group.VIDEO, com.gabriel.focotdah.domain.Group.SHOP, com.gabriel.focotdah.domain.Group.OTHER) }
            ui.listDialog("Qual app?", apps.map { it.label }) { idx ->
                com.gabriel.focotdah.device.Device.openSettings(host.activity, android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS, apps[idx].pkg)
            }
        }, ui.lp(top = 10))
        root.addView(dist, ui.lp(top = 12))

        // tarefas
        val tasks = ui.card(padDp = 20)
        tasks.addView(ui.text("Tarefas iniciais", 13f, ui.dim))
        tasks.addView(ui.pill("Restaurar as tarefas iniciais", small = true) {
            ui.confirmDialog("Restaurar tarefas?", "As tarefas voltam à lista inicial. O que você já fez continua no histórico.", "Restaurar") {
                store.resetTodos()
                host.toast("Tarefas restauradas.")
            }
        }, ui.lp(top = 10))
        root.addView(tasks, ui.lp(top = 12))

        root.addView(ui.text("Foco Maria Flor · versão 6.4", 12f, ui.faint), ui.lp(top = 16, bottom = 24))

        if (animate) ui.appear(root)
        val sv = ScrollView(host.activity)
        sv.isVerticalScrollBarEnabled = false
        sv.addView(root)
        return sv
    }

    private fun clamp(v: Int, lo: Int, hi: Int): Int = if (v < lo) lo else if (v > hi) hi else v

    private fun stepper(name: String, value: () -> String, minus: () -> Unit, plus: () -> Unit): View {
        val r = ui.row()
        r.addView(ui.text(name, 15f, ui.ink), ui.lp(weight = 1f))
        val v: TextView = ui.text(value(), 16f, ui.accent, true)
        v.minWidth = ui.dp(64)
        v.gravity = Gravity.CENTER
        r.addView(ui.pill("−", small = true) { minus(); v.text = value() }, ui.lpWrap())
        r.addView(v, ui.lpWrap())
        r.addView(ui.pill("+", small = true) { plus(); v.text = value() }, ui.lpWrap())
        return r
    }
}
