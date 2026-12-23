package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.audio.KnockSoundPlayer
import com.example.model.AvatarStyle
import com.example.model.DualSceneRenderer
import com.example.model.MoodEffects
import com.example.model.Pet3DRenderer
import com.example.model.PetMood
import com.example.model.PetPoseState
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.WeatherEffect
import com.example.model.WeatherOverlayRenderer
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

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

    const val ACTION_WIDGET_REACT = "com.example.widget.ACTION_WIDGET_REACT"
    const val EXTRA_REACTION_TYPE = "extra_reaction_type"

    const val MODE_WAVE = "WAVE"
    const val MODE_KISS = "KISS"
    const val MODE_KNOCK = "KNOCK"
    const val MODE_ANGRY = "ANGRY"
    const val MODE_WALK = "WALK"
    const val MODE_TURN = "TURN"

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
        visitorMood: PetMood? = null
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val before = read(context)
        val encodedStyle = (avatarStyle ?: AvatarStyle.defaultFor(species)).encode()
        val encodedCompanionStyle = companionSpecies?.let {
            (companionStyle ?: AvatarStyle.defaultFor(it)).encode()
        } ?: ""
        prefs.edit()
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
            .apply()
        // Firestore streams often re-emit the same profile; don't redraw the widget for nothing.
        if (read(context) != before) refreshAll(context)
    }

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
        val weatherEffect = WeatherEffect.fromRaw(prefs.getString(KEY_WEATHER_EFFECT, WeatherEffect.NONE.name))
        return WidgetSnapshot(
            title = prefs.getString(KEY_TITLE, species.defaultName) ?: species.defaultName,
            message = prefs.getString(KEY_MESSAGE, "Tap Kiss, Knock, or Walk!") ?: "Tap Kiss, Knock, or Walk!",
            badge = prefs.getString(KEY_BADGE, "READY") ?: "READY",
            species = species,
            avatarStyle = AvatarStyle.decode(rawStyle, species),
            reactionType = prefs.getString(KEY_REACTION, "")?.takeIf { it.isNotBlank() }?.let { ReactionType.fromRaw(it) },
            isDualScene = prefs.getBoolean(KEY_DUAL_SCENE, false),
            companionSpecies = compSpecies,
            companionStyle = compStyle,
            mood = mood,
            visitorMood = visitorMood,
            weatherEffect = weatherEffect
        )
    }

    fun setWeatherEffect(context: Context, effect: WeatherEffect) {
        if (read(context).weatherEffect == effect) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_WEATHER_EFFECT, effect.name).apply()
        refreshAll(context)
    }

    /** Keeps the label of the last tap; the pet itself always settles back to its idle pose. */
    internal fun saveReactionMessage(context: Context, message: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_MESSAGE, message)
            .putString(KEY_REACTION, "")
            .apply()
    }

    fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, PawsyWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isNotEmpty()) {
            PawsyWidgetProvider.cancelAnimation()
            PawsyWidgetProvider.updateWidgets(context, manager, ids)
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
        val weatherEffect: WeatherEffect = WeatherEffect.NONE
    )
}

class PawsyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        renderInBackground(context, appWidgetManager, appWidgetIds)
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
        if (intent.action != PawsyWidgetState.ACTION_WIDGET_REACT) return

        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(ComponentName(appContext, PawsyWidgetProvider::class.java))
        if (ids.isEmpty()) return

        val mode = intent.getStringExtra(PawsyWidgetState.EXTRA_REACTION_TYPE) ?: PawsyWidgetState.MODE_WAVE
        val current = PawsyWidgetState.read(appContext)
        val label = when (mode) {
            PawsyWidgetState.MODE_KISS -> "${current.title}: Mwah! Kiss!"
            PawsyWidgetState.MODE_KNOCK -> "${current.title}: Knock knock!"
            PawsyWidgetState.MODE_ANGRY -> "${current.title}: Hmph!"
            PawsyWidgetState.MODE_WALK -> "${current.title} is strolling!"
            PawsyWidgetState.MODE_TURN -> "${current.title} turned around!"
            else -> "${current.title}: Hii!"
        }
        PawsyWidgetState.saveReactionMessage(appContext, label)
        if (mode == PawsyWidgetState.MODE_KNOCK) KnockSoundPlayer.playKnock(3)

        val generation = animationGeneration.incrementAndGet()
        val pendingResult: PendingResult? = goAsync()
        renderExecutor.execute {
            try {
                playReaction(appContext, manager, ids, current, mode, label, generation)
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

        /** Below this width the six reaction pills don't fit, so the compact layout is used. */
        private const val WIDE_MIN_WIDTH_DP = 250

        /** Moving frames are drawn at 70% size: half the pixels, and motion hides the difference. */
        private const val MOTION_SCALE = 0.7f
        private const val FRAME_INTERVAL_MS = 130L
        private const val MIN_PAUSE_MS = 40L
        private const val REACTION_MS = 1_560L
        private const val STROLL_MS = 2_080L

        private const val OPEN_APP_REQUEST = 200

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
                    val state = PawsyWidgetState.read(appContext)
                    val message = state.message.ifBlank { state.title }
                    forEachStage(appWidgetManager, appWidgetIds) { ids, compact ->
                        val bitmap = renderResting(state, stageWidth(compact))
                        appWidgetManager.updateAppWidget(ids, fullViews(appContext, compact, bitmap, message))
                    }
                } finally {
                    onDone()
                }
            }
        }

        private fun stageWidth(compact: Boolean) = if (compact) COMPACT_STAGE_WIDTH else WIDE_STAGE_WIDTH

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
            val animatorScale = Settings.Global.getFloat(
                context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
            )
            return animatorScale > 0f
        }

        private fun playReaction(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            state: PawsyWidgetState.WidgetSnapshot,
            mode: String,
            label: String,
            generation: Int
        ) {
            fun superseded() = animationGeneration.get() != generation

            if (!superseded() && canAnimate(context)) {
                // One reusable buffer per layout instead of a new bitmap for each frame.
                val buffers = HashMap<Boolean, Bitmap>(2)
                val duration = if (mode == PawsyWidgetState.MODE_WALK) STROLL_MS else REACTION_MS
                val start = SystemClock.uptimeMillis()
                while (!superseded()) {
                    val frameStart = SystemClock.uptimeMillis()
                    // Progress follows the clock: a slow phone drops frames instead of lagging behind.
                    val t = (frameStart - start) / duration.toFloat()
                    if (t >= 1f) break
                    val pose = buildWidgetPose(mode, t)
                    forEachStage(manager, ids) { stageIds, compact ->
                        val buffer = buffers.getOrPut(compact) {
                            Bitmap.createBitmap(
                                (stageWidth(compact) * MOTION_SCALE).toInt(),
                                (STAGE_HEIGHT * MOTION_SCALE).toInt(),
                                Bitmap.Config.ARGB_8888
                            )
                        }
                        drawPetFrame(buffer, state.species, state.avatarStyle, pose, state.mood, state.weatherEffect, t)
                        // Only the picture and the label change, the click handlers stay in place.
                        val views = RemoteViews(context.packageName, layoutFor(compact))
                        views.setTextViewText(R.id.widget_message, label)
                        views.setImageViewBitmap(R.id.widget_pet_image, buffer)
                        manager.partiallyUpdateAppWidget(stageIds, views)
                    }
                    val spent = SystemClock.uptimeMillis() - frameStart
                    SystemClock.sleep((FRAME_INTERVAL_MS - spent).coerceAtLeast(MIN_PAUSE_MS))
                }
            }

            // Settle back into the sharp idle pose, unless a newer tap or update takes over.
            if (superseded()) return
            forEachStage(manager, ids) { stageIds, compact ->
                val bitmap = newStage(stageWidth(compact))
                drawPetFrame(
                    bitmap, state.species, state.avatarStyle,
                    PetPoseState(yawDeg = 0f, walkX = 0f, tailWag = 0.4f),
                    state.mood, state.weatherEffect, 0.35f
                )
                manager.updateAppWidget(stageIds, fullViews(context, compact, bitmap, label))
            }
        }

        private fun newStage(width: Int): Bitmap =
            Bitmap.createBitmap(width, STAGE_HEIGHT, Bitmap.Config.ARGB_8888)

        private fun renderResting(state: PawsyWidgetState.WidgetSnapshot, width: Int): Bitmap {
            val bitmap = newStage(width)
            if (state.isDualScene && state.companionSpecies != null && state.reactionType != null) {
                drawDualFrame(
                    bitmap = bitmap,
                    visitorSpecies = state.species,
                    visitorStyle = state.avatarStyle,
                    hostSpecies = state.companionSpecies,
                    hostStyle = state.companionStyle ?: AvatarStyle.defaultFor(state.companionSpecies),
                    reaction = state.reactionType,
                    progress = 0.5f,
                    visitorMood = state.visitorMood,
                    hostMood = state.mood,
                    weatherEffect = state.weatherEffect
                )
            } else {
                val basePose = when (state.reactionType) {
                    ReactionType.KISS, ReactionType.GOOD_NIGHT_KISS -> PetPoseState(kissAmount = 0.85f, lookX = 0.25f, particleProgress = 0.4f)
                    ReactionType.ANGRY, ReactionType.BACK_TO_BACK -> PetPoseState(angryAmount = 0.9f, particleProgress = 0.45f)
                    ReactionType.GREETING -> PetPoseState(waveStrength = 0.95f, wavePhase = 0.6f, particleProgress = 0.3f)
                    ReactionType.HUG, ReactionType.MAKE_UP -> PetPoseState(hugAmount = 0.85f, particleProgress = 0.4f)
                    ReactionType.SIT, ReactionType.TEA_COFFEE -> PetPoseState(squashX = 1.04f, squashY = 0.92f)
                    ReactionType.FLOWER, ReactionType.CHOCOLATE -> PetPoseState(hugAmount = 0.5f, sparkleAmount = 0.5f)
                    ReactionType.SELFIE -> PetPoseState(waveStrength = 0.85f, sparkleAmount = 0.6f)
                    ReactionType.SPARKLE -> PetPoseState(sparkleAmount = 0.9f, particleProgress = 0.4f)
                    ReactionType.VISIT -> PetPoseState(visitAmount = 0.9f, waveStrength = 0.7f, particleProgress = 0.35f)
                    null -> PetPoseState(yawDeg = 0f, walkX = 0f, tailWag = 0.3f)
                }
                val moodPose = MoodEffects.applyMoodToPose(state.mood, basePose, 0.8f)
                drawPetFrame(bitmap, state.species, state.avatarStyle, moodPose, state.mood, state.weatherEffect, 0.35f)
            }
            return bitmap
        }

        private fun layoutFor(compact: Boolean) =
            if (compact) R.layout.widget_pawsy_compact else R.layout.widget_pawsy

        private fun fullViews(
            context: Context,
            compact: Boolean,
            bitmap: Bitmap,
            message: String
        ): RemoteViews {
            val views = RemoteViews(context.packageName, layoutFor(compact))
            views.setTextViewText(R.id.widget_message, message)
            views.setImageViewBitmap(R.id.widget_pet_image, bitmap)

            val openApp = PendingIntent.getActivity(
                context,
                OPEN_APP_REQUEST,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_message, openApp)
            views.setOnClickPendingIntent(R.id.widget_pet_image, reactPendingIntent(context, PawsyWidgetState.MODE_KNOCK, 201))
            views.setOnClickPendingIntent(R.id.widget_btn_wave, reactPendingIntent(context, PawsyWidgetState.MODE_WAVE, 101))
            views.setOnClickPendingIntent(R.id.widget_btn_kiss, reactPendingIntent(context, PawsyWidgetState.MODE_KISS, 102))
            if (!compact) {
                views.setOnClickPendingIntent(R.id.widget_btn_knock, reactPendingIntent(context, PawsyWidgetState.MODE_KNOCK, 106))
                views.setOnClickPendingIntent(R.id.widget_btn_angry, reactPendingIntent(context, PawsyWidgetState.MODE_ANGRY, 103))
                views.setOnClickPendingIntent(R.id.widget_btn_walk, reactPendingIntent(context, PawsyWidgetState.MODE_WALK, 104))
                views.setOnClickPendingIntent(R.id.widget_btn_turn, reactPendingIntent(context, PawsyWidgetState.MODE_TURN, 105))
            }
            return views
        }

        private fun buildWidgetPose(mode: String, t: Float): PetPoseState {
            val env = sin(t * PI).toFloat().coerceIn(0f, 1f)
            return when (mode) {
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

        private fun drawPetFrame(
            bitmap: Bitmap,
            species: PetSpecies,
            avatarStyle: AvatarStyle,
            pose: PetPoseState,
            mood: PetMood? = null,
            weatherEffect: WeatherEffect = WeatherEffect.NONE,
            weatherProgress: Float = 0.35f
        ) {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            WeatherOverlayRenderer.drawWeather(canvas, bitmap.width.toFloat(), bitmap.height.toFloat(), weatherEffect, weatherProgress)
            Pet3DRenderer.drawPet(
                canvas = canvas,
                width = bitmap.width.toFloat(),
                height = bitmap.height.toFloat(),
                species = species,
                pose = pose,
                transparentMode = true,
                avatarStyle = avatarStyle
            )
            if (mood != null) {
                MoodEffects.drawMoodBadge(canvas, bitmap.width * 0.5f, bitmap.height * 0.08f, bitmap.height * 0.14f, mood, weatherProgress)
            }
        }

        private fun drawDualFrame(
            bitmap: Bitmap,
            visitorSpecies: PetSpecies,
            visitorStyle: AvatarStyle,
            hostSpecies: PetSpecies,
            hostStyle: AvatarStyle,
            reaction: ReactionType,
            progress: Float,
            visitorMood: PetMood? = null,
            hostMood: PetMood? = null,
            weatherEffect: WeatherEffect = WeatherEffect.NONE
        ) {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            WeatherOverlayRenderer.drawWeather(canvas, bitmap.width.toFloat(), bitmap.height.toFloat(), weatherEffect, progress)
            DualSceneRenderer.drawDualScene(
                canvas = canvas,
                width = bitmap.width.toFloat(),
                height = bitmap.height.toFloat(),
                visitorSpecies = visitorSpecies,
                visitorStyle = visitorStyle,
                hostSpecies = hostSpecies,
                hostStyle = hostStyle,
                reaction = reaction,
                progress = progress,
                transparentMode = true,
                visitorMood = visitorMood,
                hostMood = hostMood
            )
        }

        private fun reactPendingIntent(
            context: Context,
            mode: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, PawsyWidgetProvider::class.java).apply {
                action = PawsyWidgetState.ACTION_WIDGET_REACT
                putExtra(PawsyWidgetState.EXTRA_REACTION_TYPE, mode)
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
