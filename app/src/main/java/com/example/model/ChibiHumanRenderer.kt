package com.example.model

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.model.CharacterRig.Companion.HALF_PI
import com.example.model.CharacterRig.Companion.RAD
import com.example.model.CharacterRig.Companion.TURN
import com.example.model.CharacterRig.Companion.blend
import com.example.model.CharacterRig.Companion.headWidth
import com.example.model.CharacterRig.Companion.smooth
import com.example.model.CharacterRig.Companion.withAlpha
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Chibi person, drawable from any angle.
 *
 * The head is a ball of hair with a window of skin in it. The window's upper edge is the fringe, and
 * it is placed on the ball by azimuth, so the same few numbers give the front, the side profile and
 * the back of all hairstyles, with no switch between separate front and back drawings.
 */
object ChibiHumanRenderer {

    fun drawHuman(
        canvas: Canvas,
        width: Float,
        height: Float,
        species: PetSpecies,
        style: AvatarStyle,
        pose: PetPoseState,
        transparentMode: Boolean
    ) = HumanDrawing(CharacterRig(canvas, pose), species == PetSpecies.GIRL, style).draw(width, height, transparentMode)
}

/**
 * [fringe] holds pairs: position across the face (-1..1), height on the head (-1 top, 1 chin).
 * [nape] is how far down the hair ball reaches at the back.
 */
private class HairShape(
    val fringe: FloatArray,
    val softFringe: Boolean,
    val nape: Float,
    val side: Float = 66f * RAD,
    val curtain: Boolean = false,
    /** Where the long hair starts, measured from the nose; behind 94 degrees it is tucked behind the ears. */
    val curtainFrom: Float = 62f * RAD,
    val ears: Boolean = true,
    /** Size of the hair ball around the head, which has the size 1. */
    val volume: Float = 1.09f
)

private val HAIR_SHAPES: Map<HairStyle, HairShape> = HairStyle.entries.associateWith { style ->
    when (style) {
        HairStyle.WAVY -> HairShape(floatArrayOf(-1f, 0.05f, -0.72f, -0.22f, -0.32f, -0.52f, 0f, -0.80f, 0.32f, -0.52f, 0.72f, -0.22f, 1f, 0.05f), true, 0.72f, curtain = true, ears = false)
        HairStyle.LONG -> HairShape(floatArrayOf(-1f, 0.02f, -0.80f, -0.24f, -0.46f, -0.52f, 0.12f, -0.72f, 0.56f, -0.50f, 0.84f, -0.24f, 1f, 0.02f), true, 0.72f, curtain = true, curtainFrom = 100f * RAD)
        HairStyle.BOB -> HairShape(floatArrayOf(-1f, -0.10f, -0.5f, -0.25f, 0f, -0.29f, 0.5f, -0.25f, 1f, -0.10f), true, 0.72f, curtain = true, ears = false)
        HairStyle.PONYTAIL -> HairShape(floatArrayOf(-1f, -0.05f, -0.62f, -0.22f, -0.38f, -0.30f, 0.12f, -0.66f, 0.6f, -0.48f, 1f, -0.05f), true, 0.62f)
        HairStyle.MESSY -> HairShape(floatArrayOf(-1f, 0.02f, -0.80f, -0.26f, -0.52f, -0.14f, -0.26f, -0.46f, 0.04f, -0.12f, 0.30f, -0.46f, 0.56f, -0.14f, 0.80f, -0.28f, 1f, 0.02f), false, 0.66f)
        HairStyle.SHORT -> HairShape(floatArrayOf(-1f, -0.02f, -0.74f, -0.30f, -0.28f, -0.54f, 0.3f, -0.42f, 0.76f, -0.28f, 1f, -0.02f), true, 0.52f)
        HairStyle.CURLY -> HairShape(floatArrayOf(-1f, 0.02f, -0.78f, -0.34f, -0.54f, -0.22f, -0.28f, -0.38f, 0f, -0.24f, 0.28f, -0.38f, 0.54f, -0.22f, 0.78f, -0.34f, 1f, 0.02f), true, 0.62f, ears = false)
        HairStyle.SPIKY -> HairShape(floatArrayOf(-1f, -0.02f, -0.74f, -0.40f, -0.44f, -0.12f, -0.18f, -0.50f, 0.10f, -0.10f, 0.36f, -0.50f, 0.62f, -0.16f, 0.80f, -0.40f, 1f, -0.02f), false, 0.56f)
        HairStyle.SWEPT -> HairShape(floatArrayOf(-1f, 0.02f, -0.84f, -0.32f, -0.60f, -0.58f, -0.22f, -0.66f, 0.10f, -0.72f, 0.58f, -0.60f, 0.84f, -0.34f, 1f, 0.02f), true, 0.74f)
        HairStyle.BUN, HairStyle.BUNS -> HairShape(floatArrayOf(-1f, 0.02f, -0.86f, -0.26f, -0.58f, -0.52f, -0.10f, -0.70f, 0.40f, -0.60f, 0.82f, -0.30f, 1f, 0.02f), true, 0.52f, volume = 1.06f)
        HairStyle.BRAIDS -> HairShape(floatArrayOf(-1f, -0.02f, -0.80f, -0.24f, -0.42f, -0.46f, 0f, -0.78f, 0.42f, -0.46f, 0.80f, -0.24f, 1f, -0.02f), true, 0.62f)
        HairStyle.BANGS -> HairShape(floatArrayOf(-1f, 0.04f, -0.86f, -0.16f, -0.70f, -0.27f, 0f, -0.31f, 0.70f, -0.27f, 0.86f, -0.16f, 1f, 0.04f), true, 0.72f, curtain = true, ears = false)
        HairStyle.PIXIE -> HairShape(floatArrayOf(-1f, 0.18f, -0.84f, -0.10f, -0.50f, -0.24f, 0.05f, -0.30f, 0.46f, -0.62f, 0.80f, -0.34f, 1f, 0.12f), true, 0.60f)
        HairStyle.PARTED -> HairShape(floatArrayOf(-1f, -0.02f, -0.82f, -0.34f, -0.52f, -0.70f, -0.20f, -0.52f, 0.30f, -0.34f, 0.74f, -0.24f, 1f, -0.02f), true, 0.52f)
        HairStyle.QUIFF -> HairShape(floatArrayOf(-1f, -0.10f, -0.86f, -0.44f, -0.50f, -0.58f, 0f, -0.62f, 0.50f, -0.58f, 0.86f, -0.44f, 1f, -0.10f), true, 0.46f, volume = 1.05f)
        HairStyle.BUZZ -> HairShape(floatArrayOf(-1f, -0.12f, -0.88f, -0.46f, -0.55f, -0.56f, 0f, -0.60f, 0.55f, -0.56f, 0.88f, -0.46f, 1f, -0.12f), true, 0.46f, volume = 1.02f)
        HairStyle.AFRO -> HairShape(floatArrayOf(-1f, 0.02f, -0.80f, -0.32f, -0.52f, -0.40f, -0.26f, -0.50f, 0f, -0.44f, 0.26f, -0.50f, 0.52f, -0.40f, 0.80f, -0.32f, 1f, 0.02f), true, 0.62f, ears = false, volume = 1.14f)
    }
}

