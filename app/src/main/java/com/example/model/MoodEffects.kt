package com.example.model

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Applies ambient mood-driven pose adjustments and cozy vector overlays so a character
 * naturally expresses its selected daily mood (even while idle or visiting a friend!).
 */
object MoodEffects {

    fun applyMoodToPose(
        mood: PetMood?,
        base: PetPoseState,
        phase: Float // continuous 0..2*PI loop or 0..1 progress
    ): PetPoseState {
        if (mood == null) return base
        // Don't overpower intense active reactions like angry stomp or kiss pucker
        val activeBoost = max(base.kissAmount, max(base.angryAmount, max(base.hugAmount, base.waveStrength)))
        val weight = (1f - activeBoost * 0.65f).coerceIn(0.25f, 1f)

        return when (mood) {
            PetMood.HAPPY -> base.copy(
                hopOffset = base.hopOffset + abs(sin(phase)) * 0.08f * weight,
                tailWag = base.tailWag + sin(phase) * 0.8f
            )
            PetMood.MOTIVATED -> base.copy(
                hopOffset = base.hopOffset + abs(sin(phase * 1.5f)) * 0.14f * weight,
                sparkleAmount = max(base.sparkleAmount, 0.42f * weight),
                squashY = base.squashY * (1f + 0.03f * sin(phase * 1.5f) * weight),
                tailWag = base.tailWag + sin(phase * 2f) * 1.1f
            )
            PetMood.EXCITED -> base.copy(
                hopOffset = base.hopOffset + abs(sin(phase * 2f)) * 0.20f * weight,
                sparkleAmount = max(base.sparkleAmount, 0.55f * weight),
                tailWag = base.tailWag + sin(phase * 3f) * 1.6f
            )
            PetMood.LOVED -> base.copy(
                squashX = base.squashX * (1f + 0.03f * abs(sin(phase)) * weight),
                tailWag = base.tailWag + sin(phase) * 1.1f
            )
            PetMood.UNHAPPY -> base.copy(
                squashY = base.squashY * (1f - 0.04f * weight),
                sadAmount = 0.6f,
                lookY = base.lookY + 0.35f * weight,
                blinkAmount = max(base.blinkAmount, 0.22f * weight)
            )
            PetMood.SAD -> base.copy(
                squashY = base.squashY * (1f - 0.06f * weight),
                sadAmount = 1f,
                lookY = base.lookY + 0.48f * weight,
                blinkAmount = max(base.blinkAmount, 0.34f * weight)
            )
            PetMood.NERVOUS -> base.copy(
                yawDeg = base.yawDeg + sin(phase * 4f) * 6f * weight,
                lookX = base.lookX + sin(phase * 2f) * 0.35f * weight,
                hopOffset = base.hopOffset + abs(sin(phase * 4f)) * 0.04f * weight
            )
            PetMood.GRUMPY -> base.copy(
                // Stays angry whatever it does: whoever gets the visit has to see it.
                angryAmount = max(base.angryAmount, 0.55f),
                yawDeg = base.yawDeg + sin(phase * 2f) * 5f * weight
            )
            PetMood.SLEEPY -> base.copy(
                blinkAmount = max(base.blinkAmount, 0.85f * weight),
                squashY = base.squashY * (1f - 0.03f * sin(phase) * weight)
            )
            PetMood.WAKING -> base.copy(blinkAmount = max(base.blinkAmount, 0.40f * weight))
            PetMood.GREETING, PetMood.WORKING, PetMood.DANCING -> base // IdleLife decides
        }
    }

    /**
     * The badge of a character drawn alone with [pose] on a [width] x [height] stage. It follows the
     * head to the side or down to the floor, and somebody asleep gets the "Z".
     */
    fun drawMoodBadgeFor(canvas: Canvas, width: Float, height: Float, pose: PetPoseState, mood: PetMood?, progress: Float) {
        val body = min(width * 0.42f, height * 0.34f)
        val lying = pose.lieAmount
        val x = width * 0.5f + pose.walkX * max(0f, width * 0.5f - body * 1.1f) - body * 0.95f * lying - pose.leanAmount * body * 0.15f
        val y = height * 0.08f + (height * 0.80f - body * 1.75f) * lying
        val shown = if (lying > 0.6f && pose.blinkAmount > 0.6f) PetMood.SLEEPY else mood
        drawMoodBadge(canvas, x, y, min(width, height) * 0.14f, shown, progress)
    }

