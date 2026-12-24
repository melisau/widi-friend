package com.example.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.WeatherEffect
import com.example.widget.PawsyWidgetState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class LocalWeatherTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val real = LocalWeather.download
    private val asked = mutableListOf<String>()
    private val hour = 60 * 60 * 1000L

    private fun answer(code: Int, day: Int = 1) {
        LocalWeather.download = { asked += it; """{"current_units":{"weather_code":"wmo code"},"current":{"time":"2026-12-24T08:15","interval":900,"weather_code":$code,"is_day":$day}}""" }
    }

    @After
    fun restore() {
        LocalWeather.download = real
    }

    @Test
    fun `codes become pictures`() {
        assertEquals(WeatherEffect.SUN, LocalWeather.effectFor(0, true))
        assertEquals(WeatherEffect.MOON, LocalWeather.effectFor(1, false))
        for (code in listOf(2, 3, 45, 48)) assertEquals(WeatherEffect.CLOUDS, LocalWeather.effectFor(code, true))
        for (code in listOf(51, 57, 61, 67, 80, 82, 95, 99)) assertEquals("$code", WeatherEffect.RAIN, LocalWeather.effectFor(code, true))
        for (code in listOf(71, 77, 85, 86)) assertEquals("$code", WeatherEffect.SNOW, LocalWeather.effectFor(code, false))
    }

    @Test
    fun `the place is rounded, also on a Turkish phone`() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals("latitude=41.0&longitude=-29.0", LocalWeather.place(41.0082, -28.9784))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun `it follows the weather, not more often than needed, and never shows an old one`() = runBlocking {
        answer(73)
        assertEquals(LocalWeather.Outcome.SHOWN, LocalWeather.turnOn(context, "latitude=41.0&longitude=29.0"))
        assertEquals(WeatherEffect.SNOW, PawsyWidgetState.read(context).weatherEffect)
        assertTrue(asked.single().startsWith("https://api.open-meteo.com/v1/forecast?latitude=41.0&longitude=29.0&"))

        answer(61)
        val now = System.currentTimeMillis()
        LocalWeather.refreshIfDue(context, now)
        assertEquals(1, asked.size)
        LocalWeather.refreshIfDue(context, now + hour)
        assertEquals(WeatherEffect.RAIN, PawsyWidgetState.read(context).weatherEffect)

        LocalWeather.download = { throw IOException("offline") }
        LocalWeather.refreshIfDue(context, now + hour)
        assertEquals(WeatherEffect.RAIN, LocalWeather.effect(context))
        assertEquals(WeatherEffect.NONE, LocalWeather.effect(context, now + 4 * hour))
    }

    @Test
    fun `an effect picked by hand ends it and forgets the place`() = runBlocking {
        answer(3)
        LocalWeather.turnOn(context, "latitude=41.0&longitude=29.0")
        PawsyWidgetState.setWeatherEffect(context, WeatherEffect.SUN)
        assertFalse(LocalWeather.isOn(context))
        assertTrue(LocalWeather.prefs(context).all.isEmpty())
        assertEquals(WeatherEffect.SUN, PawsyWidgetState.read(context).weatherEffect)
        LocalWeather.refreshIfDue(context, System.currentTimeMillis() + hour)
        assertEquals(1, asked.size)
    }

    @Test
    fun `without permission nothing is asked`() = runBlocking {
        answer(0)
        assertEquals(LocalWeather.Outcome.NO_PLACE, LocalWeather.turnOn(context))
        assertFalse(LocalWeather.isOn(context))
        assertTrue(asked.isEmpty())
    }
}
