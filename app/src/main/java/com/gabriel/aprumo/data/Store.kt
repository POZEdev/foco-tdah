package com.gabriel.aprumo.data

import android.content.Context
import android.content.SharedPreferences
import com.gabriel.aprumo.domain.Cat
import com.gabriel.aprumo.domain.Held
import com.gabriel.aprumo.domain.Profile
import com.gabriel.aprumo.domain.Rules
import com.gabriel.aprumo.domain.Schedule
import com.gabriel.aprumo.domain.Task
import org.json.JSONArray
import org.json.JSONObject

/** Tudo fica no aparelho, em SharedPreferences. Nada sai daqui. */
class Store(ctx: Context) {
    private val p: SharedPreferences = ctx.getSharedPreferences("aprumo", Context.MODE_PRIVATE)

    // ---- tipo de cada app ----
    fun cat(pkg: String): Cat {
        val o = JSONObject(p.getString("cats", "{}") ?: "{}")
        val v = o.optString(pkg, "")
        return try {
            if (v.isEmpty()) Rules.guess(pkg) else Cat.valueOf(v)
        } catch (e: Exception) {
            Rules.guess(pkg)
        }
    }

    fun setCat(pkg: String, c: Cat) {
        val o = JSONObject(p.getString("cats", "{}") ?: "{}")
        o.put(pkg, c.name)
        p.edit().putString("cats", o.toString()).apply()
    }

    // ---- perfil e bloco travado ----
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

    /** Bloco travado: o horário de trabalho ou um bloco que você iniciou na tela Agora. */
    fun inBlock(now: Long): Boolean = profile(now) == Profile.WORK || now < blockUntil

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

    /** Registro sem culpa: quantas vezes abriu cada app no dia (para o Fim de dia). */
    fun logOpen(label: String, now: Long) {
        val day = dayKey(now)
        val o = JSONObject(p.getString("log", "{}") ?: "{}")
        val d = o.optJSONObject(day) ?: JSONObject()
        d.put(label, d.optInt(label, 0) + 1)
        val keep = JSONObject()
        keep.put(day, d)
        p.edit().putString("log", keep.toString()).apply()
    }

    fun opensToday(now: Long): Int {
        val o = JSONObject(p.getString("log", "{}") ?: "{}")
        val d = o.optJSONObject(dayKey(now)) ?: return 0
        var n = 0
        val it = d.keys()
        while (it.hasNext()) n += d.optInt(it.next(), 0)
        return n
    }

    private fun dayKey(ms: Long): String {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = ms
        return c.get(java.util.Calendar.YEAR).toString() + "-" + c.get(java.util.Calendar.DAY_OF_YEAR)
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
        val s = p.getString("people", "Ana,Avó,Avô,Vó,Vô") ?: ""
        return s.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun setPeople(l: List<String>) { p.edit().putString("people", l.joinToString(",")).apply() }

    // ---- ideias ----
    fun ideas(): List<String> {
        val a = JSONArray(p.getString("ideas", "[]") ?: "[]")
        val out = ArrayList<String>()
        for (i in 0 until a.length()) out.add(a.getString(i))
        return out
    }

    fun addIdea(s: String) {
        val a = JSONArray(p.getString("ideas", "[]") ?: "[]")
        a.put(s)
        p.edit().putString("ideas", a.toString()).apply()
    }

    var notifCenter: Boolean
        get() = p.getBoolean("notifCenter", true)
        set(v) { p.edit().putBoolean("notifCenter", v).apply() }
}
