package com.gabriel.focotdah.domain

/** O que o assistente entendeu de uma frase falada ou digitada. */
sealed class Ask {
    data class OpenApp(val pkg: String, val purpose: String, val minutes: Int?, val justOpen: Boolean) : Ask()
    /** where: youtube, ml, google, maps, waze, spotify ou play. */
    data class Search(val where: String, val query: String, val minutes: Int?) : Ask()
    data class Idea(val text: String) : Ask()
    object IdeaMode : Ask()
    data class Go(val screen: String) : Ask()
    data class StartTask(val id: String) : Ask()
    object FinishTask : Ask()
    object StopTask : Ask()
    object BabyOn : Ask()
    object BabyOff : Ask()
    object Next : Ask()
    object Clock : Ask()
    object NoticeCount : Ask()
    data class QuickOpen(val label: String) : Ask()
    /** hello, how, good, thanks, bye, help, who, struggle, praise, joke */
    data class Chat(val kind: String) : Ask()
    object Yes : Ask()
    object No : Ask()
    object Cancel : Ask()
    object Repeat : Ask()
    object Default : Ask()
    data class Minutes(val value: Int) : Ask()
    data class Unknown(val text: String) : Ask()
}

/** O que falta perguntar antes de abrir um app que pede propósito. */
enum class Step { PURPOSE, MINUTES, DONE }

/**
 * Entende frases do dia a dia sem IA, só com regras e um banco grande de jeitos de falar.
 * Sem Android: só calcula. Quem executa e quem fala é a tela.
 */
object Assistant {
    private class Tok(val raw: String, val n: String)

    private val NUM = mapOf(
        "um" to 1, "uma" to 1, "dois" to 2, "duas" to 2, "tres" to 3, "quatro" to 4, "cinco" to 5,
        "seis" to 6, "sete" to 7, "oito" to 8, "nove" to 9, "dez" to 10, "onze" to 11, "doze" to 12,
        "treze" to 13, "quatorze" to 14, "quinze" to 15, "dezesseis" to 16, "dezessete" to 17, "dezoito" to 18, "dezenove" to 19,
        "vinte" to 20, "trinta" to 30, "quarenta" to 40, "cinquenta" to 50, "sessenta" to 60
    )
    private val TENS = mapOf("vinte" to 20, "trinta" to 30, "quarenta" to 40, "cinquenta" to 50, "sessenta" to 60)
    private val UNITS = NUM.filter { it.value in 1..9 }
    private val MIN_UNIT = setOf("min", "mins", "minuto", "minutos", "minutinho", "minutinhos", "minutao")
    private val PRE_NUM = setOf("por", "durante", "em", "ate", "de", "com", "uns", "umas", "mais")

    private val YES = setOf(
        "sim", "claro", "pode", "pode sim", "isso", "isso mesmo", "ok", "okay", "certo", "beleza", "bora", "vamos",
        "com certeza", "positivo", "manda", "faz", "fechado", "confirmo", "confirmado", "uhum", "aham", "quero", "quero sim", "por favor", "pode ser", "pode mandar", "pode fazer", "pode abrir", "manda ver", "bora la", "vamo", "vamos la", "isso ai", "exato", "exatamente", "correto", "afirmativo", "sim por favor", "sim senhor", "claro que sim", "obvio", "ta", "ta bom", "tabom", "blz", "fechou", "pode crer", "demorou", "ta certo"
    )
    private val NO = setOf(
        "nao", "nao quero", "agora nao", "deixa", "deixa pra la", "deixa para la", "esquece", "esquece isso", "nenhum", "negativo",
        "nao obrigado", "nao precisa", "nada", "nao pode", "melhor nao", "nao quero nao", "nao nao", "nao pode ser", "nem", "jamais", "de jeito nenhum", "nao precisa nao", "agora nao da", "outra hora", "depois", "mais tarde", "deixa quieto", "deixa estar", "ja chega", "nao valeu", "nope", "nah"
    )
    private val CANCEL = setOf(
        "cancelar", "cancela", "cancele", "para", "parar", "pare", "fechar", "fecha", "feche", "sair", "chega", "fim",
        "encerrar", "encerra", "desistir", "desisto", "voltar atras", "para tudo", "pode parar", "pare tudo", "parar tudo", "fecha isso", "fecha ai", "sair daqui", "fechar assistente", "esquece tudo", "para ai"
    )
    private val REPEAT = setOf(
        "repete", "repetir", "repita", "de novo", "fala de novo", "pode repetir", "nao entendi", "nao ouvi", "como", "hein", "o que",
        "que", "como assim", "perdao", "o que voce disse", "repete por favor", "como e", "o que foi", "pode falar de novo", "repete isso", "de novo por favor", "nao entendi nada", "nao compreendi", "pode repetir isso", "falou o que"
    )
    private val DEFAULT = setOf(
        "padrao", "o padrao", "tanto faz", "qualquer", "qualquer um", "o de sempre", "normal", "o normal", "como sempre", "sem tempo", "pode ser o padrao", "o padrao mesmo", "pode ser o normal", "qualquer tempo", "qualquer coisa", "tanto faz pra mim", "tanto faz mesmo", "o mesmo", "o mesmo de sempre", "do jeito de sempre", "sem preferencia", "como quiser", "voce escolhe", "escolhe voce", "escolhe ai", "decide voce", "o que voce achar melhor", "deixo com voce"
    )

