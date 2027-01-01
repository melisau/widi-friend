package com.example.model

import android.graphics.Color
import com.example.model.CharacterRig.Companion.RAD
import com.example.model.CharacterRig.Companion.blend
import com.example.model.CharacterRig.Companion.withAlpha
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private const val EDGE = 0xFF4A2A33.toInt()

/**
 * Something in the hair, drawn over the finished head. The hair ball has the middle 0, [cy] and the
 * half sizes [rx] and [ry]; [u] is the size of the head. All of it turns with the head.
 */
internal fun CharacterRig.hairExtra(kind: HairExtra, color: Int, cy: Float, rx: Float, ry: Float, u: Float) {
    val ink = u * 0.022f
    val edge = blend(color, EDGE, 0.55f)

    /** Calls [place] with the spot on the ball and its depth, which is above 0 on the side of the viewer. */
    fun at(azimuth: Float, elevation: Float, place: (x: Float, y: Float, z: Float) -> Unit) {
        val az = azimuth * RAD + faceYaw
        val el = elevation * RAD
        place(cos(el) * sin(az) * rx, cy - sin(el) * ry, cos(el) * cos(az))
    }

    when (kind) {
        HairExtra.NONE -> Unit
        HairExtra.CLIP -> for (i in 0..1) at(50f + i * 3f, 36f - i * 15f) { x, y, z ->
            if (z < 0.05f) return@at
            val w = u * 0.105f * (0.35f + 0.65f * z)
            canvas.drawLine(x - w, y + u * 0.035f, x + w, y - u * 0.035f, line(edge, u * 0.060f + ink * 2f))
            canvas.drawLine(x - w, y + u * 0.035f, x + w, y - u * 0.035f, line(color, u * 0.060f))
        }
        HairExtra.BOW -> at(42f, 52f) { x, y, z ->
            if (z < -0.25f) return@at
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(24f * cos(faceYaw))
            canvas.scale(0.55f + 0.45f * max(0f, z), 1f)
            path.reset()
            for (side in intArrayOf(-1, 1)) {
                path.moveTo(0f, 0f)
                path.cubicTo(side * u * 0.08f, -u * 0.17f, side * u * 0.26f, -u * 0.17f, side * u * 0.24f, 0f)
                path.cubicTo(side * u * 0.26f, u * 0.15f, side * u * 0.08f, u * 0.13f, 0f, 0f)
                path.close()
            }
            canvas.drawPath(path, line(edge, ink * 2f))
            canvas.drawPath(path, fill(color))
            canvas.drawCircle(0f, 0f, u * 0.052f, line(edge, ink * 2f))
            canvas.drawCircle(0f, 0f, u * 0.052f, fill(blend(color, Color.WHITE, 0.25f)))
            canvas.restore()
        }
        HairExtra.BAND -> {
            // From ear to ear over the top, a little in front of the middle
            path.reset()
            var isDrawing = false
            for (i in 0..36) {
                val t = (-90f + i * 5f) * RAD
                val side = sin(t)
                val up = cos(t) * 0.87f
                val ahead = cos(t) * 0.50f
                val x = (side * cos(faceYaw) + ahead * sin(faceYaw)) * rx
                val z = ahead * cos(faceYaw) - side * sin(faceYaw)
                val y = cy - up * ry + u * 0.06f * (1f - cos(t))
                if (z < -0.06f) { isDrawing = false; continue }
                if (isDrawing) path.lineTo(x, y) else path.moveTo(x, y)
                isDrawing = true
            }
            canvas.drawPath(path, line(edge, u * 0.085f + ink * 2f))
            canvas.drawPath(path, line(color, u * 0.085f))
        }
        HairExtra.CROWN -> {
            val w = rx * 0.52f
            val base = cy - ry * 0.84f
            val high = u * 0.25f
            path.reset()
            path.moveTo(-w, base)
            path.lineTo(-w * 1.14f, base - high * 0.86f)
            path.lineTo(-w * 0.55f, base - high * 0.42f)
            path.lineTo(0f, base - high * 1.16f)
            path.lineTo(w * 0.55f, base - high * 0.42f)
            path.lineTo(w * 1.14f, base - high * 0.86f)
            path.lineTo(w, base)
            path.quadTo(0f, base + u * 0.075f, -w, base)
            path.close()
            canvas.drawPath(path, line(edge, ink * 2.4f))
            canvas.drawPath(path, fill(color))
            val gem = if (color == ExtraColor.RED.hex) ExtraColor.GOLD.hex else ExtraColor.RED.hex
            for (i in -1..1) {
                canvas.drawCircle(i * w * 1.14f, base - high * (if (i == 0) 1.16f else 0.86f), u * 0.034f, fill(blend(color, Color.WHITE, 0.45f)))
                // The stones go around with the head
                val az = faceYaw + i * 50f * RAD
                if (cos(az) > 0.1f) oval(sin(az) * w * 0.9f, base - high * 0.16f + cos(az) * u * 0.02f, u * 0.032f * cos(az), u * 0.036f, fill(gem))
            }
        }
        HairExtra.FLOWERS -> for (i in 0 until 14) at(i * 360f / 14f, 47f) { x, y, z ->
            if (z < 0.02f) return@at
            val petal = u * (if (i % 2 == 0) 0.052f else 0.040f)
            val tone = when (i % 3) { 0 -> color; 1 -> blend(color, Color.WHITE, 0.55f); else -> 0xFFFFF3DF.toInt() }
            canvas.drawCircle(x - u * 0.06f, y + u * 0.05f, u * 0.030f, fill(0xFF6FA768.toInt()))
            for (k in 0 until 5) {
                val a = (k * 72f - 90f) * RAD
                canvas.drawCircle(x + cos(a) * petal, y + sin(a) * petal, petal * 0.74f, fill(blend(tone, EDGE, 0.28f)))
            }
            for (k in 0 until 5) {
                val a = (k * 72f - 90f) * RAD
                canvas.drawCircle(x + cos(a) * petal, y + sin(a) * petal, petal * 0.58f, fill(tone))
            }
            canvas.drawCircle(x, y, petal * 0.52f, fill(0xFFF6C445.toInt()))
        }
        HairExtra.CAT_EARS -> for (side in intArrayOf(-1, 1)) {
            val x = side * rx * 0.58f * cos(faceYaw)
            val y = cy - ry * 0.84f
            val w = u * 0.155f * (0.55f + 0.45f * kotlin.math.abs(cos(faceYaw)))
            val lean = side * u * 0.07f * cos(faceYaw)
            fun ear(size: Float) {
                path.reset()
                path.moveTo(x - w * size, y + u * 0.06f * size)
                path.quadTo(x + lean - w * 0.3f * size, y - u * 0.20f * size, x + lean, y - u * 0.25f * size)
                path.quadTo(x + lean + w * 0.5f * size, y - u * 0.16f * size, x + w * size, y + u * 0.06f * size)
                path.close()
            }
            ear(1f)
            canvas.drawPath(path, line(edge, ink * 2f))
            canvas.drawPath(path, fill(color))
            if (cos(faceYaw) > -0.1f) {
                ear(0.58f)
                canvas.drawPath(path, fill(blend(0xFFFFB3C4.toInt(), color, 0.25f)))
            }
        }
    }
}

