package com.example.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.widget.PawsyWidgetState.WidgetSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
class DayRhythmTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    private fun at(day: Int, hour: Int, minute: Int = 0) =
        Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, day, hour, minute) }.timeInMillis

    private fun pet(mood: PetMood? = PetMood.HAPPY, moodAt: Long = 0L, resting: IdleActivity? = null, tappedAt: Long = 0L) = WidgetSnapshot(
        title = "Mochi", message = "Mochi is feeling happy", badge = "", species = PetSpecies.GIRL,
        avatarStyle = AvatarStyle.defaultFor(PetSpecies.GIRL), reactionType = null, mood = mood,
        moodAt = moodAt, resting = resting, tappedAt = tappedAt
    )

    @Test
    fun `the day has three parts and the night goes on after midnight`() {
        assertEquals(DayRhythm.Part.NIGHT, DayRhythm.partAt(at(24, 23)))
        assertEquals(DayRhythm.Part.NIGHT, DayRhythm.partAt(at(24, 6, 59)))
        assertEquals(DayRhythm.Part.MORNING, DayRhythm.partAt(at(24, 7)))
        assertEquals(DayRhythm.Part.DAY, DayRhythm.partAt(at(24, 10)))
        assertEquals(DayRhythm.Part.DAY, DayRhythm.partAt(at(24, 22, 59)))
        assertEquals(at(23, 23), DayRhythm.startOf(at(24, 3)))
        assertEquals(at(24, 23), DayRhythm.startOf(at(24, 23, 30)))
        assertEquals(at(24, 7), DayRhythm.startOf(at(24, 9)))
    }

    @Test
    fun `it sleeps at night, wakes up in the morning and then has its own mood`() {
        val pet = pet(moodAt = at(23, 15))
        for (hour in listOf(23, 24 + 2, 24 + 6)) {
            val now = at(23, hour)
            assertTrue(pet.activity(now).isLying)
            assertEquals("Mochi is sleeping", pet.message(context, now))
        }
        assertEquals(IdleActivity.STRETCH, pet.activity(at(24, 7, 5)))
        assertEquals("Mochi just woke up", pet.message(context, at(24, 8)))
        assertEquals(pet, pet.at(at(24, 12)))
    }

    @Test
    fun `a mood chosen at night wins until the night is over`() {
        val pet = pet(PetMood.WORKING, moodAt = at(24, 0, 30))
        assertEquals(IdleActivity.WORK_AT_DESK, pet.activity(at(24, 1)))
        assertEquals("Mochi is feeling happy", pet.message(context, at(24, 1)))
        assertEquals(PetMood.WAKING, pet.at(at(24, 7)).mood)
        assertEquals(PetMood.WORKING, pet.at(at(24, 10)).mood)
        assertEquals(PetMood.SLEEPY, pet.at(at(24, 23)).mood)
    }

    @Test
    fun `the sleep button ends in the morning, a label ends after a moment`() {
        val pet = pet(resting = IdleActivity.LIE_ON_BACK, tappedAt = at(24, 6))
        assertEquals("Mochi is feeling happy", pet.message(context, at(24, 6, 5)))
        assertEquals("Mochi is sleeping", pet.message(context, at(24, 6, 30)))
        assertEquals(IdleActivity.LIE_ON_BACK, pet.at(at(24, 6, 30)).resting)
        assertNull(pet.at(at(24, 7, 1)).resting)
        assertFalse(pet.activity(at(24, 7, 1)).isLying)
    }

    @Test
    fun `a visit is not disturbed by the night`() {
        val visit = pet().copy(isDualScene = true, companionSpecies = PetSpecies.BOY, reactionType = ReactionType.HUG)
        assertEquals(visit, visit.at(at(24, 2)))
    }
}