    private val HELLO = setOf(
        "oi", "ola", "opa", "e ai", "eai", "fala", "oi claude", "ola claude", "oi foco", "ola foco", "oi assistente", "ola assistente",
        "bom dia", "boa tarde", "boa noite", "e ai claude", "salve", "hey", "ei", "alo", "fala ai", "oie", "oii", "oiee", "eae", "bom dia claude", "boa tarde claude", "boa noite claude", "opa e ai", "e ae"
    )
    private val HOW = setOf(
        "tudo bem", "tudo bom", "como vai", "como voce esta", "como esta voce", "como voce ta", "tudo certo", "como vai voce", "tudo bem com voce", "tudo joia", "tudo tranquilo", "td bem", "tudo em paz", "e voce", "como esta", "como voce vai", "como ta voce"
    )
    private val THANKS = setOf(
        "obrigado", "obrigada", "valeu", "brigado", "muito obrigado", "muito obrigada", "show", "legal", "top", "perfeito", "otimo",
        "boa", "gracas", "agradeco", "valeu demais", "obrigadao", "obg", "vlw", "valeu mesmo", "obrigadissimo", "agradecido", "tmj", "maravilha", "excelente", "bacana", "massa", "joia", "show de bola", "nota dez"
    )
    private val BYE = setOf("tchau", "ate logo", "ate mais", "ate amanha", "falou", "flw", "ate depois", "ate a proxima", "boa noite pra voce", "ate ja", "fui", "to indo", "vou nessa", "xau", "tchauzinho", "beijo", "abraco", "tenha um bom dia")

    /** Cortesias e começos de frase que não mudam o pedido. */
    private val LEADING = listOf(
        "por favor", "bom dia", "boa tarde", "boa noite", "ei", "oi", "ola", "opa", "claude", "assistente", "foco", "entao", "ah", "hm", "hum",
        "olha", "escuta", "pode", "poderia", "podia", "consegue", "voce pode", "voce poderia", "voce consegue", "me ajuda a", "me ajuda", "me",
        "eu quero", "eu queria", "eu gostaria de", "eu preciso", "eu vou", "quero", "queria", "gostaria de", "preciso", "vamos", "bora", "vai",
        "la", "agora", "tipo", "assim", "so",
        "ta bom", "ta", "pois e", "pois", "vou comecar a", "vou comecar", "vou querer", "vou", "deixa eu", "da pra", "da para", "tem como voce", "tem como", "sera que voce", "sera que da pra", "sera que", "voce podia me", "voce podia", "voce pode me", "me da", "cara", "mano", "parceiro", "amigo", "e ai", "eai", "eae", "salve", "hey", "beleza", "blz", "certo", "ok", "okay", "to querendo", "estou querendo", "so queria", "so quero", "queria so", "quero so", "preciso so", "faz o favor de", "faca o favor de", "por gentileza", "quero que voce", "preciso que voce", "queria que voce", "gostaria que voce", "tenho que", "tenho de", "quero muito", "preciso muito", "to com vontade de", "estou com vontade de", "me deu vontade de", "bateu vontade de", "tenho vontade de", "vontade de"
    ).sortedByDescending { it.split(" ").size }
    private val TRAILING = listOf("por favor", "obrigado", "obrigada", "valeu", "ai", "ta", "pra mim", "para mim", "pf", "pfv", "pfvr", "por gentileza", "se possivel", "ne", "ja", "rapido", "rapidinho", "entao", "ta bom")

    private val OPEN_VERBS = setOf(
        "abrir", "abre", "abra", "entrar", "entra", "acessar", "acessa", "ir", "va", "ve", "ver", "mostrar", "mostra",
        "mostre", "exibir", "exibe", "voltar", "volta", "leva", "levar", "chama", "chamar", "iniciar", "inicia", "lancar", "checa", "checar", "confere", "conferir"
    )
    private val SEARCH_VERBS = setOf(
        "pesquisar", "pesquisa", "pesquise", "buscar", "busca", "busque", "procurar", "procura", "procure", "achar", "acha",
        "encontrar", "encontra", "assistir", "assiste", "comprar", "compra", "tocar", "toca", "ouvir", "ouve", "escutar",
        "escuta", "colocar", "coloca", "bota", "botar", "baixar", "instalar", "olhar", "olha"
    )
    private val LEAD_WORDS = setOf(
        "ver", "assistir", "assiste", "procurar", "pesquisar", "buscar", "comprar", "achar", "olhar", "ouvir", "tocar", "escutar", "abrir",
        "o", "a", "os", "as", "um", "uma", "uns", "umas", "de", "do", "da", "dos", "das", "sobre", "no", "na", "nos", "nas", "em",
        "pelo", "pela", "pra", "para", "por", "com", "e", "ai", "la", "algo", "coisa", "sobre", "videos", "video", "musica", "musicas"
    )

