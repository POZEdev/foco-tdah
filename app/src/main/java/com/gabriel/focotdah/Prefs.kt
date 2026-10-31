package com.gabriel.focotdah

import android.content.Context
import java.util.Calendar

class Prefs(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("foco", Context.MODE_PRIVATE)

    /** Momento (epoch ms) em que a sessão de foco termina. */
    var sessionEnd: Long
        get() = sp.getLong("sessionEnd", 0L)
        set(v) {
            sp.edit().putLong("sessionEnd", v).apply()
        }

    /** Pacotes de apps liberados durante o foco. */
    var allowed: Set<String>
        get() = HashSet(sp.getStringSet("allowed", emptySet()) ?: emptySet())
        set(v) {
            sp.edit().putStringSet("allowed", HashSet(v)).apply()
        }

    /** Apps que distraem: a cada 3 minutos neles, o app pergunta o que está acontecendo. */
    var watched: Set<String>
        get() {
            if (!sp.contains("watched")) return DEFAULT_WATCHED.toSet()
            return HashSet(sp.getStringSet("watched", emptySet()) ?: emptySet())
        }
        set(v) {
            sp.edit().putStringSet("watched", HashSet(v)).apply()
        }

    var pin: String
        get() = sp.getString("pin", "") ?: ""
        set(v) {
            sp.edit().putString("pin", v).apply()
        }

    var scheduleOn: Boolean
        get() = sp.getBoolean("scheduleOn", false)
        set(v) {
            sp.edit().putBoolean("scheduleOn", v).apply()
        }

    var startHour: Int
        get() = sp.getInt("startHour", 8)
        set(v) {
            sp.edit().putInt("startHour", v).apply()
        }

    var endHour: Int
        get() = sp.getInt("endHour", 17)
        set(v) {
            sp.edit().putInt("endHour", v).apply()
        }

    /** Até quando um app fica bloqueado depois de "estou procrastinando". */
    fun blockedUntil(pkg: String): Long = sp.getLong("blk_$pkg", 0L)

    fun setBlocked(pkg: String, until: Long) {
        sp.edit().putLong("blk_$pkg", until).apply()
    }

    /** Até quando o app fica sem perguntas depois de "estou estudando". */
    fun studyUntil(pkg: String): Long = sp.getLong("stu_$pkg", 0L)

    fun setStudy(pkg: String, until: Long) {
        sp.edit().putLong("stu_$pkg", until).apply()
    }

    fun sessionActive(): Boolean = System.currentTimeMillis() < sessionEnd

    fun scheduleActive(): Boolean {
        if (!scheduleOn) return false
        val c = Calendar.getInstance()
        val day = c.get(Calendar.DAY_OF_WEEK)
        if (day == Calendar.SATURDAY || day == Calendar.SUNDAY) return false
        val hour = c.get(Calendar.HOUR_OF_DAY)
        return hour >= startHour && hour < endHour
    }

    fun focusActive(): Boolean = sessionActive() || scheduleActive()

    companion object {
        const val CHECK_MS = 3 * 60_000L
        const val BLOCK_MS = 25 * 60_000L
        const val STUDY_MS = 25 * 60_000L

        val DEFAULT_WATCHED = listOf(
            "com.google.android.youtube",
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.facebook.katana",
            "com.twitter.android",
            "com.reddit.frontpage",
            "com.kwai.video",
            "com.snapchat.android"
        )
    }
}
