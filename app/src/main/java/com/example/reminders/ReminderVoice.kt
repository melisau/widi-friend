package com.example.reminders

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.model.HeldProp
import com.example.model.PetSpecies
import com.example.notifications.CharacterCard
import com.example.notifications.PopupChannel
import com.example.pomodoro.Pomodoro
import com.example.widget.PawsyWidgetState
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import kotlin.concurrent.thread

/** Its own class, so that it never meets the provider of a library. */
class VoiceFileProvider : FileProvider(R.xml.voice_paths)

/**
 * Reminders that the character says aloud. Android silences apps that play sound in the background,
 * so the phone's voice records every sentence beforehand, and the recording is the sound of the
 * notification. It therefore follows the volume, the silent mode and "do not disturb" by itself.
 * Without a recording the reminder comes with the usual sound.
 */
object ReminderVoice {
    enum class State { READY, PREPARING, NO_VOICE }

    private const val TAG = "ReminderVoice"
    private const val PREFS = "reminder_voice"
    private const val KEY_ON = "on"
    private const val KEY_STATE = "state"
    private const val FOLDER = "voice"
    private const val OLD_MS = 10 * 60_000L
    private const val SYSTEM_UI = "com.android.systemui"

    private val channel = PopupChannel(
        id = "reminders_voice",
        nameRes = R.string.voice_channel_name,
        descriptionRes = R.string.voice_channel_description,
        sound = R.raw.notify_knock,
        vibration = ScreenTap.VIBRATION,
        soundFile = ::playedUri
    )

    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isOn(context: Context) = prefs(context).getBoolean(KEY_ON, false)

    fun state(context: Context): State =
        State.entries.firstOrNull { it.name == prefs(context).getString(KEY_STATE, null) } ?: State.PREPARING

