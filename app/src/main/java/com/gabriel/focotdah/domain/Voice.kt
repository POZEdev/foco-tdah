package com.gabriel.focotdah.domain

import java.text.Normalizer

/** O que foi dito no microfone: uma ideia, um app (com o objetivo) ou algo que não deu para entender. */
sealed class Said {
    data class Idea(val text: String) : Said()
    data class App(val pkg: String, val purpose: String, val justOpen: Boolean) : Said()
    data class Unknown(val text: String) : Said()
}

/**
 * Entende uma frase falada sem IA, só com regras:
 * "ideia, ..." guarda na lâmpada; "YouTube, culto de hoje" escolhe o app e o objetivo;
 * "YouTube, só abrir" abre sem pesquisar. Só calcula; quem abre é a tela.
 */
object Voice {
    private val IDEA = listOf("ideia", "anota", "anotar", "anote", "lembrar de", "lembrete")
    private val CONNECT = setOf("para", "pra", "pro", "e", "no", "na", "com")
    private val JUST_OPEN = setOf("so abrir", "apenas abrir", "abrir", "so", "abrir so")
    private val LEAD = setOf(
        "ver", "assistir", "procurar", "pesquisar", "buscar", "comprar", "achar", "olhar",
        "para", "pra", "o", "a", "os", "as", "um", "uma", "uns", "umas", "de", "do", "da", "sobre"
    )

    /** Minúsculas, sem acento e sem pontuação. */
    fun norm(s: String): String = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex(" +"), " ")
        .trim()

    private fun words(t: String): List<String> = t.trim().split(Regex("\\s+")).filter { norm(it).isNotEmpty() }

    /** [apps] = (pacote, nome do app). */
    fun parse(text: String, apps: List<Pair<String, String>>): Said {
        val t = text.trim()
        val n = norm(t)
        if (n.isEmpty()) return Said.Unknown(t)
        for (k in IDEA) {
            if (n == k || n.startsWith(k + " ")) {
                val rest = words(t).drop(k.split(" ").size).joinToString(" ")
                return Said.Idea(rest.ifBlank { t })
            }
        }
        // o app cujo nome aparece primeiro na frase (o nome mais longo, se empatar)
        var bestPkg: String? = null
        var bestPos = Int.MAX_VALUE
        var bestLabel = ""
        val padded = " " + n + " "
        for ((pkg, label) in apps) {
            val l = norm(label)
            if (l.length < 2) continue
            val idx = padded.indexOf(" " + l + " ")
            if (idx < 0) continue
            if (idx < bestPos || (idx == bestPos && l.length > bestLabel.length)) {
                bestPkg = pkg
                bestPos = idx
                bestLabel = l
            }
        }
        val pkg = bestPkg ?: return Said.Unknown(t)
        val before = if (bestPos <= 0) 0 else padded.substring(0, bestPos).trim().split(" ").filter { it.isNotEmpty() }.size
        var rest = words(t).drop(before + bestLabel.split(" ").size)
        while (rest.isNotEmpty() && norm(rest[0]) in CONNECT) rest = rest.drop(1)
        val purpose = rest.joinToString(" ").trim().trimStart(',', '.', ':', '-', ' ')
        val justOpen = norm(purpose) in JUST_OPEN
        return Said.App(pkg, if (justOpen) "" else purpose, justOpen)
    }

    /** A pesquisa a partir do objetivo: tira as palavras de ação do começo ("comprar torneira" → "torneira"). */
    fun query(purpose: String): String {
        var w = words(purpose)
        while (w.size > 1 && norm(w[0]) in LEAD) w = w.drop(1)
        val q = w.joinToString(" ").trim()
        return if (q.isEmpty()) purpose.trim() else q
    }
}
