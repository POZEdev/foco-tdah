package com.gabriel.focotdah.device

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.gabriel.focotdah.R
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.domain.Held
import com.gabriel.focotdah.domain.NotifPolicy

/**
 * Central de avisos: guarda as notificações dos apps em vez de deixar interromper.
 * No lugar delas fica um único aviso discreto do Foco, só com a quantidade.
 * Ligações, alarmes, avisos fixos e apps de sistema sempre passam. Nada sai do aparelho.
 */
class NotifService : NotificationListenerService() {
    /** Ao ligar, recolhe também o que já estava na barra. */
    override fun onListenerConnected() {
        Watcher.start(this)
        try {
            val all = activeNotifications ?: return
            for (sbn in all) handle(sbn)
        } catch (e: Exception) { }
    }

    override fun onListenerDisconnected() {
        Watcher.stop()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        try {
            if (sbn != null) handle(sbn)
        } catch (e: Exception) { }
    }

    private fun handle(sbn: StatusBarNotification) {
        val pkg: String = sbn.packageName
        if (pkg == packageName) return
        if (sbn.isOngoing || !sbn.isClearable) return
        val n: Notification = sbn.notification
        val cat = n.category
        if (cat == Notification.CATEGORY_CALL || cat == Notification.CATEGORY_ALARM) return
        if (packageManager.getLaunchIntentForPackage(pkg) == null) return
        val store = Store(this)
        // guarda quando cada app avisou (para saber depois se ele foi aberto por causa do aviso)
        store.addNotifLog(pkg, System.currentTimeMillis())
        if (!store.notifCenter) return
        if (pkg in store.passApps()) return
        // pessoas da lista de exceção (ex.: a esposa): a mensagem passa na hora
        val who = (n.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "") + " " +
            (n.extras?.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString() ?: "")
        if (store.passPeople().any { who.contains(it, ignoreCase = true) }) {
            // aviso próprio do Foco, com vibração diferente; a original sai para não vibrar duas vezes
            if ((n.flags and Notification.FLAG_GROUP_SUMMARY) == 0 && Notif.special(this, sbn)) cancelNotification(sbn.key)
            return
        }
        val gi = Groups(store).of(pkg)
        if (!NotifPolicy.holds(gi.base, store.notifHold(gi.key))) return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) == 0) {
            val title = n.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
            val text = n.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
            if (title.isNotBlank() || text.isNotBlank()) store.addHeld(Held(pkg, title, text, sbn.postTime))
        }
        cancelNotification(sbn.key)
        Notif.badge(this, store.held().size)
    }
}

/** Estado e atalho do acesso às notificações, e o aviso discreto com a quantidade guardada. */
object Notif {
    private const val CHANNEL = "avisos"
    private const val ID = 4242

    fun accessOn(ctx: Context): Boolean {
        val s = android.provider.Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: return false
        return s.contains(ctx.packageName + "/")
    }

    fun openAccess(ctx: Context) {
        Device.openSettings(ctx, "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
    }

    private const val SPECIAL = "pessoas_v1"

    /** Mensagem de uma pessoa que passa na hora: aviso próprio, importante, com vibração longa e diferente. */
    fun special(ctx: Context, sbn: StatusBarNotification): Boolean {
        return try {
            val n = sbn.notification
            val title = n.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "Mensagem"
            val text = n.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
            if (title.isBlank() && text.isBlank()) return false
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(SPECIAL, "Pessoas que passam na hora", NotificationManager.IMPORTANCE_HIGH)
            ch.enableVibration(true)
            ch.vibrationPattern = longArrayOf(0, 400, 150, 400, 150, 900)
            nm.createNotificationChannel(ch)
            val b = Notification.Builder(ctx, SPECIAL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("💗 " + title)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true)
            val pi = n.contentIntent
            if (pi != null) b.setContentIntent(pi)
            nm.notify(sbn.key.hashCode(), b.build())
            true
        } catch (e: Exception) { false }
    }

    /** Mostra só quantos avisos estão guardados (sem dizer de quem nem o quê). Zero apaga. */
    fun badge(ctx: Context, count: Int) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (count <= 0) {
                nm.cancel(ID)
                return
            }
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Avisos guardados", NotificationManager.IMPORTANCE_LOW))
            val open = Intent(ctx, com.gabriel.focotdah.ui.MainActivity::class.java)
                .putExtra("open", "notices")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(ctx, 7, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Foco")
                .setContentText(if (count == 1) "1 aviso guardado" else count.toString() + " avisos guardados")
                .setContentIntent(pi)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .build()
            nm.notify(ID, n)
        } catch (e: Exception) { }
    }
}
