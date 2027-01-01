package com.example.model

import android.graphics.Color
import android.graphics.Path
import com.example.model.CharacterRig.Companion.HALF_PI
import com.example.model.CharacterRig.Companion.blend
import com.example.model.CharacterRig.Companion.withAlpha
import kotlin.math.cos
import kotlin.math.sin

/** Where the middle of an eye, and so of a lens, sits on the head, measured from the nose. */
internal const val EYE_AZIMUTH = 0.40f

private const val PLASTIC = 0.036f

/**
 * Glasses that sit on the face like the eyes do, so they turn with the head. [radius] is that of the
 * face, [y] the height of the eyes, and [earAzimuth] and [earY] say where the arms go.
 */
internal fun CharacterRig.glasses(kind: Glasses, frame: Int, u: Float, radius: Float, y: Float, earAzimuth: Float, earY: Float) {
    val turn = faceYaw + pose.lookX * 0.16f
    val halfWidth = when (kind) {
        Glasses.ROUND -> 0.172f
        Glasses.HEART, Glasses.STAR -> 0.190f
        else -> 0.180f
    } * u

    /** The place on the screen of a spot [local] beside [azimuth], or null when it is around the corner. */
    fun screenX(azimuth: Float, local: Float): Float? {
        val z = cos(turn + azimuth)
        return if (z < 0.16f) null else radius * sin(turn + azimuth) + local * 1.25f * z / (z + 0.25f)
    }

    val arms = Path()
    for (side in intArrayOf(-1, 1)) {
        val lens = screenX(side * EYE_AZIMUTH, side * halfWidth) ?: continue
        val ear = faceYaw + side * earAzimuth
        val end = radius * 1.02f * sin(ear.coerceIn(-HALF_PI, HALF_PI))
        // On the far side the lens already reaches the edge of the face
        if ((end - lens) * side <= 0f) continue
        arms.moveTo(lens, y - u * 0.05f)
        arms.lineTo(end, earY)
    }
    val left = screenX(-EYE_AZIMUTH, halfWidth)
    val right = screenX(EYE_AZIMUTH, -halfWidth)
    val nose = screenX(0f, 0f)
    if ((left ?: nose) != null && (right ?: nose) != null && (left != null || right != null)) {
        val from = left ?: nose!!
        val to = right ?: nose!!
        arms.moveTo(from, y - u * 0.02f)
        arms.quadTo((from + to) / 2f, y - u * 0.065f, to, y - u * 0.02f)
    }
    // A light frame needs an edge on light skin
    val rim = if (Color.luminance(frame) > 0.6f) blend(frame, 0xFF5B4A52.toInt(), 0.55f) else null
    if (rim != null) canvas.drawPath(arms, line(rim, u * (PLASTIC + 0.022f)))
    canvas.drawPath(arms, line(frame, u * PLASTIC))

    for (side in intArrayOf(-1, 1)) {
        onFace(side * EYE_AZIMUTH, y, radius) { alpha ->
            val a = (alpha * 255).toInt()
            val outline = path
            outline.reset()
            lens(outline, kind, side.toFloat(), halfWidth, u)
            val glass = when (kind) {
                Glasses.SUN -> withAlpha(0xFF2A2733.toInt(), (alpha * 238).toInt())
                Glasses.HEART -> withAlpha(0xFFFF7FA6.toInt(), (alpha * 105).toInt())
                Glasses.STAR -> withAlpha(0xFFFFD45C.toInt(), (alpha * 105).toInt())
                Glasses.AVIATOR -> withAlpha(0xFF7A5A3A.toInt(), (alpha * 150).toInt())
                else -> withAlpha(0xFFE4F3FF.toInt(), (alpha * 46).toInt())
            }
            canvas.drawPath(outline, fill(glass))
            // Light on the glass, at the outer upper corner
            val shine = if (kind == Glasses.SUN) 120 else 150
            canvas.drawLine(-u * 0.085f, -u * 0.005f, -u * 0.035f, -u * 0.075f, line(withAlpha(Color.WHITE, (alpha * shine).toInt()), u * 0.022f))
            if (rim != null) canvas.drawPath(outline, line(withAlpha(rim, a), u * (PLASTIC + 0.022f)))
            canvas.drawPath(outline, line(withAlpha(frame, a), u * PLASTIC))
        }
    }
}

/** The shape of one lens around 0, 0; [side] is -1 for the one at screen left. */
private fun lens(p: Path, kind: Glasses, side: Float, w: Float, u: Float) {
    when (kind) {
        Glasses.CAT -> {
            val h = u * 0.145f
            p.moveTo(-side * w * 0.92f, -h * 0.55f)
            p.quadTo(side * w * 0.1f, -h * 1.05f, side * w * 1.22f, -h * 1.42f)
            p.quadTo(side * w * 1.18f, h * 0.55f, side * w * 0.45f, h * 0.98f)
            p.quadTo(-side * w * 0.95f, h * 1.12f, -side * w * 0.92f, -h * 0.55f)
        }
        Glasses.SUN -> {
            val h = u * 0.150f
            p.moveTo(-side * w * 0.95f, -h * 0.85f)
            p.lineTo(side * w * 1.10f, -h * 0.98f)
            p.quadTo(side * w * 1.10f, h * 0.70f, side * w * 0.35f, h)
            p.quadTo(-side * w * 0.90f, h * 1.05f, -side * w * 0.95f, -h * 0.85f)
        }
        Glasses.HEART -> {
            p.moveTo(0f, w * 1.02f)
            p.cubicTo(-w * 1.55f, w * 0.05f, -w * 0.95f, -w * 1.40f, 0f, -w * 0.62f)
            p.cubicTo(w * 0.95f, -w * 1.40f, w * 1.55f, w * 0.05f, 0f, w * 1.02f)
        }
        Glasses.AVIATOR -> {
            val h = u * 0.165f
            p.moveTo(-side * w * 0.80f, -h * 0.80f)
            p.quadTo(side * w * 0.2f, -h * 1.02f, side * w * 1.02f, -h * 0.72f)
            p.cubicTo(side * w * 1.15f, h * 0.55f, side * w * 0.60f, h * 1.15f, side * w * 0.10f, h * 1.05f)
            p.cubicTo(-side * w * 0.55f, h * 0.90f, -side * w * 0.95f, h * 0.05f, -side * w * 0.80f, -h * 0.80f)
        }
        Glasses.STAR -> for (i in 0 until 10) {
            val angle = (-90f + i * 36f) * CharacterRig.RAD
            val reach = w * (if (i % 2 == 0) 1.22f else 0.66f)
            if (i == 0) p.moveTo(cos(angle) * reach, sin(angle) * reach) else p.lineTo(cos(angle) * reach, sin(angle) * reach)
        }
        Glasses.NARROW -> p.addRoundRect(-w, -u * 0.095f, w, u * 0.095f, u * 0.045f, u * 0.045f, Path.Direction.CW)
        Glasses.SQUARE -> p.addRoundRect(-w, -u * 0.150f, w, u * 0.150f, u * 0.05f, u * 0.05f, Path.Direction.CW)
        else -> p.addOval(-w, -w, w, w, Path.Direction.CW)
    }
    p.close()
}
