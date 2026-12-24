package com.example.model

import java.util.Calendar

/**
 * Night and morning: the character sleeps, then it has just woken up. A mood that the owner chooses
 * during that time goes first, until the night or the morning is over.
 */
object DayRhythm {
    enum class Part(val startHour: Int) { MORNING(7), DAY(10), NIGHT(23) }

    fun partAt(now: Long): Part {
        val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return Part.entries.lastOrNull { hour >= it.startHour } ?: Part.NIGHT
    }

    /** When the current part of the day began. */
    fun startOf(now: Long): Long {
        val part = partAt(now)
        return Calendar.getInstance().apply {
            timeInMillis = now
            // After midnight the night is the one of the day before
            if (get(Calendar.HOUR_OF_DAY) < part.startHour) add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, part.startHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /** What the character shows now, when its owner chose [mood] at [chosenAt]. */
    fun shownMood(mood: PetMood, chosenAt: Long, now: Long): PetMood = when {
        chosenAt >= startOf(now) -> mood
        else -> when (partAt(now)) {
            Part.NIGHT -> PetMood.SLEEPY
            Part.MORNING -> PetMood.WAKING
            Part.DAY -> mood
        }
    }
}
