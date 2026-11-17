package com.gabriel.focotdah.domain

import java.time.DayOfWeek

/** Quando a tarefa acontece: uma vez (hoje, amanhã, num dia) ou repetindo (todo dia, toda segunda...). */
data class Sched(val once: Boolean, val days: Set<DayOfWeek>, val startMin: Int, val label: String)

/** "Criar tarefa ..." pela voz. Campos vazios são perguntados depois. */
data class NewTaskAsk(val title: String, val minutes: Int?, val sched: Sched?) : Ask()

/** "Terminei o inglês": concluir uma tarefa pelo nome. */
data class FinishNamedAsk(val id: String) : Ask()

/** Frases de criar tarefa: título, tempo (1 a 240 min) e quando. Só calcula; a tela guarda. */
object TaskTalk {
    private val CREATE = listOf(
        "criar uma tarefa", "criar tarefa", "cria uma tarefa", "cria tarefa", "crie uma tarefa", "crie tarefa",
        "nova tarefa", "uma nova tarefa", "adicionar uma tarefa", "adicionar tarefa", "adiciona uma tarefa", "adiciona tarefa",
        "adicione uma tarefa", "incluir tarefa", "incluir uma tarefa", "registrar tarefa", "agendar tarefa", "marcar tarefa",
        "criar atividade", "nova atividade", "adicionar atividade", "cria atividade",
        "colocar uma tarefa", "coloca uma tarefa", "colocar tarefa", "poe uma tarefa", "bota uma tarefa", "inserir tarefa", "tarefa nova", "criar tarefa nova", "adicionar na rotina", "adiciona na rotina", "colocar na rotina", "coloca na rotina", "poe na rotina", "bota na rotina", "incluir na rotina", "inclui na rotina", "cria uma atividade", "criar uma atividade", "adicionar uma atividade", "adiciona uma atividade", "nova rotina"
    ).map { it.split(" ") }.sortedByDescending { it.size }

    private val NUM = mapOf(
        "um" to 1, "uma" to 1, "dois" to 2, "duas" to 2, "tres" to 3, "quatro" to 4, "cinco" to 5, "seis" to 6, "sete" to 7,
        "oito" to 8, "nove" to 9, "dez" to 10, "onze" to 11, "doze" to 12, "treze" to 13, "quatorze" to 14, "quinze" to 15, "dezesseis" to 16, "dezessete" to 17, "dezoito" to 18, "dezenove" to 19,
        "vinte" to 20, "trinta" to 30, "quarenta" to 40, "cinquenta" to 50, "sessenta" to 60
    )
    private val DAYS = mapOf(
        "segunda" to DayOfWeek.MONDAY, "terca" to DayOfWeek.TUESDAY, "quarta" to DayOfWeek.WEDNESDAY, "quinta" to DayOfWeek.THURSDAY,
        "sexta" to DayOfWeek.FRIDAY, "sabado" to DayOfWeek.SATURDAY, "domingo" to DayOfWeek.SUNDAY
    )
    private val PT = mapOf(
        DayOfWeek.MONDAY to "segunda", DayOfWeek.TUESDAY to "terça", DayOfWeek.WEDNESDAY to "quarta", DayOfWeek.THURSDAY to "quinta",
        DayOfWeek.FRIDAY to "sexta", DayOfWeek.SATURDAY to "sábado", DayOfWeek.SUNDAY to "domingo"
    )

    private class W(val raw: String, val n: String)

    private fun words(text: String): List<W> = mergeW(rawWords(text))

    private val TENS = mapOf("vinte" to 20, "trinta" to 30, "quarenta" to 40, "cinquenta" to 50, "sessenta" to 60)

    /** "vinte e cinco" vira um número só: 25. */
    private fun mergeW(w: List<W>): List<W> {
        val out = ArrayList<W>()
        var i = 0
        while (i < w.size) {
            val a = TENS[w[i].n]
            val u = if (a != null && i + 2 < w.size && w[i + 1].n == "e") NUM[w[i + 2].n] else null
            if (a != null && u != null && u in 1..9) {
                out.add(W(w[i].raw + " e " + w[i + 2].raw, (a + u).toString()))
                i += 3
            } else {
                out.add(w[i])
                i += 1
            }
        }
        return out
    }

    private fun rawWords(text: String): List<W> =
        text.replace(Regex("[,;:!?]+"), " ").trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            .map { W(it, Voice.norm(it).replace(" ", "")) }.filter { it.n.isNotEmpty() }

    private fun num(n: String): Int? = n.toIntOrNull() ?: NUM[n]

