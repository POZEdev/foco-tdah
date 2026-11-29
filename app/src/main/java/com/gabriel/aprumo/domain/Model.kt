package com.gabriel.aprumo.domain

/** Tarefa do dia. start e dur em minutos; start é o minuto do dia (19h10 = 1150). */
data class Task(
    val id: Long,
    val title: String,
    val start: Int,
    val dur: Int,
    val first: String,
    val started: Boolean,
    val done: Boolean
)

/** Aviso guardado. A tela de destino (contentIntent) fica só na memória, em HeldBox. */
data class Held(val id: Long, val pkg: String, val label: String, val title: String, val text: String, val ms: Long)

/** Perfil do momento. */
enum class Profile(val label: String) {
    WORK("Trabalho"),
    HOME("Casa"),
    STUDY("Estudo e bebê")
}

object Clock {
    fun hhmm(min: Int): String {
        val h = min / 60
        val m = min % 60
        return if (m == 0) h.toString() + "h" else h.toString() + "h" + (if (m < 10) "0" else "") + m
    }

    fun minuteOfDay(ms: Long): Int {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = ms
        return c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
    }

    fun isWeekday(ms: Long): Boolean {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = ms
        val d = c.get(java.util.Calendar.DAY_OF_WEEK)
        return d != java.util.Calendar.SATURDAY && d != java.util.Calendar.SUNDAY
    }
}

/** Perfil pelo horário: Trabalho em dia útil das 8h às 17h, Casa fora disso. Estudo e bebê é manual. */
object Schedule {
    const val WORK_START = 8 * 60
    const val WORK_END = 17 * 60

    fun autoProfile(ms: Long): Profile {
        val m = Clock.minuteOfDay(ms)
        return if (Clock.isWeekday(ms) && m >= WORK_START && m < WORK_END) Profile.WORK else Profile.HOME
    }
}
