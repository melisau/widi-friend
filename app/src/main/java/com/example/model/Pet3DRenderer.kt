package com.example.model

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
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
    val particleProgress: Float = 0f // 0..1 timeline for floating hearts/steam/confetti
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
     * Draws an articulated, volumetrically shaded 3D-style plushie character directly onto [canvas].
     * Supports full 360-degree yaw rotation (front, side profile, back view with wagging tail),
     * walking across the full width, waving, blowing kisses ("pücük"), angry stomp/steam, hugs, and sparkles.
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
                canvas = canvas,
                width = width,
                height = height,
                species = species,
                style = avatarStyle ?: AvatarStyle.defaultFor(species),
                pose = pose,
                transparentMode = transparentMode
            )
            return
        }
        val pal = paletteFor(species)
        val unit = min(width * 0.44f, height * 0.36f).coerceAtLeast(18f)
        val travelRange = max(0f, (width * 0.5f) - unit * 1.15f)
        val cx = width * 0.5f + pose.walkX.coerceIn(-1f, 1f) * travelRange
        val groundY = height * (if (transparentMode) 0.88f else 0.86f)
        val strideBob = abs(sin(pose.walkCycle)) * unit * 0.09f
        val hopPx = pose.hopOffset * unit * 0.52f
        val baseY = groundY - unit * 0.48f - hopPx - strideBob

        val yawRad = (pose.yawDeg * PI / 180.0).toFloat()
        val sinY = sin(yawRad)
        val cosY = cos(yawRad) // +1 front, 0 side, -1 back
        val frontAlpha = ((cosY + 0.12f) / 0.42f).coerceIn(0f, 1f)
        val backAlpha = ((-cosY + 0.12f) / 0.42f).coerceIn(0f, 1f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Soft grounded contact shadow (grounds the character on phone wallpapers!)
        val shadowScale = (1f - pose.hopOffset * 0.35f).coerceIn(0.55f, 1f)
        val shadowW = unit * 1.32f * shadowScale
        val shadowH = unit * 0.25f * shadowScale
        paint.shader = RadialGradient(
            cx,
            groundY,
            shadowW * 0.6f,
            intArrayOf(
                Color.argb(if (transparentMode) 110 else 65, 38, 25, 58),
                Color.argb(0, 38, 25, 58)
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(
            RectF(cx - shadowW * 0.5f, groundY - shadowH * 0.5f, cx + shadowW * 0.5f, groundY + shadowH * 0.5f),
            paint
        )
        paint.shader = null

        // Background glow rings for hug / visit / angry
        drawAuraEffects(canvas, cx, baseY - unit * 0.32f, unit, pose, paint)

        // Apply squash & stretch anchored at feet
        canvas.save()
        canvas.translate(cx, groundY - hopPx)
        val bodyTilt = when {
            pose.angryAmount > 0.05f -> sin(pose.walkCycle * 3.5f) * 6f * pose.angryAmount
            pose.kissAmount > 0.05f -> 7f * pose.kissAmount * (if (sinY >= 0f) 1f else -1f)
            pose.waveStrength > 0.05f -> -4f * pose.waveStrength
            else -> sin(pose.walkCycle) * 3.2f * (if (abs(pose.walkCycle) > 0.01f) 1f else 0f)
        }
        canvas.rotate(bodyTilt)
        canvas.scale(pose.squashX, pose.squashY)
        canvas.translate(0f, -(groundY - hopPx))

        val bodyCx = 0f
        val bodyCy = groundY - hopPx - strideBob - unit * 0.34f
        val headCy = bodyCy - unit * 0.56f
        val bodyRx = unit * 0.48f
        val bodyRy = unit * 0.44f
        val headRx = unit * 0.60f
        val headRy = unit * 0.53f

        // Compute left/right 3D anchor projections
        val leftX = -cosY
        val rightX = cosY
        val leftZ = sinY   // >0 means closer to camera
        val rightZ = -sinY // >0 means closer to camera

        // Stride swing
        val legSwingL = sin(pose.walkCycle) * unit * 0.16f
        val legSwingR = -sin(pose.walkCycle) * unit * 0.16f

        // Draw far-side parts first (depth sorting!)
        // Tail behind when facing forward
        val tailZ = -cosY
        if (tailZ <= 0.15f) {
            drawTail(canvas, bodyCx - sinY * bodyRx * 0.78f, bodyCy + unit * 0.06f, unit, species, pal, pose, sinY, paint)
        }

        // Far leg
        if (leftZ < rightZ) {
            drawLeg(canvas, bodyCx + leftX * unit * 0.24f, bodyCy + bodyRy * 0.72f + legSwingL * 0.35f, unit, pal, paint, isDark = true)
            drawArm(canvas, bodyCx + leftX * bodyRx * 0.92f, bodyCy - unit * 0.08f, unit, pal, pose, isRightArm = false, isFar = true, sinY = sinY, paint = paint)
        } else {
            drawLeg(canvas, bodyCx + rightX * unit * 0.24f, bodyCy + bodyRy * 0.72f + legSwingR * 0.35f, unit, pal, paint, isDark = true)
            drawArm(canvas, bodyCx + rightX * bodyRx * 0.92f, bodyCy - unit * 0.08f, unit, pal, pose, isRightArm = true, isFar = true, sinY = sinY, paint = paint)
        }

        // Torso sphere with 3D lighting
        drawShadedSphere(canvas, bodyCx, bodyCy, bodyRx, bodyRy, pal.bodyLight, pal.bodyMid, pal.bodyDark, paint)

        // Belly patch on front
        if (frontAlpha > 0.02f) {
            val bellyCx = bodyCx + sinY * bodyRx * 0.42f
            val bellyRx = bodyRx * 0.56f * max(0.28f, cosY)
            paint.color = withAlpha(pal.bellyColor, (frontAlpha * 235).toInt())
            canvas.drawOval(
                RectF(bellyCx - bellyRx, bodyCy - bodyRy * 0.44f, bellyCx + bellyRx, bodyCy + bodyRy * 0.68f),
                paint
            )
        }

        // Back fur spot when turned around
        if (backAlpha > 0.02f) {
            val backCx = bodyCx - sinY * bodyRx * 0.32f
            val backRx = bodyRx * 0.40f * max(0.3f, -cosY)
            paint.color = withAlpha(pal.bodyDark, (backAlpha * 80).toInt())
            canvas.drawOval(
                RectF(backCx - backRx, bodyCy - bodyRy * 0.25f, backCx + backRx, bodyCy + bodyRy * 0.35f),
                paint
            )
        }

        // Collar / Scarf around neck (wraps 360°!)
        drawNeckAccessory(canvas, bodyCx, bodyCy - bodyRy * 0.72f, unit, species, pal, sinY, cosY, pose, paint)

        // Near leg & near arm
        if (leftZ < rightZ) {
            drawLeg(canvas, bodyCx + rightX * unit * 0.24f, bodyCy + bodyRy * 0.72f + legSwingR * 0.35f, unit, pal, paint, isDark = false)
            drawArm(canvas, bodyCx + rightX * bodyRx * 0.92f, bodyCy - unit * 0.08f, unit, pal, pose, isRightArm = true, isFar = false, sinY = sinY, paint = paint)
        } else {
            drawLeg(canvas, bodyCx + leftX * unit * 0.24f, bodyCy + bodyRy * 0.72f + legSwingL * 0.35f, unit, pal, paint, isDark = false)
            drawArm(canvas, bodyCx + leftX * bodyRx * 0.92f, bodyCy - unit * 0.08f, unit, pal, pose, isRightArm = false, isFar = false, sinY = sinY, paint = paint)
        }

        // Tail in FRONT when turned around (back view!)
        if (tailZ > 0.15f) {
            drawTail(canvas, bodyCx - sinY * bodyRx * 0.65f, bodyCy + unit * 0.10f, unit, species, pal, pose, sinY, paint)
        }

        // --- HEAD ---
        // Far ear
        if (leftZ < rightZ) {
            drawEar(canvas, bodyCx + leftX * headRx * 0.62f, headCy - headRy * 0.72f, unit, species, pal, isLeft = true, cosY = cosY, backAlpha = backAlpha, isFar = true, paint = paint)
        } else {
            drawEar(canvas, bodyCx + rightX * headRx * 0.62f, headCy - headRy * 0.72f, unit, species, pal, isLeft = false, cosY = cosY, backAlpha = backAlpha, isFar = true, paint = paint)
        }

        // 3D Head sphere
        drawShadedSphere(canvas, bodyCx, headCy, headRx, headRy, pal.bodyLight, pal.bodyMid, pal.bodyDark, paint)

        // Near ear
        if (leftZ < rightZ) {
            drawEar(canvas, bodyCx + rightX * headRx * 0.62f, headCy - headRy * 0.72f, unit, species, pal, isLeft = false, cosY = cosY, backAlpha = backAlpha, isFar = false, paint = paint)
        } else {
            drawEar(canvas, bodyCx + leftX * headRx * 0.62f, headCy - headRy * 0.72f, unit, species, pal, isLeft = true, cosY = cosY, backAlpha = backAlpha, isFar = false, paint = paint)
        }

        // Pip's bouncing daisy sprout on top of head (visible from ALL 360°!)
        if (species == PetSpecies.PIP) {
            drawDaisySprout(canvas, bodyCx + sinY * unit * 0.08f, headCy - headRy * 0.96f, unit, pose, paint)
        }

        // Back-of-head fluffy tuft when turned around!
        if (backAlpha > 0.1f) {
            paint.color = withAlpha(pal.bodyLight, (backAlpha * 160).toInt())
            canvas.drawCircle(bodyCx - sinY * headRx * 0.18f, headCy - headRy * 0.05f, unit * 0.18f, paint)
        }

        // Face features projected by yaw (fades out gracefully when turned around!)
        if (frontAlpha > 0.04f) {
            val faceCx = bodyCx + sinY * headRx * 0.44f + pose.lookX * unit * 0.14f
            val faceCy = headCy + unit * 0.05f + pose.lookY * unit * 0.08f
            val faceWidthScale = max(0.26f, cosY)

            // Rosy blush cheeks
            val blushBoost = 1f + pose.kissAmount * 0.45f + pose.angryAmount * 0.35f
            val blushColor = if (pose.angryAmount > 0.3f) Color.parseColor("#FF5C5C") else pal.cheekColor
            paint.color = withAlpha(blushColor, (frontAlpha * min(225f, 130f * blushBoost)).toInt())
            val cheekOffsetX = unit * 0.31f * faceWidthScale
            val cheekY = faceCy + unit * 0.08f
            canvas.drawOval(
                RectF(faceCx - cheekOffsetX - unit * 0.10f * faceWidthScale, cheekY - unit * 0.055f, faceCx - cheekOffsetX + unit * 0.10f * faceWidthScale, cheekY + unit * 0.055f),
                paint
            )
            canvas.drawOval(
                RectF(faceCx + cheekOffsetX - unit * 0.10f * faceWidthScale, cheekY - unit * 0.055f, faceCx + cheekOffsetX + unit * 0.10f * faceWidthScale, cheekY + unit * 0.055f),
                paint
            )

            // Muzzle / Snout
            if (species == PetSpecies.BOBA || species == PetSpecies.MOCHI) {
                paint.color = withAlpha(pal.snoutColor, (frontAlpha * 240).toInt())
                canvas.drawOval(
                    RectF(
                        faceCx - unit * 0.19f * faceWidthScale,
                        faceCy + unit * 0.02f,
                        faceCx + unit * 0.19f * faceWidthScale,
                        faceCy + unit * 0.24f
                    ),
                    paint
                )
            }

            // Eyes with blink, gaze, angry brows, or happy kiss squint!
            val eyeSpacing = unit * 0.23f * faceWidthScale
            val eyeY = if (species == PetSpecies.PIP) faceCy - unit * 0.12f else faceCy - unit * 0.05f
            drawEye(canvas, faceCx - eyeSpacing, eyeY, unit, frontAlpha, pose, isLeft = true, faceWidthScale = faceWidthScale, paint = paint)
            drawEye(canvas, faceCx + eyeSpacing, eyeY, unit, frontAlpha, pose, isLeft = false, faceWidthScale = faceWidthScale, paint = paint)

            // Cute nose
            if (species != PetSpecies.PIP) {
                paint.color = withAlpha(Color.parseColor("#3D2B3D"), (frontAlpha * 255).toInt())
                canvas.drawOval(
                    RectF(
                        faceCx - unit * 0.055f * faceWidthScale,
                        faceCy + unit * 0.03f,
                        faceCx + unit * 0.055f * faceWidthScale,
                        faceCy + unit * 0.095f
                    ),
                    paint
                )
            }

            // Mouth: smile / kiss pucker ("pücük") / angry frown / happy open wave
            drawMouth(canvas, faceCx, faceCy + unit * 0.135f, unit, faceWidthScale, frontAlpha, pose, paint)
        }

        // Compute lip world position for flying kiss hearts!
        val lipOffsetX = sinY * headRx * 0.56f + pose.lookX * unit * 0.14f
        val lipWorldX = cx + lipOffsetX
        val lipWorldY = headCy + unit * 0.18f

        canvas.restore()

        // 2. Foreground floating reaction particles (hearts from lips, steam clouds, confetti, stars!)
        drawForegroundParticles(canvas, cx, lipWorldX, lipWorldY, headCy, unit, pose, paint)
    }

    private fun drawShadedSphere(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        light: Int,
        mid: Int,
        dark: Int,
        paint: Paint
    ) {
        paint.shader = RadialGradient(
            cx - rx * 0.30f,
            cy - ry * 0.34f,
            max(rx, ry) * 1.45f,
            intArrayOf(light, mid, dark),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), paint)
        paint.shader = null

        // Subtle rim outline for crisp readability on transparent wallpapers
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1.5f, rx * 0.045f)
        paint.color = withAlpha(dark, 110)
        canvas.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawEar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        unit: Float,
        species: PetSpecies,
        pal: SpeciesPalette,
        isLeft: Boolean,
        cosY: Float,
        backAlpha: Float,
        isFar: Boolean,
        paint: Paint
    ) {
        val dir = if (isLeft) -1f else 1f
        val outerColor = if (isFar) blendColor(pal.earOuter, pal.bodyDark, 0.25f) else pal.earOuter

        canvas.save()
        canvas.translate(cx, cy)
        when (species) {
            PetSpecies.MOCHI -> {
                // Tall cute floppy bunny-shiba ears
                canvas.rotate(dir * (18f + sin(cosY) * 4f))
                drawShadedSphere(canvas, 0f, -unit * 0.16f, unit * 0.21f, unit * 0.38f, pal.bodyLight, outerColor, pal.bodyDark, paint)
                if (backAlpha < 0.7f) {
                    paint.color = withAlpha(pal.earInner, ((1f - backAlpha) * 230).toInt())
                    canvas.drawOval(RectF(-unit * 0.11f, -unit * 0.40f, unit * 0.11f, unit * 0.04f), paint)
                }
            }
            PetSpecies.PIP -> {
                // Cute rounded frog eye-bumps on top of head
                drawShadedSphere(canvas, 0f, -unit * 0.02f, unit * 0.20f, unit * 0.18f, pal.bodyLight, outerColor, pal.bodyDark, paint)
            }
            PetSpecies.BOBA -> {
                // Round cocoa bear-cat ears
                canvas.rotate(dir * 12f)
                drawShadedSphere(canvas, 0f, -unit * 0.04f, unit * 0.20f, unit * 0.20f, pal.earInner, outerColor, Color.parseColor("#4E2B18"), paint)
                if (backAlpha < 0.7f) {
                    paint.color = withAlpha(pal.earInner, ((1f - backAlpha) * 220).toInt())
                    canvas.drawCircle(0f, -unit * 0.03f, unit * 0.10f, paint)
                }
            }
            PetSpecies.LULU -> {
                // Pointed fluffy owl-fox ears
                canvas.rotate(dir * 18f)
                val earPath = Path().apply {
                    moveTo(-unit * 0.22f, unit * 0.10f)
                    quadTo(-unit * 0.04f, -unit * 0.42f, 0f, -unit * 0.44f)
                    quadTo(unit * 0.10f, -unit * 0.32f, unit * 0.22f, unit * 0.10f)
                    close()
                }
                paint.shader = LinearGradient(0f, -unit * 0.44f, 0f, unit * 0.10f, outerColor, pal.bodyDark, Shader.TileMode.CLAMP)
                canvas.drawPath(earPath, paint)
                paint.shader = null
                if (backAlpha < 0.7f) {
                    val inner = Path().apply {
                        moveTo(-unit * 0.11f, unit * 0.05f)
                        lineTo(0f, -unit * 0.28f)
                        lineTo(unit * 0.11f, unit * 0.05f)
                        close()
                    }
                    paint.color = withAlpha(pal.earInner, ((1f - backAlpha) * 230).toInt())
                    canvas.drawPath(inner, paint)
                }
            }
            PetSpecies.GIRL, PetSpecies.BOY -> Unit
        }
        canvas.restore()
    }

    private fun drawTail(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        unit: Float,
        species: PetSpecies,
        pal: SpeciesPalette,
        pose: PetPoseState,
        sinY: Float,
        paint: Paint
    ) {
        val wagAngle = sin(pose.tailWag) * 26f
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(wagAngle - sinY * 18f)
        when (species) {
            PetSpecies.MOCHI -> {
                drawShadedSphere(canvas, 0f, -unit * 0.10f, unit * 0.18f, unit * 0.18f, pal.tailTip, pal.bodyMid, pal.bodyDark, paint)
            }
            PetSpecies.BOBA -> {
                drawShadedSphere(canvas, 0f, 0f, unit * 0.14f, unit * 0.14f, pal.bodyMid, pal.tailTip, Color.parseColor("#4E2B18"), paint)
            }
            PetSpecies.LULU -> {
                // Big fluffy fox tail!
                val path = Path().apply {
                    moveTo(0f, unit * 0.08f)
                    cubicTo(-unit * 0.34f, -unit * 0.04f, -unit * 0.36f, -unit * 0.42f, 0f, -unit * 0.48f)
                    cubicTo(unit * 0.30f, -unit * 0.40f, unit * 0.30f, -unit * 0.04f, 0f, unit * 0.08f)
                    close()
                }
                paint.shader = LinearGradient(0f, -unit * 0.48f, 0f, unit * 0.08f, pal.tailTip, pal.bodyDark, Shader.TileMode.CLAMP)
                canvas.drawPath(path, paint)
                paint.shader = null
            }
            PetSpecies.PIP -> {
                // Cute tiny teal sprout bob on Pip's back
                drawShadedSphere(canvas, 0f, 0f, unit * 0.10f, unit * 0.10f, pal.bodyLight, pal.tailTip, pal.bodyDark, paint)
            }
            PetSpecies.GIRL, PetSpecies.BOY -> Unit
        }
        canvas.restore()
    }

    private fun drawLeg(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        unit: Float,
        pal: SpeciesPalette,
        paint: Paint,
        isDark: Boolean
    ) {
        val mid = if (isDark) blendColor(pal.bodyMid, pal.bodyDark, 0.3f) else pal.bodyMid
        drawShadedSphere(canvas, cx, cy, unit * 0.17f, unit * 0.13f, pal.bodyLight, mid, pal.bodyDark, paint)
    }

    private fun drawArm(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        unit: Float,
        pal: SpeciesPalette,
        pose: PetPoseState,
        isRightArm: Boolean,
        isFar: Boolean,
        sinY: Float,
        paint: Paint
    ) {
        val dir = if (isRightArm) 1f else -1f
        val armAngle = when {
            isRightArm && pose.waveStrength > 0.02f -> {
                // Raised waving arm!
                -122f * pose.waveStrength + sin(pose.wavePhase) * 28f * pose.waveStrength
            }
            isRightArm && pose.kissAmount > 0.05f -> {
                // Raises paw near lips to blow a kiss ("pücük")!
                -92f * pose.kissAmount
            }
            pose.hugAmount > 0.05f -> {
                dir * (-42f + 22f * sin(pose.particleProgress * PI).toFloat())
            }
            pose.angryAmount > 0.05f -> {
                dir * (-38f - sin(pose.walkCycle * 3f) * 18f * pose.angryAmount)
            }
            else -> {
                dir * 26f + sin(pose.walkCycle) * 20f * dir
            }
        }
        val mid = if (isFar) blendColor(pal.bodyMid, pal.bodyDark, 0.25f) else pal.bodyMid

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(armAngle - sinY * 8f)
        drawShadedSphere(canvas, 0f, unit * 0.16f, unit * 0.14f, unit * 0.24f, pal.bodyLight, mid, pal.bodyDark, paint)
        canvas.restore()
    }

    private fun drawNeckAccessory(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        unit: Float,
        species: PetSpecies,
        pal: SpeciesPalette,
        sinY: Float,
        cosY: Float,
        pose: PetPoseState,
        paint: Paint
    ) {
        if (species == PetSpecies.PIP) return
        val bandRx = unit * 0.41f
        val bandRy = unit * (if (species == PetSpecies.BOBA) 0.14f else 0.09f)
        paint.color = pal.accessoryMain
        canvas.drawOval(RectF(cx - bandRx, cy - bandRy, cx + bandRx, cy + bandRy), paint)

        // Trailing scarf ends on Boba
        if (species == PetSpecies.BOBA) {
            canvas.save()
            val endX = cx + (if (cosY >= 0f) sinY else -sinY) * unit * 0.22f
            canvas.translate(endX, cy + unit * 0.04f)
            canvas.rotate(sin(pose.tailWag) * 10f + 12f)
            paint.color = pal.accessoryMain
            canvas.drawRoundRect(RectF(-unit * 0.08f, 0f, unit * 0.08f, unit * 0.26f), 10f, 10f, paint)
            canvas.restore()
        }

        // Front bell / star charm
        if (cosY > -0.2f && species != PetSpecies.BOBA) {
            val charmX = cx + sinY * bandRx * 0.72f
            val charmY = cy + unit * 0.08f
            paint.color = pal.accessoryAccent
            if (species == PetSpecies.LULU) {
                drawStar(canvas, charmX, charmY, unit * 0.10f, paint)
            } else {
                canvas.drawCircle(charmX, charmY, unit * 0.085f, paint)
                paint.color = Color.WHITE
                canvas.drawCircle(charmX - unit * 0.025f, charmY - unit * 0.025f, unit * 0.025f, paint)
            }
        }
    }

    private fun drawDaisySprout(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        unit: Float,
        pose: PetPoseState,
        paint: Paint
    ) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(sin(pose.tailWag * 0.7f) * 12f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(3f, unit * 0.06f)
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = Color.parseColor("#4CAF50")
        canvas.drawLine(0f, unit * 0.06f, 0f, -unit * 0.18f, paint)
        paint.style = Paint.Style.FILL

        // Petals
        paint.color = Color.WHITE
        val topY = -unit * 0.22f
        for (i in 0 until 5) {
            val a = (i / 5f) * 2f * PI.toFloat()
            canvas.drawCircle(cos(a) * unit * 0.11f, topY + sin(a) * unit * 0.11f, unit * 0.075f, paint)
        }
        paint.color = Color.parseColor("#FFD166")
        canvas.drawCircle(0f, topY, unit * 0.075f, paint)
        canvas.restore()
    }

    private fun drawEye(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        unit: Float,
        alpha: Float,
        pose: PetPoseState,
        isLeft: Boolean,
        faceWidthScale: Float,
        paint: Paint
    ) {
        val eyeColor = withAlpha(Color.parseColor("#2B1F36"), (alpha * 255).toInt())
        val isWinkingKiss = pose.kissAmount > 0.35f && !isLeft

        if (isWinkingKiss || pose.blinkAmount > 0.6f) {
            // Adorable happy winking arc!
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(2.5f, unit * 0.055f)
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = eyeColor
            val rx = unit * 0.09f * faceWidthScale
            canvas.drawArc(RectF(cx - rx, cy - unit * 0.04f, cx + rx, cy + unit * 0.06f), 200f, 140f, false, paint)
            paint.style = Paint.Style.FILL
            return
        }

        val rX = unit * 0.088f * faceWidthScale
        val rY = unit * 0.105f * (1f - pose.blinkAmount * 0.85f)
        paint.color = eyeColor
        canvas.drawOval(RectF(cx - rX, cy - rY, cx + rX, cy + rY), paint)

        // Glossy catchlight highlight
        paint.color = withAlpha(Color.WHITE, (alpha * 255).toInt())
        canvas.drawCircle(cx - rX * 0.28f + pose.lookX * unit * 0.02f, cy - rY * 0.34f, max(1.5f, rX * 0.34f), paint)

        // Furrowed angry eyebrows!
        if (pose.angryAmount > 0.08f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(2.5f, unit * 0.055f)
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(Color.parseColor("#3B1B24"), (alpha * pose.angryAmount * 255).toInt())
            val dir = if (isLeft) 1f else -1f
            canvas.drawLine(
                cx - dir * unit * 0.11f * faceWidthScale,
                cy - unit * 0.19f,
                cx + dir * unit * 0.10f * faceWidthScale,
                cy - unit * 0.11f,
                paint
            )
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawMouth(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        unit: Float,
        faceWidthScale: Float,
        alpha: Float,
        pose: PetPoseState,
        paint: Paint
    ) {
        when {
            pose.kissAmount > 0.2f -> {
                // Cute puckered "pücük" kiss lips!
                val scale = 0.7f + pose.kissAmount * 0.45f
                paint.color = withAlpha(Color.parseColor("#FF477E"), (alpha * 255).toInt())
                canvas.drawOval(
                    RectF(
                        cx - unit * 0.075f * scale * faceWidthScale,
                        cy - unit * 0.055f * scale,
                        cx + unit * 0.075f * scale * faceWidthScale,
                        cy + unit * 0.065f * scale
                    ),
                    paint
                )
                paint.color = withAlpha(Color.WHITE, (alpha * 180).toInt())
                canvas.drawCircle(cx - unit * 0.02f * faceWidthScale, cy - unit * 0.02f, max(1.2f, unit * 0.02f), paint)
            }
            pose.angryAmount > 0.2f -> {
                // Grumpy upside-down frown
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(2.2f, unit * 0.048f)
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = withAlpha(Color.parseColor("#3B1B24"), (alpha * 255).toInt())
                canvas.drawArc(
                    RectF(cx - unit * 0.11f * faceWidthScale, cy - unit * 0.01f, cx + unit * 0.11f * faceWidthScale, cy + unit * 0.10f),
                    200f,
                    140f,
                    false,
                    paint
                )
                paint.style = Paint.Style.FILL
            }
            pose.waveStrength > 0.2f -> {
                // Happy open "Hi!" smile
                paint.color = withAlpha(Color.parseColor("#FF6B81"), (alpha * 255).toInt())
                canvas.drawArc(
                    RectF(cx - unit * 0.11f * faceWidthScale, cy - unit * 0.06f, cx + unit * 0.11f * faceWidthScale, cy + unit * 0.11f),
                    0f,
                    180f,
                    true,
                    paint
                )
            }
            else -> {
                // Sweet classic kawaii "w" smile
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(2f, unit * 0.042f)
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = withAlpha(Color.parseColor("#3D2B3D"), (alpha * 255).toInt())
                val w = unit * 0.075f * faceWidthScale
                canvas.drawArc(RectF(cx - w * 1.1f, cy - unit * 0.04f, cx, cy + unit * 0.05f), 0f, 165f, false, paint)
                canvas.drawArc(RectF(cx, cy - unit * 0.04f, cx + w * 1.1f, cy + unit * 0.05f), 15f, 165f, false, paint)
                paint.style = Paint.Style.FILL
            }
        }
    }

    private fun drawAuraEffects(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        unit: Float,
        pose: PetPoseState,
        paint: Paint
    ) {
        val p = pose.particleProgress
        if (pose.hugAmount > 0.1f && p > 0f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(3f, unit * 0.08f * (1f - p))
            paint.color = withAlpha(Color.parseColor("#FF8552"), ((1f - p) * 140).toInt())
            canvas.drawCircle(cx, cy, unit * (0.9f + p * 0.9f), paint)
            paint.style = Paint.Style.FILL
        }
        if (pose.visitAmount > 0.1f && p > 0f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(3f, unit * 0.07f * (1f - p))
            paint.color = withAlpha(Color.parseColor("#2EC4B6"), ((1f - p) * 150).toInt())
            canvas.drawCircle(cx, cy, unit * (0.8f + p * 1.1f), paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawForegroundParticles(
        canvas: Canvas,
        bodyCx: Float,
        lipX: Float,
        lipY: Float,
        headCy: Float,
        unit: Float,
        pose: PetPoseState,
        paint: Paint
    ) {
        val p = pose.particleProgress.coerceIn(0f, 1f)
        val fade = (1f - p).coerceIn(0f, 1f)

        // Blowing kiss ("pücük") floating hearts straight from the lips!
        if (pose.kissAmount > 0.08f) {
            val kissP = if (p > 0.01f) p else 0.35f
            for (i in 0 until 6) {
                val localP = ((kissP + i * 0.14f) % 1f)
                val hx = lipX + sin(i * 1.4f + localP * 4f) * unit * (0.28f + localP * 0.55f) + localP * unit * 0.45f
                val hy = lipY - localP * unit * 1.05f
                val hSize = unit * (0.14f + (1f - localP) * 0.12f)
                paint.color = withAlpha(if (i % 2 == 0) Color.parseColor("#FF477E") else Color.parseColor("#FF85A1"), ((1f - localP) * 245).toInt())
                drawHeart(canvas, hx, hy, hSize, paint)
            }
        }

        // Angry steam puffs & red comic anger cross!
        if (pose.angryAmount > 0.1f) {
            val steamP = if (p > 0.01f) p else 0.4f
            for (i in 0 until 4) {
                val side = if (i % 2 == 0) -1f else 1f
                val sp = ((steamP + i * 0.22f) % 1f)
                val sx = bodyCx + side * unit * (0.58f + sp * 0.35f)
                val sy = headCy - unit * (0.10f + sp * 0.65f)
                paint.color = withAlpha(Color.WHITE, ((1f - sp) * 220).toInt())
                canvas.drawCircle(sx, sy, unit * (0.10f + sp * 0.10f), paint)
            }
            paint.color = withAlpha(Color.parseColor("#E63946"), (pose.angryAmount * 245).toInt())
            drawAngerMark(canvas, bodyCx + unit * 0.56f, headCy - unit * 0.52f, unit * 0.16f, paint)
        }

        // Wave / Greet confetti dots
        if (pose.waveStrength > 0.15f && p > 0f && p < 1f) {
            val colors = intArrayOf(
                Color.parseColor("#FFB703"),
                Color.parseColor("#FF5C8A"),
                Color.parseColor("#2EC4B6"),
                Color.parseColor("#8B5CF6")
            )
            for (i in 0 until 8) {
                val angle = (i / 8f) * 2f * PI.toFloat()
                val dist = unit * (0.72f + p * 0.85f)
                paint.color = withAlpha(colors[i % colors.size], (fade * 235).toInt())
                canvas.drawCircle(bodyCx + cos(angle) * dist, headCy + sin(angle) * dist * 0.7f, unit * 0.07f, paint)
            }
        }

        // Sparkle stars!
        if (pose.sparkleAmount > 0.1f) {
            val sp = if (p > 0.01f) p else 0.35f
            for (i in 0 until 6) {
                val angle = (i / 6f) * 2f * PI.toFloat() + sp * 3.5f
                val dist = unit * (0.78f + sin(sp * PI).toFloat() * 0.35f)
                val sx = bodyCx + cos(angle) * dist
                val sy = headCy + sin(angle) * dist * 0.72f
                paint.color = withAlpha(if (i % 2 == 0) Color.parseColor("#FFD166") else Color.parseColor("#A78BFA"), (max(0.25f, fade) * 245).toInt())
                drawStar(canvas, sx, sy, unit * 0.13f, paint)
            }
        }
    }

    private fun drawHeart(canvas: Canvas, cx: Float, cy: Float, size: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx, cy + size * 0.62f)
            cubicTo(cx - size * 1.15f, cy - size * 0.1f, cx - size * 0.8f, cy - size * 0.9f, cx, cy - size * 0.32f)
            cubicTo(cx + size * 0.8f, cy - size * 0.9f, cx + size * 1.15f, cy - size * 0.1f, cx, cy + size * 0.62f)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawStar(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val inner = radius * 0.34f
        val path = Path().apply {
            moveTo(cx, cy - radius)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + radius, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + radius)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - radius, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawAngerMark(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val prevStyle = paint.style
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(3f, r * 0.28f)
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawArc(RectF(cx - r * 1.3f, cy - r * 1.3f, cx - r * 0.1f, cy - r * 0.1f), 10f, 75f, false, paint)
        canvas.drawArc(RectF(cx + r * 0.1f, cy - r * 1.3f, cx + r * 1.3f, cy - r * 0.1f), 95f, 75f, false, paint)
        canvas.drawArc(RectF(cx + r * 0.1f, cy + r * 0.1f, cx + r * 1.3f, cy + r * 1.3f), 190f, 75f, false, paint)
        canvas.drawArc(RectF(cx - r * 1.3f, cy + r * 0.1f, cx - r * 0.1f, cy + r * 1.3f), 275f, 75f, false, paint)
        paint.style = prevStyle
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val r = (Color.red(c1) * (1f - t) + Color.red(c2) * t).toInt()
        val g = (Color.green(c1) * (1f - t) + Color.green(c2) * t).toInt()
        val b = (Color.blue(c1) * (1f - t) + Color.blue(c2) * t).toInt()
        return Color.rgb(r, g, b)
    }
}
