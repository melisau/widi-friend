package com.example.model

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Vector prop drawer for dual-character interactions:
 * Flowers bouquet, Chocolate heart box, Steaming Tea/Coffee mugs,
 * Selfie phone + camera flash, Back-to-back sulk separator, Make-up peace glow,
 * and Good-Night crescent moon + twinkling stars.
 */
object DualPropsRenderer {

    private val INK = Color.parseColor("#3D2B24")

    fun drawReactionProp(
        canvas: Canvas,
        width: Float,
        height: Float,
        reaction: ReactionType,
        p: Float,
        paint: Paint
    ) {
        val cx = width * 0.5f
        val midY = height * 0.56f
        val unit = min(width, height) * 0.16f
        val inkW = max(1.4f, unit * 0.055f)

        when (reaction) {
            ReactionType.BACK_TO_BACK -> drawSulkSeparator(canvas, cx, height, unit, p, paint)
            ReactionType.MAKE_UP -> drawMakeUpGlow(canvas, cx, height * 0.44f, unit, p, paint)
            ReactionType.SELFIE -> drawSelfieOverlay(canvas, width, height, cx, unit, p, inkW, paint)
            ReactionType.GOOD_NIGHT_KISS -> drawGoodNightSky(canvas, width, height, unit, p, paint)
            else -> Unit
        }
    }

    private fun drawSulkSeparator(
        canvas: Canvas,
        cx: Float,
        height: Float,
        unit: Float,
        p: Float,
        paint: Paint
    ) {
        // Dashed distance line between the two corners + small gloomy clouds
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1.6f, unit * 0.05f)
        paint.pathEffect = DashPathEffect(floatArrayOf(unit * 0.18f, unit * 0.14f), 0f)
        paint.color = withAlpha(Color.parseColor("#78909C"), 165)
        canvas.drawLine(cx, height * 0.22f, cx, height * 0.86f, paint)
        paint.pathEffect = null
        paint.style = Paint.Style.FILL