    private val SCREENS: List<Pair<List<String>, String>> = listOf(
        listOf("tela", "inicial") to "home", listOf("tela", "principal") to "home", listOf("hoje") to "home",
        listOf("inicio") to "home", listOf("home") to "home",
        listOf("roda", "dos", "apps") to "wheel", listOf("lista", "de", "apps") to "wheel", listOf("apps") to "wheel",
        listOf("aplicativos") to "wheel", listOf("roda") to "wheel",
        listOf("tela", "mais") to "more",
        listOf("minhas", "ideias") to "ideas", listOf("as", "ideias") to "ideas", listOf("ideias") to "ideas", listOf("lampada") to "ideas",
        listOf("central", "de", "avisos") to "notices", listOf("meus", "avisos") to "notices", listOf("os", "avisos") to "notices",
        listOf("avisos") to "notices", listOf("notificacoes") to "notices", listOf("recados") to "notices",
        listOf("tarefas") to "tasks", listOf("rotina") to "tasks", listOf("atividades") to "tasks",
        listOf("minha", "semana") to "week", listOf("semana") to "week", listOf("historico") to "week", listOf("revisao") to "week",
        listOf("mes") to "week",
        listOf("fim", "de", "dia") to "endday", listOf("fechar", "o", "dia") to "endday", listOf("encerrar", "o", "dia") to "endday",
        listOf("regras") to "settings:regras", listOf("grupos") to "settings:grupos", listOf("atalhos") to "settings:atalhos",
        listOf("extras") to "settings:extras",
        listOf("ajustes") to "settings", listOf("configuracoes") to "settings", listOf("configuracao") to "settings",
        listOf("configurar") to "settings", listOf("opcoes") to "settings", listOf("permissoes") to "settings",
        listOf("lista", "de", "tarefas") to "tasks", listOf("afazeres") to "tasks", listOf("pendencias") to "tasks", listOf("agenda") to "tasks",
        listOf("anotacoes") to "ideas", listOf("bloco", "de", "notas") to "ideas", listOf("resumo", "da", "semana") to "week", listOf("balanco") to "week",
        listOf("resumo") to "week", listOf("menu") to "more", listOf("definicoes") to "settings", listOf("preferencias") to "settings"
    ).sortedByDescending { it.first.size }

    /** Nome falado de cada tela (para "Abrindo os avisos"). */
    fun screenName(screen: String): String = when (screen) {
        "home" -> "o Hoje"
        "wheel" -> "os apps"
        "more" -> "a tela Mais"
        "ideas" -> "as ideias"
        "notices" -> "os avisos"
        "tasks" -> "as tarefas"
        "week" -> "a semana"
        "endday" -> "o fim de dia"
        "settings:regras" -> "as regras"
        "settings:grupos" -> "os grupos"
        "settings:atalhos" -> "os atalhos"
        "settings:extras" -> "os extras"
        else -> "os ajustes"
    }

    private val TASK_WORDS = mapOf(
        "mensagens" to listOf("mensagens", "mensagem", "ligacoes", "ligacao", "recados"),
        "ingles" to listOf("ingles", "duolingo", "english", "idiomas"),
        "exercicio" to listOf("exercicio", "exercicios", "treino", "treinar", "corrida", "correr", "calistenia", "academia", "malhar", "musculacao", "caminhada", "caminhar", "alongar", "alongamento", "yoga", "flexao", "flexoes", "pedalar"),
        "python" to listOf("python", "programar", "codigo", "codar", "programacao"),
        "piano" to listOf("piano", "teclado"),
        "pais" to listOf("pais", "franca", "mae", "pai"),
        "avos_ligacao" to listOf("avos", "avo", "vovo", "vovos", "vo"),
        "avos_visita" to listOf("visita", "visitar"),
        "fotos" to listOf("fotos", "fotografar", "foto", "fotografia", "album")
    )
    private val START_VERBS = setOf(
        "comecar", "comeca", "comece", "iniciar", "inicia", "inicie", "fazer", "faz", "partiu", "bora", "vamos", "vai", "retomar", "retoma", "continuar", "estudar", "praticar", "treinar", "correr", "programar", "ligar", "visitar", "tocar"
    )

    // ---------- números ----------
    /** Minutos que o app oferece: 5, 10, 15 ou 20. */
    fun minutes(m: Int): Int = (((m + 2) / 5) * 5).coerceIn(5, 20)