    /** Switched on, the character introduces itself, which also shows whether it can be heard. */
    fun turn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_ON, on).putString(KEY_STATE, State.PREPARING.name).apply()
        if (on) prepare(context, whenReady = { sayHello(context) }) else folder(context).deleteRecursively()
    }

    fun forget(context: Context) {
        prefs(context).edit().clear().apply()
        folder(context).deleteRecursively()
    }

    /** The channel that says [text], or [usual] if the voice is off or has no recording of it. */
    internal fun channelFor(context: Context, text: String, usual: PopupChannel): PopupChannel {
        if (!isOn(context)) return usual
        val recording = recording(context, text)
        if (!recording.exists()) return usual
        return try {
            // A new file under the same name: one that is being played goes on undisturbed
            val next = File(folder(context), "${UUID.randomUUID()}.part")
            recording.copyTo(next)
            if (!next.renameTo(played(context))) throw IOException("Could not replace the recording")
            context.grantUriPermission(SYSTEM_UI, playedUri(context), Intent.FLAG_GRANT_READ_URI_PERMISSION)
            channel
        } catch (e: IOException) {
            Log.w(TAG, "Without the voice this time", e)
            usual
        } catch (e: SecurityException) {
            Log.w(TAG, "Without the voice this time", e)
            usual
        }
    }

    fun hello(context: Context): String = context.getString(
        R.string.voice_hello, PawsyWidgetState.home(context)?.name ?: context.getString(R.string.app_name)
    )

    private fun sayHello(context: Context) {
        if (!isOn(context) || !ReminderNotification.isAllowed(context)) return
        val text = hello(context)
        val notification = ReminderNotification
            .ownCharacterSays(context, context.getString(R.string.voice_title), text, CharacterCard.CORAL, HeldProp.CLOCK)
            .builder(context, channelFor(context, text, channel))
            .setAutoCancel(true)
            .setTimeoutAfter(15_000)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(TAG, 0, notification)
        } catch (_: SecurityException) {
            // The permission was just taken away
        }
    }

    /** Everything that may have to be said. */
    private fun sentences(context: Context): Set<String> = buildSet {
        add(hello(context))
        Reminders.all(context).filter { it.isOn }.mapTo(this) { it.message(context) }
        addAll(Pomodoro.sentences(context))
    }

    /** Records what is missing and throws away what is no longer needed. */
    fun prepare(context: Context, whenReady: () -> Unit = {}) {
        if (!isOn(context)) return
        val app = context.applicationContext
        val wanted = sentences(app).associateBy { recording(app, it) }
        val now = System.currentTimeMillis()
        folder(app).mkdirs()
        folder(app).listFiles().orEmpty().forEach { file ->
            val isOld = if (file.name.endsWith(".part")) now - file.lastModified() > OLD_MS
            else file !in wanted && file != played(app)
            if (isOld) file.delete()
        }
        val missing = wanted.filterKeys { !it.exists() }
        if (missing.isEmpty()) {
            finish(app, State.READY)
            whenReady()
        } else record(app, missing, whenReady)
    }

    private fun finish(context: Context, state: State) = prefs(context).edit().putString(KEY_STATE, state.name).apply()

    private fun record(context: Context, missing: Map<File, String>, whenReady: () -> Unit) {
        var engine: TextToSpeech? = null
        val open = missing.keys.associateBy { it.name }.toMutableMap()
        val parts = missing.keys.associate { it.name to File(folder(context), "${UUID.randomUUID()}.part") }
        var failed = false

        // The answers come on threads of the phone's voice
        fun answered(name: String?, works: Boolean) {
            val isLast = synchronized(open) {
                val target = open.remove(name) ?: return
                val part = parts.getValue(target.name)
                // Switched off or forgotten in the meantime: nothing stays
                if (!isOn(context)) part.delete()
                else if (!works || !save(part, target)) failed = true
                open.isEmpty()
            }
            if (!isLast) return
            engine?.shutdown()
            if (!isOn(context)) return
            finish(context, if (failed) State.NO_VOICE else State.READY)
            if (!failed) whenReady()
        }

        engine = TextToSpeech(context) { status ->
            // Not on the main thread: looking for the voices takes a moment
            thread(name = "reminder_voice") {
                val voice = engine
                val language = language(context)
                if (status != TextToSpeech.SUCCESS || voice == null || voice.setLanguage(language) < TextToSpeech.LANG_AVAILABLE || !staysOnPhone(voice, language)) {
                    voice?.shutdown()
                    finish(context, State.NO_VOICE)
                    return@thread
                }
                voice.setPitch(pitch(context))
                voice.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) = answered(utteranceId, true)
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) = answered(utteranceId, false)
                    override fun onError(utteranceId: String?, errorCode: Int) = answered(utteranceId, false)
                })
                for ((file, text) in missing) {
                    val accepted = voice.synthesizeToFile(text, Bundle(), parts.getValue(file.name), file.name)
                    if (accepted != TextToSpeech.SUCCESS) answered(file.name, false)
                }
            }
        }
    }

    /** Reminders are private: a voice that sends the words over the internet is not used. */
    private fun staysOnPhone(engine: TextToSpeech, language: Locale): Boolean {
        if (engine.voice?.isNetworkConnectionRequired != true) return true
        val local = engine.voices.orEmpty().firstOrNull { it.locale.language == language.language && !it.isNetworkConnectionRequired }
        return local != null && engine.setVoice(local) == TextToSpeech.SUCCESS
    }

    private fun save(part: File, target: File): Boolean = try {
        part.writeBytes(ScreenTap.before(part.readBytes()))
        part.length() > 0 && part.renameTo(target)
    } catch (e: IOException) {
        Log.w(TAG, "Could not keep a recording", e)
        false
    }

    /** The app speaks Turkish or English, whatever the phone speaks. */
    private fun language(context: Context): Locale =
        Locale.forLanguageTag(context.getString(R.string.voice_language))

    private fun pitch(context: Context): Float = when (PawsyWidgetState.home(context)?.species) {
        PetSpecies.BOY -> 0.85f
        PetSpecies.GIRL, null -> 1.15f
        else -> 1.45f
    }

    private fun folder(context: Context) = File(context.filesDir, FOLDER)

    /** What the notification plays. Its channel can never get another address, so the content changes. */
    private fun played(context: Context) = File(folder(context), "now.wav")

    private fun playedUri(context: Context): Uri = Uri.parse("content://${context.packageName}.voice/$FOLDER/now.wav")

    internal fun recording(context: Context, text: String): File {
        val key = "${language(context)}|${pitch(context)}|$text"
        val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).take(12).joinToString("") { "%02x".format(it) }
        return File(folder(context), "$hash.wav")
    }
}
