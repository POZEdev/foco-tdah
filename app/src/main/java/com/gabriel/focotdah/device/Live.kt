package com.gabriel.focotdah.device

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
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

    fun hide(ctx: Context) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(ID)
        } catch (e: Exception) { }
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
