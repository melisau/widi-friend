package com.example.model

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class FeedDaysTest {
    private val istanbul = TimeZone.getTimeZone("Europe/Istanbul")

    private fun at(time: String): Long =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply { timeZone = istanbul }.parse(time)!!.time

    private fun visit(id: String, time: String?) =
        PetInteraction(id = id, createdAt = time?.let { Timestamp(at(it) / 1000, 0) })

    @Test
    fun `a day ends at midnight of the phone, not of the server`() {
        val days = FeedDay.of(
            listOf(visit("a", "2026-12-27 00:10"), visit("b", "2026-12-26 23:50"), visit("c", "2026-12-26 00:05")),
            now = at("2026-12-27 01:00"),
            zone = istanbul
        )
        assertEquals(listOf(listOf("a"), listOf("b", "c")), days.map { day -> day.visits.map { it.id } })
        assertEquals(1L, days[0].day - days[1].day)
    }

    @Test
    fun `a visit that the server has not dated yet is from today`() {
        val now = at("2026-12-27 01:00")
        assertEquals(dayNumber(now, istanbul), FeedDay.of(listOf(visit("a", null)), now, istanbul).single().day)
    }
}
