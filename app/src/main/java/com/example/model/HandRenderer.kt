package com.example.model

import kotlin.math.sqrt

/**
 * The hands of the people. An empty one grows out of the arm like a soft drop with a small thumb. One
 * that holds something bends around it like a C: the palm behind it, the thumb and the fingers in front.
 */
internal class Hand(private val rig: CharacterRig, isRight: Boolean, arm: TaperedLimb, unit: Float) {
    private val u = unit * 1.12f
    val x = arm.x(1f)
    val y = arm.y(1f)
    private val wrist = arm.width(1f)
    private val side = if (isRight) 1f else -1f

    /** Direction of the lower arm. */
    val dx = arm.dirX(1f)
    val dy = arm.dirY(1f)

    /** -1..1: on which side of the hand the thumb is, so that it moves over while the arm turns. */
    private val thumb = run {
        // Towards the body and to where the person looks; upwards on an arm that points sideways
        val inward = -side * rig.cosY * 0.9f + rig.sinY * 0.9f
        ((-dy * inward - dx * (1f - kotlin.math.abs(dy))) * 1.5f).coerceIn(-1f, 1f)
    }

    // The hand itself turns a little away from the thumb
    private val handX: Float
    private val handY: Float

    init {
        val hx = dx + dy * BEND * thumb
        val hy = dy - dx * BEND * thumb
        val length = sqrt(hx * hx + hy * hy)
        handX = hx / length
        handY = hy / length
    }

    /** Shorter on an arm that points at the viewer. */
    private val long = (0.55f + 0.45f * arm.reach / (u * 0.24f)).coerceIn(0.62f, 1f)

    /** Where a ring sits on the empty hand. */
    val ringX = x + handX * u * 0.045f * long
    val ringY = y + handY * u * 0.045f * long

    private fun px(along: Float, across: Float) = x + (handX * along * long - handY * across) * u
    private fun py(along: Float, across: Float) = y + (handY * along * long + handX * across) * u

    private fun to(a1: Float, c1: Float, a2: Float, c2: Float, a3: Float, c3: Float) =
        rig.path.cubicTo(px(a1, c1), py(a1, c1), px(a2, c2), py(a2, c2), px(a3, c3), py(a3, c3))

    /** Drawn twice, first [outline] wider in ink and then in skin, together with the arm: so there is no seam. */
    fun open(color: Int, outline: Float) {
        val w = wrist * 0.5f / u
        val p = rig.path
        p.reset()
        p.moveTo(px(-0.13f, -w), py(-0.13f, -w))
        to(-0.06f, -w, -0.01f, -0.086f, 0.05f, -0.083f)
        to(0.115f, -0.080f, 0.155f, -0.045f, 0.155f, 0f)
        to(0.155f, 0.045f, 0.115f, 0.080f, 0.05f, 0.083f)
        to(-0.01f, 0.086f, -0.06f, w, -0.13f, w)
        p.close()
        if (outline > 0f) rig.canvas.drawPath(p, rig.line(color, outline * 2f))
        rig.canvas.drawPath(p, rig.fill(color))
        rig.canvas.drawLine(
            px(-0.03f, thumb * 0.035f), py(-0.03f, thumb * 0.035f), px(0.050f, thumb * 0.108f), py(0.050f, thumb * 0.108f),
            rig.line(color, u * 0.062f + outline * 2f)
        )
    }

    // --- holding ---------------------------------------------------------------

    /** -1..1: on which side of the thing the arm is. */
    val near = (-dx * arm.reach / (u * 0.05f)).coerceIn(-1f, 1f)

    /** Half of what the hand reaches around: of a cup only the handle, unless the arm is right behind it. */
    private fun half(prop: HeldProp) = u * when (prop) {
        HeldProp.TEA, HeldProp.COFFEE -> 0.120f - 0.075f * kotlin.math.abs(near)
        else -> prop.gripHalf
    }

    /** The palm, behind the thing that is held. */
    fun palm(prop: HeldProp, color: Int, outline: Float) {
        val half = half(prop)
        rig.oval(x + near * u * 0.02f, y + u * 0.02f, half + u * 0.035f, u * 0.095f, rig.line(color, outline * 2f + 0.01f))
        rig.oval(x + near * u * 0.02f, y + u * 0.02f, half + u * 0.035f, u * 0.095f, rig.fill(color))
    }

    /** Thumb and fingers, in front of it. */
    fun grip(prop: HeldProp, color: Int, ink: Int, outline: Float) {
        val half = half(prop)
        val near = if (near >= 0f) 1f else -1f
        fun finger(x0: Float, y0: Float, x1: Float, y1: Float, width: Float) =
            rig.limb(x + x0, y + y0 * u, x + x1, y + y1 * u, u * width, color, ink, outline)
        finger(-near * (half + u * 0.015f), -0.010f, -near * (half + u * 0.005f), 0.050f, 0.078f)
        finger(near * (half + u * 0.020f), 0.035f, near * (half - u * 0.045f), -0.040f, 0.066f)
    }

    /** Where a ring sits on the fingers that hold something. */
    fun gripRingX(prop: HeldProp) = x - near * (half(prop) + u * 0.010f)
    val gripRingY = y + u * 0.02f

    private companion object {
        const val BEND = 0.28f
    }
}

/** Half as wide as the thing is where the hand holds it. */
internal val HeldProp.gripHalf: Float
    get() = when (this) {
        HeldProp.NONE -> 0f
        HeldProp.TEA, HeldProp.COFFEE -> 0.120f
        HeldProp.MICROPHONE -> 0.050f
        HeldProp.FLOWERS -> 0.070f
        HeldProp.WATER -> 0.090f
        HeldProp.PAPER_CUP -> 0.098f
        HeldProp.CHOCOLATE, HeldProp.PILLS, HeldProp.PHONE -> 0.115f
        HeldProp.CLOCK -> 0.125f
    }