    private fun tokens(text: String): List<Tok> {
        val out = ArrayList<Tok>()
        val cleaned = text.replace(Regex("[,;:!?]+"), " ").replace(Regex("\\.+(\\s|$)"), " ").trim()
        for (w in cleaned.split(Regex("\\s+"))) {
            val n = Voice.norm(w).replace(" ", "")
            if (n.isEmpty()) continue
            val nick = NICK[n]
            if (nick == null) out.add(Tok(w, n)) else for (part in nick.split(" ")) out.add(Tok(part, part))
        }
        return merge(out)
    }

    /** Apelidos falados: "zap" vira WhatsApp, "insta" vira Instagram. */
    private val NICK = mapOf(
        "zap" to "whatsapp", "zapzap" to "whatsapp", "whats" to "whatsapp", "wpp" to "whatsapp", "zapp" to "whatsapp",
        "insta" to "instagram", "yt" to "youtube", "face" to "facebook", "spoti" to "spotify", "mercadolivre" to "mercado livre"
    )

    /** "vinte e cinco" vira um número só: 25. */
    private fun merge(t: List<Tok>): List<Tok> {
        val out = ArrayList<Tok>()
        var i = 0
        while (i < t.size) {
            val a = TENS[t[i].n]
            val u = if (a != null && i + 2 < t.size && t[i + 1].n == "e") UNITS[t[i + 2].n] else null
            if (a != null && u != null) {
                out.add(Tok(t[i].raw + " e " + t[i + 2].raw, (a + u).toString()))
                i += 3
            } else {
                out.add(t[i])
                i += 1
            }
        }
        return out
    }

    private fun List<Tok>.nn(): String = joinToString(" ") { it.n }
    private fun List<Tok>.rr(): String = joinToString(" ") { it.raw }.trim()
    private fun List<Tok>.starts(p: List<String>): Boolean = size >= p.size && p.indices.all { this[it].n == p[it] }
    private fun has(n: String, vararg phrases: String): Boolean = phrases.any { (" $n ").contains(" $it ") }
    private fun w(s: String): List<String> = s.split(" ")

    private fun phraseAt(t: List<Tok>, p: List<String>): Int {
        if (p.isEmpty() || t.size < p.size) return -1
        for (i in 0..t.size - p.size) if (p.indices.all { t[i + it].n == p[it] }) return i
        return -1
    }

    private fun cut(t: List<Tok>, from: Int, to: Int): List<Tok> {
        var f = from
        if (f > 0 && t[f - 1].n in PRE_NUM) f -= 1
        return t.subList(0, f) + t.subList(to, t.size)
    }

    /** Tira "por 10 minutos", "quinze min", "meia hora" e devolve os minutos (5 a 20) e o resto. */
    private fun takeMinutes(t: List<Tok>): Pair<Int?, List<Tok>> {
        for (i in t.indices) {
            val v = t[i].n.toIntOrNull() ?: NUM[t[i].n]
            if (v != null && i + 1 < t.size && t[i + 1].n in MIN_UNIT) return Pair(minutes(v), cut(t, i, i + 2))
            val m = Regex("^(\\d{1,3})(min|mins)$").find(t[i].n)
            if (m != null) return Pair(minutes(m.groupValues[1].toInt()), cut(t, i, i + 1))
            if ((t[i].n == "um" || t[i].n == "uns") && i + 3 < t.size && t[i + 1].n == "quarto" && t[i + 2].n == "de" && t[i + 3].n in setOf("hora", "horas")) return Pair(minutes(15), cut(t, i, i + 4))
            if (t[i].n == "meia" && i + 1 < t.size && t[i + 1].n in setOf("hora", "horinha")) return Pair(minutes(30), cut(t, i, i + 2))
            if (t[i].n == "uma" && i + 1 < t.size && t[i + 1].n == "horinha") return Pair(minutes(60), cut(t, i, i + 2))
            if (t[i].n == "uma" && i + 1 < t.size && t[i + 1].n == "hora") return Pair(minutes(60), cut(t, i, i + 2))
        }
        return Pair(null, t)
    }

    // ---------- passos de uma conversa ----------
    /** O que falta perguntar: o propósito, depois o tempo. Só apps que pedem propósito perguntam. */
    fun nextStep(needsPurpose: Boolean, purpose: String, minutes: Int?, justOpen: Boolean = false): Step = when {
        !needsPurpose -> Step.DONE
        purpose.isBlank() && !justOpen -> Step.PURPOSE
        minutes == null -> Step.MINUTES
        else -> Step.DONE
    }

    /** O app que mais combina com um nome falado (para a roda e para a conversa). */
    fun whereOf(pkg: String): String? = when {
        pkg == "com.google.android.youtube" -> "youtube"
        pkg.startsWith("com.mercadolibre") -> "ml"
        pkg.startsWith("com.spotify") -> "spotify"
        pkg == "com.google.android.apps.maps" -> "maps"
        pkg == "com.waze" -> "waze"
        pkg == "com.android.vending" -> "play"
        pkg == "com.android.chrome" || pkg == "com.sec.android.app.sbrowser" || pkg == "org.mozilla.firefox" ||
            pkg == "com.google.android.googlequicksearchbox" || pkg == "com.microsoft.emmx" -> "google"
        else -> null
    }

