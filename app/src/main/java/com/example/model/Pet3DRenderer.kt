package com.example.model

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import com.example.model.CharacterRig.Companion.blend
import com.example.model.CharacterRig.Companion.smooth
import com.example.model.CharacterRig.Companion.withAlpha
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Continuous pose state for the pseudo-3D articulated plushie pet renderer.
 * Shared 1:1 between the in-app 60fps Jetpack Compose stage and the transparent home screen widget.
 */
data class PetPoseState(
    val yawDeg: Float = 0f,         // -180..180 (0 = front, +-90 = side profile, +-180 = back view w/ tail)
    val lookX: Float = 0f,          // -1..1 horizontal gaze
    val lookY: Float = 0f,          // -1..1 vertical gaze
    val walkX: Float = 0f,          // -1..1 horizontal position across a wide canvas/widget
    val walkCycle: Float = 0f,      // radians for stepping legs/arms/bob
    val wavePhase: Float = 0f,      // >0 waves right arm back and forth
    val waveStrength: Float = 0f,   // 0..1 raises right arm
    val kissAmount: Float = 0f,     // 0..1 puckered kiss lips + blush + arm blow kiss + hearts
    val angryAmount: Float = 0f,    // 0..1 furrowed brows + steam + stomp + anger cross
    val hugAmount: Float = 0f,      // 0..1 open/squeeze arms + warm rings
    val sparkleAmount: Float = 0f,  // 0..1 orbiting 4-point stars
    val visitAmount: Float = 0f,    // 0..1 peeking/bouncing pop-in rays
    val hopOffset: Float = 0f,      // 0..1 normalized jump height
    val squashX: Float = 1f,
    val squashY: Float = 1f,
    val tailWag: Float = 0f,        // radians
    val blinkAmount: Float = 0f,    // 0..1 eyelid closed
    val particleProgress: Float = 0f, // 0..1 timeline for floating hearts/steam/confetti
    val winkAmount: Float = 0f,     // 0..1 one eye closed with a half smile
    val sadAmount: Float = 0f,      // 0..1 corners of the mouth down, worried brows
    val hipsAmount: Float = 0f,     // 0..1 both hands on the hips
    val leanAmount: Float = 0f,     // -1..1 leaning against the left or right edge
    val lieAmount: Float = 0f,      // 0..1 lying down with the head to the left
    val prop: HeldProp = HeldProp.NONE,
    val propOnLeft: Boolean = false, // hand that holds the prop, as seen on screen
    val holdAmount: Float = 0f,     // 0..1 holding the prop out in front
    val sipAmount: Float = 0f,      // 0..1 lifting the prop to the mouth
    val seat: Seat = Seat.NONE,     // furniture that is used, see [HomeScene]
    val seatPull: Float = 0f,       // 0..1 way from walkX to the seat
    val sitAmount: Float = 0f,      // 0..1 sitting
    val typeAmount: Float = 0f,     // 0..1 hands on the keyboard
    val stretchAmount: Float = 0f,  // 0..1 both arms up, as after waking up
    val danceAmount: Float = 0f,    // 0..1 arms up in turn, swaying
    val singAmount: Float = 0f,     // 0..1 mouth open
    val wipeAmount: Float = 0f,     // 0..1 wiping the inside of the screen with a cloth
    val busyPhase: Float = 0f       // radians of typing, dancing or wiping
)

private data class SpeciesPalette(
    val bodyLight: Int,
    val bodyMid: Int,
    val bodyDark: Int,
    val bellyColor: Int,
    val earOuter: Int,
    val earInner: Int,
    val snoutColor: Int,
    val cheekColor: Int,
    val accessoryMain: Int,
    val accessoryAccent: Int,
    val tailTip: Int
)

