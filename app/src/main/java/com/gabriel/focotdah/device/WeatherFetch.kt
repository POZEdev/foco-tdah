package com.gabriel.focotdah.device

import android.os.Handler
import android.os.Looper
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.domain.Forecast
import com.gabriel.focotdah.domain.Weather
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/**
 * Busca a previsão no Open-Meteo (gratuito, sem conta) e guarda por 30 min.
 * Sem internet, mostra a última previsão guardada (ou nada).
 */
object WeatherFetch {
    private const val MAX_AGE = 30 * 60_000L

    /** Previsão guardada, se houver. */
    fun cached(store: Store): Forecast? = parse(store.weatherJson)

    /** Atualiza se a guardada tiver mais de 30 min (ou se force). Chama [done] na tela, só se mudou. */
    fun refresh(store: Store, force: Boolean = false, done: (Forecast) -> Unit) {
        if (!force && System.currentTimeMillis() - store.weatherAt < MAX_AGE && store.weatherJson != null) return
        val city = Weather.city(store.weatherCity)
        Thread {
            try {
                val url = URL("https://api.open-meteo.com/v1/forecast?latitude=" + city.lat + "&longitude=" + city.lon +
                    "&current=temperature_2m,weather_code&hourly=precipitation_probability" +
                    "&daily=temperature_2m_max,temperature_2m_min&timezone=America%2FSao_Paulo&forecast_days=1")
                val c = url.openConnection() as HttpURLConnection
                c.connectTimeout = 8000
                c.readTimeout = 8000
                val body = c.inputStream.bufferedReader().use { it.readText() }
                c.disconnect()
                val f = parse(body) ?: return@Thread
                store.weatherJson = body
                store.weatherAt = System.currentTimeMillis()
                Handler(Looper.getMainLooper()).post { done(f) }
            } catch (e: Exception) { }
        }.start()
    }

    private fun parse(body: String?): Forecast? {
        if (body == null) return null
        return try {
            val o = JSONObject(body)
            val cur = o.getJSONObject("current")
            val daily = o.getJSONObject("daily")
            val probs = o.getJSONObject("hourly").getJSONArray("precipitation_probability")
            val rain = ArrayList<Int>()
            for (i in 0 until minOf(24, probs.length())) rain.add(if (probs.isNull(i)) 0 else probs.getInt(i))
            Forecast(
                Math.round(cur.getDouble("temperature_2m")).toInt(),
                cur.getInt("weather_code"),
                Math.round(daily.getJSONArray("temperature_2m_max").getDouble(0)).toInt(),
                Math.round(daily.getJSONArray("temperature_2m_min").getDouble(0)).toInt(),
                rain
            )
        } catch (e: Exception) { null }
    }
}
