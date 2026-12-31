package com.example.ui.components

import com.example.model.WeatherEffect
import org.junit.Assert.assertEquals
import org.junit.Test

class WindowSkyTest {

    @Test
    fun `the window follows the hour`() {
        val none = WeatherEffect.NONE
        assertEquals(WindowSky.NIGHT, WindowSky.of(5, none))
        assertEquals(WindowSky.MORNING, WindowSky.of(6, none))
        assertEquals(WindowSky.DAY, WindowSky.of(9, none))
        assertEquals(WindowSky.EVENING, WindowSky.of(17, none))
        assertEquals(WindowSky.NIGHT, WindowSky.of(20, none))
    }

    @Test
    fun `weather goes first, but rain does not light up the night`() {
        assertEquals(WindowSky.GREY, WindowSky.of(12, WeatherEffect.RAIN))
        assertEquals(WindowSky.NIGHT, WindowSky.of(23, WeatherEffect.RAIN))
        assertEquals(WindowSky.NIGHT, WindowSky.of(12, WeatherEffect.MOON))
        assertEquals(WindowSky.DAY, WindowSky.of(23, WeatherEffect.SUN))
    }
}
