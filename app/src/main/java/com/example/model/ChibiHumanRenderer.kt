package com.example.model

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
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
    ) = HumanDrawing(CharacterRig(canvas, pose, isPerson = true, carried = style.carried), species == PetSpecies.GIRL, style).draw(width, height, transparentMode)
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
        HairStyle.SIDEBOB -> HairShape(floatArrayOf(-1f, 0.06f, -0.88f, -0.24f, -0.66f, -0.52f, -0.34f, -0.74f, 0.06f, -0.70f, 0.40f, -0.50f, 0.70f, -0.22f, 0.90f, 0.06f, 1f, 0.24f), true, 0.72f, curtain = true, curtainFrom = 54f * RAD, ears = false)
        HairStyle.MIDWAVE -> HairShape(floatArrayOf(-1f, 0.12f, -0.84f, -0.20f, -0.56f, -0.52f, -0.16f, -0.70f, 0f, -0.86f, 0.16f, -0.70f, 0.56f, -0.52f, 0.84f, -0.20f, 1f, 0.12f), true, 0.72f, curtain = true, curtainFrom = 54f * RAD, ears = false)
        HairStyle.BOB -> HairShape(floatArrayOf(-1f, -0.10f, -0.5f, -0.25f, 0f, -0.29f, 0.5f, -0.25f, 1f, -0.10f), true, 0.72f, curtain = true, ears = false)
        HairStyle.PONYTAIL -> HairShape(floatArrayOf(-1f, -0.05f, -0.62f, -0.22f, -0.38f, -0.30f, 0.12f, -0.66f, 0.6f, -0.48f, 1f, -0.05f), true, 0.62f)
        HairStyle.MESSY -> HairShape(floatArrayOf(-1f, 0.02f, -0.80f, -0.26f, -0.52f, -0.14f, -0.26f, -0.46f, 0.04f, -0.12f, 0.30f, -0.46f, 0.56f, -0.14f, 0.80f, -0.28f, 1f, 0.02f), false, 0.66f)
        HairStyle.SHORT -> HairShape(floatArrayOf(-1f, -0.02f, -0.74f, -0.30f, -0.28f, -0.54f, 0.3f, -0.42f, 0.76f, -0.28f, 1f, -0.02f), true, 0.52f)
        HairStyle.TOUSLED -> HairShape(floatArrayOf(-1f, 0.16f, -0.92f, 0.04f, -0.80f, -0.30f, -0.62f, -0.12f, -0.46f, -0.34f, -0.28f, -0.16f, -0.12f, -0.38f, 0.04f, -0.20f, 0.24f, -0.52f, 0.44f, -0.22f, 0.62f, -0.36f, 0.78f, -0.14f, 0.92f, 0.04f, 1f, 0.16f), false, 0.60f)
        HairStyle.COMBED -> HairShape(floatArrayOf(-1f, 0.04f, -0.90f, -0.18f, -0.84f, -0.46f, -0.56f, -0.60f, -0.10f, -0.54f, 0.30f, -0.66f, 0.62f, -0.58f, 0.84f, -0.44f, 0.90f, -0.18f, 1f, 0.04f), true, 0.52f, volume = 1.07f)
        HairStyle.FLOW -> HairShape(floatArrayOf(-1f, 0.16f, -0.90f, -0.10f, -0.66f, -0.24f, -0.34f, -0.40f, 0.02f, -0.58f, 0.24f, -0.70f, 0.44f, -0.52f, 0.70f, -0.28f, 0.90f, -0.08f, 1f, 0.16f), true, 0.74f)
        HairStyle.CURLY -> HairShape(floatArrayOf(-1f, 0.02f, -0.78f, -0.34f, -0.54f, -0.22f, -0.28f, -0.38f, 0f, -0.24f, 0.28f, -0.38f, 0.54f, -0.22f, 0.78f, -0.34f, 1f, 0.02f), true, 0.62f, ears = false)
        HairStyle.SPIKY -> HairShape(floatArrayOf(-1f, -0.02f, -0.74f, -0.40f, -0.44f, -0.12f, -0.18f, -0.50f, 0.10f, -0.10f, 0.36f, -0.50f, 0.62f, -0.16f, 0.80f, -0.40f, 1f, -0.02f), false, 0.56f)
        HairStyle.SWEPT -> HairShape(floatArrayOf(-1f, 0.02f, -0.84f, -0.32f, -0.60f, -0.58f, -0.22f, -0.66f, 0.10f, -0.72f, 0.58f, -0.60f, 0.84f, -0.34f, 1f, 0.02f), true, 0.74f)
        HairStyle.BUN, HairStyle.BUNS -> HairShape(floatArrayOf(-1f, 0.02f, -0.86f, -0.26f, -0.58f, -0.52f, -0.10f, -0.70f, 0.40f, -0.60f, 0.82f, -0.30f, 1f, 0.02f), true, 0.52f, volume = 1.06f)
        HairStyle.SPACEBUN, HairStyle.HALFWAVE -> HairShape(floatArrayOf(-1f, 0.06f, -0.90f, -0.12f, -0.66f, -0.22f, -0.42f, -0.35f, -0.27f, -0.48f, -0.24f, -0.38f, -0.14f, -0.26f, -0.03f, -0.44f, 0.10f, -0.60f, 0.24f, -0.74f, 0.38f, -0.54f, 0.58f, -0.36f, 0.78f, -0.22f, 0.92f, -0.12f, 1f, 0.06f), false, 0.72f, curtain = true, curtainFrom = 98f * RAD, volume = 1.07f)
        HairStyle.BRAIDS -> HairShape(floatArrayOf(-1f, -0.02f, -0.80f, -0.24f, -0.42f, -0.46f, 0f, -0.78f, 0.42f, -0.46f, 0.80f, -0.24f, 1f, -0.02f), true, 0.62f)
        HairStyle.BANGS -> HairShape(floatArrayOf(-1f, 0.04f, -0.86f, -0.16f, -0.70f, -0.27f, 0f, -0.31f, 0.70f, -0.27f, 0.86f, -0.16f, 1f, 0.04f), true, 0.72f, curtain = true, ears = false)
        HairStyle.PIXIE -> HairShape(floatArrayOf(-1f, 0.18f, -0.84f, -0.10f, -0.50f, -0.24f, 0.05f, -0.30f, 0.46f, -0.62f, 0.80f, -0.34f, 1f, 0.12f), true, 0.60f)
        HairStyle.PARTED -> HairShape(floatArrayOf(-1f, -0.02f, -0.82f, -0.34f, -0.52f, -0.70f, -0.20f, -0.52f, 0.30f, -0.34f, 0.74f, -0.24f, 1f, -0.02f), true, 0.52f)
        HairStyle.QUIFF -> HairShape(floatArrayOf(-1f, -0.10f, -0.86f, -0.44f, -0.50f, -0.58f, 0f, -0.62f, 0.50f, -0.58f, 0.86f, -0.44f, 1f, -0.10f), true, 0.46f, volume = 1.05f)
        HairStyle.BUZZ -> HairShape(floatArrayOf(-1f, -0.12f, -0.88f, -0.46f, -0.55f, -0.56f, 0f, -0.60f, 0.55f, -0.56f, 0.88f, -0.46f, 1f, -0.12f), true, 0.46f, volume = 1.02f)
        HairStyle.AFRO -> HairShape(floatArrayOf(-1f, 0.02f, -0.80f, -0.32f, -0.52f, -0.40f, -0.26f, -0.50f, 0f, -0.44f, 0.26f, -0.50f, 0.52f, -0.40f, 0.80f, -0.32f, 1f, 0.02f), true, 0.62f, ears = false, volume = 1.14f)
        HairStyle.TAILS, HairStyle.PLAIT -> HairShape(floatArrayOf(-1f, -0.02f, -0.84f, -0.20f, -0.60f, -0.34f, -0.20f, -0.40f, 0.20f, -0.40f, 0.60f, -0.34f, 0.84f, -0.20f, 1f, -0.02f), true, 0.62f)
        HairStyle.HALFUP -> HairShape(floatArrayOf(-1f, 0.02f, -0.84f, -0.28f, -0.50f, -0.56f, 0f, -0.66f, 0.50f, -0.56f, 0.84f, -0.28f, 1f, 0.02f), true, 0.72f, curtain = true, curtainFrom = 100f * RAD)
        HairStyle.LOWBUN -> HairShape(floatArrayOf(-1f, 0.06f, -0.80f, -0.16f, -0.40f, -0.44f, 0f, -0.80f, 0.40f, -0.44f, 0.80f, -0.16f, 1f, 0.06f), true, 0.60f, volume = 1.06f)
        HairStyle.MERMAID -> HairShape(floatArrayOf(-1f, 0.05f, -0.76f, -0.20f, -0.44f, -0.44f, -0.16f, -0.78f, 0.34f, -0.48f, 0.74f, -0.22f, 1f, 0.05f), true, 0.72f, curtain = true, ears = false)
        HairStyle.MULLET -> HairShape(floatArrayOf(-1f, -0.06f, -0.82f, -0.34f, -0.50f, -0.24f, -0.20f, -0.44f, 0.12f, -0.26f, 0.46f, -0.46f, 0.82f, -0.34f, 1f, -0.06f), true, 0.72f, curtain = true, curtainFrom = 112f * RAD)
        HairStyle.MOHAWK, HairStyle.BALD -> HairShape(floatArrayOf(-1f, -0.12f, -0.88f, -0.46f, -0.55f, -0.60f, 0f, -0.68f, 0.55f, -0.60f, 0.88f, -0.46f, 1f, -0.12f), true, 0.46f, volume = 1.01f)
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
/** Ends over the ears, and two at the crown that never lie down. */
private val TOUSLED = floatArrayOf(
    18f, 74f, 1.34f, 42f, 62f, 1.34f, -90f, 26f, 1.28f, 90f, 10f, 1.28f, -92f, 2f, 1.26f, 120f, 12f, 1.22f, 240f, 12f, 1.22f,
    130f, -24f, 1.18f, 165f, -28f, 1.18f, 200f, -28f, 1.18f, 235f, -24f, 1.18f
)
/** A mass over the forehead that lies to one side: azimuth, elevation, size. */
private val COMBED = floatArrayOf(
    -58f, 50f, 0.34f, -28f, 64f, 0.42f, 10f, 70f, 0.48f, 44f, 60f, 0.46f, 68f, 44f, 0.38f, 84f, 26f, 0.30f, 150f, 66f, 0.40f, 210f, 66f, 0.38f
)
/** Where it starts, on the other side. */
private val COMBED_END = floatArrayOf(-80f, 34f, 1.36f)