private fun paletteFor(species: PetSpecies): SpeciesPalette = when (species) {
    PetSpecies.MOCHI, PetSpecies.GIRL, PetSpecies.BOY -> SpeciesPalette(
        bodyLight = Color.parseColor("#FFFDF9"),
        bodyMid = Color.parseColor("#FBEAD5"),
        bodyDark = Color.parseColor("#DEC2A3"),
        bellyColor = Color.parseColor("#FFFFFF"),
        earOuter = Color.parseColor("#F2D0B0"),
        earInner = Color.parseColor("#FFC4CE"),
        snoutColor = Color.parseColor("#FFF8EE"),
        cheekColor = Color.parseColor("#FF8FA3"),
        accessoryMain = Color.parseColor("#64B5F6"),
        accessoryAccent = Color.parseColor("#FFD166"),
        tailTip = Color.parseColor("#FFFBF4")
    )
    PetSpecies.PIP -> SpeciesPalette(
        bodyLight = Color.parseColor("#D9FAF0"),
        bodyMid = Color.parseColor("#88E2C8"),
        bodyDark = Color.parseColor("#47A88E"),
        bellyColor = Color.parseColor("#F5FFF9"),
        earOuter = Color.parseColor("#7CE0C3"),
        earInner = Color.parseColor("#FFB5C2"),
        snoutColor = Color.parseColor("#E8FFF7"),
        cheekColor = Color.parseColor("#FF85A1"),
        accessoryMain = Color.parseColor("#66BB6A"),
        accessoryAccent = Color.parseColor("#FFD166"),
        tailTip = Color.parseColor("#54BF9F")
    )
    PetSpecies.BOBA -> SpeciesPalette(
        bodyLight = Color.parseColor("#F5D3B3"),
        bodyMid = Color.parseColor("#CF9768"),
        bodyDark = Color.parseColor("#8C5A37"),
        bellyColor = Color.parseColor("#FAE8D4"),
        earOuter = Color.parseColor("#704228"),
        earInner = Color.parseColor("#D99B7A"),
        snoutColor = Color.parseColor("#FFF1E0"),
        cheekColor = Color.parseColor("#FF8A7A"),
        accessoryMain = Color.parseColor("#FF6B6B"),
        accessoryAccent = Color.parseColor("#FF8F8F"),
        tailTip = Color.parseColor("#704228")
    )
    PetSpecies.LULU -> SpeciesPalette(
        bodyLight = Color.parseColor("#F2E8FF"),
        bodyMid = Color.parseColor("#C7AEFA"),
        bodyDark = Color.parseColor("#8B69D4"),
        bellyColor = Color.parseColor("#FAF6FF"),
        earOuter = Color.parseColor("#9B7AE0"),
        earInner = Color.parseColor("#F5D0FF"),
        snoutColor = Color.parseColor("#FDF9FF"),
        cheekColor = Color.parseColor("#FF99C8"),
        accessoryMain = Color.parseColor("#FFD166"),
        accessoryAccent = Color.parseColor("#FFF3B0"),
        tailTip = Color.parseColor("#FFF8FF")
    )
}

object Pet3DRenderer {

    /**
     * Draws a character at any angle: people through [ChibiHumanRenderer], animals here. Supports the
     * full turn, walking across the width, waving, kisses, anger, hugs and sparkles.
     */
    fun drawPet(
        canvas: Canvas,
        width: Float,
        height: Float,
        species: PetSpecies,
        pose: PetPoseState,
        transparentMode: Boolean = false,
        avatarStyle: AvatarStyle? = null
    ) {
        if (species.isHuman) {
            ChibiHumanRenderer.drawHuman(
                canvas, width, height, species, avatarStyle ?: AvatarStyle.defaultFor(species), pose, transparentMode
            )
        } else {
            AnimalDrawing(CharacterRig(canvas, pose), species).draw(width, height, transparentMode)
        }
    }
}

private val PALETTES = PetSpecies.entries.associateWith { paletteFor(it) }

private class AnimalDrawing(private val rig: CharacterRig, private val species: PetSpecies) {
    private val canvas = rig.canvas
    private val pose = rig.pose
    private val pal = PALETTES.getValue(species)
    private val line = blend(pal.bodyDark, 0xFF3B2320.toInt(), 0.45f)
    private val dark = blend(pal.bodyMid, pal.bodyDark, 0.7f)
    private var u = 0f
    private var ink = 0f
    private var bodyCy = 0f
    private var headCy = 0f

