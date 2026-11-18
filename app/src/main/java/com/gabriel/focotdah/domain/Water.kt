package com.gabriel.focotdah.domain

/** Água do dia: meta de 2 litros, copo de 160 ml, aviso no máximo a cada 30 minutos. Puro, sem Android. */
object Water {
    const val GOAL = 2000
    const val GLASS = 160
    const val EVERY_MS = 30 * 60_000L
    const val WORK_LINE = "Você está no horário de trabalho. Precisa mesmo mexer no celular agora?"

    fun greeting(hour: Int): String = when {
        hour < 12 -> "Bom dia"
        hour < 18 -> "Boa tarde"
        else -> "Boa noite"
    }

    /** 640 ml, 1,4 L, 2,0 L. */
    fun fmt(ml: Int): String {
        if (ml < 1000) return ml.toString() + " ml"
        val tenths = (ml + 50) / 100
        return (tenths / 10).toString() + "," + (tenths % 10).toString() + " L"
    }

    fun message(hour: Int, ml: Int): String {
        val head = greeting(hour) + ", Gabriel. Sua meta de hoje é " + fmt(GOAL) + ". "
        return if (ml >= GOAL) head + "Você já bebeu " + fmt(ml) + ": meta batida. Continue se hidratando."
        else head + "Você bebeu " + fmt(ml) + ". Faltam " + fmt(GOAL - ml) + ". Continue se hidratando."
    }

    fun shouldAsk(nowMs: Long, lastAskMs: Long): Boolean = nowMs - lastAskMs >= EVERY_MS

    /** Pausa de água de hora em hora, das 8h às 21h. Devolve true uma vez por hora (key = dia*24 + hora). */
    fun hourlyDue(hour: Int, minute: Int, lastKey: Long, dayEpoch: Long): Boolean {
        if (hour < 8 || hour > 21 || minute > 10) return false
        return lastKey != dayEpoch * 24 + hour
    }
}
