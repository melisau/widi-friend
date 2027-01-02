package com.example.reminders

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class RemindersTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val zone = TimeZone.getDefault()
    private val alarms = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
    private val notifications = shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)

    @Before
    fun useIstanbul() = TimeZone.setDefault(TimeZone.getTimeZone("Europe/Istanbul"))

    @After
    fun restoreZone() = TimeZone.setDefault(zone)

    /** December 2026; the 21st is a Monday. */
    private fun at(day: Int, hour: Int, minute: Int = 0): Long = Calendar.getInstance().apply {
        clear()
        set(2026, Calendar.DECEMBER, day, hour, minute)
    }.timeInMillis

    @Test
    fun `daily, weekdays and several times a day`() {
        val pill = Reminder(kind = ReminderKind.MEDICINE, start = 8 * 60 + 30)
        assertEquals(at(21, 8, 30), pill.next(at(21, 8)))
        assertEquals(at(22, 8, 30), pill.next(at(21, 8, 30)))

        val work = Reminder.suggestion(ReminderKind.WORK)
        assertEquals("Friday is followed by Monday", at(28, 9), work.next(at(25, 9)))

        val water = Reminder.suggestion(ReminderKind.WATER)
        assertEquals(at(21, 11), water.next(at(21, 9)))
        assertEquals(at(21, 21), water.next(at(21, 19)))
        assertEquals(at(22, 9), water.next(at(21, 21)))
        assertEquals(at(21, 15), water.lastDue(at(21, 9), at(21, 16)))

        val night = Reminder(kind = ReminderKind.OTHER, start = 22 * 60, end = 2 * 60, everyMinutes = 120, days = 1)
        assertEquals("Monday's night goes on after midnight", at(22, 2), night.next(at(22, 0)))
        assertEquals(at(28, 22), night.next(at(22, 2)))
        assertNull(pill.copy(days = 0).next(at(21, 8)))
        assertNull(pill.copy(isOn = false).next(at(21, 8)))
        assertEquals(water, Reminder.fromJson(water.toJson()))
    }

    @Test
    fun `it comes, waits for the answer and comes again after later`() {
        val pill = Reminder(kind = ReminderKind.MEDICINE, text = "Vitamin D", start = 9 * 60)
        Reminders.save(context, pill, at(21, 10))
        assertNull("Not for a time that is over", Reminders.current(context, at(21, 10)))
        assertEquals(at(22, 9), alarms.peekNextScheduledAlarm()!!.triggerAtMs)

        Reminders.deliver(context, at(22, 9, 2))
        assertEquals(pill, Reminders.current(context, at(22, 9, 2)))
        assertEquals(1, notifications.size())
        Reminders.later(context, pill.id, at(22, 9, 3))
        assertNull(Reminders.current(context, at(22, 9, 4)))
        assertEquals(0, notifications.size())
        assertEquals(at(22, 9, 13), alarms.peekNextScheduledAlarm()!!.triggerAtMs)

        Reminders.deliver(context, at(22, 9, 13))
        assertEquals(pill, Reminders.current(context, at(22, 9, 13)))
        assertEquals(1, notifications.size())
        Reminders.done(context, pill.id, at(22, 9, 14))
        assertNull(Reminders.current(context, at(22, 9, 14)))
        assertEquals(at(23, 9), alarms.peekNextScheduledAlarm()!!.triggerAtMs)
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun `the character says something else the next time, but nothing on a locked screen`() {
        val pill = Reminder(kind = ReminderKind.MEDICINE, start = 9 * 60)
        fun words(now: Long) = notifications.run {
            ReminderNotification.show(context, pill, now)
            allNotifications.single()
        }
        fun Notification.line() = extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        val first = words(at(21, 9))
        assertNotEquals(first.line(), words(at(22, 9)).line())
        assertEquals("Time for your medicine!", first.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(Notification.VISIBILITY_PRIVATE, first.visibility)
        assertNull(first.publicVersion.contentView)
        assertFalse(first.publicVersion.extras.getCharSequence(Notification.EXTRA_TITLE).toString().contains("medicine"))
        assertEquals("reminders_knock", first.channelId)
    }

    @Test
    fun `several at once wait in line, and nothing that is due gets lost`() {
        val pill = Reminder(kind = ReminderKind.MEDICINE, start = 9 * 60)
        val water = Reminder.suggestion(ReminderKind.WATER)
        Reminders.save(context, water, at(21, 22))
        Reminders.save(context, pill, at(21, 22))
        // The alarm is late, and the owner changes something else in the meantime
        Reminders.save(context, Reminder(kind = ReminderKind.OTHER, start = 700), at(22, 9, 5))
        assertEquals(water, Reminders.current(context, at(22, 9, 5)))
        Reminders.done(context, water.id, at(22, 9, 6))
        assertEquals(pill, Reminders.current(context, at(22, 9, 6)))
        Reminders.remove(context, pill.id, at(22, 9, 7))
        assertNull(Reminders.current(context, at(22, 9, 7)))

        // Nobody answers: water is over when the next one is due, an old one does not pile up
        Reminders.deliver(context, at(22, 11))
        assertEquals(water, Reminders.current(context, at(22, 12, 59)))
        assertNull(Reminders.current(context, at(22, 13)))
    }

    @Test
    fun `switched off or without reminders there is no alarm`() {
        val water = Reminder.suggestion(ReminderKind.WATER)
        Reminders.save(context, water, at(21, 8))
        Reminders.deliver(context, at(21, 9))
        Reminders.save(context, water.copy(isOn = false), at(21, 9, 1))
        assertNull(Reminders.current(context, at(21, 9, 1)))
        assertEquals(0, notifications.size())
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test
    fun `without the permission for exact alarms it still comes`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        try {
            Reminders.save(context, Reminder.suggestion(ReminderKind.WATER), at(21, 8))
            assertEquals(at(21, 9), alarms.peekNextScheduledAlarm()!!.triggerAtMs)
        } finally {
            ShadowAlarmManager.setCanScheduleExactAlarms(true)
        }
    }

    @Test
    fun `the clock was set back`() {
        val water = Reminder.suggestion(ReminderKind.WATER)
        Reminders.save(context, water, at(25, 8))
        ReminderReceiver().onReceive(context, Intent(Intent.ACTION_TIME_CHANGED))
        Reminders.deliver(context, at(21, 8))
        assertEquals(at(21, 9), alarms.peekNextScheduledAlarm()!!.triggerAtMs)
        Reminders.deliver(context, at(21, 9))
        assertEquals(water, Reminders.current(context, at(21, 9)))
    }

    @Test
    fun `specific times ring only at chosen hours and round trip through json`() {
        val exact = Reminder(
            kind = ReminderKind.MEDICINE,
            text = "Antibiotic",
            start = 8 * 60 + 15,
            specificTimes = listOf(21 * 60 + 30, 8 * 60 + 15, 14 * 60 + 45, 8 * 60 + 15)
        )
        assertEquals(listOf(8 * 60 + 15, 14 * 60 + 45, 21 * 60 + 30), exact.sortedSpecificTimes)
        assertEquals(at(21, 8, 15), exact.next(at(21, 7)))
        assertEquals(at(21, 14, 45), exact.next(at(21, 8, 15)))
        assertEquals(at(21, 21, 30), exact.next(at(21, 14, 45)))
        assertEquals(at(22, 8, 15), exact.next(at(21, 21, 30)))
        assertEquals(at(21, 14, 45), exact.lastDue(at(21, 9), at(21, 16)))
        assertEquals(390 * 60_000L, exact.staysMs)

        val restored = Reminder.fromJson(exact.toJson())
        assertEquals(exact.copy(specificTimes = exact.sortedSpecificTimes), restored)

        Reminders.save(context, restored, at(21, 10))
        assertEquals(at(21, 14, 45), alarms.peekNextScheduledAlarm()!!.triggerAtMs)
        Reminders.deliver(context, at(21, 14, 45))
        assertEquals(restored, Reminders.current(context, at(21, 14, 45)))
        Reminders.done(context, restored.id, at(21, 14, 46))
        assertEquals(at(21, 21, 30), alarms.peekNextScheduledAlarm()!!.triggerAtMs)
    }
}
