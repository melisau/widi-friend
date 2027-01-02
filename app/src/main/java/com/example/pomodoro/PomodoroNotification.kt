package com.example.pomodoro

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.format.DateUtils
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.model.HeldProp
import com.example.notifications.CharacterCard
import com.example.notifications.PopupChannel
import com.example.reminders.ReminderNotification
import com.example.reminders.ReminderVoice
import com.example.reminders.ScreenTap

/** A quiet countdown while a pomodoro runs, and the character that knocks when a phase is over. */
internal object PomodoroNotification {
    private const val TAG = "pomodoro"
    private const val RUNNING_ID = 1
    private const val NEWS_ID = 2
    private const val RUNNING_CHANNEL = "pomodoro_running"

    private val news = PopupChannel(
        id = "pomodoro_knock",
        nameRes = R.string.pomodoro_channel_name,
        descriptionRes = R.string.pomodoro_channel_description,
        sound = R.raw.notify_knock,
        vibration = ScreenTap.VIBRATION
    )

    /** For owners who switched the sound of the knock off. */
    private val quietNews = PopupChannel(
        id = "pomodoro_quiet",
        nameRes = R.string.pomodoro_quiet_channel_name,
        descriptionRes = R.string.pomodoro_channel_description,
        sound = null,
        vibration = ScreenTap.VIBRATION,
        twin = news
    )

    /** What begins now, or with null that everything is done. */
    private fun title(context: Context, next: PomodoroSession?): String = context.getString(
        when (next?.phase) {
            PomodoroPhase.FOCUS -> R.string.pomodoro_news_focus
            PomodoroPhase.BREAK -> R.string.pomodoro_news_break
            PomodoroPhase.LONG_BREAK -> R.string.pomodoro_news_long_break
            null -> R.string.pomodoro_news_done
        }
    )

    private fun line(context: Context, next: PomodoroSession?): String = when (next?.phase) {
        PomodoroPhase.FOCUS -> context.getString(R.string.pomodoro_line_focus, next.plan.focus)
        PomodoroPhase.BREAK -> context.getString(R.string.pomodoro_line_break, next.plan.shortBreak)
        PomodoroPhase.LONG_BREAK -> context.getString(R.string.pomodoro_line_break, next.plan.longBreak)
        null -> context.getString(R.string.pomodoro_line_done)
    }

    fun spoken(context: Context, next: PomodoroSession?) = "${title(context, next)} ${line(context, next)}"

    fun announce(context: Context, next: PomodoroSession?) {
        val isWork = next?.phase == PomodoroPhase.FOCUS
        val card = ReminderNotification.ownCharacterSays(
            context, title(context, next), line(context, next),
            color = if (isWork) CharacterCard.PLUM else CharacterCard.MINT,
            prop = if (isWork) HeldProp.CLOCK else HeldProp.TEA
        )
        val channel = ReminderVoice.channelFor(context, ReminderVoice.Topic.POMODORO, spoken(context, next), news, quietNews)
        notify(
            context, NEWS_ID,
            card.builder(context, channel)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setContentIntent(openApp(context))
                .setAutoCancel(true)
                .setTimeoutAfter(next?.length ?: DateUtils.HOUR_IN_MILLIS)
                .build()
        )
    }

    fun cancelNews(context: Context) = NotificationManagerCompat.from(context).cancel(TAG, NEWS_ID)

    fun showRunning(context: Context, session: PomodoroSession?, now: Long) {
        if (session == null) {
            NotificationManagerCompat.from(context).cancel(TAG, RUNNING_ID)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                RUNNING_CHANNEL, context.getString(R.string.pomodoro_running_channel_name), NotificationManager.IMPORTANCE_LOW
            )
            channel.setShowBadge(false)
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
        val builder = NotificationCompat.Builder(context, RUNNING_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentTitle(context.getString(session.phase.labelRes))
            .setColor(CharacterCard.CORAL)
            .setContentIntent(openApp(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        val round = context.getString(R.string.pomodoro_round, session.round, session.plan.rounds)
        if (session.isPaused) {
            val left = DateUtils.formatElapsedTime(session.left(now) / 1000)
            builder.setContentText(context.getString(R.string.pomodoro_paused, left)).setShowWhen(false)
                .addAction(0, context.getString(R.string.pomodoro_resume), PomodoroReceiver.intent(context, PomodoroReceiver.ACTION_RESUME))
        } else {
            // Android counts down by itself
            builder.setContentText(round).setWhen(session.endsAt).setShowWhen(true)
                .setUsesChronometer(true).setChronometerCountDown(true)
                .addAction(0, context.getString(R.string.pomodoro_pause), PomodoroReceiver.intent(context, PomodoroReceiver.ACTION_PAUSE))
        }
        builder.addAction(0, context.getString(R.string.pomodoro_stop), PomodoroReceiver.intent(context, PomodoroReceiver.ACTION_STOP))
        notify(context, RUNNING_ID, builder.build())
    }

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun notify(context: Context, id: Int, notification: Notification) {
        if (!ReminderNotification.isAllowed(context)) return
        try {
            NotificationManagerCompat.from(context).notify(TAG, id, notification)
        } catch (_: SecurityException) {
            // The permission was just taken away; the app still shows it
        }
    }
}
