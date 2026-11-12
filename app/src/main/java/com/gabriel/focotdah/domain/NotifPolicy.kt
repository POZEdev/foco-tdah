package com.gabriel.focotdah.domain

/** Um aviso guardado pela central (em vez de aparecer na hora). */
data class Held(val pkg: String, val title: String, val text: String, val ms: Long)

/** Quais grupos têm os avisos guardados. Só a regra; quem escuta o Android é a ponte (device). */
object NotifPolicy {
    /** Sem escolha do usuário, só Compras e Vídeo ficam guardados. */
    fun holdByDefault(g: Group): Boolean = g == Group.SHOP || g == Group.VIDEO

    /** [choice] é a escolha do usuário para o grupo (null = padrão). Grupos livres sempre passam. */
    fun holds(g: Group, choice: Boolean?): Boolean {
        if (Rules.isFree(g)) return false
        return choice ?: holdByDefault(g)
    }
}
