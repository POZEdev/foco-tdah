package com.gabriel.focotdah.device

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.gabriel.focotdah.R

data class AppInfo(val pkg: String, val label: String, val icon: android.graphics.drawable.Drawable? = null)

/** Tudo que fala com o Android (apps instalados, abrir app, alarme, notificação). */
object Device {
    private const val CHANNEL = "tempo"

    fun listApps(ctx: Context): List<AppInfo> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val out = ArrayList<AppInfo>()
        for (ri in pm.queryIntentActivities(intent, 0)) {
            val pkg = ri.activityInfo.packageName
            if (pkg == ctx.packageName) continue
            out.add(AppInfo(pkg, ri.loadLabel(pm).toString(), try { ri.loadIcon(pm) } catch (e: Exception) { null }))
        }
        // ordem alfabética que respeita acentos (Á junto do A)
        val collator = java.text.Collator.getInstance(java.util.Locale("pt", "BR"))
        return out.sortedWith(compareBy(collator) { it.label })
    }

    fun launch(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return true
    }

    fun isInstalled(ctx: Context, pkg: String): Boolean =
        ctx.packageManager.getLaunchIntentForPackage(pkg) != null

    /** Abre o Obtainium, que atualiza o Foco com um toque. */
    /** Ícone real de um app instalado (null se não estiver instalado). */
    fun appIcon(ctx: Context, pkg: String): android.graphics.drawable.Drawable? =
        try { ctx.packageManager.getApplicationIcon(pkg) } catch (e: Exception) { null }

    /** Abre uma tela de ajustes; se não existir no aparelho, cai nos ajustes gerais. */
    fun openSettings(ctx: Context, action: String, pkg: String? = null): Boolean {
        return try {
            val i = Intent(action)
            if (pkg != null) i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, pkg)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            true
        } catch (e: Exception) {
            try {
                ctx.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (e2: Exception) { false }
        }
    }

    fun openUpdater(ctx: Context): Boolean =
        launch(ctx, "dev.imranr.obtainium") || launch(ctx, "dev.imranr.obtainium.fdroid")

    fun copyText(ctx: Context, text: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("Foco", text))
    }

    fun openClaude(ctx: Context, link: String = "") {
        // abre a conversa escolhida (ou uma nova) direto no app; se não der, abre o app
        val url = if (link.startsWith("https://claude.ai/")) link else "https://claude.ai/new"
        try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .setPackage("com.anthropic.claude")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (i.resolveActivity(ctx.packageManager) != null) {
                ctx.startActivity(i)
                return
            }
        } catch (e: Exception) { }
        if (!launch(ctx, "com.anthropic.claude")) {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://claude.ai")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        }
    }

    fun shareText(ctx: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        val chooser = Intent.createChooser(send, "Enviar ideias").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(chooser)
    }

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Fim do tempo", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    /** Agenda um aviso "o tempo acabou" para daqui a [minutes] minutos. */
    fun scheduleTimeUp(ctx: Context, what: String, minutes: Int) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val i = Intent(ctx, TimeUpReceiver::class.java).putExtra("what", what)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pi = PendingIntent.getBroadcast(ctx, what.hashCode(), i, flags)
        val at = System.currentTimeMillis() + minutes * 60_000L
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    /** Cancela o aviso agendado e apaga a notificação, se ela já tiver aparecido. */
    fun cancelTimeUp(ctx: Context, what: String) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val i = Intent(ctx, TimeUpReceiver::class.java).putExtra("what", what)
        val pi = PendingIntent.getBroadcast(ctx, what.hashCode(), i, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(what.hashCode())
    }

    fun notifyTimeUp(ctx: Context, what: String) {
        ensureChannel(ctx)
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val home = Intent(ctx, com.gabriel.focotdah.ui.MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(ctx, 0, home, PendingIntent.FLAG_IMMUTABLE)
        val n = Notification_builder(ctx, what, pi)
        nm.notify(what.hashCode(), n)
    }

    @Suppress("FunctionName")
    private fun Notification_builder(ctx: Context, what: String, pi: PendingIntent): android.app.Notification {
        val b = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(ctx, CHANNEL)
        else android.app.Notification.Builder(ctx)
        return b.setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("O tempo acabou")
            .setContentText("$what: hora de voltar para a Maria Flor e para o seu dia.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
    }
}

class TimeUpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val what = intent.getStringExtra("what") ?: "Tempo"
        Live.timeUp(context, what)
    }
}
