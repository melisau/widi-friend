package com.example.visits

import android.content.Context
import com.example.model.FriendRequest
import com.example.notifications.RequestNotification

/** Remembers which friend requests were announced, so the push and the background check never do it twice. */
object RequestInbox {
    internal const val PREFS = "request_inbox"
    private const val MAX_AT_ONCE = 3

    /** Brings up the [requests] to [userId] that are new on this phone, the latest ones only. */
    fun announce(context: Context, userId: String, requests: List<FriendRequest>) {
        remember(context, userId, requests)
            .sortedByDescending { it.sentAt }
            .take(MAX_AT_ONCE)
            .forEach { RequestNotification.show(context, it) }
    }

    /** The owner has [requests] in front of them. */
    fun seen(context: Context, userId: String, requests: List<FriendRequest>) {
        remember(context, userId, requests)
        requests.forEach { RequestNotification.cancel(context, it.fromUid) }
    }

    /** Returns those that were not remembered yet. */
    @Synchronized
    private fun remember(context: Context, userId: String, requests: List<FriendRequest>): List<FriendRequest> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val known = prefs.getStringSet(userId, null).orEmpty()
        val new = requests.filter { it.key !in known }
        if (new.isNotEmpty()) prefs.edit().putStringSet(userId, known + new.map { it.key }).apply()
        return new
    }

    private val FriendRequest.sentAt: Long get() = createdAt?.toDate()?.time ?: 0L

    /** Somebody who was declined can ask again. */
    private val FriendRequest.key: String get() = "$fromUid@$sentAt"
}
