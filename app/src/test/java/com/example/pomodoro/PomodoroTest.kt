package com.example.pomodoro

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.reminders.Reminder
import com.example.reminders.ReminderKind
import com.example.reminders.Reminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
class PomodoroTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val alarms = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
    private val notifications = shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
    private val plan = PomodoroPlan(focus = 50, shortBreak = 10, longBreak = 20, rounds = 2)
    private val t0 = 1_800_000_000_000L
    private val minute = 60_000L

    @Before
    fun allowNotifications() = shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun alarm() = alarms.peekNextScheduledAlarm()?.triggerAtMs
    private fun onChannel(id: String): Notification? = notifications.allNotifications.firstOrNull { it.channelId == id }
    private fun news() = onChannel("pomodoro_knock")?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()

    @Test
    fun `work and breaks take turns with the chosen times until it is over`() {
        Pomodoro.start(context, plan, t0)
        val seen = mutableListOf<Triple<PomodoroPhase, Int, Long>>()
        val said = mutableListOf<String?>()
        var now = t0
        while (true) {
            val session = Pomodoro.session(context) ?: break
            seen += Triple(session.phase, session.round, (session.endsAt - now) / minute)
            assertEquals(session.endsAt, alarm())
            now = session.endsAt
            Pomodoro.deliver(context, now)
            said += news()
        }
        assertEquals(
            listOf(
                Triple(PomodoroPhase.FOCUS, 1, 50L), Triple(PomodoroPhase.BREAK, 1, 10L),
                Triple(PomodoroPhase.FOCUS, 2, 50L), Triple(PomodoroPhase.LONG_BREAK, 2, 20L)
            ), seen
        )
        assertEquals(listOf("Time for a break!", "Time to focus!", "Time for a long break!", "Pomodoro done!"), said)
        assertNull(alarm())
        assertNull("No countdown is left", onChannel("pomodoro_running"))
        assertEquals("The next one starts with the same times", plan, Pomodoro.plan(context))
    }

    @Test
    fun `the notification counts down and can pause, go on and stop`() {
        Pomodoro.start(context, plan)
        val running = onChannel("pomodoro_running")!!
        assertTrue(running.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertEquals(Pomodoro.session(context)!!.endsAt, running.`when`)
        fun press(index: Int) = PomodoroReceiver().onReceive(
            context, shadowOf(onChannel("pomodoro_running")!!.actions[index].actionIntent).savedIntent
        )
        press(0)
        assertTrue(Pomodoro.session(context)!!.isPaused)
        assertNull(alarm())
        press(0)
        assertEquals(Pomodoro.session(context)!!.endsAt, alarm())
        press(1)
        assertNull(Pomodoro.session(context))
        assertEquals(0, notifications.size())
    }

    @Test
    fun `a pause keeps the rest of the time`() {
        Pomodoro.start(context, plan, t0)
        Pomodoro.pause(context, t0 + 20 * minute)
        Pomodoro.deliver(context, t0 + 300 * minute)
        assertEquals(30 * minute, Pomodoro.session(context)!!.left(t0 + 300 * minute))
        Pomodoro.resume(context, t0 + 300 * minute)
        assertEquals(t0 + 330 * minute, alarm())
        Pomodoro.skip(context, t0 + 301 * minute)
        assertEquals(PomodoroPhase.BREAK, Pomodoro.session(context)!!.phase)
        assertEquals(t0 + 311 * minute, alarm())
        assertNull("Who skips knows it already", news())
    }

    @Test
    fun `a late alarm still gives the whole break, a phone that was off ends it`() {
        Pomodoro.start(context, plan, t0)
        Pomodoro.deliver(context, t0 + 55 * minute)
        assertEquals(t0 + 65 * minute, alarm())
        Pomodoro.deliver(context, t0 + 200 * minute)
        assertNull(Pomodoro.session(context))
    }

    @Test
    fun `the clock was set back`() {
        Pomodoro.start(context, plan, t0)
        Pomodoro.deliver(context, t0 - 600 * minute)
        assertEquals(t0 - 550 * minute, alarm())
    }

    @Test
    fun `it leaves the alarm of the reminders alone`() {
        Reminders.save(context, Reminder(kind = ReminderKind.WATER, start = 0), t0)
        val reminder = alarm()
        assertNotNull(reminder)
        Pomodoro.start(context, plan, t0)
        assertEquals(2, alarms.scheduledAlarms.size)
        Pomodoro.stop(context)
        assertEquals(reminder, alarm())
    }

    @Test
    fun `it also works without exact alarms and with impossible times`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        try {
            Pomodoro.start(context, PomodoroPlan(focus = 0, shortBreak = 99, longBreak = 0, rounds = 0), t0)
            assertEquals(PomodoroPlan(5, 30, 5, 1), Pomodoro.plan(context))
            assertEquals(t0 + 5 * minute, alarm())
        } finally {
            ShadowAlarmManager.setCanScheduleExactAlarms(true)
        }
    }

    @Test
    fun `it speaks Turkish`() {
        RuntimeEnvironment.setQualifiers("tr")
        Pomodoro.start(context, plan, t0)
        Pomodoro.deliver(context, t0 + 50 * minute)
        assertEquals("Mola zamanı!", news())
        assertTrue(Pomodoro.sentences(context).contains("Mola zamanı! Aferin! 10 dakika dinlen."))
        assertEquals(4, Pomodoro.sentences(context).size)
    }
}