/** Tufts that stick out of the hair ball: azimuth and elevation in degrees, length in head radii. */
private val SPIKES = floatArrayOf(
    20f, 72f, 1.52f, 110f, 66f, 1.50f, 200f, 68f, 1.52f, 290f, 66f, 1.50f,
    -52f, 38f, 1.50f, 52f, 38f, 1.50f, 100f, 28f, 1.46f, 148f, 34f, 1.46f, 212f, 34f, 1.46f, 260f, 28f, 1.46f,
    88f, -2f, 1.32f, 132f, -6f, 1.34f, 180f, -4f, 1.36f, 228f, -6f, 1.34f, 272f, -2f, 1.32f
)
private val TUFTS = floatArrayOf(
    30f, 70f, 1.30f, 130f, 66f, 1.28f, 230f, 70f, 1.30f, 320f, 62f, 1.28f,
    -64f, 34f, 1.28f, 64f, 30f, 1.30f, 108f, 24f, 1.28f, 156f, 30f, 1.28f, 204f, 24f, 1.28f, 250f, 30f, 1.28f,
    92f, -8f, 1.22f, 136f, -16f, 1.24f, 180f, -12f, 1.24f, 224f, -16f, 1.24f, 268f, -8f, 1.22f
)
/** Waves pushed back from the forehead, and ends that flick out at the neck. */
private val WAVES = floatArrayOf(
    -28f, 62f, 1.24f, 24f, 64f, 1.28f, 80f, 58f, 1.24f, 130f, 60f, 1.22f, 230f, 60f, 1.22f, 280f, 58f, 1.24f,
    96f, 26f, 1.24f, 140f, 22f, 1.24f, 180f, 24f, 1.24f, 220f, 22f, 1.24f, 264f, 26f, 1.24f,
    108f, -10f, 1.26f, 144f, -14f, 1.28f, 180f, -12f, 1.28f, 216f, -14f, 1.28f, 252f, -10f, 1.26f,
    118f, -38f, 1.34f, 150f, -42f, 1.36f, 180f, -42f, 1.36f, 210f, -42f, 1.36f, 242f, -38f, 1.34f
)
private val CURLS = floatArrayOf(
    45f, 68f, 135f, 68f, 225f, 68f, 315f, 68f,
    0f, 40f, 45f, 34f, 90f, 34f, 135f, 34f, 180f, 34f, 225f, 34f, 270f, 34f, 315f, 34f,
    72f, 4f, 112f, 2f, 152f, 0f, 192f, 2f, 232f, 0f, 288f, 4f, 260f, 2f,
    88f, -26f, 130f, -30f, 165f, -32f, 200f, -32f, 235f, -30f, 272f, -26f
)

/** Hair brushed up from the forehead. */
private val QUIFF = floatArrayOf(
    -38f, 58f, 1.36f, -14f, 60f, 1.50f, 12f, 60f, 1.52f, 38f, 58f, 1.40f,
    -60f, 72f, 1.30f, 60f, 72f, 1.32f, 110f, 74f, 1.26f, 250f, 74f, 1.26f, 180f, 70f, 1.22f
)
/** Short ends at the neck and one at the crown. */
private val PIXIE_ENDS = floatArrayOf(
    150f, 66f, 1.24f, 215f, 60f, 1.24f, 116f, -24f, 1.18f, 148f, -30f, 1.20f, 180f, -30f, 1.20f, 212f, -30f, 1.20f, 244f, -24f, 1.18f
)

private const val INK = 0xFF3B2320.toInt()
private const val GOLD = 0xFFE0AE3E.toInt()
private const val SCRUNCHIE = 0xFFFF6B81.toInt()

private class HumanDrawing(private val rig: CharacterRig, private val isGirl: Boolean, private val style: AvatarStyle) {
    private val canvas = rig.canvas
    private val pose = rig.pose
    private val hair = style.hairColor
    private val outfit = style.outfitColor
    private val skin = style.skinTone
    private val shape = HAIR_SHAPES.getValue(style.hairStyle)

    private val hairInk = blend(hair.shadowHex, INK, 0.55f)
    private val outfitInk = blend(outfit.darkHex, INK, 0.50f)
    private val skinInk = blend(skin.darkHex, INK, 0.45f)

    private var b = 0f // base unit: size of the head, equal for all heights
    private var u = 0f // unit of the body, scaled by the person's height
    private var ink = 0f
    private var rx = 0f
    private var ry = 0f
    private var headCy = 0f
    private var shoulderY = 0f
    private var hipY = 0f
    private var bodyRx = 0f
    private lateinit var hairFill: Shader

