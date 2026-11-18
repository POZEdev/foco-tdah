package com.gabriel.focotdah.domain

import java.time.DayOfWeek
import java.time.LocalDateTime

/** Grupos de apps. Cada grupo tem uma regra de entrada e de visibilidade. */
enum class Group(val label: String, val hint: String) {
    BANK("Bancos", "sempre liberados"),
    NAV("Navegação", "localização e transporte; sem trava, sem limite"),
    OPEN("Sempre livres", "abrem direto, sem trava nem limite"),
    COMM("Comunicação", "aviso depois de alguns minutos"),
    WORK("Trabalho", "escondido fora do horário de trabalho"),
    TOOLS("Ferramentas", "sempre liberadas"),
    MUSIC("Música", "sempre liberada"),
    SHOP("Compras", "propósito e tempo; escondido no foco"),
    VIDEO("TV e vídeo", "propósito e tempo; escondido no foco"),
    OTHER("Outros", "propósito e tempo; escondido no foco")
}

enum class Mode(val label: String) {
    AUTO("Automático"),
    FOCUS("Foco"),
    FREE("Livre")
}

/** Como o app abre: direto, direto com aviso de tempo, ou perguntando o propósito. */
enum class Entry { DIRECT, DIRECT_WITH_LIMIT, PURPOSE, WAIT }

object Rules {
    private val FRICTION_GROUPS = setOf(Group.SHOP, Group.VIDEO, Group.OTHER)

    fun isWorkTime(now: LocalDateTime, startHour: Int, endHour: Int): Boolean {
        val weekend = now.dayOfWeek == DayOfWeek.SATURDAY || now.dayOfWeek == DayOfWeek.SUNDAY
        return !weekend && now.hour >= startHour && now.hour < endHour
    }

    /** Modo em vigor. A pausa do bebê sempre libera (sem culpa); automático segue o horário de trabalho. */
    fun effectiveMode(mode: Mode, workTime: Boolean, babyPause: Boolean): Mode {
        if (babyPause) return Mode.FREE
        return when (mode) {
            Mode.AUTO -> if (workTime) Mode.FOCUS else Mode.FREE
            Mode.FOCUS -> Mode.FOCUS
            Mode.FREE -> Mode.FREE
        }
    }

    fun isHidden(group: Group, effective: Mode, workTime: Boolean): Boolean = when (effective) {
        Mode.FOCUS -> group in FRICTION_GROUPS
        Mode.FREE -> group == Group.WORK && !workTime
        Mode.AUTO -> false
    }

    fun entry(group: Group): Entry = when (group) {
        Group.BANK, Group.NAV, Group.OPEN, Group.TOOLS, Group.MUSIC, Group.WORK -> Entry.DIRECT
        Group.COMM -> Entry.DIRECT_WITH_LIMIT
        Group.SHOP, Group.VIDEO, Group.OTHER -> Entry.PURPOSE
    }

    /** Pergunta o propósito? Bancos nunca; distrações sempre; os demais quando a trava geral está ligada. */
    fun needsPurpose(group: Group, purposeAll: Boolean): Boolean =
        !isFree(group) && (purposeAll || group in FRICTION_GROUPS)

    /** Grupos que nunca pedem propósito nem têm espera. */
    fun isFree(group: Group): Boolean = group == Group.BANK || group == Group.NAV || group == Group.OPEN

    /**
     * Entrada considerando o limite escolhido para o app.
     * limit: null = padrão do grupo, 0 = livre (abre direto), maior que 0 = minutos.
     */
    fun entryFor(group: Group, purposeAll: Boolean, limit: Int?): Entry {
        if (limit == 0) return Entry.DIRECT
        val e = entryFor(group, purposeAll)
        return if (limit != null && e == Entry.DIRECT) Entry.DIRECT_WITH_LIMIT else e
    }

    /** Minutos do aviso: o limite do app, ou o padrão da comunicação. */
    fun limitMinutes(workTime: Boolean, limit: Int?): Int =
        if (limit != null && limit > 0) limit else commLimitMinutes(workTime)

    fun entryFor(group: Group, purposeAll: Boolean): Entry =
        if (needsPurpose(group, purposeAll)) Entry.PURPOSE else entry(group)

    fun commLimitMinutes(workTime: Boolean): Int = if (workTime) 5 else 10

