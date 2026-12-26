package com.example.data

import android.content.Context

/**
 * Whom this phone has asked to be friends. A request lies with the other person, where its sender
 * cannot search for it, so deleting the account needs this list.
 */
object SentRequests {
    internal const val PREFS = "sent_requests"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun of(context: Context, userId: String): Set<String> = prefs(context).getStringSet(userId, null).orEmpty().toSet()

    fun remember(context: Context, userId: String, toUid: String) =
        prefs(context).edit().putStringSet(userId, of(context, userId) + toUid).apply()
}