    fun draw(width: Float, height: Float, transparentMode: Boolean) {
        b = min(width * 0.42f, height * 0.34f).coerceAtLeast(16f)
        u = b * style.height.heightScale
        ink = max(0.7f, b * 0.024f)
        val cx = width * 0.5f + pose.walkX.coerceIn(-1.6f, 1.6f) * max(0f, width * 0.5f - b * 1.1f)
        val groundY = height * (if (transparentMode) 0.91f else 0.89f)
        val feetY = groundY - pose.hopOffset * u * 0.40f

        val legH = u * when (style.height) { HeightType.TALL -> 0.54f; HeightType.SHORT -> 0.39f; HeightType.MEDIUM -> 0.46f }
        val bodyH = u * when (style.height) { HeightType.TALL -> 0.68f; HeightType.SHORT -> 0.58f; HeightType.MEDIUM -> 0.62f }
        rx = b * 0.59f
        ry = b * 0.54f
        bodyRx = u * 0.42f * style.height.widthScale
        val standing = -legH - abs(sin(pose.walkCycle)) * u * 0.05f
        hipY = standing + (-b * (RoomPainter.SEAT + 0.07f) - standing) * pose.sitAmount
        shoulderY = hipY - bodyH + u * 0.06f
        headCy = shoulderY - b * 0.03f - ry * 0.80f

        rig.groundShadow(cx, groundY, b * 1.5f, transparentMode)
        rig.hugRing(cx, groundY - u * 1.05f, u)

        canvas.save()
        canvas.translate(cx, feetY)
        val length = -headCy + ry
        rig.bed(length, b)
        canvas.save()
        rig.hideUnderBlanket(length, -shoulderY, b)
        rig.restingTransform(length, b)
        canvas.rotate(
            when {
                pose.angryAmount > 0.05f -> sin(pose.walkCycle * 3.5f) * 5.2f * pose.angryAmount
                pose.kissAmount > 0.05f -> 5.5f * pose.kissAmount * (if (rig.sinY >= 0f) 1f else -1f)
                pose.waveStrength > 0.05f -> -3f * pose.waveStrength
                else -> sin(pose.walkCycle) * 1.8f + sin(pose.busyPhase) * 6f * pose.danceAmount
            }
        )
        canvas.scale(pose.squashX, pose.squashY)

        hairFill = LinearGradient(
            -rx * 0.35f, headCy - ry * 1.25f, rx * 0.35f, if (shape.curtain) curtainBottom() else headCy + ry * 0.9f,
            intArrayOf(hair.highlightHex, hair.hex, hair.shadowHex), floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP
        )

        val left = rig.armDirection(false)
        val right = rig.armDirection(true)
        // Beside the body both arms are in front of it; the one that turns away goes behind.
        val leftBehind = rig.sinY + left.z * 0.4f < -0.35f
        val rightBehind = -rig.sinY + right.z * 0.4f < -0.35f
        val rightOverFace = right.raised && right.z > 0.1f && !rightBehind
        val leftOverFace = left.raised && left.z > 0.1f && !leftBehind

        if (shape.curtain) backCurtain()
        if (style.hairStyle == HairStyle.PONYTAIL && rig.cosY > 0f) ponytail()
        tiedHair(inFront = false)
        // Somebody who sits has the thighs in front of the body
        val legsInFront = pose.sitAmount > 0.4f && rig.cosY > -0.2f
        if (!legsInFront) legs()
        if (leftBehind) arm(false, left)
        if (rightBehind) arm(true, right)
        torso()
        if (legsInFront) legs()
        if (!leftBehind && !leftOverFace) arm(false, left)
        if (!rightBehind && !rightOverFace) arm(true, right)

        head()
        if (shape.curtain) frontCurtain()
        if (style.hairStyle == HairStyle.PONYTAIL && rig.cosY <= 0f) ponytail()
        tiedHair(inFront = true)
        if (leftOverFace) arm(false, left)
        if (rightOverFace) arm(true, right)
        canvas.restore()
        rig.blanket(length, -shoulderY, b, skin.midHex, skinInk)
        canvas.restore()

        val handReach = u * 0.44f
        rig.effects(
            cx = cx,
            lipX = cx + sin(rig.faceYaw) * rx * 0.9f,
            lipY = feetY + headCy + ry * 0.5f,
            knockX = cx + rig.cosY * bodyRx * 0.8f + right.x * handReach,
            knockY = feetY + shoulderY + u * 0.1f + right.y * handReach,
            headCy = feetY + headCy,
            u = b
        )
    }

    // --- body ------------------------------------------------------------------

    private fun legs() {
        val pants = if (isGirl) 0xFF45435A.toInt() else 0xFF4D5468.toInt()
        val shoe = if (isGirl) 0xFF8E4B58.toInt() else 0xFF6E5341.toInt()
        val w = u * 0.23f * style.height.widthScale
        val rightFirst = rig.sinY > 0f // the right side is then the far one
        for (pass in 0..1) {
            val isRight = (pass == 0) == rightFirst
            val side = if (isRight) 1f else -1f
            val far = pass == 0 && abs(rig.sinY) > 0.3f
            val step = -sin(pose.walkCycle) * side
            val lift = max(0f, cos(pose.walkCycle) * side) * abs(sin(pose.walkCycle)) * u * 0.10f
            val hipX = side * bodyRx * 0.46f * rig.cosY
            val sit = pose.sitAmount
            val kneeOut = (rig.sinY * u * 0.34f + side * rig.cosY * u * 0.05f) * sit
            val footX = hipX + step * rig.sinY * u * 0.22f + kneeOut
            val footY = -u * 0.07f - lift - max(0f, step * rig.cosY) * u * 0.03f
            val shade = if (far) 0.28f else 0f
            val ankle = footY - u * 0.07f
            val kneeY = (hipY + ankle) * 0.5f + (hipY + u * 0.07f - (hipY + ankle) * 0.5f) * sit
            val knee = CharacterRig.ArmJoints((footX - hipX) * (0.5f + 0.5f * sit), kneeY - hipY, footX - hipX, ankle - hipY)
            rig.bentLimb(hipX, hipY, knee, w, blend(pants, Color.BLACK, shade), INK, ink)

            val toe = rig.sinY * u * 0.055f
            val shoeRx = u * (0.135f + 0.045f * abs(rig.sinY))
            rig.oval(footX + toe, footY, shoeRx, u * 0.085f, rig.line(INK, ink * 2f))
            rig.oval(footX + toe, footY, shoeRx, u * 0.085f, rig.fill(blend(shoe, Color.BLACK, shade)))
            canvas.drawLine(footX + toe - shoeRx * 0.72f, footY + u * 0.052f, footX + toe + shoeRx * 0.72f, footY + u * 0.052f, rig.line(blend(0xFFF5ECE1.toInt(), Color.BLACK, shade), u * 0.036f))
        }
    }

