package com.gabriel.focotdah.device

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.gabriel.focotdah.domain.Use

/** Lê do Android o histórico de quando cada app ficou na frente (guarda poucos dias). */
object UsageLog {
    private const val SCREEN_OFF = 16

    fun collect(c: Context, days: Int = 7): List<Use> {
        val out = ArrayList<Use>()
        try {
            val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            val ev = usm.queryEvents(now - days * 24 * 3_600_000L, now)
            val e = UsageEvents.Event()
            var cur: String? = null
            var since = 0L
            fun close(at: Long) {
                val p = cur
                if (p != null && at > since && p != c.packageName) out.add(Use(p, since, at))
                cur = null
            }
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e)
                when (e.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        if (cur != e.packageName) { close(e.timeStamp); cur = e.packageName; since = e.timeStamp }
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED -> if (cur == e.packageName) close(e.timeStamp)
                    SCREEN_OFF -> close(e.timeStamp)
                }
            }
            close(now)
        } catch (ex: Exception) { }
        return out
    }

    fun label(c: Context, pkg: String): String = try {
        c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }
}
