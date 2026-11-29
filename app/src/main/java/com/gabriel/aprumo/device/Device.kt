package com.gabriel.aprumo.device

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.gabriel.focotdah.R
import com.gabriel.aprumo.ui.MainActivity

data class AppInfo(val pkg: String, val label: String)

object Device {
    fun listApps(ctx: Context): List<AppInfo> {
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

    const val CH_TIME = "tempo"
    const val CH_BADGE = "avisos"

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CH_TIME, "Aviso de tempo", NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_BADGE, "Avisos guardados", NotificationManager.IMPORTANCE_LOW))
    }

    /** Daqui a alguns minutos, um aviso suave: "o tempo acabou, volta pra tarefa". */
    fun scheduleTimeUp(ctx: Context, label: String, minutes: Int, next: String?) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val i = Intent(ctx, TimeUpReceiver::class.java).putExtra("label", label).putExtra("next", next ?: "")
        val pi = PendingIntent.getBroadcast(ctx, 11, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        am.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + minutes * 60000L, pi)
    }

    fun badge(ctx: Context, count: Int) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (count <= 0) { nm.cancel(4242); return }
            ensureChannels(ctx)
            val open = Intent(ctx, MainActivity::class.java).putExtra("open", "avisos")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(ctx, 7, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = Notification.Builder(ctx, CH_BADGE)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Aprumo")
                .setContentText(if (count == 1) "1 aviso guardado" else count.toString() + " avisos guardados")
                .setContentIntent(pi)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .build()
            nm.notify(4242, n)
        } catch (e: Exception) { }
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

class TimeUpReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        try {
            Device.ensureChannels(ctx)
            val label = intent.getStringExtra("label") ?: "o app"
            val next = intent.getStringExtra("next") ?: ""
            val open = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(ctx, 12, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val text = if (next.isNotEmpty()) "Seu tempo em " + label + " acabou. Volta pra " + next + "?" else "Seu tempo em " + label + " acabou."
            val n = Notification.Builder(ctx, Device.CH_TIME)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Aprumo")
                .setContentText(text)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(4343, n)
        } catch (e: Exception) { }
    }
}
