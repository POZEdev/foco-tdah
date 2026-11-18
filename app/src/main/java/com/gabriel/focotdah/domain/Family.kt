package com.gabriel.focotdah.domain

/** Pais e avós: texto do bom-dia, nomes dos favoritos de conversa e janelas de pausa. Puro, sem Android. */
object Family {
    class Person(val key: String, val term: String, val words: List<String>)
    class Window(val hour: Int, val minute: Int, val who: List<String>)

    val ALL = listOf(
        Person("mae", "mãe", listOf("mãe", "mae", "mamãe", "mamae")),
        Person("pai", "pai", listOf("pai", "papai")),
        Person("avom", "avô", listOf("avô", "vovô", "vô")),
        Person("avof", "avó", listOf("avó", "vovó", "vó")),
        Person("irmao", "irmão", listOf("irmão", "irmao", "mano"))
    )

    /** Ordem do bom-dia: mãe, pai, avô, avó. */
    val MORNING = listOf("mae", "pai", "avom", "avof", "irmao")

    /** Pausas de 7 minutos (água, alongar e falar com a família), nos dias úteis. */
    val WINDOWS = listOf(
        Window(9, 30, listOf("pai", "mae")),
        Window(11, 0, listOf("avom", "avof")),
        Window(14, 30, listOf("pai", "mae")),
        Window(15, 45, listOf("avom", "avof"))
    )

    private const val GRACE_MIN = 45

    /** Mensagem padrão de cada pessoa (dá para trocar em Ajustes, Família). */
    fun defaultText(key: String): String = when (key) {
        "mae" -> "Bom dia, mãe! Dormiu bem? Pensei em você assim que acordei. Te amo muito! ❤️"
        "pai" -> "Bom dia, pai! Como você está? Passei só pra te dar um abraço e dizer que te amo. ❤️"
        "avom" -> "Bom dia, vô! Como o senhor passou a noite? Passei pra dar um abraço e dizer que te amo. ❤️"
        "avof" -> "Bom dia, vó! Como a senhora está hoje? Passei pra dar um abraço bem apertado. Te amo! ❤️"
        "irmao" -> "Bom dia, irmão! Como você tá? Passei só pra dar um abraço. Conta comigo pra tudo. ❤️"
        else -> "Bom dia! Passei só pra dar um abraço. Te amo. ❤️"
    }

    /** A mensagem escolhida por você; se estiver vazia, a padrão. */
    fun textFor(key: String, custom: String): String = if (custom.isBlank()) defaultText(key) else custom.trim()

    fun term(key: String): String = ALL.firstOrNull { it.key == key }?.term ?: key

    fun terms(keys: List<String>): String = keys.joinToString(" e ") { term(it) }

    /** O nome do favorito de conversa é desta pessoa? Compara palavra inteira, então "Avó Maria" é avó e "Avô" não é avó. */
    fun matches(label: String, key: String): Boolean {
        val p = ALL.firstOrNull { it.key == key } ?: return false
        val tokens = label.lowercase().split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
        return tokens.any { it in p.words }
    }

    /** A pausa que já chegou (até 45 min depois do horário) e ainda não foi avisada hoje. Devolve o índice e a pausa. */
    fun dueWindow(minuteOfDay: Int, doneMask: Int): Pair<Int, Window>? {
        for ((i, w) in WINDOWS.withIndex()) {
            val start = w.hour * 60 + w.minute
            if (minuteOfDay >= start && minuteOfDay < start + GRACE_MIN && (doneMask and (1 shl i)) == 0) return Pair(i, w)
        }
        return null
    }
}
