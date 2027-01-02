package com.example.model

import android.graphics.Color
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.model.CharacterRig.Companion.RAD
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

/** Colours and proportions of one animal; what only one of them has is drawn by its own function. */
private class AnimalLook(
    val light: Int,
    val mid: Int,
    val dark: Int,
    val line: Int,
    val belly: Int,
    val muzzle: Int,
    val ear: Int = mid,
    val earInner: Int = 0xFFF6B0AC.toInt(),
    val pads: Int = 0xFFF6AFAA.toInt(),
    val limb: Int = mid,
    val paw: Int = limb,
    val cheek: Int = 0xFFFF8E92.toInt(),
    val nose: Int = 0xFF5A3327.toInt(),
    val headX: Float = 0.60f,
    val headY: Float = 0.50f,
    val tufts: Boolean = false,
    val crownTuft: Boolean = false
)

private fun lookOf(species: PetSpecies): AnimalLook = when (species) {
    PetSpecies.PIP -> AnimalLook(
        light = 0xFFB4E08F.toInt(), mid = 0xFF92CF75.toInt(), dark = 0xFF6FB35C.toInt(), line = 0xFF2F6540.toInt(),
        belly = 0xFFDDF0AE.toInt(), muzzle = 0xFFDDF0AE.toInt(), headX = 0.64f, headY = 0.44f
    )
    PetSpecies.BOBA -> AnimalLook(
        light = 0xFFE0AC74.toInt(), mid = 0xFFCD935A.toInt(), dark = 0xFFB17642.toInt(), line = 0xFF693C24.toInt(),
        belly = 0xFFE9C08F.toInt(), muzzle = 0xFFF0CB9D.toInt(), earInner = 0xFF9C6240.toInt(), pads = 0xFFF0CB9D.toInt(),
        tufts = true, crownTuft = true
    )
    PetSpecies.LULU -> AnimalLook(
        light = 0xFFD0BDEF.toInt(), mid = 0xFFB59DDD.toInt(), dark = 0xFF957AC6.toInt(), line = 0xFF58427F.toInt(),
        belly = 0xFFEBE0F9.toInt(), muzzle = 0xFFEEE5FB.toInt(), earInner = 0xFFF1E8FC.toInt(), limb = 0xFFA78DD3.toInt(),
        cheek = 0xFFFF9DB8.toInt(), tufts = true
    )
    PetSpecies.MILO -> AnimalLook(
        light = 0xFFFFCD89.toInt(), mid = 0xFFF7B665.toInt(), dark = 0xFFE29A4A.toInt(), line = 0xFF7A4526.toInt(),
        belly = 0xFFFFF1DB.toInt(), muzzle = 0xFFFFF1DB.toInt(), paw = 0xFFFFF1DB.toInt(), nose = 0xFFE8837F.toInt(), headX = 0.61f
    )
    PetSpecies.PANKO -> AnimalLook(
        light = 0xFFFFE2B4.toInt(), mid = 0xFFF5CD92.toInt(), dark = 0xFFDDAA6A.toInt(), line = 0xFF7A4A2C.toInt(),
        belly = 0xFFFFF3DF.toInt(), muzzle = 0xFFFFF3DF.toInt(), ear = 0xFFD89E5D.toInt(), paw = 0xFFFFF3DF.toInt(),
        headX = 0.57f, tufts = true, crownTuft = true
    )
    PetSpecies.POMI -> AnimalLook(
        light = Color.WHITE, mid = 0xFFFAF8F7.toInt(), dark = 0xFFDEDAE0.toInt(), line = 0xFF2F2C35.toInt(),
        belly = Color.WHITE, muzzle = Color.WHITE, ear = PANDA_BLACK, earInner = 0xFF5D5A66.toInt(), pads = 0xFFC09A92.toInt(),
        limb = PANDA_BLACK, nose = 0xFF2F2C35.toInt()
    )
    PetSpecies.MOCHI, PetSpecies.GIRL, PetSpecies.BOY -> AnimalLook(
        light = 0xFFFFEBC9.toInt(), mid = 0xFFFBDDB0.toInt(), dark = 0xFFE7BE88.toInt(), line = 0xFF7B4C36.toInt(),
        belly = 0xFFFFF7E9.toInt(), muzzle = 0xFFFFF7E9.toInt(), paw = 0xFFFFF1DC.toInt(), tufts = true, crownTuft = true
    )
}

private const val PANDA_BLACK = 0xFF4A4752.toInt()
private val LOOKS = PetSpecies.entries.associateWith { lookOf(it) }

/**
 * Draws the animals. Markings such as the belly, eye patches and stripes are laid onto the round
 * body by [patch], so that they slide around it during a turn.
 */
internal class AnimalDrawing(canvas: android.graphics.Canvas, given: PetPoseState, private val species: PetSpecies) {
    /** 0..1: how much of its own thing (bubble tea, bamboo) the animal shows; only with a free left hand. */
    private val treat: Float = if (given.prop != HeldProp.NONE || (species != PetSpecies.BOBA && species != PetSpecies.POMI)) 0f else {
        val busy = maxOf(
            maxOf(given.hugAmount, given.typeAmount, given.stretchAmount, given.danceAmount),
            maxOf(given.hipsAmount, given.angryAmount, given.lieAmount, given.wipeAmount),
            maxOf(given.sadAmount, abs(given.leanAmount))
        )
        smooth(1f - busy * 2f)
    }
    private val pose = if (treat > 0f) given.copy(prop = HeldProp.TEA, propOnLeft = true, holdAmount = treat) else given
    private val rig = CharacterRig(canvas, pose)
    private val canvas = rig.canvas
    private val look = LOOKS.getValue(species)
    private val line = look.line
    private val shape = Path()
    private val headYaw = rig.faceYaw + pose.lookX * 0.16f
    private val awake = pose.blinkAmount < 0.6f || pose.lieAmount < 0.3f
    private val sole = smooth(rig.cosY / 0.4f) * (1f - smooth(abs(sin(pose.walkCycle)) / 0.5f))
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
        headCy = bodyCy - u * (if (species == PetSpecies.PIP) 0.56f else 0.62f)

        rig.groundShadow(cx, groundY, u * 1.55f, transparentMode)
        rig.hugRing(cx, groundY - u * 0.8f, u)

        canvas.save()
        canvas.translate(cx, feetY)
        val length = -headCy + u * look.headY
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
        knot(behind = true)
        val leftFootOver = rig.cosY * 0.10f + rig.sinY * 0.23f > 0f
        val rightFootOver = rig.cosY * 0.10f - rig.sinY * 0.23f > 0f
        if (!leftFootOver) foot(-1f, rig.sinY < -0.3f)
        if (!rightFootOver) foot(1f, rig.sinY > 0.3f)
        if (leftBehind) arm(false, left)
        if (rightBehind) arm(true, right)
        body()
        if (leftFootOver) foot(-1f, false)
        if (rightFootOver) foot(1f, false)
        if (rig.cosY <= 0f) tail()
        neck()
        knot(behind = false)
        if (!leftBehind && !leftOverFace) arm(false, left)
        if (!rightBehind && !rightOverFace) arm(true, right)

        // Ears beside or behind the head go under it, the one turned to the viewer goes over it.
        val floppy = species == PetSpecies.PANKO
        val edge = if (floppy) -0.35f else 0.35f
        val leftEarOver = rig.sinY > edge
        val rightEarOver = rig.sinY < -edge
        if (!leftEarOver) ear(-1f)
        if (!rightEarOver) ear(1f)
        val muzzleBehind = cos(rig.faceYaw) < 0f
        if (muzzleBehind) muzzle()
        head()
        if (leftEarOver) ear(-1f)
        if (rightEarOver) ear(1f)
        onTop()
        if (!muzzleBehind) muzzle()
        face()
        if (leftOverFace) arm(false, left)
        if (rightOverFace) arm(true, right)
        canvas.restore()
        rig.blanket(length, -bodyCy + u * 0.16f, u, look.paw, line)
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

