package com.example.model

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Optional floating weather overlays drawn directly over a 100% transparent background
 * on both the in-app stage and the home screen widget.
 */
enum class WeatherEffect(val label: String) {
    NONE("Clear"),
    SNOW("Snow"),
    RAIN("Rain"),
    SUN("Sun");

    companion object {
        fun fromRaw(raw: String?): WeatherEffect =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

object WeatherOverlayRenderer {

    fun drawWeather(
        canvas: Canvas,
        width: Float,
        height: Float,
        effect: WeatherEffect,
        progress: Float
    ) {
        if (effect == WeatherEffect.NONE) return
        val p = progress % 1f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val unit = min(width, height) * 0.045f

        when (effect) {
            WeatherEffect.SNOW -> {
                // Soft floating snowflakes drifting across the transparent canvas
                for (i in 0 until 18) {
                    val seed = i * 1.618f
                    val baseX = ((seed * 0.67f) % 1f) * width
                    val drift = sin(p * PI * 2f + seed * 3f).toFloat() * width * 0.035f
                    val fy = (((p + seed * 0.43f) % 1f) * (height + unit * 2f)) - unit
                    val r = unit * (0.42f + (i % 3) * 0.22f)
                    paint.color = Color.argb(if (i % 2 == 0) 225 else 175, 255, 255, 255)
                    canvas.drawCircle(baseX + drift, fy, max(2f, r), paint)
                    // Subtle soft pale-blue core ring for visibility on light wallpapers
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 1.2f
                    paint.color = Color.argb(110, 179, 229, 252)
                    canvas.drawCircle(baseX + drift, fy, max(2f, r), paint)
                    paint.style = Paint.Style.FILL
                }
            }
            WeatherEffect.RAIN -> {
                // Gentle diagonal raindrops
                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = max(1.8f, unit * 0.24f)
                for (i in 0 until 16) {
                    val seed = i * 1.37f
                    val rx = ((seed * 0.71f) % 1f) * width
                    val ry = (((p * 1.4f + seed * 0.39f) % 1f) * (height + unit * 4f)) - unit * 2f
                    val len = unit * (2.2f + (i % 3) * 0.6f)
                    paint.color = Color.argb(if (i % 2 == 0) 195 else 140, 129, 212, 250)
                    canvas.drawLine(rx, ry, rx - len * 0.25f, ry + len, paint)
                }
                paint.style = Paint.Style.FILL
            }
            WeatherEffect.SUN -> {
                // Warm golden sun orb in upper-left corner with softly breathing rays (still 100% transparent!)
                val sx = width * 0.14f
                val sy = height * 0.22f
                val coreR = min(width, height) * 0.11f
                val pulse = 0.92f + 0.10f * sin(p * PI * 2f).toFloat()

                paint.color = Color.argb(55, 255, 213, 79)
                canvas.drawCircle(sx, sy, coreR * 1.95f * pulse, paint)
                paint.color = Color.argb(95, 255, 224, 130)
                canvas.drawCircle(sx, sy, coreR * 1.35f * pulse, paint)
                paint.color = Color.argb(235, 255, 213, 79)
                canvas.drawCircle(sx, sy, coreR * 0.85f, paint)

                // Gently rotating sun rays
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(2f, coreR * 0.16f)
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = Color.argb(190, 255, 202, 40)
                val rotOffset = p * 2f * PI.toFloat()
                for (i in 0 until 8) {
                    val ang = rotOffset + i * (PI.toFloat() / 4f)
                    val r1 = coreR * 1.15f
                    val r2 = coreR * 1.58f * pulse
                    canvas.drawLine(
                        sx + cos(ang) * r1,
                        sy + sin(ang) * r1,
                        sx + cos(ang) * r2,
                        sy + sin(ang) * r2,
                        paint
                    )
                }
                paint.style = Paint.Style.FILL

                // Two floating warm sparkles
                for (i in 0 until 2) {
                    val sp = (p + i * 0.5f) % 1f
                    val fx = width * (0.42f + i * 0.36f)
                    val fy = height * (0.20f + sin(sp * PI * 2f).toFloat() * 0.08f)
                    drawSparkle(canvas, fx, fy, coreR * 0.32f, Color.argb(215, 255, 238, 88), paint)
                }
            }
            WeatherEffect.NONE -> Unit
        }
    }

    private fun drawSparkle(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int, paint: Paint) {
        val inn = r * 0.35f
        val path = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + inn, cy - inn)
            lineTo(cx + r, cy)
            lineTo(cx + inn, cy + inn)
            lineTo(cx, cy + r)
            lineTo(cx - inn, cy + inn)
            lineTo(cx - r, cy)
            lineTo(cx - inn, cy - inn)
            close()
        }
        paint.color = color
        canvas.drawPath(path, paint)
    }
}