/** Parted hair that reaches the neck, with ends turned out. */
private val FLOW = floatArrayOf(
    -90f, 16f, 1.28f, 90f, 12f, 1.28f, -30f, 64f, 1.20f, 50f, 60f, 1.22f,
    104f, -38f, 1.24f, 124f, -46f, 1.30f, 152f, -48f, 1.28f, 180f, -48f, 1.28f, 208f, -48f, 1.28f, 236f, -46f, 1.30f, 256f, -38f, 1.24f
)

/** Short ends at the neck and one at the crown. */
private val PIXIE_ENDS = floatArrayOf(
    150f, 66f, 1.24f, 215f, 60f, 1.24f, 116f, -24f, 1.18f, 148f, -30f, 1.20f, 180f, -30f, 1.20f, 212f, -30f, 1.20f, 244f, -24f, 1.18f
)

/** One row over the middle of the head. */
private val MOHAWK = floatArrayOf(
    0f, 42f, 1.42f, 0f, 58f, 1.52f, 0f, 74f, 1.56f, 0f, 90f, 1.56f, 180f, 74f, 1.54f, 180f, 58f, 1.50f, 180f, 40f, 1.44f, 180f, 20f, 1.36f, 180f, 0f, 1.26f
)

/** Position on the head, size and turn in degrees. */
private val SHINE = floatArrayOf(
    -0.66f, -0.70f, 1.25f, 40f, -0.50f, -0.76f, 1f, 34f, -0.35f, -0.80f, 0.85f, 28f, -0.21f, -0.83f, 0.65f, 24f,
    0.66f, -0.70f, 1.15f, -40f, 0.52f, -0.76f, 0.85f, -34f, 0.40f, -0.80f, 0.60f, -28f
)