    // --- markings on round shapes ----------------------------------------------

    private fun headHalf(y: Float) = look.headX * u * headWidth(y / (look.headY * u))

    /** A pear: narrow shoulders, round bottom. */
    private fun bodyHalf(y: Float): Float {
        val t = (y / (BODY_Y * u)).coerceIn(-1f, 1f)
        return BODY_X * u * headWidth(t) * (0.83f + 0.17f * t)
    }

    /**
     * An oval marking around [azimuth] (0 = front, PI = back) and height [y] in units from the middle,
     * [wide] radians and [high] units to each side. [taper] above 0 makes the lower end wider, [skew] tilts it.
     */
    private fun patch(onHead: Boolean, azimuth: Float, y: Float, wide: Float, high: Float, color: Int, taper: Float = 0f, skew: Float = 0f) {
        var middle = azimuth + (if (onHead) headYaw else rig.yaw)
        while (middle > PI) middle -= CharacterRig.TURN
        while (middle < -PI) middle += CharacterRig.TURN
        if (cos(middle) < 0f && abs(middle) - wide * (1f + abs(taper)) - abs(skew) > HALF) return
        shape.reset()
        for (i in 0 until PATCH_POINTS) {
            val a = i * CharacterRig.TURN / PATCH_POINTS
            val down = sin(a)
            val turn = (middle + cos(a) * wide * (1f + taper * down) + skew * down).coerceIn(-HALF, HALF)
            val h = (y + high * down) * u
            val half = if (onHead) headHalf(h) else bodyHalf(h)
            val px = half * sin(turn)
            val limit = (if (onHead) look.headY else BODY_Y) * u
            val py = (if (onHead) headCy else bodyCy) + h.coerceIn(-limit, limit)
            if (i == 0) shape.moveTo(px, py) else shape.lineTo(px, py)
        }
        shape.close()
        canvas.drawPath(shape, rig.fill(color))
    }

    private fun round(cy: Float, high: Float, half: (Float) -> Float): Path {
        shape.reset()
        for (i in 0..ROUND_POINTS * 2) {
            val down = i <= ROUND_POINTS
            val k = (if (down) i else ROUND_POINTS * 2 - i) / ROUND_POINTS.toFloat()
            val y = -cos(k * PI.toFloat()) * high
            val x = half(y) * (if (down) 1f else -1f)
            if (i == 0) shape.moveTo(x, cy + y) else shape.lineTo(x, cy + y)
        }
        shape.close()
        return shape
    }

    private fun shaded(cy: Float, radius: Float) = rig.fill(
        RadialGradient(
            -radius * 0.25f, cy - radius * 0.45f, radius * 1.75f,
            intArrayOf(look.light, look.mid, look.dark), SHADE_STOPS, Shader.TileMode.CLAMP
        )
    )

    /** Outline and filling of [shape]. */
    private fun inked(color: Int, outline: Int = line) {
        canvas.drawPath(shape, rig.line(outline, ink * 2f))
        canvas.drawPath(shape, rig.fill(color))
    }

    private fun flatBall(x: Float, y: Float, rx: Float, ry: Float, color: Int, outline: Int = line) {
        rig.oval(x, y, rx, ry, rig.line(outline, ink * 2f))
        rig.oval(x, y, rx, ry, rig.fill(color))
    }

    // --- body --------------------------------------------------------------------

    private fun body() {
        round(bodyCy, BODY_Y * u, ::bodyHalf)
        canvas.drawPath(shape, rig.line(line, ink * 2f))
        canvas.drawPath(shape, shaded(bodyCy, BODY_X * u))
        when (species) {
            PetSpecies.POMI -> {
                // Black shoulders all the way round, white belly and back below
                val cut = bodyCy - u * 0.02f
                canvas.save()
                canvas.clipRect(-u, bodyCy - u, u, cut)
                canvas.drawPath(round(bodyCy, BODY_Y * u, ::bodyHalf), rig.fill(PANDA_BLACK))
                canvas.restore()
                rig.oval(0f, cut, bodyHalf(cut - bodyCy), u * 0.05f, rig.fill(PANDA_BLACK))
                patch(false, 0f, 0.13f, 0.85f, 0.24f, look.belly)
            }
            PetSpecies.MILO -> {
                for (y in floatArrayOf(-0.08f, 0.06f, 0.20f)) for (side in intArrayOf(-1, 1)) {
                    patch(false, side * 1.35f, y, 0.30f, 0.032f, MILO_STRIPE)
                    patch(false, PI.toFloat() + side * 0.32f, y - 0.05f, 0.30f, 0.032f, MILO_STRIPE)
                }
                patch(false, 0f, 0.08f, 0.62f, 0.30f, look.belly, taper = 0.12f)
            }
            PetSpecies.LULU -> {
                patch(false, 0f, 0.08f, 0.78f, 0.31f, look.belly)
                // Soft feathers on the chest
                val chest = withAlpha(look.dark, (smooth(rig.cosY / 0.5f) * 150).toInt())
                for (row in 0..1) for (i in -1 + row..1) {
                    val x = rig.sinY * u * 0.36f + (i - row * 0.5f) * u * 0.13f * rig.cosY
                    val y = bodyCy + u * (0.04f + row * 0.10f)
                    canvas.drawArc(x - u * 0.045f, y - u * 0.05f, x + u * 0.045f, y + u * 0.03f, 20f, 140f, false, rig.line(chest, u * 0.018f))
                }
            }
            else -> patch(false, 0f, 0.07f, 0.68f, 0.31f, look.belly, taper = 0.12f)
        }
    }

    private fun foot(side: Float, far: Boolean) {
        val step = -sin(pose.walkCycle) * side
        val lift = max(0f, cos(pose.walkCycle) * side) * abs(sin(pose.walkCycle)) * u * 0.10f
        val x = side * rig.cosY * u * 0.29f + rig.sinY * (u * 0.08f + step * u * 0.20f + pose.sitAmount * u * 0.20f)
        fun tone(color: Int) = if (far) blend(color, look.dark, 0.35f) else color
        when (species) {
            PetSpecies.PIP -> {
                // A folded frog leg and a webbed foot
                flatBall(x + side * rig.cosY * u * 0.10f - rig.sinY * u * 0.05f, -u * 0.20f - lift, u * 0.15f, u * 0.17f, tone(look.mid))
                val toes = x + side * rig.cosY * u * 0.07f + rig.sinY * u * 0.10f
                for (pass in 0..1) for (i in -1..1) {
                    val tx = toes + i * u * 0.095f + rig.sinY * u * 0.05f
                    val ty = -u * (if (i == 0) 0.025f else 0.045f) - lift
                    canvas.drawLine(toes, -u * 0.10f - lift, tx, ty, rig.line(if (pass == 0) line else tone(look.light), u * 0.075f + (if (pass == 0) ink * 2f else 0f)))
                }
            }
            PetSpecies.LULU -> {
                val fx = x - side * rig.cosY * u * 0.10f
                for (pass in 0..1) {
                    val brush = rig.line(if (pass == 0) 0xFF8E5426.toInt() else tone(0xFFF5A94F.toInt()), u * 0.06f + (if (pass == 0) ink * 2f else 0f))
                    for (i in -1..1) canvas.drawLine(fx, -u * 0.08f - lift, fx + i * u * 0.085f + rig.sinY * u * 0.07f, -u * (if (i == 0) 0.005f else 0.02f) - lift, brush)
                }
            }
            PetSpecies.PANKO -> {
                flatBall(x, -u * 0.095f - lift, u * (0.17f + 0.04f * abs(rig.sinY)), u * 0.11f, tone(look.paw))
                val toe = rig.line(withAlpha(line, (255 * (1f - smooth(-rig.cosY / 0.3f))).toInt()), ink * 1.2f)
                for (i in intArrayOf(-1, 1)) canvas.drawLine(x + rig.sinY * u * 0.08f + i * u * 0.045f, -u * 0.07f - lift, x + rig.sinY * u * 0.08f + i * u * 0.045f, -u * 0.015f - lift, toe)
            }
            else -> {
                // Sitting with the soles to the viewer
                val ry = u * (0.125f + 0.055f * sole)
                val y = -ry + u * 0.01f - lift
                flatBall(x, y, u * (0.165f + 0.045f * abs(rig.sinY)), ry, tone(if (species == PetSpecies.POMI) look.limb else look.light))
                if (sole > 0.05f) {
                    val px = x + rig.sinY * u * 0.07f
                    val pad = rig.fill(withAlpha(look.pads, (sole * 255).toInt()))
                    rig.oval(px, y + u * 0.045f, u * 0.080f * rig.cosY, u * 0.068f * sole, pad)
                    for (i in -1..1) rig.oval(px + i * u * 0.072f * rig.cosY, y - u * (if (i == 0) 0.092f else 0.062f) * sole, u * 0.029f * rig.cosY, u * 0.032f * sole, pad)
                }
            }
        }
    }