/** A necklace on a chest whose middle at the neck is 0, 0; [r] is half the width and [h] the height of the body. */
internal fun CharacterRig.necklace(kind: Necklace, metal: Int, r: Float, h: Float, u: Float, alpha: Int) {
    val w = r * 0.46f
    val edge = withAlpha(blend(metal, EDGE, 0.55f), alpha)
    val color = withAlpha(metal, alpha)
    fun strand(depth: Float) {
        path.reset()
        path.moveTo(-w * 0.85f, h * 0.04f)
        path.quadTo(0f, h * depth, w * 0.85f, h * 0.04f)
    }
    when (kind) {
        Necklace.NONE -> Unit
        Necklace.FINE -> {
            strand(0.54f)
            canvas.drawPath(path, line(color, u * 0.024f))
            canvas.drawCircle(0f, h * 0.32f, u * 0.028f, fill(color))
        }
        Necklace.HEART -> {
            strand(0.60f)
            canvas.drawPath(path, line(color, u * 0.024f))
            heart(0f, h * 0.38f, u * 0.078f, edge)
            heart(0f, h * 0.38f, u * 0.058f, withAlpha(0xFFE5486D.toInt(), alpha))
        }
        Necklace.PEARLS -> for (i in 0..8) {
            val t = i / 8f
            val x = w * 1.05f * (2f * t - 1f)
            val y = h * (0.03f + 0.30f * (1f - (2f * t - 1f) * (2f * t - 1f)))
            canvas.drawCircle(x, y, u * 0.036f, fill(edge))
            canvas.drawCircle(x, y, u * 0.028f, fill(withAlpha(blend(metal, Color.WHITE, 0.82f), alpha)))
        }
        Necklace.CHOKER -> {
            path.reset()
            path.moveTo(-r * 0.44f, -h * 0.02f)
            path.quadTo(0f, h * 0.10f, r * 0.44f, -h * 0.02f)
            canvas.drawPath(path, line(color, u * 0.056f))
            canvas.drawCircle(0f, h * 0.10f, u * 0.036f, fill(withAlpha(blend(metal, Color.WHITE, 0.55f), alpha)))
        }
        Necklace.CHAIN -> {
            strand(0.92f)
            canvas.drawPath(path, line(edge, u * 0.056f))
            canvas.drawPath(path, line(color, u * 0.034f))
            canvas.drawCircle(0f, h * 0.52f, u * 0.058f, fill(edge))
            canvas.drawCircle(0f, h * 0.52f, u * 0.044f, fill(color))
        }
    }
}

