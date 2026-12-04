package com.gabriel.aprumo.data

import android.content.Context
import android.content.SharedPreferences
import com.gabriel.aprumo.domain.Cat
import com.gabriel.aprumo.domain.Clock
import com.gabriel.aprumo.domain.Contact
import com.gabriel.aprumo.domain.DayItem
import com.gabriel.aprumo.domain.Group
import com.gabriel.aprumo.domain.Held
import com.gabriel.aprumo.domain.Idea
import com.gabriel.aprumo.domain.Place
import com.gabriel.aprumo.domain.Profile
import com.gabriel.aprumo.domain.Routine
import com.gabriel.aprumo.domain.Rules
import com.gabriel.aprumo.domain.Schedule
import com.gabriel.aprumo.domain.Task
import org.json.JSONArray
import org.json.JSONObject

/** Tudo fica no aparelho, em SharedPreferences. Nada sai daqui (a previsão do tempo só busca dados, não envia). */
class Store(ctx: Context) {
    private val p: SharedPreferences = ctx.getSharedPreferences("aprumo", Context.MODE_PRIVATE)

    // ---- tipo de cada app: regra própria do app, senão a do grupo, senão o palpite ----
    private var catsCache: JSONObject? = null
    private var groupsCache: List<Group>? = null
    private var hideCache: Set<String>? = null

    private fun catsObj(): JSONObject {
        var c = catsCache
        if (c == null) { c = JSONObject(p.getString("cats", "{}") ?: "{}"); catsCache = c }
        return c
    }

    private fun catOverride(pkg: String): Cat? {
        val o = catsObj()
        val v = o.optString(pkg, "")
        if (v.isEmpty()) return null
        return try { Cat.valueOf(v) } catch (e: Exception) { null }
    }

    fun hasOwnCat(pkg: String): Boolean = catOverride(pkg) != null

    fun cat(pkg: String): Cat {
        val own = catOverride(pkg)
        if (own != null) return own
        val g = groupOf(pkg)
        if (g != null && g.cat.isNotEmpty()) {
            try { return Cat.valueOf(g.cat) } catch (e: Exception) { }
        }
        return Rules.guess(pkg)
    }

    fun setCat(pkg: String, c: Cat?) {
        val o = JSONObject(p.getString("cats", "{}") ?: "{}")
        if (c == null) o.remove(pkg) else o.put(pkg, c.name)
        p.edit().putString("cats", o.toString()).apply()
        catsCache = null
    }

    // ---- esconder no trabalho e limite de tempo por app ----
    fun hiddenAtWork(pkg: String): Boolean {
        val g = groupOf(pkg)
        if (g != null && g.hideWork) return true
        var h = hideCache
        if (h == null) {
            val a = JSONArray(p.getString("hideWork", "[]") ?: "[]")
            val set = HashSet<String>()
            for (i in 0 until a.length()) set.add(a.getString(i))
            h = set
            hideCache = set
        }
        return h.contains(pkg)
    }

    fun setHiddenAtWork(pkg: String, on: Boolean) {
        val a = JSONArray(p.getString("hideWork", "[]") ?: "[]")
        val out = JSONArray()
        for (i in 0 until a.length()) if (a.getString(i) != pkg) out.put(a.getString(i))
        if (on) out.put(pkg)
        p.edit().putString("hideWork", out.toString()).apply()
        hideCache = null
    }

    /** Limite de tempo do app em minutos; 0 = padrão do tipo. */
    fun limit(pkg: String): Int = JSONObject(p.getString("limits", "{}") ?: "{}").optInt(pkg, 0)

    fun setLimit(pkg: String, min: Int) {
        val o = JSONObject(p.getString("limits", "{}") ?: "{}")
        if (min <= 0) o.remove(pkg) else o.put(pkg, min)
        p.edit().putString("limits", o.toString()).apply()
    }

