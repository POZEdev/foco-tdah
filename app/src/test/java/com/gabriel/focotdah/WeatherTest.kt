package com.gabriel.focotdah

import com.gabriel.focotdah.domain.Forecast
import com.gabriel.focotdah.domain.Weather
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherTest {
    private val rain = List(24) { h -> if (h == 18) 70 else 10 }

    @Test fun firstRainFromNow() {
        assertEquals("chuva às 18h (70%)", Weather.rainLine(rain, 13))
        assertEquals("chuva agora (70%)", Weather.rainLine(rain, 18))
        assertEquals("sem chuva hoje", Weather.rainLine(rain, 19))
    }

    @Test fun summaryAndCity() {
        assertEquals("sem chuva hoje · máx 28° mín 19°", Weather.summary(Forecast(24, 1, 28, 19, List(24) { 0 }), 10))
        assertEquals("Resende", Weather.city(null).name)
        assertEquals("São Paulo", Weather.city("São Paulo").name)
    }
}
