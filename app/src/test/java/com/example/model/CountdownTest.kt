package com.example.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.DaysTogether
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class CountdownTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val today = CalendarDay(2027, 1, 2).number

    private fun left(days: FriendDays, on: Long = today) = days.countdowns(on).associate { it.kind to it.daysLeft }

    @Test
    fun `days are counted like the calendar on the wall`() {
        assertEquals(0, CalendarDay(1970, 1, 1).number)
        assertEquals(CalendarDay(1960, 2, 29), CalendarDay.of(CalendarDay(1960, 2, 29).number))
        assertEquals(CalendarDay(2027, 1, 14), CalendarDay.parse("2027-01-14"))
        assertEquals("2027-01-04", CalendarDay(2027, 1, 4).encode())
        for (wrong in listOf(null, "", "soon", "2027-06-31", "2027-13-01", "2027-01")) assertNull(wrong, CalendarDay.parse(wrong))
    }

    @Test
    fun `a reunion counts until the day itself, then it is over`() {
        val days = FriendDays("leo", "Leo", reunion = "2027-01-14")
        assertEquals(mapOf(DayKind.REUNION to 12L), left(days))
        assertEquals(mapOf(DayKind.REUNION to 0L), left(days, today + 12))
        assertEquals(emptyMap<DayKind, Long>(), left(days, today + 13))
    }

    @Test
    fun `anniversaries and birthdays come back every year`() {
        val days = FriendDays("leo", "Leo", anniversary = "2024-02-29", birthday = "01-01")
        assertEquals(mapOf(DayKind.ANNIVERSARY to 57L, DayKind.BIRTHDAY to 364L), left(days))
        val third = days.countdowns(CalendarDay(2027, 2, 28).number).first()
        assertEquals(0L to 3, third.daysLeft to third.years)
        // The day it begins is not an anniversary yet
        val first = FriendDays("leo", "Leo", anniversary = "2027-01-02").countdowns(today).single()
        assertEquals(365L to 1, first.daysLeft to first.years)
    }

    @Test
    fun `the widget shows today first, then the reunion, and yearly days only when they are near`() {
        fun shown(vararg people: FriendDays) = Countdown.mostImportant(people.toList(), today)?.let { it.uid to it.kind }
        val reunion = FriendDays("leo", "Leo", reunion = "2027-04-01")
        assertEquals("leo" to DayKind.REUNION, shown(FriendDays("mia", "Mia", birthday = "01-05"), reunion))
        assertEquals("mia" to DayKind.BIRTHDAY, shown(FriendDays("mia", "Mia", birthday = "01-02"), reunion))
        assertEquals("mia" to DayKind.BIRTHDAY, shown(FriendDays("mia", "Mia", birthday = "02-01")))
        assertNull(shown(FriendDays("mia", "Mia", birthday = "02-02")))
        assertNull(shown())
    }

    @Test
    @Config(qualifiers = "tr")
    fun `speaks Turkish`() {
        fun texts(kind: DayKind, left: Long) = Countdown("a", "Annem", kind, left, years = 3)
            .run { listOf(text(context), widgetText(context, isShort = false), widgetText(context, isShort = true)) }
        assertEquals(listOf("Kavuşmaya 12 gün", "Kavuşmaya 12 gün", "12 gün"), texts(DayKind.REUNION, 12))
        assertEquals(listOf("Bugün 3. yıldönümünüz!", "Bugün 3. yıldönümünüz!", "bugün!"), texts(DayKind.ANNIVERSARY, 0))
        assertEquals(listOf("Doğum gününe 1 gün", "Annem: 1 gün", "1 gün"), texts(DayKind.BIRTHDAY, 1))
    }

    @Test
    fun `what is not loaded yet stays, friends who left do not`() {
        val known = listOf(FriendDays("leo", "Leo", "2027-01-14", "2020-05-05", "03-03"), FriendDays("mia", "Mia", "2027-02-02"))
        val leo = FriendLink(friendUid = "leo", petName = "Leon")
        assertEquals(listOf(known[0].copy(name = "Leon")), DaysTogether.merge(known, listOf(leo), emptyMap(), emptyMap()))
        assertEquals(
            listOf(FriendDays("leo", "Leon", anniversary = "2021-01-01")),
            DaysTogether.merge(known, listOf(leo), mapOf("leo" to PetHome()), mapOf("leo" to SharedDays(anniversary = "2021-01-01")))
        )
    }

    @Test
    fun `while the app is closed it looks now and then, and forgets who is no friend any more`() = runBlocking {
        val hour = 3_600_000L
        val asked = mutableListOf<String>()
        suspend fun look(now: Long) = DaysTogether.refreshIfDue(context, "me", now) { uid ->
            asked += uid
            if (uid == "leo") SharedDays(reunion = "2027-01-20") else null
        }
        DaysTogether.save(context, "me", listOf(FriendDays("leo", "Leo", birthday = "03-03"), FriendDays("mia", "Mia")))
        look(10 * hour)
        look(12 * hour)
        assertEquals(listOf("leo", "mia"), asked)
        assertEquals(listOf(FriendDays("leo", "Leo", reunion = "2027-01-20", birthday = "03-03")), DaysTogether.of(context, "me"))
        look(13 * hour)
        assertEquals(3, asked.size)
        assertEquals("Another account", emptyList<FriendDays>(), DaysTogether.of(context, "you"))
    }
}
