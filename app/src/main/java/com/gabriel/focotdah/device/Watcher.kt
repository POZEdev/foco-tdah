package com.gabriel.focotdah.device

import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import com.gabriel.focotdah.R
import com.gabriel.focotdah.data.AssistantPrefs
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.domain.Entry
import com.gabriel.focotdah.domain.Outside
import com.gabriel.focotdah.domain.Rules
import java.time.LocalDateTime

/**
 * Percebe quando um app é aberto sem passar pelo Foco (pelos recentes, pela busca, por um link)
 * e aplica as mesmas regras: livre não faz nada, com limite começa a contar, com propósito pede o objetivo.
 * Roda dentro da central de avisos (que o Android já mantém viva) e só com a tela ligada.
 * Precisa do "Acesso ao uso". Não fecha o app: avisa e conta o tempo.
 */
object Watcher {
    private const val ID = 4545
    private val handler = Handler(Looper.getMainLooper())
    private var ctx: Context? = null
    private var lastPkg: String? = null
    private var lastCheck = 0L
    private val IGNORE = setOf("com.sec.android.app.launcher", "com.android.systemui", "com.android.settings")

    private val loop = object : Runnable {
        override fun run() {
            val c = ctx ?: return
            try { tick(c) } catch (e: Exception) { }
            handler.postDelayed(this, 2500)
        }
    }

    private var unlockRx: BroadcastReceiver? = null

