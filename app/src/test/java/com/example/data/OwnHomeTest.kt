package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.AvatarStyle
import com.example.model.FriendLink
import com.example.model.PetHome
import com.example.model.PetMood
import com.example.model.PetSpecies
import com.example.model.UserProfile
import com.example.model.WeatherEffect
import com.example.weather.LocalWeather
import com.example.widget.PawsyWidgetState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OwnHomeTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val me = UserProfile(userId = "me", petName = "Luna", petSpecies = "GIRL", petMood = "WORKING")
    private val sent = mutableListOf<PetHome>()

    private fun at(hour: Int): Long = Calendar.getInstance().apply {
        set(2030, Calendar.MARCH, 5, hour, 30, 0)
    }.timeInMillis

    private fun share(userId: String = "me", hour: Int = 14, works: Boolean = true) = runBlocking {
        OwnHome.shareIfChanged(context, userId, { at(hour) }) {
            sent += it
            if (works) Result.success(Unit) else Result.failure(IllegalStateException())
        }
    }

    @Before
    fun clean() {
        context.getSharedPreferences("own_home", Context.MODE_PRIVATE).edit().clear().commit()
        PawsyWidgetState.stores(context).forEach { it.edit().clear().commit() }
    }

    /** The same field names as in firestore.rules, which refuses anything missing or extra. */
    @Test
    fun `the document carries exactly the allowed fields and never a place`() {
        LocalWeather.prefs(context).edit().putBoolean("on", true)
            .putString("place", "latitude=41.0&longitude=29.0")
            .putString("effect", "RAIN").putLong("at", System.currentTimeMillis()).commit()
        OwnHome.remember(context, me)
        val document = OwnHome.asDocument(OwnHome.current(context, "me", at(14))!!)

        assertEquals(setOf("petName", "petSpecies", "avatarStyle", "mood", "weatherEffect", "utcOffset", "updatedAt"), document.keys)
        assertEquals("RAIN", document["weatherEffect"])
        assertEquals("WORKING", document["mood"]) // the real mood, not the one the server substitutes
        assertFalse(document.values.any { "41.0" in it.toString() || "latitude" in it.toString() })
    }

    @Test
    fun `friends learn a birthday only if there is one`() {
        fun document() = OwnHome.asDocument(OwnHome.current(context, "me", at(14))!!)
        OwnHome.remember(context, me.copy(birthday = "03-14"))
        assertEquals("03-14", document()["birthday"])
        share()
        OwnHome.remember(context, me)
        assertFalse("birthday" in document())
        share()
        assertEquals(listOf("03-14", null), sent.map { it.birthday })
    }

    @Test
    fun `friends learn the clock of the phone, also after a flight`() {
        val usual = TimeZone.getDefault()
        try {
            OwnHome.remember(context, me)
            for (zone in listOf("Europe/Istanbul", "America/New_York")) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                share()
                share()
            }
            assertEquals(listOf(180, -300), sent.map { it.utcOffset })
        } finally {
            TimeZone.setDefault(usual)
        }
    }

    @Test
    fun `a home is sent once until something changes`() {
        OwnHome.remember(context, me)
        share()
        share()
        assertEquals(1, sent.size)

        PawsyWidgetState.setWeatherEffect(context, WeatherEffect.SNOW)
        share()
        OwnHome.remember(context, me.copy(petName = "Nova"))
        share()
        assertEquals(listOf("NONE", "SNOW", "SNOW"), sent.map { it.weatherEffect })
        assertEquals("Nova", sent.last().petName)
    }

    @Test
    fun `what did not arrive is sent again`() {
        OwnHome.remember(context, me)
        share(works = false)
        share()
        share()
        assertEquals(2, sent.size)
    }

    @Test
    fun `friends see the night and the morning like the owner`() {
        OwnHome.remember(context, me)
        listOf(14, 23, 8, 14).forEach { share(hour = it) }
        assertEquals(listOf(PetMood.WORKING, PetMood.SLEEPY, PetMood.WAKING, PetMood.WORKING), sent.map { it.moodEnum })
    }

    @Test
    fun `another account on this phone never shares the character of the first one`() {
        OwnHome.remember(context, me)
        share()
        share(userId = "other")
        assertNull(OwnHome.current(context, "other", at(14)))
        assertEquals(1, sent.size)

        // The first one again, after somebody else: friends may have something older
        OwnHome.remember(context, me.copy(userId = "other"))
        share(userId = "other")
        assertEquals(2, sent.size)
    }

    @Test
    fun `a friend in the list looks like their home today`() {
        val saved = FriendLink(friendUid = "leo", friendCode = "LEO456", petName = "Leo", petSpecies = "BOY", ownerLabel = "Bob")
        val style = AvatarStyle.defaultFor(PetSpecies.GIRL)
        val now = saved.lookingLike(PetHome(petName = "Lea", petSpecies = "GIRL", avatarStyle = style.encode()))
        assertEquals("Lea", now.petName)
        assertEquals(PetSpecies.GIRL, now.speciesEnum)
        assertEquals(style, now.avatarStyleObj)
        assertEquals("LEO456", now.friendCode)
        assertSame(saved, saved.lookingLike(null))
    }
}
