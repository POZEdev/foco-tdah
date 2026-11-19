package com.gabriel.focotdah.ui

import android.content.Intent
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.gabriel.focotdah.device.Notif
import com.gabriel.focotdah.device.Watcher
import com.gabriel.focotdah.domain.Mode
import com.gabriel.focotdah.domain.Quick

/**
 * Ajustes em quatro partes. A tela principal mostra as permissões (o que falta em âmbar) e
 * abre Regras, Grupos e apps, Avisos e Extras, cada uma na sua tela.
 */
class SettingsScreen(host: Host, private val section: String = "") : Screen(host) {
    private class Perm(val name: String, val on: Boolean, val fix: () -> Unit)

    override fun build(animate: Boolean): View {
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.dp(34), ui.dp(20), ui.dp(16))
        val title = when (section) {
            "regras" -> "Regras"
            "grupos" -> "Grupos e apps"
            "avisos" -> "Avisos"
            "extras" -> "Extras"
            "atalhos" -> "Atalhos"
            "familia" -> "Família"
            else -> "Ajustes"
        }
        root.addView(ui.header(title) { host.back() }, ui.lp())

        when (section) {
            "regras" -> rules(root)
            "grupos" -> groups(root)
            "avisos" -> notices(root)
            "extras" -> extras(root)
            "atalhos" -> quickSetup(root)
            "familia" -> familySetup(root)
            else -> overview(root)
        }