    // ---- grupos de apps ----
    fun groups(): List<Group> {
        val cached = groupsCache
        if (cached != null) return cached
        val a = JSONArray(p.getString("groups", "[]") ?: "[]")
        val out = ArrayList<Group>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val m = o.getJSONArray("members")
            val members = ArrayList<String>()
            for (j in 0 until m.length()) members.add(m.getString(j))
            out.add(Group(o.getLong("id"), o.getString("name"), o.optString("cat", ""), o.optBoolean("hideWork", false), members))
        }
        groupsCache = out
        return out
    }

    fun saveGroups(list: List<Group>) {
        val a = JSONArray()
        for (g in list) {
            if (g.members.isEmpty()) continue
            val o = JSONObject()
            o.put("id", g.id); o.put("name", g.name); o.put("cat", g.cat); o.put("hideWork", g.hideWork)
            val m = JSONArray()
            for (x in g.members) m.put(x)
            o.put("members", m)
            a.put(o)
        }
        p.edit().putString("groups", a.toString()).apply()
        groupsCache = null
    }

    fun groupOf(pkg: String): Group? = groups().firstOrNull { it.members.contains(pkg) }

    // ---- perfil, bloco travado e modo bebê ----
    var manualProfile: String
        get() = p.getString("profile", "") ?: ""
        set(v) { p.edit().putString("profile", v).apply() }

    fun profile(now: Long): Profile {
        val m = manualProfile
        if (m.isNotEmpty()) {
            try { return Profile.valueOf(m) } catch (e: Exception) { }
        }
        return Schedule.autoProfile(now)
    }

    var blockUntil: Long
        get() = p.getLong("blockUntil", 0L)
        set(v) { p.edit().putLong("blockUntil", v).apply() }

    /** Modo bebê: pausa o bloco travado sem contar como falha. */
    var babyUntil: Long
        get() = p.getLong("babyUntil", 0L)
        set(v) { p.edit().putLong("babyUntil", v).apply() }

    fun baby(now: Long): Boolean = now < babyUntil

    /** Bloco travado: o horário de trabalho ou um bloco que você iniciou na tela Agora. */
    fun inBlock(now: Long): Boolean {
        if (baby(now)) return false
        return profile(now) == Profile.WORK || now < blockUntil
    }

    // ---- trocas recentes e passe rápido ----
    var lastToolPass: Long
        get() = p.getLong("lastToolPass", 0L)
        set(v) { p.edit().putLong("lastToolPass", v).apply() }

    fun addOpen(now: Long) {
        val a = JSONArray(p.getString("opens", "[]") ?: "[]")
        val out = JSONArray()
        for (i in 0 until a.length()) {
            val t = a.getLong(i)
            if (now - t < Rules.SWITCH_WINDOW_MS) out.put(t)
        }
        out.put(now)
        p.edit().putString("opens", out.toString()).apply()
    }

    fun recentOpens(now: Long): Int {
        val a = JSONArray(p.getString("opens", "[]") ?: "[]")
        var n = 0
        for (i in 0 until a.length()) if (now - a.getLong(i) < Rules.SWITCH_WINDOW_MS) n++
        return n
    }

    // ---- extensões de tempo (+5 min): no máximo 2 por hora ----
    fun addExtension(now: Long) {
        val a = JSONArray(p.getString("ext", "[]") ?: "[]")
        val out = JSONArray()
        for (i in 0 until a.length()) if (now - a.getLong(i) < Rules.HOUR_MS) out.put(a.getLong(i))
        out.put(now)
        p.edit().putString("ext", out.toString()).apply()
    }

    fun extensionsLastHour(now: Long): Int {
        val a = JSONArray(p.getString("ext", "[]") ?: "[]")
        var n = 0
        for (i in 0 until a.length()) if (now - a.getLong(i) < Rules.HOUR_MS) n++
        return n
    }

    // ---- registro sem culpa: aberturas por app no dia ----
    fun logOpen(label: String, now: Long, distraction: Boolean) {
        val day = Clock.dayKey(now)
        val o = JSONObject(p.getString("log", "{}") ?: "{}")
        val d = o.optJSONObject(day) ?: JSONObject()
        d.put(label, d.optInt(label, 0) + 1)
        val keep = JSONObject()
        keep.put(day, d)
        p.edit().putString("log", keep.toString()).apply()
        if (distraction) {
            val o2 = JSONObject(p.getString("dlog", "{}") ?: "{}")
            val d2 = o2.optJSONObject(day) ?: JSONObject()
            d2.put(label, d2.optInt(label, 0) + 1)
            val keep2 = JSONObject()
            keep2.put(day, d2)
            p.edit().putString("dlog", keep2.toString()).apply()
        }
    }

    fun opensToday(now: Long): Int {
        val o = JSONObject(p.getString("log", "{}") ?: "{}")
        val d = o.optJSONObject(Clock.dayKey(now)) ?: return 0
        var n = 0
        val it = d.keys()
        while (it.hasNext()) n += d.optInt(it.next(), 0)
        return n
    }

    /** Quantas vezes abriu esse app de distração hoje. */
    fun distOpensToday(label: String, now: Long): Int {
        val o = JSONObject(p.getString("dlog", "{}") ?: "{}")
        val d = o.optJSONObject(Clock.dayKey(now)) ?: return 0
        return d.optInt(label, 0)
    }

    /** A distração mais aberta hoje (nome e vezes), ou null. */
    fun topDistractionToday(now: Long): Pair<String, Int>? {
        val o = JSONObject(p.getString("dlog", "{}") ?: "{}")
        val d = o.optJSONObject(Clock.dayKey(now)) ?: return null
        var best: String? = null
        var n = 0
        val it = d.keys()
        while (it.hasNext()) {
            val k = it.next()
            val v = d.optInt(k, 0)
            if (v > n) { n = v; best = k }
        }
        return if (best == null) null else Pair(best, n)
    }

    // ---- tarefas ----
    fun tasks(): List<Task> {
        val a = JSONArray(p.getString("tasks", "[]") ?: "[]")
        val out = ArrayList<Task>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            out.add(Task(o.getLong("id"), o.getString("title"), o.getInt("start"), o.getInt("dur"),
                o.optString("first", ""), o.optBoolean("started", false), o.optBoolean("done", false)))
        }
        return out.sortedBy { it.start }
    }

    private fun saveTasks(list: List<Task>) {
        val a = JSONArray()
        for (t in list) {
            val o = JSONObject()
            o.put("id", t.id); o.put("title", t.title); o.put("start", t.start); o.put("dur", t.dur)
            o.put("first", t.first); o.put("started", t.started); o.put("done", t.done)
            a.put(o)
        }
        p.edit().putString("tasks", a.toString()).apply()
    }

    fun addTask(t: Task) { saveTasks(tasks() + t) }

    fun updateTask(id: Long, f: (Task) -> Task) { saveTasks(tasks().map { if (it.id == id) f(it) else it }) }

    fun removeTask(id: Long) { saveTasks(tasks().filter { it.id != id }) }

    /** A tarefa de agora: a primeira não feita. */
    fun current(): Task? = tasks().firstOrNull { !it.done }

    // ---- rotinas (hábitos) ----
    private fun seedRoutines(): List<Routine> {
        val all = 127
        val hourly = ArrayList<Int>()
        var m = 9 * 60
        while (m <= 21 * 60) { hourly.add(m); m += 60 }
        return listOf(
            Routine(1L, "Bom dia à família", "bomdia", listOf(8 * 60), all),
            Routine(2L, "Copo de água", "agua", hourly, all),
            Routine(3L, "Lote de avisos", "avisos", listOf(13 * 60, 17 * 60, 21 * 60), all),
            Routine(4L, "Ligar para os pais", "ligar", listOf(19 * 60 + 30), (1 shl 1) or (1 shl 4)),
            Routine(5L, "Visitar ou ligar para os avós", "ligar", listOf(10 * 60), 1 shl 6)
        )
    }

    fun routines(): List<Routine> {
        val raw = p.getString("routines", null) ?: return seedRoutines()
        val a = JSONArray(raw)
        val out = ArrayList<Routine>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val t = o.getJSONArray("times")
            val times = ArrayList<Int>()
            for (j in 0 until t.length()) times.add(t.getInt(j))
            out.add(Routine(o.getLong("id"), o.getString("title"), o.optString("kind", "normal"), times, o.optInt("days", 127)))
        }
        return out
    }

    fun saveRoutines(list: List<Routine>) {
        val a = JSONArray()
        for (r in list) {
            val o = JSONObject()
            o.put("id", r.id); o.put("title", r.title); o.put("kind", r.kind); o.put("days", r.days)
            val t = JSONArray()
            for (x in r.times) t.put(x)
            o.put("times", t)
            a.put(o)
        }
        p.edit().putString("routines", a.toString()).apply()
    }

    fun upsertRoutine(r: Routine) {
        val list = routines()
        saveRoutines(if (list.any { it.id == r.id }) list.map { if (it.id == r.id) r else it } else list + r)
    }

    fun removeRoutine(id: Long) { saveRoutines(routines().filter { it.id != id }) }

    private fun doneObj(): JSONObject = JSONObject(p.getString("rdone", "{}") ?: "{}")

    private fun dayKeyBack(now: Long, back: Int): String = Clock.dayKey(now - back * 24L * 3600_000L)

    fun isDone(rid: Long, min: Int, now: Long): Boolean {
        val a = doneObj().optJSONArray(Clock.dayKey(now)) ?: return false
        val key = rid.toString() + "@" + min
        for (i in 0 until a.length()) if (a.getString(i) == key) return true
        return false
    }

    fun setDone(rid: Long, min: Int, now: Long, done: Boolean) {
        val o = doneObj()
        val day = Clock.dayKey(now)
        val old = o.optJSONArray(day) ?: JSONArray()
        val key = rid.toString() + "@" + min
        val out = JSONArray()
        for (i in 0 until old.length()) if (old.getString(i) != key) out.put(old.getString(i))
        if (done) out.put(key)
        o.put(day, out)
        // guarda só os últimos 8 dias
        val keep = JSONObject()
        for (b in 0..7) {
            val k = dayKeyBack(now, b)
            val v = o.optJSONArray(k)
            if (v != null) keep.put(k, v)
        }
        p.edit().putString("rdone", keep.toString()).apply()
    }

    /** Últimos 7 dias (mais antigo primeiro): true se a rotina foi feita ao menos uma vez no dia. */
    fun week(rid: Long, now: Long): List<Boolean> {
        val o = doneObj()
        val out = ArrayList<Boolean>()
        for (b in 6 downTo 0) {
            val a = o.optJSONArray(dayKeyBack(now, b))
            var hit = false
            if (a != null) {
                val prefix = rid.toString() + "@"
                for (i in 0 until a.length()) if (a.getString(i).startsWith(prefix)) hit = true
            }
            out.add(hit)
        }
        return out
    }

    /** O horário de hoje que vale mostrar: o primeiro ainda não feito (a partir de 30 min atrás) ou o último. */
    fun shownTime(r: Routine, now: Long): Int {
        val nowMin = Clock.minuteOfDay(now)
        val cand = r.times.sorted().filter { it >= nowMin - 30 }
        if (cand.isEmpty()) return r.times.maxOrNull() ?: 0
        return cand.firstOrNull { !isDone(r.id, it, now) } ?: cand.last()
    }

    /** Linhas das rotinas de hoje para a linha do Dia. */
    fun routineItemsToday(now: Long): List<DayItem> {
        val dow = Clock.dayOfWeek(now)
        val out = ArrayList<DayItem>()
        for (r in routines()) {
            if (!r.onDay(dow) || r.times.isEmpty()) continue
            val t = shownTime(r, now)
            val sub = when (r.kind) {
                "agua" -> com.gabriel.focotdah.domain.Water.fmt(waterMl(now)) + " de 2 L"
                "avisos" -> "olhar tudo, 5 min"
                "bomdia" -> "mensagem pronta no WhatsApp"
                "ligar" -> "mensagem ou ligação"
                else -> ""
            }
            out.add(DayItem(t, r.title, sub, r.kind, r.id, isDone(r.id, t, now)))
        }
        return out.sortedBy { it.time }
    }

    /** Próximo lote de avisos de hoje (minuto do dia), ou null se já passaram todos. */
    fun nextNoticeLot(now: Long): Int? {
        val nowMin = Clock.minuteOfDay(now)
        val r = routines().firstOrNull { it.kind == "avisos" } ?: return null
        return r.times.sorted().firstOrNull { it >= nowMin }
    }

    // ---- água ----
    fun waterMl(now: Long): Int = JSONObject(p.getString("water", "{}") ?: "{}").optInt(Clock.dayKey(now), 0)

    fun addWater(now: Long) {
        val o = JSONObject()
        o.put(Clock.dayKey(now), waterMl(now) + com.gabriel.focotdah.domain.Water.GLASS)
        p.edit().putString("water", o.toString()).apply()
        val r = routines().firstOrNull { it.kind == "agua" } ?: return
        val t = shownTime(r, now)
        setDone(r.id, t, now, true)
    }

    // ---- avisos guardados ----
    fun held(): List<Held> {
        val a = JSONArray(p.getString("held", "[]") ?: "[]")
        val out = ArrayList<Held>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            out.add(Held(o.getLong("id"), o.getString("pkg"), o.optString("label", ""), o.optString("title", ""),
                o.optString("text", ""), o.getLong("ms")))
        }
        return out
    }

    fun addHeld(h: Held) {
        val list = (held() + h).takeLast(200)
        val a = JSONArray()
        for (x in list) {
            val o = JSONObject()
            o.put("id", x.id); o.put("pkg", x.pkg); o.put("label", x.label); o.put("title", x.title)
            o.put("text", x.text); o.put("ms", x.ms)
            a.put(o)
        }
        p.edit().putString("held", a.toString()).apply()
    }

    fun clearHeld() { p.edit().putString("held", "[]").apply() }

    // ---- pessoas que passam na hora ----
    fun people(): List<String> {
        val s = p.getString("people", "Ana,Avó,Avô,Vó,Vô,Mãe,Pai") ?: ""
        return s.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun setPeople(l: List<String>) { p.edit().putString("people", l.joinToString(",")).apply() }

    // ---- ideias (ficam no Falar) ----
    fun ideas(): List<Idea> {
        val raw = p.getString("ideas2", null)
        if (raw == null) {
            // migra as ideias da 7.0 (só texto)
            val a = JSONArray(p.getString("ideas", "[]") ?: "[]")
            val out = ArrayList<Idea>()
            for (i in 0 until a.length()) out.add(Idea(1000L + i, a.getString(i), 0L, false))
            return out
        }
        val a = JSONArray(raw)
        val out = ArrayList<Idea>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            out.add(Idea(o.getLong("id"), o.getString("text"), o.optLong("ms", 0L), o.optBoolean("sent", false)))
        }
        return out
    }

    private fun saveIdeas(list: List<Idea>) {
        val a = JSONArray()
        for (x in list) {
            val o = JSONObject()
            o.put("id", x.id); o.put("text", x.text); o.put("ms", x.ms); o.put("sent", x.sent)
            a.put(o)
        }
        p.edit().putString("ideas2", a.toString()).apply()
    }

    fun addIdea(text: String): Idea {
        val i = Idea(System.currentTimeMillis(), text, System.currentTimeMillis(), false)
        saveIdeas(ideas() + i)
        return i
    }

    fun markIdeaSent(id: Long) { saveIdeas(ideas().map { if (it.id == id) it.copy(sent = true) else it }) }

    fun removeIdea(id: Long) { saveIdeas(ideas().filter { it.id != id }) }

    // ---- família ----
    private fun seedContacts(): List<Contact> = listOf(
        Contact("mae", "Mãe", "", true, ""),
        Contact("pai", "Pai", "", true, ""),
        Contact("avof", "Vó", "", true, ""),
        Contact("avom", "Vô", "", true, ""),
        Contact("ana", "Ana", "", false, "")
    )

    fun contacts(): List<Contact> {
        val raw = p.getString("contacts", null) ?: return seedContacts()
        val a = JSONArray(raw)
        val out = ArrayList<Contact>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            out.add(Contact(o.getString("key"), o.getString("name"), o.optString("phone", ""), o.optBoolean("on", true), o.optString("msg", "")))
        }
        return out
    }

    fun saveContacts(list: List<Contact>) {
        val a = JSONArray()
        for (c in list) {
            val o = JSONObject()
            o.put("key", c.key); o.put("name", c.name); o.put("phone", c.phone); o.put("on", c.on); o.put("msg", c.msg)
            a.put(o)
        }
        p.edit().putString("contacts", a.toString()).apply()
    }

    fun updateContact(key: String, f: (Contact) -> Contact) { saveContacts(contacts().map { if (it.key == key) f(it) else it }) }

    // ---- previsão do tempo ----
    fun places(): List<Place> {
        val raw = p.getString("places", null)
        if (raw == null) return listOf(Place("São Paulo", -23.5505, -46.6333), Place("Resende", -22.4689, -44.4469))
        val a = JSONArray(raw)
        val out = ArrayList<Place>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            out.add(Place(o.getString("name"), o.getDouble("lat"), o.getDouble("lon")))
        }
        return out
    }

    fun savePlaces(list: List<Place>) {
        val a = JSONArray()
        for (x in list) {
            val o = JSONObject()
            o.put("name", x.name); o.put("lat", x.lat); o.put("lon", x.lon)
            a.put(o)
        }
        p.edit().putString("places", a.toString()).apply()
    }

    /** Local mostrado no botão do Agora e na tela Tempo. */
    var mainPlace: String
        get() = p.getString("mainPlace", "") ?: ""
        set(v) { p.edit().putString("mainPlace", v).apply() }

    fun mainPlaceOrFirst(): Place? {
        val l = places()
        return l.firstOrNull { it.name == mainPlace } ?: l.firstOrNull()
    }

    var comparePlaces: String
        get() = p.getString("cmpPlaces", "") ?: ""
        set(v) { p.edit().putString("cmpPlaces", v).apply() }

    fun wxJson(name: String): String? = p.getString("wx_" + name, null)
    fun wxAt(name: String): Long = p.getLong("wxat_" + name, 0L)
    fun saveWx(name: String, json: String, at: Long) { p.edit().putString("wx_" + name, json).putLong("wxat_" + name, at).apply() }

    var notifCenter: Boolean
        get() = p.getBoolean("notifCenter", true)
        set(v) { p.edit().putBoolean("notifCenter", v).apply() }
}
