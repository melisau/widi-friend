package com.example.data

import android.content.Context

/** Whether a new account still has to see the introduction. Accounts from before never do. */
object Intro {
    internal const val PREFS = "intro"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isPending(context: Context, userId: String): Boolean = prefs(context).getBoolean(userId, false)

    fun setPending(context: Context, userId: String, isPending: Boolean) =
        prefs(context).edit().apply { if (isPending) putBoolean(userId, true) else remove(userId) }.apply()
}