        root.addView(ui.text("Foco Maria Flor · versão 6.29", 12f, ui.faint).also { it.gravity = Gravity.CENTER }, ui.lp(top = 16, bottom = 24))
        if (animate) ui.appear(root)
        val sv = ScrollView(host.activity)
        sv.isVerticalScrollBarEnabled = false
        sv.addView(root)
        return sv
    }

    // ---------- tela principal ----------
    private fun overview(root: LinearLayout) {
        val ctx = host.activity
        val perms = listOf(
            Perm("Tela inicial", isHome()) { openHome() },
            Perm("Acesso às notificações", Notif.accessOn(ctx)) { Notif.openAccess(ctx) },
            Perm("Acesso ao uso", Watcher.accessOn(ctx)) { Watcher.openAccess(ctx) },
            Perm("Aparecer por cima", Settings.canDrawOverlays(ctx)) { Watcher.openOverlayAccess(ctx) }
        )
        val card = ui.card(strong = true, padDp = 18)
        val hr = ui.row()
        hr.addView(ui.text("Permissões", 13f, ui.dim), ui.lp(weight = 1f))
        hr.addView(ui.text(perms.count { it.on }.toString() + " de " + perms.size, 12f, ui.faint), ui.lpWrap())
        card.addView(hr)
        // o que falta aparece primeiro
        for (p in perms.sortedBy { it.on }) {
            val r = ui.row()
            r.gravity = Gravity.CENTER_VERTICAL
            r.setPadding(0, ui.dp(10), 0, ui.dp(10))
            r.addView(ui.text(p.name, 15f, ui.ink), ui.lp(weight = 1f))
            if (p.on) {
                r.addView(ui.text("✓", 15f, ui.ok, true), ui.lpWrap())
            } else {
                r.addView(ui.text("Permitir ›", 15f, ui.warn, true), ui.lpWrap())
                ui.press(r)
                r.setOnClickListener { p.fix() }
            }
            card.addView(r)
        }
        root.addView(card, ui.lp(top = 16))

        val parts = ui.card(padDp = 18)
        part(parts, "Regras", "modo, trava, horário de trabalho, trava forte", "regras")
        part(parts, "Grupos e apps", "gerenciar grupos, limites, organização padrão", "grupos")
        part(parts, "Avisos", "o que guarda, apps e pessoas que passam", "avisos")
        part(parts, "Família", "contato e mensagem do bom-dia de cada pessoa", "familia")
        part(parts, "Extras", "botão do Claude, tempo, Bem-estar, tarefas iniciais", "extras")
        root.addView(parts, ui.lp(top = 12))

        val rep = ui.card(padDp = 18)
        rep.addView(ui.text("Relatório de uso", 13f, ui.dim))
        rep.addView(ui.text("Tempo por app, WhatsApp e horários de mais uso, hoje e nos últimos 7 dias. Abre o compartilhamento para você enviar.", 14f, ui.ink), ui.lp(top = 8))
        rep.addView(ui.pill("Gerar relatório", accent = true, small = true) { shareReport() }, ui.lp(top = 12))
        root.addView(rep, ui.lp(top = 12))
    }

    private fun shareReport() {
        val ctx = host.activity
        val text = com.gabriel.focotdah.domain.UsageReport.build(
            com.gabriel.focotdah.device.UsageLog.collect(ctx, 7),
            store.usedSessions(),
            System.currentTimeMillis(),
            java.time.ZoneId.systemDefault(),
            store.workStartHour,
            store.workEndHour,
            { pkg -> com.gabriel.focotdah.device.UsageLog.label(ctx, pkg) },
            extra = listOf(
                "Água registrada: " + com.gabriel.focotdah.domain.Water.fmt(store.waterToday(java.time.LocalDate.now().toEpochDay())),
                "Desbloqueios marcados como hábito: " + store.habitsToday(java.time.LocalDate.now().toEpochDay())
            )
        )
        try {
            val send = Intent(Intent.ACTION_SEND)
            send.type = "text/plain"
            send.putExtra(Intent.EXTRA_SUBJECT, "Relatório Foco")
            send.putExtra(Intent.EXTRA_TEXT, text)
            ctx.startActivity(Intent.createChooser(send, "Enviar relatório"))
        } catch (e: Exception) {
            host.toast("Não consegui abrir o compartilhamento.")
        }
    }

    private fun part(card: LinearLayout, name: String, hint: String, key: String) {
        val r = ui.row()
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(0, ui.dp(12), 0, ui.dp(12))
        val texts = ui.column()
        texts.addView(ui.text(name, 15f, ui.ink, true))
        texts.addView(ui.text(hint, 12f, ui.faint), ui.lp(top = 2))
        r.addView(texts, ui.lp(weight = 1f, end = 8))
        r.addView(ui.text("›", 20f, ui.dim), ui.lpWrap())
        ui.press(r)
        r.setOnClickListener { host.open("settings:" + key) }
        card.addView(r)
    }

    private fun isHome(): Boolean = try {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val r = host.activity.packageManager.resolveActivity(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        r?.activityInfo?.packageName == host.activity.packageName
    } catch (e: Exception) { false }

    private fun openHome() {
        try {
            host.activity.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (e: Exception) {
            host.toast("Abra Configurações, Apps, Apps padrão, Tela inicial.")
        }
    }

    // ---------- Regras ----------
    private fun rules(root: LinearLayout) {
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

        // apps abertos por fora e trava forte
        val dist = ui.card(padDp = 20)
        dist.addView(ui.text("Apps abertos fora do Foco", 13f, ui.dim))
        val watchOn = Watcher.accessOn(host.activity)
        val listenerOn = Notif.accessOn(host.activity)
        dist.addView(ui.text(
            if (watchOn && listenerOn) "Ligado: quando um app abre sem passar pelo Foco (recentes, busca, link), as mesmas regras valem."
            else "Precisa do Acesso ao uso e do acesso às notificações (veja Permissões em Ajustes).",
            14f, ui.ink), ui.lp(top = 8))
        val canCover = Settings.canDrawOverlays(host.activity)
        dist.addView(ui.text("Trava forte", 13f, ui.dim), ui.lp(top = 16))
        dist.addView(ui.text(
            if (!canCover) "Desligada. Precisa da permissão Aparecer por cima."
            else if (store.strongLock) "Ligada: distrações abertas por fora e o fim do tempo cobrem a tela com o Foco."
            else "Pausada: só os avisos, sem cobrir a tela.",
            14f, ui.ink), ui.lp(top = 6))
        if (!canCover) {
            dist.addView(ui.pill("Permitir aparecer por cima", accent = true, small = true) { Watcher.openOverlayAccess(host.activity) }, ui.lp(top = 10))
        } else {
            dist.addView(ui.pill(if (store.strongLock) "Pausar a trava forte" else "Ligar a trava forte", small = true) {
                store.strongLock = !store.strongLock
                host.reload()
            }, ui.lp(top = 10))
            dist.addView(ui.pill(if (store.floatOn) "Objetivo flutuante e bolinha: ligados" else "Objetivo flutuante e bolinha: desligados", small = true) {
                store.floatOn = !store.floatOn
                host.reload()
            }, ui.lp(top = 10))
        }
        root.addView(dist, ui.lp(top = 12))
    }

    // ---------- Grupos e apps ----------
    private fun groups(root: LinearLayout) {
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
        // ordem dos grupos e dos apps na roda
        appsCard.addView(ui.pill(if (store.groupOrder == 1) "Ordem na roda: mais usados e recentes" else "Ordem na roda: alfabética", small = true) {
            store.groupOrder = if (store.groupOrder == 1) 0 else 1
            host.reload()
        }, ui.lp(top = 10))
        if (store.groupOrder == 1) {
            appsCard.addView(ui.text("Grupos e apps em ordem de uso nos últimos 14 dias; o que foi usado hoje sobe. Precisa do Acesso ao uso.", 12f, ui.faint), ui.lp(top = 6))
        }
        root.addView(appsCard, ui.lp(top = 16))

        val gc = ui.card(padDp = 20)
        gc.addView(ui.text("Grupos", 13f, ui.dim))
        gc.addView(ui.pill("Gerenciar grupos", accent = true, small = true) {
            GroupDialogs.manageAll(host) { host.reload() }
        }, ui.lp(top = 10))
        gc.addView(ui.pill("Copiar grupos e limites", small = true) {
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
        gc.addView(ui.pill("Restaurar organização padrão", small = true) {
            ui.confirmDialog("Restaurar grupos?", "Os apps voltam para a organização padrão salva no app (a de 12/11) e grupos excluídos voltam. Limites e nomes continuam.", "Restaurar") {
                store.restorePreset()
                host.toast("Grupos restaurados.")
                host.reload()
            }
        }, ui.lp(top = 10))
        root.addView(gc, ui.lp(top = 12))
    }

    // ---------- Avisos ----------
    private fun notices(root: LinearLayout) {
        val nc = ui.card(padDp = 20)
        nc.addView(ui.text("Central de avisos", 13f, ui.dim))
        val ncOn = Notif.accessOn(host.activity)
        nc.addView(ui.text(if (ncOn) "Ligada: nenhum app interrompe. Tudo fica guardado em Mais › Avisos e o Foco só mostra que há avisos, sem dizer o quê. Ligações e alarmes sempre passam." else "Desligada. Com o acesso às notificações, o Foco guarda os avisos que distraem para você ver quando decidir. Nada sai do aparelho.", 14f, ui.ink), ui.lp(top = 8))
        if (!ncOn) {
            nc.addView(ui.pill("Permitir acesso às notificações", accent = true, small = true) {
                Notif.openAccess(host.activity)
            }, ui.lp(top = 12))
        }
        root.addView(nc, ui.lp(top = 16))

        val who = ui.card(padDp = 20)
        who.addView(ui.text("O que passa na hora", 13f, ui.dim))
        who.addView(ui.pill("Grupos que guardam ou passam", small = true) {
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
            who.addView(ui.pill("Apps que sempre passam · " + passing.size, small = true) {
                val apps = com.gabriel.focotdah.device.Device.listApps(host.activity).filter { it.pkg in store.passApps() }
                ui.listDialog("Toque para voltar a guardar", apps.map { it.label }) { idx ->
                    store.setAppPass(apps[idx].pkg, false)
                    host.toast(apps[idx].label + ": volta a guardar.")
                    host.reload()
                }
            }, ui.lp(top = 10))
        }
        val people = store.passPeople()
        who.addView(ui.pill(if (people.isEmpty()) "Pessoas que sempre passam" else "Sempre passam: " + people.joinToString(", "), small = true) {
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
        who.addView(ui.pill("Silenciar notificações de um app", small = true) {
            val g = com.gabriel.focotdah.data.Groups(store)
            val apps = com.gabriel.focotdah.device.Device.listApps(host.activity)
                .filter { g.of(it.pkg).base in listOf(com.gabriel.focotdah.domain.Group.VIDEO, com.gabriel.focotdah.domain.Group.SHOP, com.gabriel.focotdah.domain.Group.OTHER) }
            ui.listDialog("Qual app?", apps.map { it.label }) { idx ->
                com.gabriel.focotdah.device.Device.openSettings(host.activity, Settings.ACTION_APP_NOTIFICATION_SETTINGS, apps[idx].pkg)
            }
        }, ui.lp(top = 10))
        root.addView(who, ui.lp(top = 12))
    }

    // ---------- Extras ----------
    private fun extras(root: LinearLayout) {
        val qa = ui.card(strong = true, padDp = 20)
        qa.addView(ui.text("Atalhos rápidos na tela Hoje", 13f, ui.dim))
        qa.addView(ui.text("Conversa com uma pessoa e luzes, cenas ou câmera dos apps da casa. Abrem direto, sem objetivo.", 14f, ui.ink), ui.lp(top = 8))
        qa.addView(ui.pill("Escolher atalhos", accent = true, small = true) { host.open("settings:atalhos") }, ui.lp(top = 12))
        root.addView(qa, ui.lp(top = 16))
        val st = ui.card(padDp = 20)
        st.addView(ui.text("Botão Estudar", 13f, ui.dim))
        st.addView(ui.text(if (store.studyLink.isBlank()) "Sem conversa escolhida. Só funciona fora do horário de trabalho." else "Abre a conversa de estudos (fora do horário de trabalho).", 14f, ui.ink), ui.lp(top = 8))
        st.addView(ui.pill("Escolher a conversa de estudos", small = true) { StudyUi.chooseLink(host) }, ui.lp(top = 12))
        root.addView(st, ui.lp(top = 16))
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
        root.addView(cl, ui.lp(top = 16))

        val more = ui.card(padDp = 20)
        more.addView(ui.text("Outros", 13f, ui.dim))
        val homeUnlock = com.gabriel.focotdah.data.AssistantPrefs.homeOnUnlock(host.activity)
        more.addView(ui.pill("Ao desbloquear, ir para o Hoje: " + (if (homeUnlock) "ligado" else "desligado"), accent = homeUnlock, small = true) {
            com.gabriel.focotdah.data.AssistantPrefs.setHomeOnUnlock(host.activity, !homeUnlock)
            host.reload()
        }, ui.lp(top = 10))
        more.addView(ui.pill("Previsão do tempo: " + store.weatherCity, small = true) {
            val names = com.gabriel.focotdah.domain.Weather.CITIES.map { it.name }
            ui.listDialog("Cidade da previsão", names) { i ->
                store.weatherCity = names[i]
                store.weatherAt = 0L
                host.reload()
            }
        }, ui.lp(top = 10))
        more.addView(ui.pill("Bem-estar digital (timers)", small = true) {
            val d = com.gabriel.focotdah.device.Device
            val ctx = host.activity
            if (!d.launch(ctx, "com.samsung.android.forest") && !d.launch(ctx, "com.google.android.apps.wellbeing")) {
                d.openSettings(ctx, "android.settings.ALL_APPS_NOTIFICATION_SETTINGS")
            }
        }, ui.lp(top = 10))
        more.addView(ui.pill("Restaurar as tarefas iniciais", small = true) {
            ui.confirmDialog("Restaurar tarefas?", "As tarefas voltam à lista inicial. O que você já fez continua no histórico.", "Restaurar") {
                store.resetTodos()
                host.toast("Tarefas restauradas.")
            }
        }, ui.lp(top = 10))
        root.addView(more, ui.lp(top = 12))
    }

    // ---------- Atalhos ----------
    /** Bom-dia da família: para cada pessoa, o contato do WhatsApp e a mensagem. Separado dos atalhos rápidos. */
    private fun familySetup(root: LinearLayout) {
        val ctx = host.activity
        val Q = com.gabriel.focotdah.device.Quicks
        val F = com.gabriel.focotdah.domain.Family
        val intro = ui.card(strong = true, padDp = 18)
        intro.addView(ui.text("Bom-dia da família", 13f, ui.dim))
        intro.addView(ui.text("Escolha o contato de cada pessoa e a mensagem que o coração da tela Hoje leva pronta. A ordem é mãe, pai, avô, avó e irmão. Quem não tiver contato é pulado. Isto é separado dos atalhos rápidos.", 14f, ui.ink), ui.lp(top = 8))
        root.addView(intro, ui.lp(top = 16))
        for (p in F.ALL) {
            val card = ui.card(padDp = 18)
            card.addView(ui.text(p.term.replaceFirstChar { it.uppercase() }, 17f, ui.ink, true))
            val phone = store.famPhone(p.key)
            val who = if (phone.isBlank()) "Sem contato escolhido" else store.famName(p.key).ifBlank { "Contato" } + " · +" + phone
            card.addView(ui.text(who, 13f, if (phone.isBlank()) ui.warn else ui.dim), ui.lp(top = 4))
            card.addView(ui.text(F.textFor(p.key, store.famMsg(p.key)), 14f, ui.ink), ui.lp(top = 10))
            val r = ui.row()
            r.addView(ui.pill(if (phone.isBlank()) "Escolher contato" else "Trocar contato", accent = phone.isBlank(), small = true) {
                (ctx as? MainActivity)?.pickContact { name, number ->
                    val n = Q.phone(number)
                    if (n.length < 12) {
                        host.toast("Esse contato não tem um celular válido.")
                    } else {
                        store.setFamContact(p.key, name.ifBlank { p.term }, n)
                        host.reload()
                    }
                }
            }, ui.lp(weight = 1f, end = 8))
            r.addView(ui.pill("Editar mensagem", small = true) { editFamilyMessage(p.key, p.term) }, ui.lp(weight = 1f))
            card.addView(r, ui.lp(top = 12))
            root.addView(card, ui.lp(top = 12))
        }
    }

    private fun editFamilyMessage(key: String, term: String) {
        val F = com.gabriel.focotdah.domain.Family
        ui.dialog { box, d ->
            box.addView(ui.text("Mensagem para " + term, 20f, ui.ink, true))
            box.addView(ui.text("É o texto que já vem escrito na conversa. Você só toca em enviar.", 14f, ui.dim), ui.lp(top = 8))
            var typed = F.textFor(key, store.famMsg(key))
            box.addView(ui.input("Mensagem", typed, true) { typed = it }, ui.lp(top = 12))
            val r = ui.row()
            r.addView(ui.pill("Voltar ao padrão", small = true) { store.setFamMsg(key, ""); d.dismiss(); host.reload() }, ui.lp(weight = 1f, end = 8))
            r.addView(ui.pill("Salvar", accent = true, small = true) {
                val t = typed.trim()
                store.setFamMsg(key, if (t == F.defaultText(key)) "" else t)
                d.dismiss()
                host.reload()
            }, ui.lp(weight = 1f))
            box.addView(r, ui.lp(top = 16))
        }
    }

    private fun quickSetup(root: LinearLayout) {
        val ctx = host.activity
        val Q = com.gabriel.focotdah.device.Quicks
        val mine = store.quicks()

        val conv = ui.card(strong = true, padDp = 18)
        conv.addView(ui.text("Conversa rápida (WhatsApp)", 13f, ui.dim))
        for (q in mine.filter { it.kind == "conversa" }) conv.addView(quickRow(q, true), ui.lp(top = 6))
        conv.addView(ui.pill("Escolher um contato", accent = true, small = true) {
            (ctx as? MainActivity)?.pickContact { name, number ->
                val n = Q.phone(number)
                if (n.length < 12) {
                    host.toast("Esse contato não tem um celular válido.")
                } else {
                    store.addQuick(Quick("conversa", Q.WHATSAPP, n, name.ifBlank { "Conversa" }))
                    host.reload()
                }
            }
        }, ui.lp(top = 10))
        conv.addView(ui.text("Abre a conversa direto, sem objetivo e sem contar tempo.", 12f, ui.faint), ui.lp(top = 8))
        root.addView(conv, ui.lp(top = 16))

        val apps = ui.card(padDp = 18)
        apps.addView(ui.text("Dos seus apps", 13f, ui.dim))
        if (!Q.canUseShortcuts(ctx)) {
            apps.addView(ui.text("Para usar os atalhos dos apps, o Foco precisa ser a tela inicial padrão.", 14f, ui.warn), ui.lp(top = 8))
        }
        for (q in mine.filter { it.kind != "conversa" }) apps.addView(quickRow(q, true), ui.lp(top = 6))
        val groups = com.gabriel.focotdah.data.Groups(store)
        val home = com.gabriel.focotdah.device.Device.listApps(ctx)
            .filter { groups.of(it.pkg).label.contains("Casa", ignoreCase = true) || it.pkg == Q.ALEXA }
        for (a in home) {
            if (mine.none { it.kind == "app" && it.pkg == a.pkg }) apps.addView(quickRow(Quick("app", a.pkg, "", a.label), false), ui.lp(top = 6))
            for (sc in Q.shortcutsOf(ctx, a.pkg)) {
                val q = Quick("atalho", a.pkg, sc.id, (sc.shortLabel ?: sc.id).toString())
                if (mine.none { it.kind == "atalho" && it.pkg == q.pkg && it.id == q.id }) apps.addView(quickRow(q, false), ui.lp(top = 6))
            }
        }
        if (home.isEmpty()) {
            apps.addView(ui.text("Nenhum app num grupo chamado Casa. Coloque os apps da casa nesse grupo.", 14f, ui.faint), ui.lp(top = 8))
        }
        apps.addView(ui.text("Dica: no app da casa, use \"Adicionar à tela inicial\" numa luz ou cena. Ela aparece aqui e na tela Hoje.", 12f, ui.faint), ui.lp(top = 12))
        root.addView(apps, ui.lp(top = 12))
    }

    /** Uma linha: ícone, nome, de onde vem e ✕ (tirar) ou + (pôr). */
    private fun quickRow(q: Quick, on: Boolean): View {
        val r = ui.row()
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(0, ui.dp(6), 0, ui.dp(6))
        val iv = android.widget.ImageView(host.activity)
        iv.setImageDrawable(com.gabriel.focotdah.device.Quicks.icon(host.activity, q))
        val il = LinearLayout.LayoutParams(ui.dp(26), ui.dp(26))
        il.rightMargin = ui.dp(10)
        r.addView(iv, il)
        val from = if (q.kind == "conversa") "WhatsApp" else if (q.kind == "atalho") "atalho do app" else "abrir o app"
        val texts = ui.column()
        texts.addView(ui.text(q.label, 15f, if (on) ui.ink else ui.dim))
        texts.addView(ui.text(from, 11f, ui.faint))
        r.addView(texts, ui.lp(weight = 1f, end = 8))
        r.addView(ui.iconButton(Icons(ui).view(if (on) "close" else "plus", if (on) ui.ink else ui.dark), accent = !on, size = 14, pad = 9) {
            if (on) store.removeQuick(q) else store.addQuick(q)
            host.reload()
        }, ui.lpWrap())
        return r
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
