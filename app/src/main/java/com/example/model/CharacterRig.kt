package com.example.model

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * What people and animals share while being drawn: the turn of the body, and brushes that place
 * things on it. Every part has a fixed spot on the body as an azimuth (0 = front, +90 degrees = the
 * character's side at screen right). The turn moves that spot, so parts slide around the body and
 * disappear behind it instead of popping in and out.
 *
 * One instance is used for one drawing on one thread. [isPerson]: people let their longer arms hang a
 * little further away from the body.
 */
internal class CharacterRig(
    val canvas: Canvas, val pose: PetPoseState, private val isPerson: Boolean = false, private val carried: Carried = Carried.NONE
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val path = Path()
    val edge = Path()

    /** Turn in radians, -PI..PI. */
    val yaw: Float
    val sinY: Float
    val cosY: Float

    /** The face turns a little less than the body, which keeps an eye well inside a side profile. */
    val faceYaw: Float

    init {
        var turn = pose.yawDeg % 360f
        if (turn > 180f) turn -= 360f
        if (turn < -180f) turn += 360f
        yaw = turn * RAD
        sinY = sin(yaw)
        cosY = cos(yaw)
        faceYaw = yaw - 0.28f * sinY
    }

    // --- brushes -------------------------------------------------------------

    /** Always resets the shader too: a left-over alpha or shader would leak into the next part. */
    fun fill(color: Int): Paint = paint.apply {
        shader = null
        style = Paint.Style.FILL
        this.color = color
    }

    fun fill(gradient: Shader): Paint = paint.apply {
        style = Paint.Style.FILL
        color = Color.BLACK
        shader = gradient
    }

    fun line(color: Int, width: Float): Paint = paint.apply {
        shader = null
        style = Paint.Style.STROKE
        strokeWidth = width
        this.color = color
    }

    fun oval(cx: Float, cy: Float, rx: Float, ry: Float, p: Paint) =
        canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, p)

    /** A softly lit, outlined ball. */
    fun ball(cx: Float, cy: Float, rx: Float, ry: Float, light: Int, mid: Int, dark: Int, ink: Int, inkWidth: Float) {
        oval(cx, cy, rx, ry, line(ink, inkWidth * 2f))
        oval(
            cx, cy, rx, ry,
            fill(
                RadialGradient(
                    cx - rx * 0.32f, cy - ry * 0.40f, max(rx, ry) * 1.55f,
                    intArrayOf(light, mid, dark), BALL_STOPS, Shader.TileMode.CLAMP
                )
            )
        )
    }

    fun limb(x0: Float, y0: Float, x1: Float, y1: Float, width: Float, color: Int, ink: Int, inkWidth: Float) {
        canvas.drawLine(x0, y0, x1, y1, line(ink, width + inkWidth * 2f))
        canvas.drawLine(x0, y0, x1, y1, line(color, width))
    }

    fun groundShadow(cx: Float, groundY: Float, width: Float, transparent: Boolean) {
        val scale = (1f - pose.hopOffset * 0.34f).coerceIn(0.55f, 1f)
        val rx = width * 0.5f * scale * (1f + 0.65f * pose.lieAmount)
        canvas.save()
        canvas.translate(cx, groundY)
        canvas.scale(1f, 0.18f)
        canvas.drawCircle(
            0f, 0f, rx,
            fill(
                RadialGradient(
                    0f, 0f, rx,
                    Color.argb(if (transparent) 120 else 70, 40, 25, 50), Color.argb(0, 40, 25, 50),
                    Shader.TileMode.CLAMP
                )
            )
        )
        canvas.restore()
    }

    // --- arms ----------------------------------------------------------------

    /** Where the hand points from the shoulder, on screen; z > 0 is towards the viewer. */
    class ArmDirection(val x: Float, val y: Float, val z: Float, val raised: Boolean)

    fun armDirection(isRight: Boolean): ArmDirection {
        val step = sin(pose.walkCycle) * (if (isRight) 1f else -1f)
        // out = away from the body, ahead = where the character looks, down = towards the feet
        var out = if (isPerson) 0.74f else 0.30f
        var ahead = 0.04f + step * 0.62f
        var down = 0.94f
        fun blend(amount: Float, o: Float, a: Float, d: Float) {
            val k = amount.coerceIn(0f, 1f)
            out += (o - out) * k
            ahead += (a - ahead) * k
            down += (d - down) * k
        }
        if (pose.angryAmount > 0f) blend(pose.angryAmount, 0.72f, 0.1f, 0.55f + sin(pose.walkCycle * 3f) * 0.25f)
        if (pose.hugAmount > 0f) blend(pose.hugAmount, 0.62f, 0.75f, 0.12f - 0.2f * sin(pose.particleProgress * PI.toFloat()))
        if (holds(isRight)) {
            // Both hands full: a little further apart
            blend(holdAmount(isRight), if (isGiven(isRight)) 0.30f else 0.52f, 0.72f, 0.34f)
            if (isGiven(isRight)) blend(pose.sipAmount, -0.30f, 0.62f, if (isPerson) -0.20f else -0.40f)
        }
        if (pose.typeAmount > 0f) blend(pose.typeAmount, 0.10f, 0.92f, 0.30f + 0.10f * sin(pose.busyPhase + (if (isRight) 0f else PI.toFloat())))
        if (pose.danceAmount > 0f && !holds(isRight)) {
            val up = sin(pose.busyPhase) * (if (isRight) 1f else -1f)
            blend(pose.danceAmount, 0.80f, 0.16f, 0.08f - 0.72f * up)
        }
        if (pose.stretchAmount > 0f) blend(pose.stretchAmount, 0.92f, 0.02f, -0.72f)
        if (isRight) {
            // The hand is close to the glass and goes from side to side
            if (pose.wipeAmount > 0f) blend(pose.wipeAmount, 0.18f + 0.95f * sin(pose.busyPhase), 0.42f, -0.72f + 0.22f * kotlin.math.cos(pose.busyPhase * 2f))
            if (pose.kissAmount > 0f) blend(pose.kissAmount, -0.42f, 0.55f, -0.62f)
            if (pose.waveStrength > 0f) {
                val swing = sin(pose.wavePhase) * 0.42f
                blend(pose.waveStrength, 0.72f + swing, 0.12f, -0.78f + swing * 0.5f)
            }
            if (pose.visitAmount > 0f) blend(pose.visitAmount, 0.66f, 0.62f + sin(pose.particleProgress * 22f) * 0.3f, -0.42f)
        }
        val length = kotlin.math.sqrt(out * out + ahead * ahead + down * down).coerceAtLeast(0.01f)
        val side = if (isRight) 1f else -1f
        return ArmDirection(
            x = (side * out * cosY + ahead * sinY) / length,
            y = down / length,
            z = (-side * out * sinY + ahead * cosY) / length,
            raised = down < 0.1f
        )
    }

    private fun isGiven(isRight: Boolean) = pose.prop != HeldProp.NONE && isRight != pose.propOnLeft

    private fun ownProp(isRight: Boolean) = if (isRight) carried.right else carried.left

    /** What the pose puts into this hand, or else what the person carries around. */
    fun propIn(isRight: Boolean): HeldProp = if (isGiven(isRight)) pose.prop else ownProp(isRight)

    private fun holdAmount(isRight: Boolean): Float {
        if (ownProp(isRight) == HeldProp.NONE) return if (isGiven(isRight)) pose.holdAmount else 0f
        // A hand that carried something already is held out, only the thing in it changes
        if (isGiven(isRight)) return 1f
        var busy = maxOf(pose.hugAmount, pose.typeAmount, pose.danceAmount, pose.stretchAmount, maxOf(pose.hipsAmount, pose.angryAmount, pose.lieAmount))
        if (isRight) busy = maxOf(busy, pose.waveStrength, pose.kissAmount, maxOf(pose.visitAmount, pose.wipeAmount))
        return 1f - smooth(busy * 2.5f)
    }

    fun holds(isRight: Boolean) = propIn(isRight) != HeldProp.NONE && holdAmount(isRight) > 0.15f

    fun sipAmount(isRight: Boolean) = if (isGiven(isRight)) pose.sipAmount else 0f

    /** Elbow and hand, measured from the shoulder. */
    class ArmJoints(val elbowX: Float, val elbowY: Float, val handX: Float, val handY: Float)

    fun armJoints(isRight: Boolean, dir: ArmDirection, length: Float): ArmJoints {
        // Stretched out, or towards the viewer, it looks longer
        val reach = length * (1f + (if (isRight) 0.45f * pose.wipeAmount else 0f) + 0.40f * pose.stretchAmount)
        // An arm that is busy with something else does not go to the hip.
        val k = if (holds(isRight) || dir.raised) 0f else pose.hipsAmount.coerceIn(0f, 1f)
        val side = if (isRight) 1f else -1f
        fun mix(straight: Float, hip: Float) = (straight + (hip - straight) * k) * reach
        return ArmJoints(
            elbowX = mix(dir.x * 0.5f, side * (if (isPerson) 0.74f else 0.66f) * cosY - 0.22f * sinY),
            elbowY = mix(dir.y * 0.5f, 0.50f),
            handX = mix(dir.x, side * (if (isPerson) 0.36f else 0.10f) * cosY + 0.16f * sinY),
            handY = mix(dir.y, 0.86f)
        )
    }

    fun bentLimb(x: Float, y: Float, joints: ArmJoints, width: Float, color: Int, ink: Int, inkWidth: Float) {
        path.reset()
        path.moveTo(x, y)
        path.lineTo(x + joints.elbowX, y + joints.elbowY)
        path.lineTo(x + joints.handX, y + joints.handY)
        canvas.drawPath(path, line(ink, width + inkWidth * 2f))
        canvas.drawPath(path, line(color, width))
    }

    /** Leans or lays down the figure that is drawn next, standing with its feet at 0, 0. */
    fun restingTransform(length: Float, unit: Float) {
        val lie = pose.lieAmount.coerceIn(0f, 1f)
        if (lie > 0f) {
            canvas.translate(length * 0.5f * lie, -unit * 0.36f * lie)
            // Not quite flat, because the head lies on a pillow
            canvas.rotate(-LIE_ANGLE * lie)
        }
        if (pose.leanAmount != 0f) canvas.rotate(11f * pose.leanAmount)
    }

    /** Mattress and pillow, under a figure whose feet are at 0, 0 while it stands. */
    fun bed(length: Float, u: Float) {
        val a = smooth((pose.lieAmount - 0.25f) / 0.45f)
        if (a <= 0f) return
        canvas.save()
        canvas.scale(a, a)
        val left = -length * 0.5f - u * 0.24f
        val right = length * 0.5f + u * 0.30f
        soft(left, -u * 0.15f, right, u * 0.03f, u * 0.08f, 0xFFFFFDF6.toInt(), 0xFFD9D3E6.toInt(), u)
        soft(left + u * 0.06f, -u * 0.44f, left + u * 1.30f, -u * 0.10f, u * 0.17f, Color.WHITE, 0xFFCFDDF3.toInt(), u)
        canvas.restore()
    }

    private fun soft(l: Float, t: Float, r: Float, b: Float, round: Float, light: Int, dark: Int, u: Float) {
        canvas.drawRoundRect(l, t, r, b, round, round, fill(android.graphics.LinearGradient(0f, t, 0f, b, light, dark, Shader.TileMode.CLAMP)))
        canvas.drawRoundRect(l, t, r, b, round, round, line(BED_INK, u * 0.026f))
    }

    private fun blanketEdge(length: Float, shoulder: Float, u: Float) =
        length * 0.5f - shoulder * cos(LIE_ANGLE * RAD - HALF_PI) + u * 0.04f

    /** Nothing sticks out of the blanket: neither arms nor long hair. */
    fun hideUnderBlanket(length: Float, shoulder: Float, u: Float) {
        if (pose.lieAmount < 0.95f) return
        val left = blanketEdge(length, shoulder, u)
        val right = left + (length * 0.5f + u * 0.20f - left) * 0.14f
        // Round, so that long hair ends softly at the blanket
        val upper = u * 0.9f
        val lower = u * 0.5f
        path.reset()
        path.addRoundRect(
            -length * 3f, -u * 1.7f, right, u * 0.1f,
            floatArrayOf(0f, 0f, upper, upper, lower, lower, 0f, 0f), Path.Direction.CW
        )
        canvas.clipPath(path)
    }

    /** The blanket over somebody lying down; [shoulder] is the height of the shoulders while standing. */
    fun blanket(length: Float, shoulder: Float, u: Float, skin: Int, skinInk: Int) {
        val a = smooth((pose.lieAmount - 0.55f) / 0.45f)
        if (a <= 0f) return
        val end = length * 0.5f + u * 0.20f
        val left = end + (blanketEdge(length, shoulder, u) - end) * a // pulled up from the feet
        val breath = 1f + (pose.squashY - 1f) * 2.5f
        val high = -u * 1.02f * breath
        val w = end - left
        path.reset()
        path.moveTo(left - u * 0.02f, -u * 0.05f)
        path.cubicTo(left - u * 0.16f, high * 0.45f, left - u * 0.10f, high * 0.95f, left + w * 0.12f, high)
        path.cubicTo(left + w * 0.32f, high * 1.05f, left + w * 0.46f, high * 0.86f, left + w * 0.66f, high * 0.78f)
        path.cubicTo(left + w * 0.86f, high * 0.72f, end + u * 0.05f, high * 0.62f, end + u * 0.05f, -u * 0.05f)
        path.quadTo(left + w * 0.5f, u * 0.05f, left - u * 0.02f, -u * 0.05f)
        path.close()
        canvas.drawPath(path, fill(android.graphics.LinearGradient(0f, high, 0f, 0f, 0xFFB9C6FF.toInt(), 0xFF7C8FDB.toInt(), Shader.TileMode.CLAMP)))
        canvas.save()
        canvas.clipPath(path)
        // Folds, small hearts, and the turned down edge
        edge.reset()
        edge.moveTo(left + w * 0.50f, high * 0.80f)
        edge.quadTo(left + w * 0.62f, high * 0.45f, left + w * 0.55f, -u * 0.08f)
        edge.moveTo(left + w * 0.76f, high * 0.68f)
        edge.quadTo(left + w * 0.84f, high * 0.40f, left + w * 0.80f, -u * 0.08f)
        canvas.drawPath(edge, line(withAlpha(0xFF5566B0.toInt(), 95), u * 0.03f))
        val pattern = Path(path)
        for (i in 0 until 5) heart(left + w * (0.30f + 0.15f * i), high * (if (i % 2 == 0) 0.52f else 0.28f), u * 0.055f, withAlpha(Color.WHITE, 190))
        edge.reset()
        edge.moveTo(left + w * 0.07f, high * 1.06f)
        edge.quadTo(left - u * 0.10f, high * 0.55f, left + u * 0.02f, 0f)
        canvas.drawPath(edge, line(0xFFFFFBF0.toInt(), u * 0.24f))
        canvas.restore()
        canvas.drawPath(pattern, line(BED_INK, u * 0.030f))
        // Fingers that hold the edge
        if (a > 0.9f) for (i in 0..1) {
            val x = left + u * (0.02f + 0.02f * i)
            val y = -u * (0.40f - 0.12f * i)
            canvas.drawCircle(x, y, u * 0.075f, line(skinInk, u * 0.045f))
            canvas.drawCircle(x, y, u * 0.075f, fill(skin))
        }
    }

    /** The cloth in the hand that wipes the screen. */
    fun cloth(x: Float, y: Float, u: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(sin(pose.busyPhase) * 16f)
        path.reset()
        path.moveTo(-u * 0.27f, -u * 0.19f)
        path.quadTo(0f, -u * 0.27f, u * 0.26f, -u * 0.20f)
        path.quadTo(u * 0.32f, 0f, u * 0.25f, u * 0.19f)
        path.quadTo(u * 0.10f, u * 0.13f, 0f, u * 0.21f)
        path.quadTo(-u * 0.12f, u * 0.14f, -u * 0.26f, u * 0.20f)
        path.quadTo(-u * 0.31f, 0f, -u * 0.27f, -u * 0.19f)
        path.close()
        canvas.drawPath(path, line(0xFF8A6A1F.toInt(), u * 0.045f))
        canvas.drawPath(path, fill(0xFFFFD95E.toInt()))
        canvas.save()
        canvas.clipPath(path)
        for (i in -1..1) canvas.drawLine(i * u * 0.17f, -u * 0.3f, i * u * 0.17f, u * 0.3f, line(withAlpha(Color.WHITE, 150), u * 0.035f))
        canvas.restore()
        canvas.restore()
    }

    // --- face ----------------------------------------------------------------

    /**
     * Draws something flat that sits on the head at [azimuth]. It gets narrower towards the edge
     * and fades out just before it goes around the corner.
     */
    inline fun onFace(azimuth: Float, y: Float, radius: Float, block: (alpha: Float) -> Unit) {
        val angle = faceYaw + pose.lookX * 0.16f + azimuth
        val z = cos(angle)
        if (z < 0.16f) return
        canvas.save()
        canvas.translate(radius * sin(angle), y)
        canvas.scale(1.25f * z / (z + 0.25f), 1f)
        block(((z - 0.16f) / 0.08f).coerceAtMost(1f))
        canvas.restore()
    }

    class EyeLook(val color: Int, val iris: Int, val rx: Float, val ry: Float, val lashes: Boolean, val brow: Int, val browWidth: Float = 0.040f, val shape: EyeShape = EyeShape.ROUND)

    fun eye(u: Float, isLeft: Boolean, look: EyeLook, alpha: Float) {
        val a = (alpha * 255).toInt()
        val outward = if (isLeft) -1f else 1f
        val rx = u * look.rx
        val ry = u * look.ry
        val lid = if (isLeft) pose.blinkAmount else max(pose.blinkAmount, pose.winkAmount)
        val closed = lid > 0.6f || (pose.kissAmount > 0.35f && !isLeft)
        if (!closed && look.shape == EyeShape.SMILING) {
            canvas.drawArc(-rx * 1.15f, -ry * 0.55f, rx * 1.15f, ry * 0.95f, 195f, 150f, false, line(withAlpha(look.color, a), u * 0.052f))
            if (look.lashes) canvas.drawLine(outward * rx * 1.08f, ry * 0.02f, outward * rx * 1.50f, -ry * 0.22f, line(withAlpha(look.color, a), u * 0.036f))
        } else if (!closed && (look.shape == EyeShape.DOT || look.shape == EyeShape.HEART)) {
            canvas.save()
            canvas.scale(1f, 1f - lid * 0.85f)
            if (look.shape == EyeShape.HEART) {
                heart(0f, 0f, ry * 1.42f, withAlpha(blend(look.iris, look.color, 0.55f), a))
                heart(0f, 0f, ry * 1.16f, withAlpha(look.iris, a))
                canvas.drawCircle(-rx * 0.48f, -ry * 0.36f, rx * 0.24f, fill(withAlpha(Color.WHITE, a)))
            } else {
                oval(0f, 0f, rx * 0.62f, rx * 0.72f, fill(withAlpha(blend(look.iris, look.color, 0.62f), a)))
                canvas.drawCircle(-rx * 0.18f, -rx * 0.24f, rx * 0.19f, fill(withAlpha(Color.WHITE, a)))
            }
            canvas.restore()
            if (look.lashes) canvas.drawLine(outward * rx * 0.80f, -ry * 0.50f, outward * rx * 1.30f, -ry * 0.80f, line(withAlpha(look.color, a), u * 0.034f))
        } else if (closed) {
            canvas.drawArc(-rx, -u * 0.02f, rx, u * 0.10f, 195f, 150f, false, line(withAlpha(look.color, a), u * 0.05f))
        } else {
            canvas.save()
            canvas.scale(1f, 1f - lid * 0.85f)
            if (look.shape == EyeShape.CAT) canvas.rotate(-outward * 13f)
            if (look.shape == EyeShape.DROOPY) canvas.rotate(outward * 15f)
            if (look.shape in OVAL_EYES) {
                oval(0f, 0f, rx, ry, fill(withAlpha(look.color, a)))
            } else {
                eyeOutline(look.shape, rx, ry)
                canvas.drawPath(path, fill(withAlpha(look.color, a)))
                canvas.clipPath(path)
            }
            oval(0f, ry * 0.40f, rx * 0.74f, ry * 0.46f, fill(withAlpha(look.iris, a)))
            val gaze = pose.lookX * rx * 0.2f
            if (look.shape == EyeShape.SPARKLING) star(-rx * 0.22f + gaze, -ry * 0.32f, rx * 0.72f, withAlpha(Color.WHITE, a))
            else canvas.drawCircle(-rx * 0.30f + gaze, -ry * 0.38f, rx * 0.38f, fill(withAlpha(Color.WHITE, a)))
            canvas.drawCircle(rx * 0.34f + gaze, ry * 0.34f, rx * 0.17f, fill(withAlpha(Color.WHITE, (a * 0.85f).toInt())))
            canvas.restore()
            if (look.shape == EyeShape.DROOPY) {
                if (look.lashes) canvas.drawLine(outward * rx * 1.12f, ry * 0.30f, outward * rx * 1.58f, ry * 0.34f, line(withAlpha(look.color, a), u * 0.038f))
            } else if (look.shape == EyeShape.SLEEPY) {
                // The heavy lid, lower at the outer corner
                val open = ry * (1f - lid * 0.85f)
                path.reset()
                path.moveTo(-outward * rx * 1.02f, -open * 0.12f)
                path.quadTo(0f, -open * 0.86f, outward * rx * 1.12f, open * 0.02f)
                canvas.drawPath(path, line(withAlpha(look.color, a), u * 0.040f))
                if (look.lashes) canvas.drawLine(outward * rx * 1.12f, open * 0.02f, outward * rx * 1.50f, open * 0.04f, line(withAlpha(look.color, a), u * 0.036f))
            } else if (look.shape == EyeShape.ALMOND || look.shape == EyeShape.CAT) {
                val tip = if (look.shape == EyeShape.CAT) -ry * 0.62f else -ry * 0.12f
                if (look.lashes) canvas.drawLine(outward * rx * 1.12f, tip, outward * rx * 1.58f, tip - ry * 0.34f, line(withAlpha(look.color, a), u * 0.038f))
            } else if (look.lashes) {
                val lash = line(withAlpha(look.color, a), u * 0.036f)
                canvas.drawArc(-rx * 1.12f, -ry * 1.10f, rx * 1.12f, ry * 0.8f, 205f, 130f, false, lash)
                canvas.drawLine(outward * rx * 0.95f, -ry * 0.55f, outward * rx * 1.45f, -ry * 0.88f, lash)
            }
        }
        // Brows: always for people, for animals only when they are cross.
        val browAlpha = if (Color.alpha(look.brow) == 0) max(pose.angryAmount, pose.sadAmount).coerceIn(0f, 1f) else 1f
        if (browAlpha > 0.1f) {
            val brow = line(withAlpha(look.brow or OPAQUE, (a * browAlpha * 0.9f).toInt()), u * look.browWidth)
            val frown = pose.angryAmount.coerceIn(0f, 1f)
            val worry = pose.sadAmount.coerceIn(0f, 1f) * (1f - frown)
            val inner = -ry - u * (0.085f - 0.065f * frown + 0.030f * worry)
            val outer = -ry - u * (0.060f + 0.045f * frown - 0.045f * worry)
            path.reset()
            path.moveTo(-outward * rx * 0.85f, inner)
            path.quadTo(0f, min(inner, outer) - u * 0.035f * (1f - frown) * (1f - worry), outward * rx * 0.95f, outer)
            canvas.drawPath(path, brow)
        }
    }

    /** Puts the outline of an eye that is not simply oval into [path]. */
    private fun eyeOutline(shape: EyeShape, rx: Float, ry: Float) {
        path.reset()
        if (shape == EyeShape.SLEEPY) {
            path.moveTo(-rx, -ry * 0.10f)
            path.quadTo(0f, -ry * 0.86f, rx, -ry * 0.10f)
            path.cubicTo(rx * 1.05f, ry * 0.62f, rx * 0.55f, ry, 0f, ry)
            path.cubicTo(-rx * 0.55f, ry, -rx * 1.05f, ry * 0.62f, -rx, -ry * 0.10f)
        } else {
            // Pointed at both corners
            path.moveTo(-rx * 1.28f, ry * 0.08f)
            path.cubicTo(-rx * 0.70f, -ry * 1.05f, rx * 0.70f, -ry * 1.05f, rx * 1.28f, ry * 0.08f)
            path.cubicTo(rx * 0.70f, ry * 1.05f, -rx * 0.70f, ry * 1.05f, -rx * 1.28f, ry * 0.08f)
        }
        path.close()
    }

    fun cheek(u: Float, color: Int, alpha: Float) {
        val strength = (0.55f + pose.kissAmount * 0.3f + pose.angryAmount * 0.25f).coerceAtMost(0.9f) * alpha
        canvas.save()
        canvas.scale(1f, 0.62f)
        canvas.drawCircle(
            0f, 0f, u * 0.125f,
            fill(
                RadialGradient(
                    0f, 0f, u * 0.125f,
                    intArrayOf(withAlpha(color, (strength * 255).toInt()), withAlpha(color, (strength * 170).toInt()), withAlpha(color, 0)),
                    BALL_STOPS, Shader.TileMode.CLAMP
                )
            )
        )
        canvas.restore()
    }

    fun mouth(u: Float, ink: Int, alpha: Float, catMouth: Boolean, lips: Int = 0) {
        val a = (alpha * 255).toInt()
        when {
            pose.kissAmount > 0.2f -> {
                val s = 0.76f + pose.kissAmount * 0.44f
                oval(0f, 0f, u * 0.062f * s, u * 0.058f * s, fill(withAlpha(0xFFF0457A.toInt(), a)))
                canvas.drawCircle(-u * 0.018f, -u * 0.02f, u * 0.016f, fill(withAlpha(Color.WHITE, (a * 0.8f).toInt())))
            }
            pose.angryAmount > 0.2f ->
                canvas.drawArc(-u * 0.09f, 0f, u * 0.09f, u * 0.11f, 205f, 130f, false, line(withAlpha(ink, a), u * 0.042f))
            pose.sadAmount > 0.25f ->
                canvas.drawArc(-u * 0.07f, u * 0.005f, u * 0.07f, u * 0.09f, 205f, 130f, false, line(withAlpha(ink, a), u * 0.036f))
            pose.winkAmount > 0.25f -> {
                // Half smile: only the corner under the closed eye goes up
                path.reset()
                path.moveTo(-u * 0.065f, u * 0.012f)
                path.cubicTo(-u * 0.01f, u * 0.045f, u * 0.075f, u * 0.035f, u * 0.115f, -u * 0.045f)
                canvas.drawPath(path, line(withAlpha(ink, a), u * 0.036f))
                canvas.drawArc(u * 0.095f, -u * 0.075f, u * 0.145f, -u * 0.025f, 330f, 110f, false, line(withAlpha(ink, a / 2), u * 0.022f))
            }
            pose.singAmount > 0.1f -> {
                val open = pose.singAmount
                oval(0f, u * 0.02f, u * (0.050f + 0.025f * open), u * (0.028f + 0.052f * open), fill(withAlpha(0xFF8E2F45.toInt(), a)))
                oval(0f, u * 0.02f, u * (0.050f + 0.025f * open), u * (0.028f + 0.052f * open), line(withAlpha(ink, a), u * 0.024f))
            }
            pose.danceAmount > 0.3f || pose.waveStrength > 0.2f || pose.visitAmount > 0.2f || pose.hugAmount > 0.4f -> {
                path.reset()
                path.moveTo(-u * 0.095f, -u * 0.03f)
                path.quadTo(0f, u * 0.005f, u * 0.095f, -u * 0.03f)
                path.cubicTo(u * 0.085f, u * 0.10f, -u * 0.085f, u * 0.10f, -u * 0.095f, -u * 0.03f)
                path.close()
                if (lips != 0) canvas.drawPath(path, line(withAlpha(lips, a), u * 0.060f))
                canvas.drawPath(path, fill(withAlpha(0xFF8E2F45.toInt(), a)))
                oval(0f, u * 0.045f, u * 0.045f, u * 0.022f, fill(withAlpha(0xFFFF8095.toInt(), a)))
                canvas.drawPath(path, line(withAlpha(ink, a), u * (if (lips != 0) 0.014f else 0.026f)))
            }
            lips != 0 -> lips(u, lips, ink, a)
            catMouth -> {
                val brush = line(withAlpha(ink, a), u * 0.036f)
                canvas.drawArc(-u * 0.10f, -u * 0.05f, 0f, u * 0.04f, 10f, 150f, false, brush)
                canvas.drawArc(0f, -u * 0.05f, u * 0.10f, u * 0.04f, 20f, 150f, false, brush)
            }
            else ->
                canvas.drawArc(-u * 0.085f, -u * 0.06f, u * 0.085f, u * 0.045f, 20f, 140f, false, line(withAlpha(ink, a), u * 0.036f))
        }
    }

    /** A smile with lipstick. */
    private fun lips(u: Float, color: Int, ink: Int, a: Int) {
        path.reset()
        path.moveTo(-u * 0.098f, u * 0.004f)
        path.cubicTo(-u * 0.060f, u * 0.006f, -u * 0.040f, -u * 0.014f, -u * 0.022f, -u * 0.014f)
        path.quadTo(0f, -u * 0.002f, u * 0.022f, -u * 0.014f)
        path.cubicTo(u * 0.040f, -u * 0.014f, u * 0.060f, u * 0.006f, u * 0.098f, u * 0.004f)
        path.cubicTo(u * 0.060f, u * 0.078f, -u * 0.060f, u * 0.078f, -u * 0.098f, u * 0.004f)
        path.close()
        canvas.drawPath(path, fill(withAlpha(color, a)))
        edge.reset()
        edge.moveTo(-u * 0.098f, u * 0.004f)
        edge.quadTo(0f, u * 0.048f, u * 0.098f, u * 0.004f)
        canvas.drawPath(edge, line(withAlpha(blend(color, ink, 0.55f), a), u * 0.016f))
    }

    // --- effects around the character -----------------------------------------

    fun hugRing(cx: Float, cy: Float, u: Float) {
        val p = pose.particleProgress
        if (pose.hugAmount > 0.1f && p > 0f) {
            canvas.drawCircle(cx, cy, u * (0.9f + p * 0.9f), line(withAlpha(0xFFFF8552.toInt(), ((1f - p) * 145).toInt()), max(2f, u * 0.07f * (1f - p))))
        }
    }

    fun effects(cx: Float, lipX: Float, lipY: Float, knockX: Float, knockY: Float, headCy: Float, u: Float) {
        val p = pose.particleProgress.coerceIn(0f, 1f)
        val fade = 1f - p

        if (pose.visitAmount > 0.1f) {
            val k = (p * 3f) % 1f
            canvas.drawCircle(knockX, knockY, u * (0.14f + k * 0.58f), line(withAlpha(0xFF2EC4B6.toInt(), ((1f - k) * 240).toInt()), max(2f, u * 0.07f * (1f - k))))
            canvas.drawCircle(knockX, knockY, u * (0.08f + k * 0.36f), line(withAlpha(Color.WHITE, ((1f - k) * 210).toInt()), max(2f, u * 0.05f * (1f - k))))
        }
        if (pose.kissAmount > 0.08f) {
            val start = if (p > 0.01f) p else 0.35f
            val drift = if (sinY < -0.05f) -1f else 1f
            for (i in 0 until 6) {
                val t = (start + i * 0.14f) % 1f
                val x = lipX + sin(i * 1.4f + t * 4f) * u * (0.25f + t * 0.52f) + drift * t * u * 0.42f
                heart(x, lipY - t * u, u * (0.14f + (1f - t) * 0.12f), withAlpha(if (i % 2 == 0) 0xFFFF477E.toInt() else 0xFFFF85A1.toInt(), ((1f - t) * 245).toInt()))
            }
        }
        if (pose.angryAmount > 0.1f) {
            val start = if (p > 0.01f) p else 0.4f
            for (i in 0 until 4) {
                val side = if (i % 2 == 0) -1f else 1f
                val t = (start + i * 0.22f) % 1f
                canvas.drawCircle(cx + side * u * (0.62f + t * 0.35f), headCy - u * (0.1f + t * 0.65f), u * (0.1f + t * 0.1f), fill(withAlpha(Color.WHITE, ((1f - t) * 220).toInt())))
            }
        }
        if (pose.waveStrength > 0.15f && p > 0f && p < 1f) {
            for (i in 0 until 8) {
                val a = i / 8f * TURN
                val d = u * (0.76f + p * 0.85f)
                canvas.drawCircle(cx + cos(a) * d, headCy + sin(a) * d * 0.7f, u * 0.066f, fill(withAlpha(CONFETTI[i % CONFETTI.size], (fade * 235).toInt())))
            }
        }
        if (pose.sparkleAmount > 0.1f) {
            val t = if (p > 0.01f) p else 0.35f
            for (i in 0 until 6) {
                val a = i / 6f * TURN + t * 3.5f
                val d = u * (0.78f + sin(t * PI.toFloat()) * 0.35f)
                star(cx + cos(a) * d, headCy + sin(a) * d * 0.72f, u * 0.13f, withAlpha(if (i % 2 == 0) 0xFFFFD166.toInt() else 0xFFA78BFA.toInt(), (max(0.25f, fade) * 245).toInt()))
            }
        }
    }

    fun heart(cx: Float, cy: Float, s: Float, color: Int) {
        path.reset()
        path.moveTo(cx, cy + s * 0.62f)
        path.cubicTo(cx - s * 1.15f, cy - s * 0.1f, cx - s * 0.8f, cy - s * 0.9f, cx, cy - s * 0.32f)
        path.cubicTo(cx + s * 0.8f, cy - s * 0.9f, cx + s * 1.15f, cy - s * 0.1f, cx, cy + s * 0.62f)
        path.close()
        canvas.drawPath(path, fill(color))
    }

    fun star(cx: Float, cy: Float, r: Float, color: Int) {
        val n = r * 0.34f
        path.reset()
        path.moveTo(cx, cy - r)
        path.lineTo(cx + n, cy - n)
        path.lineTo(cx + r, cy)
        path.lineTo(cx + n, cy + n)
        path.lineTo(cx, cy + r)
        path.lineTo(cx - n, cy + n)
        path.lineTo(cx - r, cy)
        path.lineTo(cx - n, cy - n)
        path.close()
        canvas.drawPath(path, fill(color))
    }

    companion object {
        const val RAD = (PI / 180.0).toFloat()
        const val HALF_PI = (PI / 2.0).toFloat()
        const val TURN = (PI * 2.0).toFloat()
        private const val LIE_ANGLE = 77f
        private const val BED_INK = 0xFF4C5488.toInt()
        private const val OPAQUE = 0xFF000000.toInt()
        private val OVAL_EYES = setOf(EyeShape.ROUND, EyeShape.BIG, EyeShape.TALL, EyeShape.SPARKLING)
        private val BALL_STOPS = floatArrayOf(0f, 0.58f, 1f)
        private val CONFETTI = intArrayOf(0xFFFFB703.toInt(), 0xFFFF5C8A.toInt(), 0xFF2EC4B6.toInt(), 0xFF8B5CF6.toInt())

        fun withAlpha(color: Int, alpha: Int): Int = (color and 0xFFFFFF) or (alpha.coerceIn(0, 255) shl 24)

        fun blend(a: Int, b: Int, ratio: Float): Int {
            val t = ratio.coerceIn(0f, 1f)
            fun mix(x: Int, y: Int) = (x + (y - x) * t).toInt()
            return Color.rgb(mix(Color.red(a), Color.red(b)), mix(Color.green(a), Color.green(b)), mix(Color.blue(a), Color.blue(b)))
        }

        fun smooth(x: Float): Float {
            val t = x.coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        /** Half width of the head at height [t] (-1 = top, 1 = chin): round on top, full cheeks below. */
        fun headWidth(t: Float): Float {
            val p = if (t < 0f) 2.15f else 2.7f
            return (1f - abs(t).coerceAtMost(1f).pow(p)).pow(1f / p)
        }
    }
}
