package com.example.pomodoro

import android.app.AlarmManager
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.annotation.StringRes
import com.example.R
import com.example.reminders.ReminderVoice
import com.example.reminders.Reminders
import com.example.widget.PawsyWidgetProvider

enum class PomodoroPhase(@StringRes val labelRes: Int) {
    FOCUS(R.string.pomodoro_focus),
    BREAK(R.string.pomodoro_break),
    LONG_BREAK(R.string.pomodoro_long_break)
}

/** How long everything takes, in minutes; the owner chooses it. */
data class PomodoroPlan(val focus: Int = 25, val shortBreak: Int = 5, val longBreak: Int = 15, val rounds: Int = 4) {
    fun minutes(phase: PomodoroPhase) = when (phase) {
        PomodoroPhase.FOCUS -> focus
        PomodoroPhase.BREAK -> shortBreak
        PomodoroPhase.LONG_BREAK -> longBreak
    }

    fun within() = PomodoroPlan(focus.coerceIn(FOCUS), shortBreak.coerceIn(SHORT_BREAK), longBreak.coerceIn(LONG_BREAK), rounds.coerceIn(ROUNDS))

    companion object {
        val FOCUS = 5..120
        val SHORT_BREAK = 1..30
        val LONG_BREAK = 5..60
        val ROUNDS = 1..8
    }
}

/** A running pomodoro, in the [round]th round. [pausedLeft] is the rest of the time while it is paused. */
data class PomodoroSession(
    val plan: PomodoroPlan,
    val phase: PomodoroPhase,
    val round: Int,
    val endsAt: Long,
    val pausedLeft: Long? = null
) {
    val isPaused get() = pausedLeft != null
    val length get() = plan.minutes(phase) * MINUTE_MS

    fun left(now: Long): Long = (pausedLeft ?: (endsAt - now)).coerceIn(0, length)

    /** Work and breaks take turns, after the last round comes the long break, and then it is over. */
    fun next(now: Long): PomodoroSession? = when (phase) {
        PomodoroPhase.FOCUS -> of(plan, if (round < plan.rounds) PomodoroPhase.BREAK else PomodoroPhase.LONG_BREAK, round, now)
        PomodoroPhase.BREAK -> of(plan, PomodoroPhase.FOCUS, round + 1, now)
        PomodoroPhase.LONG_BREAK -> null
    }

    companion object {
        const val MINUTE_MS = 60_000L

        fun of(plan: PomodoroPlan, phase: PomodoroPhase, round: Int, now: Long) =
            PomodoroSession(plan, phase, round, now + plan.minutes(phase) * MINUTE_MS)
    }
}

/** The pomodoro of this phone. Nothing runs in between: an alarm comes when a phase ends. */
object Pomodoro {
    private const val PREFS = "pomodoro"
    private const val KEY_FOCUS = "focus"
    private const val KEY_SHORT = "short_break"
    private const val KEY_LONG = "long_break"
    private const val KEY_ROUNDS = "rounds"
    private const val KEY_PHASE = "phase"
    private const val KEY_ROUND = "round"
    private const val KEY_ENDS = "ends_at"
    private const val KEY_LEFT = "paused_left"

    /** When the phone was off for longer than this, nobody is working along any more. */
    private const val LATEST_MS = 30 * 60_000L

    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun plan(context: Context): PomodoroPlan = prefs(context).run {
        val usual = PomodoroPlan()
        PomodoroPlan(
            getInt(KEY_FOCUS, usual.focus), getInt(KEY_SHORT, usual.shortBreak),
            getInt(KEY_LONG, usual.longBreak), getInt(KEY_ROUNDS, usual.rounds)
        ).within()
    }

    fun session(context: Context): PomodoroSession? = prefs(context).run {
        val phase = PomodoroPhase.entries.firstOrNull { it.name == getString(KEY_PHASE, null) } ?: return null
        PomodoroSession(
            plan(context), phase, getInt(KEY_ROUND, 1), getLong(KEY_ENDS, 0),
            if (contains(KEY_LEFT)) getLong(KEY_LEFT, 0) else null
        )
    }

