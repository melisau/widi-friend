package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.AvatarStyle
import com.example.model.FriendLink
import com.example.model.PetHome
import com.example.model.PetMood
import com.example.model.PetSpecies
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class LovedOneTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val mia = FriendLink(friendUid = "mia", petName = "Mia", petSpecies = "GIRL")
    private val hour = 60 * 60 * 1000L

    private fun utc(day: Int, hour: Int): Long = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(2030, Calendar.MARCH, day, hour, 30, 0)
    }.timeInMillis

    private fun lovedOne(mood: PetMood?, offset: Int?, updatedAt: Long) =
        LovedOne("mia", "", "Mia", PetSpecies.GIRL, AvatarStyle(), mood, offset, updatedAt)

    @Before
    fun clean() = LovedOnes.forget(context)

    @Test
    fun `the clock of the widget gets the zone as it wants it`() {
        fun zone(offset: Int?) = lovedOne(null, offset, 0).zoneId
        assertEquals(listOf("GMT+03:00", "GMT+05:45", "GMT-03:30", "GMT+00:00", null), listOf(180, 345, -210, 0, null).map { zone(it) })
    }

    @Test
    fun `night and morning follow their clock, not the one of this phone`() {
        // Happy since 15:30 UTC; nine hours ahead that was after midnight, so chosen in that night
        val here = lovedOne(PetMood.HAPPY, 0, utc(5, 15))
        assertEquals(PetMood.HAPPY, here.moodAt(utc(5, 20)))
        assertEquals(PetMood.SLEEPY, here.moodAt(utc(5, 23)))
        assertEquals(PetMood.WAKING, here.moodAt(utc(6, 7)))
        assertEquals(PetMood.HAPPY, here.moodAt(utc(6, 11)))
        val ahead = here.copy(utcOffset = 180)
        assertEquals(PetMood.SLEEPY, ahead.moodAt(utc(5, 20)))
        assertEquals("Chosen in the night", PetMood.HAPPY, here.copy(utcOffset = 540).moodAt(utc(5, 20)))
    }

    @Test
    fun `nobody is sleepy all day because their phone is off`() {
        val asleep = lovedOne(PetMood.SLEEPY, 0, utc(5, 23))
        assertEquals(PetMood.SLEEPY, asleep.moodAt(utc(6, 2)))
        assertEquals(PetMood.WAKING, asleep.moodAt(utc(6, 8)))
        assertNull(asleep.moodAt(utc(6, 12)))
        assertEquals("Chosen by day", PetMood.SLEEPY, asleep.copy(updatedAt = utc(6, 11)).moodAt(utc(6, 12)))
        assertNull(lovedOne(PetMood.HAPPY, 0, utc(5, 12)).moodAt(utc(6, 12) + hour))
    }

    @Test
    fun `their home changes them, the home of somebody else does not`() {
        LovedOnes.choose(context, "me", mia, home = null)
        LovedOnes.rename(context, " Annem ")
        assertEquals("Annem", LovedOnes.current(context)!!.name)
        assertNull(LovedOnes.current(context)!!.sharedMood)

        val at = Date(utc(5, 12))
        LovedOnes.update(context, "leo", PetHome(petName = "Leo", petSpecies = "BOY"))
        LovedOnes.update(context, "mia", PetHome(petName = "Nova", petSpecies = "MILO", mood = "WORKING", utcOffset = -300, updatedAt = Timestamp(at)))
        val now = LovedOnes.current(context)!!
        assertEquals(listOf("Annem", "Nova", PetSpecies.MILO, PetMood.WORKING, -300, at.time),
            listOf(now.name, now.petName, now.species, now.sharedMood, now.utcOffset, now.updatedAt))

        LovedOnes.rename(context, "")
        assertEquals("Nova", LovedOnes.current(context)!!.name)
    }

    @Test
    fun `somebody else takes nothing over, and an ended friendship ends it`() {
        LovedOnes.choose(context, "me", mia, home = null)
        LovedOnes.rename(context, "Annem")
        LovedOnes.choose(context, "me", mia.copy(friendUid = "leo", petName = "Leo"), home = null)
        assertEquals("Leo", LovedOnes.current(context)!!.name)
        LovedOnes.forget(context, "mia")
        LovedOnes.keepOnlyFor(context, "me")
        assertEquals("leo", LovedOnes.current(context)!!.uid)
        LovedOnes.forget(context, "leo")
        assertNull(LovedOnes.current(context))

        LovedOnes.choose(context, "me", mia, home = null)
        LovedOnes.keepOnlyFor(context, "other")
        assertNull(LovedOnes.current(context))
    }
}
