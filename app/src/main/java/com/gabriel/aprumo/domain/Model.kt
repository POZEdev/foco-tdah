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

/**
 * Rotina: algo que se repete e aparece sozinho na linha do Dia.
 * kind: bomdia, agua, avisos, ligar ou normal. days: máscara de dias (bit 0 = domingo ... bit 6 = sábado).
 */
data class Routine(val id: Long, val title: String, val kind: String, val times: List<Int>, val days: Int) {
    fun onDay(dayOfWeek: Int): Boolean = (days and (1 shl (dayOfWeek - 1))) != 0
}

/** Uma linha da linha do Dia que vem de uma rotina. */
data class DayItem(val time: Int, val title: String, val sub: String, val kind: String, val routineId: Long, val done: Boolean)

/** Ideia guardada. sent = já mandada ao Claude. */
data class Idea(val id: Long, val text: String, val ms: Long, val sent: Boolean)

/** Pessoa da família: o telefone vai com DDI (55...). msg vazio usa a mensagem padrão da pessoa. */
data class Contact(val key: String, val name: String, val phone: String, val on: Boolean, val msg: String)

/** Grupo de apps. cat vazio = cada app com a sua regra. */
data class Group(val id: Long, val name: String, val cat: String, val hideWork: Boolean, val members: List<String>)

/** Local da previsão do tempo. */
data class Place(val name: String, val lat: Double, val lon: Double)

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

    fun dayOfWeek(ms: Long): Int {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = ms
        return c.get(java.util.Calendar.DAY_OF_WEEK)
    }

    fun isWeekday(ms: Long): Boolean {
        val d = dayOfWeek(ms)
        return d != java.util.Calendar.SATURDAY && d != java.util.Calendar.SUNDAY
    }

    fun dayKey(ms: Long): String {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = ms
        return c.get(java.util.Calendar.YEAR).toString() + "-" + c.get(java.util.Calendar.DAY_OF_YEAR)
    }

    /** "20h" ou "20h30" a partir de texto como "19:10", "19h10" ou "19". Devolve o minuto do dia ou null. */
    fun parse(s: String): Int? {
        val t = s.trim().lowercase().replace("h", ":").replace(".", ":")
        if (t.isEmpty()) return null
        val parts = t.split(":")
        val h = parts[0].trim().toIntOrNull() ?: return null
        val m = if (parts.size > 1 && parts[1].isNotBlank()) (parts[1].trim().toIntOrNull() ?: return null) else 0
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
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
