package com.gabriel.focotdah.domain

import java.time.DayOfWeek

/** Tipo de atividade: prática (estudo/hábito), contato (ligar/visitar) ou tarefa avulsa. */
enum class Kind { PRACTICE, CONTACT, TASK }

/**
 * Uma atividade planejada. "Janela" em vez de hora exata: startMin/endMin são minutos do dia.
 * perWeek = uma vez por semana (em vez de por dia); once = só uma vez na vida.
 * offWork = não aparece no horário de trabalho.
 * afterId = só aparece depois de a atividade indicada estar feita (ex.: piano depois do inglês).
 */
data class Todo(
    val id: String,
    val title: String,
    val minutes: Int,
    val firstStep: String,
    val kind: Kind = Kind.TASK,
    val days: Set<DayOfWeek> = DayOfWeek.values().toSet(),
    val startMin: Int = 0,
    val endMin: Int = 24 * 60,
    val perWeek: Boolean = false,
    val once: Boolean = false,
    val offWork: Boolean = false,
    val afterId: String? = null,
    val priority: Int = 5,
    val active: Boolean = true
)

/** Registro de uma atividade concluída. */
data class DoneEntry(val id: String, val epochMs: Long, val minutes: Int)

/** Estado derivado do registro: o que já foi feito hoje, na semana e alguma vez, e o que foi remarcado. */
data class DayState(
    val doneToday: Set<String>,
    val doneThisWeek: Set<String>,
    val doneEver: Set<String>,
    val skipUntil: Map<String, Long>
)

/** Atividades iniciais do Gabriel. Dias e janelas são suposições a ajustar com o uso. */
object Defaults {
    private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    private val WEEKDAYS = setOf(
        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
    )

    fun todos(): List<Todo> = listOf(
        Todo(
            id = "fotos", title = "Fotografar o livro de inglês e as partituras", minutes = 20,
            firstStep = "Abrir a câmera e fotografar as páginas em ordem",
            kind = Kind.TASK, once = true, offWork = true, priority = 2
        ),
        Todo(
            id = "ingles", title = "Inglês com o livro físico", minutes = 15,
            firstStep = "Abrir o livro na página marcada e ler o primeiro item",
            kind = Kind.PRACTICE, offWork = true, priority = 3
        ),
        Todo(
            id = "pais", title = "Ligar para os pais na França (vídeo)", minutes = 30,
            firstStep = "Chamar por vídeo no WhatsApp",
            kind = Kind.CONTACT, days = WEEKEND, startMin = 9 * 60, endMin = 18 * 60,
            perWeek = true, offWork = true, priority = 4
        ),
        Todo(
            id = "python", title = "Python: ler e explicar um código", minutes = 20,
            firstStep = "Abrir um script do Copilot e explicar cada linha em voz alta",
            kind = Kind.PRACTICE, days = WEEKDAYS, offWork = true, afterId = "ingles", priority = 5
        ),
        Todo(
            id = "piano", title = "Piano: tocar o que já sei (recompensa)", minutes = 10,
            firstStep = "Sentar ao piano e tocar a introdução de Don't Stop Believin'",
            kind = Kind.PRACTICE, offWork = true, afterId = "ingles", priority = 6
        ),
        Todo(
            id = "avos_visita", title = "Visitar os avós", minutes = 45,
            firstStep = "Ir a pé até a casa deles e perguntar o que estão precisando",
            kind = Kind.CONTACT, days = WEEKEND, startMin = 9 * 60, endMin = 19 * 60,
            perWeek = true, offWork = true, priority = 7
        ),
        Todo(
            id = "avos_ligacao", title = "Ligar para os avós: ver como estão", minutes = 10,
            firstStep = "Ligar e ouvir como foi a semana e se precisam de ajuda",
            kind = Kind.CONTACT, startMin = 9 * 60, endMin = 19 * 60,
            perWeek = true, offWork = true, priority = 8
        )
    )
}
