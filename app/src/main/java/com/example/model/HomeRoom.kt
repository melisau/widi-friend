package com.example.model

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.example.model.CharacterRig.Companion.withAlpha
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** A place in the room where a character can sit. */
enum class Seat { NONE, SOFA, DESK }

/**
 * Where the furniture stands on a stage. It never moves, whatever the character does. A stage that
 * is too narrow for both pieces shows only the one that is in use.
 */
class RoomLayout(val width: Float, height: Float, transparent: Boolean) {
    /** Same size of the head as in the drawing of the characters. */
    val unit = min(width * 0.42f, height * 0.34f).coerceAtLeast(16f)
    val groundY = height * (if (transparent) 0.91f else 0.89f)
    val hasBoth = width >= unit * 4.2f
    private val margin = max(0f, width - unit * 4.5f) * 0.28f
    val sofaX = if (hasBoth) margin + unit * 1.32f else width * 0.5f
    val chairX = if (hasBoth) width - margin - unit * 1.24f else width * 0.5f - unit * 0.3f

    fun seatX(seat: Seat): Float = when (seat) {
        Seat.SOFA -> if (hasBoth) sofaX - unit * 0.45f else sofaX
        Seat.DESK -> chairX
        Seat.NONE -> width * 0.5f
    }

    fun shows(seat: Seat, used: Seat) = hasBoth || seat == used

    /** The same place as [PetPoseState.walkX]. */
    fun walkXOf(x: Float) = (x - width * 0.5f) / max(1f, width * 0.5f - unit * 1.1f)
}

/** One character at home: the furniture, the character in front of or on it, and its mood. */
object HomeScene {

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        species: PetSpecies,
        style: AvatarStyle?,
        pose: PetPoseState,
        mood: PetMood?,
        progress: Float,
        transparent: Boolean,
        furniture: Boolean = true
    ) {
        val layout = RoomLayout(width, height, transparent)
        val placed = place(pose, layout)
        val room = RoomPainter(canvas, layout)
        if (furniture) room.behind(pose.seat)
        Pet3DRenderer.drawPet(canvas, width, height, species, placed, transparent, style)
        if (pose.seat == Seat.DESK) room.desk(working = pose.typeAmount > 0.5f, phase = pose.busyPhase)
        if (pose.wipeAmount > 0.4f) glassShine(canvas, layout, placed)
        MoodEffects.drawMoodBadgeFor(canvas, width, height, placed, mood, progress)
    }

    /** Only the furniture that [used] does not need; that piece is drawn together with the character. */
    fun drawEmptyRoom(canvas: Canvas, width: Float, height: Float, transparent: Boolean, used: Seat) {
        val layout = RoomLayout(width, height, transparent)
        if (!layout.hasBoth) return
        val room = RoomPainter(canvas, layout)
        if (used != Seat.SOFA) room.sofa()
        if (used != Seat.DESK) {
            room.chair()
            room.desk()
        }
    }

    /** Only the piece of furniture that the character uses, with the character. */
    fun drawSeated(
        canvas: Canvas, width: Float, height: Float, species: PetSpecies, style: AvatarStyle?,
        pose: PetPoseState, mood: PetMood?, progress: Float
    ) {
        val room = RoomPainter(canvas, RoomLayout(width, height, true))
        if (pose.seat == Seat.SOFA) room.sofa() else room.chair()
        draw(canvas, width, height, species, style, pose, mood, progress, transparent = true, furniture = false)
    }

    private fun place(pose: PetPoseState, layout: RoomLayout): PetPoseState {
        if (pose.seat == Seat.NONE) return pose
        val target = layout.walkXOf(layout.seatX(pose.seat))
        return pose.copy(walkX = pose.walkX + (target - pose.walkX) * pose.seatPull)
    }

    /** The clean, shining track of the cloth on the inside of the screen. */
    internal fun glassShine(canvas: Canvas, layout: RoomLayout, pose: PetPoseState) {
        val u = layout.unit
        val cx = layout.width * 0.5f + pose.walkX * max(0f, layout.width * 0.5f - u * 1.1f)
        val cy = layout.groundY - u * 1.25f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val alpha = ((pose.wipeAmount - 0.4f) / 0.6f).coerceIn(0f, 1f)
        for (i in 0..2) {
            val r = u * (0.72f + i * 0.17f)
            paint.strokeWidth = u * (0.10f - i * 0.025f)
            paint.color = withAlpha(Color.WHITE, (alpha * (120 - i * 28)).toInt())
            canvas.drawArc(cx - r, cy - r * 0.85f, cx + r, cy + r * 0.85f, -152f + i * 7f, 124f - i * 14f, false, paint)
        }
        paint.style = Paint.Style.FILL
        for (i in 0..2) {
            val twinkle = 0.55f + 0.45f * sin(pose.busyPhase * 2f + i * 2.1f)
            val x = cx + u * (-0.86f + i * 0.86f)
            val y = cy - u * (if (i == 1) 0.92f else 0.52f)
            MoodEffects.drawFourStar(canvas, x, y, u * 0.17f * twinkle, withAlpha(Color.WHITE, (alpha * 245).toInt()), paint)
        }
    }
}

