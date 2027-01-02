package com.example.reminders

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.test.core.app.ApplicationProvider
import com.example.R
import org.robolectric.shadows.ShadowTextToSpeech
import java.util.Locale
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
class ReminderVoiceTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val pill = Reminder(kind = ReminderKind.MEDICINE, text = "Vitamin D", start = 540)

    @Before
    fun allowNotifications() = shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun switchOn() = ReminderVoice.prefs(context).edit().putBoolean("on", true).commit()

    private fun record(text: String, sound: ByteArray) =
        ReminderVoice.recording(context, text).apply { parentFile!!.mkdirs() }.writeBytes(sound)

    private fun channelOf(reminder: Reminder): NotificationChannel {
        manager.cancelAll()
        ReminderNotification.show(context, reminder)
        return manager.getNotificationChannel(shadowOf(manager).allNotifications.single().channelId)
    }

    @Test
    fun `the recording is the sound of the notification, and the phone may read it`() {
        switchOn()
        record("Vitamin D", byteArrayOf(1, 2, 3))
        val channel = channelOf(pill)
        assertEquals("reminders_voice", channel.id)
        assertEquals("content://${context.packageName}.voice/voice/now.wav", channel.sound.toString())
        assertArrayEquals(byteArrayOf(1, 2, 3), context.contentResolver.openInputStream(channel.sound)!!.use { it.readBytes() })

        record("Water", byteArrayOf(4))
        channelOf(pill.copy(text = "Water"))
        assertArrayEquals("The next one says something else", byteArrayOf(4), context.contentResolver.openInputStream(channel.sound)!!.use { it.readBytes() })
    }

    @Test
    fun `without the voice or a recording the character only knocks`() {
        record("Vitamin D", byteArrayOf(1))
        assertEquals("reminders_knock", channelOf(pill).id)
        switchOn()
        val knock = channelOf(pill.copy(text = "Not recorded"))
        assertEquals("reminders_knock", knock.id)
        assertEquals("android.resource://${context.packageName}/raw/notify_knock", knock.sound.toString())
    }

    @Test
    fun `who made reminders quiet keeps them quiet`() {
        manager.createNotificationChannel(NotificationChannel("reminders_popup", "Reminders", NotificationManager.IMPORTANCE_LOW))
        assertEquals(NotificationManager.IMPORTANCE_LOW, channelOf(pill).importance)
    }

    @Test
    fun `it records what it has to say, and tells when the phone has no voice`() {
        Reminders.save(context, pill)
        ShadowTextToSpeech.addLanguageAvailability(Locale.forLanguageTag("en"))
        ReminderVoice.turn(context, true)
        assertEquals(ReminderVoice.State.PREPARING, ReminderVoice.state(context))
        val voice = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        voice.onInitListener.onInit(TextToSpeech.ERROR)
        val end = System.currentTimeMillis() + 5_000
        while (ReminderVoice.state(context) == ReminderVoice.State.PREPARING && System.currentTimeMillis() < end) Thread.sleep(10)
        assertEquals(ReminderVoice.State.NO_VOICE, ReminderVoice.state(context))

        ReminderVoice.turn(context, true)
        shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).run {
            simulateSynthesizeToFileResult(TextToSpeech.SUCCESS)
            onInitListener.onInit(TextToSpeech.SUCCESS)
        }
        val again = System.currentTimeMillis() + 5_000
        while (shadowOf(manager).size() == 0 && System.currentTimeMillis() < again) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertEquals(ReminderVoice.State.READY, ReminderVoice.state(context))
        assertTrue(ReminderVoice.recording(context, "Vitamin D").exists())
        val hello = shadowOf(manager).allNotifications.single()
        assertEquals("It can be heard at once", "reminders_voice", hello.channelId)
    }

    private fun voice(name: String, quality: Int, online: Boolean = false, language: String = "en", vararg features: String) =
        ShadowTextToSpeech.addVoice(Voice(name, Locale.forLanguageTag(language), quality, Voice.LATENCY_NORMAL, online, setOf(*features)))

    /** Lets the phone's voice record everything and returns the one it used. */
    private fun recordedWith(start: () -> Unit): String {
        manager.cancelAll()
        start()
        val engine = ShadowTextToSpeech.getLastTextToSpeechInstance()
        shadowOf(engine).simulateSynthesizeToFileResult(TextToSpeech.SUCCESS)
        shadowOf(engine).onInitListener.onInit(TextToSpeech.SUCCESS)
        val end = System.currentTimeMillis() + 5_000
        while (shadowOf(manager).size() == 0 && System.currentTimeMillis() < end) Thread.sleep(10)
        assertEquals("It says hello", 1, shadowOf(manager).size())
        return shadowOf(engine).currentVoice.name
    }

    @Test
    fun `the best voice that stays on the phone speaks, until another one is picked`() {
        ShadowTextToSpeech.addLanguageAvailability(Locale.forLanguageTag("en"))
        voice("en-language", Voice.QUALITY_VERY_HIGH)
        voice("plain", Voice.QUALITY_NORMAL)
        voice("good", Voice.QUALITY_HIGH)
        voice("online", Voice.QUALITY_VERY_HIGH, online = true)
        voice("turkish", Voice.QUALITY_VERY_HIGH, language = "tr")
        voice("missing", Voice.QUALITY_VERY_HIGH, features = arrayOf(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))
        assertEquals("good", recordedWith { ReminderVoice.turn(context, true) })
        assertEquals(listOf("good", "plain"), ReminderVoice.voices(context))
        assertEquals("plain", recordedWith { ReminderVoice.choose(context, "plain") })
        assertEquals("plain", ReminderVoice.voice(context))
    }

    @Test
    fun `switched off nothing that was said stays on the phone`() {
        switchOn()
        record("Vitamin D", byteArrayOf(1))
        ReminderVoice.turn(context, false)
        assertFalse(ReminderVoice.recording(context, "Vitamin D").exists())
        assertFalse(ReminderVoice.isOn(context))
    }

    @Test
    fun `the knocks come before the words, in the format of the voice`() {
        val words = ByteArray(4_800) { 7 }
        val sound = ScreenTap.before(ScreenTap.wav(24_000, 1, words))
        val header = ByteBuffer.wrap(sound).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(24_000, header.getInt(24))
        val length = ScreenTap.samples(24_000).size * 2 + words.size
        assertEquals(length, header.getInt(40))
        assertEquals(44 + length, sound.size)
        assertArrayEquals(words, sound.copyOfRange(sound.size - words.size, sound.size))
        assertTrue("Something can be heard", ScreenTap.samples(24_000).max() > 10_000)
        assertArrayEquals("Unknown formats stay as they are", words, ScreenTap.before(words))
    }

    @Test
    fun `the sound in the app is the same knock`() {
        val raw = context.resources.openRawResource(R.raw.notify_knock).use { it.readBytes() }
        val samples = ScreenTap.samples(22_050)
        assertEquals(44 + samples.size * 2, raw.size)
        val stored = ByteBuffer.wrap(raw, 44, raw.size - 44).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        assertTrue(samples.all { kotlin.math.abs(it - stored.get()) <= 2 })
    }
}
