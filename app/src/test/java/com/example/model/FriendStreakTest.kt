package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FriendStreakTest {
    private val today = 100L

    /** The id holds the day. */
    private fun visit(day: Long, from: String = "me", to: String = "leo") =
        PetInteraction(id = "$day", senderUid = from, recipientUid = to)

    private fun streaks(vararg visits: PetInteraction) = FriendStreak.of(visits.toList(), "me", today) { it.id.toLong() }

    @Test
    fun `days in a row count, whoever came by and however often`() {
        val streak = streaks(visit(100), visit(100, "leo", "me"), visit(99, "leo", "me"), visit(98), visit(96))
        assertEquals(mapOf("leo" to FriendStreak(3, metToday = true)), streak)
    }

    @Test
    fun `yesterday's streak lives until midnight and then ends`() {
        val open = streaks(visit(99), visit(98)).getValue("leo")
        assertEquals(FriendStreak(2, metToday = false), open)
        assertEquals(true, open.isAtRisk)
        assertEquals(emptyMap<String, FriendStreak>(), streaks(visit(98), visit(97)))
    }

    @Test
    fun `a single day or a day that is won needs no reminder`() {
        assertEquals(false, streaks(visit(99)).getValue("leo").isAtRisk)
        assertEquals(false, streaks(visit(100), visit(99)).getValue("leo").isAtRisk)
    }

    @Test
    fun `every friend has an own streak`() {
        val streaks = streaks(visit(100), visit(100, to = "mia"), visit(99, "mia", "me"))
        assertEquals(1, streaks.getValue("leo").days)
        assertEquals(2, streaks.getValue("mia").days)
    }
}