    fun draw(width: Float, height: Float, transparentMode: Boolean) {
        u = min(width * 0.44f, height * 0.36f).coerceAtLeast(18f)
        ink = max(0.7f, u * 0.020f)
        val cx = width * 0.5f + pose.walkX.coerceIn(-1.6f, 1.6f) * max(0f, width * 0.5f - u * 1.15f)
        val groundY = height * (if (transparentMode) 0.88f else 0.86f)
        val feetY = groundY - pose.hopOffset * u * 0.52f
        bodyCy = -u * 0.42f - abs(sin(pose.walkCycle)) * u * 0.06f
        headCy = bodyCy - u * 0.58f

        rig.groundShadow(cx, groundY, u * 1.55f, transparentMode)
        rig.hugRing(cx, groundY - u * 0.8f, u)

        canvas.save()
        canvas.translate(cx, feetY)
        val length = -headCy + u * HEAD_RY
        rig.bed(length, u)
        canvas.save()
        rig.hideUnderBlanket(length, -bodyCy + u * 0.16f, u)
        rig.restingTransform(length, u)
        canvas.translate(0f, -u * RoomPainter.SEAT * pose.sitAmount)
        canvas.rotate(
            when {
                pose.angryAmount > 0.05f -> sin(pose.walkCycle * 3.5f) * 6f * pose.angryAmount
                pose.kissAmount > 0.05f -> 7f * pose.kissAmount * (if (rig.sinY >= 0f) 1f else -1f)
                pose.waveStrength > 0.05f -> -4f * pose.waveStrength
                else -> sin(pose.walkCycle) * 3.2f + sin(pose.busyPhase) * 7f * pose.danceAmount
            }
        )
        canvas.scale(pose.squashX, pose.squashY)

        val left = rig.armDirection(false)
        val right = rig.armDirection(true)
        val leftBehind = rig.sinY + left.z * 0.4f < -0.35f
        val rightBehind = -rig.sinY + right.z * 0.4f < -0.35f
        val rightOverFace = right.raised && right.z > 0.1f && !rightBehind
        val leftOverFace = left.raised && left.z > 0.1f && !leftBehind

        if (rig.cosY > 0f) tail()
        val leftFootOver = rig.cosY * 0.10f + rig.sinY * 0.23f > 0f
        val rightFootOver = rig.cosY * 0.10f - rig.sinY * 0.23f > 0f
        if (!leftFootOver) foot(-1f, rig.sinY < -0.3f)
        if (!rightFootOver) foot(1f, rig.sinY > 0.3f)
        if (leftBehind) arm(false, left)
        if (rightBehind) arm(true, right)
        rig.ball(0f, bodyCy, u * 0.46f, u * 0.42f, pal.bodyLight, pal.bodyMid, dark, line, ink)
        belly()
        if (leftFootOver) foot(-1f, false)
        if (rightFootOver) foot(1f, false)
        if (rig.cosY <= 0f) tail()
        neck()
        if (!leftBehind && !leftOverFace) arm(false, left)
        if (!rightBehind && !rightOverFace) arm(true, right)

        // Ears beside or behind the head go under it, the one turned to the viewer goes over it.
        val leftEarOver = rig.sinY > 0.35f
        val rightEarOver = rig.sinY < -0.35f
        if (!leftEarOver) ear(-1f)
        if (!rightEarOver) ear(1f)
        val muzzleBehind = cos(rig.faceYaw) < 0f
        if (muzzleBehind) muzzle()
        rig.ball(0f, headCy, HEAD_RX * u, HEAD_RY * u, pal.bodyLight, pal.bodyMid, dark, line, ink)
        if (leftEarOver) ear(-1f)
        if (rightEarOver) ear(1f)
        if (species == PetSpecies.PIP) daisy()
        if (!muzzleBehind) muzzle()
        face()
        if (leftOverFace) arm(false, left)
        if (rightOverFace) arm(true, right)
        canvas.restore()
        rig.blanket(length, -bodyCy + u * 0.16f, u, pal.bodyMid, line)
        canvas.restore()

        rig.effects(
            cx = cx,
            lipX = cx + sin(rig.faceYaw) * u * 0.6f,
            lipY = feetY + headCy + u * 0.2f,
            knockX = cx + rig.cosY * u * 0.38f + right.x * u * 0.36f,
            knockY = feetY + bodyCy - u * 0.12f + right.y * u * 0.36f,
            headCy = feetY + headCy,
            u = u
        )
    }

