package com.example.model

import android.graphics.Color
import com.example.model.CharacterRig.Companion.withAlpha
import java.util.Locale

/** What a character can carry in its hand. */
enum class HeldProp {
    NONE, WATER, TEA, COFFEE, CHOCOLATE, FLOWERS, MICROPHONE, PILLS, CLOCK, PAPER_CUP, PHONE;

    companion object {
        private val WATER_WORDS = Regex("\\bwater\\b|\\bsu(yunu)? iç")

        /**
         * What somebody brings along with [reaction]. The water reminder travels as a drink with a
         * note, because the server only accepts the reaction types it knows.
         */
        fun forReaction(reaction: ReactionType?, note: String?): HeldProp = when (reaction) {
            ReactionType.FLOWER -> FLOWERS
            ReactionType.CHOCOLATE -> CHOCOLATE
            ReactionType.TEA_COFFEE ->
                if (note != null && WATER_WORDS.containsMatchIn(note.lowercase(Locale.ROOT))) WATER else TEA
            else -> NONE
        }
    }
}

/**
 * Draws [prop] standing upright in a hand at [x], [y]; [u] is the body unit of the character. With
 * [near], -1..1 for the side on which the arm is, a cup is held by its handle there.
 */
internal fun CharacterRig.heldProp(prop: HeldProp, x: Float, y: Float, u: Float, near: Float? = null) {
    if (prop == HeldProp.NONE) return
    val ink = u * 0.045f
    val outline = 0xFF3D2B24.toInt()
    canvas.save()
    canvas.translate(x, y)
    when (prop) {
        HeldProp.WATER -> {
            path.reset()
            path.moveTo(-u * 0.115f, -u * 0.25f)
            path.lineTo(u * 0.115f, -u * 0.25f)
            path.lineTo(u * 0.085f, u * 0.09f)
            path.lineTo(-u * 0.085f, u * 0.09f)
            path.close()
            canvas.drawPath(path, line(0xFF4F87A8.toInt(), ink))
            canvas.drawPath(path, fill(0xFFE6F7FF.toInt()))
            path.reset()
            path.moveTo(-u * 0.107f, -u * 0.16f)
            path.lineTo(u * 0.107f, -u * 0.16f)
            path.lineTo(u * 0.085f, u * 0.09f)
            path.lineTo(-u * 0.085f, u * 0.09f)
            path.close()
            canvas.drawPath(path, fill(0xFF5BBDEB.toInt()))
            canvas.drawLine(-u * 0.055f, -u * 0.19f, -u * 0.045f, u * 0.02f, line(withAlpha(Color.WHITE, 210), u * 0.028f))
        }
        HeldProp.TEA, HeldProp.COFFEE -> {
            val cup = if (prop == HeldProp.TEA) 0xFFE3F3E4.toInt() else 0xFFFFEBD2.toInt()
            val handle = (near ?: 1f) * u * 0.15f
            if (near != null) canvas.translate(-handle * 1.25f, u * 0.04f)
            canvas.drawCircle(handle, -u * 0.05f, u * 0.070f, line(outline, u * 0.085f))
            canvas.drawCircle(handle, -u * 0.05f, u * 0.070f, line(cup, u * 0.045f))
            canvas.drawRoundRect(-u * 0.14f, -u * 0.17f, u * 0.14f, u * 0.09f, u * 0.05f, u * 0.05f, line(outline, ink))
            canvas.drawRoundRect(-u * 0.14f, -u * 0.17f, u * 0.14f, u * 0.09f, u * 0.05f, u * 0.05f, fill(cup))
            oval(0f, -u * 0.155f, u * 0.115f, u * 0.032f, fill(if (prop == HeldProp.TEA) 0xFFC98A3C.toInt() else 0xFF6F4536.toInt()))
            val steam = line(withAlpha(Color.WHITE, 190), u * 0.026f)
            canvas.drawArc(-u * 0.09f, -u * 0.34f, -u * 0.01f, -u * 0.22f, 90f, 170f, false, steam)
            canvas.drawArc(u * 0.02f, -u * 0.36f, u * 0.10f, -u * 0.24f, 90f, 170f, false, steam)
        }
        HeldProp.CHOCOLATE -> {
            canvas.rotate(10f)
            canvas.drawRoundRect(-u * 0.12f, -u * 0.32f, u * 0.12f, u * 0.10f, u * 0.03f, u * 0.03f, line(outline, ink))
            canvas.drawRoundRect(-u * 0.12f, -u * 0.32f, u * 0.12f, u * 0.10f, u * 0.03f, u * 0.03f, fill(0xFF7A4526.toInt()))
            val groove = line(0xFF5A2F18.toInt(), u * 0.018f)
            canvas.drawLine(0f, -u * 0.31f, 0f, -u * 0.12f, groove)
            canvas.drawLine(-u * 0.11f, -u * 0.215f, u * 0.11f, -u * 0.215f, groove)
            canvas.drawRect(-u * 0.12f, -u * 0.12f, u * 0.12f, u * 0.08f, fill(0xFFE24A68.toInt()))
            canvas.drawRect(-u * 0.12f, -u * 0.12f, u * 0.12f, -u * 0.085f, fill(0xFFF4D58A.toInt()))
            heart(0f, -u * 0.01f, u * 0.055f, Color.WHITE)
        }
        HeldProp.FLOWERS -> {
            canvas.rotate(8f)
            val stem = line(0xFF4E9A53.toInt(), u * 0.032f)
            for (i in -1..1) canvas.drawLine(i * u * 0.02f, u * 0.12f, i * u * 0.13f, -u * 0.27f, stem)
            for (i in -1..1) {
                val fx = i * u * 0.135f
                val fy = -u * (0.30f + 0.07f * (1 - i * i))
                val petals = FLOWER_COLORS[i + 1]
                for (pass in 0..1) for (k in 0 until 5) {
                    val a = k / 5f * CharacterRig.TURN
                    val brush = if (pass == 0) line(outline, ink * 0.7f) else fill(petals)
                    canvas.drawCircle(fx + kotlin.math.cos(a) * u * 0.05f, fy + kotlin.math.sin(a) * u * 0.05f, u * 0.045f, brush)
                }
                canvas.drawCircle(fx, fy, u * 0.034f, fill(0xFFFFF1B8.toInt()))
            }
            path.reset()
            path.moveTo(-u * 0.12f, -u * 0.11f)
            path.lineTo(u * 0.12f, -u * 0.11f)
            path.lineTo(u * 0.035f, u * 0.15f)
            path.lineTo(-u * 0.035f, u * 0.15f)
            path.close()
            canvas.drawPath(path, line(outline, ink))
            canvas.drawPath(path, fill(0xFFFFF0D9.toInt()))
        }
        HeldProp.MICROPHONE -> {
            canvas.rotate(-24f)
            canvas.drawLine(0f, u * 0.13f, 0f, -u * 0.12f, line(outline, u * 0.115f))
            canvas.drawLine(0f, u * 0.13f, 0f, -u * 0.12f, line(0xFF59617A.toInt(), u * 0.075f))
            canvas.drawCircle(0f, -u * 0.19f, u * 0.095f, line(outline, ink))
            canvas.drawCircle(0f, -u * 0.19f, u * 0.095f, fill(0xFFD5DBE6.toInt()))
            canvas.drawLine(-u * 0.085f, -u * 0.17f, u * 0.085f, -u * 0.17f, line(0xFF8993A8.toInt(), u * 0.026f))
            canvas.drawCircle(-u * 0.03f, -u * 0.225f, u * 0.024f, fill(Color.WHITE))
        }
        HeldProp.PILLS -> {
            // An amber bottle with a white cap and a label
            canvas.drawRoundRect(-u * 0.125f, -u * 0.22f, u * 0.125f, u * 0.10f, u * 0.045f, u * 0.045f, line(outline, ink))
            canvas.drawRoundRect(-u * 0.125f, -u * 0.22f, u * 0.125f, u * 0.10f, u * 0.045f, u * 0.045f, fill(0xFFFF9F43.toInt()))
            canvas.drawRoundRect(-u * 0.145f, -u * 0.32f, u * 0.145f, -u * 0.20f, u * 0.035f, u * 0.035f, line(outline, ink))
            canvas.drawRoundRect(-u * 0.145f, -u * 0.32f, u * 0.145f, -u * 0.20f, u * 0.035f, u * 0.035f, fill(Color.WHITE))
            canvas.drawRect(-u * 0.125f, -u * 0.145f, u * 0.125f, u * 0.045f, fill(0xFFFFFDF7.toInt()))
            val cross = line(0xFFE24A68.toInt(), u * 0.045f)
            canvas.drawLine(-u * 0.05f, -u * 0.05f, u * 0.05f, -u * 0.05f, cross)
            canvas.drawLine(0f, -u * 0.10f, 0f, 0f, cross)
        }
        HeldProp.CLOCK -> {
            // An alarm clock with two bells
            val cy = -u * 0.12f
            for (side in floatArrayOf(-1f, 1f)) {
                canvas.drawCircle(side * u * 0.12f, cy - u * 0.17f, u * 0.062f, line(outline, ink))
                canvas.drawCircle(side * u * 0.12f, cy - u * 0.17f, u * 0.062f, fill(0xFFFFC94D.toInt()))
                canvas.drawLine(side * u * 0.10f, cy + u * 0.15f, side * u * 0.15f, cy + u * 0.21f, line(outline, u * 0.05f))
            }
            canvas.drawCircle(0f, cy, u * 0.18f, line(outline, ink))
            canvas.drawCircle(0f, cy, u * 0.18f, fill(0xFFFF6B7F.toInt()))
            canvas.drawCircle(0f, cy, u * 0.13f, fill(Color.WHITE))
            val hand = line(outline, u * 0.032f)
            canvas.drawLine(0f, cy, 0f, cy - u * 0.085f, hand)
            canvas.drawLine(0f, cy, u * 0.06f, cy + u * 0.025f, hand)
        }
        HeldProp.PAPER_CUP -> {
            fun cup(top: Float, bottom: Float, wTop: Float, wBottom: Float) {
                path.reset()
                path.moveTo(-u * wTop, u * top)
                path.lineTo(u * wTop, u * top)
                path.lineTo(u * wBottom, u * bottom)
                path.lineTo(-u * wBottom, u * bottom)
                path.close()
            }
            cup(-0.24f, 0.14f, 0.120f, 0.088f)
            canvas.drawPath(path, line(outline, ink))
            canvas.drawPath(path, fill(0xFFFFFBF3.toInt()))
            cup(-0.13f, 0.06f, 0.111f, 0.095f)
            canvas.drawPath(path, fill(0xFFC49A6C.toInt()))
            canvas.drawRoundRect(-u * 0.140f, -u * 0.285f, u * 0.140f, -u * 0.225f, u * 0.02f, u * 0.02f, line(outline, ink))
            canvas.drawRoundRect(-u * 0.105f, -u * 0.330f, u * 0.105f, -u * 0.260f, u * 0.02f, u * 0.02f, line(outline, ink))
            canvas.drawRoundRect(-u * 0.105f, -u * 0.330f, u * 0.105f, -u * 0.260f, u * 0.02f, u * 0.02f, fill(0xFFF3ECE1.toInt()))
            canvas.drawRoundRect(-u * 0.140f, -u * 0.285f, u * 0.140f, -u * 0.225f, u * 0.02f, u * 0.02f, fill(0xFFF3ECE1.toInt()))
        }
        HeldProp.PHONE -> {
            canvas.rotate(10f)
            canvas.drawRoundRect(-u * 0.115f, -u * 0.30f, u * 0.115f, u * 0.12f, u * 0.04f, u * 0.04f, line(outline, ink))
            canvas.drawRoundRect(-u * 0.115f, -u * 0.30f, u * 0.115f, u * 0.12f, u * 0.04f, u * 0.04f, fill(0xFF565D70.toInt()))
            canvas.drawRoundRect(-u * 0.088f, -u * 0.255f, u * 0.088f, u * 0.075f, u * 0.015f, u * 0.015f, fill(0xFFBFE0F2.toInt()))
            canvas.drawLine(-u * 0.05f, -u * 0.05f, u * 0.04f, -u * 0.20f, line(withAlpha(Color.WHITE, 170), u * 0.03f))
        }
        HeldProp.NONE -> Unit
    }
    canvas.restore()
}

private val FLOWER_COLORS = intArrayOf(0xFFFF6B9A.toInt(), 0xFFFFC94D.toInt(), 0xFFFF8E72.toInt())