    private fun torso() {
        val r = bodyRx * (0.88f + 0.12f * abs(rig.cosY))
        val top = shoulderY
        val h = hipY - top
        val bottom = hipY + h * 0.10f
        val p = rig.path
        p.reset()
        p.moveTo(-r * 0.55f, top)
        p.quadTo(0f, top - h * 0.10f, r * 0.55f, top)
        p.cubicTo(r * 1.02f, top + h * 0.10f, r * 1.10f, bottom - h * 0.30f, r * 1.0f, bottom - h * 0.06f)
        p.quadTo(r * 0.96f, bottom + h * 0.03f, r * 0.80f, bottom + h * 0.03f)
        p.quadTo(0f, bottom + h * 0.09f, -r * 0.80f, bottom + h * 0.03f)
        p.quadTo(-r * 0.96f, bottom + h * 0.03f, -r * 1.0f, bottom - h * 0.06f)
        p.cubicTo(-r * 1.10f, bottom - h * 0.30f, -r * 1.02f, top + h * 0.10f, -r * 0.55f, top)
        p.close()
        canvas.drawPath(p, rig.line(outfitInk, ink * 2f))
        canvas.drawPath(p, rig.fill(LinearGradient(-r, top, r, bottom, intArrayOf(outfit.lightHex, outfit.hex, outfit.darkHex), floatArrayOf(0f, 0.50f, 1f), Shader.TileMode.CLAMP)))

        // Everything on the cloth ends where the cloth ends
        canvas.save()
        canvas.clipPath(p)
        // Hem
        p.reset()
        p.moveTo(-r * 0.98f, bottom - h * 0.09f)
        p.quadTo(0f, bottom - h * 0.01f, r * 0.98f, bottom - h * 0.09f)
        canvas.drawPath(p, rig.line(withAlpha(outfitInk, 110), ink))

        // What is on the chest turns away with it.
        val z = rig.cosY
        if (z > 0.05f) {
            val alpha = smooth((z - 0.05f) / 0.25f)
            val x = rig.sinY * r * 0.92f
            if (isGirl) necklace(x, r * 0.46f * z, top, h, alpha) else shirtPrint(x, r * 0.30f * z, top, h, alpha)
        }
        canvas.restore()
    }

    private fun necklace(x: Float, w: Float, top: Float, h: Float, alpha: Float) {
        val a = (alpha * 255).toInt()
        // V-neck with skin in it
        val p = rig.path
        p.reset()
        p.moveTo(x - w * 1.25f, top - h * 0.04f)
        p.lineTo(x, top + h * 0.56f)
        p.lineTo(x + w * 1.25f, top - h * 0.04f)
        canvas.drawPath(p, rig.line(withAlpha(outfit.darkHex, a), u * 0.075f))
        canvas.drawPath(p, rig.line(withAlpha(outfit.lightHex, a), u * 0.050f))
        canvas.drawPath(p, rig.fill(withAlpha(skin.midHex, a)))
        canvas.drawPath(p, rig.line(withAlpha(outfitInk, (alpha * 150).toInt()), ink * 0.9f))
        p.reset()
        p.moveTo(x - w * 0.85f, top + h * 0.04f)
        p.quadTo(x, top + h * 0.54f, x + w * 0.85f, top + h * 0.04f)
        canvas.drawPath(p, rig.line(withAlpha(GOLD, a), u * 0.024f))
        canvas.drawCircle(x, top + h * 0.32f, u * 0.028f, rig.fill(withAlpha(GOLD, a)))
    }

    private fun shirtPrint(x: Float, w: Float, top: Float, h: Float, alpha: Float) {
        val a = (alpha * 255).toInt()
        val y = top + h * 0.42f
        canvas.drawRect(x - w, y, x + w, y + h * 0.36f, rig.fill(withAlpha(0xFF6DB7B4.toInt(), a)))
        canvas.drawRect(x - w, y, x + w, y + h * 0.36f, rig.line(withAlpha(0xFF2F5F85.toInt(), a), u * 0.022f))
        rig.oval(x - w * 0.25f, y + h * 0.13f, w * 0.34f, h * 0.075f, rig.fill(withAlpha(0xFFD8323C.toInt(), a)))
    }

    /** Bare arms: the girl's top has no sleeves, the boy's T-shirt has short ones. */
    private fun arm(isRight: Boolean, dir: CharacterRig.ArmDirection) {
        val side = if (isRight) 1f else -1f
        val far = -side * rig.sinY < -0.35f
        val x0 = side * rig.cosY * bodyRx * 0.80f
        val y0 = shoulderY + u * 0.13f
        val joints = rig.armJoints(isRight, dir, u * 0.40f)
        val hx = x0 + joints.handX
        val hy = y0 + joints.handY
        val tone = blend(skin.midHex, skin.darkHex, if (far) 0.5f else 0.08f)
        canvas.drawCircle(hx, hy, u * 0.088f, rig.line(skinInk, ink * 2f))
        rig.bentLimb(x0, y0, joints, u * (if (isGirl) 0.135f else 0.150f), tone, skinInk, ink)
        canvas.drawCircle(hx, hy, u * 0.088f, rig.fill(tone))
        if (!isGirl) {
            val cloth = blend(outfit.hex, outfit.darkHex, if (far) 0.6f else 0.12f)
            rig.limb(x0, y0, x0 + joints.elbowX * 0.65f, y0 + joints.elbowY * 0.65f, u * 0.215f, cloth, outfitInk, ink)
        }
        if (rig.holds(isRight)) rig.heldProp(pose.prop, hx, hy, u * 0.92f)
        if (isRight && pose.wipeAmount > 0.3f) rig.cloth(hx, hy, u)
    }

    // --- head ------------------------------------------------------------------

