package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateUtils
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.audio.KnockSoundPlayer
import com.example.data.DaysTogether
import com.example.data.LovedOne
import com.example.data.LovedOnes
import com.example.model.AvatarStyle
import com.example.model.Company
import com.example.model.DayKind
import com.example.model.DayRhythm
import com.example.model.DualSceneRenderer
import com.example.model.HeldProp
import com.example.model.HomeScene
import com.example.model.IdleActivity
import com.example.model.IdleLife
import com.example.model.MoodEffects
import com.example.model.Pet3DRenderer
import com.example.model.PetInteraction
import com.example.model.PetMood
import com.example.model.PetPoseState
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.RoomLayout
import com.example.model.Seat
import com.example.model.VisitTexts
import com.example.model.WeatherEffect
import com.example.model.WeatherOverlayRenderer
import com.example.model.labelRes
import com.example.model.status
import com.example.pomodoro.Pomodoro
import com.example.pomodoro.PomodoroPhase
import com.example.reminders.Reminder
import com.example.reminders.ReminderReceiver
import com.example.reminders.Reminders
import com.example.visits.VisitChecks
import com.example.visits.VisitReplies
import com.example.weather.LocalWeather
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object PawsyWidgetState {
    private const val PREFS_NAME = "pawsy_widget_prefs"
    private const val KEY_TITLE = "widget_title"
    private const val KEY_MESSAGE = "widget_message"
    private const val KEY_BADGE = "widget_badge"
    private const val KEY_SPECIES = "widget_species"
    private const val KEY_AVATAR_STYLE = "widget_avatar_style"
    private const val KEY_REACTION = "widget_reaction"
    private const val KEY_DUAL_SCENE = "widget_dual_scene"
    private const val KEY_COMPANION_SPECIES = "widget_companion_species"
    private const val KEY_COMPANION_STYLE = "widget_companion_style"
    private const val KEY_MOOD = "widget_mood"
    private const val KEY_VISITOR_MOOD = "widget_visitor_mood"
    private const val KEY_WEATHER_EFFECT = "widget_weather_effect"
    private const val KEY_TAPS = "widget_taps"
    private const val KEY_RESTING = "widget_resting"
    private const val KEY_NEW_MOOD = "widget_new_mood"
    private const val KEY_HOME_TITLE = "widget_home_title"
    private const val KEY_HOME_SPECIES = "widget_home_species"
    private const val KEY_HOME_STYLE = "widget_home_style"
    private const val KEY_HOME_MOOD = "widget_home_mood"
    private const val KEY_VISIT_SEEN = "widget_visit_seen"
    private const val KEY_MOOD_AT = "widget_mood_at"
    private const val KEY_TAPPED_AT = "widget_tapped_at"
    private const val KEY_VISIT_OVER = "widget_visit_over"
    private const val KEY_OWN_IS_VISITOR = "widget_own_is_visitor"
    private const val KEY_VISIT_ID = "widget_visit_id"
    private const val KEY_VISITOR_UID = "widget_visitor_uid"
    private const val KEY_VISITOR_NAME = "widget_visitor_name"
    private const val KEY_VISITED_UID = "widget_visited_uid"

    /** A visitor leaves this long after the owner had the screen on. */
    private const val VISIT_MS = 60 * 60 * 1000L

    const val ACTION_WIDGET_REACT = "com.example.widget.ACTION_WIDGET_REACT"
    const val EXTRA_REACTION_TYPE = "extra_reaction_type"

    /** The character was touched, not a button. */
    const val EXTRA_FROM_PICTURE = "extra_from_picture"

    const val MODE_WAVE = "WAVE"
    const val MODE_KISS = "KISS"
    const val MODE_KNOCK = "KNOCK"
    const val MODE_ANGRY = "ANGRY"
    const val MODE_WALK = "WALK"
    const val MODE_TURN = "TURN"
    const val MODE_REST = "REST"
    const val MODE_SLEEP = "SLEEP"
    const val MODE_CLEAN = "CLEAN"

    fun saveAndRefresh(
        context: Context,
        title: String,
        message: String,
        badge: String,
        species: PetSpecies,
        avatarStyle: AvatarStyle? = null,
        reactionType: ReactionType?,
        isDualScene: Boolean = false,
        companionSpecies: PetSpecies? = null,
        companionStyle: AvatarStyle? = null,
        mood: PetMood? = null,
        visitorMood: PetMood? = null,
        /** The owner has just picked [mood], maybe the same one again to wake the pet up. */
        chosenNow: Boolean = false,
        /** The owner's character is away on a visit, so it is [species] and stands on the left. */
        ownIsVisitor: Boolean = false,
        /** Who came, if the widget shows a visit that a friend has sent. */
        visitor: Visitor? = null
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val before = read(context)
        val encodedStyle = (avatarStyle ?: AvatarStyle.defaultFor(species)).encode()
        val encodedCompanionStyle = companionSpecies?.let {
            (companionStyle ?: AvatarStyle.defaultFor(it)).encode()
        } ?: ""
        val edit = prefs.edit()
        val now = System.currentTimeMillis()
        val otherMood = before.mood != mood
        if (chosenNow || (otherMood && before.mood != null)) edit.putLong(KEY_MOOD_AT, now)
        if (reactionType == null && !isDualScene) {
            edit.putString(KEY_HOME_TITLE, title)
                .putString(KEY_HOME_SPECIES, species.name)
                .putString(KEY_HOME_STYLE, encodedStyle)
                .putString(KEY_HOME_MOOD, mood?.name ?: "")
        }
        edit.putLong(KEY_VISIT_SEEN, 0L)
            .putBoolean(KEY_VISIT_OVER, false)
            .putBoolean(KEY_OWN_IS_VISITOR, ownIsVisitor)
            .putString(KEY_VISIT_ID, visitor?.visitId ?: "")
            .putString(KEY_VISITOR_UID, visitor?.uid ?: "")
            .putString(KEY_VISITOR_NAME, visitor?.petName ?: "")
            .putString(KEY_VISITED_UID, visitor?.ownUid ?: "")
            .putString(KEY_TITLE, title)
            .putString(KEY_MESSAGE, message)
            .putString(KEY_BADGE, badge)
            .putString(KEY_SPECIES, species.name)
            .putString(KEY_AVATAR_STYLE, encodedStyle)
            .putString(KEY_REACTION, reactionType?.name ?: "")
            .putBoolean(KEY_DUAL_SCENE, isDualScene)
            .putString(KEY_COMPANION_SPECIES, companionSpecies?.name ?: "")
            .putString(KEY_COMPANION_STYLE, encodedCompanionStyle)
            .putString(KEY_MOOD, mood?.name ?: "")
            .putString(KEY_VISITOR_MOOD, visitorMood?.name ?: "")
            .putString(KEY_NEW_MOOD, if (otherMood || chosenNow) moodMoment(now, before.taps) else before.newMood)
            // A new mood gets the pet up again.
            .putString(KEY_RESTING, before.resting?.takeIf { !otherMood && !chosenNow }?.name ?: "")
            .apply()
        // Firestore streams often re-emit the same profile; don't redraw the widget for nothing.
        if (read(context) != before) refreshAll(context)
    }

    /** The friend [uid] sent the visit [visitId] to the account [ownUid]. */
    data class Visitor(val visitId: String, val uid: String, val petName: String, val ownUid: String)

    private fun visitor(prefs: SharedPreferences): Visitor? {
        fun saved(key: String) = prefs.getString(key, "").orEmpty()
        return Visitor(saved(KEY_VISIT_ID), saved(KEY_VISITOR_UID), saved(KEY_VISITOR_NAME), saved(KEY_VISITED_UID))
            .takeIf { it.visitId.isNotBlank() && it.uid.isNotBlank() && it.ownUid.isNotBlank() }
    }

    /** The owner's character, also while a visitor is there. */
    data class Home(val name: String, val species: PetSpecies, val style: AvatarStyle, val mood: PetMood?)

    fun home(context: Context): Home? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val name = prefs.getString(KEY_HOME_TITLE, null)
        if (name == null) {
            // Saved by a version before 0.0.0.11
            val now = read(context)
            return if (now.isVisit || now.reactionType != null || now.mood == null) null
            else Home(now.title, now.species, now.avatarStyle, now.mood)
        }
        val species = PetSpecies.fromRaw(prefs.getString(KEY_HOME_SPECIES, null))
        val mood = prefs.getString(KEY_HOME_MOOD, "")?.takeIf { it.isNotBlank() }?.let { PetMood.fromRaw(it) }
        return Home(name, species, AvatarStyle.decode(prefs.getString(KEY_HOME_STYLE, null), species), mood)
    }

    /** A friend's character arrives; [host] is the owner's one. */
    fun saveVisit(context: Context, visit: PetInteraction, host: Home?) {
        val type = visit.typeEnum
        val home = host ?: home(context)
        saveAndRefresh(
            context = context,
            title = context.getString(R.string.widget_visit_arrived, visit.senderPetName),
            message = "${visit.senderPetName}: ${VisitTexts.shown(context, type, visit.note)}",
            badge = type.label.uppercase(),
            species = visit.senderSpeciesEnum,
            avatarStyle = visit.senderAvatarStyleObj,
            reactionType = type,
            isDualScene = home != null,
            companionSpecies = home?.species,
            companionStyle = home?.style,
            mood = home?.mood,
            visitorMood = visit.senderMoodEnum,
            visitor = Visitor(visit.id, visit.senderUid, visit.senderPetName, visit.recipientUid)
        )
    }

    /**
     * Called now and then while a visitor is there. The time counts from the first moment with the
     * screen on, so a visit in the night is still there in the morning. After the first quarter of
     * an hour the two have finished what the visit was about and just stay together.
     */
    fun endVisitWhenDue(context: Context, screenOn: Boolean, now: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val seen = prefs.getLong(KEY_VISIT_SEEN, 0L)
        if (seen == 0L) {
            if (screenOn) prefs.edit().putLong(KEY_VISIT_SEEN, now).apply()
            return
        }
        prefs.edit().putBoolean(KEY_VISIT_OVER, true).apply()
        // Not before the owner's character is known
        val home = home(context) ?: return
        if (now - seen < VISIT_MS) return
        saveAndRefresh(
            context = context,
            title = home.name,
            message = home.mood?.status(context, home.name) ?: home.name,
            badge = home.mood?.label?.uppercase() ?: "",
            species = home.species,
            avatarStyle = home.style,
            reactionType = null,
            mood = home.mood
        )
    }

    /** Changes with the next quarter of an hour and with the next tap. */
    private fun moodMoment(now: Long, taps: Int) = "${now / IdleLife.SLOT_MS}/$taps"

    /** Everything that [read] depends on. */
    fun stores(context: Context): List<SharedPreferences> =
        listOf(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE), LocalWeather.prefs(context), Reminders.prefs(context), LovedOnes.prefs(context))

    fun read(context: Context): WidgetSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val species = PetSpecies.fromRaw(prefs.getString(KEY_SPECIES, PetSpecies.GIRL.name))
        val rawStyle = prefs.getString(KEY_AVATAR_STYLE, null)
        val rawCompSpecies = prefs.getString(KEY_COMPANION_SPECIES, "")?.takeIf { it.isNotBlank() }
        val compSpecies = rawCompSpecies?.let { PetSpecies.fromRaw(it) }
        val compStyle = compSpecies?.let {
            AvatarStyle.decode(prefs.getString(KEY_COMPANION_STYLE, null), it)
        }
        val mood = prefs.getString(KEY_MOOD, "")?.takeIf { it.isNotBlank() }?.let { PetMood.fromRaw(it) }
        val visitorMood = prefs.getString(KEY_VISITOR_MOOD, "")?.takeIf { it.isNotBlank() }?.let { PetMood.fromRaw(it) }
        val localWeather = LocalWeather.isOn(context)
        val weatherEffect = if (localWeather) LocalWeather.effect(context) else WeatherEffect.fromRaw(prefs.getString(KEY_WEATHER_EFFECT, WeatherEffect.NONE.name))
        return WidgetSnapshot(
            title = prefs.getString(KEY_TITLE, species.defaultName) ?: species.defaultName,
            message = prefs.getString(KEY_MESSAGE, null) ?: context.getString(R.string.widget_start),
            badge = prefs.getString(KEY_BADGE, "READY") ?: "READY",
            species = species,
            avatarStyle = AvatarStyle.decode(rawStyle, species),
            reactionType = prefs.getString(KEY_REACTION, "")?.takeIf { it.isNotBlank() }?.let { ReactionType.fromRaw(it) },
            isDualScene = prefs.getBoolean(KEY_DUAL_SCENE, false),
            companionSpecies = compSpecies,
            companionStyle = compStyle,
            mood = mood,
            visitorMood = visitorMood,
            weatherEffect = weatherEffect,
            localWeather = localWeather,
            taps = prefs.getInt(KEY_TAPS, 0),
            resting = prefs.getString(KEY_RESTING, "")?.let { name -> IdleActivity.entries.firstOrNull { it.name == name } },
            newMood = prefs.getString(KEY_NEW_MOOD, "") ?: "",
            moodAt = prefs.getLong(KEY_MOOD_AT, 0L),
            tappedAt = prefs.getLong(KEY_TAPPED_AT, 0L),
            visitOver = prefs.getBoolean(KEY_VISIT_OVER, false),
            ownIsVisitor = prefs.getBoolean(KEY_OWN_IS_VISITOR, false),
            homeName = prefs.getString(KEY_HOME_TITLE, null),
            visitor = visitor(prefs),
            reminder = Reminders.current(context),
            lovedOne = LovedOnes.current(context)
        )
    }

    /** Chosen by hand, so the weather outside does not matter any more. */
    fun setWeatherEffect(context: Context, effect: WeatherEffect) {
        val before = read(context)
        LocalWeather.turnOff(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_WEATHER_EFFECT, effect.name).apply()
        if (before.weatherEffect != effect) refreshAll(context)
    }

    /**
     * Keeps the label of the last tap; the pet settles into something new that fits its mood. A
     * visitor stays, with its note, but the thing that the visit was about is over.
     */
    internal fun saveTap(context: Context, message: String, resting: IdleActivity? = null) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val edit = prefs.edit()
        if (read(context).isVisit) edit.putBoolean(KEY_VISIT_OVER, true)
        else edit.putString(KEY_MESSAGE, message).putString(KEY_REACTION, "")
        edit
            .putString(KEY_RESTING, resting?.name ?: "")
            .putLong(KEY_TAPPED_AT, System.currentTimeMillis())
            .putInt(KEY_TAPS, prefs.getInt(KEY_TAPS, 0) + 1)
            .apply()
    }

    /** After a reminder was answered with "Done"; the caller refreshes the widget. */
    fun praise(context: Context) {
        val now = read(context)
        if (now.isVisit) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_MESSAGE, context.getString(R.string.widget_well_done, now.ownName(context)))
            .putLong(KEY_TAPPED_AT, System.currentTimeMillis())
            .apply()
    }

    /** The widget as it was before anybody signed in. */
    fun reset(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        refreshAll(context)
    }

    fun refreshAll(context: Context, onDone: () -> Unit = {}) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, PawsyWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isNotEmpty()) {
            PawsyWidgetProvider.cancelAnimation()
            PawsyWidgetProvider.updateWidgets(context, manager, ids, onDone)
        } else {
            onDone()
        }
    }

    fun requestPinWidget(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, PawsyWidgetProvider::class.java)
        val successIntent = PendingIntent.getActivity(
            context,
            901,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return manager.requestPinAppWidget(provider, null, successIntent)
    }

    data class WidgetSnapshot(
        val title: String,
        val message: String,
        val badge: String,
        val species: PetSpecies,
        val avatarStyle: AvatarStyle,
        val reactionType: ReactionType?,
        val isDualScene: Boolean = false,
        val companionSpecies: PetSpecies? = null,
        val companionStyle: AvatarStyle? = null,
        val mood: PetMood? = null,
        val visitorMood: PetMood? = null,
        val weatherEffect: WeatherEffect = WeatherEffect.NONE,
        /** [weatherEffect] is the weather outside, see [LocalWeather]. */
        val localWeather: Boolean = false,
        /** Number of taps so far; every tap changes what the pet does afterwards. */
        val taps: Int = 0,
        /** Set by the Rest and Sleep buttons, until another button is tapped. */
        val resting: IdleActivity? = null,
        /** The moment when the mood was chosen, see [moodMoment]. */
        val newMood: String = "",
        /** When the owner chose the mood, and when a button of the widget was tapped. */
        val moodAt: Long = 0L,
        val tappedAt: Long = 0L,
        /** The visitor is still there, but the gift or the greeting is done with. */
        val visitOver: Boolean = false,
        val ownIsVisitor: Boolean = false,
        val homeName: String? = null,
        val visitor: Visitor? = null,
        /** What the character has to say now, until the owner answers. */
        val reminder: Reminder? = null,
        /** Always there, next to the own character. */
        val lovedOne: LovedOne? = null
    ) {
        /**
         * Who stands next to the stage. During a visit there is no room for a third one on a small
         * widget, and nobody is there twice: who visits, or is visited, is on the stage.
         */
        fun beside(compact: Boolean): LovedOne? =
            lovedOne?.takeUnless { isVisit && (compact || ownIsVisitor || visitor?.uid == it.uid) }

        /** Name of the owner's character, also while [title] speaks of a visitor. */
        fun ownName(context: Context): String =
            if (isDualScene) homeName ?: context.getString(R.string.widget_your_friend) else title

        /**
         * The same with the hour of the day in mind, see [DayRhythm]: this is what gets drawn. Rest
         * and Sleep end with the night or the morning too.
         */
        fun at(now: Long): WidgetSnapshot {
            if (reminder != null) {
                // Nobody can remind somebody in their sleep
                val awake = if (isVisit) mood else DayRhythm.shownMood(mood ?: PetMood.HAPPY, moodAt, now)
                    .takeIf { mood != null && it != PetMood.SLEEPY && it != PetMood.WAKING }
                return copy(mood = awake, reactionType = reactionType.takeIf { isVisit })
            }
            if (mood == null || isVisit || reactionType != null) return this
            val start = DayRhythm.startOf(now)
            val shown = DayRhythm.shownMood(mood, moodAt, now)
            val current = copy(mood = shown, resting = resting?.takeIf { tappedAt >= start })
            if (shown == mood) return current
            return current.copy(
                newMood = if (now - start < IdleLife.SLOT_MS) moodMoment(now, taps) else newMood
            )
        }

        /** The text for the widget at [now], in the language of the phone. */
        fun message(context: Context, now: Long): String {
            if (reminder != null) return "${ownName(context)}: ${reminder.message(context)}"
            val shown = at(now).mood
            // The label of a tap stays for a moment
            if (shown == null || shown == mood || now - tappedAt in 0 until IdleLife.SLOT_MS) return message
            return if (shown == PetMood.SLEEPY) context.getString(R.string.widget_sleeping, title) else shown.status(context, title)
        }

        /** What the pet does while nobody touches it. A mood starts with what is most typical for it. */
        fun activity(now: Long): IdleActivity = at(now).run {
            if (reminder != null) IdleActivity.STAND
            else if (isVisit) resting?.takeIf { visitOver } ?: IdleActivity.STAND
            else resting ?: if (newMood == moodMoment(now, taps)) IdleLife.typical(mood) else IdleLife.current(mood, now, taps)
        }

        /** Two characters are on the widget because of a visit. */
        val isVisit: Boolean get() = isDualScene && companionSpecies != null && reactionType != null
    }
}

class PawsyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        renderInBackground(context, appWidgetManager, appWidgetIds)
        scheduleIdle(context)
        VisitChecks.startIfSignedIn(context.applicationContext)
    }

    override fun onDisabled(context: Context) {
        alarms(context).cancel(idleIntent(context))
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        // Resized: the compact or the wide layout may apply now.
        renderInBackground(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_IDLE) {
            if (PawsyWidgetState.read(context).isVisit) {
                val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                PawsyWidgetState.endVisitWhenDue(context, power.isInteractive, System.currentTimeMillis())
            }
            PawsyWidgetState.refreshAll(context)
            return
        }
        if (intent.action != PawsyWidgetState.ACTION_WIDGET_REACT) return

        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(ComponentName(appContext, PawsyWidgetProvider::class.java))
        if (ids.isEmpty()) return
        VisitChecks.checkNow(appContext)

        val mode = intent.getStringExtra(PawsyWidgetState.EXTRA_REACTION_TYPE) ?: PawsyWidgetState.MODE_WAVE
        val current = PawsyWidgetState.read(appContext)
        val name = current.ownName(appContext)
        val label = appContext.getString(when (mode) {
            PawsyWidgetState.MODE_KISS -> R.string.widget_tap_kiss
            PawsyWidgetState.MODE_KNOCK -> R.string.widget_tap_knock
            PawsyWidgetState.MODE_ANGRY -> R.string.widget_tap_angry
            PawsyWidgetState.MODE_WALK -> R.string.widget_tap_walk
            PawsyWidgetState.MODE_TURN -> R.string.widget_tap_turn
            PawsyWidgetState.MODE_REST -> R.string.widget_tap_rest
            PawsyWidgetState.MODE_SLEEP -> R.string.widget_tap_sleep
            PawsyWidgetState.MODE_CLEAN -> R.string.widget_tap_clean
            else -> R.string.widget_tap_wave
        }, name)
        val resting = when (mode) {
            // Every tap leans to the other side, or lies down in another way.
            // During a visit only the outer edge is free.
            PawsyWidgetState.MODE_REST ->
                if (current.isVisit) (if (current.ownIsVisitor) IdleActivity.LEAN_LEFT else IdleActivity.LEAN_RIGHT)
                else nextOf(LEANING, current.resting)
            PawsyWidgetState.MODE_SLEEP -> nextOf(LYING, current.resting)
            else -> null
        }
        PawsyWidgetState.saveTap(appContext, label, resting)
        if (mode == PawsyWidgetState.MODE_KNOCK) KnockSoundPlayer.playKnock(3)
        if (!intent.getBooleanExtra(PawsyWidgetState.EXTRA_FROM_PICTURE, false)) {
            VisitReplies.of(current, mode)?.let { VisitReplies.send(appContext, it) }
        }

        val generation = animationGeneration.incrementAndGet()
        val pendingResult: PendingResult? = goAsync()
        renderExecutor.execute {
            try {
                playReaction(appContext, manager, ids, current, mode, resting, label, generation)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    private fun renderInBackground(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val appContext = context.applicationContext
        val pendingResult: PendingResult? = goAsync()
        updateWidgets(appContext, manager, ids) { pendingResult?.finish() }
    }

    companion object {
        private const val STAGE_HEIGHT = 250
        private const val WIDE_STAGE_WIDTH = 720
        private const val COMPACT_STAGE_WIDTH = 360

        /** The same with the loved one beside it, who takes the width in dp that the layouts give. */
        private const val WIDE_SHARED_WIDTH = 560
        private const val COMPACT_SHARED_WIDTH = 270
        private const val LOVED_ONE_DP = 84
        private const val LOVED_ONE_COMPACT_DP = 72

        /** Width of the pictures in the live loop: just the character, so they stay small. */
        private const val FIGURE_WIDTH = 212
        private const val LYING_WIDTH = 290
        private const val SEATED_WIDTH = 290
        private const val VISIT_PICTURES = 10

        /** The weather is soft, so few pixels are enough; the launcher stretches them over the stage. */
        private const val WEATHER_PICTURES = 12
        private const val WEATHER_PIXELS = 52_000f
        private val LOOPS = intArrayOf(R.id.widget_live, R.id.widget_weather_back, R.id.widget_weather_front)

        /** Below this width the nine reaction pills don't fit, so the compact layout is used. */
        private const val WIDE_MIN_WIDTH_DP = 250

        /** Moving frames are drawn at 70% size: half the pixels, and motion hides the difference. */
        private const val MOTION_SCALE = 0.7f
        private const val FRAME_INTERVAL_MS = 130L
        private const val MIN_PAUSE_MS = 40L
        private const val REACTION_MS = 1_560L
        private const val STROLL_MS = 2_080L
        private const val CLEAN_MS = 3_640L

        /** Part of a tap animation that is spent on getting up, and again on settling down. */
        private const val SETTLE_PART = 0.18f
        private const val GET_UP_PART = 0.26f
        private const val REST_SETTLE_PART = 0.70f

        private val LEANING = listOf(IdleActivity.LEAN_LEFT, IdleActivity.LEAN_RIGHT)
        private val LYING = listOf(IdleActivity.LIE_ON_SIDE, IdleActivity.LIE_ON_BACK, IdleActivity.LIE_ON_FRONT)

        private fun nextOf(choices: List<IdleActivity>, current: IdleActivity?) =
            choices[(choices.indexOf(current) + 1) % choices.size]

        private const val OPEN_APP_REQUEST = 200
        private const val OPEN_HOME_REQUEST = 202
        private const val IDLE_REQUEST = 300

        /** Moment of the endless idle movements that the still picture shows. */
        private const val IDLE_PHASE = 0.8f

        private const val ACTION_IDLE = "com.example.widget.ACTION_IDLE"

        private fun alarms(context: Context) = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        private fun idleIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, IDLE_REQUEST,
            Intent(context, PawsyWidgetProvider::class.java).setAction(ACTION_IDLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        /**
         * One new picture every quarter of an hour. The alarm is inexact and never wakes the phone:
         * while it sleeps nothing is drawn.
         */
        private fun scheduleIdle(context: Context) {
            alarms(context).setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + IdleLife.SLOT_MS,
                IdleLife.SLOT_MS,
                idleIntent(context)
            )
        }

        private val animationGeneration = AtomicInteger(0)

        /**
         * All drawing happens on this one background thread, so frames never overlap and the main
         * thread stays free. The thread goes away by itself when the widget is idle.
         */
        private val renderExecutor = ThreadPoolExecutor(
            1, 1, 5L, TimeUnit.SECONDS, LinkedBlockingQueue()
        ) { task ->
            Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                task.run()
            }, "widget_render")
        }.apply { allowCoreThreadTimeOut(true) }

        /** Newer content wins over an animation that is still playing; follow with an update of ALL widgets. */
        internal fun cancelAnimation() {
            animationGeneration.incrementAndGet()
        }

        /** Draws the resting picture of the given widgets once, off the main thread. */
        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            onDone: () -> Unit = {}
        ) {
            val appContext = context.applicationContext
            renderExecutor.execute {
                try {
                    val now = System.currentTimeMillis()
                    val saved = PawsyWidgetState.read(appContext)
                    val state = saved.at(now)
                    val message = saved.message(appContext, now).ifBlank { state.title }
                    forEachStage(appWidgetManager, appWidgetIds) { ids, compact ->
                        showResting(appContext, appWidgetManager, ids, compact, state, message)
                    }
                } finally {
                    onDone()
                }
            }
        }

        /** The owner types what the loved one is called. The pictures stay. */
        fun updateLovedOne(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, PawsyWidgetProvider::class.java))
            if (ids.isEmpty()) return
            renderExecutor.execute {
                val state = PawsyWidgetState.read(app)
                forEachStage(manager, ids) { stageIds, compact ->
                    val views = RemoteViews(app.packageName, layoutFor(compact))
                    addLovedOneLabel(app, views, state.beside(compact) ?: return@forEachStage)
                    manager.partiallyUpdateAppWidget(stageIds, views)
                }
            }
        }

        /**
         * A pomodoro began, paused, went on or ended, or there is another day to count down to. The
         * pictures and a running animation stay.
         */
        fun updateLabels(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, PawsyWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val show = {
                val hasReminder = Reminders.current(app) != null
                forEachStage(manager, ids) { stageIds, compact ->
                    val views = RemoteViews(app.packageName, layoutFor(compact))
                    addPomodoro(app, views, isShort = hasReminder)
                    addCountdown(app, views, compact, hasReminder)
                    manager.partiallyUpdateAppWidget(stageIds, views)
                }
            }
            show() // at once, because an alarm gives the app only a moment
            renderExecutor.execute(show) // and after a drawing that had begun with the former state
        }

        /** What it is time for and how much is left. [isShort]: only the time, next to the buttons of a reminder. */
        private fun addPomodoro(context: Context, views: RemoteViews, isShort: Boolean) {
            val session = Pomodoro.session(context)
            views.setViewVisibility(R.id.widget_pomodoro, if (session == null) View.GONE else View.VISIBLE)
            if (session == null) {
                views.setChronometer(R.id.widget_pomodoro, SystemClock.elapsedRealtime(), null, false)
                return
            }
            val left = session.left(System.currentTimeMillis())
            val format = if (isShort) "%s" else "${context.getString(session.phase.labelRes)} %s"
            views.setChronometerCountDown(R.id.widget_pomodoro, true)
            views.setChronometer(R.id.widget_pomodoro, SystemClock.elapsedRealtime() + left, format, !session.isPaused)
            if (session.isPaused) {
                // A stopped one would show another time whenever the launcher draws it again
                val time = DateUtils.formatElapsedTime(left / 1000)
                views.setTextViewText(R.id.widget_pomodoro, if (isShort) time else context.getString(R.string.pomodoro_widget_paused, time))
            }
            views.setTextColor(R.id.widget_pomodoro, if (session.phase == PomodoroPhase.FOCUS) 0xFFFFD6DE.toInt() else 0xFFA7F3D0.toInt())
        }

        /** Next to somebody the stage is narrower, so that the character on it stays as large as it was. */
        private fun stageWidth(state: PawsyWidgetState.WidgetSnapshot, compact: Boolean) =
            if (state.beside(compact) == null) { if (compact) COMPACT_STAGE_WIDTH else WIDE_STAGE_WIDTH }
            else if (compact) COMPACT_SHARED_WIDTH else WIDE_SHARED_WIDTH

        /** The pictures of the loved one: asleep, or standing there in their mood. One without [moves]. */
        private fun lovedOneFrames(state: PawsyWidgetState.WidgetSnapshot, compact: Boolean, moves: Boolean): List<Bitmap> {
            val person = state.beside(compact) ?: return emptyList()
            val mood = person.moodAt(System.currentTimeMillis())
            val activity = IdleLife.typical(mood).takeIf { it.isLying } ?: IdleActivity.STAND
            val poses = LiveScript.frames(activity, mood, compact = true, stays = true).map { it.pose }
            val width = if (activity.isLying) LYING_WIDTH else FIGURE_WIDTH
            val pictures = HashMap<PetPoseState, Bitmap>()
            return (if (moves) poses else poses.take(1)).map { pose ->
                pictures.getOrPut(pose) {
                    val drawn = newStage(width).also { drawPetFrame(it, person.species, person.style, pose, mood, furniture = false) }
                    Bitmap.createScaledBitmap(drawn, (width * MOTION_SCALE).toInt(), (STAGE_HEIGHT * MOTION_SCALE).toInt(), true)
                }
            }
        }

        private fun addLovedOne(context: Context, views: RemoteViews, person: LovedOne?, frames: List<Bitmap>) {
            views.removeAllViews(R.id.widget_loved_one_live)
            views.setViewVisibility(R.id.widget_loved_one, if (person == null) View.GONE else View.VISIBLE)
            if (person == null) return
            for (frame in frames) {
                val child = RemoteViews(context.packageName, R.layout.widget_frame)
                child.setImageViewBitmap(R.id.widget_frame, frame)
                views.addView(R.id.widget_loved_one_live, child)
            }
            addLovedOneLabel(context, views, person)
            val openHome = PendingIntent.getActivity(
                context,
                OPEN_HOME_REQUEST,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(MainActivity.EXTRA_OPEN_HOME, person.uid)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_loved_one, openHome)
        }

        /** The name, and the local time with the mood. The launcher keeps the clock going. */
        private fun addLovedOneLabel(context: Context, views: RemoteViews, person: LovedOne) {
            val locale = context.resources.configuration.locales[0]
            val mood = person.moodAt(System.currentTimeMillis())?.let { context.getString(it.labelRes).lowercase(locale) }
            // In the pattern of a clock only text in quotes is text
            val quoted = mood?.let { "'" + it.replace("'", "''") + "'" }
            fun pattern(time: String) = listOfNotNull(time.takeIf { person.zoneId != null }, quoted).joinToString(", ")
            views.setTextViewText(R.id.widget_loved_one_name, person.name)
            views.setString(R.id.widget_loved_one_clock, "setTimeZone", person.zoneId)
            views.setCharSequence(R.id.widget_loved_one_clock, "setFormat24Hour", pattern("HH:mm"))
            views.setCharSequence(R.id.widget_loved_one_clock, "setFormat12Hour", pattern("h:mm a"))
            views.setViewVisibility(
                R.id.widget_loved_one_clock, if (person.zoneId == null && mood == null) View.GONE else View.VISIBLE
            )
        }

        /** Days until the next reunion, anniversary or birthday, while nothing more urgent needs the place. */
        private fun addCountdown(context: Context, views: RemoteViews, compact: Boolean, hasReminder: Boolean) {
            val isFree = !hasReminder && Pomodoro.session(context) == null && !PawsyWidgetState.read(context).isVisit
            val next = if (isFree) DaysTogether.next(context, System.currentTimeMillis()) else null
            views.setViewVisibility(R.id.widget_countdown, if (next == null) View.GONE else View.VISIBLE)
            if (next == null) return
            val picture = when (next.kind) {
                DayKind.REUNION -> R.drawable.ic_day_reunion
                DayKind.ANNIVERSARY -> R.drawable.ic_day_anniversary
                DayKind.BIRTHDAY -> R.drawable.ic_day_birthday
            }
            views.setTextViewText(R.id.widget_countdown, next.widgetText(context, isShort = compact))
            views.setTextViewCompoundDrawables(R.id.widget_countdown, picture, 0, 0, 0)
            views.setContentDescription(
                R.id.widget_countdown, context.getString(R.string.days_of_friend, next.name, next.text(context))
            )
        }

        /** Groups the widgets by layout, so each picture is drawn once however many are placed. */
        private inline fun forEachStage(
            manager: AppWidgetManager,
            ids: IntArray,
            block: (IntArray, Boolean) -> Unit
        ) {
            val (compact, wide) = ids.partition { id ->
                val width = manager.getAppWidgetOptions(id)
                    ?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
                width in 1 until WIDE_MIN_WIDTH_DP
            }
            if (wide.isNotEmpty()) block(wide.toIntArray(), false)
            if (compact.isNotEmpty()) block(compact.toIntArray(), true)
        }

        /** No motion when nobody can see it, or when the phone was asked to save power or motion. */
        private fun canAnimate(context: Context): Boolean {
            val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (!power.isInteractive || power.isPowerSaveMode) return false
            return motionAllowed(context)
        }

        private fun motionAllowed(context: Context): Boolean {
            val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val animatorScale = Settings.Global.getFloat(
                context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
            )
            return !power.isPowerSaveMode && animatorScale > 0f
        }

        /** Shows [state] at rest: as a loop that the launcher plays, or as one still picture. */
        private fun showResting(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            compact: Boolean,
            state: PawsyWidgetState.WidgetSnapshot,
            message: String
        ) {
            val moves = motionAllowed(context)
            val loved = lovedOneFrames(state, compact, moves)
            if (moves && (state.isVisit || state.reactionType == null)) {
                // The moving weather has its own pictures, so the scene is drawn without it.
                val clear = state.copy(weatherEffect = WeatherEffect.NONE)
                val frames = if (state.isVisit) visitFrames(clear, compact) else soloFrames(clear, compact)
                val room = emptyRoom(clear, compact)
                for (id in ids) {
                    val besideDp = if (state.beside(compact) == null) 0 else if (compact) LOVED_ONE_COMPACT_DP else LOVED_ONE_DP
                    val stage = StageSize.of(context, manager, id, compact, besideDp)
                    val scene = { liveViews(context, compact, message, frames, stage, room, state, loved) }
                    val shown = tryShow(manager, id) { scene().also { addWeather(context, it, state.weatherEffect, stage) } } ||
                        tryShow(manager, id, scene)
                    if (!shown) {
                        val still = renderResting(state, stageWidth(state, compact))
                        manager.updateAppWidget(id, fullViews(context, compact, still, message, state, loved.take(1)))
                    }
                }
                return
            }
            manager.updateAppWidget(ids, fullViews(context, compact, renderResting(state, stageWidth(state, compact)), message, state, loved))
        }

        /** The system refuses pictures that are too large together for a very small screen. */
        private inline fun tryShow(manager: AppWidgetManager, id: Int, views: () -> RemoteViews): Boolean = try {
            manager.updateAppWidget(id, views())
            true
        } catch (e: IllegalArgumentException) {
            Log.w("PawsyWidget", "Too many pictures for this screen, showing fewer", e)
            false
        }

        /** [exact]: belongs to a place in the room, not to the edges of the widget. */
        private class LiveFrame(val bitmap: Bitmap, val shift: Float, val exact: Boolean = false)

        /** Estimated size in pixels of the stage inside a placed widget. */
        private class StageSize(val width: Int, val height: Int) {
            companion object {
                fun of(context: Context, manager: AppWidgetManager, id: Int, compact: Boolean, besideDp: Int): StageSize {
                    val options = manager.getAppWidgetOptions(id)
                    val density = context.resources.displayMetrics.density
                    // Upright phones use the smallest width together with the largest height.
                    val width = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)?.takeIf { it > 0 }
                        ?: if (compact) 150 else 300
                    val height = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)?.takeIf { it > 0 } ?: 180
                    return StageSize(
                        ((width - 8 - besideDp) * density).toInt().coerceAtLeast(1),
                        ((height - 58) * density).toInt().coerceAtLeast(1)
                    )
                }
            }
        }

        private fun soloFrames(state: PawsyWidgetState.WidgetSnapshot, compact: Boolean): List<LiveFrame> {
            val activity = state.activity(System.currentTimeMillis())
            val seat = activity.seat
            val stageWidth = stageWidth(state, compact)
            val room = RoomLayout(stageWidth.toFloat(), STAGE_HEIGHT.toFloat(), true)
            // A seat is drawn together with the character: the cut out part of the stage around it
            val middle = when (seat) {
                Seat.SOFA -> room.sofaX
                Seat.DESK -> room.chairX + room.unit * 0.33f
                Seat.NONE -> stageWidth * 0.5f
            }
            val seatShift = (middle - stageWidth * 0.5f) / ((stageWidth - SEATED_WIDTH) * 0.5f)
            val pictures = HashMap<PetPoseState, Bitmap>()
            val script = state.reminder?.let { LiveScript.reminding(it.kind.prop, state.mood) }
                ?: LiveScript.frames(
                    activity, state.mood, compact,
                    // Side by side on a small widget there is no room to walk
                    stays = state.resting != null || (compact && state.beside(true) != null)
                )
            return script.map { frame ->
                val bitmap = pictures.getOrPut(frame.pose) {
                    if (seat != Seat.NONE) {
                        newStage(SEATED_WIDTH).also {
                            val canvas = Canvas(it)
                            canvas.translate(SEATED_WIDTH * 0.5f - middle, 0f)
                            HomeScene.drawSeated(
                                canvas, stageWidth.toFloat(), STAGE_HEIGHT.toFloat(), state.species, state.avatarStyle,
                                frame.pose, state.mood, 0.35f
                            )
                        }
                    } else {
                        newStage(if (activity.isLying) LYING_WIDTH else FIGURE_WIDTH).also {
                            drawPetFrame(it, state.species, state.avatarStyle, frame.pose, state.mood, furniture = false)
                        }
                    }
                }
                if (seat != Seat.NONE) LiveFrame(bitmap, seatShift, exact = true) else LiveFrame(bitmap, frame.shift)
            }
        }

        /** The furniture that stays still behind the moving frames. */
        private fun emptyRoom(state: PawsyWidgetState.WidgetSnapshot, compact: Boolean): Bitmap {
            if (state.isVisit || compact) return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            return newStage(stageWidth(state, false)).also {
                HomeScene.drawEmptyRoom(
                    Canvas(it), it.width.toFloat(), it.height.toFloat(), true, state.activity(System.currentTimeMillis()).seat
                )
            }
        }

        private fun visitFrames(state: PawsyWidgetState.WidgetSnapshot, compact: Boolean): List<LiveFrame> {
            val scene = List(VISIT_PICTURES) { index ->
                val bitmap = Bitmap.createBitmap(
                    (stageWidth(state, compact) * MOTION_SCALE).toInt(), (STAGE_HEIGHT * MOTION_SCALE).toInt(), Bitmap.Config.ARGB_8888
                )
                drawDualFrame(bitmap, state, state.reactionType ?: ReactionType.GREETING, (index + 0.5f) / VISIT_PICTURES, restingCompany(state, (index + 0.5f) / VISIT_PICTURES))
                LiveFrame(bitmap, 0f)
            }
            return scene.flatMap { listOf(it, it) }
        }

        private fun liveViews(
            context: Context,
            compact: Boolean,
            message: String,
            frames: List<LiveFrame>,
            stage: StageSize,
            room: Bitmap,
            state: PawsyWidgetState.WidgetSnapshot,
            loved: List<Bitmap>
        ): RemoteViews {
            val views = fullViews(context, compact, room, message, state, loved)
            val stageWidth = stageWidth(state, compact)
            for (frame in frames) {
                val child = RemoteViews(context.packageName, R.layout.widget_frame)
                child.setImageViewBitmap(R.id.widget_frame, frame.bitmap)
                if (!state.isVisit) {
                    // Same scale as the wide picture of the tap animations; the side padding moves it.
                    val scale = minOf(stage.width / stageWidth.toFloat(), stage.height / STAGE_HEIGHT.toFloat())
                    val total = if (frame.exact) stageWidth * scale else stage.width.toFloat()
                    val free = (total - frame.bitmap.width * scale).coerceAtLeast(0f)
                    val side = (free * abs(frame.shift)).toInt()
                    val above = ((stage.height - STAGE_HEIGHT * scale) / 2f).toInt().coerceAtLeast(0)
                    child.setViewPadding(
                        R.id.widget_frame,
                        if (frame.shift > 0f) side else 0, above, if (frame.shift < 0f) side else 0, above
                    )
                }
                views.addView(R.id.widget_live, child)
            }
            views.setViewVisibility(R.id.widget_live, View.VISIBLE)
            return views
        }

        /** Snow, rain or sun over the whole stage as a loop of small soft pictures. */
        private fun addWeather(context: Context, views: RemoteViews, effect: WeatherEffect, stage: StageSize) {
            val interval = when (effect) {
                WeatherEffect.NONE -> return
                WeatherEffect.RAIN -> 150
                WeatherEffect.SNOW -> 240
                WeatherEffect.SUN, WeatherEffect.CLOUDS, WeatherEffect.MOON -> 300
            }
            val flipper = if (effect.isSky) R.id.widget_weather_back else R.id.widget_weather_front
            val shrink = minOf(1f, sqrt(WEATHER_PIXELS / (stage.width.toFloat() * stage.height)))
            val width = (stage.width * shrink).toInt().coerceAtLeast(1)
            val height = (stage.height * shrink).toInt().coerceAtLeast(1)
            repeat(WEATHER_PICTURES) { index ->
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                WeatherOverlayRenderer.drawWeather(
                    Canvas(bitmap), width.toFloat(), height.toFloat(), effect,
                    progress = index / WEATHER_PICTURES.toFloat(),
                    loopSeconds = WEATHER_PICTURES * interval / 1000f
                )
                val child = RemoteViews(context.packageName, R.layout.widget_weather_frame)
                child.setImageViewBitmap(R.id.widget_frame, bitmap)
                views.addView(flipper, child)
            }
            views.setInt(flipper, "setFlipInterval", interval)
            views.setViewVisibility(flipper, View.VISIBLE)
        }

        private fun playReaction(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            saved: PawsyWidgetState.WidgetSnapshot,
            mode: String,
            resting: IdleActivity?,
            label: String,
            generation: Int
        ) {
            fun superseded() = animationGeneration.get() != generation
            val now = System.currentTimeMillis()
            val state = saved.at(now)
            val settled = saved.copy(
                reactionType = saved.reactionType.takeIf { saved.isVisit }, visitOver = saved.isVisit,
                taps = saved.taps + 1, resting = resting, tappedAt = now
            ).at(now)
            val side = if (state.ownIsVisitor) -1f else 1f
            val before = state.activity(now)
            val after = settled.activity(now)
            // There is no reaction before resting, so there is time to walk to the side or lie down.
            val settlePart = if (resting != null) REST_SETTLE_PART else if (after.walksThere) GET_UP_PART else SETTLE_PART
            val startPart = if (before.walksThere) GET_UP_PART else SETTLE_PART
            val tapReaction = when (mode) {
                PawsyWidgetState.MODE_KISS -> ReactionType.KISS
                PawsyWidgetState.MODE_ANGRY -> ReactionType.ANGRY
                PawsyWidgetState.MODE_WAVE -> ReactionType.GREETING
                else -> null
            }

            if (!superseded() && canAnimate(context)) {
                // One reusable buffer per layout instead of a new bitmap for each frame.
                val buffers = HashMap<Boolean, Bitmap>(2)
                val duration = when {
                    mode == PawsyWidgetState.MODE_CLEAN -> CLEAN_MS
                    mode == PawsyWidgetState.MODE_WALK || resting != null || before.walksThere || after.walksThere -> STROLL_MS
                    else -> REACTION_MS
                }
                // The weather loop of the resting picture goes on around the animation.
                val clear = state.copy(weatherEffect = WeatherEffect.NONE)
                val start = SystemClock.uptimeMillis()
                while (!superseded()) {
                    val frameStart = SystemClock.uptimeMillis()
                    // Progress follows the clock: a slow phone drops frames instead of lagging behind.
                    val t = (frameStart - start) / duration.toFloat()
                    if (t >= 1f) break
                    var pose = buildWidgetPose(mode, t)
                    if (state.isVisit) pose = turnedToFriend(pose, mode, side, t)
                    else pose = MoodEffects.applyMoodToPose(state.mood, pose, t * 2f * PI.toFloat())
                    if (t < startPart && (state.reactionType == null || state.isVisit)) {
                        pose = IdleLife.pose(before, 1f - t / startPart, pose, IDLE_PHASE, ending = true)
                    } else if (t > 1f - settlePart) {
                        pose = IdleLife.pose(after, (t - 1f + settlePart) / settlePart, pose, IDLE_PHASE)
                    }
                    forEachStage(manager, ids) { stageIds, compact ->
                        val buffer = buffers.getOrPut(compact) {
                            Bitmap.createBitmap(
                                (stageWidth(state, compact) * MOTION_SCALE).toInt(),
                                (STAGE_HEIGHT * MOTION_SCALE).toInt(),
                                Bitmap.Config.ARGB_8888
                            )
                        }
                        if (state.isVisit) {
                            val company = Company.of(pose, Company.friend(-side, tapReaction, t), state.ownIsVisitor)
                            drawDualFrame(buffer, clear, ReactionType.GREETING, t, company)
                        } else {
                            drawPetFrame(buffer, state.species, state.avatarStyle, pose, state.mood, weatherProgress = t)
                        }
                        // Only the picture and the label change, the click handlers stay in place.
                        val views = RemoteViews(context.packageName, layoutFor(compact))
                        views.setTextViewText(R.id.widget_message, label)
                        views.setViewVisibility(R.id.widget_live, View.GONE)
                        views.setImageViewBitmap(R.id.widget_pet_image, buffer)
                        manager.partiallyUpdateAppWidget(stageIds, views)
                    }
                    val spent = SystemClock.uptimeMillis() - frameStart
                    SystemClock.sleep((FRAME_INTERVAL_MS - spent).coerceAtLeast(MIN_PAUSE_MS))
                }
            }

            // Settle into the sharp resting picture, unless a newer tap or update takes over.
            if (superseded()) return
            forEachStage(manager, ids) { stageIds, compact ->
                // The note of a visitor and a reminder come back after the label of the tap
                val message = if (settled.isVisit || settled.reminder != null) settled.message(context, now) else label
                showResting(context, manager, stageIds, compact, settled, message)
            }
        }

        private fun newStage(width: Int): Bitmap =
            Bitmap.createBitmap(width, STAGE_HEIGHT, Bitmap.Config.ARGB_8888)

        private fun renderResting(state: PawsyWidgetState.WidgetSnapshot, width: Int): Bitmap {
            val bitmap = newStage(width)
            if (state.isVisit) {
                drawDualFrame(bitmap, state, state.reactionType ?: ReactionType.GREETING, 0.5f, restingCompany(state, 0.5f))
            } else {
                val brought = HeldProp.forReaction(state.reactionType, state.message)
                val basePose = when (state.reactionType) {
                    ReactionType.KISS, ReactionType.GOOD_NIGHT_KISS -> PetPoseState(kissAmount = 0.85f, lookX = 0.25f, particleProgress = 0.4f)
                    ReactionType.ANGRY, ReactionType.BACK_TO_BACK -> PetPoseState(angryAmount = 0.9f, particleProgress = 0.45f)
                    ReactionType.GREETING -> PetPoseState(waveStrength = 0.95f, wavePhase = 0.6f, particleProgress = 0.3f)
                    ReactionType.HUG, ReactionType.MAKE_UP -> PetPoseState(hugAmount = 0.85f, particleProgress = 0.4f)
                    ReactionType.SIT -> PetPoseState(squashX = 1.04f, squashY = 0.92f)
                    ReactionType.TEA_COFFEE, ReactionType.FLOWER, ReactionType.CHOCOLATE -> PetPoseState(yawDeg = 14f, prop = brought, holdAmount = 1f)
                    ReactionType.SELFIE -> PetPoseState(waveStrength = 0.85f, sparkleAmount = 0.6f)
                    ReactionType.SPARKLE -> PetPoseState(sparkleAmount = 0.9f, particleProgress = 0.4f)
                    ReactionType.VISIT -> PetPoseState(visitAmount = 0.9f, waveStrength = 0.7f, particleProgress = 0.35f)
                    null -> PetPoseState(yawDeg = 0f, walkX = 0f, tailWag = 0.3f)
                }
                val reminder = state.reminder
                var pose = MoodEffects.applyMoodToPose(
                    state.mood, if (reminder != null) IdleLife.remindPose(reminder.kind.prop, IDLE_PHASE) else basePose, IDLE_PHASE
                )
                if (state.reactionType == null && reminder == null) {
                    pose = IdleLife.pose(state.activity(System.currentTimeMillis()), 1f, pose, IDLE_PHASE)
                }
                drawPetFrame(bitmap, state.species, state.avatarStyle, pose, state.mood, state.weatherEffect, 0.35f)
            }
            return bitmap
        }

        private fun layoutFor(compact: Boolean) =
            if (compact) R.layout.widget_pawsy_compact else R.layout.widget_pawsy

        private fun fullViews(
            context: Context,
            compact: Boolean,
            bitmap: Bitmap,
            message: String,
            state: PawsyWidgetState.WidgetSnapshot,
            loved: List<Bitmap>
        ): RemoteViews {
            val reminder = state.reminder
            val views = RemoteViews(context.packageName, layoutFor(compact))
            views.setTextViewText(R.id.widget_message, message)
            views.setImageViewBitmap(R.id.widget_pet_image, bitmap)
            val answers = if (compact) listOf(R.id.widget_btn_done to ReminderReceiver.ACTION_DONE)
            else listOf(R.id.widget_btn_done to ReminderReceiver.ACTION_DONE, R.id.widget_btn_later to ReminderReceiver.ACTION_LATER)
            for ((button, action) in answers) {
                views.setViewVisibility(button, if (reminder == null) View.GONE else View.VISIBLE)
                if (reminder != null) views.setOnClickPendingIntent(button, ReminderReceiver.answer(context, action, reminder.id))
            }
            for (loop in LOOPS) {
                views.removeAllViews(loop)
                views.setViewVisibility(loop, View.GONE)
            }
            addPomodoro(context, views, isShort = reminder != null)
            addLovedOne(context, views, state.beside(compact), loved)
            addCountdown(context, views, compact, hasReminder = reminder != null)

            val openApp = PendingIntent.getActivity(
                context,
                OPEN_APP_REQUEST,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_message, openApp)
            views.setOnClickPendingIntent(R.id.widget_pomodoro, openApp)
            views.setOnClickPendingIntent(R.id.widget_countdown, openApp)
            views.setOnClickPendingIntent(R.id.widget_pet_image, reactPendingIntent(context, PawsyWidgetState.MODE_KNOCK, 201, fromPicture = true))
            views.setOnClickPendingIntent(R.id.widget_btn_wave, reactPendingIntent(context, PawsyWidgetState.MODE_WAVE, 101))
            views.setOnClickPendingIntent(R.id.widget_btn_kiss, reactPendingIntent(context, PawsyWidgetState.MODE_KISS, 102))
            views.setOnClickPendingIntent(R.id.widget_btn_rest, reactPendingIntent(context, PawsyWidgetState.MODE_REST, 107))
            views.setOnClickPendingIntent(R.id.widget_btn_sleep, reactPendingIntent(context, PawsyWidgetState.MODE_SLEEP, 108))
            if (!compact) {
                views.setOnClickPendingIntent(R.id.widget_btn_knock, reactPendingIntent(context, PawsyWidgetState.MODE_KNOCK, 106))
                views.setOnClickPendingIntent(R.id.widget_btn_angry, reactPendingIntent(context, PawsyWidgetState.MODE_ANGRY, 103))
                views.setOnClickPendingIntent(R.id.widget_btn_walk, reactPendingIntent(context, PawsyWidgetState.MODE_WALK, 104))
                views.setOnClickPendingIntent(R.id.widget_btn_clean, reactPendingIntent(context, PawsyWidgetState.MODE_CLEAN, 109))
                views.setOnClickPendingIntent(R.id.widget_btn_turn, reactPendingIntent(context, PawsyWidgetState.MODE_TURN, 105))
            }
            return views
        }

        private fun buildWidgetPose(mode: String, t: Float): PetPoseState {
            val env = sin(t * PI).toFloat().coerceIn(0f, 1f)
            return when (mode) {
                PawsyWidgetState.MODE_REST, PawsyWidgetState.MODE_SLEEP -> PetPoseState()
                PawsyWidgetState.MODE_CLEAN ->
                    IdleLife.pose(IdleActivity.CLEAN_SCREEN, minOf(1f, t * 9f, (1f - t) * 7f), PetPoseState(), t * 4.5f * PI.toFloat())
                PawsyWidgetState.MODE_KISS -> PetPoseState(
                    yawDeg = sin(t * PI).toFloat() * 20f,
                    lookX = 0.2f * env,
                    kissAmount = env,
                    squashX = 1f + 0.12f * env,
                    squashY = 1f - 0.06f * env,
                    hopOffset = sin(t * PI).toFloat() * 0.22f,
                    tailWag = t * 14f,
                    particleProgress = t
                )
                PawsyWidgetState.MODE_KNOCK -> PetPoseState(
                    yawDeg = sin(t * PI * 3f).toFloat() * 12f,
                    visitAmount = env,
                    hopOffset = abs(sin(t * PI * 3f)).toFloat() * 0.20f,
                    squashX = 1f + abs(sin(t * PI * 3f)).toFloat() * 0.06f,
                    squashY = 1f - abs(sin(t * PI * 3f)).toFloat() * 0.04f,
                    tailWag = t * 14f,
                    particleProgress = t,
                    lookX = 0.25f * env
                )
                PawsyWidgetState.MODE_ANGRY -> PetPoseState(
                    yawDeg = sin(t * 28f) * 16f,
                    angryAmount = env,
                    walkCycle = t * 24f,
                    squashX = 1f + abs(sin(t * 18f)) * 0.09f,
                    squashY = 1f - abs(sin(t * 18f)) * 0.07f,
                    hopOffset = abs(sin(t * 12f)) * 0.18f,
                    tailWag = t * 20f,
                    particleProgress = t
                )
                PawsyWidgetState.MODE_WALK -> {
                    // Stroll right across the ENTIRE wide transparent widget, turn around, stroll left, return center!
                    val (walkX, yaw) = when {
                        t < 0.42f -> {
                            val p = t / 0.42f
                            Pair(p * 0.96f, 64f)
                        }
                        t < 0.84f -> {
                            val p = (t - 0.42f) / 0.42f
                            Pair(0.96f - p * 1.92f, -64f)
                        }
                        else -> {
                            val p = (t - 0.84f) / 0.16f
                            Pair(-0.96f + p * 0.96f, (1f - p) * -64f)
                        }
                    }
                    PetPoseState(
                        yawDeg = yaw,
                        walkX = walkX,
                        walkCycle = t * 18f,
                        tailWag = t * 16f,
                        lookX = if (yaw > 0f) 0.5f else -0.5f
                    )
                }
                PawsyWidgetState.MODE_TURN -> {
                    // Smooth full 360-degree turn showing side profile & back view with wagging tail!
                    val yaw = t * 360f
                    val wrappedYaw = if (yaw > 180f) yaw - 360f else yaw
                    PetPoseState(
                        yawDeg = wrappedYaw,
                        tailWag = t * 20f,
                        hopOffset = abs(sin(t * PI * 2f)).toFloat() * 0.18f,
                        walkCycle = t * 8f
                    )
                }
                else -> PetPoseState(
                    yawDeg = sin(t * PI * 2f).toFloat() * 14f,
                    waveStrength = env,
                    wavePhase = t * 20f,
                    hopOffset = abs(sin(t * PI * 3f)).toFloat() * 0.42f,
                    tailWag = t * 14f,
                    particleProgress = t,
                    lookX = 0.25f * cos(t * PI * 2f).toFloat()
                )
            }
        }

        /** The two after the visit's gift or greeting, or with a reminder; null while that still goes on. */
        private fun restingCompany(state: PawsyWidgetState.WidgetSnapshot, progress: Float): Company? {
            val reminder = state.reminder
            if (!state.visitOver && reminder == null) return null
            val side = if (state.ownIsVisitor) -1f else 1f
            val phase = progress * 2f * PI.toFloat()
            val own = if (reminder != null) IdleLife.remindPose(reminder.kind.prop, phase)
            else IdleLife.pose(state.activity(System.currentTimeMillis()), 1f, Company.calm(side, phase), phase)
            return Company.of(own, Company.calm(-side, phase + 1.1f), state.ownIsVisitor)
        }

        /** Greets and kisses the friend, not the empty side of the room. */
        private fun turnedToFriend(pose: PetPoseState, mode: String, side: Float, t: Float): PetPoseState {
            val toFriend = Company.yawToFriend(side)
            return when (mode) {
                PawsyWidgetState.MODE_WALK, PawsyWidgetState.MODE_TURN, PawsyWidgetState.MODE_CLEAN ->
                    pose.copy(yawDeg = pose.yawDeg + toFriend * (1f - minOf(t, 1f - t) / 0.12f).coerceIn(0f, 1f))
                PawsyWidgetState.MODE_KISS -> pose.copy(yawDeg = toFriend * 1.5f, lookX = -side * 0.5f)
                else -> pose.copy(yawDeg = pose.yawDeg + toFriend, lookX = -side * 0.4f)
            }
        }

        private fun drawPetFrame(
            bitmap: Bitmap,
            species: PetSpecies,
            avatarStyle: AvatarStyle,
            pose: PetPoseState,
            mood: PetMood? = null,
            weatherEffect: WeatherEffect = WeatherEffect.NONE,
            weatherProgress: Float = 0.35f,
            furniture: Boolean = true
        ) {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            WeatherOverlayRenderer.drawWeather(canvas, bitmap.width.toFloat(), bitmap.height.toFloat(), weatherEffect, weatherProgress)
            HomeScene.draw(
                canvas, bitmap.width.toFloat(), bitmap.height.toFloat(), species, avatarStyle, pose, mood, weatherProgress,
                transparent = true, furniture = furniture
            )
        }

        private fun drawDualFrame(
            bitmap: Bitmap,
            state: PawsyWidgetState.WidgetSnapshot,
            reaction: ReactionType,
            progress: Float,
            company: Company?
        ) {
            val hostSpecies = state.companionSpecies ?: return
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            WeatherOverlayRenderer.drawWeather(canvas, bitmap.width.toFloat(), bitmap.height.toFloat(), state.weatherEffect, progress)
            DualSceneRenderer.drawDualScene(
                canvas = canvas,
                width = bitmap.width.toFloat(),
                height = bitmap.height.toFloat(),
                visitorSpecies = state.species,
                visitorStyle = state.avatarStyle,
                hostSpecies = hostSpecies,
                hostStyle = state.companionStyle ?: AvatarStyle.defaultFor(hostSpecies),
                reaction = reaction,
                progress = progress,
                transparentMode = true,
                visitorMood = state.visitorMood,
                hostMood = state.mood,
                note = state.message,
                company = company
            )
        }

        private fun reactPendingIntent(
            context: Context,
            mode: String,
            requestCode: Int,
            fromPicture: Boolean = false
        ): PendingIntent {
            val intent = Intent(context, PawsyWidgetProvider::class.java).apply {
                action = PawsyWidgetState.ACTION_WIDGET_REACT
                putExtra(PawsyWidgetState.EXTRA_REACTION_TYPE, mode)
                putExtra(PawsyWidgetState.EXTRA_FROM_PICTURE, fromPicture)
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
