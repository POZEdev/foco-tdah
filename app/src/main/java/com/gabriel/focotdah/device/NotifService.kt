package com.gabriel.focotdah.device

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.domain.Held
import com.gabriel.focotdah.domain.NotifPolicy

/**
 * Central de avisos: guarda as notificações dos grupos escolhidos em vez de deixar interromper.
 * Ligações, alarmes, avisos fixos e apps de sistema sempre passam. Nada sai do aparelho.
 */
class NotifService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        try {
            if (sbn == null) return
            val pkg: String = sbn.packageName
            if (pkg == packageName) return
            if (sbn.isOngoing || !sbn.isClearable) return
            val n: Notification = sbn.notification
            val cat = n.category
            if (cat == Notification.CATEGORY_CALL || cat == Notification.CATEGORY_ALARM) return
            if (packageManager.getLaunchIntentForPackage(pkg) == null) return
            val store = Store(this)
            if (!store.notifCenter) return
            val gi = Groups(store).of(pkg)
            if (!NotifPolicy.holds(gi.base, store.notifHold(gi.key))) return
            if ((n.flags and Notification.FLAG_GROUP_SUMMARY) == 0) {
                val title = n.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
                val text = n.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
                if (title.isNotBlank() || text.isNotBlank()) store.addHeld(Held(pkg, title, text, sbn.postTime))
            }
            cancelNotification(sbn.key)
        } catch (e: Exception) { }
    }
}

/** Estado e atalho do acesso às notificações. */
object Notif {
    fun accessOn(ctx: Context): Boolean {
        val s = android.provider.Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: return false
        return s.contains(ctx.packageName + "/")
    }

    fun openAccess(ctx: Context) {
        Device.openSettings(ctx, "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
    }
}
