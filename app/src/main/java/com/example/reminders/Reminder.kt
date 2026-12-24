package com.example.reminders

import com.example.model.HeldProp
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

enum class ReminderKind(val label: String, val defaultText: String, val prop: HeldProp) {
    WATER("Water", "Time to drink water!", HeldProp.WATER),
    MEDICINE("Medicine", "Time for your medicine!", HeldProp.PILLS),
    WORK("Work", "Time to work!", HeldProp.CLOCK),
    OTHER("Other", "Here is your reminder!", HeldProp.CLOCK)
}

/**
 * Something the owner wants to be reminded of: once a day at [start], or every [everyMinutes]
 * from [start] to [end]. Times are minutes after midnight, on the clock of the phone.
 */
data class Reminder(
    val id: String = UUID.randomUUID().toString(),
    val kind: ReminderKind,
    val text: String = "",
    val start: Int,
    val end: Int = start,
    /** 0: only at [start]. */
    val everyMinutes: Int = 0,
    /** Bit 0 is Monday, bit 6 is Sunday. */
    val days: Int = EVERY_DAY,
    val isOn: Boolean = true
) {
    val message: String get() = text.ifBlank { kind.defaultText }

    private fun times(): IntProgression {
        if (everyMinutes <= 0) return start..start
        // An end before the start belongs to the next day, for people who are up at night
        return start..(if (end < start) end + DAY_MINUTES else end) step everyMinutes
    }

    /** The first moment after [after], or null if it never comes. */
    fun next(after: Long): Long? {
        if (!isOn) return null
        for (offset in -1..8) {
            val day = Calendar.getInstance().apply {
                timeInMillis = after
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val weekday = (day.get(Calendar.DAY_OF_WEEK) + 5) % 7
            if (days and (1 shl weekday) == 0) continue
            for (minutes in times()) {
                val moment = (day.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, minutes / DAY_MINUTES)
                    set(Calendar.HOUR_OF_DAY, minutes % DAY_MINUTES / 60)
                    set(Calendar.MINUTE, minutes % 60)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                if (moment > after) return moment
            }
        }
        return null
    }

    /** The last moment after [after] that is not later than [now], or null. */
    fun lastDue(after: Long, now: Long): Long? {
        var due: Long? = null
        var moment = next(after)
        while (moment != null && moment <= now) {
            due = moment
            moment = next(moment)
        }
        return due
    }

    /** How long an unanswered one stays on the screen. */
    val staysMs: Long
        get() = if (everyMinutes > 0) minOf(everyMinutes, 120) * 60_000L else 12 * 60 * 60_000L

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("kind", kind.name).put("text", text).put("start", start).put("end", end)
        .put("every", everyMinutes).put("days", days).put("on", isOn)

    companion object {
        const val DAY_MINUTES = 24 * 60
        const val EVERY_DAY = 0b1111111
        const val WEEKDAYS = 0b0011111
        const val MAX_TEXT = 60

        fun fromJson(json: JSONObject) = Reminder(
            id = json.getString("id"),
            kind = ReminderKind.entries.firstOrNull { it.name == json.optString("kind") } ?: ReminderKind.OTHER,
            text = json.optString("text"),
            start = json.getInt("start"),
            end = json.optInt("end", json.getInt("start")),
            everyMinutes = json.optInt("every"),
            days = json.optInt("days", EVERY_DAY),
            isOn = json.optBoolean("on", true)
        )

        /** A sensible start for each kind; everything can be changed. */
        fun suggestion(kind: ReminderKind) = when (kind) {
            ReminderKind.WATER -> Reminder(kind = kind, start = 9 * 60, end = 21 * 60, everyMinutes = 120)
            ReminderKind.MEDICINE -> Reminder(kind = kind, start = 9 * 60)
            ReminderKind.WORK -> Reminder(kind = kind, start = 9 * 60, days = WEEKDAYS)
            ReminderKind.OTHER -> Reminder(kind = kind, start = 12 * 60)
        }
    }
}