    /** Tira o tempo ("15 minutos", "meia hora", "1 hora") e devolve os minutos e o resto. */
    private fun takeMinutes(w: List<W>): Pair<Int?, List<W>> {
        for (i in w.indices) {
            val v = num(w[i].n)
            val nx = w.getOrNull(i + 1)?.n
            if (v != null && nx != null && nx in setOf("min", "mins", "minuto", "minutos", "minutinho", "minutinhos", "minutao")) return Pair(v.coerceIn(1, 240), drop(w, i, 2))
            if (v != null && nx != null && nx in setOf("hora", "horas") && w.getOrNull(i - 1)?.n != "as") return Pair((v * 60).coerceIn(1, 240), drop(w, i, 2))
            val m = Regex("^(\\d{1,3})(min|mins)$").find(w[i].n)
            if (m != null) return Pair(m.groupValues[1].toInt().coerceIn(1, 240), drop(w, i, 1))
            if ((w[i].n == "um" || w[i].n == "uns") && nx == "quarto" && w.getOrNull(i + 2)?.n == "de" && w.getOrNull(i + 3)?.n.orEmpty() in setOf("hora", "horas")) return Pair(15, drop(w, i, 4))
            if (w[i].n == "meia" && (nx == "hora" || nx == "horinha")) return Pair(30, drop(w, i, 2))
            if (w[i].n == "uma" && nx == "horinha") return Pair(60, drop(w, i, 2))
        }
        return Pair(null, w)
    }

    private fun drop(w: List<W>, from: Int, count: Int): List<W> {
        var f = from
        if (f > 0 && w[f - 1].n in setOf("por", "durante", "em", "de", "com", "uns", "mais")) f -= 1
        return w.subList(0, f) + w.subList(from + count, w.size)
    }

    /** Tira "às 15h", "15h30", "as 8 horas" e devolve minutos desde meia-noite e o resto. */
    private val DAYPART: List<Pair<List<String>, Int>> = listOf(
        listOf("depois", "do", "almoco") to 13 * 60, listOf("antes", "de", "dormir") to 22 * 60,
        listOf("de", "manha") to 8 * 60, listOf("pela", "manha") to 8 * 60,
        listOf("de", "tarde") to 14 * 60, listOf("a", "tarde") to 14 * 60, listOf("pela", "tarde") to 14 * 60,
        listOf("de", "noite") to 20 * 60, listOf("a", "noite") to 20 * 60, listOf("pela", "noite") to 20 * 60,
        listOf("meio", "dia") to 12 * 60, listOf("no", "almoco") to 12 * 60 + 30
    ).sortedByDescending { it.first.size }

    /** Depois da hora: "e meia", "da tarde", "da noite", "da manhã". Devolve (minutos a somar, palavras a tirar). */
    private fun suffix(w: List<W>, at: Int, h: Int): Pair<Int, Int> {
        var add = 0
        var used = 0
        if (w.getOrNull(at)?.n == "e" && w.getOrNull(at + 1)?.n == "meia") { add += 30; used += 2 }
        if (w.getOrNull(at + used)?.n == "da") {
            val part = w.getOrNull(at + used + 1)?.n.orEmpty()
            if (part == "manha" || part == "madrugada") used += 2
            else if (part == "tarde" || part == "noite") { if (h in 1..11) add += 12 * 60; used += 2 }
        }
        return Pair(add, used)
    }

    private fun takeHour(w: List<W>): Pair<Int?, List<W>> {
        for (i in w.indices) {
            val m = Regex("^(\\d{1,2})h(\\d{2})?$").find(w[i].n)
            if (m != null) {
                val h = m.groupValues[1].toInt()
                if (h in 0..23) {
                    val pre = i > 0 && w[i - 1].n == "as"
                    val from = if (pre) i - 1 else i
                    val (add, extra) = suffix(w, i + 1, h)
                    val mins = h * 60 + (m.groupValues[2].ifEmpty { "0" }).toInt() + add
                    return Pair(mins, w.subList(0, from) + w.subList(minOf(i + 1 + extra, w.size), w.size))
                }
            }
            if ((w[i].n == "as" || w[i].n == "a") && i + 1 < w.size) {
                val h = num(w[i + 1].n)
                if (h != null && h in 0..23) {
                    val unit = w.getOrNull(i + 2)?.n
                    val used = if (unit == "horas" || unit == "hora" || unit == "h") 3 else 2
                    val (add, extra) = suffix(w, i + used, h)
                    return Pair(h * 60 + add, w.subList(0, i) + w.subList(minOf(i + used + extra, w.size), w.size))
                }
            }
        }
        for ((p, mm) in DAYPART) {
            for (i in 0..w.size - p.size) {
                if (p.indices.all { w[i + it].n == p[it] }) return Pair(mm, dropAt(w, i, p.size))
            }
        }
        return Pair(null, w)
    }

    private fun dropAt(w: List<W>, from: Int, count: Int) = w.subList(0, from) + w.subList(from + count, w.size)

