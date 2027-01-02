package com.example.model

import android.content.Context
import android.text.format.DateUtils
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** A day with its year. (java.time needs Android 8.) */
data class CalendarDay(val year: Int, val month: Int, val day: Int) {
    /** As it is stored, and as firestore.rules expects it. */
    fun encode(): String = "%04d-%02d-%02d".format(Locale.ROOT, year, month, day)

    /** Counted like [dayNumber]. */
    val number: Long
        get() = utc().apply { set(year, month - 1, day) }.timeInMillis / DateUtils.DAY_IN_MILLIS

    fun label(context: Context): String {
        val noon = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 12, 0)
        }
        return DateUtils.formatDateTime(context, noon.timeInMillis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR)
    }

    companion object {
        private fun utc() = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear() }

        fun of(number: Long): CalendarDay = utc().run {
            timeInMillis = number * DateUtils.DAY_IN_MILLIS
            CalendarDay(get(Calendar.YEAR), get(Calendar.MONTH) + 1, get(Calendar.DAY_OF_MONTH))
        }

        /** Null for anything that is not a day, like the 31st of June. */
        fun parse(raw: String?): CalendarDay? {
            val (year, month, day) = raw?.split("-")?.takeIf { it.size == 3 }?.map { it.toIntOrNull() ?: return null } ?: return null
            return CalendarDay(year, month, day).takeIf { it == of(it.number) }
        }

        /** The next time it is this day of the year, today included. The 29th of February is the 28th in other years. */
        fun nextYearly(month: Int, day: Int, today: Long): CalendarDay {
            val year = of(today).year
            return (year..year + 1).map { CalendarDay(it, month, day.coerceAtMost(lastDay(it, month))) }.first { it.number >= today }
        }

        private fun lastDay(year: Int, month: Int) =
            utc().apply { set(year, month - 1, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
}

/** The days that two friends share; either of them may change these. */
@Keep
@IgnoreExtraProperties
data class SharedDays(
    val reunion: String? = null,
    /** The day it all began, with its year. */
    val anniversary: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class DayKind { REUNION, ANNIVERSARY, BIRTHDAY }

/** What is known about the days with one friend. */
data class FriendDays(
    val uid: String,
    val name: String,
    val reunion: String? = null,
    val anniversary: String? = null,
    /** Day and month, see [Birthday]. */
    val birthday: String? = null
) {
    val reunionDay: CalendarDay? get() = CalendarDay.parse(reunion)
    val anniversaryDay: CalendarDay? get() = CalendarDay.parse(anniversary)

    /** Everything that is still to come, the nearest first. */
    fun countdowns(today: Long): List<Countdown> = listOfNotNull(
        reunionDay?.let { Countdown(uid, name, DayKind.REUNION, it.number - today) }?.takeIf { it.daysLeft >= 0 },
        anniversaryDay?.let { start ->
            val next = CalendarDay.nextYearly(start.month, start.day, maxOf(today, start.number + 1))
            Countdown(uid, name, DayKind.ANNIVERSARY, next.number - today, years = next.year - start.year)
        },
        Birthday.parse(birthday)?.let {
            Countdown(uid, name, DayKind.BIRTHDAY, CalendarDay.nextYearly(it.month, it.day, today).number - today)
        }
    ).sortedBy { it.daysLeft }
}

data class Countdown(
    val uid: String,
    val name: String,
    val kind: DayKind,
    val daysLeft: Long,
    /** For an anniversary: which one it is. */
    val years: Int = 0
) {
    val isToday: Boolean get() = daysLeft == 0L

    /** Such as "12 days until you meet". Does not say with whom. */
    fun text(context: Context): String = when (kind) {
        DayKind.REUNION -> if (isToday) context.getString(R.string.days_reunion_today) else left(context, R.plurals.days_to_reunion)
        DayKind.ANNIVERSARY ->
            if (isToday) context.resources.getQuantityString(R.plurals.days_anniversary_today, years, years)
            else left(context, R.plurals.days_to_anniversary)
        DayKind.BIRTHDAY -> if (isToday) context.getString(R.string.days_birthday_today) else left(context, R.plurals.days_to_birthday)
    }

    /** For the widget, next to a picture of the [kind]. A birthday needs the name, whoever else it may be. */
    fun widgetText(context: Context, isShort: Boolean): String {
        if (!isShort && kind != DayKind.BIRTHDAY) return text(context)
        val left = if (isToday) context.getString(R.string.days_today) else left(context, R.plurals.days_left)
        return if (isShort) left else context.getString(R.string.days_of_friend, name.take(WIDGET_NAME), left)
    }

    private fun left(context: Context, plural: Int) =
        context.resources.getQuantityString(plural, daysLeft.toInt(), daysLeft.toInt())

    companion object {
        private const val WIDGET_NAME = 12

        /** Days that come every year are news only this long before. */
        private const val YEARLY_FROM = 30

        /** A reunion counts from the day it is known. */
        fun upcoming(people: List<FriendDays>, today: Long): List<Countdown> =
            people.flatMap { it.countdowns(today) }
                .filter { it.kind == DayKind.REUNION || it.daysLeft <= YEARLY_FROM }
                .sortedBy { it.daysLeft }

        /** The one for the widget: what is today, then the next reunion, then whatever comes first. */
        fun mostImportant(people: List<FriendDays>, today: Long): Countdown? =
            upcoming(people, today).minWithOrNull(compareBy({ !it.isToday }, { it.kind != DayKind.REUNION }, { it.daysLeft }))
    }
}
