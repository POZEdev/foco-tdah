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
    val active: Boolean = true,
    /** Meta semanal sem dia fixo (ex.: 3 vezes por semana). 0 = sem meta. */
    val timesPerWeek: Int = 0
)

/** Registro de uma atividade concluída. */
data class DoneEntry(val id: String, val epochMs: Long, val minutes: Int, val title: String = "")

/** Um atalho rápido da tela Hoje: conversa (WhatsApp), atalho de um app (luz, cena, câmera) ou o próprio app. */
data class Quick(val kind: String, val pkg: String, val id: String, val label: String)

/** Estado derivado do registro: o que já foi feito hoje, na semana e alguma vez, e o que foi remarcado. */
data class DayState(
    val doneToday: Set<String>,
    val doneThisWeek: Set<String>,
    val doneEver: Set<String>,
    val skipUntil: Map<String, Long>,
    /** Quantas vezes cada atividade foi feita nesta semana. */
    val weekCount: Map<String, Int> = emptyMap()
)

/** Atividades iniciais do Gabriel. Dias e janelas são suposições a ajustar com o uso. */
object Defaults {
    private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    private val WEEKDAYS = setOf(
        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
    )

    /** Bloco diário logo depois do trabalho: o WhatsApp fica liberado só enquanto ele estiver em andamento. */
    fun mensagens(): Todo = Todo(
        id = "mensagens", title = "Mensagens e ligações", minutes = 20,
        firstStep = "Responder as mensagens e ligar para quem precisa. O WhatsApp fica liberado nestes minutos",
        kind = Kind.CONTACT, offWork = true, priority = 0
    )

    fun todos(): List<Todo> = listOf(
        mensagens(),
        Todo(
            id = "avo_forro", title = "Falar com o avô: loja de forro e Pix", minutes = 10,
            firstStep = "Ligar para o avô antes do almoço e confirmar que ele fez o Pix de entrada para a loja do forro",
            kind = Kind.CONTACT, once = true, startMin = 8 * 60, priority = 0
        ),
        Todo(
            id = "valdilene", title = "Falar com a Valdilene sobre mudar para a casa dela e alinhar com o Lucas", minutes = 20,
            firstStep = "Chamar a Valdilene e explicar o plano da mudança",
            kind = Kind.CONTACT, once = true, priority = 1
        ),
        Todo(
            id = "laje", title = "Avisar o Laje que já alinhei com a Valdilene e passar a data da mudança", minutes = 10,
            firstStep = "Mandar mensagem ao Laje com a data da mudança",
            kind = Kind.CONTACT, once = true, afterId = "valdilene", priority = 1
        ),
        Todo(
            id = "forro_inicio", title = "O forro começa hoje: confirmar com o avô", minutes = 10,
            firstStep = "Perguntar ao avô se tudo certo para começar por volta das 14h, quando o Guilherme volta da escola",
            kind = Kind.CONTACT, days = setOf(DayOfWeek.TUESDAY), startMin = 13 * 60, once = true, priority = 0
        ),
        Todo(
            id = "fotos", title = "Fotografar o livro de inglês e as partituras", minutes = 20,
            firstStep = "Abrir a câmera e fotografar as páginas em ordem",
            kind = Kind.TASK, once = true, offWork = true, priority = 2
        ),
        Todo(
            id = "ingles", title = "Inglês: Duolingo", minutes = 10,
            firstStep = "Abrir o Duolingo e fazer uma lição",
            kind = Kind.PRACTICE, offWork = true, priority = 3
        ),
        Todo(
            id = "exercicio", title = "Exercício: corrida ou calistenia", minutes = 20,
            firstStep = "Calçar o tênis: corrida de 20 min ou calistenia de 15 (flexão, agachamento, prancha)",
            kind = Kind.PRACTICE, offWork = true, priority = 4, timesPerWeek = 3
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
