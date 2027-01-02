package com.example.data

import android.content.Context

/** Remembers whose birthday was celebrated on this phone already, so that it starts by itself only once. */
object Birthdays {
    internal const val PREFS = "birthdays"

    /** True once for each person and [day] (see [com.example.model.dayNumber]). */
    fun claim(context: Context, uid: String, day: Long): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong(uid, -1) == day) return false
        prefs.edit().putLong(uid, day).apply()
        return true
    }
}
