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
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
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

    const val ACTION_WIDGET_REACT = "com.aistudio.pawsypet.ACTION_WIDGET_REACT"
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
        refreshAll(context)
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
            message = prefs.getString(KEY_MESSAGE, "Tap Pücük, Knock, or Walk!") ?: "Tap Pücük, Knock, or Walk!",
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
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_WEATHER_EFFECT, effect.name).apply()
        refreshAll(context)
    }

    fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, PawsyWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isNotEmpty()) {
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
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == PawsyWidgetState.ACTION_WIDGET_REACT) {
            val mode = intent.getStringExtra(PawsyWidgetState.EXTRA_REACTION_TYPE) ?: PawsyWidgetState.MODE_WAVE
            val current = PawsyWidgetState.read(context)
            val labelText = when (mode) {
                PawsyWidgetState.MODE_KISS -> "${current.title}: Mwah! Pücük!"
                PawsyWidgetState.MODE_KNOCK -> "${current.title}: Knock knock!"
                PawsyWidgetState.MODE_ANGRY -> "${current.title}: Hmph!"
                PawsyWidgetState.MODE_WALK -> "${current.title} is strolling!"
                PawsyWidgetState.MODE_TURN -> "${current.title} turned around!"
                else -> "${current.title}: Hii!"
            }

            if (mode == PawsyWidgetState.MODE_KNOCK) {
                KnockSoundPlayer.playKnock(3)
            }

            // Persist the latest label without forcing the app open — animate RIGHT ON the home screen!
            val reactionEnum = when (mode) {
                PawsyWidgetState.MODE_KISS -> ReactionType.KISS
                PawsyWidgetState.MODE_KNOCK -> ReactionType.VISIT
                PawsyWidgetState.MODE_ANGRY -> ReactionType.ANGRY
                PawsyWidgetState.MODE_WAVE -> ReactionType.GREETING
                else -> null
            }
            val prefs = context.getSharedPreferences("pawsy_widget_prefs", Context.MODE_PRIVATE)
            prefs.edit()
                .putString("widget_message", labelText)
                .putString("widget_reaction", reactionEnum?.name ?: "")
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PawsyWidgetProvider::class.java))
            if (ids.isEmpty()) return

            val gen = animationGeneration.incrementAndGet()
            val pendingResult = goAsync()
            val appCtx = context.applicationContext

            thread(name = "pawsy_widget_anim") {
                try {
                    val frames = 22
                    val frameDelayMs = 110L
                    for (i in 0..frames) {
                        if (animationGeneration.get() != gen) break
                        val t = i.toFloat() / frames.toFloat()
                        val pose = buildWidgetPose(mode, t)
                        val bitmap = renderTransparentWidgetFrame(current.species, current.avatarStyle, pose, current.mood, current.weatherEffect, t)
                        pushFrame(appCtx, manager, ids, bitmap, labelText)
                        if (i < frames) {
                            Thread.sleep(frameDelayMs)
                        }
                    }
                    // Settle cleanly back to front-facing idle pose with the final message
                    if (animationGeneration.get() == gen) {
                        val idleBitmap = renderTransparentWidgetFrame(
                            current.species,
                            current.avatarStyle,
                            PetPoseState(yawDeg = 0f, walkX = 0f, tailWag = 0.4f),
                            current.mood,
                            current.weatherEffect,
                            0.35f
                        )
                        pushFrame(appCtx, manager, ids, idleBitmap, labelText)
                    }
                } catch (_: InterruptedException) {
                    // Superseded by a newer tap
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        private const val BITMAP_WIDTH = 720
        private const val BITMAP_HEIGHT = 250
        private val animationGeneration = AtomicInteger(0)

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val state = PawsyWidgetState.read(context)
            val bitmap = if (state.isDualScene && state.companionSpecies != null && state.reactionType != null) {
                renderTransparentDualFrame(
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
                renderTransparentWidgetFrame(state.species, state.avatarStyle, moodPose, state.mood, state.weatherEffect, 0.35f)
            }
            val message = state.message.ifBlank { state.title }
            pushFrame(context, appWidgetManager, appWidgetIds, bitmap, message)
        }

        private fun pushFrame(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            bitmap: Bitmap,
            message: String
        ) {
            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_pawsy)
                views.setTextViewText(R.id.widget_message, message)
                views.setImageViewBitmap(R.id.widget_pet_image, bitmap)

                val openAppIntent = PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_message, openAppIntent)
                views.setOnClickPendingIntent(R.id.widget_pet_image, reactPendingIntent(context, PawsyWidgetState.MODE_KNOCK, 201))
                views.setOnClickPendingIntent(R.id.widget_btn_wave, reactPendingIntent(context, PawsyWidgetState.MODE_WAVE, 101))
                views.setOnClickPendingIntent(R.id.widget_btn_kiss, reactPendingIntent(context, PawsyWidgetState.MODE_KISS, 102))
                views.setOnClickPendingIntent(R.id.widget_btn_knock, reactPendingIntent(context, PawsyWidgetState.MODE_KNOCK, 106))
                views.setOnClickPendingIntent(R.id.widget_btn_angry, reactPendingIntent(context, PawsyWidgetState.MODE_ANGRY, 103))
                views.setOnClickPendingIntent(R.id.widget_btn_walk, reactPendingIntent(context, PawsyWidgetState.MODE_WALK, 104))
                views.setOnClickPendingIntent(R.id.widget_btn_turn, reactPendingIntent(context, PawsyWidgetState.MODE_TURN, 105))

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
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

        private fun renderTransparentWidgetFrame(
            species: PetSpecies,
            avatarStyle: AvatarStyle,
            pose: PetPoseState,
            mood: PetMood? = null,
            weatherEffect: WeatherEffect = WeatherEffect.NONE,
            weatherProgress: Float = 0.35f
        ): Bitmap {
            val bitmap = Bitmap.createBitmap(BITMAP_WIDTH, BITMAP_HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            WeatherOverlayRenderer.drawWeather(canvas, BITMAP_WIDTH.toFloat(), BITMAP_HEIGHT.toFloat(), weatherEffect, weatherProgress)
            Pet3DRenderer.drawPet(
                canvas = canvas,
                width = BITMAP_WIDTH.toFloat(),
                height = BITMAP_HEIGHT.toFloat(),
                species = species,
                pose = pose,
                transparentMode = true,
                avatarStyle = avatarStyle
            )
            if (mood != null) {
                MoodEffects.drawMoodBadge(canvas, BITMAP_WIDTH * 0.5f, BITMAP_HEIGHT * 0.08f, BITMAP_HEIGHT * 0.14f, mood, weatherProgress)
            }
            return bitmap
        }

        private fun renderTransparentDualFrame(
            visitorSpecies: PetSpecies,
            visitorStyle: AvatarStyle,
            hostSpecies: PetSpecies,
            hostStyle: AvatarStyle,
            reaction: ReactionType,
            progress: Float,
            visitorMood: PetMood? = null,
            hostMood: PetMood? = null,
            weatherEffect: WeatherEffect = WeatherEffect.NONE
        ): Bitmap {
            val bitmap = Bitmap.createBitmap(BITMAP_WIDTH, BITMAP_HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            WeatherOverlayRenderer.drawWeather(canvas, BITMAP_WIDTH.toFloat(), BITMAP_HEIGHT.toFloat(), weatherEffect, progress)
            DualSceneRenderer.drawDualScene(
                canvas = canvas,
                width = BITMAP_WIDTH.toFloat(),
                height = BITMAP_HEIGHT.toFloat(),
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
            return bitmap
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
