package com.gabriel.focotdah.data

import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Rules

/** Grupo criado pelo usuário. A regra (base) é uma das regras dos grupos que já existem. */
data class CustomGroup(val id: String, val name: String, val base: Group)

/** Um grupo para exibição: os de fábrica e os do usuário, com a regra que vale para ele. */
data class GroupInfo(val key: String, val label: String, val base: Group, val custom: Boolean)

/** Une os grupos de fábrica aos do usuário e diz em qual grupo cada app está. */
class Groups(private val store: Store) {
    private val customs: List<CustomGroup> by lazy { store.customGroups() }
    private val overrides: Map<String, String> by lazy { store.groupKeys() }
    private val list: List<GroupInfo> by lazy {
        Group.values().map { GroupInfo(it.name, it.label, it, false) } +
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
        return GroupInfo(g.name, g.label, g, false)
    }
}