    // ---------- entender ----------
    /**
     * [apps] = (pacote, nome); [tasks] = (id, título) das tarefas de hoje; [quicks] = nomes dos atalhos rápidos.
     */
    fun parse(
        text: String,
        apps: List<Pair<String, String>>,
        tasks: List<Pair<String, String>> = emptyList(),
        quicks: List<String> = emptyList()
    ): Ask {
        val all = tokens(text)
        if (all.isEmpty()) return Ask.Unknown(text.trim())
        simple(all)?.let { return it }

        // tira as cortesias do começo e do fim
        var t = all
        var changed = true
        while (changed && t.isNotEmpty()) {
            changed = false
            for (p in LEADING) {
                val pw = w(p)
                if (t.size > pw.size && t.starts(pw)) { t = t.subList(pw.size, t.size); changed = true; break }
                if (t.size == pw.size && t.starts(pw)) return simple(all) ?: Ask.Chat("hello")
            }
        }
        changed = true
        while (changed && t.size > 1) {
            changed = false
            for (p in TRAILING) {
                val pw = w(p)
                if (t.size > pw.size && t.subList(t.size - pw.size, t.size).nn() == p) { t = t.subList(0, t.size - pw.size); changed = true; break }
            }
        }
        simple(t)?.let { return it }
        val n = t.nn()

        TaskTalk.create(t.flatMap { it.raw.split(" ") }, java.time.LocalDate.now().dayOfWeek)?.let { return it }
        TaskEdit.parse(t.flatMap { it.raw.split(" ") }) { matchTask(t, tasks) }?.let { return it }
        idea(t)?.let { return it }

        if (has(n, "quantos avisos", "tem aviso", "tem algum aviso", "tem notificacao", "alguma notificacao", "tem algo novo", "chegou algo",
                "chegou alguma coisa", "o que chegou", "algum recado", "algum aviso", "avisos pendentes", "tem recado", "tem mensagem pra mim", "novidades", "tem algo pra mim", "alguem me chamou", "alguem mandou mensagem", "chegou mensagem", "tem mensagem", "tem novidade", "tem aviso novo", "algum aviso novo", "quantas notificacoes", "quantas mensagens", "quantos recados", "tem recado novo", "recebi algo", "o que me mandaram")) return Ask.NoticeCount
        if (has(n, "que horas", "que horas sao", "horario atual", "me diz as horas", "a hora", "que hora e", "qual a hora", "qual e a hora", "me da as horas", "me fala as horas", "me diz a hora", "que horas e", "hora certa", "que horas tem", "as horas")) return Ask.Clock
        if (has(n, "o que tenho agora", "o que vem agora", "o que vem depois", "proxima tarefa", "qual a proxima", "qual e a proxima",
                "o que faco agora", "o que eu faco agora", "o que fazer agora", "o que e agora", "o que tem pra hoje", "o que falta",
                "minha agenda", "meu dia", "o que tenho pra hoje", "o que eu tenho agora", "qual e a tarefa", "qual a tarefa", "o que tem agora", "o que eu devo fazer", "o que devo fazer", "e agora", "proximo passo", "qual o proximo passo", "me diz o que fazer", "me fala o que fazer", "qual e o plano", "o que tem pra fazer", "o que tem na agenda", "o que tem hoje", "tarefas de hoje", "minhas tarefas de hoje", "o que tenho que fazer", "o que preciso fazer", "o que eu preciso fazer", "o que eu tenho que fazer", "o que tem que ser feito", "o que ta pendente", "o que falta fazer", "decide por mim", "escolhe pra mim", "o que faco", "o que eu faco", "por onde eu comeco", "qual a prioridade", "qual e a prioridade")) return Ask.Next

        if (has(n, "bebe", "nenem")) {
            val off = has(n, "desligar", "desliga", "desligue", "acabou", "terminou", "parar", "para", "tirar", "dormiu", "voltei", "voltou", "ja dormiu", "adormeceu", "pegou no sono", "caiu no sono", "apagou")
            return if (off) Ask.BabyOff else Ask.BabyOn
        }

        if (has(n, "o que voce faz", "o que voce sabe fazer", "o que posso falar", "o que eu posso falar", "como voce funciona", "comandos",
                "ajuda", "como usar", "o que posso pedir", "exemplos", "o que da pra fazer", "o que voce pode fazer", "como funciona", "o que voce entende", "quais comandos", "lista de comandos", "o que posso dizer", "o que da pra falar", "me ensina")) return Ask.Chat("help")
        if (has(n, "quem e voce", "quem e vc", "qual seu nome", "qual e o seu nome", "voce e quem", "voce e uma ia", "voce e inteligente", "como voce se chama")) return Ask.Chat("who")
        if (has(n, "conta uma piada", "piada", "me faz rir", "algo engracado")) return Ask.Chat("joke")
        if (has(n, "consegui", "mandei bem", "arrasei", "fiz tudo", "terminei tudo", "bati a meta", "zerei a lista", "zerei", "bati tudo", "cumpri tudo", "cumpri a meta", "mandei muito bem", "hoje rendeu", "rendeu muito", "fui bem hoje", "dia produtivo", "fechei o dia")) return Ask.Chat("praise")

        val verbOpen = t.isNotEmpty() && (t[0].n in OPEN_VERBS || t[0].n in SEARCH_VERBS)
        val struggle = has(n, "cansado", "cansada", "sem foco", "sem vontade", "procrastinando", "procrastinei", "distraido", "distraida",
            "nao consigo", "travado", "travada", "ansioso", "ansiosa", "estressado", "estressada", "perdido", "perdida", "desanimado",
            "desanimada", "sobrecarregado", "sobrecarregada", "por onde comecar", "sem energia", "confuso", "confusa", "nao to conseguindo",
            "nao estou conseguindo", "to sem", "estou sem", "preguica", "bagunca", "sem concentracao", "nao consigo focar", "nao consigo me concentrar", "nao consigo comecar", "disperso", "dispersa", "com sono", "sonolento", "sonolenta", "esgotado", "esgotada", "exausto", "exausta", "muita coisa na cabeca", "cabeca cheia", "mente cheia", "mente acelerada", "cabeca a mil", "nao sei o que fazer", "nao sei por onde", "to mal", "estou mal", "baixo astral", "triste", "irritado", "irritada", "nervoso", "nervosa", "agitado", "agitada", "inquieto", "inquieta", "sem paciencia", "adiando", "enrolando", "enrolei", "perdendo tempo", "perdi tempo", "perdi o foco", "rolando o feed", "scrollando", "viciado no celular", "preso no celular", "muita distracao")
        if (struggle && !verbOpen) return Ask.Chat("struggle")
        if (!verbOpen && has(n, "estou bem", "to bem", "tudo otimo", "estou feliz", "to feliz", "to otimo", "estou otimo", "to animado", "estou animado", "to animada", "estou animada", "to motivado", "estou motivado", "to motivada", "estou motivada", "to empolgado", "to empolgada", "to focado", "estou focado", "to focada", "estou focada", "to produtivo", "to produtiva", "to inspirado", "to inspirada", "to de boa", "to tranquilo", "estou tranquilo", "to tranquila", "estou tranquila", "to contente", "estou contente", "to com energia", "estou com energia", "dia bom", "to satisfeito", "to satisfeita")) return Ask.Chat("good")

        // terminei / parar tarefa
        if (has(n, "terminei", "acabei", "conclui", "concluido", "finalizei", "ja fiz", "feito", "ta feito", "marcar como feito", "tarefa feita",
                "marca como feito", "terminado", "pronto", "ja terminei", "foi feito", "completei", "ja acabei", "acabou", "ja acabou", "ja conclui", "fiz a tarefa", "fechei a tarefa", "dei conta", "ta pronto", "ja ta pronto", "pronto ja", "finalizado", "finalizada", "concluida", "feita", "terminada", "terminou", "ja ta feito", "ja esta feito", "tarefa concluida")) return matchTask(t, tasks)?.let { FinishNamedAsk(it) } ?: Ask.FinishTask
        if (has(n, "tarefa") && has(n, "parar", "para", "pausar", "pausa", "cancelar", "cancela", "desistir")) return Ask.StopTask

        // começar uma tarefa
        val startVerb = t.isNotEmpty() && (t[0].n in START_VERBS || (all[0].n in START_VERBS && !verbOpen) || has(n, "hora de", "hora do", "hora da") || (t.size <= 3 && has(n, "agora") && !verbOpen))
        if (startVerb) matchTask(t, tasks)?.let { return Ask.StartTask(it) }

        // telas
        if (verbOpen || t.size <= 3) screen(t)?.let { return Ask.Go(it) }
        if (t.size == 1 && t[0].n in setOf("voltar", "volta")) return Ask.Go("home")

        // atalhos rápidos (conversa com alguém, luzes)
        quick(t, quicks)?.let { return Ask.QuickOpen(it) }

        // buscar dentro de apps e abrir apps
        val (mins, rest) = takeMinutes(t)
        searchOrOpen(rest, mins, apps)?.let { return it }

        // falou só o tempo no meio de algo: "dez minutos"
        if (mins != null && rest.all { it.n in FILL_AFTER_MIN }) return Ask.Minutes(mins)

        if (struggle) return Ask.Chat("struggle")
        return Ask.Unknown(text.trim())
    }