    @Synchronized
    fun start(context: Context, plan: PomodoroPlan, now: Long = System.currentTimeMillis()) {
        val chosen = plan.within()
        prefs(context).edit()
            .putInt(KEY_FOCUS, chosen.focus).putInt(KEY_SHORT, chosen.shortBreak)
            .putInt(KEY_LONG, chosen.longBreak).putInt(KEY_ROUNDS, chosen.rounds)
            .apply()
        PomodoroNotification.cancelNews(context)
        settle(context, PomodoroSession.of(chosen, PomodoroPhase.FOCUS, 1, now), now)
        ReminderVoice.prepare(context)
    }

    @Synchronized
    fun pause(context: Context, now: Long = System.currentTimeMillis()) {
        val session = session(context)?.takeIf { !it.isPaused } ?: return
        settle(context, session.copy(pausedLeft = session.left(now)), now)
    }

    @Synchronized
    fun resume(context: Context, now: Long = System.currentTimeMillis()) {
        val left = session(context)?.pausedLeft ?: return
        settle(context, session(context)?.copy(endsAt = now + left, pausedLeft = null), now)
    }

    /** On to the next phase before the time is over. */
    @Synchronized
    fun skip(context: Context, now: Long = System.currentTimeMillis()) {
        PomodoroNotification.cancelNews(context)
        settle(context, session(context)?.next(now), now)
    }

    @Synchronized
    fun stop(context: Context) {
        PomodoroNotification.cancelNews(context)
        settle(context, null, 0)
    }

    fun forget(context: Context) {
        stop(context)
        prefs(context).edit().clear().apply()
    }

    /** Begins the next phase if the time has come; otherwise only sets the alarm again. */
    @Synchronized
    fun deliver(context: Context, now: Long = System.currentTimeMillis()) {
        val session = session(context) ?: return
        if (session.isPaused) return
        when {
            // The clock was set back: no phase takes longer than it should
            session.endsAt - now > session.length -> settle(context, session.copy(endsAt = now + session.length), now)
            session.endsAt > now -> settle(context, session, now)
            now - session.endsAt > LATEST_MS -> settle(context, null, now)
            else -> {
                val next = session.next(now)
                settle(context, next, now)
                PomodoroNotification.announce(context, next)
            }
        }
    }

    /** What the character says during a whole pomodoro, as long as one is running. */
    fun sentences(context: Context): List<String> {
        val plan = session(context)?.plan ?: return emptyList()
        return (PomodoroPhase.entries.map { PomodoroSession.of(plan, it, 2, 0) } + null)
            .map { PomodoroNotification.spoken(context, it) }
    }

    private fun settle(context: Context, session: PomodoroSession?, now: Long) {
        val isNew = session(context) != session
        prefs(context).edit().apply {
            if (session == null) remove(KEY_PHASE) else putString(KEY_PHASE, session.phase.name)
                .putInt(KEY_ROUND, session.round).putLong(KEY_ENDS, session.endsAt)
            val left = session?.pausedLeft
            if (left == null) remove(KEY_LEFT) else putLong(KEY_LEFT, left)
        }.apply()
        schedule(context, session?.takeIf { !it.isPaused }?.endsAt)
        PomodoroNotification.showRunning(context, session, now)
        if (isNew) PawsyWidgetProvider.updatePomodoro(context)
    }

    /** Apart from the alarm of the reminders, which only [Reminders] sets. */
    private fun schedule(context: Context, moment: Long?) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val alarm = PomodoroReceiver.intent(context, PomodoroReceiver.ACTION_DUE)
        if (moment == null) {
            manager.cancel(alarm)
            return
        }
        if (Reminders.isPunctual(context)) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, moment, alarm)
                return
            } catch (e: SecurityException) {
                Log.w("Pomodoro", "Exact alarms were just switched off", e)
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, moment, alarm)
    }
}
