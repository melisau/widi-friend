package com.example.data

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.family.FamilyAsked
import com.example.family.FamilyOk
import com.example.family.OkState
import com.example.model.FriendDays
import com.example.model.FriendLink
import com.example.model.PetMood
import com.example.model.UserProfile
import com.example.reminders.Reminder
import com.example.reminders.ReminderKind
import com.example.pomodoro.Pomodoro
import com.example.pomodoro.PomodoroPlan
import com.example.reminders.ReminderVoice
import com.example.reminders.Reminders
import com.example.widget.PawsyWidgetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class LocalDataTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `nothing of a deleted account stays on the phone`() {
        val profile = UserProfile(userId = "me", petName = "Rex", petSpecies = "BOY")
        Reminders.save(context, Reminder.suggestion(ReminderKind.MEDICINE))
        Pomodoro.start(context, PomodoroPlan(focus = 50))
        ReminderVoice.speak(context, ReminderVoice.Speech.ALWAYS)
        ReminderVoice.setKnockAudible(context, false)
        OwnHome.remember(context, profile)
        OwnMood.save(context, PetMood.WORKING)
        Intro.setPending(context, "me", true)
        SentRequests.remember(context, "me", "mia")
        Birthdays.claim(context, "me", 7)
        FamilyOk.sync(context, hasFamily = true, okAt = 5)
        FamilyAsked.set(context, "me", setOf("AHMET234"))
        DaysTogether.save(context, "me", listOf(FriendDays("leo", "Leo", reunion = "2030-01-01")))
        PawsyWidgetState.saveAndRefresh(
            context, title = "Rex", message = "", badge = "", species = profile.speciesEnum, reactionType = null, mood = PetMood.HAPPY
        )

        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        LovedOnes.choose(context, "me", FriendLink(friendUid = "mia", petName = "Mia"), home = null)

        LocalData.forget(context)

        assertEquals(emptyList<Reminder>(), Reminders.all(context))
        assertNull(shadowOf(context.getSystemService(AlarmManager::class.java)).nextScheduledAlarm)
        assertNull(Pomodoro.session(context))
        assertEquals(PomodoroPlan(), Pomodoro.plan(context))
        assertFalse(ReminderVoice.isOn(context))
        assertTrue(ReminderVoice.isKnockAudible(context))
        assertNull(OwnHome.current(context, "me", now = 0))
        assertFalse(Intro.isPending(context, "me"))
        assertEquals(emptySet<String>(), SentRequests.of(context, "me"))
        assertTrue(Birthdays.claim(context, "me", 7))
        assertEquals(OkState(), FamilyOk.state(context))
        assertEquals(emptySet<String>(), FamilyAsked.of(context, "me"))
        assertNull(LovedOnes.current(context))
        assertNull(DaysTogether.next(context, now = 0))
        assertEquals("Luna", PawsyWidgetState.read(context).title)
    }

    @Test
    fun `a birthday starts by itself once a day for each person`() {
        assertTrue(Birthdays.claim(context, "me", 7))
        assertFalse(Birthdays.claim(context, "me", 7))
        assertTrue(Birthdays.claim(context, "mia", 7))
        assertTrue(Birthdays.claim(context, "me", 372))
    }

    @Test
    fun `requests are remembered for each account`() {
        SentRequests.remember(context, "me", "mia")
        SentRequests.remember(context, "me", "leo")
        assertEquals(setOf("mia", "leo"), SentRequests.of(context, "me"))
        assertEquals(emptySet<String>(), SentRequests.of(context, "you"))
    }
}
