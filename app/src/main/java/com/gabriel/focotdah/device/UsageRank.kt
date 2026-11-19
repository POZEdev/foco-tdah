package com.gabriel.focotdah.device

import android.app.usage.UsageStatsManager
import android.content.Context

/**
 * Quanto cada app foi usado nos últimos 14 dias (em minutos), com um bônus para o que foi usado
 * nas últimas 24 horas. Serve para ordenar os grupos e os apps por "mais usados e mais recentes".
 */
object UsageRank {
    private var cache: Map<String, Double> = emptyMap()
    private var at = 0L

    /** Os apps usados por último nas últimas 24 horas, do mais recente para o mais antigo. */
    fun recent(c: Context, max: Int): List<String> {
        if (!Watcher.accessOn(c)) return emptyList()
        return try {
            val now = System.currentTimeMillis()
            val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            usm.queryAndAggregateUsageStats(now - 24L * 3_600_000L, now)
                .filter { it.value.lastTimeUsed > 0 && it.value.totalTimeInForeground > 0 }
                .entries.sortedByDescending { it.value.lastTimeUsed }
                .map { it.key }
                .take(max)
        } catch (e: Exception) { emptyList() }
    }

    fun scores(c: Context): Map<String, Double> {
        val now = System.currentTimeMillis()
        if (now - at < 10 * 60_000L && cache.isNotEmpty()) return cache
        if (!Watcher.accessOn(c)) return emptyMap()
        val out = HashMap<String, Double>()
        try {
            val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val stats = usm.queryAndAggregateUsageStats(now - 14L * 24 * 3_600_000L, now)
            for ((pkg, st) in stats) {
                var v = st.totalTimeInForeground / 60_000.0
                if (now - st.lastTimeUsed < 24 * 3_600_000L) v += 60.0
                if (v > 0) out[pkg] = v
            }
        } catch (e: Exception) { }
        cache = out
        at = now
        return out
    }
}
