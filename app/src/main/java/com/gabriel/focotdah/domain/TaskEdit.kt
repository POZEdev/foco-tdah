package com.gabriel.focotdah.domain

/** "Adiar o inglês para amanhã": adia uma tarefa. id nulo = a tarefa da vez. */
data class PostponeAsk(val id: String?, val p: Postpone) : Ask()

/** "Apagar a tarefa piano": pede confirmação antes de apagar. */
data class DeleteTaskAsk(val id: String) : Ask()

/** "Mudar o inglês para 30 minutos" ou "mudar o piano para as 20h". */
data class EditTaskAsk(val id: String, val minutes: Int?, val startMin: Int?) : Ask()

/** "Desfazer": tira o feito da última tarefa (ou da tarefa dita). */
data class UndoAsk(val id: String?) : Ask()

/** Editar tarefas pela voz. Só calcula; a tela guarda. [find] acha a tarefa citada na frase. */
object TaskEdit {
    private val POSTPONE = setOf("adiar", "adia", "adie", "remarcar", "remarca", "remarque", "empurrar", "empurra", "empurre", "postergar")
    private val DELETE = setOf("apagar", "apaga", "apague", "excluir", "exclui", "exclua", "remover", "remove", "remova", "deletar", "deleta", "delete")
    private val EDIT = setOf("mudar", "muda", "mude", "trocar", "troca", "troque", "alterar", "altera", "altere", "editar", "edita", "edite", "ajustar", "ajusta", "ajuste")
    private val UNDO = setOf("desfazer", "desfaz", "desfaca", "desmarcar", "desmarca", "desmarque")

    fun parse(raw: List<String>, find: () -> String?): Ask? {
        val n = raw.map { Voice.norm(it).replace(" ", "") }.filter { it.isNotEmpty() }
        if (n.isEmpty()) return null
        val first = n[0]
        val joined = n.joinToString(" ")
        if (first in UNDO || joined.contains("volta atras") || joined.contains("voltar atras") || joined.contains("nao terminei")) {
            return UndoAsk(find())
        }
        if (first in POSTPONE) {
            val am = n.indexOf("amanha")
            val p = if (am > 0 && n.subList(0, am).contains("depois")) Postpone.OTHER_DAY
            else if (am >= 0) Postpone.TOMORROW
            else Postpone.LATER
            return PostponeAsk(find(), p)
        }
        if (first in DELETE) {
            val id = find() ?: return null
            return DeleteTaskAsk(id)
        }
        if (first in EDIT) {
            val id = find() ?: return null
            val minutes = TaskTalk.parseMinutes(raw.joinToString(" "))
            val hour = hour(n)
            if (minutes == null && hour == null) return null
            return EditTaskAsk(id, minutes, hour)
        }
        return null
    }

    /** Minutos desde a meia-noite quando a frase diz "15h", "15h30" ou "às 15"; null se não disser a hora. */
    fun hour(n: List<String>): Int? {
        for (i in n.indices) {
            val m = Regex("^(\\d{1,2})h(\\d{2})?$").find(n[i])
            if (m != null) {
                val h = m.groupValues[1].toInt()
                val mi = m.groupValues[2].ifEmpty { "0" }.toInt()
                if (h in 0..23 && mi in 0..59) return h * 60 + mi + pm(n, i + 1, h)
            }
            if (n[i] == "as" && i + 1 < n.size) {
                val h = n[i + 1].toIntOrNull() ?: continue
                if (h !in 0..23) continue
                var j = i + 2
                if (n.getOrNull(j) == "horas" || n.getOrNull(j) == "hora") j += 1
                var add = 0
                if (n.getOrNull(j) == "e" && n.getOrNull(j + 1) == "meia") { add = 30; j += 2 }
                return h * 60 + add + pm(n, j, h)
            }
        }
        return null
    }

    /** "da tarde" ou "da noite" depois de uma hora de 1 a 11 soma 12 horas. */
    private fun pm(n: List<String>, at: Int, h: Int): Int =
        if (n.getOrNull(at) == "da" && n.getOrNull(at + 1) in setOf("tarde", "noite") && h in 1..11) 12 * 60 else 0
}
