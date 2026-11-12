package com.gabriel.focotdah.data

import android.content.Context
import android.content.SharedPreferences
import com.gabriel.focotdah.domain.DoneEntry
import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Mode
import org.json.JSONArray
import org.json.JSONObject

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

    /** Pausa do bebê vale até este instante (ms). 0 = sem pausa. */
    var babyUntil: Long
        get() = sp.getLong("babyUntil", 0L)
        set(v) { sp.edit().putLong("babyUntil", v).apply() }

    fun log(): List<DoneEntry> {
        val out = ArrayList<DoneEntry>()
        try {
            val arr = JSONArray(sp.getString("log", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(DoneEntry(o.getString("id"), o.getLong("t"), o.optInt("m", 0)))
            }
        } catch (e: Exception) { /* registro corrompido: começa vazio */ }
        return out
    }

    fun addDone(e: DoneEntry) {
        val list = log().toMutableList()
        list.add(e)
        val arr = JSONArray()
        for (x in list.takeLast(2000)) {
            arr.put(JSONObject().put("id", x.id).put("t", x.epochMs).put("m", x.minutes))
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
            val o = JSONObject(sp.getString("groups", "{}"))
            if (o.has(pkg)) Group.valueOf(o.getString(pkg)) else null
        } catch (e: Exception) { null }
    }

    fun setGroup(pkg: String, g: Group) {
        val o = try { JSONObject(sp.getString("groups", "{}")) } catch (e: Exception) { JSONObject() }
        o.put(pkg, g.name)
        sp.edit().putString("groups", o.toString()).apply()
    }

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

    fun clearIdeas() { sp.edit().putString("ideas", "[]").apply() }
}
