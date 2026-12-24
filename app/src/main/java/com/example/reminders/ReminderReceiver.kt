package com.example.reminders

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri

/** The alarm, the answers "Done" and "Later", and everything that makes Android forget the alarm. */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val id = intent.getStringExtra(EXTRA_ID)
        val pending: PendingResult? = goAsync()
        val finish = { pending?.finish(); Unit }
        when (intent.action) {
            ACTION_DONE -> if (id != null) Reminders.done(app, id, onDrawn = finish) else finish()
            ACTION_LATER -> if (id != null) Reminders.later(app, id, onDrawn = finish) else finish()
            // Restart, update, another time or time zone, or exact alarms were allowed
            else -> Reminders.deliver(app, onDrawn = finish)
        }
    }

    companion object {
        const val ACTION_DUE = "com.example.reminders.DUE"
        const val ACTION_DONE = "com.example.reminders.DONE"
        const val ACTION_LATER = "com.example.reminders.LATER"
        const val EXTRA_ID = "id"

        fun answer(context: Context, action: String, id: String): PendingIntent = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, ReminderReceiver::class.java).setAction(action).setData(Uri.fromParts("reminder", id, null)).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