    /**
     * WhatsApp aberto por conta própria (sem passar pelo atalho da conversa): pede propósito e tempo em vez de só avisar.
     * No expediente (work) o WhatsApp não pede frase: só espera um minuto (WAIT). Dentro do bloco de mensagens e ligações ([liberated]) abre direto. Limite escolhido para o app vale sempre.
     */
    fun gate(pkg: String, entry: Entry, limit: Int?, liberated: Boolean, work: Boolean = false): Entry =
        if (limit == null && entry == Entry.DIRECT_WITH_LIMIT && pkg.startsWith("com.whatsapp")) {
            if (liberated) Entry.DIRECT else if (work) Entry.WAIT else Entry.PURPOSE
        } else entry

    /** Espera antes de abrir: 10 s para o que distrai, 3 s para os demais, nada para bancos. */
    fun purposeDelaySeconds(group: Group): Int = when {
        isFree(group) -> 0
        group in FRICTION_GROUPS -> 10
        else -> 3
    }

    private val DOORS = listOf(
        "com.android.chrome", "org.mozilla", "com.sec.android.app.sbrowser",
        "com.microsoft.emmx", "com.google.android.googlequicksearchbox", "com.brave"
    )
    private val BANKS = listOf(
        "com.nu.production", "com.itau", "br.com.bb.android", "com.bradesco", "com.santander",
        "br.com.intermedium", "com.c6bank", "com.mercadopago", "br.com.xp", "com.picpay",
        "br.com.neon", "br.com.gabba.caixa"
    )
    private val COMM = listOf(
        "com.whatsapp", "org.telegram", "com.google.android.gm", "com.google.android.apps.messaging",
        "com.samsung.android.messaging", "com.discord", "com.facebook.orca",
        "com.google.android.apps.tachyon", "com.skype"
    )
    private val WORK = listOf(
        "com.microsoft.teams", "com.microsoft.office", "com.slack", "com.vw", "com.volkswagen"
    )
    private val OPEN = listOf("dev.imranr.obtainium")
    private val NAV = listOf(
        "com.waze", "com.google.android.apps.maps", "com.ubercab", "com.app99", "br.com.easytaxi",
        "com.here.app.maps", "com.sygic", "com.tomtom"
    )
    private val MUSIC = listOf(
        "com.spotify", "com.google.android.apps.youtube.music", "deezer", "com.sec.android.app.music"
    )
    private val SHOP = listOf(
        "com.mercadolibre", "com.amazon.mshop", "com.shopee", "com.luizalabs", "com.americanas",
        "br.com.brainweb.ifood", "com.olx", "com.alibaba.aliexpresshd", "com.shein",
        "com.einnovation.temu"
    )
    private val VIDEO = listOf(
        "com.google.android.youtube", "com.netflix", "com.disney", "com.amazon.avod",
        "tv.twitch", "com.globo", "com.hbo", "com.wbd.stream"
    )
    private val TOOLS = listOf(
        "com.google.android.calendar", "com.google.android.deskclock",
        "com.google.android.calculator", "com.google.android.apps.photos", "com.google.android.dialer",
        "com.google.android.contacts", "com.google.android.apps.authenticator", "com.google.android.keep",
        "com.google.android.apps.docs", "com.anthropic", "com.azure", "com.samsung.android",
        "com.sec.android", "com.android."
    )

    /** Classificação inicial por nome do pacote. O usuário pode trocar o grupo de qualquer app. */
    fun classify(pkg: String): Group {
        val p = pkg.lowercase()
        fun anyStart(list: List<String>): Boolean = list.any { p.startsWith(it) }
        return when {
            anyStart(DOORS) -> Group.OTHER
            anyStart(OPEN) -> Group.OPEN
            anyStart(NAV) -> Group.NAV
            anyStart(BANKS) || p.contains("bank") || p.contains("banco") -> Group.BANK
            anyStart(COMM) -> Group.COMM
            anyStart(WORK) -> Group.WORK
            anyStart(MUSIC) -> Group.MUSIC
            anyStart(SHOP) -> Group.SHOP
            anyStart(VIDEO) -> Group.VIDEO
            anyStart(TOOLS) -> Group.TOOLS
            else -> Group.OTHER
        }
    }
}
