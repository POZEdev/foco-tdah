package com.gabriel.aprumo.device

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.gabriel.aprumo.data.Store
import com.gabriel.aprumo.domain.Cat
import com.gabriel.aprumo.domain.Held
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Guarda o destino (contentIntent) de cada aviso retido, para tocar no aviso abrir a conversa certa
 * e não só o app. Fica na memória: se o Android encerrar o Aprumo, o aviso continua na lista
 * e abre só o app (o destino exato se perde, é limite do Android).
 */
object HeldBox {
    val intents = ConcurrentHashMap<Long, PendingIntent>()
    val ids = AtomicLong(System.currentTimeMillis())
}

/** Central de avisos: segura as notificações de comunicação e distração, deixa ferramentas e pessoas passarem. */
class NotifService : NotificationListenerService() {

    override fun onListenerConnected() {
        try {
            val all = activeNotifications ?: return
            for (sbn in all) handle(sbn)
        } catch (e: Exception) { }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        try {
            if (sbn != null) handle(sbn)
        } catch (e: Exception) { }
    }

    private fun handle(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (pkg == packageName) return
        if (sbn.isOngoing || !sbn.isClearable) return
        val n: Notification = sbn.notification
        val cat = n.category
        if (cat == Notification.CATEGORY_CALL || cat == Notification.CATEGORY_ALARM) return
        if (packageManager.getLaunchIntentForPackage(pkg) == null) return
        val store = Store(this)
        if (!store.notifCenter) return
        val cat2 = store.cat(pkg)
        if (cat2 == Cat.TOOL || cat2 == Cat.ESSENTIAL) return
        // o resumo do grupo (WhatsApp e outros) também some da barra; as mensagens ficam guardadas uma a uma
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            cancelNotification(sbn.key)
            return
        }
        val title = n.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = n.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val convo = n.extras?.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString() ?: ""
        val who = title + " " + convo
        if (store.people().any { who.contains(it, ignoreCase = true) }) return
        if (title.isBlank() && text.isBlank()) return
        val id = HeldBox.ids.incrementAndGet()
        val pi = n.contentIntent
        if (pi != null) HeldBox.intents[id] = pi
        store.addHeld(Held(id, pkg, Device.labelOf(this, pkg), title, text, sbn.postTime))
        cancelNotification(sbn.key)
    }
}
