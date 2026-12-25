package com.example.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.widget.PawsyWidgetState

internal object ReminderNotification {
    private const val CHANNEL_ID = "reminders"
    private const val TAG = "reminder"

    fun isAllowed(context: Context) = NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun show(context: Context, reminder: Reminder) {
        if (!isAllowed(context)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.reminder_channel_name), NotificationManager.IMPORTANCE_HIGH)
            channel.description = context.getString(R.string.reminder_channel_description)
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        fun builder(title: String) = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
        val name = PawsyWidgetState.home(context)?.name ?: context.getString(R.string.app_name)
        val notification = builder(reminder.message(context))
            .setContentText(context.getString(R.string.reminder_from, name))
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.reminder_done), ReminderReceiver.answer(context, ReminderReceiver.ACTION_DONE, reminder.id))
            .addAction(0, context.getString(R.string.reminder_later), ReminderReceiver.answer(context, ReminderReceiver.ACTION_LATER, reminder.id))
            // A medicine is nobody else's business on a locked screen
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(builder(context.getString(R.string.reminder_private, name)).build())
            .build()
        try {
            NotificationManagerCompat.from(context).notify(TAG, reminder.id.hashCode(), notification)
        } catch (_: SecurityException) {
            // The permission was just taken away; the widget still shows it
        }
    }

    fun cancel(context: Context, id: String) = NotificationManagerCompat.from(context).cancel(TAG, id.hashCode())
}
