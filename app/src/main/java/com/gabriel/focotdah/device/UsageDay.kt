package com.gabriel.focotdah.device

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Rules
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Uso de um app num dia, em segundos: com objetivo, depois de um aviso e por fora. */
class AppUse(val pkg: String) {
    var goal = 0
    var notif = 0
    var out = 0
    var opens = 0
    var nOpens = 0
    val total: Int get() = goal + notif + out
}

/** Um dia de uso: por app e minutos de distração em cada hora. */
class DayUse(val apps: Map<String, AppUse>, val hours: IntArray)

/**
 * Lê o uso dos apps num dia (precisa do Acesso ao uso) e separa cada vez que um app ficou na frente:
 * com objetivo (havia um objetivo para ele), depois de um aviso (um aviso dele pouco antes) ou por fora.
 * Os dias que já passaram ficam guardados, porque o Android só mantém o detalhe por poucos dias.
 */
object UsageDay {
    private val IGNORE = setOf("com.sec.android.app.launcher", "com.android.systemui", "com.android.settings")
    private val DISTRACT = setOf(Group.SHOP, Group.VIDEO, Group.OTHER, Group.COMM, Group.MUSIC)

    fun get(c: Context, store: Store, day: LocalDate, zone: ZoneId): DayUse? {
        val key = day.toEpochDay()
        val today = LocalDate.now(zone)
        if (day.isAfter(today)) return null
        if (day.isBefore(today)) {
            val cached = store.usageDay(key)
            if (cached != null) return parse(cached)
        }
        if (!Watcher.accessOn(c)) return null
        val u = try { compute(c, store, day, zone) } catch (e: Exception) { null }
        if (day.isBefore(today)) store.setUsageDay(key, if (u == null) "{}" else toJson(u))
        return u
    }

    private fun compute(c: Context, store: Store, day: LocalDate, zone: ZoneId): DayUse? {
        val from = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = minOf(day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), System.currentTimeMillis())
        val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val ev = usm.queryEvents(from - 3_600_000L, to)
        val groups = Groups(store)
        val goals = store.goals().filter { it.start < to && it.start > from - 6 * 3_600_000L }
        val notifs = store.notifLog()
        val apps = HashMap<String, AppUse>()
        val secs = IntArray(24)
        var cur: String? = null
        var curStart = 0L
        var any = false

        fun close(endMs: Long) {
            val p = cur ?: return
            cur = null
            val s = maxOf(curStart, from)
            if (endMs <= s) return
            if (p == c.packageName || p in IGNORE) return
            val base = groups.of(p).base
            if (Rules.isFree(base)) return
            val sec = ((endMs - s) / 1000L).toInt()
            val u = apps.getOrPut(p) { AppUse(p) }
            u.opens += 1
            val inGoal = goals.any { g ->
                val gEnd = if (g.end > 0L) g.end else g.start + (g.asked + g.extra) * 60_000L
                g.pkg == p && curStart >= g.start - 15_000L && curStart <= gEnd + 60_000L
            }
            val afterNotif = !inGoal && notifs.any { it.first == p && it.second in (curStart - 120_000L)..curStart }
            if (inGoal) u.goal += sec
            else if (afterNotif) { u.notif += sec; u.nOpens += 1 }
            else u.out += sec
            if (base in DISTRACT) {
                var t = s
                while (t < endMs) {
                    val z = Instant.ofEpochMilli(t).atZone(zone)
                    val hourEnd = z.toLocalDate().atTime(z.hour, 0).plusHours(1).atZone(zone).toInstant().toEpochMilli()
                    val stop = minOf(endMs, hourEnd)
                    secs[z.hour] += ((stop - t) / 1000L).toInt()
                    t = stop
                }
            }
        }

        val e = UsageEvents.Event()
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            val t = e.timeStamp
            when (e.eventType) {
                1 -> { // app foi para a frente
                    any = true
                    if (cur != e.packageName) {
                        close(t)
                        cur = e.packageName
                        curStart = t
                    }
                }
                2 -> if (cur == e.packageName) close(t) // app saiu da frente
                16 -> close(t) // tela desligou
            }
        }
        close(to)
        if (!any) return null
        val hours = IntArray(24) { secs[it] / 60 }
        return DayUse(apps, hours)
    }

    private fun toJson(u: DayUse): String {
        val a = JSONObject()
        for ((p, x) in u.apps) a.put(p, JSONArray().put(x.goal).put(x.notif).put(x.out).put(x.opens).put(x.nOpens))
        val h = JSONArray()
        for (v in u.hours) h.put(v)
        return JSONObject().put("a", a).put("h", h).toString()
    }

    private fun parse(s: String): DayUse? {
        return try {
            val o = JSONObject(s)
            if (!o.has("a")) return null
            val a = o.getJSONObject("a")
            val apps = HashMap<String, AppUse>()
            val keys = a.keys()
            while (keys.hasNext()) {
                val p = keys.next()
                val arr = a.getJSONArray(p)
                val u = AppUse(p)
                u.goal = arr.getInt(0)
                u.notif = arr.getInt(1)
                u.out = arr.getInt(2)
                u.opens = arr.getInt(3)
                u.nOpens = arr.optInt(4, 0)
                apps[p] = u
            }
            val h = o.getJSONArray("h")
            val hours = IntArray(24) { i -> if (i < h.length()) h.getInt(i) else 0 }
            DayUse(apps, hours)
        } catch (e: Exception) { null }
    }
}