    private val FILL_AFTER_MIN = setOf(
        "por", "favor", "pode", "ser", "seria", "queria", "quero", "uns", "umas", "de", "em", "durante", "com", "ate", "tempo", "so",
        "mais", "la", "ai", "entao", "tipo", "ta", "mesmo", "assim", "agora", "pra", "para", "acho", "deixa", "coloca", "bota", "poe", "faz", "fica", "fique", "vai", "seja"
    )

    /** Respostas curtas: sim, não, cancelar, repetir, só um número... */
    private fun simple(t: List<Tok>): Ask? {
        val n = t.nn()
        if (n in YES) return Ask.Yes
        if (n in NO) return Ask.No
        if (n in CANCEL) return Ask.Cancel
        if (n in REPEAT) return Ask.Repeat
        if (n in DEFAULT) return Ask.Default
        if (n in HELLO) return Ask.Chat("hello")
        if (n in HOW) return Ask.Chat("how")
        if (n in THANKS) return Ask.Chat("thanks")
        if (n in BYE) return Ask.Chat("bye")
        val (m, rest) = takeMinutes(t)
        if (m != null && rest.all { it.n in FILL_AFTER_MIN }) return Ask.Minutes(m)
        val nums = t.filter { (it.n.toIntOrNull() ?: NUM[it.n]) != null }
        if (nums.size == 1 && (t.size == 1 || nums[0].n !in setOf("um", "uma")) && t.all { it === nums[0] || it.n in FILL_AFTER_MIN || it.n in MIN_UNIT }) {
            val v = nums[0].n.toIntOrNull() ?: NUM[nums[0].n]
            if (v != null && v >= 1) return Ask.Minutes(minutes(v))
        }
        return null
    }