    fun start(c: Context) {
        ctx = c.applicationContext
        lastCheck = System.currentTimeMillis()
        handler.removeCallbacks(loop)
        handler.post(loop)
        if (unlockRx == null) {
            val rx = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) { onUnlock(context.applicationContext) }
            }
            try {
                c.applicationContext.registerReceiver(rx, IntentFilter(Intent.ACTION_USER_PRESENT))
                unlockRx = rx
            } catch (e: Exception) { }
        }
    }

    fun stop() {
        handler.removeCallbacks(loop)
        val rx = unlockRx
        val c = ctx
        if (rx != null && c != null) {
            try { c.unregisterReceiver(rx) } catch (e: Exception) { }
        }
        unlockRx = null
        ctx = null
    }

    /** Ao desbloquear, leva ao Hoje em vez de voltar ao app que estava aberto (ligações e navegação ficam como estão). */
    private fun onUnlock(c: Context) {
        // telinha da água (no máximo a cada 30 min), antes de qualquer outra regra de desbloqueio
        try { WaterPop.onUnlock(c) } catch (e: Exception) { }
        try {
            if (!AssistantPrefs.homeOnUnlock(c)) return
            if (System.currentTimeMillis() < Store(c).babyUntil) return
            if (!android.provider.Settings.canDrawOverlays(c)) return
            handler.postDelayed({
                try {
                    val top = foreground(c)
                    val keep = top != null && (top == c.packageName || top == "com.google.android.apps.maps" || top == "com.waze" ||
                        top.contains("dialer") || top.contains("incallui") || top == "com.android.server.telecom")
                    if (!keep) {
                        c.startActivity(Intent(c, com.gabriel.focotdah.ui.MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                        lastPkg = c.packageName
                    }
                } catch (e: Exception) { }
            }, 400)
        } catch (e: Exception) { }
    }

    fun accessOn(c: Context): Boolean {
        return try {
            val ops = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED
        } catch (e: Exception) { false }
    }

    fun openAccess(c: Context) {
        Device.openSettings(c, android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }

    private fun tick(c: Context) {
        val pm = c.getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isInteractive || !accessOn(c)) {
            lastCheck = System.currentTimeMillis()
            Floaters.hideAll(c)
            return
        }
        val now = System.currentTimeMillis()
        morning(c)
        family(c)
        val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        // olha os últimos 20 s (os eventos às vezes chegam atrasados) e fica com o app que veio por último para a frente
        val events = usm.queryEvents(now - 20_000, now)
        lastCheck = now
        var top: String? = null
        var topTime = 0L
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            @Suppress("DEPRECATION")
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND && e.timeStamp >= topTime) {
                top = e.packageName
                topTime = e.timeStamp
            }
        }
        val pkg = top ?: lastPkg ?: return
        // marca a última vez que o app da sessão estava na frente: é o fim real do uso
        run {
            val ss = Store(c)
            if (ss.sessionApp != null && ss.sessionPkg == pkg) ss.sessionSeen = now
        }
        // saiu do app durante a espera: a tela de espera some junto
        val waiting = Cover.waitPkg
        if (waiting != null && pkg != waiting) Cover.hide(c)
        // pausa do bebê: tudo liberado, sem trava nem flutuantes
        if (now < Store(c).babyUntil) {
            Floaters.hideAll(c)
            Cover.hide(c)
            lastPkg = pkg
            return
        }
        // objetivo flutuante e bolinha de avisos acompanham o app da frente
        Floaters.update(c, pkg)
        if (pkg == lastPkg) return
        lastPkg = pkg
        if (pkg == c.packageName || pkg in IGNORE) return
        if (c.packageManager.getLaunchIntentForPackage(pkg) == null) return

        val store = Store(c)
        // aberto pelo Foco (a sessão já é dele): nada a fazer
        if (store.sessionPkg == pkg && store.sessionApp != null) return

        val g = Groups(store).of(pkg).base
        val lim = store.limit(pkg)
        val nowLdt = LocalDateTime.now()
        val work = Rules.isWorkTime(nowLdt, store.workStartHour, store.workEndHour)
        val rawAction = Outside.action(Rules.gate(pkg, Rules.entryFor(g, store.purposeAll, lim), lim, store.commLiberated(), work))
        // sem "Aparecer por cima" não dá para cobrir o app: volta ao comportamento antigo (pedir o objetivo)
        val action = if (rawAction == Outside.Action.WAIT && !android.provider.Settings.canDrawOverlays(c)) Outside.Action.PURPOSE else rawAction
        if (action == Outside.Action.NONE) return

        val label = try {
            c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (ex: Exception) { pkg }
        val minutes = if (lim != null && lim > 0) lim else if (action == Outside.Action.TIME) Rules.commLimitMinutes(work) else if (pkg.startsWith("com.whatsapp")) 5 else 10

        // voltou a um app com objetivo ainda valendo (ex.: indo e voltando do WhatsApp): continua sem pedir a frase
        val recent = if (action == Outside.Action.PURPOSE) store.recentGoal(pkg) else null
        if (recent != null) {
            val left = (((recent.second - now) / 60000L) + 1).toInt()
            store.sessionApp?.let { Device.cancelTimeUp(c, it) }
            Device.scheduleTimeUp(c, label, left)
            store.sessionApp = label
            store.sessionStart = now
            store.sessionPkg = pkg
            store.sessionGoal = recent.first
            store.sessionNext = null
            Live.show(c, pkg, label, recent.first, left)
            return
        }

        // WhatsApp no expediente: a tela de espera cobre o app, sem sessão até a espera acabar
        if (action == Outside.Action.WAIT) {
            Cover.showWait(c, pkg, label, 60, 5, false)
            return
        }

        // começa a contar como se tivesse aberto pelo Foco
        store.sessionApp?.let { Device.cancelTimeUp(c, it) }
        Device.scheduleTimeUp(c, label, minutes)
        store.sessionApp = label
        store.sessionStart = now
        store.sessionPkg = pkg
        store.sessionGoal = "aberto por fora"
        store.sessionNext = null
        Live.show(c, pkg, label, "sem objetivo (aberto por fora)", minutes)

        if (action == Outside.Action.PURPOSE) {
            val mode = Rules.effectiveMode(store.mode, work, now < store.babyUntil)
            val hidden = Rules.isHidden(g, mode, work)
            // trava forte: a tela do Foco cobre o app ali mesmo, sem pular para a tela inicial
            if (strongOn(c, store)) {
                Cover.showPurpose(c, pkg, label, minutes, Rules.purposeDelaySeconds(g), hidden)
                return
            }
            ask(c, pkg, label, minutes, hidden)
        }
    }

    /** Bom-dia às 8h (uma vez por dia, na primeira vez que a tela acende) e as pausas de 7 min nos dias úteis. */
    private fun family(c: Context) {
        try {
            val s = Store(c)
            val now = LocalDateTime.now()
            val day = now.toLocalDate().toEpochDay()
            if (s.famMorningDay != day && now.hour in 8..11) {
                s.famMorningDay = day
                familyNotice(c, 1, "Bom dia para a família", "Toque: o Foco abre cada conversa com o texto pronto. Você só envia.", "", true)
            }
            if (now.dayOfWeek.value <= 5) {
                if (s.famWinDay != day) {
                    s.famWinDay = day
                    s.famWinMask = 0
                }
                val w = com.gabriel.focotdah.domain.Family.dueWindow(now.hour * 60 + now.minute, s.famWinMask)
                if (w != null) {
                    s.famWinMask = s.famWinMask or (1 shl w.first)
                    val names = com.gabriel.focotdah.domain.Family.terms(w.second.who)
                    familyNotice(c, 2 + w.first, "Pausa de 7 min", "Beba água, alongue e fale com " + names + ".", w.second.who.joinToString(","), false)
                }
            }
            // pausa da água de hora em hora (nas horas das pausas da família, o aviso da família já fala de água)
            if (com.gabriel.focotdah.domain.Water.hourlyDue(now.hour, now.minute, s.waterHourKey, day)) {
                s.waterHourKey = day * 24 + now.hour
                val clash = now.dayOfWeek.value <= 5 && com.gabriel.focotdah.domain.Family.WINDOWS.any { it.hour == now.hour && now.minute >= it.minute }
                if (!clash) waterNotice(c)
            }
        } catch (e: Exception) { }
    }

    private fun waterNotice(c: Context) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("agua", "Pausa da água", NotificationManager.IMPORTANCE_DEFAULT))
        val i = Intent(c, com.gabriel.focotdah.ui.MainActivity::class.java)
            .putExtra("open", "water")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(c, 40, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(c, "agua")
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Pausa da água")
            .setContentText("Um ou dois copos de 160 ml e um alongamento de 30 s. Toque para anotar.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        nm.notify(4750, n)
    }

    private fun familyNotice(c: Context, id: Int, title: String, text: String, who: String, withText: Boolean) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("familia", "Família e pausas", NotificationManager.IMPORTANCE_HIGH))
        val i = Intent(c, com.gabriel.focotdah.ui.MainActivity::class.java)
            .putExtra("open", "family").putExtra("who", who).putExtra("text", withText)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(c, 30 + id, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(c, "familia")
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        nm.notify(4700 + id, n)
    }

    /** No expediente, se a principal do dia ainda não foi escolhida: um aviso, uma vez por dia. */
    private fun morning(c: Context) {
        val s = Store(c)
        val nowLdt = LocalDateTime.now()
        if (!Rules.isWorkTime(nowLdt, s.workStartHour, s.workEndHour)) return
        val day = nowLdt.toLocalDate().toEpochDay()
        if (s.mainAskDay == day || s.mainWorkToday(day) != null) return
        s.mainAskDay = day
        try {
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel("principal", "Atividade principal do dia", NotificationManager.IMPORTANCE_DEFAULT))
            val i = Intent(c, com.gabriel.focotdah.ui.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(c, 21, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = Notification.Builder(c, "principal")
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Qual é a principal de hoje?")
                .setContentText("Uma só. Toque para escolher no Foco.")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify(4646, n)
        } catch (e: Exception) { }
    }

    /**
     * O app que está na frente agora (pelo último evento das últimas 6 horas), ou null sem o Acesso ao uso.
     * Antes olhava só 10 min: num tempo de 10 min ou mais, o app "sumia" e a trava do fim do tempo não aparecia.
     */
    fun foreground(c: Context): String? {
        if (!accessOn(c)) return null
        return try {
            val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            val ev = usm.queryEvents(now - 6 * 3_600_000L, now)
            var top: String? = null
            var t = 0L
            val e = UsageEvents.Event()
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e)
                @Suppress("DEPRECATION")
                if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND && e.timeStamp >= t) { top = e.packageName; t = e.timeStamp }
            }
            top
        } catch (ex: Exception) { null }
    }

    /** Trava forte: ligada nas configurações e com a permissão "Aparecer por cima" dada. */
    fun strongOn(c: Context, store: Store): Boolean = store.strongLock && android.provider.Settings.canDrawOverlays(c)

    fun openOverlayAccess(c: Context) {
        try {
            val i = Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + c.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            c.startActivity(i)
        } catch (e: Exception) {
            Device.openSettings(c, android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        }
    }

    /**
     * Traz o Foco para a frente por cima do app (sem desenhar janela por cima: abre a própria tela do Foco).
     * what = "purpose" (pergunta do objetivo) ou "timeup" (o tempo acabou).
     */
    fun cover(c: Context, what: String, pkg: String, label: String? = null) {
        try {
            val i = Intent(c, com.gabriel.focotdah.ui.MainActivity::class.java)
                .putExtra("open", what).putExtra("pkg", pkg).putExtra("label", label)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            c.startActivity(i)
        } catch (e: Exception) { }
    }

    /** Aviso por cima: diga o objetivo (abre a pergunta no Foco) ou volte ao Foco. */
    private fun ask(c: Context, pkg: String, label: String, minutes: Int, hidden: Boolean) {
        try {
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel("porfora", "Aberto por fora do Foco", NotificationManager.IMPORTANCE_HIGH)
            ch.setSound(null, null)
            nm.createNotificationChannel(ch)
            val ask = Intent(c, com.gabriel.focotdah.ui.MainActivity::class.java)
                .putExtra("open", "purpose").putExtra("pkg", pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val piAsk = PendingIntent.getActivity(c, 11, ask, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val home = Intent(c, com.gabriel.focotdah.ui.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val piHome = PendingIntent.getActivity(c, 12, home, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val text = (if (hidden) "Você está em modo foco. " else "") + "Diga o objetivo. O tempo já está contando: " + minutes + " min."
            val n = Notification.Builder(c, "porfora")
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(label + " aberto por fora do Foco")
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(piAsk)
                .addAction(Notification.Action.Builder(null, "Dizer o objetivo", piAsk).build())
                .addAction(Notification.Action.Builder(null, "Voltar ao Foco", piHome).build())
                .setAutoCancel(true)
                .build()
            nm.notify(ID, n)
        } catch (e: Exception) { }
    }

    fun dismissAsk(c: Context) {
        try { (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(ID) } catch (e: Exception) { }
    }

    /** Voltou ao Foco: o próximo app aberto por fora conta de novo. */
    fun reset() { lastPkg = null }
}
