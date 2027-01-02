package com.example.model

import android.graphics.Path
import kotlin.math.sqrt

/**
 * An arm or a leg from [x0], [y0] over the middle joint to the end, in one soft curve that gets
 * narrower from [wide] to [narrow]. Sleeves and trousers are [draw]n as longer or shorter parts of it.
 */
internal class TaperedLimb(
    private val rig: CharacterRig, private val x0: Float, private val y0: Float, joints: CharacterRig.ArmJoints,
    private val wide: Float, private val narrow: Float
) {
    private val x2 = x0 + joints.handX
    private val y2 = y0 + joints.handY

    // So that the curve passes through the joint
    private val x1 = 2f * (x0 + joints.elbowX) - (x0 + x2) / 2f
    private val y1 = 2f * (y0 + joints.elbowY) - (y0 + y2) / 2f

    fun x(t: Float) = (1 - t) * (1 - t) * x0 + 2 * t * (1 - t) * x1 + t * t * x2
    fun y(t: Float) = (1 - t) * (1 - t) * y0 + 2 * t * (1 - t) * y1 + t * t * y2
    fun width(t: Float) = wide + (narrow - wide) * t

    /** Direction of the curve at [t], of the length 1. */
    fun dirX(t: Float) = dir(t, true)
    fun dirY(t: Float) = dir(t, false)

    private fun dir(t: Float, isX: Boolean): Float {
        val dx = (1 - t) * (x1 - x0) + t * (x2 - x1)
        val dy = (1 - t) * (y1 - y0) + t * (y2 - y1)
        val length = sqrt(dx * dx + dy * dy)
        if (length < 0.001f) return if (isX) 0f else 1f
        return (if (isX) dx else dy) / length
    }

    /** Length of the lower half on the screen, which is short when it points at the viewer. */
    val reach = sqrt((x2 - x(0.5f)) * (x2 - x(0.5f)) + (y2 - y(0.5f)) * (y2 - y(0.5f)))

    /** The part up to [end], [extra] wider than the limb; [flare] is added at its end. */
    private fun outline(end: Float, extra: Float, flare: Float): Path {
        val p = rig.path
        p.reset()
        for (side in intArrayOf(1, -1)) for (k in 0..SEGMENTS) {
            val t = end * (if (side == 1) k else SEGMENTS - k) / SEGMENTS
            val half = side * (width(t) + extra + flare * t / end) / 2f
            val x = x(t) - dirY(t) * half
            val y = y(t) + dirX(t) * half
            if (p.isEmpty) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        p.addCircle(x0, y0, (wide + extra) / 2f, Path.Direction.CCW) // turns like the rest, or it would cut a hole
        return p
    }

    fun ink(end: Float, extra: Float, color: Int, inkWidth: Float, flare: Float = 0f) =
        rig.canvas.drawPath(outline(end, extra, flare), rig.line(color, inkWidth * 2f))

    fun fill(end: Float, extra: Float, color: Int, flare: Float = 0f) =
        rig.canvas.drawPath(outline(end, extra, flare), rig.fill(color))

    fun draw(end: Float, extra: Float, color: Int, ink: Int, inkWidth: Float, flare: Float = 0f) {
        ink(end, extra, ink, inkWidth, flare)
        fill(end, extra, color, flare)
    }

    /** A line across at [t]. */
    fun band(t: Float, extra: Float, color: Int, thick: Float) {
        val half = (width(t) + extra) / 2f
        val x = x(t)
        val y = y(t)
        rig.canvas.drawLine(x - dirY(t) * half, y + dirX(t) * half, x + dirY(t) * half, y - dirX(t) * half, rig.line(color, thick))
    }

    private companion object {
        const val SEGMENTS = 12
    }
}
