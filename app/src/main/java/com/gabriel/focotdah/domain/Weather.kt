package com.gabriel.focotdah.domain

/** Cidade da previsão do tempo. */
data class City(val name: String, val lat: Double, val lon: Double)

/** Previsão já lida: agora, máxima/mínima do dia e chance de chuva por hora (0..23). */
data class Forecast(val temp: Int, val code: Int, val max: Int, val min: Int, val rainByHour: List<Int>)

/** Regras da previsão do tempo, sem Android: só transforma números em texto curto. */
object Weather {
    val CITIES = listOf(
        City("Resende", -22.4689, -44.4469),
        City("São Paulo", -23.5505, -46.6333)
    )

    fun city(name: String?): City = CITIES.firstOrNull { it.name == name } ?: CITIES[0]

    /** Ícone simples pelo código WMO (Open-Meteo). */
    fun icon(code: Int): String = when (code) {
        0 -> "☀️"
        1, 2 -> "⛅"
        3 -> "☁️"
        45, 48 -> "🌫️"
        in 51..67, in 80..82 -> "🌧️"
        in 71..77, 85, 86 -> "❄️"
        in 95..99 -> "⛈️"
        else -> "🌤️"
    }

    /** Primeira hora de agora em diante com chance de chuva de pelo menos 50%. */
    fun rainLine(rainByHour: List<Int>, nowHour: Int): String {
        for (h in nowHour until rainByHour.size) {
            val p = rainByHour[h]
            if (p >= 50) return if (h == nowHour) "chuva agora ($p%)" else "chuva às " + h + "h ($p%)"
        }
        return "sem chuva hoje"
    }

    fun summary(f: Forecast, nowHour: Int): String =
        rainLine(f.rainByHour, nowHour) + " · máx " + f.max + "° mín " + f.min + "°"
}
