package com.example.model

import android.content.Context
import android.text.format.DateUtils
import java.util.Calendar
import java.util.TimeZone

/** Day and month only: nobody has to tell how old they are. */
data class Birthday(val month: Int, val day: Int) {
    /** As it is stored, and as firestore.rules expects it. */
    fun encode(): String = "%02d-%02d".format(java.util.Locale.ROOT, month, day)

    /** On the calendar of this phone. The 29th of February is the 28th in the other years. */
    fun isOn(now: Long, zone: TimeZone = TimeZone.getDefault()): Boolean {
        val today = Calendar.getInstance(zone).apply { timeInMillis = now }
        val lastDay = today.getActualMaximum(Calendar.DAY_OF_MONTH)
        return today.get(Calendar.MONTH) + 1 == month && today.get(Calendar.DAY_OF_MONTH) == day.coerceAtMost(lastDay)
    }

    fun label(context: Context): String {
        val date = Calendar.getInstance().apply {
            clear()
            set(LEAP_YEAR, month - 1, day, 12, 0)
        }
        return DateUtils.formatDateTime(context, date.timeInMillis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR)
    }

    companion object {
        private const val LEAP_YEAR = 2024

        fun daysIn(month: Int): Int = when (month) {
            2 -> 29
            4, 6, 9, 11 -> 30
            else -> 31
        }

        /** Null for anything that is not a day. */
        fun parse(raw: String?): Birthday? {
            val (month, day) = raw?.split("-")?.takeIf { it.size == 2 }?.map { it.toIntOrNull() ?: return null } ?: return null
            return if (month in 1..12 && day in 1..daysIn(month)) Birthday(month, day) else null
        }
    }
}