/** Small soft furniture in the style of the characters: outlined, with light from the top left. */
internal class RoomPainter(private val canvas: Canvas, private val room: RoomLayout) {
    private val u = room.unit
    private val ink = max(0.8f, u * 0.026f)
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    fun behind(used: Seat) {
        if (room.shows(Seat.SOFA, used)) sofa()
        if (room.shows(Seat.DESK, used)) {
            chair()
            if (used != Seat.DESK) desk()
        }
    }

    /** The blue sofa for two. The seat is [SEAT] units high. */
    fun sofa() = at(room.sofaX) {
        shadow(0f, 1.38f)
        for (x in floatArrayOf(-1.06f, 0.94f)) box(x, -0.13f, x + 0.12f, 0f, 0.03f, WOOD, WOOD_DARK, WOOD_INK)
        box(-1.14f, -1.12f, 1.14f, -0.20f, 0.24f, SOFA_LIGHT, SOFA, SOFA_INK)
        // Two back cushions and two seat cushions: a place for each
        for (side in floatArrayOf(-1f, 1f)) {
            val x = side * 0.50f
            box(x - 0.48f, -1.02f, x + 0.48f, -0.34f, 0.18f, CUSHION_LIGHT, SOFA_LIGHT, SOFA_INK)
        }
        box(-1.12f, -0.34f, 1.12f, -0.09f, 0.08f, SOFA, SOFA_DARK, SOFA_INK)
        for (side in floatArrayOf(-1f, 1f)) {
            val x = side * 0.50f
            box(x - 0.50f, -SEAT - 0.03f, x + 0.50f, -0.22f, 0.10f, CUSHION_LIGHT, SOFA, SOFA_INK)
        }
        for (side in floatArrayOf(-1f, 1f)) {
            val x = side * 1.13f
            box(x - 0.17f, -0.72f, x + 0.17f, -0.09f, 0.15f, SOFA_LIGHT, SOFA_DARK, SOFA_INK)
        }
    }

    fun chair() = at(room.chairX) {
        shadow(0.30f, 0.92f)
        for (x in floatArrayOf(-0.27f, 0.20f)) stick(x, -SEAT + 0.05f, x - 0.02f, -0.02f)
        stick(-0.33f, -SEAT, -0.43f, -1.12f)
        box(-0.52f, -1.20f, -0.36f, -0.62f, 0.07f, SOFA_LIGHT, SOFA, SOFA_INK)
        box(-0.36f, -SEAT, 0.29f, -SEAT + 0.12f, 0.06f, SOFA_LIGHT, SOFA_DARK, SOFA_INK)
    }

