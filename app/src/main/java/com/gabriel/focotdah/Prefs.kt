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
}
