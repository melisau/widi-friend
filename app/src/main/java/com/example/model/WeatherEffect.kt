package com.example.model

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.StringRes
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Optional floating weather overlays drawn directly over a 100% transparent background
 * on both the in-app stage and the home screen widget.
 */
enum class WeatherEffect(@StringRes val labelRes: Int) {
    NONE(R.string.weather_none),
    SNOW(R.string.weather_snow),
    RAIN(R.string.weather_rain),
    SUN(R.string.weather_sun),
    CLOUDS(R.string.weather_clouds),
    MOON(R.string.weather_moon);

    /** Everything of it is behind the character. */
    val isSky: Boolean get() = this == SUN || this == CLOUDS || this == MOON

    companion object {
        fun fromRaw(raw: String?): WeatherEffect =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

/** Which side of the character a part of the weather is on. */
enum class WeatherLayer { BACK, FRONT, ALL }

/**
 * Snow, rain and sun with depth: far parts are small, pale and slow, near ones large and fast.
 *
 * The soft shapes are drawn once into tiny pictures and then only copied, so a frame needs no blur
 * and creates almost nothing. Every loop ends exactly where it starts.
 */
object WeatherOverlayRenderer {

    private const val TAU = (2 * PI).toFloat()

    /**
     * @param progress position in the loop, 0 to 1
     * @param loopSeconds how long that loop takes, so that things fall equally fast everywhere
     */
    fun drawWeather(
        canvas: Canvas,
        width: Float,
        height: Float,
        effect: WeatherEffect,
        progress: Float,
        loopSeconds: Float = 2f,
        layer: WeatherLayer = WeatherLayer.ALL
    ) {
        val p = progress - floor(progress)
        when (effect) {
            WeatherEffect.SNOW -> snow(canvas, width, height, p, loopSeconds, layer)
            WeatherEffect.RAIN -> rain(canvas, width, height, p, loopSeconds, layer)
            WeatherEffect.SUN -> if (layer != WeatherLayer.FRONT) sun(canvas, width, height, p)
            WeatherEffect.CLOUDS -> if (layer != WeatherLayer.FRONT) clouds(canvas, width, height, p)
            WeatherEffect.MOON -> if (layer != WeatherLayer.FRONT) moon(canvas, width, height, p)
            WeatherEffect.NONE -> Unit
        }
    }

    /** The same "random" number between 0 and 1 for the same [index] and [salt], in every frame. */
    private fun random(index: Int, salt: Int): Float {
        var h = index * 374_761_393 + salt * 668_265_263
        h = (h xor (h ushr 13)) * 1_274_126_177
        return ((h xor (h ushr 16)) and 0xFFFF) / 65_536f
    }

    private fun smooth(from: Float, to: Float, x: Float): Float {
        val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun shows(layer: WeatherLayer, near: Boolean) =
        layer == WeatherLayer.ALL || (layer == WeatherLayer.FRONT) == near

    private fun Canvas.sprite(sprite: Bitmap, cx: Float, cy: Float, halfW: Float, halfH: Float, alpha: Float, paint: Paint, box: RectF) {
        if (alpha <= 0.01f) return
        paint.alpha = (alpha.coerceAtMost(1f) * 255).toInt()
        box.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
        drawBitmap(sprite, null, box, paint)
    }

    // --- Snow ---

    /** Flakes in one lane follow each other at this distance, so a loop only has to move them that far. */
    private const val FLAKES_PER_LANE = 3

    private fun snow(canvas: Canvas, w: Float, h: Float, p: Float, seconds: Float, layer: WeatherLayer) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val box = RectF()
        val unit = min(w, h)
        val lanes = (w / h * 9f).roundToInt().coerceIn(9, 30)
        for (lane in 0 until lanes) {
            val depth = random(lane, 1) // 0 is far away, 1 is close
            val near = depth > 0.72f
            if (!shows(layer, near)) continue
            val steps = max(1, (seconds / (3.1f - 1.5f * depth)).roundToInt())
            val radius = unit * (0.011f + 0.026f * depth * depth)
            for (flake in 0 until FLAKES_PER_LANE) {
                val fall = (random(lane, 2) + (flake + p * steps) / FLAKES_PER_LANE) % 1f
                // The way sideways depends only on the height: the next flake in the lane takes over.
                val sway = sin(fall * TAU * 1.0f + random(lane, 3) * TAU) * 0.045f +
                    sin(fall * TAU * 2f + random(lane, 4) * TAU) * 0.018f
                val x = w * (0.03f + 0.94f * (lane + random(lane, 5)) / lanes) + sway * unit
                val alpha = (0.55f + 0.45f * depth) * smooth(0f, 0.14f, fall) * (1f - smooth(0.86f, 1f, fall))
                val sprite = if (depth > 0.9f) blurredFlake else softFlake
                canvas.sprite(sprite, x, fall * h, radius * 1.7f, radius * 1.7f, alpha, paint, box)
            }
        }
    }

    private val softFlake by lazy {
        disc(48, floatArrayOf(0f, 0.42f, 0.60f, 0.76f, 1f), intArrayOf(
            Color.WHITE, Color.argb(250, 255, 255, 255), Color.argb(165, 236, 243, 251),
            Color.argb(42, 160, 184, 212), Color.argb(0, 160, 184, 212)
        ))
    }

    /** Very close to the eye, so out of focus. */
    private val blurredFlake by lazy {
        disc(64, floatArrayOf(0f, 0.35f, 0.70f, 1f), intArrayOf(
            Color.argb(215, 255, 255, 255), Color.argb(175, 250, 253, 255),
            Color.argb(70, 205, 222, 240), Color.argb(0, 170, 195, 222)
        ))
    }

    private fun disc(size: Int, stops: FloatArray, colors: IntArray): Bitmap {
        val half = size / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = RadialGradient(half, half, half, colors, stops, Shader.TileMode.CLAMP)
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { Canvas(it).drawCircle(half, half, half, paint) }
    }

    // --- Rain ---

    private const val RAIN_TILT_DEG = 9f

    private fun rain(canvas: Canvas, w: Float, h: Float, p: Float, seconds: Float, layer: WeatherLayer) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val box = RectF()
        val unit = min(w, h)
        val drops = (w / h * 20f).roundToInt().coerceIn(18, 64)
        val lean = tan(RAIN_TILT_DEG * PI.toFloat() / 180f)
        for (drop in 0 until drops) {
            val depth = random(drop, 11)
            if (!shows(layer, depth > 0.7f)) continue
            val falls = max(1, (seconds / (0.95f - 0.4f * depth)).roundToInt())
            val fall = (random(drop, 12) + p * falls) % 1f
            val length = unit * (0.09f + 0.15f * depth)
            val ground = h * (0.86f + 0.10f * depth)
            val y = -length + fall * (ground + length)
            val x = w * (0.04f + 0.92f * (drop + random(drop, 13)) / drops) + (h * 0.5f - y) * lean
            val alpha = (0.42f + 0.55f * depth) * smooth(0f, h * 0.26f, y) * (1f - smooth(0.95f, 1f, fall))
            canvas.save()
            canvas.rotate(RAIN_TILT_DEG, x, y)
            canvas.sprite(streak, x, y, max(1.1f, unit * (0.006f + 0.007f * depth)), length / 2f, alpha, paint, box)
            canvas.restore()
        }
        ripples(canvas, w, h, p, seconds, layer, unit)
    }

    /** Where drops hit the ground: a flat ring that widens, and two tiny drops that jump up. */
    private fun ripples(canvas: Canvas, w: Float, h: Float, p: Float, seconds: Float, layer: WeatherLayer, unit: Float) {
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val box = RectF()
        val count = (w / h * 6f).roundToInt().coerceIn(6, 18)
        val times = max(1, (seconds / 0.7f).roundToInt())
        for (i in 0 until count) {
            val depth = random(i, 21)
            if (!shows(layer, depth > 0.6f)) continue
            val age = (random(i, 22) + p * times) % 1f
            val x = w * (0.06f + 0.88f * (i + random(i, 23)) / count)
            val y = h * (0.88f + 0.08f * depth)
            val r = unit * (0.012f + 0.050f * age) * (0.7f + 0.5f * depth)
            val alpha = (1f - age) * (1f - age) * (0.45f + 0.4f * depth)
            line.strokeWidth = max(0.8f, unit * 0.006f)
            line.color = Color.argb((alpha * 255).toInt(), 156, 194, 228)
            box.set(x - r, y - r * 0.32f, x + r, y + r * 0.32f)
            canvas.drawOval(box, line)
            if (age < 0.5f) {
                val jump = age * 2f
                val up = unit * 0.055f * 4f * jump * (1f - jump) * (0.6f + 0.6f * depth)
                fill.color = Color.argb(((1f - jump) * 190).toInt(), 205, 226, 245)
                val drop = max(0.8f, unit * 0.0065f)
                canvas.drawCircle(x - unit * 0.03f * jump, y - up, drop, fill)
                canvas.drawCircle(x + unit * 0.022f * jump, y - up * 0.7f, drop, fill)
            }
        }
    }

    /** One falling drop: invisible at its tail, bright at its head, with soft sides. */
    private val streak by lazy {
        val width = 12
        val height = 128
        val along = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(Color.argb(0, 120, 165, 208), Color.argb(150, 132, 176, 216), Color.argb(255, 190, 219, 244), Color.argb(0, 190, 219, 244)),
                floatArrayOf(0f, 0.55f, 0.95f, 1f), Shader.TileMode.CLAMP
            )
        }
        val across = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), 0f,
                intArrayOf(Color.TRANSPARENT, Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                floatArrayOf(0f, 0.35f, 0.65f, 1f), Shader.TileMode.CLAMP
            )
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            canvas.drawPaint(along)
            canvas.drawPaint(across)
        }
    }

    // --- Sun ---

    private fun sun(canvas: Canvas, w: Float, h: Float, p: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val box = RectF()
        val unit = min(w, h)
        val cx = max(w * 0.13f, unit * 0.33f)
        val cy = h * 0.5f - unit * 0.5f + unit * 0.33f

        // Beams of light that slowly get stronger and weaker, each at its own moment
        val reach = unit * 1.35f
        val beam = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = Path()
        for (i in 0 until 6) {
            val angle = (4f + i * 14.5f + random(i, 31) * 5f) * PI.toFloat() / 180f
            val half = (2.2f + random(i, 32) * 2.6f) * PI.toFloat() / 180f
            // Fades out inside the picture: a beam that is cut off by the edge looks like a sticker
            val length = min(reach, (h - cy) * 0.98f / max(0.05f, sin(angle + half)))
            beam.shader = RadialGradient(
                cx, cy, length * 0.97f,
                intArrayOf(Color.argb(150, 255, 226, 140), Color.argb(84, 255, 222, 130), Color.argb(0, 255, 215, 120)),
                floatArrayOf(0.08f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            val light = 0.62f + 0.38f * sin(p * TAU + random(i, 33) * TAU)
            for (soft in 1..3) {
                val spread = half * soft / 2f
                path.reset()
                path.moveTo(cx, cy)
                path.lineTo(cx + cos(angle - spread) * length, cy + sin(angle - spread) * length)
                path.lineTo(cx + cos(angle + spread) * length, cy + sin(angle + spread) * length)
                path.close()
                beam.alpha = (light * 72).toInt()
                canvas.drawPath(path, beam)
            }
        }

        val breath = 1f + 0.035f * sin(p * TAU)
        canvas.sprite(sunGlow, cx, cy, unit * 0.32f * breath, unit * 0.32f * breath, 1f, paint, box)
        canvas.sprite(sunDisc, cx, cy, unit * 0.125f, unit * 0.125f, 1f, paint, box)

        // Dust that lights up while it floats through the beams
        for (i in 0 until 9) {
            val life = (random(i, 41) + p) % 1f
            val x = cx + unit * 0.35f + (w * 0.92f - cx - unit * 0.35f) * (i + random(i, 42)) / 9f + unit * 0.05f * life
            val y = h * (0.18f + 0.62f * random(i, 43)) - unit * 0.07f * life
            val r = unit * (0.010f + 0.014f * random(i, 44))
            canvas.sprite(mote, x, y, r, r, sin(life * PI.toFloat()) * 0.85f, paint, box)
        }
    }

    private val sunGlow by lazy {
        disc(160, floatArrayOf(0f, 0.30f, 0.52f, 0.76f, 1f), intArrayOf(
            Color.argb(235, 255, 232, 150), Color.argb(190, 255, 220, 120), Color.argb(92, 255, 204, 96),
            Color.argb(28, 255, 192, 84), Color.argb(0, 255, 186, 80)
        ))
    }

    private val sunDisc by lazy {
        disc(96, floatArrayOf(0f, 0.55f, 0.82f, 0.93f, 1f), intArrayOf(
            Color.rgb(255, 254, 242), Color.rgb(255, 247, 208), Color.rgb(255, 228, 134),
            Color.argb(200, 255, 214, 106), Color.argb(0, 255, 206, 96)
        ))
    }

    private val mote by lazy {
        disc(32, floatArrayOf(0f, 0.35f, 1f), intArrayOf(
            Color.argb(255, 255, 250, 220), Color.argb(200, 255, 226, 140), Color.argb(0, 255, 205, 100)
        ))
    }

    // --- Clouds ---

    private fun clouds(canvas: Canvas, w: Float, h: Float, p: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val box = RectF()
        val unit = min(w, h)
        val count = (w / unit * 1.3f).roundToInt().coerceIn(2, 5)
        for (far in listOf(true, false)) for (i in 0 until count) {
            // Far ones are smaller, paler and slower
            if ((i % 2 == 1) != far) continue
            val half = unit * (if (far) 0.27f else 0.36f) * (0.9f + 0.2f * random(i, 51))
            val drift = sin(p * TAU + random(i, 52) * TAU) * unit * (if (far) 0.025f else 0.05f)
            val x = w * (i + 0.5f) / count + drift
            val y = (h - unit) * 0.5f + unit * (if (far) 0.21f else 0.29f) + unit * 0.05f * random(i, 53)
            canvas.sprite(cloud, x, y, half, half * 0.5f, if (far) 0.62f else 0.92f, paint, box)
        }
    }

    /** Puffs with light from above and a grey belly, flat underneath. */
    private val cloud by lazy {
        val puffs = floatArrayOf(
            0.22f, 0.62f, 0.13f, 0.38f, 0.44f, 0.17f, 0.57f, 0.36f, 0.19f, 0.75f, 0.52f, 0.15f, 0.86f, 0.66f, 0.10f, 0.50f, 0.62f, 0.18f
        )
        val width = 256f
        val bitmap = Bitmap.createBitmap(256, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in puffs.indices step 3) {
            val x = puffs[i] * width
            val y = puffs[i + 1] * width * 0.5f
            val r = puffs[i + 2] * width * 0.92f
            paint.shader = RadialGradient(
                x, y, r, intArrayOf(Color.WHITE, Color.WHITE, Color.argb(0, 255, 255, 255)), floatArrayOf(0f, 0.72f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(x, y, r, paint)
        }
        // Colour only what is there already, then let the lower edge fade out
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        paint.shader = LinearGradient(
            0f, 14f, 0f, 112f, intArrayOf(Color.WHITE, Color.rgb(240, 244, 250), Color.rgb(178, 192, 212)),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawPaint(paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        paint.shader = LinearGradient(0f, 84f, 0f, 112f, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        bitmap
    }

    // --- Clear night ---

    private fun moon(canvas: Canvas, w: Float, h: Float, p: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val box = RectF()
        val unit = min(w, h)
        val top = (h - unit) * 0.5f
        val cx = max(w * 0.13f, unit * 0.33f)
        val cy = top + unit * 0.31f
        val breath = 1f + 0.04f * sin(p * TAU)
        canvas.sprite(moonGlow, cx, cy, unit * 0.29f * breath, unit * 0.29f * breath, 1f, paint, box)
        canvas.sprite(crescent, cx, cy, unit * 0.125f, unit * 0.125f, 1f, paint, box)
        val stars = (w / unit * 5f).roundToInt().coerceIn(6, 16)
        for (i in 0 until stars) {
            val x = w * (0.04f + 0.92f * (i + 0.2f + 0.6f * random(i, 61)) / stars)
            val y = top + unit * (0.08f + 0.42f * random(i, 62))
            val dx = (x - cx) / unit
            val dy = (y - cy) / unit
            if (dx * dx + dy * dy < 0.05f) continue
            val light = 0.62f + 0.38f * sin(p * TAU * (1 + i % 2) + random(i, 63) * TAU)
            val r = unit * (0.014f + 0.016f * random(i, 64))
            canvas.sprite(star, x, y, r, r, light, paint, box)
        }
    }

    private val moonGlow by lazy {
        disc(128, floatArrayOf(0f, 0.40f, 0.70f, 1f), intArrayOf(
            Color.argb(120, 214, 226, 255), Color.argb(74, 196, 212, 250), Color.argb(22, 180, 200, 245), Color.argb(0, 176, 196, 242)
        ))
    }

    private val crescent by lazy {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        disc(128, floatArrayOf(0f, 0.75f, 0.95f, 1f), intArrayOf(
            Color.rgb(255, 250, 226), Color.rgb(255, 243, 200), Color.rgb(244, 224, 164), Color.argb(0, 244, 224, 164)
        )).also {
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            Canvas(it).drawCircle(88f, 50f, 50f, paint)
        }
    }

    private val star by lazy {
        disc(32, floatArrayOf(0f, 0.30f, 0.55f, 1f), intArrayOf(
            Color.WHITE, Color.argb(240, 255, 250, 226), Color.argb(80, 226, 234, 255), Color.argb(0, 200, 214, 255)
        ))
    }
}
