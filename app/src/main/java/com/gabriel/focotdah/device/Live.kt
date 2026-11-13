package com.gabriel.focotdah.device

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import com.gabriel.focotdah.R

/**
 * Aviso fixo enquanto um app aberto pelo Foco está em uso: ícone do app, objetivo e
 * a contagem regressiva até o fim do tempo. Fica na barra de notificações, sem som.
 */
object Live {
    private const val CHANNEL = "em_uso"
    private const val ID = 4343

    fun show(ctx: Context, pkg: String, label: String, goal: String, minutes: Int) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "App em uso", NotificationManager.IMPORTANCE_LOW))
            val end = System.currentTimeMillis() + minutes * 60_000L
            val back = Intent(ctx, com.gabriel.focotdah.ui.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(ctx, 8, back, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val b = Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(if (goal.isBlank()) label else label + " · " + goal)
                .setContentText("Tempo combinado: " + minutes + " min · toque para voltar ao Foco")
                .setWhen(end)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi)
            val icon = bitmap(ctx, pkg)
            if (icon != null) b.setLargeIcon(icon)
            nm.notify(ID, b.build())
        } catch (e: Exception) { }
    }

    /**
     * O tempo acabou: aviso com duas saídas. "Voltar ao Foco" leva para a tela inicial;
     * "+5 min" estende e mostra de qual tarefa esse tempo sai.
     */
    fun timeUp(ctx: Context, what: String) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel("fim", "Fim do tempo", NotificationManager.IMPORTANCE_HIGH))
            val store = com.gabriel.focotdah.data.Store(ctx)
            val next = store.sessionNext
            val home = Intent(ctx, com.gabriel.focotdah.ui.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val piHome = PendingIntent.getActivity(ctx, 9, home, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val ext = Intent(ctx, ExtendReceiver::class.java).putExtra("what", what)
            val piExt = PendingIntent.getBroadcast(ctx, 10, ext, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val goal = store.sessionGoal ?: ""
            val text = (if (goal.isBlank()) "" else "Objetivo: " + goal + ". ") +
                (if (next.isNullOrBlank()) "Feche quando terminar." else "Estender tira tempo de: " + next + ".")
            val n = Notification.Builder(ctx, "fim")
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("O tempo acabou · " + what)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(piHome)
                .addAction(Notification.Action.Builder(null, "Voltar ao Foco", piHome).build())
                .addAction(Notification.Action.Builder(null, "+5 min", piExt).build())
                .setAutoCancel(true)
                .build()
            nm.notify(what.hashCode(), n)
            // trava forte: com a tela ligada, o Foco cobre o app com "o tempo acabou"
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            val pkg = store.sessionPkg
            // só cobre se o app ainda está na frente (nunca por cima de um banco ou outro app)
            if (pkg != null && pm.isInteractive && Watcher.strongOn(ctx, store) && Watcher.foreground(ctx) == pkg) {
                Cover.show(ctx, what, "O tempo acabou." + (if (next.isNullOrBlank()) "" else " Estender tira tempo de: " + next + "."), "+5 min ou voltar", "timeup", pkg, what)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ Watcher.cover(ctx, "timeup", pkg, what) }, 400)
            }
        } catch (e: Exception) { }
    }

    fun hide(ctx: Context) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(ID)
        } catch (e: Exception) { }
    }

    /** Estendeu: mais 5 min, conta o tempo extra e atualiza o aviso ao vivo. */
    fun extend(ctx: Context, what: String) {
        val store = com.gabriel.focotdah.data.Store(ctx)
        Device.cancelTimeUp(ctx, what)
        Device.scheduleTimeUp(ctx, what, 5)
        store.addExtra(5)
        val pkg = store.sessionPkg
        if (pkg != null) show(ctx, pkg, what, store.sessionGoal ?: "", 5)
    }

    private fun bitmap(ctx: Context, pkg: String): Bitmap? {
        return try {
            val d = ctx.packageManager.getApplicationIcon(pkg)
            val size = (48 * ctx.resources.displayMetrics.density).toInt()
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            d.setBounds(0, 0, size, size)
            d.draw(c)
            bmp
        } catch (e: Exception) { null }
    }
}

/** Botão "+5 min" do aviso de fim do tempo. */
class ExtendReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Live.extend(context, intent.getStringExtra("what") ?: "App")
    }
}
