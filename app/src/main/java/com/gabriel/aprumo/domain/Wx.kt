package com.gabriel.aprumo.domain

/** Uma hora da previsão: hora do dia (0..23), temperatura, código do tempo e chance de chuva (%). */
data class WxHour(val hour: Int, val temp: Int, val code: Int, val rain: Int)

/** Um dia da previsão. */
data class WxDay(val label: String, val code: Int, val min: Int, val max: Int, val rain: Int)

/** Previsão de um local: agora, próximas horas (a partir da hora atual) e próximos dias (o primeiro é hoje). */
data class Wx(val temp: Int, val feels: Int, val code: Int, val hours: List<WxHour>, val days: List<WxDay>)

/** Textos curtos da previsão, sem Android. */
object WxText {
    fun icon(code: Int): String = com.gabriel.focotdah.domain.Weather.icon(code)

    fun name(code: Int): String = when (code) {
        0 -> "Céu limpo"
        1, 2 -> "Parcialmente nublado"
        3 -> "Nublado"
        45, 48 -> "Neblina"
        in 51..57 -> "Garoa"
        in 61..67, in 80..82 -> "Chuva"
        in 71..77, 85, 86 -> "Neve"
        in 95..99 -> "Tempestade"
        else -> "Tempo variável"
    }

    /** Primeira hora, entre as próximas, com chance de chuva de 50% ou mais. */
    fun rainHour(w: Wx): WxHour? = w.hours.firstOrNull { it.rain >= 50 }

    /** "chuva 16h", "chuva agora" ou "sem chuva". */
    fun rainChip(w: Wx): String {
        val h = rainHour(w) ?: return "sem chuva"
        return if (w.hours.isNotEmpty() && h.hour == w.hours[0].hour) "chuva agora" else "chuva " + h.hour + "h"
    }

    fun dayLabel(date: String, first: Boolean): String {
        if (first) return "Hoje"
        return try {
            val p = date.split("-")
            val c = java.util.Calendar.getInstance()
            c.set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt())
            val names = arrayOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")
            names[c.get(java.util.Calendar.DAY_OF_WEEK) - 1]
        } catch (e: Exception) { date }
    }
}