/** Around the body in degrees, height on it, width and height. */
private val CLOUDS = floatArrayOf(
    -50f, 0.34f, 0.30f, 0.10f, -16f, 0.62f, 0.34f, 0.09f, 28f, 0.44f, 0.30f, 0.11f, 58f, 0.74f, 0.28f, 0.08f, -62f, 0.82f, 0.26f, 0.08f, 8f, 0.86f, 0.24f, 0.06f,
    100f, 0.30f, 0.30f, 0.10f, 130f, 0.64f, 0.32f, 0.10f, 166f, 0.40f, 0.30f, 0.11f, 200f, 0.74f, 0.32f, 0.09f, 232f, 0.36f, 0.30f, 0.10f, 266f, 0.62f, 0.28f, 0.09f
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

    private val pants = style.bottomColor.pants(isGirl)
    private val pantsInk = if (style.bottomColor == ClothColor.USUAL) INK else blend(pants, INK, 0.72f)
    private val shoe = style.shoeColor.shoes(isGirl)
    private val sleeves = when {
        style.top.sleeves == TopStyle.Sleeves.GROWN -> if (style.figure == Figure.ADULT) TopStyle.Sleeves.LONG else TopStyle.Sleeves.SHORT
        style.top.sleeves != TopStyle.Sleeves.USUAL -> style.top.sleeves
        isGirl -> null
        else -> TopStyle.Sleeves.SHORT
    }

    private val hairInk = blend(hair.shadowHex, INK, 0.70f)
    private val outfitInk = blend(outfit.darkHex, INK, 0.70f)
    private val skinInk = blend(skin.darkHex, INK, 0.66f)

    /** Taller, with a neck and longer legs; the woman has a waist. */
    private val isAdult = style.figure == Figure.ADULT
    /** These are worn inside the trousers or the skirt by an adult woman. */
    private val isTucked = isAdult && isGirl && when (style.top) {
        TopStyle.CLASSIC, TopStyle.BLOUSE, TopStyle.KNIT, TopStyle.SHIRT, TopStyle.TURTLENECK, TopStyle.TEE, TopStyle.HEART, TopStyle.STRIPED -> true
        else -> false
    }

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
        // The furniture has the size of [room]; a person is a little finer, with a longer body under the head
        val room = min(width * 0.42f, height * 0.34f).coerceAtLeast(16f)
        b = room * (if (isAdult) 0.80f else 0.92f)
        u = b * (if (isAdult) 0.94f + 0.5f * (style.height.heightScale - 1f) else style.height.heightScale)
        ink = max(0.7f, b * 0.024f)
        val cx = width * 0.5f + pose.walkX.coerceIn(-1.6f, 1.6f) * max(0f, width * 0.5f - b * 1.1f)
        val groundY = height * (if (transparentMode) 0.91f else 0.89f)
        val feetY = groundY - pose.hopOffset * u * 0.40f

        val legH = u * if (isAdult) 1.14f else when (style.height) { HeightType.TALL -> 0.64f; HeightType.SHORT -> 0.50f; HeightType.MEDIUM -> 0.58f }
        val bodyH = u * if (isAdult) 0.76f else when (style.height) { HeightType.TALL -> 0.78f; HeightType.SHORT -> 0.68f; HeightType.MEDIUM -> 0.74f }
        rx = b * 0.59f
        ry = b * 0.56f
        bodyRx = u * (if (!isAdult) 0.41f else if (isGirl) 0.34f else 0.385f) * style.height.widthScale
        val standing = -legH - abs(sin(pose.walkCycle)) * u * 0.05f
        hipY = standing + (-room * (RoomPainter.SEAT + 0.07f) - standing) * pose.sitAmount
        shoulderY = hipY - bodyH + u * 0.06f
        headCy = shoulderY - b * (if (isAdult) 0.11f else 0.03f) - ry * 0.80f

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
        // The arm that turns away goes behind the body. Seen from the front, arms that hang down come out from behind it.
        fun behind(depth: Float, arm: CharacterRig.ArmDirection, isRight: Boolean) = depth + arm.z * 0.4f < -0.35f ||
            (abs(rig.sinY) < 0.42f && abs(arm.z) < 0.30f && !arm.raised && pose.hipsAmount < 0.3f && !rig.holds(isRight))
        val leftBehind = behind(rig.sinY, left, false)
        val rightBehind = behind(-rig.sinY, right, true)
        // Long hair at the sides would hide what somebody holds out
        fun isShown(arm: CharacterRig.ArmDirection, isRight: Boolean) = arm.z > 0.1f && (arm.raised || (shape.curtain && abs(rig.sinY) < 0.45f && rig.holds(isRight)))
        val rightOverFace = isShown(right, true) && !rightBehind
        val leftOverFace = isShown(left, false) && !leftBehind

        if (shape.curtain) backCurtain()
        if (style.hairStyle == HairStyle.PONYTAIL && rig.cosY > 0f) ponytail()
        tiedHair(inFront = false)
        // Somebody who sits has the thighs in front of the body
        val legsInFront = pose.sitAmount > 0.4f && rig.cosY > -0.2f
        val skirtOnly = style.bottom == BottomStyle.SKIRT && style.top != TopStyle.DRESS
        if (!legsInFront) {
            legs()
            if (skirtOnly) skirt(pants)
        }
        if (isAdult) canvas.drawLine(0f, headCy + ry * 0.8f, 0f, shoulderY, rig.line(skinInk, b * 0.22f + ink * 2f))
        val isAcross = style.bag.across
        val bagBehind = if (isAcross) rig.sinY < -0.35f else rig.sinY > 0.35f
        if (bagBehind) bag()
        if (leftBehind) arm(false, left)
        if (rightBehind) arm(true, right)
        torso()
        if (legsInFront) {
            legs()
            if (skirtOnly) skirt(pants)
        }
        if (style.top == TopStyle.DRESS) skirt(outfit.hex)
        if (isAcross) strapAcross()
        // A hand that holds something is in front of the bag
        val bagUnderArms = !bagBehind && (isAcross || rig.holds(isRight = true))
        if (bagUnderArms) bag()
        if (!leftBehind && !leftOverFace) arm(false, left)
        if (!rightBehind && !rightOverFace) arm(true, right)
        if (!bagBehind && !bagUnderArms) bag()

        head()
        if (shape.curtain) frontCurtain()
        if (style.hairStyle == HairStyle.PONYTAIL && rig.cosY <= 0f) ponytail()
        tiedHair(inFront = true)
        val puff = when (style.hairStyle) {
            HairStyle.AFRO -> 1.36f
            HairStyle.CURLY -> 1.22f
            HairStyle.SPIKY, HairStyle.QUIFF, HairStyle.MOHAWK -> 1.12f
            HairStyle.BALD -> 1.02f
            else -> shape.volume + 0.01f
        }
        rig.hairExtra(style.hairExtra, style.extraColor.hex, headCy, rx * puff, ry * (puff + 0.02f), b)
        if (leftOverFace) arm(false, left)
        if (rightOverFace) arm(true, right)
        canvas.restore()
        rig.blanket(length, -shoulderY, b, skin.midHex, skinInk)
        canvas.restore()

        val handReach = u * 0.56f
        rig.effects(
            cx = cx,
            lipX = cx + sin(rig.faceYaw) * rx * 0.9f,
            lipY = feetY + headCy + ry * 0.5f,
            knockX = cx + rig.cosY * bodyRx * 0.6f + right.x * handReach,
            knockY = feetY + shoulderY + u * 0.1f + right.y * handReach,
            headCy = feetY + headCy,
            u = b
        )
    }

    // --- body ------------------------------------------------------------------

    private fun legs() {
        val w = u * (if (isAdult) 0.315f else 0.30f) * style.height.widthScale
        val rightFirst = rig.sinY > 0f // the right side is then the far one
        for (pass in 0..1) {
            val isRight = (pass == 0) == rightFirst
            val side = if (isRight) 1f else -1f
            val far = pass == 0 && abs(rig.sinY) > 0.3f
            val step = -sin(pose.walkCycle) * side
            val lift = max(0f, cos(pose.walkCycle) * side) * abs(sin(pose.walkCycle)) * u * 0.10f
            val hipX = side * bodyRx * 0.48f * rig.cosY
            val sit = pose.sitAmount
            val kneeOut = (rig.sinY * u * 0.34f + side * rig.cosY * u * 0.05f) * sit
            val footX = hipX + step * rig.sinY * u * 0.22f + kneeOut
            val footY = -u * 0.07f - lift - max(0f, step * rig.cosY) * u * 0.03f
            val shade = if (far) 0.28f else 0f
            val ankle = footY - u * 0.07f
            val kneeY = (hipY + ankle) * 0.5f + (hipY + u * 0.07f - (hipY + ankle) * 0.5f) * sit
            val knee = CharacterRig.ArmJoints((footX - hipX) * (0.5f + 0.5f * sit), kneeY - hipY, footX - hipX, ankle - hipY)
            val cloth = blend(pants, Color.BLACK, shade)
            val bare = style.top == TopStyle.DRESS || style.bottom == BottomStyle.SKIRT || style.bottom == BottomStyle.SHORTS
            val leg = TaperedLimb(rig, hipX, hipY, knee, w, w * 0.72f)
            leg.draw(1f, if (bare) 0f else -w * 0.06f, blend(skin.midHex, skin.darkHex, if (far) 0.6f else 0.10f), skinInk, ink)
            if (!bare) {
                trousers(leg, w, cloth, side)
            } else if (style.top != TopStyle.DRESS && style.bottom == BottomStyle.SHORTS) {
                leg.draw(0.52f, w * 0.10f, cloth, pantsInk, ink, flare = w * 0.12f)
            }
            shoe(footX + side * rig.cosY * u * 0.022f, footY, shade)
        }
        if (isAdult) hips(w)
    }

    private fun waistY() = hipY - (hipY - shoulderY) * 0.20f

    /** From the waist to where the legs begin, which the tops of a small person cover. */
    private fun hips(w: Float) {
        val r = bodyRx * 0.48f * abs(rig.cosY) + w * 0.50f // as wide as the legs are together
        val waist = bodyRx * (0.84f + 0.16f * abs(rig.cosY)) * 0.80f
        val top = waistY() - u * 0.05f
        val low = hipY + u * (0.03f + 0.11f * abs(rig.sinY) * (1f - pose.sitAmount))
        val isBare = style.top == TopStyle.DRESS || style.bottom == BottomStyle.SKIRT
        val p = rig.path
        p.reset()
        p.moveTo(-waist, top)
        p.cubicTo(-waist * 1.08f, top + (low - top) * 0.3f, -r, hipY - u * 0.06f, -r, low)
        p.quadTo(0f, low + u * 0.07f, r, low)
        p.cubicTo(r, hipY - u * 0.06f, waist * 1.08f, top + (low - top) * 0.3f, waist, top)
        p.close()
        canvas.drawPath(p, rig.fill(if (isBare) blend(skin.midHex, skin.darkHex, 0.10f) else pants))
        if (isBare) return
        for (side in intArrayOf(-1, 1)) {
            p.reset()
            // Along the edge, half of the line outside as with the legs
            p.moveTo(side * (waist + ink * 0.5f), top)
            p.cubicTo(side * (waist * 1.08f + ink * 0.5f), top + (low - top) * 0.3f, side * (r + ink * 0.5f), hipY - u * 0.06f, side * (r + ink * 0.5f), low)
            canvas.drawPath(p, rig.line(pantsInk, ink))
        }
        // Waistband
        canvas.drawLine(-waist * 1.04f, waistY() + u * 0.075f, waist * 1.04f, waistY() + u * 0.075f, rig.line(withAlpha(pantsInk, 150), ink))
    }

    private fun trousers(leg: TaperedLimb, w: Float, cloth: Int, side: Float): Unit = when (style.bottom) {
        BottomStyle.JEANS -> {
            leg.draw(0.86f, 0f, cloth, pantsInk, ink)
            // Turned up at the ankle, unless they are in boots
            if (style.shoes != ShoeStyle.BOOTS) {
                leg.band(0.84f, w * 0.10f, pantsInk, u * 0.075f + ink * 2f)
                leg.band(0.84f, w * 0.06f, blend(cloth, Color.WHITE, 0.45f), u * 0.075f)
            } else Unit
        }
        BottomStyle.WIDE -> leg.draw(1f, 0f, cloth, pantsInk, ink, flare = w * 0.62f)
        BottomStyle.JOGGERS -> {
            leg.draw(0.90f, w * 0.06f, cloth, pantsInk, ink, flare = -w * 0.06f)
            // A stripe down the outer side, and a narrow cuff
            val at = side * rig.cosY * 0.34f * w
            val stripe = if (Color.luminance(cloth) > 0.5f) INK else 0xFFF7F1E8.toInt()
            val p = rig.path
            p.reset()
            for (k in 0..6) (k / 6f * 0.84f).let { t -> if (k == 0) p.moveTo(leg.x(t) + at, leg.y(t)) else p.lineTo(leg.x(t) + at * (1f - 0.25f * t), leg.y(t)) }
            canvas.drawPath(p, rig.line(stripe, u * 0.032f))
            leg.band(0.84f, -w * 0.10f, pantsInk, ink)
        }
        else -> leg.draw(if (isAdult) 0.90f else 0.80f, 0f, cloth, pantsInk, ink)
    }

    private fun shoe(footX: Float, footY: Float, shade: Float) {
        val toe = rig.sinY * u * 0.065f
        val shoeRx = u * (if (isAdult) 0.88f else 1f) * (0.158f + 0.042f * abs(rig.sinY))
        val color = blend(shoe, Color.BLACK, shade)
        val sole = blend(0xFFF5ECE1.toInt(), Color.BLACK, shade)
        val x = footX + toe
        when (style.shoes) {
            ShoeStyle.BOOTS, ShoeStyle.HIGH_TOPS -> {
                val shaft = u * (if (style.shoes == ShoeStyle.BOOTS) 0.17f else 0.10f)
                rig.limb(footX, footY - shaft, footX, footY - u * 0.035f, u * 0.235f, color, INK, ink)
            }
            ShoeStyle.SLIPPERS -> {
                // Soft ones, with fluff around the foot
                rig.oval(x, footY - u * 0.01f, shoeRx * 1.12f, u * 0.105f, rig.line(INK, ink * 2f))
                rig.oval(x, footY - u * 0.01f, shoeRx * 1.12f, u * 0.105f, rig.fill(color))
                for (i in -2..2) canvas.drawCircle(footX + i * u * 0.052f, footY - u * 0.085f, u * 0.042f, rig.fill(blend(color, Color.WHITE, 0.72f)))
                return
            }
            else -> Unit
        }
        rig.oval(x, footY - u * 0.010f, shoeRx, u * 0.100f, rig.line(INK, ink * 2f))
        rig.oval(x, footY - u * 0.010f, shoeRx, u * 0.100f, rig.fill(color))
        if (style.shoes == ShoeStyle.FLATS) {
            // Cut low with a strap: the foot shows above and below it
            rig.oval(footX + toe * 0.5f, footY - u * 0.050f, u * 0.092f, u * 0.046f, rig.line(INK, ink * 1.6f))
            rig.oval(footX + toe * 0.5f, footY - u * 0.050f, u * 0.092f, u * 0.046f, rig.fill(blend(skin.midHex, skin.darkHex, 0.10f + shade)))
            rig.limb(footX - u * 0.090f, footY - u * 0.095f, footX + u * 0.090f, footY - u * 0.095f, u * 0.034f, color, INK, ink * 0.7f)
            return
        }
        if (style.shoes == ShoeStyle.HIGH_TOPS && rig.cosY > -0.5f) {
            val cap = x + rig.sinY * shoeRx * 0.45f
            rig.oval(cap, footY + u * 0.02f, shoeRx * 0.55f, u * 0.050f, rig.fill(sole))
            for (i in 0..1) canvas.drawLine(x - u * 0.04f, footY - u * (0.07f + 0.05f * i), x + u * 0.04f, footY - u * (0.07f + 0.05f * i), rig.line(sole, u * 0.020f))
        }
        val line = if (style.shoes == ShoeStyle.BOOTS) blend(color, Color.BLACK, 0.45f) else sole
        canvas.drawLine(x - shoeRx * 0.72f, footY + u * 0.052f, x + shoeRx * 0.72f, footY + u * 0.052f, rig.line(line, u * 0.036f))
    }

    /** From the waist to above the knee. Somebody who sits has it over the thighs. */
    private fun skirt(color: Int) {
        val isDress = style.top == TopStyle.DRESS
        val edge = blend(color, INK, 0.60f)
        val r = bodyRx * (0.88f + 0.12f * abs(rig.cosY))
        val h = hipY - shoulderY
        val sit = pose.sitAmount
        val top = if (isAdult) waistY() else hipY - h * (if (isDress) 0.34f else 0.10f)
        val waist = r * (if (isAdult) 0.82f else 0.99f)
        val bottom = hipY + (-hipY * 0.52f) * (1f - sit) + u * 0.14f * sit
        val lean = rig.sinY * u * 0.24f * sit
        val swing = sin(pose.walkCycle) * rig.sinY * u * 0.05f
        val wide = r * (1.34f - 0.10f * sit)
        val p = rig.path
        p.reset()
        p.moveTo(-waist, top)
        p.quadTo(-r * 1.08f + lean * 0.4f, (top + bottom) / 2f, -wide + lean + swing, bottom)
        for (i in 0 until 4) {
            val from = -wide + wide * 0.5f * i
            p.quadTo(from + wide * 0.25f + lean + swing, bottom + u * 0.055f, from + wide * 0.5f + lean + swing, bottom + (if (i == 3) 0f else u * 0.012f))
        }
        p.quadTo(r * 1.08f + lean * 0.4f, (top + bottom) / 2f, waist, top)
        p.close()
        canvas.drawPath(p, rig.line(edge, ink * 2f))
        canvas.drawPath(p, rig.fill(LinearGradient(-wide, top, wide, bottom, intArrayOf(blend(color, Color.WHITE, 0.18f), color, blend(color, Color.BLACK, 0.18f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)))
        val folds = rig.edge
        folds.reset()
        for (i in -1..1) {
            folds.moveTo(i * r * 0.45f, top + (bottom - top) * 0.30f)
            folds.lineTo(i * wide * 0.50f + lean + swing, bottom)
        }
        canvas.drawPath(folds, rig.line(withAlpha(edge, 110), ink))
        if (isDress) canvas.drawLine(-waist * 0.98f, top, waist * 0.98f, top, rig.line(blend(color, INK, 0.42f), u * 0.045f))
    }

    private fun torso() {
        val r = bodyRx * (0.88f + 0.12f * abs(rig.cosY))
        val top = shoulderY
        val h = hipY - top
        val bottom = if (isTucked) waistY() + h * 0.02f else hipY + h * 0.10f
        val p = rig.path
        p.reset()
        if (isAdult) adultTorso(p, r, top, h, bottom) else {
            // Narrow shoulders, and wider towards the hem
            p.moveTo(-r * 0.54f, top)
            p.quadTo(0f, top - h * 0.08f, r * 0.54f, top)
            p.cubicTo(r * 0.74f, top + h * 0.01f, r * 0.77f, top + h * 0.12f, r * 0.82f, top + h * 0.36f)
            p.cubicTo(r * 0.88f, top + h * 0.62f, r * 1.01f, bottom - h * 0.40f, r * 1.01f, bottom - h * 0.12f)
            p.quadTo(r * 1.01f, bottom + h * 0.02f, r * 0.88f, bottom + h * 0.03f)
            p.quadTo(0f, bottom + h * 0.09f, -r * 0.88f, bottom + h * 0.03f)
            p.quadTo(-r * 1.01f, bottom + h * 0.02f, -r * 1.01f, bottom - h * 0.12f)
            p.cubicTo(-r * 1.01f, bottom - h * 0.40f, -r * 0.88f, top + h * 0.62f, -r * 0.82f, top + h * 0.36f)
            p.cubicTo(-r * 0.77f, top + h * 0.12f, -r * 0.74f, top + h * 0.01f, -r * 0.54f, top)
        }
        p.close()
        canvas.drawPath(p, rig.line(outfitInk, ink * 2f))
        canvas.drawPath(p, rig.fill(LinearGradient(-r, top, r, bottom, intArrayOf(outfit.lightHex, outfit.hex, outfit.darkHex), floatArrayOf(0f, 0.50f, 1f), Shader.TileMode.CLAMP)))

        // Everything on the cloth ends where the cloth ends
        canvas.save()
        canvas.clipPath(p)
        // Hem
        p.reset()
        p.moveTo(-r * 1.02f, bottom - h * 0.13f)
        p.quadTo(0f, bottom - h * 0.04f, r * 1.02f, bottom - h * 0.13f)
        canvas.drawPath(p, rig.line(withAlpha(outfitInk, 110), ink))

        // What is on the chest turns away with it.
        val z = rig.cosY
        if (style.top != TopStyle.CLASSIC && style.top != TopStyle.BLOUSE) {
            topDetails(r, top, h, bottom)
        } else if (z > 0.05f) {
            val alpha = smooth((z - 0.05f) / 0.25f)
            val x = rig.sinY * r * 0.92f
            if (isGirl) neckline(x, r * 0.46f * z, top, h, alpha) else shirtPrint(x, r * 0.30f * z, top, h, alpha)
        }
        onBody(r, top) { a -> rig.necklace(style.necklace, style.jewelColor.hex, r, h, u, a) }
        canvas.restore()
        if (style.top == TopStyle.HOODIE) hood(r, top, h)
        if (style.top == TopStyle.TURTLENECK) {
            canvas.drawLine(-r * 0.34f, top - u * 0.01f, r * 0.34f, top - u * 0.01f, rig.line(outfitInk, u * 0.13f + ink * 2f))
            canvas.drawLine(-r * 0.34f, top - u * 0.01f, r * 0.34f, top - u * 0.01f, rig.line(outfit.lightHex, u * 0.13f))
        }
    }

    /** Round shoulders, and a waist for the woman; over the hips only if it is not tucked in. */
    private fun adultTorso(p: Path, r: Float, top: Float, h: Float, bottom: Float) {
        val end = if (isTucked) 0.86f else if (isGirl) 1.08f else 1.00f
        val slim = if (isGirl) 0.85f else 0.95f
        val chest = if (isGirl) 0.94f else 1.00f
        p.moveTo(-r * 0.42f, top)
        p.quadTo(0f, top - h * 0.06f, r * 0.42f, top)
        for (side in intArrayOf(1, -1)) {
            val waist = top + h * 0.66f
            if (side == 1) {
                p.cubicTo(r * 0.74f, top + h * 0.02f, r * (chest - 0.02f), top + h * 0.10f, r * chest, top + h * 0.30f)
                p.cubicTo(r * (chest + 0.01f), top + h * 0.46f, r * (slim - 0.01f), top + h * 0.56f, r * slim, waist)
                p.quadTo(r * end, waist + (bottom - waist) * 0.4f, r * end, bottom - h * 0.03f)
                p.quadTo(0f, bottom + h * 0.06f, -r * end, bottom - h * 0.03f)
            } else {
                p.quadTo(-r * end, waist + (bottom - waist) * 0.4f, -r * slim, waist)
                p.cubicTo(-r * (slim - 0.01f), top + h * 0.56f, -r * (chest + 0.01f), top + h * 0.46f, -r * chest, top + h * 0.30f)
                p.cubicTo(-r * (chest - 0.02f), top + h * 0.10f, -r * 0.74f, top + h * 0.02f, -r * 0.42f, top)
            }
        }
    }

    /** Over the shoulder at the right of the screen. It is put down for sitting and sleeping. */
    private fun bag() {
        if (style.bag == Bag.NONE || pose.sitAmount > 0.3f || pose.lieAmount > 0.1f) return
        val color = style.bag.hex
        val edge = blend(color, INK, 0.70f)
        val isAcross = style.bag.across
        val shoulderX = rig.cosY * bodyRx * 0.62f
        val x = rig.cosY * bodyRx * (if (isAcross) -1.06f else 1.16f)
        val top = hipY - u * 0.10f
        val w = u * (0.15f + 0.08f * abs(rig.sinY) + 0.03f * abs(rig.cosY))
        val h = u * 0.35f
        val p = rig.path
        if (!isAcross) for (pass in 0..1) {
            p.reset()
            p.moveTo(shoulderX, shoulderY + u * 0.03f)
            p.quadTo(x, shoulderY + u * 0.16f, x - w * 0.45f, top + u * 0.02f)
            p.moveTo(shoulderX, shoulderY + u * 0.03f)
            p.quadTo(x + w * 0.9f, shoulderY + u * 0.10f, x + w * 0.45f, top + u * 0.02f)
            canvas.drawPath(p, if (pass == 0) rig.line(edge, u * 0.030f + ink * 2f) else rig.line(blend(color, Color.BLACK, 0.10f), u * 0.030f))
        }
        p.reset()
        p.moveTo(x - w, top)
        p.lineTo(x + w, top)
        p.lineTo(x + w * 1.18f, top + h * 0.90f)
        p.quadTo(x + w * 1.18f, top + h, x + w, top + h)
        p.lineTo(x - w, top + h)
        p.quadTo(x - w * 1.18f, top + h, x - w * 1.18f, top + h * 0.90f)
        p.close()
        canvas.drawPath(p, rig.line(edge, ink * 2f))
        canvas.drawPath(p, rig.fill(LinearGradient(x - w, top, x + w, top + h, blend(color, Color.WHITE, 0.16f), blend(color, Color.BLACK, 0.10f), Shader.TileMode.CLAMP)))
        if (isAcross) {
            // A flap with a clasp
            p.reset()
            p.moveTo(x - w * 1.02f, top)
            p.lineTo(x - w * 1.02f, top + h * 0.34f)
            p.quadTo(x, top + h * 0.72f, x + w * 1.02f, top + h * 0.34f)
            p.lineTo(x + w * 1.02f, top)
            canvas.drawPath(p, rig.line(withAlpha(edge, 200), ink * 1.2f))
            canvas.drawLine(x, top + h * 0.46f, x, top + h * 0.58f, rig.line(GOLD, u * 0.036f))
        } else {
            canvas.drawLine(x - w * 0.95f, top + h * 0.16f, x + w * 0.95f, top + h * 0.16f, rig.line(withAlpha(edge, 110), ink))
            canvas.drawCircle(x, top + h * 0.16f, u * 0.020f, rig.fill(GOLD))
        }
    }

    /** From one shoulder over the chest, or the back, to the bag at the other hip. */
    private fun strapAcross() {
        if (pose.sitAmount > 0.3f || pose.lieAmount > 0.1f) return
        val edge = blend(style.bag.hex, INK, 0.70f)
        val x0 = rig.cosY * bodyRx * 0.52f
        val x1 = -rig.cosY * bodyRx * 1.00f
        val bulge = abs(rig.sinY) * (if (rig.cosY >= 0f) rig.sinY else -rig.sinY) * bodyRx * 0.5f
        for (pass in 0..1) {
            val p = rig.path
            p.reset()
            p.moveTo(x0, shoulderY + u * 0.01f)
            p.quadTo((x0 + x1) / 2f + bulge, (shoulderY + hipY) / 2f, x1, hipY - u * 0.10f)
            canvas.drawPath(p, if (pass == 0) rig.line(edge, u * 0.032f + ink * 2f) else rig.line(style.bag.hex, u * 0.032f))
        }
    }

    /** Draws on the chest or the [back], flat around the middle line; x = 1 would be the side of the body. */
    private inline fun onBody(r: Float, top: Float, back: Boolean = false, block: (alpha: Int) -> Unit) {
        val z = if (back) -rig.cosY else rig.cosY
        if (z <= 0.05f) return
        canvas.save()
        canvas.translate((if (back) -rig.sinY else rig.sinY) * r * 0.92f, top)
        canvas.scale(z, 1f)
        block((smooth((z - 0.05f) / 0.25f) * 255).toInt())
        canvas.restore()
    }

    private fun topDetails(r: Float, top: Float, h: Float, bottom: Float) {
        val cream = 0xFFFAF5EC.toInt()
        // Something light on a light cloth would not be seen
        val contrast = if (Color.luminance(outfit.hex) > 0.6f) outfitInk else cream
        val p = rig.edge
        when (style.top) {
            TopStyle.KNIT -> {
                // Rows of small stitches, and a ribbed hem
                val stitch = rig.line(withAlpha(outfit.darkHex, 120), ink * 0.8f)
                for (i in -4..4) for (k in 0..6) {
                    val x = i * r * 0.24f
                    val y = top + h * (0.08f + 0.13f * k)
                    canvas.drawLine(x - r * 0.055f, y, x, y + h * 0.045f, stitch)
                    canvas.drawLine(x, y + h * 0.045f, x + r * 0.055f, y, stitch)
                }
                rib(r, bottom, h)
                val z = rig.cosY
                if (z > 0.05f) neckline(rig.sinY * r * 0.92f, r * 0.46f * z, top, h, smooth((z - 0.05f) / 0.25f))
            }
            TopStyle.SWEATER -> {
                // Soft clouds of color all around
                for (i in CLOUDS.indices step 4) {
                    val angle = CLOUDS[i] * RAD + rig.yaw
                    val z = cos(angle)
                    if (z < 0.05f) continue
                    val cloud = if (i % 8 == 0) blend(outfit.lightHex, Color.WHITE, 0.25f) else outfit.darkHex
                    rig.oval(sin(angle) * r, top + h * CLOUDS[i + 1], r * CLOUDS[i + 2] * (0.4f + 0.6f * z), h * CLOUDS[i + 3], rig.fill(withAlpha(cloud, 85)))
                }
                rib(r, bottom, h)
            }
            TopStyle.STRIPED -> {
                for (i in 0 until 4) {
                    val y = top + h * (0.24f + 0.22f * i)
                    p.reset()
                    p.moveTo(-r * 1.15f, y - h * 0.04f)
                    p.quadTo(0f, y + h * 0.05f, r * 1.15f, y - h * 0.04f)
                    canvas.drawPath(p, rig.line(contrast, h * 0.085f))
                }
            }
            TopStyle.OVERALLS -> {
                val edge = blend(pants, INK, 0.55f)
                canvas.drawRect(-r * 1.2f, top + h * 0.66f, r * 1.2f, bottom + h * 0.2f, rig.fill(pants))
                canvas.drawLine(-r * 1.2f, top + h * 0.66f, r * 1.2f, top + h * 0.66f, rig.line(edge, ink))
                for (back in listOf(true, false)) onBody(r, top, back) { a ->
                    for (side in intArrayOf(-1, 1)) canvas.drawLine(side * r * 0.50f, -h * 0.1f, side * r * (if (back) 0.20f else 0.44f), h * 0.68f, rig.line(withAlpha(pants, a), u * 0.085f))
                    if (back) return@onBody
                    canvas.drawRoundRect(-r * 0.55f, h * 0.30f, r * 0.55f, h * 0.90f, r * 0.10f, r * 0.10f, rig.line(withAlpha(edge, a), ink * 1.6f))
                    canvas.drawRoundRect(-r * 0.55f, h * 0.30f, r * 0.55f, h * 0.90f, r * 0.10f, r * 0.10f, rig.fill(withAlpha(pants, a)))
                    canvas.drawRoundRect(-r * 0.27f, h * 0.46f, r * 0.27f, h * 0.70f, r * 0.08f, r * 0.08f, rig.line(withAlpha(edge, a), ink))
                    for (side in intArrayOf(-1, 1)) canvas.drawCircle(side * r * 0.44f, h * 0.37f, u * 0.026f, rig.fill(withAlpha(GOLD, a)))
                }
            }
            TopStyle.JERSEY -> {
                for (side in intArrayOf(-1, 1)) canvas.drawLine(side * r * 0.74f, top + h * 0.1f, side * r * 1.0f, bottom, rig.line(contrast, u * 0.05f))
                for (back in listOf(false, true)) onBody(r, top, back) { a ->
                    val digit = rig.fill(withAlpha(contrast, a)).apply {
                        textSize = h * 0.58f
                        typeface = Typeface.DEFAULT_BOLD
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("10", 0f, h * 0.76f, digit)
                }
            }
            else -> Unit
        }
        onBody(r, top) { a ->
            when (style.top) {
                TopStyle.HEART -> rig.heart(0f, h * 0.50f, r * 0.42f, withAlpha(if (Color.luminance(outfit.hex) > 0.6f) 0xFFE5486D.toInt() else cream, a))
                TopStyle.SHIRT -> {
                    canvas.drawLine(0f, h * 0.10f, 0f, h * 1.2f, rig.line(withAlpha(outfitInk, a * 2 / 3), ink))
                    for (i in 0..2) canvas.drawCircle(r * 0.09f, h * (0.38f + 0.24f * i), u * 0.020f, rig.fill(withAlpha(contrast, a)))
                    for (side in intArrayOf(-1, 1)) {
                        p.reset()
                        p.moveTo(side * r * 0.52f, -h * 0.06f)
                        p.lineTo(side * r * 0.40f, h * 0.26f)
                        p.lineTo(0f, h * 0.10f)
                        p.lineTo(side * r * 0.20f, -h * 0.08f)
                        p.close()
                        canvas.drawPath(p, rig.fill(withAlpha(outfit.lightHex, a)))
                        canvas.drawPath(p, rig.line(withAlpha(outfitInk, a), ink))
                    }
                }
                TopStyle.HOODIE -> {
                    p.reset()
                    p.moveTo(-r * 0.36f, h * 0.62f)
                    p.lineTo(r * 0.36f, h * 0.62f)
                    p.lineTo(r * 0.58f, h * 0.92f)
                    p.lineTo(-r * 0.58f, h * 0.92f)
                    p.close()
                    canvas.drawPath(p, rig.fill(withAlpha(outfit.darkHex, a / 3)))
                    canvas.drawPath(p, rig.line(withAlpha(outfitInk, a * 2 / 3), ink))
                }
                TopStyle.JACKET -> {
                    p.reset()
                    p.moveTo(-r * 0.34f, -h * 0.1f)
                    p.lineTo(-r * 0.24f, h * 1.3f)
                    p.lineTo(r * 0.24f, h * 1.3f)
                    p.lineTo(r * 0.34f, -h * 0.1f)
                    p.close()
                    val under = if (Color.luminance(outfit.hex) > 0.6f) 0xFF55576A.toInt() else cream
                    canvas.drawPath(p, rig.fill(withAlpha(under, a)))
                    canvas.drawPath(p, rig.line(withAlpha(outfitInk, a), ink * 1.6f))
                    for (side in intArrayOf(-1, 1)) canvas.drawLine(side * r * 0.52f, h * 0.66f, side * r * 0.74f, h * 0.60f, rig.line(withAlpha(outfitInk, a * 2 / 3), ink * 1.3f))
                }
                TopStyle.OVERSHIRT -> {
                    // Open over a white T-shirt, which an adult has inside the trousers
                    fun panel(from: Float, to: Float) {
                        p.reset()
                        p.moveTo(-r * 0.36f, from)
                        p.lineTo(-r * 0.30f, to)
                        p.lineTo(r * 0.30f, to)
                        p.lineTo(r * 0.36f, from)
                        p.close()
                    }
                    panel(-h * 0.1f, h * 1.3f)
                    canvas.drawPath(p, rig.fill(withAlpha(0xFFFFFDF8.toInt(), a)))
                    if (isAdult) {
                        panel(h * 0.84f, h * 1.3f)
                        canvas.drawPath(p, rig.fill(withAlpha(pants, a)))
                        canvas.drawLine(-r * 0.31f, h * 0.84f, r * 0.31f, h * 0.84f, rig.line(withAlpha(pantsInk, a), ink))
                    }
                    p.reset()
                    p.moveTo(-r * 0.34f, -h * 0.04f)
                    p.quadTo(0f, h * 0.24f, r * 0.34f, -h * 0.04f)
                    canvas.drawPath(p, rig.fill(withAlpha(blend(skin.midHex, skin.darkHex, 0.25f), a)))
                    canvas.drawPath(p, rig.line(withAlpha(0xFF9A8F88.toInt(), a), ink))
                    for (side in intArrayOf(-1, 1)) {
                        canvas.drawLine(side * r * 0.36f, 0f, side * r * 0.30f, h * 1.3f, rig.line(withAlpha(outfitInk, a), ink * 1.5f))
                        p.reset()
                        p.moveTo(side * r * 0.40f, -h * 0.08f)
                        p.lineTo(side * r * 0.20f, h * 0.05f)
                        p.lineTo(side * r * 0.40f, h * 0.27f)
                        p.lineTo(side * r * 0.64f, h * 0.07f)
                        p.close()
                        canvas.drawPath(p, rig.fill(withAlpha(outfit.lightHex, a)))
                        canvas.drawPath(p, rig.line(withAlpha(outfitInk, a), ink * 1.2f))
                    }
                }
                TopStyle.TEE, TopStyle.DRESS, TopStyle.STRIPED, TopStyle.JERSEY, TopStyle.SWEATER -> {
                    p.reset()
                    p.moveTo(-r * 0.46f, -h * 0.04f)
                    p.quadTo(0f, h * 0.30f, r * 0.46f, -h * 0.04f)
                    canvas.drawPath(p, rig.fill(withAlpha(skin.midHex, a)))
                    canvas.drawPath(p, rig.line(withAlpha(outfit.darkHex, a), u * 0.032f))
                }
                else -> Unit
            }
        }
    }

    private fun rib(r: Float, bottom: Float, h: Float) {
        val brush = rig.line(withAlpha(outfitInk, 80), ink * 0.8f)
        for (i in -6..6) canvas.drawLine(i * r * 0.16f, bottom - h * 0.07f, i * r * 0.16f, bottom + h * 0.03f, brush)
    }

    /** The hood lies on the shoulders and hangs down at the back. */
    private fun hood(r: Float, top: Float, h: Float) {
        val down = h * (0.10f + 0.24f * max(0f, -rig.cosY))
        val x = -rig.sinY * r * 0.20f
        rig.oval(x, top + h * 0.02f, r * 0.72f, down + h * 0.04f, rig.line(outfitInk, ink * 2f))
        rig.oval(x, top + h * 0.02f, r * 0.72f, down + h * 0.04f, rig.fill(blend(outfit.hex, outfit.darkHex, 0.35f)))
        onBody(r, top) { a ->
            for (side in intArrayOf(-1, 1)) canvas.drawLine(side * r * 0.20f, h * 0.10f, side * r * 0.22f, h * 0.42f, rig.line(withAlpha(0xFFFAF5EC.toInt(), a), u * 0.026f))
        }
    }

    private fun neckline(x: Float, w: Float, top: Float, h: Float, alpha: Float) {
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
    }

    private fun shirtPrint(x: Float, w: Float, top: Float, h: Float, alpha: Float) {
        val a = (alpha * 255).toInt()
        val y = top + h * 0.42f
        canvas.drawRect(x - w, y, x + w, y + h * 0.36f, rig.fill(withAlpha(0xFF6DB7B4.toInt(), a)))
        canvas.drawRect(x - w, y, x + w, y + h * 0.36f, rig.line(withAlpha(0xFF2F5F85.toInt(), a), u * 0.022f))
        rig.oval(x - w * 0.25f, y + h * 0.13f, w * 0.34f, h * 0.075f, rig.fill(withAlpha(0xFFD8323C.toInt(), a)))
    }

    private fun arm(isRight: Boolean, dir: CharacterRig.ArmDirection) {
        val side = if (isRight) 1f else -1f
        val far = -side * rig.sinY < -0.35f
        val x0 = side * rig.cosY * bodyRx * (if (isAdult) 0.74f else 0.66f)
        val y0 = shoulderY + u * 0.14f
        val holds = rig.holds(isRight)
        val prop = rig.propIn(isRight)
        // Nearer to the body when the hand has to reach the mouth
        val joints = rig.armJoints(isRight, dir, u * ((if (isAdult) 0.56f else 0.50f) - 0.10f * rig.sipAmount(isRight)))
        val wrist = u * (if (isAdult) 0.120f else if (isGirl) 0.130f else 0.145f)
        val limb = TaperedLimb(rig, x0, y0, joints, wrist * 1.55f, wrist)
        val hand = Hand(rig, isRight, limb, u)
        val tone = blend(skin.midHex, skin.darkHex, if (far) 0.5f else 0.08f)
        if (holds) hand.palm(prop, skinInk, ink) else hand.open(skinInk, ink)
        limb.draw(1f, 0f, tone, skinInk, ink)
        if (holds) hand.palm(prop, tone, 0f) else hand.open(tone, 0f)
        val cloth = blend(outfit.hex, outfit.darkHex, if (far) 0.6f else 0.12f)
        if (sleeves == TopStyle.Sleeves.LONG) {
            limb.draw(0.88f, u * 0.045f, cloth, outfitInk, ink, flare = u * 0.020f)
            if (style.top == TopStyle.SWEATER) {
                for (t in floatArrayOf(0.24f, 0.56f)) rig.oval(limb.x(t), limb.y(t), u * 0.050f, u * 0.036f, rig.fill(withAlpha(if (t < 0.4f) outfit.lightHex else outfit.darkHex, 90)))
                limb.band(0.84f, u * 0.045f, outfitInk, u * 0.050f + ink * 2f)
                limb.band(0.84f, u * 0.035f, cloth, u * 0.050f)
            }
            if (style.top == TopStyle.STRIPED) for (t in floatArrayOf(0.24f, 0.46f, 0.68f)) {
                limb.band(t, u * 0.02f, if (Color.luminance(outfit.hex) > 0.6f) outfitInk else 0xFFFAF5EC.toInt(), u * 0.040f)
            }
        } else if (sleeves == TopStyle.Sleeves.ROLLED) {
            limb.draw(0.64f, u * 0.050f, cloth, outfitInk, ink, flare = u * 0.030f)
            limb.band(0.62f, u * 0.075f, outfitInk, u * 0.055f + ink * 2f)
            limb.band(0.62f, u * 0.065f, blend(cloth, outfit.lightHex, 0.5f), u * 0.055f)
        } else if (sleeves == TopStyle.Sleeves.SHORT) {
            limb.draw(0.44f, u * 0.050f, cloth, outfitInk, ink, flare = u * 0.035f)
        }
        // The ring is on one hand, the bracelet on the other one
        if (!isRight) rig.bracelet(style.bracelet, style.jewelColor.hex, hand.x - hand.dx * u * 0.100f, hand.y - hand.dy * u * 0.100f, hand.dx, hand.dy, u)
        if (holds) {
            rig.heldProp(prop, hand.x, hand.y, u * 0.92f, hand.near)
            hand.grip(prop, tone, skinInk, ink)
        }
        if (isRight) {
            if (holds) rig.ring(style.ring, style.jewelColor.hex, hand.gripRingX(prop), hand.gripRingY, 1f, 0f, u)
            else rig.ring(style.ring, style.jewelColor.hex, hand.ringX, hand.ringY, hand.dx, hand.dy, u)
            if (pose.wipeAmount > 0.3f) rig.cloth(hand.x, hand.y, u)
        }
    }

    // --- head ------------------------------------------------------------------

    private fun head() {
        // Neck
        canvas.drawLine(0f, headCy + ry * 0.8f, 0f, shoulderY + u * 0.02f, rig.line(if (isAdult) blend(skin.midHex, skin.darkHex, 0.5f) else skin.darkHex, b * (if (isAdult) 0.22f else 0.24f)))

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

        if (style.hairStyle != HairStyle.BALD) {
            hairBall()
            skinWindow(skinFill)
        }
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
        val w = b * (0.098f + 0.022f * z)
        val y = headCy + ry * 0.26f
        if (z < -0.75f) return
        rig.oval(x, y, w, b * 0.135f, rig.line(skinInk, ink * 2f))
        rig.oval(x, y, w, b * 0.135f, rig.fill(skin.midHex))
        rig.oval(x, y + b * 0.01f, w * 0.55f, b * 0.078f, rig.fill(withAlpha(skin.darkHex, 220)))
        if (isGirl) {
            rig.oval(x, y + b * 0.165f, b * 0.022f, b * 0.040f, rig.line(blend(GOLD, INK, 0.55f), b * 0.044f))
            rig.oval(x, y + b * 0.165f, b * 0.022f, b * 0.040f, rig.line(GOLD, b * 0.026f))
        }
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

        val shaved = style.hairStyle == HairStyle.MOHAWK
        canvas.drawPath(p, rig.line(hairInk, ink * 2f))
        val extras = rig.edge
        extras.reset()
        when (style.hairStyle) {
            HairStyle.SPIKY -> tufts(extras, SPIKES, 0.30f, 0f)
            HairStyle.MESSY -> tufts(extras, TUFTS, 0.42f, 0.16f)
            HairStyle.SWEPT -> tufts(extras, WAVES, 0.46f, 0.06f)
            HairStyle.MOHAWK -> tufts(extras, MOHAWK, 0.40f, 0f)
            HairStyle.QUIFF -> tufts(extras, QUIFF, 0.34f, 0.02f)
            HairStyle.TOUSLED -> tufts(extras, TOUSLED, 0.26f, 0.08f)
            HairStyle.COMBED -> {
                mass(extras, COMBED)
                tufts(extras, COMBED_END, 0.30f, 0f)
            }
            HairStyle.FLOW -> tufts(extras, FLOW, 0.34f, 0.08f)
            HairStyle.SIDEBOB -> (sin(rig.faceYaw + 0.5f) * 0.16f).let { side ->
                // Higher next to the parting
                extras.addOval((side - 0.84f) * rx, headCy - ry * 1.24f, (side + 0.84f) * rx, headCy + ry * 0.2f, Path.Direction.CW)
            }
            HairStyle.PIXIE -> tufts(extras, PIXIE_ENDS, 0.36f, 0.10f)
            HairStyle.CURLY -> curls(extras, 1f)
            HairStyle.AFRO -> curls(extras, 1.13f)
            else -> Unit
        }
        // Outline everything first, then fill everything: the pieces melt into one silhouette.
        if (!extras.isEmpty && !shaved) canvas.drawPath(extras, rig.line(hairInk, ink * 2f))
        canvas.drawPath(p, if (shaved) rig.fill(blend(hair.shadowHex, skin.midHex, 0.62f)) else rig.fill(hairFill))
        if (!extras.isEmpty) {
            if (shaved) canvas.drawPath(extras, rig.line(hairInk, ink * 2f))
            canvas.drawPath(extras, rig.fill(hairFill))
        }

        when (style.hairStyle) {
            HairStyle.CURLY -> curlLines(1f)
            HairStyle.AFRO -> curlLines(1.13f)
            HairStyle.BUZZ, HairStyle.MOHAWK -> Unit
            else -> strands()
        }
        if (style.hairStyle != HairStyle.BUZZ && !shaved) shine()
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

    private fun mass(p: Path, spots: FloatArray) {
        for (i in spots.indices step 3) {
            val az = spots[i] * RAD + rig.faceYaw
            val el = spots[i + 1] * RAD
            p.addCircle(cos(el) * sin(az) * rx * 0.82f, headCy - sin(el) * ry * 0.88f, rx * spots[i + 2], Path.Direction.CW)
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

    /** A row of soft drops of light on both sides of the crown. */
    private fun shine() {
        val light = rig.fill(withAlpha(blend(hair.highlightHex, Color.WHITE, 0.22f), 135))
        for (i in SHINE.indices step 4) {
            canvas.save()
            canvas.translate(SHINE[i] * rx, headCy + SHINE[i + 1] * ry)
            canvas.rotate(SHINE[i + 3])
            canvas.drawOval(-b * 0.030f * SHINE[i + 2], -b * 0.046f * SHINE[i + 2], b * 0.030f * SHINE[i + 2], b * 0.046f * SHINE[i + 2], light)
            canvas.restore()
        }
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
        val wide = when (style.eyeShape) { EyeShape.BIG -> 1.20f; EyeShape.SPARKLING -> 1.12f; EyeShape.TALL -> 0.86f; else -> 1f }
        val high = when (style.eyeShape) { EyeShape.BIG, EyeShape.TALL -> 1.20f; EyeShape.SPARKLING -> 1.12f; else -> 1f }
        val look = CharacterRig.EyeLook(
            color = 0xFF2A1816.toInt(), iris = style.eyeColor.hex, rx = 0.098f * wide, ry = (if (isGirl) 0.130f else 0.116f) * high,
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
        rig.onFace(0f, faceY + b * 0.185f, rx * 0.93f) { rig.mouth(b, 0xFF542B27.toInt(), it, catMouth = false, lips = if (isGirl) style.lipstick.hex else 0) }
    }

    private fun beard(faceY: Float) {
        val tone = blend(hair.hex, hair.shadowHex, 0.45f)
        when (style.beard) {
            Beard.NONE -> Unit
            Beard.STUBBLE -> {
                // A shade of the skin along the whole jaw
                val shadow = blend(skin.midHex, hair.shadowHex, 0.17f)
                beardPatch(shadow, 1f) { across -> 0.60f - 0.34f * smooth((abs(across) - 0.30f) / 0.70f) }
            }
            Beard.MUSTACHE -> mustache(faceY, tone)
            Beard.GOATEE -> {
                // Only around the tip of the chin
                beardPatch(tone, 0.46f) { across -> 0.74f + 0.235f * smooth((abs(across) - 0.10f) / 0.36f) }
                mustache(faceY, tone)
            }
            Beard.HANDLEBAR -> handlebar(faceY, tone)
            Beard.CIRCLE -> {
                beardPatch(tone, 0.46f) { across -> 0.72f + 0.255f * smooth((abs(across) - 0.14f) / 0.32f) }
                rig.onFace(0f, faceY + b * 0.205f, rx * 0.97f) { rig.oval(0f, 0f, b * 0.145f, b * 0.085f, rig.line(withAlpha(tone, (it * 255).toInt()), b * 0.040f)) }
                mustache(faceY, tone)
            }
            Beard.LONG -> {
                beardPatch(tone, 1f) { across -> 0.66f - 0.56f * smooth((abs(across) - 0.30f) / 0.70f) }
                rig.onFace(0f, headCy, rx * 0.72f) {
                    val p = rig.path
                    p.reset()
                    p.moveTo(-b * 0.36f, ry * 0.80f)
                    p.cubicTo(-b * 0.34f, ry * 1.20f, -b * 0.16f, ry * 1.42f, 0f, ry * 1.52f)
                    p.cubicTo(b * 0.16f, ry * 1.42f, b * 0.34f, ry * 1.20f, b * 0.36f, ry * 0.80f)
                    p.close()
                    val a = (it * 255).toInt()
                    canvas.drawPath(p, rig.fill(withAlpha(tone, a)))
                    for (i in -1..1) canvas.drawLine(i * b * 0.13f, ry * 1.02f, i * b * 0.07f, ry * 1.28f, rig.line(withAlpha(hair.highlightHex, a / 3), ink))
                }
                mustache(faceY, tone)
            }
            Beard.FULL -> {
                // From ear to ear: low at the mouth, high at the ears
                beardPatch(tone, 1f) { across -> 0.66f - 0.56f * smooth((abs(across) - 0.30f) / 0.70f) }
                mustache(faceY, tone)
            }
        }
    }

    /** A big one with ends that turn up. */
    private fun handlebar(faceY: Float, tone: Int) = rig.onFace(0f, faceY + b * 0.135f, rx * 0.97f) {
        val p = rig.path
        p.reset()
        for (side in intArrayOf(1, -1)) {
            p.moveTo(0f, -b * 0.030f)
            p.cubicTo(side * b * 0.100f, -b * 0.060f, side * b * 0.150f, b * 0.040f, side * b * 0.215f, -b * 0.060f)
            p.cubicTo(side * b * 0.225f, b * 0.050f, side * b * 0.100f, b * 0.075f, 0f, b * 0.016f)
            p.close()
        }
        canvas.drawPath(p, rig.fill(withAlpha(tone, (it * 255).toInt())))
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

    // --- long hair ---------------------------------------------------------------

    private fun curtainBottom() = when (style.hairStyle) {
        HairStyle.LONG, HairStyle.BANGS, HairStyle.HALFUP, HairStyle.SPACEBUN -> shoulderY + (hipY - shoulderY) * 0.78f
        HairStyle.HALFWAVE -> shoulderY + (hipY - shoulderY) * 0.56f
        HairStyle.MIDWAVE -> shoulderY + (hipY - shoulderY) * 0.66f
        HairStyle.WAVY -> shoulderY + (hipY - shoulderY) * 0.50f
        HairStyle.MERMAID -> shoulderY + (hipY - shoulderY) * 1.05f
        HairStyle.MULLET -> shoulderY + (hipY - shoulderY) * 0.22f
        else -> headCy + ry * 1.10f
    }

    /** Distance of the hair from the axis of the head; k = 0 at the temples, 1 at the tips. */
    private fun curtainRadius(k: Float) = rx * when (style.hairStyle) {
        HairStyle.WAVY -> 1.09f + 0.10f * k + 0.045f * sin(k * 9f)
        HairStyle.MERMAID -> 1.09f + 0.08f * k + 0.055f * sin(k * 15f)
        HairStyle.MULLET -> 1.02f - 0.10f * k
        HairStyle.MIDWAVE -> 1.07f + 0.10f * k + 0.055f * sin(k * 11f)
        HairStyle.SIDEBOB -> 1.09f + 0.15f * sin(k * 2.4f) - 0.06f * k
        HairStyle.HALFWAVE -> 1.00f + 0.20f * k + 0.05f * sin(k * 12f)
        HairStyle.SPACEBUN -> 1.00f + 0.20f * sin(k * 2.2f)
        HairStyle.LONG, HairStyle.BANGS, HairStyle.HALFUP -> 1.07f + 0.05f * sin(k * 7f) - 0.05f * k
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
        if (hi - lo < 0.05f) return // no more than a line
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
            HairStyle.SPACEBUN -> for (side in intArrayOf(-1, 1)) {
                wisp(side * 96f, inFront)
                bun(side * 96f, 39f, 0.33f, inFront)
            }
            HairStyle.BRAIDS -> for (side in intArrayOf(-1, 1)) braid(side * 82f, inFront)
            HairStyle.PLAIT -> braid(180f, inFront)
            HairStyle.TAILS -> for (side in intArrayOf(-1, 1)) tail(side * 82f, inFront)
            HairStyle.HALFUP -> bun(180f, 60f, 0.34f, inFront)
            HairStyle.HALFWAVE -> bun(180f, 14f, 0.27f, inFront)
            HairStyle.LOWBUN -> bun(180f, -8f, 0.44f, inFront)
            else -> Unit
        }
    }

    /** Loose ends that stick out below a bun. */
    private fun wisp(azimuth: Float, inFront: Boolean) {
        val angle = rig.faceYaw + azimuth * RAD
        if (cos(angle) > 0f != inFront) return
        val out = sin(angle)
        val x = out * rx * 0.94f
        val y = headCy - ry * 0.44f
        val p = rig.path
        p.reset()
        p.moveTo(x, y - ry * 0.10f)
        p.quadTo(x + out * rx * 0.24f, y + ry * 0.02f, x + out * rx * 0.46f, y - ry * 0.04f)
        p.quadTo(x + out * rx * 0.28f, y + ry * 0.16f, x, y + ry * 0.12f)
        p.close()
        canvas.drawPath(p, rig.line(hairInk, ink * 2f))
        canvas.drawPath(p, rig.fill(hair.hex))
    }

    private fun bun(azimuth: Float, elevation: Float, size: Float, inFront: Boolean) {
        val az = azimuth * RAD + rig.faceYaw
        if (cos(az) > 0f != inFront) return
        val el = elevation * RAD
        val r = rx * size
        val x = cos(el) * sin(az) * rx * 1.26f
        val y = headCy - sin(el) * ry * 1.24f
        canvas.drawCircle(x, y, r, rig.line(hairInk, ink * 2f))
        canvas.drawCircle(x, y, r, rig.fill(RadialGradient(x - r * 0.3f, y - r * 0.4f, r * 1.6f, intArrayOf(hair.highlightHex, hair.hex, hair.shadowHex), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)))
        val swirl = rig.line(withAlpha(hair.shadowHex, 150), ink * 1.1f)
        canvas.drawArc(x - r * 0.62f, y - r * 0.62f, x + r * 0.62f, y + r * 0.62f, 200f, 220f, false, swirl)
        canvas.drawArc(x - r * 0.28f, y - r * 0.28f, x + r * 0.28f, y + r * 0.28f, 20f, 230f, false, swirl)
    }

    /** A bunch of loose hair, tied above the ear. */
    private fun tail(azimuth: Float, inFront: Boolean) {
        val angle = rig.faceYaw + azimuth * RAD
        if (cos(angle) > 0f != inFront) return
        val out = sin(angle)
        val x = out * rx * 1.10f
        val top = headCy - ry * 0.30f
        val endX = out * rx * 1.50f + sin(pose.walkCycle) * rx * 0.06f
        val endY = headCy + ry * 1.25f
        val w = rx * 0.34f
        val p = rig.path
        p.reset()
        p.moveTo(x, top - w * 0.30f)
        p.cubicTo(x + out * w * 1.3f - w * 0.9f, top - w * 0.3f, endX - w * 1.5f, headCy + ry * 0.60f, endX, endY)
        p.cubicTo(endX + w * 1.5f, headCy + ry * 0.60f, x + out * w * 1.3f + w * 0.9f, top - w * 0.3f, x, top - w * 0.30f)
        p.close()
        canvas.drawPath(p, rig.line(hairInk, ink * 2f))
        canvas.drawPath(p, rig.fill(hairFill))
        val s = rig.edge
        s.reset()
        s.moveTo(x + out * w * 0.2f, top + w * 0.4f)
        s.quadTo((x + endX) / 2f + out * w * 0.3f, headCy + ry * 0.4f, endX, endY - ry * 0.25f)
        canvas.drawPath(s, rig.line(withAlpha(hair.shadowHex, 140), ink))
        rig.oval(x, top, rx * 0.13f, ry * 0.14f, rig.line(INK, ink * 2f))
        rig.oval(x, top, rx * 0.13f, ry * 0.14f, rig.fill(SCRUNCHIE))
    }

    private fun braid(azimuth: Float, inFront: Boolean) {
        val angle = rig.faceYaw + azimuth * RAD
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
