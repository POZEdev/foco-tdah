package com.gabriel.aprumo.device

import android.os.Handler
import android.os.Looper
import com.gabriel.aprumo.data.Store
import com.gabriel.aprumo.domain.Place
import com.gabriel.aprumo.domain.Wx
import com.gabriel.aprumo.domain.WxDay
import com.gabriel.aprumo.domain.WxHour
import com.gabriel.aprumo.domain.WxText
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

/**
 * Previsão do Open-Meteo (gratuito, sem conta). Busca no máximo uma vez por hora por local e guarda no aparelho;
 * sem internet mostra a última guardada. Só baixa dados: nada seu é enviado além das coordenadas do local escolhido.
 */
object WxFetch {
    private const val MAX_AGE = 60 * 60_000L

    fun cached(store: Store, place: Place): Wx? = parse(store.wxJson(place.name))

    /** Atualiza se a guardada tiver mais de 1 hora (ou se force). Chama [done] na tela principal quando chegar. */
    fun refresh(store: Store, place: Place, force: Boolean, done: (Wx) -> Unit) {
        if (!force && System.currentTimeMillis() - store.wxAt(place.name) < MAX_AGE && store.wxJson(place.name) != null) return
        Thread {
            try {
                val url = URL("https://api.open-meteo.com/v1/forecast?latitude=" + place.lat + "&longitude=" + place.lon +
                    "&current=temperature_2m,apparent_temperature,weather_code" +
                    "&hourly=temperature_2m,precipitation_probability,weather_code" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                    "&timezone=auto&forecast_days=7")
                val body = get(url)
                val w = parse(body) ?: return@Thread
                store.saveWx(place.name, body, System.currentTimeMillis())
                Handler(Looper.getMainLooper()).post { done(w) }
            } catch (e: Exception) { }
        }.start()
    }

    /** Procura uma cidade pelo nome e devolve o local (ou null) na tela principal. */
    fun search(name: String, done: (Place?) -> Unit) {
        Thread {
            var found: Place? = null
            try {
                val url = URL("https://geocoding-api.open-meteo.com/v1/search?count=1&language=pt&name=" + URLEncoder.encode(name, "UTF-8"))
                val o = JSONObject(get(url))
                val r = o.optJSONArray("results")
                if (r != null && r.length() > 0) {
                    val x = r.getJSONObject(0)
                    found = Place(x.getString("name"), x.getDouble("latitude"), x.getDouble("longitude"))
                }
            } catch (e: Exception) { }
            val res = found
            Handler(Looper.getMainLooper()).post { done(res) }
        }.start()
    }

    private fun get(url: URL): String {
        val c = url.openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        val body = c.inputStream.bufferedReader().use { it.readText() }
        c.disconnect()
        return body
    }

    fun parse(body: String?): Wx? {
        if (body == null) return null
        return try {
            val o = JSONObject(body)
            val cur = o.getJSONObject("current")
            val curTime = cur.getString("time")
            val h = o.getJSONObject("hourly")
            val times = h.getJSONArray("time")
            val temps = h.getJSONArray("temperature_2m")
            val rains = h.getJSONArray("precipitation_probability")
            val codes = h.getJSONArray("weather_code")
            val prefix = curTime.substring(0, 13)
            var start = 0
            for (i in 0 until times.length()) if (times.getString(i).startsWith(prefix)) { start = i; break }
            val hours = ArrayList<WxHour>()
            var i = start
            while (i < times.length() && hours.size < 24) {
                val t = times.getString(i)
                hours.add(WxHour(t.substring(11, 13).toInt(), Math.round(temps.getDouble(i)).toInt(), codes.getInt(i),
                    if (rains.isNull(i)) 0 else rains.getInt(i)))
                i++
            }
            val d = o.getJSONObject("daily")
            val dt = d.getJSONArray("time")
            val dc = d.getJSONArray("weather_code")
            val dmax = d.getJSONArray("temperature_2m_max")
            val dmin = d.getJSONArray("temperature_2m_min")
            val dr = d.getJSONArray("precipitation_probability_max")
            val days = ArrayList<WxDay>()
            for (k in 0 until dt.length()) {
                days.add(WxDay(WxText.dayLabel(dt.getString(k), k == 0), dc.getInt(k), Math.round(dmin.getDouble(k)).toInt(),
                    Math.round(dmax.getDouble(k)).toInt(), if (dr.isNull(k)) 0 else dr.getInt(k)))
            }
            Wx(Math.round(cur.getDouble("temperature_2m")).toInt(), Math.round(cur.getDouble("apparent_temperature")).toInt(),
                cur.getInt("weather_code"), hours, days)
        } catch (e: Exception) { null }
    }
}