    private fun belly() {
        if (rig.cosY <= 0.03f) return
        val alpha = smooth(rig.cosY / 0.3f)
        rig.oval(rig.sinY * u * 0.36f, bodyCy + u * 0.06f, u * 0.27f * rig.cosY, u * 0.27f, rig.fill(withAlpha(pal.bellyColor, (alpha * 235).toInt())))
    }

    private fun foot(side: Float, far: Boolean) {
        val step = -sin(pose.walkCycle) * side
        val lift = max(0f, cos(pose.walkCycle) * side) * abs(sin(pose.walkCycle)) * u * 0.10f
        val x = side * rig.cosY * u * 0.23f + rig.sinY * (u * 0.06f + step * u * 0.20f + pose.sitAmount * u * 0.20f)
        val mid = if (far) blend(pal.bodyMid, pal.bodyDark, 0.35f) else pal.bodyMid
        rig.ball(x, -u * 0.10f - lift, u * (0.165f + 0.04f * abs(rig.sinY)), u * 0.12f, pal.bodyLight, mid, dark, line, ink)
    }

    private fun arm(isRight: Boolean, dir: CharacterRig.ArmDirection) {
        val side = if (isRight) 1f else -1f
        val far = -side * rig.sinY < -0.35f
        val x = side * rig.cosY * u * 0.38f
        val y = bodyCy - u * 0.12f
        val color = if (far) blend(pal.bodyMid, pal.bodyDark, 0.35f) else blend(pal.bodyMid, pal.bodyLight, 0.25f)
        val joints = rig.armJoints(isRight, dir, u * 0.25f)
        rig.bentLimb(x, y, joints, u * 0.20f, color, line, ink)
        if (rig.holds(isRight)) rig.heldProp(pose.prop, x + joints.handX * 1.25f, y + joints.handY * 1.25f, u * 0.92f)
        if (isRight && pose.wipeAmount > 0.3f) rig.cloth(x + joints.handX, y + joints.handY, u)
    }

    private fun neck() {
        if (species == PetSpecies.PIP) return
        val y = bodyCy - u * 0.25f
        val scarf = species == PetSpecies.BOBA
        val band = u * (if (scarf) 0.13f else 0.085f)
        rig.oval(0f, y, u * 0.40f, band, rig.line(blend(pal.accessoryMain, Color.BLACK, 0.45f), ink * 2f))
        rig.oval(0f, y, u * 0.40f, band, rig.fill(pal.accessoryMain))
        if (rig.cosY < -0.15f) return
        val x = rig.sinY * u * 0.36f
        if (scarf) {
            canvas.save()
            canvas.translate(x + u * 0.08f * rig.cosY, y + u * 0.08f)
            canvas.rotate(sin(pose.tailWag) * 6f - 8f)
            val w = u * (0.05f + 0.035f * abs(rig.cosY))
            canvas.drawRoundRect(-w, 0f, w, u * 0.26f, w * 0.6f, w * 0.6f, rig.line(blend(pal.accessoryMain, Color.BLACK, 0.45f), ink * 2f))
            canvas.drawRoundRect(-w, 0f, w, u * 0.26f, w * 0.6f, w * 0.6f, rig.fill(pal.accessoryMain))
            canvas.drawLine(-w * 0.7f, u * 0.19f, w * 0.7f, u * 0.19f, rig.line(pal.accessoryAccent, u * 0.03f))
            canvas.restore()
        } else if (species == PetSpecies.LULU) {
            rig.star(x, y + u * 0.11f, u * 0.13f, blend(pal.accessoryMain, Color.BLACK, 0.40f))
            rig.star(x, y + u * 0.11f, u * 0.105f, pal.accessoryMain)
        } else {
            canvas.drawCircle(x, y + u * 0.10f, u * 0.08f, rig.line(blend(pal.accessoryAccent, Color.BLACK, 0.5f), ink * 2f))
            canvas.drawCircle(x, y + u * 0.10f, u * 0.08f, rig.fill(pal.accessoryAccent))
            canvas.drawCircle(x - u * 0.025f, y + u * 0.075f, u * 0.022f, rig.fill(Color.WHITE))
        }
    }

