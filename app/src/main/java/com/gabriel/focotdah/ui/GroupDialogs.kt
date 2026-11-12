package com.gabriel.focotdah.ui

import com.gabriel.focotdah.data.CustomGroup
import com.gabriel.focotdah.data.GroupInfo
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.domain.Group

/** Criar, renomear, mudar a regra e excluir grupos do usuário. */
object GroupDialogs {
    private val RULES: List<Pair<Group, String>> = listOf(
        Pair(Group.OPEN, "Livre: abre direto, sem trava"),
        Pair(Group.COMM, "Aviso de tempo ao abrir"),
        Pair(Group.TOOLS, "Ferramenta: propósito rápido"),
        Pair(Group.OTHER, "Distração: propósito e some no foco")
    )

    /** Cria um grupo. Ao terminar, devolve a chave do novo grupo. */
    fun create(host: Host, onDone: (String) -> Unit) {
        val ui = host.ui
        ui.dialog { box, d ->
            box.addView(ui.text("Novo grupo", 22f, ui.ink, true))
            val et = ui.input("Nome (ex.: Inteligência artificial)")
            box.addView(et, ui.lp(top = 12))
            box.addView(ui.text("Regra do grupo (toque para criar)", 13f, ui.dim), ui.lp(top = 14))
            for ((base, label) in RULES) {
                box.addView(ui.pill(label, small = true) {
                    val name = et.text.toString().trim()
                    if (name.isEmpty()) {
                        host.toast("Escreva o nome primeiro.")
                    } else {
                        val id = "g" + System.currentTimeMillis()
                        val all = host.store.customGroups() + CustomGroup(id, name, base)
                        host.store.saveCustomGroups(all)
                        d.dismiss()
                        onDone("c:" + id)
                    }
                }, ui.lp(top = 8))
            }
            box.addView(ui.pill("Cancelar", small = true) { d.dismiss() }, ui.lp(top = 12))
        }
    }

    /** Menu de um grupo do usuário: renomear, mudar a regra ou excluir. */
    fun manage(host: Host, info: GroupInfo, onDone: () -> Unit) {
        if (!info.custom) {
            host.toast("Grupos de fábrica não podem ser alterados.")
            return
        }
        val id = info.key.removePrefix("c:")
        host.ui.listDialog(info.label, listOf("Renomear", "Mudar a regra", "Excluir grupo")) { i ->
            when (i) {
                0 -> rename(host, id, info.label, onDone)
                1 -> host.ui.listDialog("Regra de " + info.label, RULES.map { it.second }) { r ->
                    update(host, id) { CustomGroup(it.id, it.name, RULES[r].first) }
                    onDone()
                }
                else -> host.ui.confirmDialog("Excluir " + info.label + "?", "Os apps dele voltam ao grupo de fábrica.", "Excluir") {
                    host.store.saveCustomGroups(host.store.customGroups().filter { it.id != id })
                    onDone()
                }
            }
        }
    }

    /** Lista os grupos do usuário, com a opção de criar um novo. */
    fun manageAll(host: Host, onDone: () -> Unit) {
        val groups = Groups(host.store).all().filter { it.custom }
        val labels = groups.map { it.label } + "＋ Novo grupo"
        host.ui.listDialog("Seus grupos", labels) { i ->
            if (i < groups.size) manage(host, groups[i], onDone) else create(host) { onDone() }
        }
    }

    private fun update(host: Host, id: String, change: (CustomGroup) -> CustomGroup) {
        host.store.saveCustomGroups(host.store.customGroups().map { if (it.id == id) change(it) else it })
    }

    private fun rename(host: Host, id: String, current: String, onDone: () -> Unit) {
        val ui = host.ui
        ui.dialog { box, d ->
            box.addView(ui.text("Renomear grupo", 22f, ui.ink, true))
            val et = ui.input("Nome", current)
            box.addView(et, ui.lp(top = 12))
            val r = ui.row()
            r.addView(ui.pill("Cancelar", small = true) { d.dismiss() }, ui.lp(weight = 1f, end = 8))
            r.addView(ui.pill("Salvar", accent = true, small = true) {
                val name = et.text.toString().trim()
                if (name.isNotEmpty()) {
                    update(host, id) { CustomGroup(it.id, name, it.base) }
                    d.dismiss()
                    onDone()
                }
            }, ui.lp(weight = 1f))
            box.addView(r, ui.lp(top = 14))
        }
    }
}