    private fun head() {
        // Neck
        canvas.drawLine(0f, headCy + ry * 0.8f, 0f, shoulderY + u * 0.02f, rig.line(skin.darkHex, b * 0.24f))

        val earZ = rig.sinY // depth of the left ear
        if (shape.ears) {
            if (earZ < 0f) ear(-1f)
            if (earZ > 0f) ear(1f)
        }

        // Skull in skin color: what shows below the hairline at the back
        val skinFill = RadialGradient(-rx * 0.25f, headCy - ry * 0.22f, rx * 1.55f, intArrayOf(skin.lightHex, skin.midHex, skin.darkHex), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
        // Nose: only its tip beyond the cheek is ever seen, so it grows out of the profile smoothly
        nose(rig.line(skinInk, ink * 2f))
        nose(rig.fill(skinFill))
        val p = headPath()
        canvas.drawPath(p, rig.line(skinInk, ink * 2f))
        canvas.drawPath(p, rig.fill(skinFill))

        hairBall()
        skinWindow(skinFill)
        if (cos(rig.faceYaw) > 0f) nose(rig.fill(skinFill))
        if (shape.ears) {
            if (earZ >= 0f) ear(-1f)
            if (earZ <= 0f) ear(1f)
        }
        face()
    }

    private fun nose(p: Paint) = rig.oval(sin(rig.faceYaw) * rx * 0.975f, headCy + ry * 0.33f, b * 0.052f, b * 0.040f, p)

    private fun headPath(): Path {
        val p = rig.path
        p.reset()
        for (i in 0..STEPS) headPoint(p, i, 1f)
        for (i in STEPS downTo 0) headPoint(p, i, -1f)
        p.close()
        return p
    }

    private fun headPoint(p: Path, i: Int, side: Float) {
        val t = -cos(i / STEPS.toFloat() * PI.toFloat())
        val x = side * rx * headWidth(t)
        if (p.isEmpty) p.moveTo(x, headCy + t * ry) else p.lineTo(x, headCy + t * ry)
    }

    private fun ear(side: Float) {
        val angle = rig.faceYaw + side * 94f * RAD
        val z = cos(angle)
        val x = sin(angle) * rx * 1.02f
        val w = b * (0.082f + 0.020f * z)
        val y = headCy + ry * 0.20f
        if (z < -0.75f) return
        rig.oval(x, y, w, b * 0.115f, rig.line(skinInk, ink * 2f))
        rig.oval(x, y, w, b * 0.115f, rig.fill(skin.midHex))
        rig.oval(x, y + b * 0.01f, w * 0.52f, b * 0.062f, rig.fill(withAlpha(skin.darkHex, 220)))
        if (isGirl) canvas.drawCircle(x, y + b * 0.135f, b * 0.026f, rig.fill(GOLD))
    }

    /** How far the hair stands off the head at height [t] on one side of the screen. */
    private fun hairRadius(side: Float, t: Float): Float {
        val turn = side * rig.faceYaw
        // Where the face reaches the outline there is no hair in front of the cheek.
        val faceAtEdge = smooth((turn + shape.side - 72f * RAD) / (18f * RAD)) * smooth((HALF_PI + shape.side - turn) / (18f * RAD))
        return shape.volume + 0.05f * max(0f, -turn / HALF_PI).coerceAtMost(1f) * rig.cosY.coerceAtLeast(0f).let { 1f - it } -
            0.15f * faceAtEdge * smooth((t + 0.62f) / 0.34f)
    }

    private fun hairBall() {
        val p = rig.path
        p.reset()
        val nape = shape.nape
        for (side in intArrayOf(1, -1)) {
            for (k in 0..STEPS) {
                val i = if (side == 1) k else STEPS - k
                val t = -1f + (nape + 1f) * (1f - cos(i / STEPS.toFloat() * HALF_PI))
                val x = side * rx * headWidth(t) * hairRadius(side.toFloat(), t)
                val y = headCy + ry * (if (t < 0f) t * (shape.volume + 0.04f) else t)
                if (p.isEmpty) p.moveTo(x, y) else p.lineTo(x, y)
            }
            if (side == 1) {
                val w = rx * headWidth(nape)
                p.quadTo(0f, headCy + ry * (nape + 0.34f), -w * hairRadius(-1f, nape), headCy + ry * nape)
            }
        }
        p.close()

        val outline = rig.line(hairInk, ink * 2f)
        canvas.drawPath(p, outline)
        val extras = rig.edge
        extras.reset()
        when (style.hairStyle) {
            HairStyle.SPIKY -> tufts(extras, SPIKES, 0.30f, 0f)
            HairStyle.MESSY -> tufts(extras, TUFTS, 0.42f, 0.16f)
            HairStyle.SWEPT -> tufts(extras, WAVES, 0.46f, 0.06f)
            HairStyle.QUIFF -> tufts(extras, QUIFF, 0.34f, 0.02f)
            HairStyle.PIXIE -> tufts(extras, PIXIE_ENDS, 0.36f, 0.10f)
            HairStyle.CURLY -> curls(extras, 1f)
            HairStyle.AFRO -> curls(extras, 1.13f)
            else -> Unit
        }
        // Outline everything first, then fill everything: the pieces melt into one silhouette.
        if (!extras.isEmpty) canvas.drawPath(extras, outline)
        val fill = rig.fill(hairFill)
        canvas.drawPath(p, fill)
        if (!extras.isEmpty) canvas.drawPath(extras, fill)

        when (style.hairStyle) {
            HairStyle.CURLY -> curlLines(1f)
            HairStyle.AFRO -> curlLines(1.13f)
            HairStyle.BUZZ -> Unit
            else -> strands()
        }
        if (style.hairStyle != HairStyle.BUZZ) shine()
    }

    private fun tufts(p: Path, spots: FloatArray, halfBase: Float, droop: Float) {
        for (i in spots.indices step 3) {
            val az = spots[i] * RAD + rig.faceYaw
            val el = spots[i + 1] * RAD
            val dx = cos(el) * sin(az)
            val dy = -sin(el)
            val len = sqrt(dx * dx + dy * dy)
            // Straight at the viewer (hidden in the ball) or on the forehead: nothing to see
            if (len < 0.5f) continue
            val nx = -dy / len * halfBase
            val ny = dx / len * halfBase
            val tip = spots[i + 2]
            val tipX = dx * tip * rx
            val tipY = headCy + (dy * tip + droop) * ry
            p.moveTo((dx * 0.8f + nx) * rx, headCy + (dy * 0.8f + ny) * ry)
            p.quadTo((dx * 1.08f + nx * 0.6f) * rx, headCy + (dy * 1.08f + ny * 0.6f) * ry, tipX, tipY)
            p.quadTo((dx * 1.08f - nx * 0.6f) * rx, headCy + (dy * 1.08f - ny * 0.6f) * ry, (dx * 0.8f - nx) * rx, headCy + (dy * 0.8f - ny) * ry)
            p.close()
        }
    }

    private fun curls(p: Path, size: Float) {
        for (i in CURLS.indices step 2) {
            val az = CURLS[i] * RAD + rig.faceYaw
            val el = CURLS[i + 1] * RAD
            p.addCircle(cos(el) * sin(az) * rx * 0.98f * size, headCy - sin(el) * ry * 1.02f * size, rx * 0.33f * size, Path.Direction.CW)
        }
    }

    private fun curlLines(size: Float) {
        val brush = rig.line(withAlpha(hair.shadowHex, 170), ink * 1.4f)
        for (i in CURLS.indices step 2) {
            val az = CURLS[i] * RAD + rig.faceYaw
            val el = CURLS[i + 1] * RAD
            if (cos(el) * cos(az) < 0.25f) continue
            val x = cos(el) * sin(az) * rx * 0.98f * size
            val y = headCy - sin(el) * ry * 1.02f * size
            val r = rx * 0.15f
            canvas.drawArc(x - r, y - r, x + r, y + r, 20f + i * 37f, 230f, false, brush)
        }
    }

    /** Fine lines from the crown down; fixed to the head, so they show that it turns. */
    private fun strands() {
        val p = rig.edge
        p.reset()
        for (k in 0 until 12) {
            val az = (k * 30f + 15f) * RAD
            val angle = rig.faceYaw + az
            if (cos(angle) < 0.12f) continue
            val across = (if (az > PI) az - TURN else az) / shape.side
            val end = if (abs(across) < 1f) fringeAt(across) - 0.06f else shape.nape - 0.04f
            for (j in 0..5) {
                val t = -0.86f + (end + 0.86f) * j / 5f
                val x = rx * (shape.volume - 0.05f) * headWidth(t) * sin(angle)
                val y = headCy + ry * t * (if (t < 0f) shape.volume + 0.01f else 1f)
                if (j == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
        }
        canvas.drawPath(p, rig.line(withAlpha(hair.shadowHex, 105), ink * 0.9f))
    }

    private fun shine() {
        val p = rig.edge
        p.reset()
        p.addArc(-rx * 0.78f, headCy - ry * 0.92f, rx * 0.78f, headCy + ry * 0.30f, 218f, 40f)
        p.addArc(-rx * 0.78f, headCy - ry * 0.92f, rx * 0.78f, headCy + ry * 0.30f, 268f, 14f)
        canvas.drawPath(p, rig.line(withAlpha(blend(hair.highlightHex, Color.WHITE, 0.35f), 120), b * 0.045f))
    }

    private fun fringeAt(across: Float): Float {
        val f = shape.fringe
        for (i in 0 until f.size - 2 step 2) {
            if (across <= f[i + 2]) {
                val k = ((across - f[i]) / (f[i + 2] - f[i])).coerceIn(0f, 1f)
                return f[i + 1] + (f[i + 3] - f[i + 1]) * (if (shape.softFringe) smooth(k) else k)
            }
        }
        return f[f.size - 1]
    }

    /** How far around the head the skin of the face reaches at height [t]. */
    private fun sideAt(t: Float) = shape.side + (SIDE_BOTTOM - shape.side) * smooth((t - 0.05f) / 0.45f)

    /** The visible part of the face, cut out of the hair ball. */
    private fun skinWindow(skinFill: Shader) {
        val yaw = rig.faceYaw
        if (abs(yaw) >= FACE_GONE) return // only a hair-thin edge of the cheek would be left
        val p = rig.path
        val hairEdge = rig.edge
        p.reset()
        hairEdge.reset()
        var lastX = 0f
        var lastY = 0f
        var lastClamped = true

        fun point(az: Float, t: Float, drawEdge: Boolean) {
            val raw = yaw + az
            val clamped = abs(raw) >= HALF_PI
            val x = rx * headWidth(t) * sin(raw.coerceIn(-HALF_PI, HALF_PI))
            val y = headCy + ry * t
            if (p.isEmpty) p.moveTo(x, y) else {
                p.lineTo(x, y)
                if (drawEdge && !(clamped && lastClamped)) {
                    hairEdge.moveTo(lastX, lastY)
                    hairEdge.lineTo(x, y)
                }
            }
            lastX = x
            lastY = y
            lastClamped = clamped
        }

        val f = shape.fringe
        for (i in 0 until f.size - 2 step 2) {
            for (k in 0 until 6) {
                val across = f[i] + (f[i + 2] - f[i]) * k / 6f
                point(across * shape.side, fringeAt(across), true)
            }
        }
        val start = f[f.size - 1]
        for (k in 0..SIDE_STEPS) {
            val t = start + (1f - start) * k / SIDE_STEPS
            point(sideAt(t), t, t < shape.nape)
        }
        for (k in SIDE_STEPS downTo 0) {
            val t = start + (1f - start) * k / SIDE_STEPS
            point(-sideAt(t), t, t < shape.nape)
        }
        p.close()
        canvas.drawPath(p, rig.fill(skinFill))

        // Soft shadow of the fringe, then its crisp edge
        canvas.save()
        canvas.translate(0f, b * 0.030f)
        canvas.drawPath(hairEdge, rig.line(withAlpha(skin.darkHex, 120), b * 0.055f))
        canvas.restore()
        canvas.drawPath(hairEdge, rig.line(hairInk, ink * 1.5f))

        // Restore the outline of the cheek and chin where the skin meets the background.
        val outline = rig.edge
        outline.reset()
        for (side in intArrayOf(-1, 1)) {
            val reach = side * yaw
            val faceAtEdge = reach + shape.side >= HALF_PI && reach - shape.side < HALF_PI
            if (!faceAtEdge) continue
            val from = fringeAt(((HALF_PI - reach) / shape.side * side).coerceIn(-1f, 1f))
            for (k in 0..SIDE_STEPS) {
                val t = from + (1f - from) * sin(k / SIDE_STEPS.toFloat() * HALF_PI)
                val x = side * rx * headWidth(t)
                if (k == 0) outline.moveTo(x, headCy + ry * t) else outline.lineTo(x, headCy + ry * t)
            }
        }
        canvas.drawPath(outline, rig.line(withAlpha(skinInk, (smooth((FACE_GONE - abs(yaw)) / (24f * RAD)) * 255).toInt()), ink * 1.6f))
    }

    private fun face() {
        val faceY = headCy + ry * 0.16f + pose.lookY * b * 0.04f
        val blush = if (pose.angryAmount > 0.3f) 0xFFFF5252.toInt() else 0xFFFF8DA1.toInt()
        val size = if (style.eyeShape == EyeShape.BIG) 1.20f else 1f
        val look = CharacterRig.EyeLook(
            color = 0xFF2A1816.toInt(), iris = style.eyeColor.hex, rx = 0.098f * size, ry = (if (isGirl) 0.130f else 0.116f) * size,
            lashes = isGirl, brow = blend(hair.shadowHex, INK, 0.35f), browWidth = if (isGirl) 0.044f else 0.058f, shape = style.eyeShape
        )
        if (!isGirl) beard(faceY)
        for (side in intArrayOf(-1, 1)) {
            rig.onFace(side * 0.60f, faceY + b * 0.155f, rx * 0.95f) { rig.cheek(b, blush, it) }
            rig.onFace(side * EYE_AZIMUTH, faceY, rx * 0.97f) { rig.eye(b, side < 0, look, it) }
        }
        rig.onFace(0f, faceY + b * 0.095f, rx * 0.98f) {
            rig.oval(0f, 0f, b * 0.022f, b * 0.016f, rig.fill(withAlpha(skinInk, (it * 150).toInt())))
        }
        // Nobody sleeps with glasses on
        if (style.glasses != Glasses.NONE && pose.lieAmount < 0.5f) {
            rig.glasses(style.glasses, style.frameColor.hex, b, rx * 0.97f, faceY, if (shape.ears) 88f * RAD else shape.side, headCy + ry * 0.12f)
        }
        rig.onFace(0f, faceY + b * 0.185f, rx * 0.93f) { rig.mouth(b, 0xFF542B27.toInt(), it, catMouth = false) }
    }

    private fun beard(faceY: Float) {
        val tone = blend(hair.hex, hair.shadowHex, 0.45f)
        when (style.beard) {
            Beard.NONE -> Unit
            Beard.STUBBLE -> {
                canvas.save()
                canvas.clipPath(headPath())
                rig.onFace(0f, headCy + ry * 0.80f, rx * 0.80f) { stubble(it) }
                canvas.restore()
            }
            Beard.MUSTACHE -> mustache(faceY, tone)
            Beard.GOATEE -> {
                // Only around the tip of the chin
                beardPatch(tone, 0.46f) { across -> 0.74f + 0.235f * smooth((abs(across) - 0.10f) / 0.36f) }
                mustache(faceY, tone)
            }
            Beard.FULL -> {
                // From ear to ear: low at the mouth, high at the ears
                beardPatch(tone, 1f) { across -> 0.66f - 0.56f * smooth((abs(across) - 0.30f) / 0.70f) }
                mustache(faceY, tone)
            }
        }
    }

    private fun mustache(faceY: Float, tone: Int) = rig.onFace(0f, faceY + b * 0.140f, rx * 0.97f) {
        val p = rig.path
        p.reset()
        for (side in intArrayOf(1, -1)) {
            p.moveTo(0f, -b * 0.028f)
            p.quadTo(side * b * 0.080f, -b * 0.050f, side * b * 0.160f, -b * 0.014f)
            p.quadTo(side * b * 0.085f, b * 0.044f, 0f, b * 0.014f)
            p.close()
        }
        canvas.drawPath(p, rig.fill(withAlpha(tone, (it * 255).toInt())))
    }

    /** Hair on the chin up to [reach] across the face (1 = the ears); [edge] is how high it grows there. */
    private inline fun beardPatch(tone: Int, reach: Float, edge: (across: Float) -> Float) {
        val yaw = rig.faceYaw
        if (abs(yaw) >= FACE_GONE) return
        val p = rig.path
        p.reset()
        // Along the upper edge, then down one side to the tip of the chin and up the other one
        for (k in 0..24) edge(reach * (k / 12f - 1f)).let { beardPoint(p, reach * (k / 12f - 1f), it) }
        val end = edge(reach)
        for (k in 0..SIDE_STEPS) beardPoint(p, reach, end + (1f - end) * k / SIDE_STEPS)
        for (k in SIDE_STEPS downTo 0) beardPoint(p, -reach, end + (1f - end) * k / SIDE_STEPS)
        p.close()
        canvas.drawPath(p, rig.fill(withAlpha(tone, (smooth((FACE_GONE - abs(yaw)) / (24f * RAD)) * 255).toInt())))
    }

    private fun beardPoint(p: Path, across: Float, t: Float) {
        val x = rx * headWidth(t) * sin((rig.faceYaw + across * sideAt(t)).coerceIn(-HALF_PI, HALF_PI))
        val y = headCy + ry * t
        if (p.isEmpty) p.moveTo(x, y) else p.lineTo(x, y)
    }

    private fun stubble(alpha: Float) {
        val r = rx * 0.46f
        canvas.save()
        canvas.scale(1f, ry * 0.21f / r)
        val tone = hair.shadowHex
        canvas.drawCircle(0f, 0f, r, rig.fill(RadialGradient(0f, 0f, r, intArrayOf(withAlpha(tone, (alpha * 52).toInt()), withAlpha(tone, (alpha * 40).toInt()), withAlpha(tone, 0)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)))
        canvas.restore()
    }

    // --- long hair ---------------------------------------------------------------

    private fun curtainBottom() = when (style.hairStyle) {
        HairStyle.LONG, HairStyle.BANGS -> shoulderY + (hipY - shoulderY) * 0.78f
        HairStyle.WAVY -> shoulderY + (hipY - shoulderY) * 0.50f
        else -> headCy + ry * 1.10f
    }

    /** Distance of the hair from the axis of the head; k = 0 at the temples, 1 at the tips. */
    private fun curtainRadius(k: Float) = rx * when (style.hairStyle) {
        HairStyle.WAVY -> 1.09f + 0.10f * k + 0.045f * sin(k * 9f)
        HairStyle.LONG, HairStyle.BANGS -> 1.07f + 0.05f * sin(k * 7f) - 0.05f * k
        else -> 1.09f + 0.12f * sin(k * 2.6f) - 0.05f * k
    }

    private fun backCurtain() {
        var lo = 2f
        var hi = -2f
        for (i in 0..36) {
            val angle = rig.faceYaw + shape.curtainFrom + (TURN - 2f * shape.curtainFrom) * i / 36f
            if (cos(angle) <= 0.02f) {
                lo = min(lo, sin(angle))
                hi = max(hi, sin(angle))
            }
        }
        if (hi - lo < 0.05f) return
        curtainStrip(lo, hi, shade = true)
    }

    private fun frontCurtain() {
        val from = rig.faceYaw - shape.curtainFrom
        val to = rig.faceYaw + shape.curtainFrom
        if (from > -HALF_PI) curtainStrip(-1f, sin(min(from, HALF_PI)), shade = false)
        if (to < HALF_PI) curtainStrip(sin(max(to, -HALF_PI)), 1f, shade = false)
    }

    /** A sheet of hair between two positions across the head (-1..1). */
    private fun curtainStrip(lo: Float, hi: Float, shade: Boolean) {
        val top = headCy - ry * 0.05f
        val bottom = curtainBottom()
        val p = rig.path
        p.reset()
        for (i in 0..10) {
            val k = i / 10f
            val x = lo * curtainRadius(k)
            if (i == 0) p.moveTo(x, top) else p.lineTo(x, top + (bottom - top) * k)
        }
        val waves = max(1, ((hi - lo) * 2.6f).toInt())
        val r = curtainRadius(1f)
        for (i in 0 until waves) {
            val a = lo + (hi - lo) * i / waves
            val c = lo + (hi - lo) * (i + 1) / waves
            val dip = ry * (if (style.hairStyle == HairStyle.LONG || style.hairStyle == HairStyle.BANGS) 0.15f else 0.16f)
            p.quadTo((a + c) * 0.5f * r, bottom + dip * 1.6f, c * r, bottom + (if (i == waves - 1) 0f else dip * 0.2f))
        }
        for (i in 10 downTo 0) {
            val k = i / 10f
            p.lineTo(hi * curtainRadius(k), top + (bottom - top) * k)
        }
        // Not closed: the upper end melts into the hair ball without a line across it.
        canvas.drawPath(p, rig.line(hairInk, ink * 2f))
        canvas.drawPath(p, rig.fill(hairFill))
        if (shade) {
            canvas.drawPath(p, rig.fill(withAlpha(hair.shadowHex, 150)))
            return
        }
        val lines = rig.edge
        lines.reset()
        for (n in 0 until 12) {
            val angle = rig.faceYaw + (n * 30f + 15f) * RAD
            val s = sin(angle)
            if (cos(angle) < 0.1f || s < lo + 0.06f || s > hi - 0.06f) continue
            for (i in 0..8) {
                val k = i / 8f * 0.94f
                val x = s * curtainRadius(k)
                if (i == 0) lines.moveTo(x, top) else lines.lineTo(x, top + (bottom - top) * k)
            }
        }
        canvas.drawPath(lines, rig.line(withAlpha(hair.shadowHex, 120), ink))
    }

    /** High ponytail, tied at the back of the crown. */
    private fun ponytail() {
        val back = -rig.sinY
        val tieX = back * rx * 0.74f
        val tieY = headCy - ry * 0.86f
        val sway = sin(pose.tailWag) * rx * 0.05f + sin(pose.walkCycle) * rx * 0.06f
        val endX = back * rx * 1.42f + sway
        val endY = headCy + ry * 0.95f
        val w = rx * 0.40f
        val p = rig.path
        p.reset()
        p.moveTo(tieX - w * 0.35f, tieY)
        p.cubicTo(tieX - w * 0.9f + back * rx * 0.30f, tieY - ry * 0.62f, endX - w * 1.35f, headCy - ry * 0.30f, endX - w * 0.15f, endY)
        p.cubicTo(endX + w * 1.35f, headCy + ry * 0.30f, tieX + w * 1.5f + back * rx * 0.62f, tieY - ry * 0.75f, tieX + w * 0.35f, tieY)
        p.close()
        canvas.drawPath(p, rig.line(hairInk, ink * 2f))
        canvas.drawPath(p, rig.fill(hairFill))
        val s = rig.edge
        s.reset()
        s.moveTo(tieX + back * rx * 0.1f, tieY - ry * 0.10f)
        s.quadTo(endX + w * 0.35f, headCy - ry * 0.35f, endX + w * 0.05f, endY - ry * 0.25f)
        canvas.drawPath(s, rig.line(withAlpha(hair.shadowHex, 140), ink))
        rig.oval(tieX, tieY, rx * 0.19f, ry * 0.13f, rig.line(INK, ink * 2f))
        rig.oval(tieX, tieY, rx * 0.19f, ry * 0.13f, rig.fill(SCRUNCHIE))
    }

    /** Buns and braids: those on the far side of the head go behind it. */
    private fun tiedHair(inFront: Boolean) {
        when (style.hairStyle) {
            HairStyle.BUN -> bun(180f, 56f, 0.37f, inFront)
            HairStyle.BUNS -> for (side in intArrayOf(-1, 1)) bun(side * 78f, 48f, 0.36f, inFront)
            HairStyle.BRAIDS -> for (side in intArrayOf(-1, 1)) braid(side, inFront)
            else -> Unit
        }
    }

    private fun bun(azimuth: Float, elevation: Float, size: Float, inFront: Boolean) {
        val az = azimuth * RAD + rig.faceYaw
        if (cos(az) > 0f != inFront) return
        val el = elevation * RAD
        val r = rx * size
        val x = cos(el) * sin(az) * rx * 1.26f
        val y = headCy - sin(el) * ry * 1.30f
        canvas.drawCircle(x, y, r, rig.line(hairInk, ink * 2f))
        canvas.drawCircle(x, y, r, rig.fill(RadialGradient(x - r * 0.3f, y - r * 0.4f, r * 1.6f, intArrayOf(hair.highlightHex, hair.hex, hair.shadowHex), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)))
        val swirl = rig.line(withAlpha(hair.shadowHex, 150), ink * 1.1f)
        canvas.drawArc(x - r * 0.62f, y - r * 0.62f, x + r * 0.62f, y + r * 0.62f, 200f, 220f, false, swirl)
        canvas.drawArc(x - r * 0.28f, y - r * 0.28f, x + r * 0.28f, y + r * 0.28f, 20f, 230f, false, swirl)
    }

    private fun braid(side: Int, inFront: Boolean) {
        val angle = rig.faceYaw + side * 82f * RAD
        if (cos(angle) > 0f != inFront) return
        val x = sin(angle) * rx * 1.02f
        val top = headCy + ry * 0.42f
        val bottom = shoulderY + (hipY - shoulderY) * 0.62f
        val step = (bottom - top) / BRAID_KNOTS
        val sway = sin(pose.walkCycle) * rx * 0.05f
        val end = x + sway
        // The loose end below the band
        val p = rig.path
        p.reset()
        p.moveTo(end - b * 0.055f, bottom)
        p.quadTo(end - b * 0.115f, bottom + b * 0.12f, end, bottom + b * 0.19f)
        p.quadTo(end + b * 0.115f, bottom + b * 0.12f, end + b * 0.055f, bottom)
        p.close()
        canvas.drawPath(p, rig.line(hairInk, ink * 2f))
        canvas.drawPath(p, rig.fill(hair.shadowHex))
        for (k in BRAID_KNOTS - 1 downTo 0) {
            val cx = x + sway * k / BRAID_KNOTS + (if (k % 2 == 0) 1f else -1f) * b * 0.012f
            val cy = top + step * (k + 0.5f)
            val w = b * (0.125f - 0.010f * k)
            val h = step * 0.72f
            rig.oval(cx, cy, w, h, rig.line(hairInk, ink * 2f))
            rig.oval(cx, cy, w, h, rig.fill(blend(hair.hex, hair.shadowHex, 0.12f * k)))
            canvas.drawLine(cx - w * 0.45f, cy - h * 0.2f, cx + w * 0.30f, cy + h * 0.45f, rig.line(withAlpha(hair.shadowHex, 150), ink))
        }
        canvas.drawLine(end - b * 0.05f, bottom, end + b * 0.05f, bottom, rig.line(SCRUNCHIE, b * 0.055f))
    }

    private companion object {
        const val BRAID_KNOTS = 4
        const val STEPS = 18
        const val SIDE_STEPS = 10
        const val SIDE_BOTTOM = 86f * RAD
        const val FACE_GONE = 138f * RAD
    }
}