    private fun arm(isRight: Boolean, dir: CharacterRig.ArmDirection) {
        val side = if (isRight) 1f else -1f
        val far = -side * rig.sinY < -0.35f
        val x = side * rig.cosY * u * 0.36f
        val y = bodyCy - u * 0.12f
        val color = if (far) blend(look.limb, look.dark, 0.35f) else blend(look.limb, look.light, if (species == PetSpecies.POMI) 0f else 0.25f)
        val joints = rig.armJoints(isRight, dir, u * 0.27f)
        val handX = x + joints.handX
        val handY = y + joints.handY
        if (species == PetSpecies.LULU) wing(x, y, joints, color)
        else {
            val frog = species == PetSpecies.PIP
            val width = u * (if (frog) 0.14f else 0.21f)
            if (frog) fingers(x, y, joints, color)
            rig.bentLimb(x, y, joints, width, color, line, ink)
            if (frog) fingers(x, y, joints, color, inside = true)
            else if (look.paw != look.limb) canvas.drawCircle(handX, handY, width * 0.5f, rig.fill(if (far) blend(look.paw, look.dark, 0.35f) else look.paw))
            if (!frog && dir.raised && !rig.holds(isRight)) pawPad(handX, handY, joints)
        }
        if (rig.holds(isRight)) {
            if (treat > 0f) {
                if (species == PetSpecies.BOBA) bubbleTea(handX + joints.handX * 0.3f, handY, treat) else bamboo(handX, handY, treat)
                // The paw closes around it
                if (rig.cosY > -0.2f) flatBall(handX - side * u * 0.05f * rig.cosY, handY + u * 0.02f, u * 0.085f, u * 0.075f, color)
            } else rig.heldProp(pose.prop, x + joints.handX * 1.25f, y + joints.handY * 1.25f, u * 0.92f)
        }
        if (isRight && pose.wipeAmount > 0.3f) rig.cloth(handX, handY, u)
    }

    private fun pawPad(x: Float, y: Float, joints: CharacterRig.ArmJoints) {
        val shown = smooth(rig.cosY / 0.4f)
        if (shown < 0.05f) return
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(kotlin.math.atan2(joints.handX - joints.elbowX, -(joints.handY - joints.elbowY)) / RAD)
        val pad = rig.fill(withAlpha(look.pads, (shown * 255).toInt()))
        rig.oval(0f, u * 0.015f, u * 0.045f, u * 0.036f, pad)
        for (i in -1..1) canvas.drawCircle(i * u * 0.046f, -u * (if (i == 0) 0.058f else 0.040f), u * 0.018f, pad)
        canvas.restore()
    }

    private fun fingers(x: Float, y: Float, joints: CharacterRig.ArmJoints, color: Int, inside: Boolean = false) {
        canvas.save()
        canvas.translate(x + joints.handX, y + joints.handY)
        canvas.rotate(kotlin.math.atan2(joints.handX - joints.elbowX, -(joints.handY - joints.elbowY)) / RAD)
        for (i in -1..1) {
            val tipX = i * u * 0.10f
            val tipY = -u * (if (i == 0) 0.13f else 0.095f)
            canvas.drawLine(0f, 0f, tipX, tipY, rig.line(if (inside) color else line, u * 0.055f + (if (inside) 0f else ink * 2f)))
            canvas.drawCircle(tipX, tipY, u * 0.036f + (if (inside) 0f else ink), rig.fill(if (inside) color else line))
        }
        canvas.restore()
    }

    /** The wing of the owl reaches past the hand and ends in three feathers. */
    private fun wing(x: Float, y: Float, joints: CharacterRig.ArmJoints, color: Int) {
        val reach = kotlin.math.sqrt(joints.handX * joints.handX + joints.handY * joints.handY)
        val long = max(u * 0.20f, reach * 1.55f)
        val w = u * 0.15f
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(-kotlin.math.atan2(joints.handX, joints.handY) / RAD)
        shape.reset()
        shape.moveTo(-w * 0.55f, -u * 0.07f)
        shape.cubicTo(-w * 1.25f, long * 0.25f, -w * 1.15f, long * 0.55f, -w * 0.95f, long * 0.86f)
        shape.quadTo(-w * 0.60f, long * 0.94f, -w * 0.38f, long * 0.84f)
        shape.quadTo(-w * 0.20f, long * 1.06f, w * 0.05f, long * 1.04f)
        shape.quadTo(w * 0.28f, long * 0.98f, w * 0.34f, long * 0.84f)
        shape.quadTo(w * 0.70f, long * 0.94f, w * 0.95f, long * 0.84f)
        shape.cubicTo(w * 1.15f, long * 0.50f, w * 1.15f, long * 0.22f, w * 0.55f, -u * 0.07f)
        shape.quadTo(0f, -u * 0.14f, -w * 0.55f, -u * 0.07f)
        shape.close()
        inked(color)
        val feather = rig.line(withAlpha(line, 120), u * 0.018f)
        canvas.drawLine(-w * 0.38f, long * 0.84f, -w * 0.34f, long * 0.56f, feather)
        canvas.drawLine(w * 0.34f, long * 0.84f, w * 0.30f, long * 0.56f, feather)
        canvas.restore()
    }

    // --- what they wear and carry --------------------------------------------------

    private fun neck() {
        val y = bodyCy - u * 0.20f
        val rx = u * 0.34f
        fun band(color: Int, width: Float) {
            for (pass in 0..1) canvas.drawArc(
                -rx, y - u * 0.13f, rx, y + u * 0.13f, 0f, 180f, false,
                rig.line(if (pass == 0) blend(color, Color.BLACK, 0.45f) else color, width + (if (pass == 0) ink * 2f else 0f))
            )
        }
        val front = rig.cosY > -0.15f
        val x = rig.sinY * rx
        val low = y + u * 0.13f * abs(rig.cosY)
        when (species) {
            PetSpecies.MOCHI -> {
                band(0xFFD95F5C.toInt(), u * 0.055f)
                if (front) {
                    flatBall(x, low + u * 0.065f, u * 0.07f, u * 0.07f, 0xFFF3C04B.toInt(), 0xFF8A5A1E.toInt())
                    canvas.drawCircle(x - u * 0.022f, low + u * 0.04f, u * 0.018f, rig.fill(Color.WHITE))
                    canvas.drawLine(x, low + u * 0.075f, x, low + u * 0.125f, rig.line(0xFF8A5A1E.toInt(), u * 0.018f))
                }
            }
            PetSpecies.MILO -> {
                band(0xFF5C9CCB.toInt(), u * 0.055f)
                if (front) fishTag(x, low + u * 0.08f)
            }
            PetSpecies.LULU -> {
                band(0xFFE0B95A.toInt(), u * 0.018f)
                if (front) fiveStar(x, low + u * 0.06f, u * 0.085f)
            }
            PetSpecies.PIP -> bandana(0xFF57A55A.toInt(), y, rx, bone = false)
            PetSpecies.PANKO -> bandana(0xFFE0585A.toInt(), y, rx, bone = true)
            PetSpecies.BOBA -> scarf(y, rx)
            else -> Unit
        }
    }