    /** The desk with the laptop; it stands in front of whoever sits on the chair. */
    fun desk(working: Boolean = false, phase: Float = 0f) = at(room.chairX) {
        stick(0.42f, -0.66f, 0.42f, -0.10f)
        stick(1.14f, -0.66f, 1.14f, -0.10f)
        stick(0.26f, -0.52f, 0.26f, -0.02f)
        stick(0.98f, -0.52f, 0.98f, -0.02f)
        box(0.62f, -0.52f, 0.98f, -0.34f, 0.03f, WOOD, WOOD_DARK, WOOD_INK)
        dot(0.80f, -0.43f, 0.025f, WOOD_INK)
        poly(WOOD_LIGHT, WOOD_INK, 0.18f, -0.56f, 1.04f, -0.56f, 1.22f, -0.71f, 0.36f, -0.71f)
        box(0.18f, -0.56f, 1.04f, -0.49f, 0.02f, WOOD, WOOD_DARK, WOOD_INK)
        // Laptop
        poly(0xFFDCE3EA.toInt(), METAL_INK, 0.34f, -0.585f, 0.68f, -0.585f, 0.82f, -0.685f, 0.48f, -0.685f)
        poly(0xFF8794A3.toInt(), 0, 0.42f, -0.61f, 0.64f, -0.61f, 0.73f, -0.665f, 0.51f, -0.665f)
        poly(0xFF39424E.toInt(), METAL_INK, 0.67f, -0.59f, 0.83f, -0.69f, 0.97f, -1.13f, 0.81f, -1.03f)
        poly(if (working) 0xFFBDF0FF.toInt() else 0xFF8FC9E8.toInt(), 0, 0.705f, -0.635f, 0.825f, -0.71f, 0.935f, -1.07f, 0.815f, -0.995f)
        val lines = paint.apply {
            shader = null
            style = Paint.Style.STROKE
            strokeWidth = u * 0.018f
            color = 0xFF3D7EA6.toInt()
        }
        for (i in 0..3) {
            val up = i * 0.075f
            val long = if (working && i == 0) 0.4f + 0.4f * sin(phase) else if (i % 2 == 0) 0.8f else 0.55f
            canvas.drawLine((0.735f + up * 0.31f) * u, (-0.70f - up) * u, (0.735f + up * 0.31f + 0.09f * long) * u, (-0.70f - up - 0.056f * long) * u, lines)
        }
        // Mug
        box(1.00f, -0.79f, 1.11f, -0.66f, 0.03f, 0xFFFFF3E0.toInt(), 0xFFFFC9A3.toInt(), WOOD_INK)
    }

    private inline fun at(x: Float, block: () -> Unit) {
        canvas.save()
        canvas.translate(x, room.groundY - u * 0.03f)
        block()
        canvas.restore()
    }

    private fun fill(color: Int) = paint.apply {
        shader = null
        style = Paint.Style.FILL
        this.color = color
    }

    private fun outline(color: Int) = paint.apply {
        shader = null
        style = Paint.Style.STROKE
        strokeWidth = ink
        this.color = color
    }

    private fun shadow(x: Float, half: Float) =
        canvas.drawOval((x - half) * u, -0.07f * u, (x + half) * u, 0.07f * u, fill(Color.argb(52, 40, 25, 50)))

    private fun dot(x: Float, y: Float, r: Float, color: Int) = canvas.drawCircle(x * u, y * u, r * u, fill(color))

    private fun box(l: Float, t: Float, r: Float, b: Float, radius: Float, top: Int, bottom: Int, line: Int) {
        val round = radius * u
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, t * u, 0f, b * u, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(l * u, t * u, r * u, b * u, round, round, paint)
        canvas.drawRoundRect(l * u, t * u, r * u, b * u, round, round, outline(line))
    }

    private fun stick(x0: Float, y0: Float, x1: Float, y1: Float) {
        val width = u * 0.07f
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width + ink * 1.6f
        paint.color = WOOD_INK
        canvas.drawLine(x0 * u, y0 * u, x1 * u, y1 * u, paint)
        paint.strokeWidth = width
        paint.color = WOOD
        canvas.drawLine(x0 * u, y0 * u, x1 * u, y1 * u, paint)
    }

    private fun poly(color: Int, line: Int, vararg points: Float) {
        path.reset()
        for (i in points.indices step 2) {
            if (i == 0) path.moveTo(points[0] * u, points[1] * u) else path.lineTo(points[i] * u, points[i + 1] * u)
        }
        path.close()
        canvas.drawPath(path, fill(color))
        if (line != 0) canvas.drawPath(path, outline(line))
    }

    companion object {
        /** Height of both seats, in head units. */
        const val SEAT = 0.42f

        private const val SOFA = 0xFF4F9BE0.toInt()
        private const val SOFA_LIGHT = 0xFF7DBBF0.toInt()
        private const val SOFA_DARK = 0xFF2F74B8.toInt()
        private const val CUSHION_LIGHT = 0xFFA6D4F8.toInt()
        private const val SOFA_INK = 0xFF24507D.toInt()
        private const val WOOD = 0xFFC98F5E.toInt()
        private const val WOOD_LIGHT = 0xFFE6B989.toInt()
        private const val WOOD_DARK = 0xFFA76E42.toInt()
        private const val WOOD_INK = 0xFF5E3A22.toInt()
        private const val METAL_INK = 0xFF2B333D.toInt()
    }
}