    private val IDEA_PREFIXES: List<List<String>> = listOf(
        "tenho uma ideia", "nova ideia", "uma ideia", "ideia", "anotar uma ideia", "anotar ideia", "anota uma ideia", "anota ai",
        "anota", "anotar", "anote", "guardar uma ideia", "guardar ideia", "guarda uma ideia", "guarda ideia", "guarde uma ideia",
        "salvar uma ideia", "salvar ideia", "registrar uma ideia", "registrar ideia", "fazer uma anotacao", "fazer anotacao",
        "anotacao", "lembrar de", "me lembra de", "me lembrar de", "lembrete", "nota", "tive uma ideia", "ideia nova", "uma anotacao",
        "quero anotar", "quero guardar",
        "lembra de", "lembre de", "lembra eu de", "nao esquece de", "nao esquecer de", "nao me deixa esquecer de", "anota ai que", "anota isso", "anota pra mim", "salva ai", "guarda ai", "registra ai", "registra", "bota na lista", "poe na lista", "coloca na lista", "joga nas ideias", "pensei em", "veio uma ideia", "tive um insight", "insight", "ideia de"
    ).map { w(it) }.sortedByDescending { it.size }

    private fun idea(t: List<Tok>): Ask? {
        for (p in IDEA_PREFIXES) {
            if (t.starts(p)) {
                var rest = t.subList(p.size, t.size)
                while (rest.isNotEmpty() && rest[0].n in setOf("que", "assim", "para", "pra", "sobre", "uma", "ideia", "a", "o")) {
                    if (rest[0].n in setOf("para", "pra", "uma", "a", "o") && p.last() != "de") break
                    rest = rest.subList(1, rest.size)
                }
                val txt = rest.rr()
                return if (txt.isBlank()) Ask.IdeaMode else Ask.Idea(txt)
            }
        }
        return null
    }

    private fun screen(t: List<Tok>): String? {
        for ((p, s) in SCREENS) {
            val i = phraseAt(t, p)
            if (i < 0) continue
            // o que sobra da frase é só verbo de abrir e artigo
            val rest = t.subList(0, i) + t.subList(i + p.size, t.size)
            if (rest.all { it.n in OPEN_VERBS || it.n in SCREEN_FILL }) return s
        }
        return null
    }

    private val SCREEN_FILL = setOf("o", "a", "os", "as", "para", "pra", "pro", "na", "no", "nas", "nos", "tela", "da", "de", "do", "minha", "meu", "meus", "minhas", "ai", "la", "quero", "agora", "um", "uma", "e", "me")

    private fun matchTask(t: List<Tok>, tasks: List<Pair<String, String>>): String? {
        val words = t.map { it.n }.toSet()
        var best: String? = null
        var bestScore = 0
        for ((id, title) in tasks) {
            var score = 0
            for (k in TASK_WORDS[id] ?: emptyList()) if (k in words) score += 3
            for (tw in Voice.norm(title).split(" ")) if (tw.length >= 5 && tw in words) score += 1
            if (score > bestScore) { best = id; bestScore = score }
        }
        return best
    }

    private fun quick(t: List<Tok>, quicks: List<String>): String? {
        val words = t.map { it.n }.toSet()
        var best: String? = null
        var bestSize = 0
        for (q in quicks) {
            val qw = Voice.norm(q).split(" ").filter { it.isNotEmpty() }
            if (qw.isEmpty()) continue
            if (qw.all { it in words } && qw.size > bestSize) { best = q; bestSize = qw.size }
        }
        return best
    }

