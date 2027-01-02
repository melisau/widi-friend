package com.example.pomodoro

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The alarm at the end of a phase, the buttons of the notification, and a restart of the phone. */
class PomodoroReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        when (intent.action) {
            ACTION_PAUSE -> Pomodoro.pause(app)
            ACTION_RESUME -> Pomodoro.resume(app)
            ACTION_STOP -> Pomodoro.stop(app)
            else -> Pomodoro.deliver(app)
        }
    }

    companion object {
        const val ACTION_DUE = "com.example.pomodoro.DUE"
        const val ACTION_PAUSE = "com.example.pomodoro.PAUSE"
        const val ACTION_RESUME = "com.example.pomodoro.RESUME"
        const val ACTION_STOP = "com.example.pomodoro.STOP"

        fun intent(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
            context, 0, Intent(context, PomodoroReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
