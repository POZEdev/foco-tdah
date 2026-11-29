package com.gabriel.aprumo.domain

/** Tipo do app: decide quanto atrito ele recebe. */
enum class Cat(val label: String, val hint: String) {
    ESSENTIAL("Essencial", "Abre na hora, sem tempo nem pergunta"),
    TOOL("Ferramenta", "Passe de 2 min; no fim, pergunta se quer mais"),
    COMM("Comunicação", "Abre direto; aviso leve depois de alguns minutos"),
    DISTRACTION("Distração", "Pausa antes de abrir; o tempo acaba e fecha");

    fun next(): Cat = when (this) {
        ESSENTIAL -> TOOL
        TOOL -> COMM
        COMM -> DISTRACTION
        DISTRACTION -> ESSENTIAL
    }
}

/** O que acontece quando você toca num app. */
sealed class Gate {
    /** Abre direto. */
    object Free : Gate()

    /** Ferramenta, primeira vez em 30 min: passe livre de alguns minutos. */
    data class ToolPass(val minutes: Int) : Gate()

    /** Ferramenta de novo: escolher com um toque (consulta, ideia ou mais tempo). */
    object ToolChoice : Gate()

    /** Distração com a tarefa de agora ainda não começada. */
    data class NotStarted(val taskTitle: String, val seconds: Int) : Gate()

    /** Distração fora de bloco: respira alguns segundos e escolhe. */
    data class Pause(val seconds: Int) : Gate()

    /** Distração dentro de bloco travado: motivo digitado e espera. */
    data class Locked(val seconds: Int) : Gate()
}

/** Regras puras (sem Android), para ficarem fáceis de conferir. */
object Rules {
    const val PASS_WINDOW_MS = 30 * 60 * 1000L
    const val SWITCH_WINDOW_MS = 10 * 60 * 1000L
    const val TOOL_PASS_MIN = 2
    const val LONG_OPEN_MIN = 10

    /** Pausa de distração cresce com as trocas recentes: 10 s, 20 s (3 trocas), 30 s (5 ou mais). */
    fun pauseSeconds(recentSwitches: Int): Int = when {
        recentSwitches >= 5 -> 30
        recentSwitches >= 3 -> 20
        else -> 10
    }

    /** Minutos de uso antes do aviso de fim: distração 10 (5 em bloco), ferramenta 2, comunicação 5 (10 fora do trabalho). */
    const val DIST_MIN = 10
    const val DIST_LOCKED_MIN = 5
    const val EXTEND_MIN = 5
    const val MAX_EXTENSIONS_PER_HOUR = 2
    const val HOUR_MS = 60 * 60 * 1000L

    fun commMinutes(inBlock: Boolean): Int = if (inBlock) 5 else 10

    fun decide(
        cat: Cat,
        now: Long,
        inBlock: Boolean,
        pendingTask: String?,
        recentSwitches: Int,
        lastToolPass: Long
    ): Gate {
        return when (cat) {
            Cat.ESSENTIAL -> Gate.Free
            Cat.COMM -> Gate.Free
            Cat.TOOL ->
                if (now - lastToolPass >= PASS_WINDOW_MS) Gate.ToolPass(TOOL_PASS_MIN) else Gate.ToolChoice
            Cat.DISTRACTION -> when {
                inBlock -> Gate.Locked(60)
                pendingTask != null -> Gate.NotStarted(pendingTask, 10)
                else -> Gate.Pause(pauseSeconds(recentSwitches))
            }
        }
    }

    private val distraction = listOf(
        "youtube", "instagram", "facebook", "tiktok", "twitter", "com.x.", "netflix", "reddit",
        "shopee", "mercadolibre", "amazon.shopping", "magalu", "aliexpress", "kwai", "pinterest",
        "globo.g1", "uol", "twitch", "disney", "primevideo", "hbo", "spotify.music.games"
    )
    private val essential = listOf(
        "waze", "google.android.apps.maps", "com.ubercab", "com.app99", "br.com.app99", "nu.nubank", "com.itau", "com.bradesco",
        "com.santander", "br.com.intermedium", "caixa.", "br.com.bb.", "mercadopago", "picpay", "com.android.dialer", "com.google.android.dialer",
        "com.samsung.android.dialer", "com.android.contacts", "com.samsung.android.app.contacts", "camera", "dev.imranr.obtainium", "obtainium",
        "deskclock", "calendar", "com.android.settings", "com.android.phone", "com.samsung.android.incallui"
    )
    private val comm = listOf(
        "whatsapp", "telegram", "messenger", "messaging", "mms", "gm", "signal", "discord", "slack", "teams"
    )

    /** Palpite inicial pelo nome do pacote; você corrige na tela Apps com um toque. */
    fun guess(pkg: String): Cat {
        val p = pkg.lowercase()
        if (essential.any { p.contains(it) }) return Cat.ESSENTIAL
        if (distraction.any { p.contains(it) }) return Cat.DISTRACTION
        if (comm.any { p.contains(it) }) return Cat.COMM
        return Cat.TOOL
    }
}
