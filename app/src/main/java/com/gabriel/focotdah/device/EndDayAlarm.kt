package com.gabriel.focotdah.device

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gabriel.focotdah.R
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.domain.EndDay
import java.time.LocalDate
import java.time.ZoneId

/** Aviso discreto às 21h: "Hora de fechar o dia". Abre a tela de fim de dia. Sem som. */
object EndDayAlarm {
    private const val ID = 4444

    /** Agenda o próximo aviso (hoje às 21h, ou amanhã se já passou). Chamado sempre que o Foco abre. */
    fun schedule(ctx: Context) {
        try {
            val zone = ZoneId.systemDefault()
            var at = LocalDate.now(zone).atTime(EndDay.REMINDER_HOUR, 0).atZone(zone)
            if (at.toInstant().toEpochMilli() <= System.currentTimeMillis()) at = at.plusDays(1)
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(ctx, ID, Intent(ctx, EndDayReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), pi)
        } catch (e: Exception) { }
    }

    fun notify(ctx: Context) {
        try {
            val store = Store(ctx)
            if (store.closedDay == LocalDate.now().toEpochDay()) return
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel("fimdia", "Fim de dia", NotificationManager.IMPORTANCE_LOW))
            val open = Intent(ctx, com.gabriel.focotdah.ui.MainActivity::class.java)
                .putExtra("open", "endday")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(ctx, ID, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = Notification.Builder(ctx, "fimdia")
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Hora de fechar o dia")
                .setContentText("Veja o que você fez e decida o que fica para amanhã.")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify(ID, n)
        } catch (e: Exception) { }
        schedule(ctx)
    }

    fun dismiss(ctx: Context) {
        try {
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(ID)
        } catch (e: Exception) { }
    }
}

class EndDayReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        EndDayAlarm.notify(context)
    }
}
