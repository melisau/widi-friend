package com.example.visits

import android.content.Context
import com.example.model.InteractionStatus
import com.example.model.PetInteraction
import com.example.notifications.VisitNotificationHelper
import com.example.widget.PawsyWidgetState

/** Remembers up to when visits were announced, so the app, the push and the background check never do it twice. */
object VisitInbox {
    internal const val PREFS = "visit_inbox"
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    /**
     * Brings the newest of [visits] to the widget and the notifications while the app is closed. It
     * stays unseen on the server, so the app plays it when it is opened.
     */
    fun announceNewest(context: Context, userId: String, visits: List<PetInteraction>, now: Long = System.currentTimeMillis()) {
        val visit = newest(context, userId, visits, now) ?: return
        if (!claim(context, visit)) return
        PawsyWidgetState.saveVisit(context, visit, PawsyWidgetState.home(context))
        VisitNotificationHelper.showVisitNotification(context, visit)
    }

    /** The newest visit to [userId] that nobody has seen and that was not announced yet. */
    fun newest(context: Context, userId: String, visits: List<PetInteraction>, now: Long): PetInteraction? {
        val after = announcedUntil(context, userId) ?: (now - DAY_MS)
        return visits
            .filter { it.recipientUid == userId && it.statusEnum == InteractionStatus.SENT && it.sentAt > after }
            .maxByOrNull { it.sentAt }
    }

    /** True for the first caller only. */
    @Synchronized
    fun claim(context: Context, visit: PetInteraction): Boolean {
        val before = announcedUntil(context, visit.recipientUid)
        if (before != null && visit.sentAt <= before) return false
        prefs(context).edit().putLong(visit.recipientUid, visit.sentAt).apply()
        return true
    }

    private val PetInteraction.sentAt: Long get() = createdAt?.toDate()?.time ?: 0L

    private fun announcedUntil(context: Context, userId: String): Long? =
        prefs(context).getLong(userId, -1L).takeIf { it >= 0 }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