/** On the hand with the middle [x], [y]; [dx], [dy] is the direction in which the arm points. */
internal fun CharacterRig.ring(kind: Ring, metal: Int, x: Float, y: Float, dx: Float, dy: Float, u: Float) {
    if (kind == Ring.NONE) return
    val edge = blend(metal, EDGE, 0.55f)
    val cx = x + dx * u * 0.035f
    val cy = y + dy * u * 0.035f
    val w = u * 0.058f
    canvas.drawLine(cx + dy * w, cy - dx * w, cx - dy * w, cy + dx * w, line(edge, u * 0.050f))
    canvas.drawLine(cx + dy * w, cy - dx * w, cx - dy * w, cy + dx * w, line(metal, u * 0.030f))
    when (kind) {
        Ring.STONE -> {
            canvas.drawCircle(cx, cy, u * 0.048f, fill(edge))
            canvas.drawCircle(cx, cy, u * 0.036f, fill(0xFF7FD6F2.toInt()))
            canvas.drawCircle(cx - u * 0.011f, cy - u * 0.012f, u * 0.012f, fill(Color.WHITE))
        }
        Ring.HEART -> {
            heart(cx, cy, u * 0.066f, edge)
            heart(cx, cy, u * 0.048f, 0xFFE5486D.toInt())
        }
        else -> Unit
    }
}

/** Around the wrist at [x], [y] of an arm that points in the direction [dx], [dy]. */
internal fun CharacterRig.bracelet(kind: Bracelet, metal: Int, x: Float, y: Float, dx: Float, dy: Float, u: Float) {
    val edge = blend(metal, EDGE, 0.55f)
    val w = u * 0.078f
    fun band(shift: Float, width: Float, color: Int) {
        val cx = x - dx * shift
        val cy = y - dy * shift
        canvas.drawLine(cx + dy * w, cy - dx * w, cx - dy * w, cy + dx * w, line(edge, width + u * 0.022f))
        canvas.drawLine(cx + dy * w, cy - dx * w, cx - dy * w, cy + dx * w, line(color, width))
    }
    when (kind) {
        Bracelet.NONE -> Unit
        Bracelet.BANGLE -> band(0f, u * 0.040f, metal)
        Bracelet.DOUBLE -> {
            band(u * 0.058f, u * 0.026f, metal)
            band(0f, u * 0.026f, blend(metal, Color.WHITE, 0.35f))
        }
        Bracelet.BEADS -> for (i in -2..2) {
            val k = i / 2f * w
            canvas.drawCircle(x + dy * k, y - dx * k, u * 0.034f, fill(edge))
            canvas.drawCircle(x + dy * k, y - dx * k, u * 0.026f, fill(if (i % 2 == 0) metal else blend(metal, Color.WHITE, 0.6f)))
        }
        Bracelet.WATCH -> {
            band(0f, u * 0.050f, 0xFF4A3A3A.toInt())
            canvas.drawCircle(x, y, u * 0.064f, fill(edge))
            canvas.drawCircle(x, y, u * 0.054f, fill(metal))
            canvas.drawCircle(x, y, u * 0.040f, fill(0xFFFDFBF6.toInt()))
            canvas.drawLine(x, y, x, y - u * 0.026f, line(EDGE, u * 0.012f))
            canvas.drawLine(x, y, x + u * 0.018f, y, line(EDGE, u * 0.012f))
        }
    }
}
