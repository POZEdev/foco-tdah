package com.gabriel.focotdah.domain

/** Jeitos de falar do assistente. Cada chave tem várias frases; a semente escolhe uma sem repetir sempre a mesma. */
object Phrases {
    private val POOL: Map<String, List<String>> = mapOf(
        "hello" to listOf("Oi, Gabriel! O que você gostaria de fazer agora?", "Opa! O que vamos fazer agora?", "Oi! Pode falar, estou ouvindo.", "E aí! Me diz o que você precisa agora."),
        "how" to listOf("Tudo certo por aqui. E você?", "Bem, obrigado! Vamos ao que importa?", "Tranquilo! Em que posso ajudar?"),
        "good" to listOf("Que bom! Aproveita esse embalo.", "Ótimo! Então vamos aproveitar a energia."),
        "thanks" to listOf("Por nada!", "Disponha.", "Sempre que precisar.", "Tamo junto!"),
        "bye" to listOf("Até logo!", "Até mais, bom descanso.", "Falou! Qualquer coisa é só chamar."),
        "struggle" to listOf(
            "Acontece. Vamos começar pequeno: escolhe uma coisa só e eu ligo cinco minutos.",
            "Sem pressão. Quer que eu mostre o que vem agora no seu dia?",
            "Respira. Um passo de cinco minutos já conta. Qual é?"
        ),
        "praise" to listOf("Mandou bem! Isso conta.", "Boa! Um passo de cada vez.", "Parabéns, isso é consistência."),
        "joke" to listOf("Por que o relógio foi ao médico? Porque estava perdendo tempo. Agora, foco!", "Não sou bom de piada, mas sou bom de cronômetro."),
        "who" to listOf("Sou o assistente do Foco Maria Flor. Entendo o que você fala e mexo no app por você, sem internet e sem custo."),
        "help" to listOf(
            "Pode falar: abrir um app com objetivo e tempo, pesquisar no YouTube ou Mercado Livre, guardar uma ideia, criar uma tarefa, começar ou concluir uma tarefa, ver os avisos, ou avisar que o bebê dormiu."
        ),
        "ask_purpose" to listOf("Pra quê você vai abrir %s?", "Qual é o objetivo no %s?", "O que você quer fazer no %s?"),
        "ask_minutes" to listOf("Quanto tempo? 5, 10, 15 ou 20 minutos.", "Quantos minutos? Pode falar 5, 10, 15 ou 20.", "Por quanto tempo?"),
        "opening" to listOf("Abrindo %s.", "Certo, %s.", "Já abro o %s.", "Vamos de %s."),
        "searching" to listOf("Pesquisando %s.", "Procurando %s.", "Beleza, buscando %s."),
        "idea_saved" to listOf("Ideia guardada.", "Anotado na lâmpada.", "Guardei.", "Pronto, está nas ideias."),
        "idea_mode" to listOf("Pode falar a ideia. Quando terminar, diga pronto.", "Estou ouvindo. Fala a ideia e diz pronto no fim."),
        "unknown" to listOf("Não entendi. Quer guardar isso como ideia?", "Hmm, não peguei. Posso guardar como ideia?"),
        "cancelled" to listOf("Cancelado.", "Tudo bem, deixei pra lá.", "Ok, parei."),
        "nothing" to listOf("Não ouvi nada. Toque no microfone pra tentar de novo.", "Silêncio por aqui. Toque pra falar outra vez."),
        "notices_none" to listOf("Nenhum aviso pendente.", "Sem avisos por enquanto."),
        "notices_some" to listOf("Você tem %s avisos.", "Tem %s avisos esperando."),
        "finished" to listOf("Tarefa concluída. Parabéns!", "Feita! Bom trabalho."),
        "no_task" to listOf("Não tem tarefa em andamento.", "Nenhuma tarefa rodando agora."),
        "baby_on" to listOf("Modo bebê ligado. Vou pausar as regras.", "Pausei as regras enquanto a Maria Flor precisa de você."),
        "baby_off" to listOf("Modo bebê desligado. Voltamos ao normal.", "Regras de volta.")
    )

    /** [key] escolhe o grupo; [seed] o jeito; [arg] entra no %s. */
    fun say(key: String, seed: Int = 0, arg: String = ""): String {
        val list = POOL[key] ?: return ""
        val s = list[Math.floorMod(seed, list.size)]
        return if (s.contains("%s")) s.replace("%s", arg) else s
    }

    fun has(key: String): Boolean = POOL.containsKey(key)
    fun count(key: String): Int = POOL[key]?.size ?: 0
}