    private fun bandana(color: Int, y: Float, rx: Float, bone: Boolean) {
        val dark = blend(color, Color.BLACK, 0.45f)
        for (pass in 0..1) canvas.drawArc(-rx, y - u * 0.13f, rx, y + u * 0.13f, 0f, 180f, false, rig.line(if (pass == 0) dark else color, u * 0.07f + (if (pass == 0) ink * 2f else 0f)))
        if (rig.cosY < -0.1f) return
        val open = max(0.28f, rig.cosY)
        val x = rig.sinY * rx * 0.92f
        fun side(s: Float) = (x + s * rx * 0.90f * open).coerceIn(-rx, rx)
        shape.reset()
        shape.moveTo(side(-1f), y + u * 0.07f)
        shape.quadTo(x - rx * 0.45f * open, y + u * 0.26f, x + rig.sinY * u * 0.05f, y + u * 0.37f)
        shape.quadTo(x + rx * 0.45f * open, y + u * 0.26f, side(1f), y + u * 0.07f)
        shape.quadTo(x, y + u * 0.20f, side(-1f), y + u * 0.07f)
        shape.close()
        inked(color, dark)
        if (bone && rig.cosY > 0.25f) {
            val by = y + u * 0.225f
            val w = u * 0.058f * rig.cosY
            val white = rig.fill(0xFFFFF8EE.toInt())
            canvas.drawRect(x - w, by - u * 0.014f, x + w, by + u * 0.014f, white)
            for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) canvas.drawCircle(x + sx * w, by + sy * u * 0.016f, u * 0.020f, white)
        }
    }

    /** The ends of the knotted bandana, at the animal's right shoulder. */
    private fun knot(behind: Boolean) {
        val color = when (species) {
            PetSpecies.PIP -> 0xFF57A55A.toInt()
            PetSpecies.PANKO -> 0xFFE0585A.toInt()
            else -> return
        }
        val at = rig.yaw - 1.72f
        if ((cos(at) < 0f) != behind) return
        val x = sin(at) * u * 0.37f
        val way = if (sin(at) < 0f) -1f else 1f
        val spread = 0.45f + 0.55f * abs(sin(at))
        for (angle in floatArrayOf(-16f, 34f)) {
            canvas.save()
            canvas.translate(x, bodyCy - u * 0.15f)
            canvas.scale(way * spread, 1f)
            canvas.rotate(angle + sin(pose.tailWag) * 3f)
            shape.reset()
            shape.moveTo(0f, 0f)
            shape.quadTo(u * 0.08f, -u * 0.09f, u * 0.21f, -u * 0.05f)
            shape.quadTo(u * 0.17f, 0f, u * 0.20f, u * 0.06f)
            shape.quadTo(u * 0.08f, u * 0.07f, 0f, 0f)
            shape.close()
            inked(color, blend(color, Color.BLACK, 0.45f))
            canvas.restore()
        }
    }

    private fun scarf(y: Float, rx: Float) {
        val red = 0xFFD9605A.toInt()
        val cream = 0xFFFBE3CF.toInt()
        val dark = 0xFF7C3029.toInt()
        val wide = u * 0.13f
        fun ring(from: Float, sweep: Float, color: Int, width: Float) =
            canvas.drawArc(-rx * 1.04f, y - u * 0.13f, rx * 1.04f, y + u * 0.13f, from, sweep, false, rig.line(color, width).apply { strokeCap = android.graphics.Paint.Cap.BUTT })
        ring(-6f, 192f, dark, wide + ink * 2f)
        ring(-4f, 188f, red, wide)
        for (i in 0 until 10) {
            // Stripes sit on the neck and turn with it
            val a = (i * CharacterRig.TURN / 10f + rig.yaw)
            val z = cos(a)
            if (z > 0.05f) ring(90f - a.let { kotlin.math.atan2(sin(it), z) } / RAD - 6f * z, 12f * z, cream, wide)
        }
        rig.paint.strokeCap = android.graphics.Paint.Cap.ROUND
        if (rig.cosY < -0.15f) return
        canvas.save()
        canvas.translate(rig.sinY * rx * 1.02f + u * 0.13f * rig.cosY, y + u * 0.13f)
        canvas.rotate(sin(pose.tailWag) * 5f - 4f)
        val w = u * (0.05f + 0.035f * abs(rig.cosY))
        for (i in -1..1) canvas.drawLine(i * w * 0.7f, u * 0.25f, i * w * 0.7f, u * 0.30f, rig.line(dark, u * 0.022f))
        canvas.drawRoundRect(-w, -u * 0.04f, w, u * 0.26f, w * 0.3f, w * 0.3f, rig.line(dark, ink * 2f))
        canvas.drawRoundRect(-w, -u * 0.04f, w, u * 0.26f, w * 0.3f, w * 0.3f, rig.fill(red))
        for (i in 0..1) canvas.drawRect(-w, u * (0.045f + i * 0.11f), w, u * (0.095f + i * 0.11f), rig.fill(cream))
        canvas.restore()
    }

    private fun fishTag(x: Float, y: Float) {
        val w = 0.35f + 0.65f * abs(rig.cosY)
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(w, 1f)
        shape.reset()
        shape.moveTo(-u * 0.10f, 0f)
        shape.quadTo(-u * 0.02f, -u * 0.09f, u * 0.06f, -u * 0.01f)
        shape.lineTo(u * 0.115f, -u * 0.05f)
        shape.lineTo(u * 0.115f, u * 0.05f)
        shape.lineTo(u * 0.06f, u * 0.01f)
        shape.quadTo(-u * 0.02f, u * 0.09f, -u * 0.10f, 0f)
        shape.close()
        inked(0xFF7DB9DE.toInt(), 0xFF2F5D80.toInt())
        canvas.drawCircle(-u * 0.055f, -u * 0.008f, u * 0.013f, rig.fill(0xFF2F5D80.toInt()))
        canvas.restore()
    }

    private fun fiveStar(x: Float, y: Float, r: Float) {
        shape.reset()
        for (i in 0 until 10) {
            val a = i * PI.toFloat() / 5f
            val d = if (i % 2 == 0) r else r * 0.52f
            val px = x + sin(a) * d * (0.4f + 0.6f * abs(rig.cosY))
            val py = y - cos(a) * d
            if (i == 0) shape.moveTo(px, py) else shape.lineTo(px, py)
        }
        shape.close()
        inked(0xFFFFD25E.toInt(), 0xFF96681F.toInt())
    }

    private fun bubbleTea(x: Float, y: Float, amount: Float) {
        val dark = 0xFF7A4A33.toInt()
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(amount, amount)
        canvas.drawLine(u * 0.01f, -u * 0.10f, u * 0.035f, -u * 0.26f, rig.line(dark, u * 0.035f + ink * 2f))
        canvas.drawLine(u * 0.01f, -u * 0.10f, u * 0.035f, -u * 0.26f, rig.line(0xFFE98B82.toInt(), u * 0.035f))
        shape.reset()
        shape.moveTo(-u * 0.115f, -u * 0.12f)
        shape.lineTo(u * 0.115f, -u * 0.12f)
        shape.lineTo(u * 0.085f, u * 0.19f)
        shape.quadTo(0f, u * 0.215f, -u * 0.085f, u * 0.19f)
        shape.close()
        inked(0xFFE9BE97.toInt(), dark)
        canvas.drawLine(-u * 0.075f, -u * 0.06f, -u * 0.06f, u * 0.06f, rig.line(withAlpha(Color.WHITE, 170), u * 0.022f))
        val pearl = rig.fill(0xFF5B3326.toInt())
        for (i in 0 until 7) canvas.drawCircle(u * (-0.055f + 0.036f * (i % 4) + (i / 4) * 0.018f), u * (0.165f - 0.038f * (i / 4)), u * 0.018f, pearl)
        canvas.drawRoundRect(-u * 0.13f, -u * 0.155f, u * 0.13f, -u * 0.11f, u * 0.02f, u * 0.02f, rig.line(dark, ink * 2f))
        canvas.drawRoundRect(-u * 0.13f, -u * 0.155f, u * 0.13f, -u * 0.11f, u * 0.02f, u * 0.02f, rig.fill(Color.WHITE))
        canvas.restore()
    }

    private fun leaf(x: Float, y: Float, angle: Float, long: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angle)
        shape.reset()
        shape.moveTo(0f, 0f)
        shape.quadTo(long * 0.45f, -long * 0.30f, long, 0f)
        shape.quadTo(long * 0.45f, long * 0.30f, 0f, 0f)
        shape.close()
        inked(0xFF7CC05B.toInt(), LEAF_LINE)
        canvas.drawLine(long * 0.15f, 0f, long * 0.75f, 0f, rig.line(withAlpha(LEAF_LINE, 130), ink))
        canvas.restore()
    }

    private fun bamboo(x: Float, y: Float, amount: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(amount, amount)
        canvas.rotate(28f)
        canvas.drawLine(0f, -u * 0.20f, 0f, u * 0.20f, rig.line(LEAF_LINE, u * 0.065f + ink * 2f))
        canvas.drawLine(0f, -u * 0.20f, 0f, u * 0.20f, rig.line(0xFF93CF63.toInt(), u * 0.065f))
        for (k in floatArrayOf(-0.09f, 0.10f)) canvas.drawLine(-u * 0.03f, u * k, u * 0.03f, u * k, rig.line(LEAF_LINE, ink * 1.3f))
        leaf(u * 0.03f, -u * 0.09f, -28f, u * 0.19f)
        leaf(u * 0.03f, -u * 0.09f, 22f, u * 0.17f)
        canvas.restore()
    }

    // --- head ----------------------------------------------------------------------

    private fun head() {
        val rx = look.headX * u
        val ry = look.headY * u
        // What grows out of the head has no line between itself and the head: outline first, then fill.
        for (pass in 0..1) {
            val extra = if (pass == 0) rig.line(line, ink * 2f) else rig.fill(blend(look.mid, look.dark, 0.15f))
            if (look.tufts) for (side in intArrayOf(-1, 1)) for (i in 0..1) {
                val y = ry * (0.16f + 0.24f * i)
                val out = u * (0.075f - 0.01f * i) * (0.35f + 0.65f * abs(rig.cosY))
                shape.reset()
                shape.moveTo(side * headHalf(y - u * 0.10f) * 0.96f, headCy + y - u * 0.10f)
                shape.quadTo(side * (headHalf(y) + out * 0.5f), headCy + y - u * 0.01f, side * (headHalf(y) + out), headCy + y + u * 0.065f)
                shape.quadTo(side * (headHalf(y) + out * 0.2f), headCy + y + u * 0.075f, side * headHalf(y + u * 0.08f) * 0.94f, headCy + y + u * 0.07f)
                shape.close()
                canvas.drawPath(shape, extra)
            }
            if (look.crownTuft) for (i in -1..1) {
                val x = i * u * 0.065f
                shape.reset()
                shape.moveTo(x - u * 0.07f, headCy - ry * 0.93f)
                shape.quadTo(x - u * 0.02f, headCy - ry - u * 0.05f, x + u * (0.03f + 0.02f * i), headCy - ry - u * (if (i == 0) 0.085f else 0.045f))
                shape.quadTo(x + u * 0.03f, headCy - ry - u * 0.02f, x + u * 0.08f, headCy - ry * 0.93f)
                shape.close()
                canvas.drawPath(shape, if (pass == 0) extra else rig.fill(blend(look.light, look.mid, 0.4f)))
            }
            if (species == PetSpecies.PIP) for (side in intArrayOf(-1, 1)) {
                val x = bumpX(side)
                canvas.drawCircle(x, bumpY(), u * BUMP, if (pass == 0) rig.line(line, ink * 2f) else rig.fill(blend(look.light, look.mid, 0.35f)))
            }
            if (pass == 0) {
                round(headCy, ry, ::headHalf)
                canvas.drawPath(shape, rig.line(line, ink * 2f))
            }
        }
        canvas.drawPath(round(headCy, ry, ::headHalf), shaded(headCy, rx))
        markings()
    }

    private fun bumpX(side: Int) = sin(rig.faceYaw + side * 0.66f) * look.headX * u * 0.86f
    private fun bumpY() = headCy - look.headY * u * 0.80f

    private fun markings() {
        val back = PI.toFloat()
        when (species) {
            PetSpecies.MOCHI -> {
                patch(true, 0f, 0.29f, 0.98f, 0.24f, look.muzzle)
                for (side in intArrayOf(-1, 1)) patch(true, side * 0.36f, -0.17f, 0.10f, 0.035f, look.muzzle)
            }
            PetSpecies.PIP -> patch(true, 0f, 0.27f, 1.20f, 0.17f, look.muzzle)
            PetSpecies.LULU -> {
                for (side in intArrayOf(-1, 1)) patch(true, side * 0.44f, 0.03f, 0.56f, 0.27f, look.muzzle)
                patch(true, 0f, 0.27f, 0.62f, 0.18f, look.muzzle)
                // Small light feathers on the forehead
                for (i in -1..1) patch(true, i * 0.20f, -0.33f + 0.03f * abs(i), 0.030f, 0.045f, look.muzzle, skew = -0.05f * i)
            }
            PetSpecies.MILO -> {
                patch(true, 0f, 0.27f, 0.62f, 0.21f, look.muzzle)
                patch(true, 0f, 0.02f, 0.17f, 0.20f, look.muzzle, taper = 0.9f)
                for (i in -1..1) patch(true, i * 0.27f, -0.38f + 0.03f * abs(i), 0.075f, 0.12f, MILO_STRIPE, taper = -0.35f)
                for (side in intArrayOf(-1, 1)) for (i in 0..1) patch(true, side * 1.28f, 0.03f + 0.12f * i, 0.26f, 0.028f, MILO_STRIPE, skew = 0.02f)
                for (i in 0..2) patch(true, back, -0.34f + 0.15f * i, 0.42f - 0.05f * i, 0.030f, MILO_STRIPE)
            }
            PetSpecies.PANKO -> {
                patch(true, 0f, 0.27f, 0.72f, 0.20f, look.muzzle)
                patch(true, 0f, -0.14f, 0.19f, 0.36f, look.muzzle, taper = 0.25f)
                for (side in intArrayOf(-1, 1)) patch(true, side * 0.42f, -0.17f, 0.075f, 0.032f, look.muzzle)
            }
            PetSpecies.POMI ->
                for (side in intArrayOf(-1, 1)) patch(true, side * 0.50f, 0.03f, 0.235f, 0.155f, PANDA_BLACK, skew = side * 0.10f)
            else -> Unit
        }
    }

    private fun ear(side: Float) {
        if (species == PetSpecies.PIP) return
        val lean = side * rig.cosY
        val pointed = species == PetSpecies.LULU || species == PetSpecies.MILO
        val thin = if (pointed) 0.84f else 0.62f
        val flat = thin + (1f - thin) * abs(rig.cosY) // ears are flat: narrower from the side
        // In a profile the near ear sits further back, so both can be seen
        val back = -rig.sinY * (0.11f - 0.13f * side * rig.sinY) * (if (species == PetSpecies.PANKO) 0.4f else 1f)
        val inner = smooth((rig.cosY + 0.1f) / 0.4f)
        val innerColor = withAlpha(look.earInner, (inner * 255).toInt())
        canvas.save()
        canvas.translate(lean * look.headX * u * 0.62f + back * u, headCy - look.headY * u * 0.74f)
        when (species) {
            PetSpecies.MOCHI -> {
                canvas.rotate(lean * 13f + sin(pose.tailWag) * 2f)
                flatBall(0f, -u * 0.20f, u * 0.165f * flat, u * 0.40f, look.light)
                rig.oval(rig.sinY * u * 0.03f, -u * 0.18f, u * 0.085f * flat * inner, u * 0.28f, rig.fill(innerColor))
            }
            PetSpecies.LULU, PetSpecies.MILO -> {
                val owl = species == PetSpecies.LULU
                val up = u * (if (owl) 0.46f else 0.40f)
                canvas.rotate(lean * (if (owl) 24f else 17f) + sin(pose.tailWag) * 1.5f)
                triangleEar(u * 0.24f * flat, up, u * 0.14f, ragged = owl, side = if (lean < 0f) -1f else 1f)
                inked(blend(look.mid, look.light, 0.3f))
                if (inner > 0.05f) {
                    triangleEar(u * 0.14f * flat * inner, up * 0.68f, u * 0.10f, ragged = false, side = 1f)
                    canvas.drawPath(shape, rig.fill(innerColor))
                }
            }
            PetSpecies.PANKO -> {
                // Hangs down over the side of the head
                canvas.translate(lean * u * 0.05f, -u * 0.02f)
                canvas.rotate(-lean * (24f + sin(pose.tailWag) * 2f))
                val w = u * (0.15f + 0.03f * abs(rig.sinY))
                shape.reset()
                shape.moveTo(-w * 0.75f, u * 0.02f)
                shape.cubicTo(-w * 0.6f, -u * 0.10f, w * 0.6f, -u * 0.10f, w * 0.75f, u * 0.02f)
                shape.cubicTo(w * 1.35f, u * 0.20f, w * 1.10f, u * 0.48f, 0f, u * 0.50f)
                shape.cubicTo(-w * 1.10f, u * 0.48f, -w * 1.35f, u * 0.20f, -w * 0.75f, u * 0.02f)
                shape.close()
                inked(look.ear)
            }
            else -> {
                canvas.rotate(lean * 12f)
                flatBall(lean * u * 0.06f, -u * 0.04f, u * 0.19f * flat, u * 0.185f, look.ear)
                rig.oval(lean * u * 0.06f + rig.sinY * u * 0.03f, -u * 0.03f, u * 0.115f * flat * inner, u * 0.115f, rig.fill(innerColor))
            }
        }
        canvas.restore()
    }

    private fun triangleEar(half: Float, up: Float, down: Float, ragged: Boolean, side: Float) {
        val outer = half * side
        shape.reset()
        shape.moveTo(-outer, down)
        shape.quadTo(-outer * 0.80f, -up * 0.50f, -outer * 0.10f, -up * 0.97f)
        shape.quadTo(outer * 0.04f, -up * 1.05f, outer * 0.14f, -up * 0.95f)
        if (ragged) {
            shape.quadTo(outer * 0.55f, -up * 0.66f, outer * 0.62f, -up * 0.50f)
            shape.lineTo(outer * 0.86f, -up * 0.40f)
            shape.lineTo(outer * 0.80f, -up * 0.24f)
            shape.lineTo(outer * 1.06f, -up * 0.10f)
        } else shape.quadTo(outer * 0.80f, -up * 0.50f, outer, down * 0.6f)
        shape.lineTo(outer, down) // open below: no line where it grows out of the head
    }

    /** The daisy of the frog, the carrot of the bunny and the leaves of the panda. */
    private fun onTop() {
        val top = headCy - look.headY * u
        when (species) {
            PetSpecies.PIP -> {
                canvas.save()
                canvas.translate(0f, top - u * 0.03f)
                canvas.rotate(sin(pose.tailWag * 0.7f) * 6f)
                for (pass in 0..1) for (i in 0 until 10) {
                    val a = i * CharacterRig.TURN / 10f + rig.yaw * 0.4f
                    canvas.save()
                    canvas.scale(1f, 0.82f)
                    canvas.rotate(a / RAD)
                    rig.oval(0f, -u * 0.105f, u * 0.030f, u * 0.065f, if (pass == 0) rig.line(0xFF9AA9A0.toInt(), ink * 2f) else rig.fill(Color.WHITE))
                    canvas.restore()
                }
                flatBall(0f, 0f, u * 0.055f, u * 0.046f, 0xFFF9C440.toInt(), 0xFFB37A1E.toInt())
                canvas.restore()
            }
            PetSpecies.MOCHI -> {
                val at = rig.faceYaw + 0.80f
                if (cos(at) < -0.1f) return
                canvas.save()
                canvas.translate(sin(at) * look.headX * u * 0.80f, headCy - u * 0.31f)
                canvas.scale(0.45f + 0.55f * smooth(cos(at) + 0.3f), 1f)
                canvas.rotate(34f)
                for (i in -1..1) leaf(0f, -u * 0.10f, -90f + i * 34f, u * 0.13f)
                shape.reset()
                shape.moveTo(0f, u * 0.15f)
                shape.cubicTo(-u * 0.05f, u * 0.05f, -u * 0.085f, -u * 0.11f, 0f, -u * 0.12f)
                shape.cubicTo(u * 0.085f, -u * 0.11f, u * 0.05f, u * 0.05f, 0f, u * 0.15f)
                shape.close()
                inked(0xFFF58A3C.toInt(), 0xFF9A4A17.toInt())
                val mark = rig.line(0xFFC96422.toInt(), ink)
                canvas.drawLine(-u * 0.045f, -u * 0.05f, -u * 0.01f, -u * 0.045f, mark)
                canvas.drawLine(u * 0.035f, u * 0.01f, u * 0.005f, u * 0.012f, mark)
                canvas.restore()
            }
            PetSpecies.POMI -> {
                canvas.save()
                canvas.translate(u * 0.04f * rig.cosY, top + u * 0.05f)
                canvas.rotate(sin(pose.tailWag * 0.7f) * 5f)
                canvas.scale(0.55f + 0.45f * abs(rig.cosY), 1f)
                canvas.drawLine(0f, 0f, u * 0.10f, -u * 0.11f, rig.line(LEAF_LINE, u * 0.03f + ink * 2f))
                canvas.drawLine(0f, 0f, u * 0.10f, -u * 0.11f, rig.line(0xFF7CC05B.toInt(), u * 0.03f))
                leaf(u * 0.02f, -u * 0.01f, -150f, u * 0.24f)
                leaf(u * 0.02f, 0f, 166f, u * 0.19f)
                canvas.restore()
            }
            else -> Unit
        }
    }

    /** The snout stands out from the head, so it shapes the side profile. */
    private fun muzzle() {
        if (species == PetSpecies.PIP || species == PetSpecies.LULU) return
        val s = sin(headYaw)
        val z = cos(headYaw)
        if (z < -0.45f) return
        val x = s * u * 0.50f
        val y = headCy + u * 0.175f + pose.lookY * u * 0.05f
        val w = u * (0.13f + 0.07f * abs(z))
        val h = u * (if (species == PetSpecies.BOBA || species == PetSpecies.PANKO) 0.145f else 0.12f)
        val outline = smooth((abs(s) - 0.55f) / 0.3f)
        if (outline > 0f) rig.oval(x, y, w, h, rig.line(withAlpha(line, (outline * 255).toInt()), ink * 2f))
        rig.oval(x, y, w, h, rig.fill(look.muzzle))
    }

    private fun face() {
        val y = headCy + pose.lookY * u * 0.06f
        val onHead = look.headX * u
        val blush = if (pose.angryAmount > 0.3f) 0xFFFF5C5C.toInt() else look.cheek
        for (side in intArrayOf(-1, 1)) rig.onFace(side * 0.74f, y + u * 0.16f, onHead * 0.95f) { rig.cheek(u, blush, it) }
        eyes(y)
        if (species == PetSpecies.MILO) whiskers(y)
        when (species) {
            PetSpecies.PIP -> {
                rig.onFace(0f, y - u * 0.05f, onHead * 0.97f) {
                    for (i in intArrayOf(-1, 1)) canvas.drawCircle(i * u * 0.035f, 0f, u * 0.011f, rig.fill(withAlpha(line, (it * 255).toInt())))
                }
                rig.onFace(0f, y + u * 0.06f, onHead * 0.90f) {
                    if (calm()) canvas.drawArc(-u * 0.25f, -u * 0.13f, u * 0.25f, u * 0.055f, 22f, 136f, false, rig.line(withAlpha(line, (it * 255).toInt()), u * 0.030f))
                    else rig.mouth(u * 1.25f, line, it, catMouth = false)
                }
            }
            PetSpecies.LULU -> rig.onFace(0f, y + u * 0.14f, onHead * 1.04f) { beak(it) }
            else -> {
                val out = 1.06f // on top of the snout
                rig.onFace(0f, y + u * 0.105f, u * 0.60f * out) { nose(it) }
                rig.onFace(0f, y + u * 0.175f, u * 0.60f * (out - 0.02f)) {
                    if (calm() && awake) smile(it) else rig.mouth(u, 0xFF4E2D2A.toInt(), it, catMouth = true)
                }
            }
        }
    }

    /** No feeling that has a mouth of its own. */
    private fun calm() = pose.kissAmount <= 0.2f && pose.angryAmount <= 0.2f && pose.sadAmount <= 0.25f && pose.winkAmount <= 0.25f && pose.singAmount <= 0.1f

    private fun nose(alpha: Float) {
        val a = (alpha * 255).toInt()
        val big = if (species == PetSpecies.PANKO || species == PetSpecies.BOBA) 1.25f else 0.95f
        rig.oval(0f, 0f, u * 0.056f * big, u * 0.036f * big, rig.fill(withAlpha(look.nose, a)))
        rig.oval(-u * 0.014f * big, -u * 0.012f * big, u * 0.016f, u * 0.008f, rig.fill(withAlpha(Color.WHITE, a / 2)))
    }

    private fun smile(alpha: Float) {
        val a = (alpha * 255).toInt()
        val dark = 0xFF4E2D2A.toInt()
        shape.reset()
        shape.moveTo(-u * 0.058f, u * 0.015f)
        shape.quadTo(0f, u * 0.025f, u * 0.058f, u * 0.015f)
        shape.cubicTo(u * 0.060f, u * 0.115f, -u * 0.060f, u * 0.115f, -u * 0.058f, u * 0.015f)
        shape.close()
        canvas.drawPath(shape, rig.fill(withAlpha(0xFF9C3B40.toInt(), a)))
        rig.oval(0f, u * 0.066f, u * 0.032f, u * 0.020f, rig.fill(withAlpha(0xFFFF8F93.toInt(), a)))
        val brush = rig.line(withAlpha(dark, a), u * 0.024f)
        canvas.drawPath(shape, brush)
        canvas.drawArc(-u * 0.115f, -u * 0.055f, 0f, u * 0.030f, 15f, 140f, false, brush)
        canvas.drawArc(0f, -u * 0.055f, u * 0.115f, u * 0.030f, 25f, 140f, false, brush)
    }

    private fun beak(alpha: Float) {
        val a = (alpha * 255).toInt()
        val open = max(pose.singAmount, if (pose.kissAmount > 0.2f) 0.35f else 0f) * u * 0.05f
        val edge = withAlpha(0xFF8E5426.toInt(), a)
        if (open > 0f) {
            rig.oval(0f, u * 0.05f + open, u * 0.035f, u * 0.035f, rig.line(edge, ink * 2f))
            rig.oval(0f, u * 0.05f + open, u * 0.035f, u * 0.035f, rig.fill(withAlpha(0xFFD97B62.toInt(), a)))
        }
        shape.reset()
        shape.moveTo(0f, -u * 0.055f)
        shape.cubicTo(u * 0.075f, -u * 0.045f, u * 0.050f, u * 0.055f, 0f, u * 0.085f)
        shape.cubicTo(-u * 0.050f, u * 0.055f, -u * 0.075f, -u * 0.045f, 0f, -u * 0.055f)
        shape.close()
        canvas.drawPath(shape, rig.line(edge, ink * 2f))
        canvas.drawPath(shape, rig.fill(withAlpha(0xFFF7B254.toInt(), a)))
    }

    private fun whiskers(y: Float) {
        for (side in intArrayOf(-1, 1)) rig.onFace(side * 1.02f, y + u * 0.15f, look.headX * u * 0.98f) {
            val brush = rig.line(withAlpha(line, (it * 210).toInt()), u * 0.016f)
            val way = if (sin(headYaw + side * 1.02f) < 0f) -1f else 1f
            canvas.drawLine(0f, 0f, way * u * 0.24f, -u * 0.035f, brush)
            canvas.drawLine(0f, u * 0.05f, way * u * 0.23f, u * 0.065f, brush)
        }
    }

    private fun eyes(y: Float) {
        val brown = 0xFF3B2119.toInt()
        val happy = pose.sadAmount < 0.25f && pose.angryAmount < 0.25f && pose.winkAmount < 0.25f
        when (species) {
            PetSpecies.PIP -> {
                val z = cos(headYaw)
                if (z < 0.16f) return
                // The far eye goes behind the near one in a side profile
                val sides = if (rig.sinY > 0f) intArrayOf(1, -1) else intArrayOf(-1, 1)
                for (side in sides) {
                    val facing = smooth((cos(rig.faceYaw + side * 0.66f) + 0.25f) / 0.3f)
                    if (facing <= 0f) continue
                    canvas.save()
                    canvas.translate(bumpX(side) + sin(headYaw) * u * 0.07f, bumpY() + u * 0.02f + pose.lookY * u * 0.03f)
                    canvas.scale(1.25f * z / (z + 0.25f), 1f)
                    rig.eye(u, side < 0, CharacterRig.EyeLook(0xFF1F3B33.toInt(), 0xFF4B8068.toInt(), 0.125f, 0.130f, lashes = false, brow = 0x002F6540), ((z - 0.16f) / 0.08f).coerceAtMost(1f) * facing)
                    canvas.restore()
                }
            }
            PetSpecies.LULU -> for (side in intArrayOf(-1, 1)) rig.onFace(side * 0.43f, y + u * 0.02f, look.headX * u * 0.97f) {
                if (max(pose.blinkAmount, if (side > 0) max(pose.winkAmount, pose.kissAmount) else 0f) < 0.35f) {
                    rig.oval(0f, 0f, u * 0.158f, u * 0.163f, rig.fill(withAlpha(line, (it * 255).toInt())))
                    rig.oval(0f, 0f, u * 0.138f, u * 0.143f, rig.fill(withAlpha(0xFFF0B653.toInt(), (it * 255).toInt())))
                }
                rig.eye(u, side < 0, CharacterRig.EyeLook(0xFF33264F.toInt(), 0xFF6C55A0.toInt(), 0.108f, 0.114f, lashes = true, brow = 0x0058427F), it)
            }
            PetSpecies.POMI -> for (side in intArrayOf(-1, 1)) rig.onFace(side * 0.48f, y + u * 0.02f, look.headX * u * 0.97f) {
                // Light on the dark patch
                if (happy) rig.eye(u, side < 0, CharacterRig.EyeLook(Color.WHITE, Color.WHITE, 0.066f, 0.080f, lashes = false, brow = 0x00FFFFFF, shape = EyeShape.SMILING), it)
                else {
                    if (pose.blinkAmount < 0.6f && !(side > 0 && pose.winkAmount > 0.6f)) canvas.drawCircle(0f, 0f, u * 0.082f, rig.fill(withAlpha(Color.WHITE, (it * 255).toInt())))
                    val open = pose.blinkAmount < 0.6f && !(side > 0 && pose.winkAmount > 0.6f)
                    rig.eye(u, side < 0, CharacterRig.EyeLook(if (open) 0xFF2A2730.toInt() else Color.WHITE, 0xFF5E5A6B.toInt(), 0.062f, 0.066f, lashes = false, brow = 0x002F2C35), it)
                }
            }
            PetSpecies.MOCHI -> for (side in intArrayOf(-1, 1)) rig.onFace(side * 0.44f, y + u * 0.01f, look.headX * u * 0.97f) {
                rig.eye(u, side < 0, CharacterRig.EyeLook(brown, 0xFF7A4A38.toInt(), 0.080f, 0.100f, lashes = false, brow = 0x007B4C36, shape = if (happy) EyeShape.SMILING else EyeShape.ROUND), it)
            }
            else -> {
                val size = if (species == PetSpecies.MILO) 1.18f else 1f
                for (side in intArrayOf(-1, 1)) rig.onFace(side * 0.45f, y + u * 0.02f, look.headX * u * 0.97f) {
                    rig.eye(u, side < 0, CharacterRig.EyeLook(brown, 0xFF7A4A33.toInt(), 0.074f * size, 0.088f * size, lashes = false, brow = 0x00693C24), it)
                }
            }
        }
    }

    // --- tail ----------------------------------------------------------------------

    private fun tail() {
        if (pose.lieAmount > 0.5f && rig.sinY > 0.5f) return // lying on it
        canvas.save()
        canvas.translate(-rig.sinY * u * 0.42f, bodyCy + u * 0.18f)
        val wag = sin(pose.tailWag)
        when (species) {
            PetSpecies.MOCHI -> {
                canvas.translate(wag * u * 0.03f, 0f)
                for (pass in 0..1) for (i in 0 until 7) {
                    val a = i * CharacterRig.TURN / 7f
                    canvas.drawCircle(cos(a) * u * 0.085f, sin(a) * u * 0.085f, u * 0.062f, if (pass == 0) rig.line(line, ink * 2f) else rig.fill(look.belly))
                }
                canvas.drawCircle(0f, 0f, u * 0.10f, rig.fill(look.belly))
            }
            PetSpecies.POMI -> flatBall(wag * u * 0.02f, 0f, u * 0.10f, u * 0.095f, PANDA_BLACK)
            PetSpecies.BOBA -> curledTail(wag, 0.72f * smooth(1f - max(0f, rig.cosY - 0.25f) / 0.5f), stripes = false)
            PetSpecies.MILO -> curledTail(wag, 1f, stripes = true)
            PetSpecies.PANKO -> {
                canvas.translate(u * 0.34f * max(0f, rig.cosY), 0f)
                canvas.rotate(-rig.sinY * 38f + 30f * max(0f, rig.cosY) + wag * 18f)
                plume(u * 0.13f, u * 0.46f, look.mid, look.belly)
            }
            PetSpecies.LULU -> {
                canvas.translate(u * 0.20f * rig.cosY, u * 0.06f)
                canvas.rotate(-rig.sinY * 52f + 42f * rig.cosY + wag * 9f)
                plume(u * 0.25f, u * 0.74f, look.mid, look.belly)
            }
            else -> Unit
        }
        canvas.restore()
    }

    /** A bushy tail that points up, with a light tip that ends in a zigzag. */
    private fun plume(half: Float, up: Float, color: Int, tip: Int) {
        shape.reset()
        shape.moveTo(0f, u * 0.08f)
        shape.cubicTo(-half * 1.3f, 0f, -half * 1.2f, -up * 0.72f, half * 0.15f, -up)
        shape.cubicTo(half * 1.1f, -up * 0.72f, half * 1.3f, 0f, 0f, u * 0.08f)
        shape.close()
        canvas.drawPath(shape, rig.line(line, ink * 2f))
        canvas.drawPath(shape, rig.fill(color))
        canvas.save()
        canvas.clipPath(shape)
        val cut = -up * 0.56f
        rig.path.reset()
        rig.path.moveTo(-half * 1.5f, -up * 1.1f)
        for (i in 0..6) rig.path.lineTo(half * (-1.5f + i * 0.5f), cut + (if (i % 2 == 0) -u * 0.05f else u * 0.03f))
        rig.path.lineTo(half * 1.5f, -up * 1.1f)
        rig.path.close()
        canvas.drawPath(rig.path, rig.fill(tip))
        canvas.restore()
    }

    /** A long thin tail that curls up beside the body. */
    private fun curledTail(wag: Float, size: Float, stripes: Boolean) {
        if (size < 0.05f) return
        // From the front it comes out at screen right, in a profile behind the back
        val way = -rig.sinY + 1.25f * rig.cosY.let { if (it > 0f) it else -it * 0.5f }
        val out = if (abs(way) < 0.25f) (if (way < 0f) -0.25f else 0.25f) else way.coerceAtMost(1.25f)
        canvas.scale(size, size)
        fun px(t: Float) = out * u * (0.50f * sin(t * 2.0f) + 0.22f * t * t) + wag * u * 0.06f * t
        fun py(t: Float) = u * (0.10f * sin(t * PI.toFloat()) - 0.52f * t * t)
        fun part(from: Float, to: Float, color: Int, width: Float) {
            shape.reset()
            for (i in 0..12) {
                val t = from + (to - from) * i / 12f
                if (i == 0) shape.moveTo(px(t), py(t)) else shape.lineTo(px(t), py(t))
            }
            canvas.drawPath(shape, rig.line(color, width))
        }
        part(0f, 1f, line, u * 0.13f + ink * 2f)
        part(0f, 1f, look.mid, u * 0.13f)
        if (stripes) {
            rig.paint.strokeCap = android.graphics.Paint.Cap.BUTT
            for (i in 0..2) {
                rig.line(MILO_STRIPE, u * 0.13f)
                part(0.34f + i * 0.17f, 0.40f + i * 0.17f, MILO_STRIPE, u * 0.13f)
            }
            rig.paint.strokeCap = android.graphics.Paint.Cap.ROUND
            part(0.90f, 1f, look.belly, u * 0.13f)
        }
    }

    private companion object {
        const val BODY_X = 0.47f
        const val BODY_Y = 0.42f
        const val BUMP = 0.19f
        const val PATCH_POINTS = 32
        const val ROUND_POINTS = 32
        const val HALF = CharacterRig.HALF_PI
        const val MILO_STRIPE = 0xFFDD8C40.toInt()
        const val LEAF_LINE = 0xFF3E7A3A.toInt()
        val SHADE_STOPS = floatArrayOf(0f, 0.62f, 1f)
    }
}
