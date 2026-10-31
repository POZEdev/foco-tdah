package com.gabriel.focotdah

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon

/** Notificação fixa com o estado do foco e atalhos para começar uma sessão. */
object Notif {
    private const val CHANNEL = "foco_status"
    private const val NOTIF_ID = 1

    const val ACTION_START = "com.gabriel.focotdah.START_FOCUS"
    const val EXTRA_MIN = "minutes"

    fun update(ctx: Context, prefs: Prefs) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, "Status do foco", NotificationManager.IMPORTANCE_LOW)
            ch.description = "Mostra o estado do foco e atalhos para começar uma sessão"
            nm.createNotificationChannel(ch)
        }

        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val b = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)

        if (prefs.sessionActive()) {
            b.setContentTitle("Foco ativo, pela Maria Flor")
            b.setContentText("Tempo restante")
            b.setShowWhen(true)
            b.setWhen(prefs.sessionEnd)
            b.setUsesChronometer(true)
            b.setChronometerCountDown(true)
        } else if (prefs.scheduleActive()) {
            b.setContentTitle("Horário de trabalho ativo")
            b.setContentText("Foco até as " + prefs.endHour + "h")
        } else {
            b.setContentTitle("Foco livre")
            b.setContentText("Comece uma sessão quando precisar")
            b.addAction(startAction(ctx, 25))
            b.addAction(startAction(ctx, 50))
        }

        nm.notify(NOTIF_ID, b.build())
    }

    private fun startAction(ctx: Context, minutes: Int): Notification.Action {
        val intent = Intent(ctx, ActionReceiver::class.java)
            .setAction(ACTION_START)
            .putExtra(EXTRA_MIN, minutes)
        val pi = PendingIntent.getBroadcast(
            ctx, minutes, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Action.Builder(
            Icon.createWithResource(ctx, R.drawable.ic_notif),
            "Foco " + minutes + " min",
            pi
        ).build()
    }
}

/** Recebe o toque nos botões da notificação e inicia a sessão de foco. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Notif.ACTION_START) return
        val minutes = intent.getIntExtra(Notif.EXTRA_MIN, 25)
        val prefs = Prefs(context)
        val end = System.currentTimeMillis() + minutes * 60_000L
        if (end > prefs.sessionEnd) prefs.sessionEnd = end
        Notif.update(context, prefs)
    }
}
