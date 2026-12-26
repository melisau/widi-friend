package com.example.data

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.example.reminders.Reminders
import com.example.visits.VisitInbox
import com.example.weather.LocalWeather
import com.example.widget.PawsyWidgetState

/** What the app keeps on this phone. */
object LocalData {
    /** After the account was deleted: as if the app had just been installed. */
    fun forget(context: Context) {
        Reminders.all(context).forEach { Reminders.remove(context, it.id) }
        LocalWeather.turnOff(context)
        OwnHome.forget(context)
        listOf(OwnMood.PREFS, Intro.PREFS, SentRequests.PREFS, VisitInbox.PREFS)
            .forEach { context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().apply() }
        NotificationManagerCompat.from(context).cancelAll()
        PawsyWidgetState.reset(context)
    }
}