    /** Tira o quando ("hoje", "amanhã", "todo dia", "toda segunda", "dias úteis", "na sexta"). */
    private fun takeWhen(w: List<W>, today: DayOfWeek, startMin: Int): Pair<Sched?, List<W>> {
        val n = w.map { it.n }
        fun find(vararg p: String): Int {
            for (ph in p) {
                val pw = ph.split(" ")
                for (i in 0..n.size - pw.size) if (pw.indices.all { n[i + it] == pw[it] }) return i * 100 + pw.size
            }
            return -1
        }
        fun cut(code: Int): List<W> = dropAt(w, code / 100, code % 100)
        val all = DayOfWeek.values().toSet()
        find("todos os dias", "todo dia", "todo santo dia", "diariamente", "diaria", "diario").let {
            if (it >= 0) return Pair(Sched(false, all, startMin, "todo dia"), cut(it))
        }
        find("dias uteis", "de segunda a sexta", "durante a semana").let {
            if (it >= 0) return Pair(Sched(false, DayOfWeek.values().filter { d -> d.value <= 5 }.toSet(), startMin, "dias úteis"), cut(it))
        }
        find("fim de semana", "finais de semana", "fins de semana").let {
            if (it >= 0) return Pair(Sched(false, setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), startMin, "fim de semana"), cut(it))
        }
        // "toda segunda", "todas as terças", "às segundas"
        for ((k, d) in DAYS) {
            val i = n.indexOfFirst { it == k || it == k + "s" }
            if (i >= 0) {
                val rep = i > 0 && (n[i - 1] in setOf("toda", "todas", "todo", "todos", "cada") || n[i].endsWith("s") || (i > 1 && n[i - 2] in setOf("toda", "todas")))
                var from = i
                var count = 1
                if (i > 0 && n[i - 1] in setOf("toda", "todas", "todo", "todos", "cada", "na", "no", "nas", "nos", "para", "pra", "de", "as", "na")) { from = i - 1; count = 2 }
                if (from > 0 && n[from] == "as" && n[from - 1] in setOf("todas")) { from -= 1; count += 1 }
                return Pair(Sched(!rep, setOf(d), startMin, if (rep) "toda " + PT[d] else "na " + PT[d]), dropAt(w, from, count))
            }
        }
        find("amanha", "pra amanha", "para amanha").let {
            if (it >= 0) return Pair(Sched(true, setOf(today.plus(1)), startMin, "amanhã"), cut(it))
        }
        find("hoje", "pra hoje", "para hoje").let {
            if (it >= 0) return Pair(Sched(true, setOf(today), startMin, "hoje"), cut(it))
        }
        return Pair(null, w)
    }

    /** Frase inteira de criar tarefa, ou null se não for isso. [today] decide o "amanhã". */
    fun create(raw: List<String>, today: DayOfWeek): Ask? {
        val w = mergeW(raw.map { W(it, Voice.norm(it).replace(" ", "")) }.filter { it.n.isNotEmpty() })
        for (p in CREATE) {
            if (w.size >= p.size && p.indices.all { w[it].n == p[it] }) {
                val rest = w.subList(p.size, w.size)
                val (mins, r1) = takeMinutes(rest)
                val (hour, r2) = takeHour(r1)
                val (sched, r3) = takeWhen(r2, today, hour ?: 0)
                val s = sched ?: if (hour != null) Sched(true, setOf(today), hour, "hoje") else null
                return NewTaskAsk(title(r3), mins, s)
            }
        }
        return null
    }

    private val LEAD = setOf("para", "pra", "de", "que", "chamada", "chamado", "chamar", "com", "o", "nome", "sobre", "a", "ser", "e", "do", "da", "dizendo")

    private fun title(w: List<W>): String {
        var r = w
        while (r.isNotEmpty() && r[0].n in LEAD) r = r.subList(1, r.size)
        while (r.isNotEmpty() && r.last().n in LEAD) r = r.subList(0, r.size - 1)
        return r.joinToString(" ") { it.raw }.trim()
    }

    /** Resposta curta com o tempo: "15 minutos", "meia hora", "vinte". */
    fun parseMinutes(text: String): Int? {
        val w = words(text)
        takeMinutes(w).first?.let { return it }
        if (w.size == 1) num(w[0].n)?.let { if (it >= 1) return it.coerceIn(1, 240) }
        return null
    }

    /** Resposta curta com o quando: "hoje", "amanhã", "todo dia", "toda segunda às 8h". */
    fun parseWhen(text: String, today: DayOfWeek): Sched? {
        val w = words(text)
        val (hour, r) = takeHour(w)
        val (s, _) = takeWhen(r, today, hour ?: 0)
        return s ?: if (hour != null) Sched(true, setOf(today), hour, "hoje") else null
    }

    private val SEARCH_LEAD = setOf(
        "eu", "quero", "queria", "gostaria", "de", "pesquisar", "pesquisa", "buscar", "busca", "procurar", "procura", "ver", "assistir",
        "comprar", "sobre", "por", "pelo", "pela", "o", "a", "os", "as", "um", "uma", "algo", "videos", "video", "preciso", "vou", "para", "pra",
        "achar", "olhar", "que", "e"
    )

    /** Limpa o objetivo falado para virar pesquisa: "eu quero pesquisar sobre Python" vira "Python". */
    fun cleanSearch(text: String): String {
        var w = words(text)
        while (w.size > 1 && w[0].n in SEARCH_LEAD) w = w.subList(1, w.size)
        return w.joinToString(" ") { it.raw }.trim()
    }
}