    private val ALIASES: List<Pair<List<String>, String>> = listOf(
        listOf("mercado", "livre") to "ml", listOf("play", "store") to "play", listOf("youtube") to "youtube", listOf("spotify") to "spotify",
        listOf("waze") to "waze", listOf("mapas") to "maps", listOf("mapa") to "maps", listOf("maps") to "maps", listOf("google") to "google",
        listOf("internet") to "google", listOf("navegador") to "google", listOf("chrome") to "google", listOf("gps") to "maps"
    ).sortedByDescending { it.first.size }

    private val IMPLIED: Map<String, String> = mapOf(
        "assistir" to "youtube", "assiste" to "youtube", "comprar" to "ml", "compra" to "ml",
        "ouvir" to "spotify", "ouve" to "spotify", "escutar" to "spotify", "escuta" to "spotify", "tocar" to "spotify", "toca" to "spotify",
        "pesquisar" to "google", "pesquisa" to "google", "pesquise" to "google", "buscar" to "google", "busca" to "google", "busque" to "google",
        "procurar" to "google", "procura" to "google", "procure" to "google", "achar" to "google", "acha" to "google",
        "encontrar" to "google", "encontra" to "google", "baixar" to "play", "instalar" to "play"
    )

    private val TRAIL_STRIP = setOf("no", "na", "em", "pelo", "pela", "do", "da", "de", "dentro", "pra", "para", "por", "com", "e", "o", "a")

    private fun cleanQuery(core: List<Tok>): String {
        var c = core
        while (c.size > 1 && (c[0].n in OPEN_VERBS || c[0].n in SEARCH_VERBS || c[0].n in LEAD_WORDS || c[0].n in setOf("como", "chegar", "rota", "navegar", "fica", "onde"))) c = c.subList(1, c.size)
        if (c.size == 1 && (c[0].n in OPEN_VERBS || c[0].n in SEARCH_VERBS)) return ""
        while (c.isNotEmpty() && c.last().n in TRAIL_STRIP) c = c.subList(0, c.size - 1)
        var s = c.rr()
        if (s.isBlank()) return ""
        s = Voice.query(s)
        return s.trim()
    }

    /** Pesquisar dentro de um app ou só abrir o app (com propósito). */
    private fun searchOrOpen(t: List<Tok>, mins: Int?, apps: List<Pair<String, String>>): Ask? {
        if (t.isEmpty()) return null
        val n = t.nn()
        val justOpen = has(n, "so abrir", "apenas abrir", "abrir so", "so o app", "sem pesquisar", "so abre")

        // o app (ou apelido) que aparece primeiro na frase
        var mStart = -1
        var mEnd = -1
        var mPkg: String? = null
        var mWhere: String? = null
        var bestLen = 0
        for ((pkg, label) in apps) {
            val lw = w(Voice.norm(label)).filter { it.isNotEmpty() }
            if (lw.isEmpty() || Voice.norm(label).length < 2) continue
            val i = phraseAt(t, lw)
            if (i < 0) continue
            if (mStart < 0 || i < mStart || (i == mStart && lw.size > bestLen)) {
                mStart = i; mEnd = i + lw.size; mPkg = pkg; mWhere = whereOf(pkg); bestLen = lw.size
            }
        }
        if (mStart < 0) {
            for ((p, where) in ALIASES) {
                val i = phraseAt(t, p)
                if (i >= 0 && (mStart < 0 || i < mStart)) { mStart = i; mEnd = i + p.size; mWhere = where; mPkg = null; bestLen = p.size }
            }
        }

        val first = t[0].n
        val impliedWhere = IMPLIED[first] ?: when {
            has(n, "como chegar", "rota para", "rota pra", "navegar para", "navegar pra", "onde fica", "mapa de") -> "maps"
            else -> null
        }

        if (mStart >= 0) {
            val core = t.subList(0, mStart) + t.subList(mEnd, t.size)
            val query = if (justOpen) "" else cleanQuery(core)
            if (mWhere != null && query.isNotEmpty()) return Ask.Search(mWhere, query, mins)
            if (mPkg != null) {
                // "abrir YouTube" / "WhatsApp, ligar para os avós"
                return Ask.OpenApp(mPkg, if (justOpen) "" else query, mins, justOpen)
            }
            // apelido sem o app instalado e sem pesquisa: nada a abrir
            return null
        }
        if (impliedWhere != null) {
            val core = if (t[0].n in IMPLIED) t.subList(1, t.size) else t
            val query = cleanQuery(core.filter { it.n !in setOf("como", "chegar", "rota", "navegar", "fica", "onde") || impliedWhere != "maps" })
            if (query.isNotEmpty()) return Ask.Search(impliedWhere, query, mins)
        }
        // "ver vídeos de X"
        if (first in setOf("ver", "ve", "olhar") && t.size > 1 && t[1].n in setOf("video", "videos")) {
            val q = cleanQuery(t.subList(2, t.size))
            if (q.isNotEmpty()) return Ask.Search("youtube", q, mins)
        }
        return null
    }
}
