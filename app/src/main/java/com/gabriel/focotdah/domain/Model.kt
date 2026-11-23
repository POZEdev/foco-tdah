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

    /** 6.30: avisos da familia e da agua viram atividades da linha do dia; mais as tarefas da mudanca. */
    fun v630(): List<Todo> {
        val out = mutableListOf<Todo>()
        out.add(
            Todo(
                id = "bomdia_fam", title = "Bom dia para a família", minutes = 7,
                firstStep = "Abrir cada conversa com o texto pronto e só enviar",
                startMin = 8 * 60, endMin = 11 * 60, priority = 2
            )
        )
        Family.WINDOWS.forEachIndexed { i, w ->
            val start = w.hour * 60 + w.minute
            val names = Family.terms(w.who)
            out.add(
                Todo(
                    id = "fam_" + i, title = "Pausa de 7 min: " + names, minutes = 7,
                    firstStep = "Beber água, alongar e falar com " + names,
                    days = WEEKDAYS, startMin = start, endMin = start + 45, priority = 2
                )
            )
        }
        for (h in listOf(8, 10, 12, 13, 16, 17, 18, 19, 20, 21)) {
            out.add(
                Todo(
                    id = "agua_" + h, title = "Pausa da água", minutes = 2,
                    firstStep = "Um ou dois copos de 160 ml e um alongamento de 30 s",
                    startMin = h * 60, endMin = h * 60 + 60, priority = 4
                )
            )
        }
        out.add(
            Todo(
                id = "vistoria_hora", title = "Confirmar com a dona o horário da vistoria (sábado 28/11)", minutes = 10,
                firstStep = "Mandar mensagem para a dona do apartamento e combinar o horário",
                kind = Kind.CONTACT, once = true, priority = 0
            )
        )
        out.add(
            Todo(
                id = "vistoria", title = "Vistoria do apartamento", minutes = 60,
                firstStep = "Chegar no horário combinado com a dona e conferir tudo",
                once = true, days = setOf(DayOfWeek.SATURDAY), priority = 0
            )
        )
        out.add(
            Todo(
                id = "fiorino_alugar", title = "Alugar a Fiorino para domingo (29/11)", minutes = 15,
                firstStep = "Ligar ou chamar quem aluga e fechar o valor",
                kind = Kind.CONTACT, once = true, priority = 1
            )
        )
        out.add(
            Todo(
                id = "fiorino_viagem", title = "Mudança: bate-volta com a Fiorino", minutes = 240,
                firstStep = "Carregar a Fiorino e seguir para Resende",
                once = true, days = setOf(DayOfWeek.SUNDAY), priority = 0
            )
        )
        out.add(
            Todo(
                id = "eletricista_contato", title = "Pegar com o Dante o contato do eletricista", minutes = 10,
                firstStep = "Mandar mensagem para o Dante pedindo o contato",
                kind = Kind.CONTACT, once = true, priority = 1
            )
        )
        out.add(
            Todo(
                id = "eletricista_carro", title = "Levar o carro ao eletricista (ABS)", minutes = 120,
                firstStep = "Combinar o horário e levar o carro",
                once = true, afterId = "eletricista_contato",
                days = setOf(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY), priority = 1
            )
        )
        out.add(
            Todo(
                id = "pintar_sala", title = "Lixar e pintar a sala e a cozinha", minutes = 90,
                firstStep = "Forrar o chão, lixar e começar a pintura",
                once = true, priority = 2
            )
        )
        out.add(
            Todo(
                id = "pintar_quarto", title = "Passar massa, lixar e pintar o quarto", minutes = 90,
                firstStep = "Passar a massa nas falhas da parede",
                once = true, priority = 2
            )
        )
        return out
    }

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
