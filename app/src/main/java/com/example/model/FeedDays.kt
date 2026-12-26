package com.example.model

import android.content.Context
import android.text.format.DateUtils
import com.example.R
import java.util.TimeZone

/** Days since 1970 as the calendar on the wall counts them in [zone]. (java.time needs Android 8.) */
fun dayNumber(millis: Long, zone: TimeZone = TimeZone.getDefault()): Long =
    Math.floorDiv(millis + zone.getOffset(millis), DateUtils.DAY_IN_MILLIS)

/** One without a time was sent just now. */
fun PetInteraction.sentOnDay(now: Long, zone: TimeZone = TimeZone.getDefault()): Long =
    dayNumber(createdAt?.toDate()?.time ?: now, zone)

/** The visits of one [day], newest first. */
data class FeedDay(val day: Long, val visits: List<PetInteraction>) {

    fun label(context: Context, now: Long): String = when (day) {
        dayNumber(now) -> context.getString(R.string.feed_today)
        dayNumber(now) - 1 -> context.getString(R.string.feed_yesterday)
        else -> DateUtils.formatDateTime(
            context,
            visits.firstOrNull()?.createdAt?.toDate()?.time ?: now,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY
        )
    }

    companion object {
        /** [visits] are sorted already. */
        fun of(visits: List<PetInteraction>, now: Long, zone: TimeZone = TimeZone.getDefault()): List<FeedDay> =
            visits.groupBy { it.sentOnDay(now, zone) }.map { (day, ofDay) -> FeedDay(day, ofDay) }
    }
}
