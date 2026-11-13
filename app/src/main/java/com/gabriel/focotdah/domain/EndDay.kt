package com.gabriel.focotdah.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Uma linha do resumo do dia: o que foi feito e quanto tempo levou. */
data class DoneLine(val title: String, val minutes: Int)

/** Regras do fim de dia. Só calcula; quem mostra é a tela (ui). */
object EndDay {
    /** Hora a partir da qual o fim de dia aparece na tela Hoje. */
    const val START_HOUR = 20

    /** Hora do aviso discreto para fechar o dia. */
    const val REMINDER_HOUR = 21

    /** O que foi feito no dia [day], na ordem em que foi feito. Tarefas apagadas aparecem como "Tarefa concluída". */
    fun doneOn(log: List<DoneEntry>, todos: List<Todo>, day: LocalDate, zone: ZoneId): List<DoneLine> {
        val out = ArrayList<DoneLine>()
        for (e in log.sortedBy { it.epochMs }) {
            val d = Instant.ofEpochMilli(e.epochMs).atZone(zone).toLocalDate()
            if (d != day) continue
            val title = todos.firstOrNull { it.id == e.id }?.title ?: "Tarefa concluída"
            out.add(DoneLine(title, e.minutes))
        }
        return out
    }

    fun totalMinutes(lines: List<DoneLine>): Int = lines.sumOf { it.minutes }

    /** Frase de abertura do resumo, sem julgamento. */
    fun headline(count: Int): String = when (count) {
        0 -> "Hoje foi um dia de outras coisas"
        1 -> "Hoje você fez 1 coisa"
        else -> "Hoje você fez $count coisas"
    }

    /** O fim de dia aparece se já é noite e o dia ainda não foi fechado nem adiado. */
    fun showCard(hour: Int, closedToday: Boolean, laterToday: Boolean): Boolean =
        hour >= START_HOUR && !closedToday && !laterToday
}
