package com.example.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import com.example.widget.PawsyWidgetState
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The owner's reminders. They stay on this phone. Only the next one has an alarm, so nothing runs
 * in between.
 */
object Reminders {
    private const val PREFS_NAME = "reminders"
    private const val KEY_LIST = "list"
    private const val KEY_WAITING = "waiting"
    private const val KEY_CHECKED = "checked"
    private const val ALARM_REQUEST = 400
    const val LATER_MS = 10 * 60_000L

    /** After this time with the phone off, a missed reminder is not worth showing any more. */
    private const val LATEST_MS = 12 * 60 * 60_000L

    /** A reminder whose time has come; it shows from [from] on, which "Later" moves. */
    data class Waiting(val reminder: Reminder, val at: Long, val from: Long)

    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun all(context: Context): List<Reminder> = parse(prefs(context).getString(KEY_LIST, null)) { Reminder.fromJson(it) }

    private fun <T> parse(raw: String?, item: (JSONObject) -> T?): List<T> = try {
        val array = JSONArray(raw ?: "[]")
        List(array.length()) { item(array.getJSONObject(it)) }.filterNotNull()
    } catch (e: JSONException) {
        Log.w("Reminders", "Could not read the saved reminders", e)
        emptyList()
    }

    private fun waiting(context: Context, now: Long): List<Waiting> {
        val raw = prefs(context).getString(KEY_WAITING, null) ?: return emptyList()
        val known = all(context).filter { it.isOn }.associateBy { it.id }
        return parse(raw) { json ->
            known[json.getString("id")]?.let { Waiting(it, json.getLong("at"), json.getLong("from")) }
        }.filter { now - it.from < it.reminder.staysMs }
    }

    private fun SharedPreferences.Editor.putWaiting(waiting: List<Waiting>) = putString(
        KEY_WAITING,
        JSONArray(waiting.map { JSONObject().put("id", it.reminder.id).put("at", it.at).put("from", it.from) }).toString()
    )

    /** What the character says now, the oldest one first. */
    fun current(context: Context, now: Long = System.currentTimeMillis()): Reminder? =
        waiting(context, now).filter { it.from <= now }.minByOrNull { it.at }?.reminder

    @Synchronized
    fun save(context: Context, reminder: Reminder, now: Long = System.currentTimeMillis()) =
        change(context, now) { list ->
            if (list.any { it.id == reminder.id }) list.map { if (it.id == reminder.id) reminder else it } else list + reminder
        }

    @Synchronized
    fun remove(context: Context, id: String, now: Long = System.currentTimeMillis()) {
        ReminderNotification.cancel(context, id)
        change(context, now) { list -> list.filter { it.id != id } }
    }

    private fun change(context: Context, now: Long, edit: (List<Reminder>) -> List<Reminder>) {
        deliver(context, now) // nothing that is due already may get lost; a changed one starts from now
        val list = edit(all(context))
        prefs(context).edit().putString(KEY_LIST, JSONArray(list.map { it.toJson() }).toString()).apply()
        for (off in list.filter { !it.isOn }) ReminderNotification.cancel(context, off.id)
        settle(context, now)
    }

    @Synchronized
    fun done(context: Context, id: String, now: Long = System.currentTimeMillis(), onDrawn: () -> Unit = {}) {
        prefs(context).edit().putWaiting(waiting(context, now).filter { it.reminder.id != id }).apply()
        ReminderNotification.cancel(context, id)
        PawsyWidgetState.praise(context)
        settle(context, now, onDrawn)
    }

    @Synchronized
    fun later(context: Context, id: String, now: Long = System.currentTimeMillis(), onDrawn: () -> Unit = {}) {
        prefs(context).edit().putWaiting(
            waiting(context, now).map { if (it.reminder.id == id) it.copy(from = now + LATER_MS) else it }
        ).apply()
        ReminderNotification.cancel(context, id)
        settle(context, now, onDrawn)
    }

    /** Shows everything whose time has come and sets the alarm for the next one. */
    @Synchronized
    fun deliver(context: Context, now: Long = System.currentTimeMillis(), onDrawn: () -> Unit = {}) {
        val prefs = prefs(context)
        // Without a former check, or with a clock that was set back, it starts from now
        val checked = prefs.getLong(KEY_CHECKED, now).coerceIn(now - LATEST_MS, now)
        val before = waiting(context, now)
        val due = all(context).mapNotNull { reminder ->
            reminder.lastDue(checked, now)?.let { Waiting(reminder, it, it) }
        }
        val dueIds = due.map { it.reminder.id }.toSet()
        val backAgain = before.filter { it.from in (checked + 1)..now && it.reminder.id !in dueIds }
        prefs.edit()
            .putLong(KEY_CHECKED, now)
            .putWaiting(before.filter { it.reminder.id !in dueIds } + due)
            .apply()
        val shown = due + backAgain
        for (item in shown) ReminderNotification.show(context, item.reminder, now)
        schedule(context, now)
        if (shown.isNotEmpty()) PawsyWidgetState.refreshAll(context, onDrawn) else onDrawn()
    }

    private fun settle(context: Context, now: Long, onDrawn: () -> Unit = {}) {
        schedule(context, now)
        ReminderVoice.prepare(context)
        PawsyWidgetState.refreshAll(context, onDrawn)
    }

    /** When the next one comes, "Later" included. */
    fun nextMoment(context: Context, now: Long = System.currentTimeMillis()): Long? =
        (all(context).mapNotNull { it.next(now) } + waiting(context, now).map { it.from }.filter { it > now }).minOrNull()

    private fun schedule(context: Context, now: Long) {
        val manager = alarms(context)
        val alarm = PendingIntent.getBroadcast(
            context, ALARM_REQUEST, Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_DUE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val next = nextMoment(context, now)
        if (next == null) {
            manager.cancel(alarm)
            return
        }
        if (isPunctual(context)) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm)
                return
            } catch (e: SecurityException) {
                Log.w("Reminders", "Exact alarms were just switched off", e)
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm)
    }

    /** Whether Android lets the reminders come to the minute; otherwise they can be late. */
    fun isPunctual(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms(context).canScheduleExactAlarms()

    private fun alarms(context: Context) = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
}
