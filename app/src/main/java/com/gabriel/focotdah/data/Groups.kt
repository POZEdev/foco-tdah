package com.gabriel.focotdah.data

import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Rules

/** Grupo criado pelo usuário. A regra (base) é uma das regras dos grupos que já existem. */
data class CustomGroup(val id: String, val name: String, val base: Group)

/** Um grupo para exibição: os de fábrica e os do usuário, com a regra que vale para ele. */
data class GroupInfo(val key: String, val label: String, val base: Group, val custom: Boolean)

/**
 * Une os grupos de fábrica aos do usuário e diz em qual grupo cada app está.
 * Todos os grupos (de fábrica ou criados) podem ser renomeados, ter a regra trocada e ser excluídos.
 * Apps de um grupo excluído vão para "Outros" (ou, se ele também foi excluído, para o primeiro grupo).
 */
class Groups(private val store: Store) {
    private val customs: List<CustomGroup> by lazy { store.customGroups() }
    private val overrides: Map<String, String> by lazy { store.groupKeys() }
    private val deleted: Set<String> by lazy { store.deletedGroups() }
    private val list: List<GroupInfo> by lazy {
        Group.values().filter { it.name !in deleted }.map { GroupInfo(it.name, store.groupName(it.name) ?: it.label, store.groupBase(it.name) ?: it, false) } +
            customs.map { GroupInfo("c:" + it.id, it.name, it.base, true) }
    }

    fun all(): List<GroupInfo> = list

    fun find(key: String): GroupInfo? = list.firstOrNull { it.key == key }

    fun of(pkg: String): GroupInfo {
        val k = overrides[pkg]
        if (k != null) {
            val f = find(k)
            if (f != null) return f
        }
        val g = Rules.classify(pkg)
        return find(g.name) ?: fallback() ?: GroupInfo(g.name, g.label, g, false)
    }

    /** Para onde vão os apps de um grupo excluído. */
    private fun fallback(): GroupInfo? = find(Group.OTHER.name) ?: list.firstOrNull()
    }
}
