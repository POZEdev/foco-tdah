package com.gabriel.aprumo.device

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import com.gabriel.focotdah.R
import com.gabriel.aprumo.domain.Cat
import com.gabriel.aprumo.ui.MainActivity

data class AppInfo(val pkg: String, val label: String)

object Device {
    @Volatile private var appsCache: List<AppInfo>? = null
    private val iconCache = java.util.concurrent.ConcurrentHashMap<String, android.graphics.drawable.Drawable>()

    /** Chamado quando um app é instalado, removido ou atualizado. */
    fun invalidate() { appsCache = null; iconCache.clear() }

    fun listApps(ctx: Context): List<AppInfo> {
        val c = appsCache
        if (c != null) return c
        val r = scanApps(ctx)
        appsCache = r
        return r
    }

    private fun scanApps(ctx: Context): List<AppInfo> {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val out = ArrayList<AppInfo>()
        val seen = HashSet<String>()
        for (r in pm.queryIntentActivities(i, 0)) {
            val pkg = r.activityInfo.packageName
            if (pkg == ctx.packageName || !seen.add(pkg)) continue
            out.add(AppInfo(pkg, r.loadLabel(pm).toString()))
        }
        return out.sortedBy { it.label.lowercase() }
    }

    fun labelOf(ctx: Context, pkg: String): String {
        return try {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) { pkg }
    }

    fun icon(ctx: Context, pkg: String): Drawable? {
        val hit = iconCache[pkg]
        if (hit != null) return hit.constantState?.newDrawable()?.mutate() ?: hit
        return try {
            val ic = ctx.packageManager.getApplicationIcon(pkg)
            iconCache[pkg] = ic
            ic.constantState?.newDrawable()?.mutate() ?: ic
        } catch (e: Exception) { null }
    }

    fun launch(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return true
    }

    fun has(ctx: Context, pkg: String): Boolean {
        return try {
            ctx.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) { false }
    }

