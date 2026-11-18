package com.gabriel.focotdah.domain

/** O que fazer quando um app é aberto por fora do Foco: a mesma regra de quando abre pelo Foco. */
object Outside {
    enum class Action { NONE, TIME, PURPOSE, WAIT }

    fun action(entry: Entry): Action = when (entry) {
        Entry.DIRECT -> Action.NONE
        Entry.DIRECT_WITH_LIMIT -> Action.TIME
        Entry.PURPOSE -> Action.PURPOSE
        Entry.WAIT -> Action.WAIT
    }
}
