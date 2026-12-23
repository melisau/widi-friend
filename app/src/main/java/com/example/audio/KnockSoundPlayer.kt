package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes a warm, realistic triple wooden door-knock ("tak-tak-tak") sound
 * directly via PCM AudioTrack so no external audio assets or extra permissions are required.
 */
object KnockSoundPlayer {
    private const val SAMPLE_RATE = 22050

    fun playKnock(knocks: Int = 3) {
        thread(name = "pawsy_knock_sound") {
            try {
                val durationSec = 0.72
                val totalSamples = (SAMPLE_RATE * durationSec).toInt()
                val pcm = ShortArray(totalSamples)

                val hitTimes = when (knocks) {
                    1 -> listOf(0.02)
                    2 -> listOf(0.02, 0.24)
                    else -> listOf(0.02, 0.21, 0.40)
                }

                for (hitTime in hitTimes) {
                    val startSample = (hitTime * SAMPLE_RATE).toInt()
                    val hitLength = (0.11 * SAMPLE_RATE).toInt()
                    for (i in 0 until hitLength) {
                        val idx = startSample + i
                        if (idx >= totalSamples) break
                        val t = i.toDouble() / SAMPLE_RATE
                        // Woody resonant low-mid body thud + crisp transient tap
                        val envelope = exp(-t * 48.0)
                        val bodyFreq = 195.0 - t * 650.0
                        val woodTone = sin(2.0 * PI * bodyFreq.coerceAtLeast(95.0) * t)
                        val overtone = 0.42 * sin(2.0 * PI * 420.0 * t) * exp(-t * 80.0)
                        val click = 0.35 * sin(2.0 * PI * 1150.0 * t) * exp(-t * 180.0)
                        val sample = (woodTone + overtone + click) * envelope * 0.82
                        val mixed = pcm[idx] + (sample * Short.MAX_VALUE).toInt()
                        pcm[idx] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                val track = AudioTrack(
                    attrs,
                    format,
                    pcm.size * 2,
                    AudioTrack.MODE_STATIC,
                    AudioManager.AUDIO_SESSION_ID_GENERATE
                )
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((durationSec * 1000).toLong() + 120L)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Gracefully ignore audio focus / hardware unavailability
            }
        }
    }
}
