package com.gabriel.focotdah.domain

/** Um aviso guardado pela central (em vez de aparecer na hora). */
data class Held(val pkg: String, val title: String, val text: String, val ms: Long)

/** Quais grupos têm os avisos guardados. Só a regra; quem escuta o Android é a ponte (device). */
object NotifPolicy {
    /** Sem escolha do usuário, todo grupo fica guardado: nenhum app interrompe. */
    @Suppress("UNUSED_PARAMETER")
    fun holdByDefault(g: Group): Boolean = true

    /** [choice] é a escolha do usuário para o grupo (null = padrão): false deixa o grupo passar. */
    fun holds(g: Group, choice: Boolean?): Boolean = choice ?: holdByDefault(g)
}
