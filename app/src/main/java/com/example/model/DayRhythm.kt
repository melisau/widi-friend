package com.example.model

import java.util.Calendar
import java.util.TimeZone

/**
 * Night and morning: the character sleeps, then it has just woken up. A mood that the owner chooses
 * during that time goes first, until the night or the morning is over.
 */
object DayRhythm {
    enum class Part(val startHour: Int) { MORNING(7), DAY(10), NIGHT(23) }

    fun partAt(now: Long, zone: TimeZone = TimeZone.getDefault()): Part {
        val hour = Calendar.getInstance(zone).apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return Part.entries.lastOrNull { hour >= it.startHour } ?: Part.NIGHT
    }

    /** When the current part of the day began. */
    fun startOf(now: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val part = partAt(now, zone)
        return Calendar.getInstance(zone).apply {
            timeInMillis = now
            // After midnight the night is the one of the day before
            if (get(Calendar.HOUR_OF_DAY) < part.startHour) add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, part.startHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /** What the character shows now, when its owner chose [mood] at [chosenAt]. [zone] is where the owner is. */
    fun shownMood(mood: PetMood, chosenAt: Long, now: Long, zone: TimeZone = TimeZone.getDefault()): PetMood = when {
        chosenAt >= startOf(now, zone) -> mood
        else -> when (partAt(now, zone)) {
            Part.NIGHT -> PetMood.SLEEPY
            Part.MORNING -> PetMood.WAKING
            Part.DAY -> mood
        }
    }
}
