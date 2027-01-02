package com.example.reminders

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** The character taps on the glass of the screen: twice, and twice again. */
internal object ScreenTap {
    /** In step with the sound. */
    val VIBRATION = longArrayOf(0, 60, 90, 60, 390, 60, 90, 60)

    private const val SECONDS = 1.15
    private val HITS = listOf(0.02, 0.17, 0.62, 0.77)

    /** The same sound as res/raw/notify_knock.wav, for any [rate]. */
    fun samples(rate: Int): ShortArray {
        val sound = ShortArray((rate * SECONDS).toInt())
        for (hit in HITS) {
            val start = (hit * rate).toInt()
            for (i in 0 until (0.12 * rate).toInt()) {
                val t = i.toDouble() / rate
                val value = 0.55 * sin(2 * PI * 640 * t) * exp(-t * 55) +
                    0.35 * sin(2 * PI * 1710 * t) * exp(-t * 95) +
                    0.45 * sin(2 * PI * 230 * t) * exp(-t * 45)
                sound[start + i] = (value * 0.7 * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
            }
        }
        return sound
    }

    /** [speech], a WAV file, with the taps before it. Unchanged if it is not plain 16 bit sound. */
    fun before(speech: ByteArray): ByteArray {
        val input = ByteBuffer.wrap(speech).order(ByteOrder.LITTLE_ENDIAN)
        if (speech.size < 44 || String(speech, 0, 4) != "RIFF" || String(speech, 8, 4) != "WAVE") return speech
        var format: Triple<Int, Int, Int>? = null // encoding, channels, bits
        var rate = 0
        var at = 12
        while (at + 8 <= speech.size) {
            val name = String(speech, at, 4)
            // Some voices do not write how long the sound is
            val size = input.getInt(at + 4).let { if (it < 0 || it > speech.size - at - 8) speech.size - at - 8 else it }
            if (name == "fmt " && size >= 16) {
                format = Triple(input.getShort(at + 8).toInt(), input.getShort(at + 10).toInt(), input.getShort(at + 22).toInt())
                rate = input.getInt(at + 12)
            } else if (name == "data") {
                val channels = format?.second ?: return speech
                if (format.first != 1 || format.third != 16 || channels !in 1..2 || rate !in 4_000..96_000) return speech
                val taps = samples(rate)
                val tapBytes = ByteBuffer.allocate(taps.size * channels * 2).order(ByteOrder.LITTLE_ENDIAN)
                for (sample in taps) repeat(channels) { tapBytes.putShort(sample) }
                return wav(rate, channels, tapBytes.array(), speech.copyOfRange(at + 8, at + 8 + size))
            }
            at += 8 + size + size % 2
        }
        return speech
    }

    fun wav(rate: Int, channels: Int, vararg sounds: ByteArray): ByteArray {
        val length = sounds.sumOf { it.size }
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt(36 + length).put("WAVEfmt ".toByteArray())
            .putInt(16).putShort(1).putShort(channels.toShort()).putInt(rate).putInt(rate * channels * 2)
            .putShort((channels * 2).toShort()).putShort(16)
            .put("data".toByteArray()).putInt(length)
        return ByteArrayOutputStream(44 + length).apply {
            write(header.array())
            sounds.forEach { write(it) }
        }.toByteArray()
    }
}