    private fun ear(side: Float) {
        val lean = side * rig.cosY
        val flat = 0.55f + 0.45f * abs(rig.cosY) // ears are flat: narrower from the side
        val inner = smooth((rig.cosY + 0.1f) / 0.4f)
        val innerColor = withAlpha(pal.earInner, (inner * 240).toInt())
        canvas.save()
        canvas.translate(lean * HEAD_RX * u * 0.62f - rig.sinY * u * 0.03f, headCy - HEAD_RY * u * 0.72f)
        when (species) {
            PetSpecies.MOCHI -> {
                canvas.rotate(lean * 17f + sin(pose.tailWag) * 2f)
                rig.ball(0f, -u * 0.18f, u * 0.18f * flat, u * 0.38f, pal.bodyLight, pal.earOuter, dark, line, ink)
                rig.oval(rig.sinY * u * 0.03f, -u * 0.18f, u * 0.10f * flat * inner, u * 0.27f, rig.fill(innerColor))
            }
            PetSpecies.PIP ->
                rig.ball(lean * u * 0.02f, -u * 0.03f, u * 0.19f, u * 0.18f, pal.bodyLight, pal.earOuter, dark, line, ink)
            PetSpecies.BOBA -> {
                canvas.rotate(lean * 12f)
                rig.ball(lean * u * 0.05f, -u * 0.05f, u * 0.19f * flat, u * 0.19f, blend(pal.earOuter, pal.earInner, 0.35f), pal.earOuter, 0xFF4E2B18.toInt(), line, ink)
                rig.oval(lean * u * 0.05f + rig.sinY * u * 0.03f, -u * 0.04f, u * 0.105f * flat * inner, u * 0.105f, rig.fill(innerColor))
            }
            PetSpecies.LULU -> {
                canvas.rotate(lean * 20f)
                triangleEar(u * 0.23f * flat, u * 0.46f, u * 0.12f)
                canvas.drawPath(rig.path, rig.line(line, ink * 2f))
                canvas.drawPath(rig.path, rig.fill(LinearGradient(0f, -u * 0.46f, 0f, u * 0.12f, pal.earOuter, pal.bodyMid, Shader.TileMode.CLAMP)))
                if (inner > 0.05f) {
                    triangleEar(u * 0.12f * flat * inner, u * 0.30f, u * 0.06f)
                    canvas.drawPath(rig.path, rig.fill(innerColor))
                }
            }
            PetSpecies.GIRL, PetSpecies.BOY -> Unit
        }
        canvas.restore()
    }

    private fun triangleEar(half: Float, up: Float, down: Float) {
        val p = rig.path
        p.reset()
        p.moveTo(-half, down)
        p.quadTo(-half * 0.75f, -up * 0.55f, -half * 0.12f, -up * 0.96f)
        p.quadTo(0f, -up * 1.04f, half * 0.12f, -up * 0.96f)
        p.quadTo(half * 0.75f, -up * 0.55f, half, down)
        p.close()
    }

    private fun tail() {
        if (pose.lieAmount > 0.5f && rig.sinY > 0.5f) return // lying on it
        canvas.save()
        canvas.translate(-rig.sinY * u * 0.42f, bodyCy + u * 0.14f)
        val wag = sin(pose.tailWag)
        when (species) {
            PetSpecies.MOCHI -> rig.ball(wag * u * 0.03f, 0f, u * 0.15f, u * 0.15f, Color.WHITE, pal.tailTip, pal.bodyMid, line, ink)
            PetSpecies.BOBA -> rig.ball(wag * u * 0.02f, 0f, u * 0.12f, u * 0.12f, pal.bodyMid, pal.tailTip, 0xFF4E2B18.toInt(), line, ink)
            PetSpecies.PIP -> rig.ball(0f, 0f, u * 0.08f, u * 0.08f, pal.bodyLight, pal.tailTip, dark, line, ink)
            PetSpecies.LULU -> {
                canvas.rotate(-rig.sinY * 52f + wag * 14f)
                val p = rig.path
                p.reset()
                p.moveTo(0f, u * 0.10f)
                p.cubicTo(-u * 0.32f, u * 0.02f, -u * 0.30f, -u * 0.46f, 0f, -u * 0.62f)
                p.cubicTo(u * 0.30f, -u * 0.46f, u * 0.32f, u * 0.02f, 0f, u * 0.10f)
                p.close()
                canvas.drawPath(p, rig.line(line, ink * 2f))
                canvas.drawPath(p, rig.fill(LinearGradient(0f, -u * 0.62f, 0f, u * 0.10f, intArrayOf(pal.tailTip, pal.tailTip, pal.bodyMid, dark), floatArrayOf(0f, 0.26f, 0.42f, 1f), Shader.TileMode.CLAMP)))
            }
            PetSpecies.GIRL, PetSpecies.BOY -> Unit
        }
        canvas.restore()
    }

