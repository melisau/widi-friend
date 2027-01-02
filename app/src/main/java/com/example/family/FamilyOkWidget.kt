package com.example.family

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

/** A widget that is nothing but the "I'm fine" button, for those who do not want to look for it in the app. */
class FamilyOkWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_OK) FamilyOk.send(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        manager.updateAppWidget(ids, views(context, FamilyOk.state(context)))

    companion object {
        internal const val ACTION_OK = "com.example.family.OK"

        fun refresh(context: Context, state: OkState) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, FamilyOkWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context, state))
        }

        internal fun views(context: Context, state: OkState) = RemoteViews(context.packageName, R.layout.widget_family_ok).apply {
            setTextViewText(R.id.family_ok_status, status(context, state))
            setOnClickPendingIntent(R.id.family_ok_root, if (state.hasFamily) tell(context) else open(context))
        }

        internal fun status(context: Context, state: OkState): String = when {
            !state.hasFamily -> context.getString(R.string.family_ok_widget_no_family)
            state.step == OkState.Step.SENDING -> context.getString(R.string.family_ok_sending)
            state.step == OkState.Step.FAILED -> context.getString(R.string.family_ok_failed_short)
            // The weekday and not "today", because nobody draws the widget again at midnight
            state.okAt != null -> context.getString(
                R.string.family_ok_widget_told,
                DateUtils.formatDateTime(
                    context, state.okAt,
                    DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY or DateUtils.FORMAT_SHOW_TIME
                )
            )
            else -> context.getString(R.string.family_ok_widget_hint)
        }

        private fun tell(context: Context) = PendingIntent.getBroadcast(
            context, 0, Intent(context, FamilyOkWidget::class.java).setAction(ACTION_OK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        private fun open(context: Context) = PendingIntent.getActivity(
            context, ACTION_OK.hashCode(),
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_FRIENDS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
