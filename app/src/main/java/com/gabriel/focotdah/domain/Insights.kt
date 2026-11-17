package com.gabriel.focotdah.domain

/** Um uso de app já registrado: nome, minutos combinados, minutos reais e hora do começo. */
data class UsedSession(val app: String, val planned: Int, val actual: Int, val at: Long)

/** Avisos rápidos a partir do histórico de usos. Só calcula; quem mostra é a tela. */
object Insights {
    /** Ao começar a usar [app]: avisa se costuma passar do combinado, se já usou muito hoje ou se voltou várias vezes. */
    fun onStart(all: List<UsedSession>, app: String, dayStartMs: Long): String? {
        val mine = all.filter { it.app == app }
        val recent = mine.takeLast(5).filter { it.planned > 0 }
        if (recent.size >= 3) {
            val over = recent.count { it.actual >= it.planned + 5 }
            if (over * 2 >= recent.size) {
                val avg = recent.map { it.actual - it.planned }.average().toInt()
                return "Nas últimas vezes em " + app + " você passou do combinado, em média " + avg + " min. Fique de olho no relógio."
            }
        }
        val today = mine.filter { it.at >= dayStartMs }
        val minToday = today.sumOf { it.actual }
        if (minToday >= 30) return "Hoje você já passou " + minToday + " min em " + app + "."
        if (today.size >= 3) return "É a " + (today.size + 1) + "ª vez hoje em " + app + ". É isso mesmo que precisa agora?"
        return null
    }

    /** Ao terminar: compara o tempo real com o combinado. */
    fun onFinish(plannedMin: Int, actualMin: Int): String? {
        if (plannedMin <= 0) return null
        if (actualMin <= plannedMin) return "Terminou em " + actualMin + " min dos " + plannedMin + " combinados."
        if (actualMin >= plannedMin + 5) return "Passou " + (actualMin - plannedMin) + " min do combinado."
        return null
    }
}
