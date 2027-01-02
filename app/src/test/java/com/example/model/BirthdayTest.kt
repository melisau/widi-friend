package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class BirthdayTest {
    private val istanbul = TimeZone.getTimeZone("Europe/Istanbul")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12, zone: TimeZone = istanbul): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month - 1, day, hour, 0)
        }.timeInMillis

    @Test
    fun `is stored as month and day`() {
        assertEquals("03-07", Birthday(3, 7).encode())
        assertEquals(Birthday(3, 7), Birthday.parse("03-07"))
        listOf(null, "", "03", "13-01", "00-05", "04-31", "a-b", "1999-03-07").forEach { assertNull(it, Birthday.parse(it)) }
    }

    @Test
    fun `lasts from midnight to midnight where the phone is`() {
        val birthday = Birthday(3, 14)
        assertTrue(birthday.isOn(at(2027, 3, 14, 0), istanbul))
        assertTrue(birthday.isOn(at(2027, 3, 14, 23), istanbul))
        assertFalse(birthday.isOn(at(2027, 3, 13, 23), istanbul))
        assertFalse(birthday.isOn(at(2027, 4, 14), istanbul))
        // Half past the night there is still the day before in New York
        assertFalse(birthday.isOn(at(2027, 3, 14, 1), TimeZone.getTimeZone("America/New_York")))
    }

    @Test
    fun `the 29th of February comes every year`() {
        val birthday = Birthday(2, 29)
        assertTrue(birthday.isOn(at(2028, 2, 29), istanbul))
        assertFalse(birthday.isOn(at(2028, 2, 28), istanbul))
        assertTrue(birthday.isOn(at(2027, 2, 28), istanbul))
        assertFalse(birthday.isOn(at(2027, 3, 1), istanbul))
    }
}