        // Small puff clouds above both sulking sides
        for (side in listOf(-1f, 1f)) {
            val px = cx + side * unit * 1.45f
            val py = height * 0.20f + sin(p * PI * 2f + side).toFloat() * unit * 0.05f
            paint.color = Color.parseColor("#B0BEC5")
            canvas.drawCircle(px - unit * 0.14f, py, unit * 0.14f, paint)
            canvas.drawCircle(px, py - unit * 0.08f, unit * 0.18f, paint)
            canvas.drawCircle(px + unit * 0.15f, py, unit * 0.13f, paint)
        }
    }

    private fun drawMakeUpGlow(
        canvas: Canvas,
        cx: Float,
        topY: Float,
        unit: Float,
        p: Float,
        paint: Paint
    ) {
        // Soft glowing peace heart floating between the two reconciling characters
        val pulse = 0.85f + sin(p * PI * 2f).toFloat() * 0.18f
        paint.color = withAlpha(Color.parseColor("#66BB9A"), 95)
        canvas.drawCircle(cx, topY, unit * 0.56f * pulse, paint)
        paint.color = Color.parseColor("#FF7597")
        MoodEffects.drawHeart(canvas, cx, topY, unit * 0.34f * pulse, paint)
        MoodEffects.drawFourStar(canvas, cx - unit * 0.6f, topY - unit * 0.22f, unit * 0.16f, Color.parseColor("#FFD166"), paint)
        MoodEffects.drawFourStar(canvas, cx + unit * 0.6f, topY - unit * 0.18f, unit * 0.15f, Color.parseColor("#80CBC4"), paint)
    }

    private fun drawSelfieOverlay(
        canvas: Canvas,
        width: Float,
        height: Float,
        cx: Float,
        unit: Float,
        p: Float,
        inkW: Float,
        paint: Paint
    ) {
        // Cute tilted smartphone in front taking their selfie!
        val phoneW = unit * 0.42f
        val phoneH = unit * 0.68f
        val px = cx + unit * 0.05f
        val py = height * 0.66f
        canvas.save()
        canvas.translate(px, py)
        canvas.rotate(-14f)
        val phoneRect = RectF(-phoneW * 0.5f, -phoneH * 0.5f, phoneW * 0.5f, phoneH * 0.5f)
        paint.color = Color.parseColor("#2B2D42")
        canvas.drawRoundRect(phoneRect, unit * 0.10f, unit * 0.10f, paint)
        paint.color = Color.parseColor("#8D99AE")
        canvas.drawCircle(-phoneW * 0.16f, -phoneH * 0.28f, unit * 0.06f, paint)
        paint.color = Color.parseColor("#FFFFFF")
        canvas.drawCircle(-phoneW * 0.16f, -phoneH * 0.28f, unit * 0.025f, paint)
        canvas.restore()

        // Flash sparkle burst around phone every loop!
        val flash = if (p in 0.44f..0.60f) sin(((p - 0.44f) / 0.16f) * PI).toFloat() else 0f
        if (flash > 0f) {
            paint.color = withAlpha(Color.WHITE, (flash * 195).toInt())
            canvas.drawRect(0f, 0f, width, height, paint)
            MoodEffects.drawFourStar(canvas, px - unit * 0.2f, py - unit * 0.5f, unit * 0.44f * flash, Color.parseColor("#FFF8E1"), paint)
        }

        // Photo viewfinder corner brackets framing the two friends
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(2f, inkW * 1.1f)
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(Color.WHITE, 210)
        val padX = width * 0.16f
        val padY = height * 0.12f
        val arm = unit * 0.34f
        // Top-left
        canvas.drawLine(padX, padY, padX + arm, padY, paint)
        canvas.drawLine(padX, padY, padX, padY + arm, paint)
        // Top-right
        canvas.drawLine(width - padX - arm, padY, width - padX, padY, paint)
        canvas.drawLine(width - padX, padY, width - padX, padY + arm, paint)
        // Bottom-left
        canvas.drawLine(padX, height - padY - arm, padX, height - padY, paint)
        canvas.drawLine(padX, height - padY, padX + arm, height - padY, paint)
        // Bottom-right
        canvas.drawLine(width - padX - arm, height - padY, width - padX, height - padY, paint)
        canvas.drawLine(width - padX, height - padY - arm, width - padX, height - padY, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawGoodNightSky(
        canvas: Canvas,
        width: Float,
        height: Float,
        unit: Float,
        p: Float,
        paint: Paint
    ) {
        // Dreamy golden crescent moon
        val mx = width * 0.50f
        val my = height * 0.18f
        paint.color = Color.parseColor("#FFE082")
        canvas.drawCircle(mx, my, unit * 0.36f, paint)
        paint.color = Color.parseColor("#3949AB")
        canvas.drawCircle(mx + unit * 0.14f, my - unit * 0.06f, unit * 0.30f, paint)

        // Twinkling stars
        val stars = listOf(
            Pair(width * 0.28f, height * 0.18f),
            Pair(width * 0.72f, height * 0.20f),
            Pair(width * 0.38f, height * 0.28f),
            Pair(width * 0.64f, height * 0.29f)
        )
        stars.forEachIndexed { idx, (sx, sy) ->
            val twinkle = 0.65f + 0.35f * sin(p * PI * 4f + idx * 1.5f).toFloat()
            MoodEffects.drawFourStar(canvas, sx, sy, unit * 0.16f * twinkle, Color.parseColor("#FFF59D"), paint)
        }

        // Sleepy glowing kiss hearts arcing across!
        for (i in 0 until 3) {
            val lp = (p + i * 0.32f) % 1f
            val hx = width * (0.37f + lp * 0.26f)
            val hy = height * 0.44f - sin(lp * PI).toFloat() * height * 0.14f
            paint.color = withAlpha(Color.parseColor("#F48FB1"), ((1f - lp * 0.5f) * 245).toInt())
            MoodEffects.drawHeart(canvas, hx, hy, unit * 0.24f, paint)
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