    private fun daisy() {
        canvas.save()
        canvas.translate(0f, headCy - HEAD_RY * u * 0.97f)
        canvas.rotate(sin(pose.tailWag * 0.7f) * 10f)
        canvas.drawLine(0f, u * 0.03f, 0f, -u * 0.18f, rig.line(0xFF43A047.toInt(), u * 0.05f))
        val edge = 0xFFB9C4CC.toInt()
        for (pass in 0..1) {
            for (i in 0 until 5) {
                val a = i / 5f * CharacterRig.TURN + rig.yaw
                val x = cos(a) * u * 0.10f
                val y = -u * 0.24f + sin(a) * u * 0.10f
                canvas.drawCircle(x, y, u * 0.072f, if (pass == 0) rig.line(edge, ink * 2f) else rig.fill(Color.WHITE))
            }
        }
        canvas.drawCircle(0f, -u * 0.24f, u * 0.066f, rig.fill(0xFFFFD166.toInt()))
        canvas.restore()
    }

    /** The snout stands out from the head, so it shapes the side profile. */
    private fun muzzle() {
        if (species == PetSpecies.PIP) return
        val s = sin(rig.faceYaw + pose.lookX * 0.16f)
        val z = cos(rig.faceYaw + pose.lookX * 0.16f)
        if (z < -0.45f) return
        val x = s * u * 0.47f
        val y = headCy + u * 0.18f + pose.lookY * u * 0.05f
        val w = u * (0.13f + 0.06f * abs(z))
        val color = if (species == PetSpecies.LULU) pal.bellyColor else pal.snoutColor
        val outline = smooth((abs(s) - 0.55f) / 0.3f)
        if (outline > 0f) rig.oval(x, y, w, u * 0.115f, rig.line(withAlpha(line, (outline * 255).toInt()), ink * 2f))
        rig.oval(x, y, w, u * 0.115f, rig.fill(color))
    }

    private fun face() {
        val y = headCy + pose.lookY * u * 0.06f
        val blush = if (pose.angryAmount > 0.3f) 0xFFFF5C5C.toInt() else pal.cheekColor
        val look = CharacterRig.EyeLook(0xFF2B1F36.toInt(), 0xFF5B4470.toInt(), 0.088f, 0.112f, lashes = false, brow = 0x003B1B24)
        for (side in intArrayOf(-1, 1)) {
            rig.onFace(side * 0.66f, y + u * 0.15f, u * HEAD_RX * 0.95f) { rig.cheek(u, blush, it) }
            rig.onFace(side * 0.43f, y + u * 0.01f, u * HEAD_RX * 0.97f) { rig.eye(u, side < 0, look, it) }
        }
        val out = if (species == PetSpecies.PIP) 0.95f else 1.04f // on top of the snout
        if (species != PetSpecies.PIP) {
            rig.onFace(0f, y + u * 0.12f, u * HEAD_RX * out) {
                rig.oval(0f, 0f, u * 0.055f, u * 0.036f, rig.fill(withAlpha(0xFF3D2B3D.toInt(), (it * 255).toInt())))
            }
        }
        rig.onFace(0f, y + u * 0.20f, u * HEAD_RX * (out - 0.03f)) {
            rig.mouth(u, 0xFF3D2B3D.toInt(), it, catMouth = species != PetSpecies.PIP)
        }
    }

    private companion object {
        const val HEAD_RX = 0.58f
        const val HEAD_RY = 0.51f
    }
}