    const val CH_TIME = "tempo2"
    const val CH_LEGACY = "tempo"
    const val CH_BADGE = "avisos"

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(CH_TIME, "Fim do tempo de uso", NotificationManager.IMPORTANCE_HIGH)
        ch.description = "Avisa que o tempo de um app está acabando e deixa fechar ou pedir mais"
        nm.createNotificationChannel(ch)
        try { nm.deleteNotificationChannel(CH_LEGACY) } catch (e: Exception) { }
        try { nm.deleteNotificationChannel(CH_BADGE) } catch (e: Exception) { }
    }

    // ---- tempo de uso: aviso 1 min antes (só distração), aviso no fim e reavisos a cada 2 min (só distração) ----
    private const val CODE_WARN = 11
    private const val CODE_END = 12
    private const val CODE_REMIND = 13
    const val NOTIF_TIME = 4343

    private fun alarmIntent(ctx: Context, pkg: String, label: String, mode: String, cat: Cat, next: String?, count: Int): Intent =
        Intent(ctx, TimeUpReceiver::class.java)
            .putExtra("pkg", pkg).putExtra("label", label).putExtra("mode", mode)
            .putExtra("cat", cat.name).putExtra("next", next ?: "").putExtra("count", count)

    private fun setAlarm(ctx: Context, code: Int, at: Long, i: Intent) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    fun scheduleTimeBox(ctx: Context, pkg: String, label: String, minutes: Int, cat: Cat, next: String?) {
        cancelTimeBox(ctx)
        val end = System.currentTimeMillis() + minutes * 60000L
        if (cat == Cat.DISTRACTION && minutes > 1) {
            setAlarm(ctx, CODE_WARN, end - 60000L, alarmIntent(ctx, pkg, label, "warn", cat, next, 0))
        }
        setAlarm(ctx, CODE_END, end, alarmIntent(ctx, pkg, label, "end", cat, next, 0))
    }

    fun scheduleRemind(ctx: Context, pkg: String, label: String, cat: Cat, next: String?, count: Int) {
        setAlarm(ctx, CODE_REMIND, System.currentTimeMillis() + 2 * 60000L, alarmIntent(ctx, pkg, label, "remind", cat, next, count))
    }

    fun cancelTimeBox(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (code in intArrayOf(CODE_WARN, CODE_END, CODE_REMIND)) {
            val pi = PendingIntent.getBroadcast(ctx, code, Intent(ctx, TimeUpReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            if (pi != null) { am.cancel(pi); pi.cancel() }
        }
        try { (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIF_TIME) } catch (e: Exception) { }
    }

    /**
     * Encerra o app que ficou em segundo plano (perde o que estava aberto lá). Só funciona depois que ele saiu da frente,
     * por isso espera a tela inicial aparecer. É o único jeito de fechar sem a permissão de acessibilidade, que os bancos recusam.
     */
    fun killLater(ctx: Context, pkg: String) {
        val app = ctx.applicationContext
        val h = Handler(Looper.getMainLooper())
        val run = Runnable {
            try { (app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).killBackgroundProcesses(pkg) } catch (e: Exception) { }
        }
        h.postDelayed(run, 900)
        h.postDelayed(run, 2500)
    }

    /** O contador de avisos foi removido: não existe mais notificação do Aprumo para avisos guardados. */
    fun badge(ctx: Context, count: Int) {
        try { (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(4242) } catch (e: Exception) { }
    }

    fun notifAccessOn(ctx: Context): Boolean {
        val s = android.provider.Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: return false
        return s.contains(ctx.packageName + "/")
    }

    fun openNotifAccess(ctx: Context) {
        try {
            ctx.startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { }
    }
}

/** Dispara os avisos de tempo de uso, com botões Fechar e +5 min. */
class TimeUpReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        try {
            Device.ensureChannels(ctx)
            val pkg = intent.getStringExtra("pkg") ?: return
            val label = intent.getStringExtra("label") ?: "o app"
            val mode = intent.getStringExtra("mode") ?: "end"
            val count = intent.getIntExtra("count", 0)
            val next = intent.getStringExtra("next") ?: ""
            val cat = try { Cat.valueOf(intent.getStringExtra("cat") ?: "TOOL") } catch (e: Exception) { Cat.TOOL }

            val title: String
            val text: String
            if (mode == "warn") {
                title = "Falta 1 min em " + label
                text = "Quando acabar, toque em Fechar."
            } else when (cat) {
                Cat.DISTRACTION -> {
                    title = if (mode == "remind") "Ainda em " + label + "?" else "Fechar " + label + "?"
                    text = "O tempo acabou. Ao tocar em Fechar, você volta para " + (if (next.isNotEmpty()) next else "a tela inicial") + "."
                }
                Cat.COMM -> {
                    title = "Ainda precisa de " + label + "?"
                    text = "Já faz alguns minutos. Quer mais 5 ou fechar?"
                }
                else -> {
                    title = "Seu tempo em " + label + " acabou"
                    text = if (next.isNotEmpty()) "Volta pra " + next + "? Mais 5 min leva 5 min dele." else "Quer mais 5 minutos?"
                }
            }

            fun act(code: Int, key: String): PendingIntent {
                val i = Intent(ctx, MainActivity::class.java)
                    .putExtra(key, pkg).putExtra("label", label)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
            val n = Notification.Builder(ctx, Device.CH_TIME)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(act(23, "kill"))
                .setAutoCancel(true)
                .addAction(R.drawable.ic_notif, if (mode == "warn") "Fechar agora" else "Fechar", act(21, "kill"))
                .addAction(R.drawable.ic_notif, "+5 min", act(22, "extend"))
                .build()
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(Device.NOTIF_TIME, n)

            // distração: sem resposta, avisa de novo a cada 2 min (até 3 vezes), sem bronca
            if (cat == Cat.DISTRACTION && mode != "warn" && count < 3) {
                Device.scheduleRemind(ctx, pkg, label, cat, next.ifEmpty { null }, count + 1)
            }
        } catch (e: Exception) { }
    }
}