    /**
     * Draws subtle floating ambient mood particles above a single character (solo OR inside a dual scene).
     */
    fun drawMoodBadge(
        canvas: Canvas,
        centerX: Float,
        topY: Float,
        unit: Float,
        mood: PetMood?,
        progress: Float
    ) {
        if (mood == null) return
        val p = progress % 1f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val ink = Color.parseColor("#3D2B24")

        when (mood) {
            PetMood.SAD, PetMood.UNHAPPY -> {
                // Cute little soft rain cloud + falling droplets
                val cloudColor = if (mood == PetMood.SAD) Color.parseColor("#90B4CE") else Color.parseColor("#B0BEC5")
                val cx = centerX + unit * 0.35f
                val cy = topY + unit * 0.14f + sin(p * PI * 2f).toFloat() * unit * 0.05f
                paint.color = cloudColor
                canvas.drawCircle(cx - unit * 0.18f, cy + unit * 0.04f, unit * 0.16f, paint)
                canvas.drawCircle(cx, cy - unit * 0.06f, unit * 0.21f, paint)
                canvas.drawCircle(cx + unit * 0.20f, cy + unit * 0.04f, unit * 0.15f, paint)
                canvas.drawRoundRect(
                    RectF(cx - unit * 0.22f, cy + unit * 0.04f, cx + unit * 0.22f, cy + unit * 0.20f),
                    unit * 0.08f, unit * 0.08f, paint
                )
                // Falling teardrops
                paint.color = Color.parseColor("#64B5F6")
                for (i in 0 until 2) {
                    val dropP = (p + i * 0.5f) % 1f
                    val dx = cx + (if (i == 0) -0.10f else 0.10f) * unit
                    val dy = cy + unit * (0.24f + dropP * 0.35f)
                    canvas.drawCircle(dx, dy, unit * 0.055f, paint)
                }
            }
            PetMood.NERVOUS -> {
                // Animated comic sweat drop bobbing next to head
                val sx = centerX + unit * 0.55f
                val sy = topY + unit * 0.32f + sin(p * PI * 4f).toFloat() * unit * 0.05f
                val r = unit * 0.16f
                val path = Path().apply {
                    moveTo(sx, sy - r * 1.4f)
                    quadTo(sx + r, sy + r * 0.2f, sx, sy + r * 0.9f)
                    quadTo(sx - r, sy + r * 0.2f, sx, sy - r * 1.4f)
                    close()
                }
                paint.color = Color.parseColor("#81D4FA")
                canvas.drawPath(path, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(1.2f, unit * 0.03f)
                paint.color = ink
                canvas.drawPath(path, paint)
                paint.style = Paint.Style.FILL
            }
            PetMood.LOVED -> {
                // Sweet tiny floating pink hearts
                for (i in 0 until 2) {
                    val hp = (p + i * 0.5f) % 1f
                    val hx = centerX + (if (i == 0) -0.35f else 0.38f) * unit
                    val hy = topY + unit * (0.35f - hp * 0.42f)
                    val s = unit * (0.16f + (1f - hp) * 0.08f)
                    paint.color = withAlpha(Color.parseColor("#FF5C8A"), ((1f - hp) * 240).toInt())
                    drawHeart(canvas, hx, hy, s, paint)
                }
            }
            PetMood.MOTIVATED, PetMood.EXCITED -> {
                // Bright golden sparkle stars orbiting!
                val color = if (mood == PetMood.MOTIVATED) Color.parseColor("#26A69A") else Color.parseColor("#FFD166")
                for (i in 0 until 2) {
                    val sp = (p + i * 0.5f) % 1f
                    val sx = centerX + cos(sp * PI * 2f).toFloat() * unit * 0.52f
                    val sy = topY + unit * 0.22f + sin(sp * PI * 2f).toFloat() * unit * 0.14f
                    drawFourStar(canvas, sx, sy, unit * 0.16f, color, paint)
                }
            }
            PetMood.SLEEPY -> {
                // Floating dreamy "Z"
                paint.color = Color.parseColor("#7986CB")
                paint.textSize = max(12f, unit * 0.38f)
                paint.isFakeBoldText = true
                val zx = centerX + unit * 0.42f + p * unit * 0.18f
                val zy = topY + unit * (0.35f - p * 0.35f)
                paint.alpha = ((1f - p * 0.7f) * 245).toInt()
                canvas.drawText("Z", zx, zy, paint)
                paint.textSize = max(10f, unit * 0.26f)
                canvas.drawText("z", zx + unit * 0.20f, zy + unit * 0.16f, paint)
                paint.alpha = 255
            }
            PetMood.GRUMPY -> {
                // Small comic anger cross
                val ax = centerX + unit * 0.52f
                val ay = topY + unit * 0.22f
                val r = unit * (0.14f + sin(p * PI * 4f).toFloat() * 0.03f)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(1.6f, unit * 0.055f)
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = Color.parseColor("#E63946")
                canvas.drawArc(RectF(ax - r, ay - r, ax, ay), 10f, 70f, false, paint)
                canvas.drawArc(RectF(ax, ay - r, ax + r, ay), 100f, 70f, false, paint)
                canvas.drawArc(RectF(ax, ay, ax + r, ay + r), 190f, 70f, false, paint)
                canvas.drawArc(RectF(ax - r, ay, ax, ay + r), 280f, 70f, false, paint)
                paint.style = Paint.Style.FILL
            }
            PetMood.HAPPY -> {
                val sx = centerX + unit * 0.48f
                val sy = topY + unit * 0.20f + sin(p * PI * 2f).toFloat() * unit * 0.06f
                drawFourStar(canvas, sx, sy, unit * 0.13f, Color.parseColor("#FFD166"), paint)
            }
            PetMood.WORKING -> {
                // Thinking: three dots in a small bubble
                val x = centerX + unit * 0.62f
                val y = topY + unit * 0.16f
                paint.color = Color.WHITE
                canvas.drawRoundRect(x - unit * 0.34f, y - unit * 0.17f, x + unit * 0.34f, y + unit * 0.17f, unit * 0.17f, unit * 0.17f, paint)
                canvas.drawCircle(x - unit * 0.30f, y + unit * 0.24f, unit * 0.06f, paint)
                for (i in 0..2) {
                    paint.color = withAlpha(Color.parseColor("#3F7CAC"), if ((p * 3f).toInt() == i) 255 else 110)
                    canvas.drawCircle(x + (i - 1) * unit * 0.18f, y, unit * 0.055f, paint)
                }
            }
            PetMood.DANCING -> {
                for (i in 0 until 3) {
                    val np = (p + i / 3f) % 1f
                    val x = centerX + unit * (if (i == 1) -0.72f else 0.55f + i * 0.14f) + sin(np * PI * 2f).toFloat() * unit * 0.08f
                    drawNote(canvas, x, topY + unit * (0.62f - np * 0.62f), unit * 0.24f, withAlpha(NOTES[i], ((1f - np * 0.75f) * 255).toInt()), paint)
                }
            }
            PetMood.WAKING -> {
                // A small rising sun
                val x = centerX + unit * 0.62f
                val y = topY + unit * (0.20f - 0.05f * sin(p * PI * 2f).toFloat())
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = unit * 0.05f
                paint.color = Color.parseColor("#FFB347")
                for (i in 0 until 8) {
                    val angle = (i / 8f + p / 8f) * 2f * PI.toFloat()
                    canvas.drawLine(
                        x + cos(angle) * unit * 0.19f, y + sin(angle) * unit * 0.19f,
                        x + cos(angle) * unit * 0.26f, y + sin(angle) * unit * 0.26f, paint
                    )
                }
                paint.color = Color.parseColor("#FFD166")
                canvas.drawCircle(x, y, unit * 0.14f, paint)
            }
            PetMood.GREETING -> Unit
        }
    }

    private val NOTES = intArrayOf(0xFFE255A1.toInt(), 0xFF7C6BE8.toInt(), 0xFF2EC4B6.toInt())

    private fun drawNote(canvas: Canvas, x: Float, y: Float, s: Float, color: Int, paint: Paint) {
        for (pass in 0..1) { // a light edge keeps it readable on every wallpaper
            paint.color = if (pass == 0) withAlpha(Color.WHITE, Color.alpha(color)) else color
            val more = if (pass == 0) s * 0.11f else 0f
            canvas.drawOval(x - s * 0.36f - more, y + s * 0.12f - more, x + s * 0.16f + more, y + s * 0.50f + more, paint)
            canvas.drawRect(x + s * 0.04f - more, y - s * 0.72f - more, x + s * 0.16f + more, y + s * 0.32f, paint)
            canvas.drawRoundRect(x + s * 0.04f - more, y - s * 0.72f - more, x + s * 0.52f + more, y - s * 0.50f + more, s * 0.1f, s * 0.1f, paint)
        }
    }

    fun drawHeart(canvas: Canvas, cx: Float, cy: Float, size: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx, cy + size * 0.62f)
            cubicTo(cx - size * 1.15f, cy - size * 0.1f, cx - size * 0.8f, cy - size * 0.9f, cx, cy - size * 0.32f)
            cubicTo(cx + size * 0.8f, cy - size * 0.9f, cx + size * 1.15f, cy - size * 0.1f, cx, cy + size * 0.62f)
            close()
        }
        canvas.drawPath(path, paint)
    }

    fun drawFourStar(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int, paint: Paint) {
        val inner = radius * 0.38f
        val path = Path().apply {
            moveTo(cx, cy - radius)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + radius, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + radius)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - radius, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        paint.color = color
        canvas.drawPath(path, paint)
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
