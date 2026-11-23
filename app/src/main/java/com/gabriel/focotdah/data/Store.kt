package com.gabriel.focotdah.data

import android.content.Context
import android.content.SharedPreferences
import com.gabriel.focotdah.domain.Defaults
import com.gabriel.focotdah.domain.DoneEntry
import com.gabriel.focotdah.domain.GoalEntry
import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Held
import com.gabriel.focotdah.domain.Kind
import com.gabriel.focotdah.domain.Mode
import com.gabriel.focotdah.domain.Quick
import com.gabriel.focotdah.domain.Todo
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek

/** Persistência simples (SharedPreferences + JSON). Só guarda dados; regras ficam em domain/. */
class Store(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("foco", Context.MODE_PRIVATE)

    var mode: Mode
        get() = try { Mode.valueOf(sp.getString("mode", Mode.AUTO.name) ?: Mode.AUTO.name) } catch (e: Exception) { Mode.AUTO }
        set(v) { sp.edit().putString("mode", v.name).apply() }

    var workStartHour: Int
        get() = sp.getInt("workStart", 8)
        set(v) { sp.edit().putInt("workStart", v).apply() }

    var workEndHour: Int
        get() = sp.getInt("workEnd", 17)
        set(v) { sp.edit().putInt("workEnd", v).apply() }

    /** Trava de propósito em todos os apps (menos bancos). Desligada = só nas distrações. */
    var purposeAll: Boolean
        get() = sp.getBoolean("purposeAll", true)
        set(v) { sp.edit().putBoolean("purposeAll", v).apply() }

    /** Lista de apps agrupada (true) ou em ordem alfabética (false). */
    var grouped: Boolean
        get() = sp.getBoolean("grouped", true)
        set(v) { sp.edit().putBoolean("grouped", v).apply() }

    /** Ícones: 0 = coloridos, 1 = preto e branco, 2 = sem ícones. */
    var iconMode: Int
        get() = sp.getInt("iconMode", 1)
        set(v) { sp.edit().putInt("iconMode", v).apply() }

    fun isCollapsed(key: String): Boolean = sp.getStringSet("collapsed", emptySet())?.contains(key) == true

    fun setCollapsed(key: String, collapsed: Boolean) {
        val s = HashSet(sp.getStringSet("collapsed", emptySet()) ?: emptySet())
        if (collapsed) s.add(key) else s.remove(key)
        sp.edit().putStringSet("collapsed", s).apply()
    }

    /** Limite escolhido por app: null = padrão do grupo, 0 = livre, maior que 0 = minutos. */
    fun limit(pkg: String): Int? {
        return try {
            val o = JSONObject(sp.getString("limits", "{}"))
            if (o.has(pkg)) o.getInt(pkg) else null
        } catch (e: Exception) { null }
    }

    fun setLimit(pkg: String, minutes: Int?) {
        val o = try { JSONObject(sp.getString("limits", "{}")) } catch (e: Exception) { JSONObject() }
        if (minutes == null) o.remove(pkg) else o.put(pkg, minutes)
        sp.edit().putString("limits", o.toString()).apply()
    }

    /** Grupo de cada app, como chave: nome do grupo de fábrica ou "c:" mais o id de um grupo do usuário. */
    // a organização padrão (Preset) vale até haver uma escolha salva no aparelho
    private fun groupsRaw(): String = sp.getString("groups", null) ?: Preset.GROUPS
    private fun customRaw(): String = sp.getString("customGroups", null) ?: Preset.CUSTOM

    /** Volta os grupos para a organização padrão (Preset). Limites e nomes ficam como estão. */
    fun restorePreset() {
        sp.edit().putString("groups", Preset.GROUPS).putString("customGroups", Preset.CUSTOM)
            .putStringSet("gDeleted", emptySet()).apply()
    }

    /** Grupos de fábrica que você excluiu (os apps deles vão para outro grupo). */
    fun deletedGroups(): Set<String> = sp.getStringSet("gDeleted", emptySet()) ?: emptySet()

    fun setGroupDeleted(key: String, deleted: Boolean) {
        val s = HashSet(deletedGroups())
        if (deleted) s.add(key) else s.remove(key)
        sp.edit().putStringSet("gDeleted", s).apply()
    }

    fun groupKeys(): Map<String, String> {
        val out = HashMap<String, String>()
        try {
            val o = JSONObject(groupsRaw())
            val it = o.keys()
            while (it.hasNext()) { val k = it.next(); out[k] = o.getString(k) }
        } catch (e: Exception) { }
        return out
    }

    fun setGroupKey(pkg: String, key: String) {
        val o = try { JSONObject(groupsRaw()) } catch (e: Exception) { JSONObject() }
        o.put(pkg, key)
        sp.edit().putString("groups", o.toString()).apply()
    }

    fun customGroups(): List<CustomGroup> {
        val out = ArrayList<CustomGroup>()
        try {
            val arr = JSONArray(customRaw())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                try {
                    out.add(CustomGroup(o.getString("i"), o.getString("n"), Group.valueOf(o.getString("b"))))
                } catch (e: Exception) { }
            }
        } catch (e: Exception) { }
        return out
    }

    fun saveCustomGroups(list: List<CustomGroup>) {
        val arr = JSONArray()
        for (g in list) arr.put(JSONObject().put("i", g.id).put("n", g.name).put("b", g.base.name))
        sp.edit().putString("customGroups", arr.toString()).apply()
    }

    /** Texto com os grupos e limites escolhidos, para virar padrão no código. */
    fun exportPrefs(): String {
        val out = JSONObject()
        out.put("groups", try { JSONObject(groupsRaw()) } catch (e: Exception) { JSONObject() })
        out.put("customGroups", try { JSONArray(customRaw()) } catch (e: Exception) { JSONArray() })
        out.put("limits", try { JSONObject(sp.getString("limits", "{}")) } catch (e: Exception) { JSONObject() })
        out.put("groupNames", obj("gNames"))
        out.put("groupRules", obj("gBases"))
        return out.toString(2)
    }

    private fun obj(key: String): JSONObject =
        try { JSONObject(sp.getString(key, "{}") ?: "{}") } catch (e: Exception) { JSONObject() }

    /** Nome escolhido para um grupo de fábrica (null = nome original). */
    fun groupName(key: String): String? {
        val o = obj("gNames")
        return if (o.has(key)) o.getString(key) else null
    }

    fun setGroupName(key: String, name: String?) {
        val o = obj("gNames")
        if (name == null) o.remove(key) else o.put(key, name)
        sp.edit().putString("gNames", o.toString()).apply()
    }

    /** Regra escolhida para um grupo de fábrica (null = regra original). */
    fun groupBase(key: String): Group? {
        val o = obj("gBases")
        return try { if (o.has(key)) Group.valueOf(o.getString(key)) else null } catch (e: Exception) { null }
    }

    fun setGroupBase(key: String, base: Group?) {
        val o = obj("gBases")
        if (base == null) o.remove(key) else o.put(key, base.name)
        sp.edit().putString("gBases", o.toString()).apply()
    }

    /** App aberto pelo Foco que ainda está em uso: nome e quando começou. */
    var sessionApp: String?
        get() = sp.getString("sessionApp", null)
        set(v) { sp.edit().putString("sessionApp", v).apply() }

    var sessionStart: Long
        get() = sp.getLong("sessionStart", 0L)
        set(v) { sp.edit().putLong("sessionStart", v).apply() }

    /** Último grupo escolhido na roda de apps (null = ainda não escolheu). */
    var wheelGroup: String?
        get() = sp.getString("wheelGroup", null)
        set(v) { sp.edit().putString("wheelGroup", v).apply() }

    /** Link da conversa do Claude que o botão do Claude abre (vazio = conversa nova). */
    var claudeLink: String
        get() = sp.getString("claudeLink", "") ?: ""
        set(v) { sp.edit().putString("claudeLink", v).apply() }

    /** Sessão em uso: pacote, objetivo e a tarefa de onde o tempo sai (para o aviso de fim). */
    var sessionPkg: String?
        get() = sp.getString("sessionPkg", null)
        set(v) { sp.edit().putString("sessionPkg", v).apply() }

    /** Última vez que o Foco viu o app da sessão na frente (marca o fim real do uso). */
    var sessionSeen: Long
        get() = sp.getLong("sessionSeen", 0L)
        set(v) { sp.edit().putLong("sessionSeen", v).apply() }

    var sessionGoal: String?
        get() = sp.getString("sessionGoal", null)
        set(v) { sp.edit().putString("sessionGoal", v).apply() }

    var sessionNext: String?
        get() = sp.getString("sessionNext", null)
        set(v) { sp.edit().putString("sessionNext", v).apply() }

    /** Minutos estendidos hoje ("+5 min"). Zera sozinho no dia seguinte. */
    fun extraToday(): Int {
        val day = java.time.LocalDate.now().toEpochDay()
        return if (sp.getLong("extraDay", -1L) == day) sp.getInt("extraMin", 0) else 0
    }

    fun addExtra(min: Int) {
        val day = java.time.LocalDate.now().toEpochDay()
        sp.edit().putLong("extraDay", day).putInt("extraMin", extraToday() + min).apply()
    }

    /** Trava forte: o Foco cobre o app (objetivo ao abrir por fora e fim do tempo). Precisa de "Aparecer por cima". */
    var strongLock: Boolean
        get() = sp.getBoolean("strongLock", true)
        set(v) { sp.edit().putBoolean("strongLock", v).apply() }

    /** Pessoas cujas mensagens sempre passam (nome como aparece no aviso, ex.: "Meu Amor"). */
    fun passPeople(): List<String> =
        (sp.getString("passPeople", "") ?: "").split(",").map { it.trim() }.filter { it.isNotEmpty() }

    fun setPassPeople(text: String) {
        sp.edit().putString("passPeople", text).apply()
    }

    /** Objetivo recente de um app: voltar a ele antes do tempo acabar não pede a frase de novo. */
    fun recentGoal(pkg: String): Pair<String, Long>? {
        return try {
            val o = JSONObject(sp.getString("recentGoals", "{}") ?: "{}")
            if (!o.has(pkg)) return null
            val g = o.getJSONObject(pkg)
            val end = g.getLong("e")
            if (end <= System.currentTimeMillis()) null else Pair(g.getString("g"), end)
        } catch (e: Exception) { null }
    }

    fun setRecentGoal(pkg: String, goal: String, endMs: Long) {
        if (goal.isBlank()) return
        val o = try { JSONObject(sp.getString("recentGoals", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
        o.put(pkg, JSONObject().put("g", goal).put("e", endMs))
        sp.edit().putString("recentGoals", o.toString()).apply()
    }

    /** Quando a sessão em uso termina (ms), para a contagem do objetivo flutuante. */
    var sessionEnd: Long
        get() = sp.getLong("sessionEnd", 0L)
        set(v) { sp.edit().putLong("sessionEnd", v).apply() }

    /** Objetivo flutuante e bolinha de avisos por cima dos apps (precisa de "Aparecer por cima"). */
    var floatOn: Boolean
        get() = sp.getBoolean("floatOn", true)
        set(v) { sp.edit().putBoolean("floatOn", v).apply() }

    /** Previsão do tempo: cidade escolhida e a última resposta guardada (para não buscar toda hora). */
    var weatherCity: String
        get() = sp.getString("weatherCity", "Resende") ?: "Resende"
        set(v) { sp.edit().putString("weatherCity", v).apply() }

    var weatherJson: String?
        get() = sp.getString("weatherJson", null)
        set(v) { sp.edit().putString("weatherJson", v).apply() }

    var weatherAt: Long
        get() = sp.getLong("weatherAt", 0L)
        set(v) { sp.edit().putLong("weatherAt", v).apply() }

    // ---------- fim de dia ----------
    /** Dia (epoch day) em que o dia foi fechado por último. */
    var closedDay: Long
        get() = sp.getLong("closedDay", -1L)
        set(v) { sp.edit().putLong("closedDay", v).apply() }

    /** Dia em que você tocou "Ainda não" no cartão de fim de dia. */
    var laterDay: Long
        get() = sp.getLong("laterDay", -1L)
        set(v) { sp.edit().putLong("laterDay", v).apply() }

    /** Frases do fim de dia (epoch day -> frase), para a revisão semanal. */
    fun dayNotes(): Map<Long, String> {
        val out = HashMap<Long, String>()
        try {
            val o = JSONObject(sp.getString("dayNotes", "{}") ?: "{}")
            val it = o.keys()
            while (it.hasNext()) { val k = it.next(); out[k.toLong()] = o.getString(k) }
        } catch (e: Exception) { }
        return out
    }

    fun setDayNote(day: Long, text: String) {
        val o = try { JSONObject(sp.getString("dayNotes", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
        if (text.isBlank()) o.remove(day.toString()) else o.put(day.toString(), text)
        sp.edit().putString("dayNotes", o.toString()).apply()
    }

    /** Data do nascimento da Maria Flor (epoch day). 0 = ainda não nasceu / não informada. */
    var birthDay: Long
        get() = sp.getLong("birthDay", 0L)
        set(v) { sp.edit().putLong("birthDay", v).apply() }

    /** Pausa do bebê vale até este instante (ms). 0 = sem pausa. */
    var babyUntil: Long
        get() = sp.getLong("babyUntil", 0L)
        set(v) { sp.edit().putLong("babyUntil", v).apply() }

    /** Atividade principal do trabalho (vale só no dia guardado em mainWorkDay). */
    var mainWork: String
        get() = sp.getString("mainWork", "") ?: ""
        set(v) { sp.edit().putString("mainWork", v).apply() }

    var mainWorkDay: Long
        get() = sp.getLong("mainWorkDay", -1L)
        set(v) { sp.edit().putLong("mainWorkDay", v).apply() }

    /** Dia (epoch day) em que a principal foi marcada como feita. */
    var mainWorkDone: Long
        get() = sp.getLong("mainWorkDone", -1L)
        set(v) { sp.edit().putLong("mainWorkDone", v).apply() }

    /** A principal de hoje, ou null se ainda não foi escolhida hoje. */
    fun mainWorkToday(day: Long): String? = if (mainWorkDay == day && mainWork.isNotBlank()) mainWork else null

    /** Atividade em andamento (começada com o botão Começar) e quando o tempo acaba. */
    var activeId: String?
        get() = sp.getString("activeId", null)
        set(v) { sp.edit().putString("activeId", v).apply() }

    var activeUntil: Long
        get() = sp.getLong("activeUntil", 0L)
        set(v) { sp.edit().putLong("activeUntil", v).apply() }

    fun clearActive() {
        sp.edit().remove("activeId").remove("activeUntil").apply()
    }

    /** WhatsApp liberado (sem propósito) até este instante: dentro do bloco de mensagens e ligações. */
    var commFreeUntil: Long
        get() = sp.getLong("commFreeUntil", 0L)
        set(v) { sp.edit().putLong("commFreeUntil", v).apply() }

    fun commLiberated(): Boolean = commFreeUntil > System.currentTimeMillis()

    /** Tempo guardado de hoje por app: minutos que sobraram quando você terminou antes. */
    /** Tempo que sobra não é mais guardado: terminar antes é mérito, não crédito. */
    fun savedMinutes(pkg: String, day: Long): Int = 0

    fun setSavedMinutes(pkg: String, day: Long, min: Int) {
        sp.edit().putInt("saved_" + day + "_" + pkg, min.coerceAtLeast(0)).apply()
    }

    /** Tarefas puxadas para agora na linha do dia: (id, título, quando). */
    fun pullLog(): List<Triple<String, String, Long>> {
        val out = ArrayList<Triple<String, String, Long>>()
        try {
            val arr = JSONArray(sp.getString("pullLog", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(Triple(o.getString("i"), o.optString("n"), o.getLong("t")))
            }
        } catch (e: Exception) { }
        return out
    }

    fun addPullLog(id: String, title: String, ms: Long) {
        val arr = JSONArray()
        for (x in (pullLog() + Triple(id, title, ms)).takeLast(800)) {
            arr.put(JSONObject().put("i", x.first).put("n", x.second).put("t", x.third))
        }
        sp.edit().putString("pullLog", arr.toString()).apply()
    }

    // ---------- atividades (editáveis) ----------
    fun todos(): List<Todo> {
        val raw = sp.getString("todos", null) ?: return Defaults.todos()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<Todo>()
            for (i in 0 until arr.length()) out.add(todoFromJson(arr.getJSONObject(i)))
            out
        } catch (e: Exception) {
            Defaults.todos()
        }
    }

    fun saveTodos(list: List<Todo>) {
        val arr = JSONArray()
        for (t in list) arr.put(todoToJson(t))
        sp.edit().putString("todos", arr.toString()).apply()
    }

    fun resetTodos() {
        sp.edit().remove("todos").apply()
    }

    /** 6.9, uma vez só: o inglês vira Duolingo (o livro está no Rio) e entra o exercício (3 vezes por semana). */
    fun migrate69() {
        if (sp.getBoolean("mig69", false)) return
        val list = todos().map { t ->
            if (t.id == "ingles") t.copy(title = "Inglês: Duolingo", minutes = 10, firstStep = "Abrir o Duolingo e fazer uma lição") else t
        }.toMutableList()
        if (list.none { it.id == "exercicio" }) {
            list.add(Todo(
                id = "exercicio", title = "Exercício: corrida ou calistenia", minutes = 20,
                firstStep = "Calçar o tênis: corrida de 20 min ou calistenia de 15 (flexão, agachamento, prancha)",
                kind = Kind.PRACTICE, offWork = true, priority = 4, timesPerWeek = 3
            ))
        }
        saveTodos(list)
        sp.edit().putBoolean("mig69", true).apply()
    }

    /** 6.12: entra o bloco "Mensagens e ligações" logo depois do trabalho. */
    fun migrate612() {
        if (sp.getBoolean("mig612", false)) return
        val list = todos().toMutableList()
        if (list.none { it.id == "mensagens" }) list.add(0, Defaults.mensagens())
        saveTodos(list)
        sp.edit().putBoolean("mig612", true).apply()
    }

    /** 6.30: avisos da familia e da agua e tarefas da mudanca entram na linha do dia (uma vez). */
    fun migrate630() {
        if (sp.getBoolean("mig630", false)) return
        val list = todos().toMutableList()
        for (t in Defaults.v630()) if (list.none { it.id == t.id }) list.add(t)
        saveTodos(list)
        sp.edit().putBoolean("mig630", true).apply()
    }

    private fun todoToJson(t: Todo): JSONObject {
        val days = JSONArray()
        for (d in t.days) days.put(d.value)
        val o = JSONObject()
        o.put("id", t.id)
        o.put("title", t.title)
        o.put("min", t.minutes)
        o.put("step", t.firstStep)
        o.put("kind", t.kind.name)
        o.put("days", days)
        o.put("s", t.startMin)
        o.put("e", t.endMin)
        o.put("wk", t.perWeek)
        o.put("once", t.once)
        o.put("off", t.offWork)
        o.put("after", t.afterId ?: "")
        o.put("prio", t.priority)
        o.put("on", t.active)
        o.put("tpw", t.timesPerWeek)
        return o
    }

    private fun todoFromJson(o: JSONObject): Todo {
        val days = HashSet<DayOfWeek>()
        val arr = o.getJSONArray("days")
        for (i in 0 until arr.length()) days.add(DayOfWeek.of(arr.getInt(i)))
        val after = o.optString("after", "")
        val kind = try { Kind.valueOf(o.getString("kind")) } catch (e: Exception) { Kind.TASK }
        return Todo(
            id = o.getString("id"),
            title = o.getString("title"),
            minutes = o.getInt("min"),
            firstStep = o.getString("step"),
            kind = kind,
            days = days,
            startMin = o.getInt("s"),
            endMin = o.getInt("e"),
            perWeek = o.getBoolean("wk"),
            once = o.getBoolean("once"),
            offWork = o.getBoolean("off"),
            afterId = if (after.isEmpty()) null else after,
            priority = o.getInt("prio"),
            active = o.getBoolean("on"),
            timesPerWeek = o.optInt("tpw", 0)
        )
    }

    // ---------- registro ----------
    fun log(): List<DoneEntry> {
        val out = ArrayList<DoneEntry>()
        try {
            val arr = JSONArray(sp.getString("log", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(DoneEntry(o.getString("id"), o.getLong("t"), o.optInt("m", 0), o.optString("n", "")))
            }
        } catch (e: Exception) { /* registro corrompido: começa vazio */ }
        return out
    }

    fun addDone(e: DoneEntry) {
        val list = log().toMutableList()
        list.add(e)
        val arr = JSONArray()
        for (x in list.takeLast(2000)) {
            arr.put(JSONObject().put("id", x.id).put("t", x.epochMs).put("m", x.minutes).put("n", x.title))
        }
        sp.edit().putString("log", arr.toString()).apply()
    }

    /** Desfaz um "feito": tira essa entrada do registro. */
    fun removeDone(e: DoneEntry) {
        val list = log().toMutableList()
        val i = list.indexOfLast { it.id == e.id && it.epochMs == e.epochMs }
        if (i < 0) return
        list.removeAt(i)
        val arr = JSONArray()
        for (x in list) {
            arr.put(JSONObject().put("id", x.id).put("t", x.epochMs).put("m", x.minutes).put("n", x.title))
        }
        sp.edit().putString("log", arr.toString()).apply()
    }

    fun skips(): Map<String, Long> {
        val out = HashMap<String, Long>()
        try {
            val o = JSONObject(sp.getString("skip", "{}"))
            val it = o.keys()
            while (it.hasNext()) { val k = it.next(); out[k] = o.getLong(k) }
        } catch (e: Exception) { }
        return out
    }

    fun setSkip(id: String, untilMs: Long) {
        val o = JSONObject()
        for ((k, v) in skips()) o.put(k, v)
        o.put(id, untilMs)
        sp.edit().putString("skip", o.toString()).apply()
    }

    /** Grupos que o usuário trocou à mão (pacote -> grupo). */
    fun groupOverride(pkg: String): Group? {
        return try {
            val o = JSONObject(groupsRaw())
            if (o.has(pkg)) Group.valueOf(o.getString(pkg)) else null
        } catch (e: Exception) { null }
    }

    fun setGroup(pkg: String, g: Group) {
        val o = try { JSONObject(groupsRaw()) } catch (e: Exception) { JSONObject() }
        o.put(pkg, g.name)
        sp.edit().putString("groups", o.toString()).apply()
    }

    // ---------- ideias ----------
    fun ideas(): List<Pair<Long, String>> {
        val out = ArrayList<Pair<Long, String>>()
        try {
            val arr = JSONArray(sp.getString("ideas", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(Pair(o.getLong("t"), o.getString("s")))
            }
        } catch (e: Exception) { }
        return out
    }

    fun addIdea(text: String, nowMs: Long) {
        val arr = JSONArray()
        for ((t, s) in ideas()) arr.put(JSONObject().put("t", t).put("s", s))
        arr.put(JSONObject().put("t", nowMs).put("s", text))
        sp.edit().putString("ideas", arr.toString()).apply()
    }

    // ---------- sessões de apps (base dos avisos rápidos da próxima versão) ----------
    /** Guarda cada uso de app: nome, tempo previsto, tempo real e hora. Fica com os últimos 600. */
    fun logSession(app: String, plannedMin: Int, actualMin: Int, atMs: Long) {
        val old = try { JSONArray(sp.getString("sessions", "[]") ?: "[]") } catch (e: Exception) { JSONArray() }
        val keep = JSONArray()
        val from = if (old.length() > 599) old.length() - 599 else 0
        for (i in from until old.length()) keep.put(old.get(i))
        keep.put(JSONObject().put("a", app).put("p", plannedMin).put("r", actualMin).put("t", atMs))
        sp.edit().putString("sessions", keep.toString()).apply()
    }

    /** Os usos já registrados, do mais antigo ao mais novo (base dos avisos rápidos). */
    fun usedSessions(): List<com.gabriel.focotdah.domain.UsedSession> {
        val out = ArrayList<com.gabriel.focotdah.domain.UsedSession>()
        try {
            val arr = JSONArray(sp.getString("sessions", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(com.gabriel.focotdah.domain.UsedSession(o.optString("a"), o.optInt("p"), o.optInt("r"), o.optLong("t")))
            }
        } catch (e: Exception) { }
        return out
    }

    fun clearIdeas() { sp.edit().putString("ideas", "[]").apply() }

    fun updateIdea(t: Long, text: String) {
        val arr = JSONArray()
        for ((k, s) in ideas()) arr.put(JSONObject().put("t", k).put("s", if (k == t) text else s))
        sp.edit().putString("ideas", arr.toString()).apply()
    }

    fun removeIdea(t: Long) {
        val arr = JSONArray()
        for ((k, s) in ideas()) if (k != t) arr.put(JSONObject().put("t", k).put("s", s))
        sp.edit().putString("ideas", arr.toString()).apply()
    }

    // ---------- histórico: objetivos, remarcações, avisos e uso (nada é apagado) ----------
    fun goals(): List<GoalEntry> {
        val out = ArrayList<GoalEntry>()
        try {
            val arr = JSONArray(sp.getString("goals", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(GoalEntry(o.getLong("s"), o.getString("p"), o.optString("l"), o.optString("g"),
                    o.optInt("a"), o.optLong("e", 0L), o.optInt("x"), o.optString("o", "foco")))
            }
        } catch (e: Exception) { }
        return out
    }

    private fun saveGoals(list: List<GoalEntry>) {
        val arr = JSONArray()
        for (g in list.takeLast(1500)) {
            arr.put(JSONObject().put("s", g.start).put("p", g.pkg).put("l", g.label).put("g", g.goal)
                .put("a", g.asked).put("e", g.end).put("x", g.extra).put("o", g.source))
        }
        sp.edit().putString("goals", arr.toString()).apply()
    }

    /** Começa um objetivo novo; o anterior que ainda estava aberto termina aqui. */
    fun startGoal(g: GoalEntry) {
        val list = goals().map { if (it.end == 0L) it.copy(end = g.start) else it }
        saveGoals(list + g)
    }

    /** Voltou ao Foco: o objetivo aberto termina agora. */
    fun closeGoal(nowMs: Long) {
        val list = goals()
        if (list.none { it.end == 0L }) return
        saveGoals(list.map { if (it.end == 0L) it.copy(end = nowMs) else it })
    }

    /** Estendeu o tempo do objetivo aberto. */
    fun addGoalExtra(min: Int) {
        val list = goals()
        val last = list.lastOrNull() ?: return
        if (last.end != 0L) return
        saveGoals(list.dropLast(1) + last.copy(extra = last.extra + min))
    }

    /** Remarcações: (id, título, quando). */
    fun skipLog(): List<Triple<String, String, Long>> {
        val out = ArrayList<Triple<String, String, Long>>()
        try {
            val arr = JSONArray(sp.getString("skipLog", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(Triple(o.getString("i"), o.optString("n"), o.getLong("t")))
            }
        } catch (e: Exception) { }
        return out
    }

    fun addSkipLog(id: String, title: String, ms: Long) {
        val arr = JSONArray()
        for (x in (skipLog() + Triple(id, title, ms)).takeLast(800)) {
            arr.put(JSONObject().put("i", x.first).put("n", x.second).put("t", x.third))
        }
        sp.edit().putString("skipLog", arr.toString()).apply()
    }

    /** Quando cada app mandou um aviso (para saber se um app foi aberto por causa de um aviso). */
    fun notifLog(): List<Pair<String, Long>> {
        val out = ArrayList<Pair<String, Long>>()
        try {
            val arr = JSONArray(sp.getString("notifLog", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(Pair(o.getString("p"), o.getLong("t")))
            }
        } catch (e: Exception) { }
        return out
    }

    fun addNotifLog(pkg: String, ms: Long) {
        val list = notifLog()
        if (list.any { it.first == pkg && ms - it.second < 20_000L }) return
        val arr = JSONArray()
        for (x in (list + Pair(pkg, ms)).takeLast(600)) arr.put(JSONObject().put("p", x.first).put("t", x.second))
        sp.edit().putString("notifLog", arr.toString()).apply()
    }

    /** Resumo de uso de um dia que já passou (o Android só guarda o detalhe por poucos dias). */
    fun usageDay(day: Long): String? = sp.getString("usage" + day, null)

    fun setUsageDay(day: Long, json: String) { sp.edit().putString("usage" + day, json).apply() }

    /** Família (bom-dia): contato e mensagem de cada pessoa, separados dos atalhos rápidos. */
    fun famPhone(key: String): String = sp.getString("famPhone_" + key, "") ?: ""
    fun famName(key: String): String = sp.getString("famName_" + key, "") ?: ""
    fun setFamContact(key: String, name: String, phone: String) {
        sp.edit().putString("famName_" + key, name).putString("famPhone_" + key, phone).apply()
    }
    fun famMsg(key: String): String = sp.getString("famMsg_" + key, "") ?: ""
    fun setFamMsg(key: String, text: String) { sp.edit().putString("famMsg_" + key, text).apply() }

    /** Atalhos rápidos da tela Hoje, na ordem em que foram escolhidos. */
    fun quicks(): List<Quick> {
        val out = ArrayList<Quick>()
        try {
            val arr = JSONArray(sp.getString("quicks", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(Quick(o.getString("k"), o.getString("p"), o.optString("i"), o.optString("l")))
            }
        } catch (e: Exception) { }
        return out
    }

    private fun saveQuicks(list: List<Quick>) {
        val arr = JSONArray()
        for (q in list) arr.put(JSONObject().put("k", q.kind).put("p", q.pkg).put("i", q.id).put("l", q.label))
        sp.edit().putString("quicks", arr.toString()).apply()
    }

    fun addQuick(q: Quick) {
        val list = quicks()
        if (list.any { it.kind == q.kind && it.pkg == q.pkg && it.id == q.id }) return
        saveQuicks(list + q)
    }

    fun removeQuick(q: Quick) {
        saveQuicks(quicks().filter { !(it.kind == q.kind && it.pkg == q.pkg && it.id == q.id) })
    }

    // ---------- família, relógio, água e estudo (6.23 a 6.25) ----------
    /** O Relógio entra uma vez nos favoritos. */
    var clockFav: Boolean
        get() = sp.getBoolean("clockFav", false)
        set(v) { sp.edit().putBoolean("clockFav", v).apply() }

    /** Dia do último aviso do bom-dia e das pausas, e quais pausas do dia já avisaram (uma por bit). */
    var famMorningDay: Long
        get() = sp.getLong("famMorningDay", -1L)
        set(v) { sp.edit().putLong("famMorningDay", v).apply() }
    var famWinDay: Long
        get() = sp.getLong("famWinDay", -1L)
        set(v) { sp.edit().putLong("famWinDay", v).apply() }
    var famWinMask: Int
        get() = sp.getInt("famWinMask", 0)
        set(v) { sp.edit().putInt("famWinMask", v).apply() }

    /** Sequência em andamento (chaves separadas por vírgula), posição, última abertura e se leva o texto pronto. */
    var famQueue: String
        get() = sp.getString("famQueue", "") ?: ""
        set(v) { sp.edit().putString("famQueue", v).apply() }
    var famIdx: Int
        get() = sp.getInt("famIdx", 0)
        set(v) { sp.edit().putInt("famIdx", v).apply() }
    var famAt: Long
        get() = sp.getLong("famAt", 0L)
        set(v) { sp.edit().putLong("famAt", v).apply() }
    var famText: Boolean
        get() = sp.getBoolean("famText", true)
        set(v) { sp.edit().putBoolean("famText", v).apply() }

    /** Água de hoje em ml (zera sozinha a cada dia) e quando foi o último aviso. */
    fun waterToday(day: Long): Int = if (sp.getLong("waterDay", -1L) == day) sp.getInt("waterMl", 0) else 0
    fun addWater(day: Long, ml: Int) {
        val now = waterToday(day)
        sp.edit().putLong("waterDay", day).putInt("waterMl", (now + ml).coerceAtLeast(0)).apply()
    }
    var waterAskAt: Long
        get() = sp.getLong("waterAskAt", 0L)
        set(v) { sp.edit().putLong("waterAskAt", v).apply() }

    /** Última pausa de água de hora em hora avisada (dia*24 + hora). */
    var waterHourKey: Long
        get() = sp.getLong("waterHourKey", -1L)
        set(v) { sp.edit().putLong("waterHourKey", v).apply() }

    /** Desbloqueios que você marcou como "era hábito" (zera a cada dia). */
    fun habitsToday(day: Long): Int = if (sp.getLong("habitDay", -1L) == day) sp.getInt("habitN", 0) else 0
    fun addHabit(day: Long) {
        sp.edit().putLong("habitDay", day).putInt("habitN", habitsToday(day) + 1).apply()
    }

    /** Link da conversa de estudo (botão Estudar). */
    var studyLink: String
        get() = sp.getString("studyLink", "") ?: ""
        set(v) { sp.edit().putString("studyLink", v).apply() }

    /** Ordem dos grupos e dos apps na roda: 0 = alfabética, 1 = mais usados e mais recentes. */
    var groupOrder: Int
        get() = sp.getInt("groupOrder", 0)
        set(v) { sp.edit().putInt("groupOrder", v).apply() }

    /** Dicas de gesto: aparecem nas primeiras vezes e depois somem. */
    fun hintCount(key: String): Int = sp.getInt("hint_" + key, 0)

    fun bumpHint(key: String) { sp.edit().putInt("hint_" + key, hintCount(key) + 1).apply() }

    /** Dia em que o aviso "qual é a principal de hoje?" já apareceu. */
    var mainAskDay: Long
        get() = sp.getLong("mainAskDay", -1L)
        set(v) { sp.edit().putLong("mainAskDay", v).apply() }

    // ---------- central de avisos ----------
    /** Central ligada (só funciona com o acesso às notificações permitido no Android). */
    var notifCenter: Boolean
        get() = sp.getBoolean("notifCenter", true)
        set(v) { sp.edit().putBoolean("notifCenter", v).apply() }

    /** Escolha por grupo: true = guarda, false = deixa passar, null = padrão do grupo. */
    fun notifHold(key: String): Boolean? {
        return try {
            val o = JSONObject(sp.getString("notifHold", "{}") ?: "{}")
            if (o.has(key)) o.getBoolean(key) else null
        } catch (e: Exception) { null }
    }

    fun setNotifHold(key: String, hold: Boolean) {
        val o = try { JSONObject(sp.getString("notifHold", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
        o.put(key, hold)
        sp.edit().putString("notifHold", o.toString()).apply()
    }

    /** Apps cujos avisos sempre aparecem na hora, mesmo com o grupo guardando. */
    fun passApps(): Set<String> = sp.getStringSet("passApps", emptySet()) ?: emptySet()

    fun setAppPass(pkg: String, pass: Boolean) {
        val s = HashSet(passApps())
        if (pass) s.add(pkg) else s.remove(pkg)
        sp.edit().putStringSet("passApps", s).apply()
    }

    /** Avisos guardados, do mais antigo para o mais novo. */
    fun held(): List<Held> {
        val out = ArrayList<Held>()
        try {
            val arr = JSONArray(sp.getString("held", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(Held(o.getString("p"), o.optString("t"), o.optString("x"), o.getLong("m")))
            }
        } catch (e: Exception) { }
        return out
    }

    private fun saveHeld(list: List<Held>) {
        val arr = JSONArray()
        for (h in list) arr.put(JSONObject().put("p", h.pkg).put("t", h.title).put("x", h.text).put("m", h.ms))
        sp.edit().putString("held", arr.toString()).apply()
    }

    fun addHeld(h: Held) {
        val list = held()
        val last = list.lastOrNull { it.pkg == h.pkg }
        if (last != null && last.title == h.title && last.text == h.text) return
        saveHeld((list + h).takeLast(80))
    }

    /** Apaga os avisos de um app (ou todos, com null). */
    fun clearHeld(pkg: String?) {
        saveHeld(if (pkg == null) emptyList() else held().filter { it.pkg != pkg })
    }
}
