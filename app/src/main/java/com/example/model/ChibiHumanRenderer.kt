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
 * High-craft 3D-shaded chibi human renderer inspired by cozy hoodie sticker art.
 *
 * Key guarantees:
 * - Zero hardcoded pixel radii: every curve, stroke, and highlight scales cleanly with [unit]
 *   so 34dp thumbnails, large previews, and wide transparent widgets all look razor-sharp.
 * - Full 360° hair coverage: the back scalp and nape stay completely covered at EVERY yaw angle
 *   (-180°..+180°), including the side-to-back transition — no bald spots ever.
 * - 8 unmistakably distinct hairstyles (Wavy, Long, Bob, Ponytail, Messy, Short, Curly, Spiky)
 *   with warm espresso sticker outlines, inner strand lines, glossy anime highlights, and back views.
 * - Expressive chibi anatomy: soft rounded mochi-cheek face, subtle neck & chin shadow,
 *   rounded hoodie shoulders with hood drape, ribbed hem/cuffs, drawstring aglets, and cozy sneakers.
 */
object ChibiHumanRenderer {

    private val INK_COLOR = Color.parseColor("#3B2320")
    private val BLUSH_COLOR = Color.parseColor("#FF8DA1")
    private val BLUSH_ANGRY = Color.parseColor("#FF5252")
    private val EYE_DARK = Color.parseColor("#2A1816")
    private val DRAWSTRING_COLOR = Color.parseColor("#FFF8EE")
    private val SCRUNCHIE_COLOR = Color.parseColor("#FF6B81")

    fun drawHuman(
        canvas: Canvas,
        width: Float,
        height: Float,
        species: PetSpecies,
        style: AvatarStyle,
        pose: PetPoseState,
        transparentMode: Boolean
    ) {
        val isGirl = species == PetSpecies.GIRL
        val baseUnit = min(width * 0.42f, height * 0.34f).coerceAtLeast(16f)
        val unit = baseUnit * style.height.heightScale
        val widthMult = style.height.widthScale

        val travelRange = max(0f, (width * 0.5f) - baseUnit * 1.1f)
        val cx = width * 0.5f + pose.walkX.coerceIn(-1f, 1f) * travelRange
        val groundY = height * (if (transparentMode) 0.91f else 0.89f)
        val strideBob = abs(sin(pose.walkCycle)) * unit * 0.065f
        val hopPx = pose.hopOffset * unit * 0.40f

        val yawRad = (pose.yawDeg * PI / 180.0).toFloat()
        val sinY = sin(yawRad)
        val cosY = cos(yawRad) // +1 front, 0 side, -1 back

        // Smooth facing blend — face fades out cleanly before the back hair dome takes over at cosY <= 0.12f
        val isBackDominant = cosY <= 0.12f
        val faceVisible = ((cosY - 0.12f) / 0.28f).coerceIn(0f, 1f)

        val hair = style.hairColor
        val outfit = style.outfitColor
        val skin = style.skinTone
        val inkWidth = max(1.1f, baseUnit * 0.044f)
        val hairInk = blendColor(hair.shadowHex, INK_COLOR, 0.55f)
        val outfitInk = blendColor(outfit.darkHex, INK_COLOR, 0.48f)
        val skinInk = blendColor(skin.darkHex, INK_COLOR, 0.42f)

        val pantsColor = if (isGirl) Color.parseColor("#3E3D4B") else Color.parseColor("#4D5261")
        val pantsDark = darken(pantsColor, 0.22f)
        val shoeColor = if (isGirl) Color.parseColor("#7D444E") else Color.parseColor("#664E3D")
        val shoeSole = Color.parseColor("#F5ECE1")

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Ground contact shadow
        val shadowScale = (1f - pose.hopOffset * 0.32f).coerceIn(0.55f, 1f)
        val shadowW = baseUnit * 1.28f * shadowScale
        val shadowH = baseUnit * 0.22f * shadowScale
        paint.shader = RadialGradient(
            cx,
            groundY,
            shadowW * 0.58f,
            intArrayOf(
                Color.argb(if (transparentMode) 110 else 58, 45, 25, 42),
                Color.argb(0, 45, 25, 42)
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(
            RectF(cx - shadowW * 0.5f, groundY - shadowH * 0.5f, cx + shadowW * 0.5f, groundY + shadowH * 0.5f),
            paint
        )
        paint.shader = null

        // Background hug aura ring
        drawHumanAura(canvas, cx, groundY - unit * 1.05f, unit, pose, paint)

        // Transform anchored cleanly at the feet
        canvas.save()
        canvas.translate(cx, groundY - hopPx)
        val tilt = when {
            pose.angryAmount > 0.05f -> sin(pose.walkCycle * 3.5f) * 5.2f * pose.angryAmount
            pose.kissAmount > 0.05f -> 5.5f * pose.kissAmount * (if (sinY >= 0f) 1f else -1f)
            pose.waveStrength > 0.05f -> -3.0f * pose.waveStrength
            else -> sin(pose.walkCycle) * 2.2f * (if (abs(pose.walkCycle) > 0.01f) 1f else 0f)
        }
        canvas.rotate(tilt)
        canvas.scale(pose.squashX, pose.squashY)
        canvas.translate(0f, -(groundY - hopPx))

        // Cohesive cute chibi proportions (~1:1.15 head-to-body ratio)
        val legHeight = unit * when (style.height) {
            HeightType.TALL -> 0.54f
            HeightType.SHORT -> 0.39f
            HeightType.MEDIUM -> 0.46f
        }
        val bodyH = unit * when (style.height) {
            HeightType.TALL -> 0.68f
            HeightType.SHORT -> 0.58f
            HeightType.MEDIUM -> 0.62f
        }
        val bodyRx = unit * 0.44f * widthMult
        val feetY = groundY - hopPx - strideBob
        val hipY = feetY - legHeight
        val shoulderY = hipY - bodyH + unit * 0.06f
        val bodyCy = (hipY + shoulderY) * 0.5f

        val headRx = baseUnit * 0.59f
        val headRy = baseUnit * 0.54f
        val neckY = shoulderY - baseUnit * 0.03f
        val headCy = neckY - headRy * 0.78f

        // Depth anchors for arms/legs/ears
        val hipSpread = bodyRx * 0.42f * max(0.28f, abs(cosY))
        val leftLegX = if (abs(cosY) > 0.25f) -hipSpread * (if (cosY >= 0f) 1f else -1f) else -sinY * unit * 0.06f
        val rightLegX = if (abs(cosY) > 0.25f) hipSpread * (if (cosY >= 0f) 1f else -1f) else sinY * unit * 0.06f
        val leftZ = sinY
        val rightZ = -sinY
        val legSwingL = sin(pose.walkCycle) * unit * 0.14f
        val legSwingR = -sin(pose.walkCycle) * unit * 0.14f

        val shoulderSpread = bodyRx * 0.88f * max(0.25f, abs(cosY))
        val leftArmX = -shoulderSpread * (if (cosY >= 0f) 1f else -1f)
        val rightArmX = shoulderSpread * (if (cosY >= 0f) 1f else -1f)

        val earSpread = headRx * 0.94f * abs(cosY)
        val leftEarX = -earSpread * (if (cosY >= 0f) 1f else -1f)
        val rightEarX = earSpread * (if (cosY >= 0f) 1f else -1f)

        // 2. Back hair layer (ALWAYS rendered behind body & head — gives lush length & depth!)
        drawBackHairBehindBody(
            canvas = canvas,
            cx = 0f,
            headCy = headCy,
            headRx = headRx,
            headRy = headRy,
            shoulderY = shoulderY,
            hairStyle = style.hairStyle,
            hair = hair,
            hairInk = hairInk,
            inkWidth = inkWidth,
            sinY = sinY,
            cosY = cosY,
            isBackView = isBackDominant,
            paint = paint
        )

        // 3. Depth-sorted legs & sneakers
        val legW = unit * 0.135f * widthMult
        if (leftZ < rightZ) {
            drawChibiLeg(canvas, leftLegX, hipY - unit * 0.05f, feetY + max(0f, legSwingL * 0.3f) - max(0f, -legSwingL * 0.2f), legW, pantsDark, darken(shoeColor, 0.15f), shoeSole, inkWidth, paint)
            drawChibiLeg(canvas, rightLegX, hipY - unit * 0.05f, feetY + max(0f, legSwingR * 0.3f) - max(0f, -legSwingR * 0.2f), legW, pantsColor, shoeColor, shoeSole, inkWidth, paint)
        } else {
            drawChibiLeg(canvas, rightLegX, hipY - unit * 0.05f, feetY + max(0f, legSwingR * 0.3f) - max(0f, -legSwingR * 0.2f), legW, pantsDark, darken(shoeColor, 0.15f), shoeSole, inkWidth, paint)
            drawChibiLeg(canvas, leftLegX, hipY - unit * 0.05f, feetY + max(0f, legSwingL * 0.3f) - max(0f, -legSwingL * 0.2f), legW, pantsColor, shoeColor, shoeSole, inkWidth, paint)
        }

        // 4. Far arm (behind hoodie)
        val armPivotY = shoulderY + unit * 0.10f
        if (leftZ < rightZ) {
            drawChibiArm(canvas, leftArmX, armPivotY, unit, outfit, skin, outfitInk, skinInk, inkWidth, pose, isRightArm = false, isFar = true, sinY = sinY, isBackView = isBackDominant, paint = paint)
        } else {
            drawChibiArm(canvas, rightArmX, armPivotY, unit, outfit, skin, outfitInk, skinInk, inkWidth, pose, isRightArm = true, isFar = true, sinY = sinY, isBackView = isBackDominant, paint = paint)
        }

        // 5. Cozy Pullover Hoodie torso
        drawHoodie(
            canvas = canvas,
            cx = 0f,
            shoulderY = shoulderY,
            hipY = hipY,
            rx = bodyRx,
            h = bodyH,
            outfit = outfit,
            outfitInk = outfitInk,
            inkWidth = inkWidth,
            sinY = sinY,
            cosY = cosY,
            isBackView = isBackDominant,
            paint = paint
        )

        // 6. Neck + soft under-chin shadow (makes head sit naturally on hoodie!)
        if (!isBackDominant) {
            val neckW = baseUnit * 0.18f
            val neckH = baseUnit * 0.16f
            paint.color = skin.darkHex
            canvas.drawRoundRect(
                RectF(-neckW, neckY - neckH * 0.5f, neckW, shoulderY + baseUnit * 0.07f),
                neckW * 0.7f,
                neckW * 0.7f,
                paint
            )
            // Soft chin shadow cast on neck
            paint.color = withAlpha(INK_COLOR, 38)
            canvas.drawOval(RectF(-neckW * 1.1f, neckY - neckH * 0.25f, neckW * 1.1f, neckY + neckH * 0.42f), paint)
        }

        // 7. Near arm (in front of hoodie — waves, blows pücük kiss, or knocks!)
        if (leftZ < rightZ) {
            drawChibiArm(canvas, rightArmX, armPivotY, unit, outfit, skin, outfitInk, skinInk, inkWidth, pose, isRightArm = true, isFar = false, sinY = sinY, isBackView = isBackDominant, paint = paint)
        } else {
            drawChibiArm(canvas, leftArmX, armPivotY, unit, outfit, skin, outfitInk, skinInk, inkWidth, pose, isRightArm = false, isFar = false, sinY = sinY, isBackView = isBackDominant, paint = paint)
        }

        // If turned around, draw the LONG/WAVY/BOB back hair cascade OVER the hoodie shoulders (just like real hair!)
        if (isBackDominant && (style.hairStyle == HairStyle.LONG || style.hairStyle == HairStyle.WAVY || style.hairStyle == HairStyle.BOB)) {
            drawFullBackHairCascade(
                canvas = canvas,
                cx = 0f,
                headCy = headCy,
                headRx = headRx,
                headRy = headRy,
                shoulderY = shoulderY,
                hipY = hipY,
                hairStyle = style.hairStyle,
                hair = hair,
                hairInk = hairInk,
                inkWidth = inkWidth,
                sinY = sinY,
                paint = paint
            )
        }

        // 8. Ears (visible when not hidden by long back hair)
        val earsHiddenByHair = isBackDominant && (style.hairStyle == HairStyle.LONG || style.hairStyle == HairStyle.WAVY || style.hairStyle == HairStyle.BOB || style.hairStyle == HairStyle.CURLY)
        if (!earsHiddenByHair) {
            val earSize = baseUnit * 0.115f
            if (leftZ < rightZ) {
                drawChibiEar(canvas, leftEarX, headCy + headRy * 0.14f, earSize, skin, skinInk, inkWidth, paint)
                drawChibiEar(canvas, rightEarX, headCy + headRy * 0.14f, earSize, skin, skinInk, inkWidth, paint)
            } else {
                drawChibiEar(canvas, rightEarX, headCy + headRy * 0.14f, earSize, skin, skinInk, inkWidth, paint)
                drawChibiEar(canvas, leftEarX, headCy + headRy * 0.14f, earSize, skin, skinInk, inkWidth, paint)
            }
        }

        // 9. Rounded Chibi Head with soft mochi cheeks (wider lower cheeks than an egg oval!)
        drawChibiHead(canvas, 0f, headCy, headRx, headRy, skin, skinInk, inkWidth, isBackDominant, paint)

        // 10. Face (only when turned toward viewer)
        if (faceVisible > 0.04f) {
            val faceShiftX = sinY * headRx * 0.42f + pose.lookX * baseUnit * 0.11f
            val faceCy = headCy + headRy * 0.14f + pose.lookY * baseUnit * 0.04f
            val fw = max(0.30f, cosY)

            // Cute rosy blush cheeks with anime blush hash lines!
            val blushColor = if (pose.angryAmount > 0.3f) BLUSH_ANGRY else BLUSH_COLOR
            val blushAlpha = (faceVisible * min(215f, 118f + pose.kissAmount * 75f + pose.angryAmount * 50f)).toInt()
            val cheekOff = baseUnit * 0.31f * fw
            for (side in listOf(-1f, 1f)) {
                val bx = faceShiftX + side * cheekOff
                val by = faceCy + baseUnit * 0.13f
                paint.shader = RadialGradient(
                    bx, by, baseUnit * 0.11f,
                    intArrayOf(withAlpha(blushColor, blushAlpha), withAlpha(blushColor, 0)),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawOval(RectF(bx - baseUnit * 0.11f * fw, by - baseUnit * 0.065f, bx + baseUnit * 0.11f * fw, by + baseUnit * 0.065f), paint)
                paint.shader = null

                // Tiny cute /// blush ticks
                if (fw > 0.45f) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = max(1f, baseUnit * 0.020f)
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.color = withAlpha(blushColor, (faceVisible * 185).toInt())
                    for (t in -1..1) {
                        val tx = bx + t * baseUnit * 0.038f * fw
                        canvas.drawLine(tx - baseUnit * 0.012f, by + baseUnit * 0.024f, tx + baseUnit * 0.012f, by - baseUnit * 0.024f, paint)
                    }
                    paint.style = Paint.Style.FILL
                }
            }

            // Expressive glossy eyes (curved lid + lashes for Girl!)
            val eyeSpacing = baseUnit * 0.22f * fw
            val eyeY = faceCy - baseUnit * 0.01f
            val browColor = blendColor(hair.shadowHex, INK_COLOR, 0.35f)
            drawChibiEye(canvas, faceShiftX - eyeSpacing, eyeY, baseUnit, fw, faceVisible, isGirl, isLeft = true, browColor = browColor, pose = pose, paint = paint)
            drawChibiEye(canvas, faceShiftX + eyeSpacing, eyeY, baseUnit, fw, faceVisible, isGirl, isLeft = false, browColor = browColor, pose = pose, paint = paint)

            // Tiny cute nose
            paint.color = withAlpha(skinInk, (faceVisible * 145).toInt())
            canvas.drawCircle(faceShiftX + sinY * baseUnit * 0.03f, faceCy + baseUnit * 0.105f, max(1.0f, baseUnit * 0.020f), paint)

            // Mouth
            drawChibiMouth(canvas, faceShiftX, faceCy + baseUnit * 0.20f, baseUnit, fw, faceVisible, pose, paint)
        }

        // 11. Front Hair / Crown / Bangs / Side Locks OR Full 360° Back Hair Crown!
        if (isBackDominant) {
            drawBackHairCrown(
                canvas = canvas,
                cx = 0f,
                headCy = headCy,
                headRx = headRx,
                headRy = headRy,
                shoulderY = shoulderY,
                hipY = hipY,
                hairStyle = style.hairStyle,
                hair = hair,
                hairInk = hairInk,
                inkWidth = inkWidth,
                sinY = sinY,
                paint = paint
            )
        } else {
            drawFrontHairCrownAndBangs(
                canvas = canvas,
                cx = 0f,
                headCy = headCy,
                headRx = headRx,
                headRy = headRy,
                shoulderY = shoulderY,
                hairStyle = style.hairStyle,
                hair = hair,
                hairInk = hairInk,
                inkWidth = inkWidth,
                sinY = sinY,
                cosY = cosY,
                paint = paint
            )
        }

        val lipWorldX = cx + sinY * headRx * 0.56f + pose.lookX * baseUnit * 0.11f
        val lipWorldY = headCy + headRy * 0.34f
        val knockHandX = cx + rightArmX * 1.18f + baseUnit * 0.26f
        val knockHandY = shoulderY + unit * 0.08f

        canvas.restore()

        // 12. Foreground particles (hearts, knock ripples, steam, confetti, sparkles)
        drawHumanParticles(canvas, cx, lipWorldX, lipWorldY, knockHandX, knockHandY, headCy, baseUnit, pose, paint)
    }

    // -------------------------------------------------------------------------
    // HEAD & EARS
    // -------------------------------------------------------------------------

    private fun buildChibiHeadPath(cx: Float, cy: Float, rx: Float, ry: Float): Path {
        // Adorable slightly-wider-cheeks chibi head contour (like the user's stickers!)
        return Path().apply {
            moveTo(cx, cy - ry)
            cubicTo(cx + rx * 0.68f, cy - ry, cx + rx * 1.02f, cy - ry * 0.45f, cx + rx * 1.0f, cy + ry * 0.10f)
            cubicTo(cx + rx * 1.0f, cy + ry * 0.68f, cx + rx * 0.64f, cy + ry * 0.98f, cx, cy + ry * 1.0f)
            cubicTo(cx - rx * 0.64f, cy + ry * 0.98f, cx - rx * 1.0f, cy + ry * 0.68f, cx - rx * 1.0f, cy + ry * 0.10f)
            cubicTo(cx - rx * 1.02f, cy - ry * 0.45f, cx - rx * 0.68f, cy - ry, cx, cy - ry)
            close()
        }
    }

    private fun drawChibiHead(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        skin: SkinTone,
        skinInk: Int,
        inkWidth: Float,
        isBackView: Boolean,
        paint: Paint
    ) {
        val path = buildChibiHeadPath(cx, cy, rx, ry)
        paint.style = Paint.Style.FILL
        if (isBackView) {
            paint.color = skin.darkHex
        } else {
            paint.shader = RadialGradient(
                cx - rx * 0.25f,
                cy - ry * 0.22f,
                rx * 1.48f,
                intArrayOf(skin.lightHex, skin.midHex, skin.darkHex),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, paint)
        paint.shader = null

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = inkWidth
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = skinInk
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawChibiEar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        skin: SkinTone,
        skinInk: Int,
        inkWidth: Float,
        paint: Paint
    ) {
        paint.style = Paint.Style.FILL
        paint.color = skin.midHex
        canvas.drawCircle(cx, cy, radius, paint)
        paint.color = skin.darkHex
        canvas.drawCircle(cx, cy + radius * 0.06f, radius * 0.50f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = inkWidth * 0.9f
        paint.color = skinInk
        canvas.drawCircle(cx, cy, radius, paint)
        paint.style = Paint.Style.FILL
    }

    // -------------------------------------------------------------------------
    // HAIR: BACK LAYER (visible behind head & shoulders from front/side/back)
    // -------------------------------------------------------------------------

    private fun drawBackHairBehindBody(
        canvas: Canvas,
        cx: Float,
        headCy: Float,
        headRx: Float,
        headRy: Float,
        shoulderY: Float,
        hairStyle: HairStyle,
        hair: HairColor,
        hairInk: Int,
        inkWidth: Float,
        sinY: Float,
        cosY: Float,
        isBackView: Boolean,
        paint: Paint
    ) {
        val hairGrad = LinearGradient(
            cx, headCy - headRy * 1.2f,
            cx, shoulderY + headRy * 1.1f,
            intArrayOf(hair.highlightHex, hair.hex, hair.shadowHex),
            floatArrayOf(0f, 0.38f, 1f),
            Shader.TileMode.CLAMP
        )

        // Show ponytail puff + full back-head base peaking out behind head on front/3/4/side view!
        if (hairStyle == HairStyle.PONYTAIL && !isBackView) {
            val baseFill = Path().apply {
                addOval(RectF(cx - sinY * headRx * 0.10f - headRx * 1.07f, headCy - headRy * 1.08f, cx - sinY * headRx * 0.10f + headRx * 1.07f, headCy + headRy * 0.68f), Path.Direction.CW)
            }
            paint.color = hair.shadowHex
            canvas.drawPath(baseFill, paint)
            strokePath(canvas, baseFill, hairInk, inkWidth * 0.85f, paint)

            val sideOffset = if (abs(sinY) > 0.14f) -sinY * headRx * 1.05f else headRx * 0.72f
            val tieX = cx + sideOffset
            val tieY = headCy - headRy * 0.28f
            val tailDir = if (sideOffset >= 0f) 1f else -1f
            val tailPath = Path().apply {
                moveTo(tieX, tieY)
                cubicTo(tieX + tailDir * headRx * 0.58f, tieY - headRy * 0.10f, tieX + tailDir * headRx * 0.68f, tieY + headRy * 0.68f, tieX + tailDir * headRx * 0.34f, tieY + headRy * 1.22f)
                cubicTo(tieX + tailDir * headRx * 0.12f, tieY + headRy * 0.90f, tieX + tailDir * headRx * 0.08f, tieY + headRy * 0.42f, tieX, tieY + headRy * 0.22f)
                close()
            }
            paint.shader = hairGrad
            canvas.drawPath(tailPath, paint)
            paint.shader = null
            strokePath(canvas, tailPath, hairInk, inkWidth, paint)
            // Coral hair tie
            paint.color = SCRUNCHIE_COLOR
            canvas.drawOval(RectF(tieX - headRx * 0.16f, tieY - headRy * 0.12f, tieX + headRx * 0.16f, tieY + headRy * 0.12f), paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = inkWidth * 0.75f
            paint.color = INK_COLOR
            canvas.drawOval(RectF(tieX - headRx * 0.16f, tieY - headRy * 0.12f, tieX + headRx * 0.16f, tieY + headRy * 0.12f), paint)
            paint.style = Paint.Style.FILL
            return
        }

        // Only draw shoulder-cascading back hair here for long styles when NOT in back view
        // (in back view we draw it OVER the hoodie so it drapes naturally down her back!)
        if (isBackView) return

        val shift = -sinY * headRx * 0.14f
        when (hairStyle) {
            HairStyle.WAVY -> {
                val bottomY = shoulderY + headRy * 0.76f
                val p = buildWavyBackPath(cx + shift, headCy - headRy * 0.12f, headRx * 1.20f, bottomY, headRy)
                paint.shader = hairGrad
                canvas.drawPath(p, paint)
                paint.shader = null
                strokePath(canvas, p, hairInk, inkWidth, paint)
            }
            HairStyle.LONG -> {
                val bottomY = shoulderY + headRy * 1.05f
                val p = buildLongStraightBackPath(cx + shift, headCy - headRy * 0.16f, headRx * 1.15f, bottomY)
                paint.shader = hairGrad
                canvas.drawPath(p, paint)
                paint.shader = null
                strokePath(canvas, p, hairInk, inkWidth, paint)
            }
            HairStyle.BOB -> {
                val bottomY = headCy + headRy * 1.12f
                val p = buildBobBackPath(cx + shift, headCy - headRy * 0.35f, headRx * 1.18f, bottomY)
                paint.shader = hairGrad
                canvas.drawPath(p, paint)
                paint.shader = null
                strokePath(canvas, p, hairInk, inkWidth, paint)
            }
            HairStyle.CURLY -> {
                val p = buildCurlyCloudPath(cx + shift, headCy - headRy * 0.05f, headRx * 1.26f, headRy * 1.14f)
                paint.shader = hairGrad
                canvas.drawPath(p, paint)
                paint.shader = null
                strokePath(canvas, p, hairInk, inkWidth, paint)
            }
            HairStyle.MESSY, HairStyle.SHORT, HairStyle.SPIKY -> {
                // Subtle nape/back-rim behind ears so head never floats cleanly bare
                val p = Path().apply {
                    addOval(RectF(cx + shift - headRx * 1.07f, headCy - headRy * 1.08f, cx + shift + headRx * 1.07f, headCy + headRy * 0.56f), Path.Direction.CW)
                }
                paint.color = hair.shadowHex
                canvas.drawPath(p, paint)
                strokePath(canvas, p, hairInk, inkWidth * 0.85f, paint)
            }
            HairStyle.PONYTAIL -> Unit
        }
    }

    // -------------------------------------------------------------------------
    // HAIR: FULL BACK VIEW (100% scalp + nape covered — ZERO baldness ever!)
    // -------------------------------------------------------------------------

    private fun drawFullBackHairCascade(
        canvas: Canvas,
        cx: Float,
        headCy: Float,
        headRx: Float,
        headRy: Float,
        shoulderY: Float,
        hipY: Float,
        hairStyle: HairStyle,
        hair: HairColor,
        hairInk: Int,
        inkWidth: Float,
        sinY: Float,
        paint: Paint
    ) {
        val shift = -sinY * headRx * 0.08f
        val topY = headCy - headRy * 0.35f
        val bottomY = when (hairStyle) {
            HairStyle.LONG -> hipY - headRy * 0.10f
            HairStyle.WAVY -> shoulderY + (hipY - shoulderY) * 0.68f
            else -> headCy + headRy * 1.18f // BOB
        }
        val path = when (hairStyle) {
            HairStyle.LONG -> buildLongStraightBackPath(cx + shift, topY, headRx * 1.14f, bottomY)
            HairStyle.WAVY -> buildWavyBackPath(cx + shift, topY, headRx * 1.22f, bottomY, headRy)
            else -> buildBobBackPath(cx + shift, topY, headRx * 1.18f, bottomY)
        }

        paint.shader = LinearGradient(
            cx, headCy - headRy * 1.0f,
            cx, bottomY,
            intArrayOf(hair.highlightHex, hair.hex, hair.shadowHex),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, paint)
        paint.shader = null
        strokePath(canvas, path, hairInk, inkWidth, paint)

        // Inner vertical/wavy hair strand lines for authentic illustration detail
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1f, inkWidth * 0.52f)
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(hair.shadowHex, 150)
        for (i in -2..2) {
            val sx = cx + shift + i * headRx * 0.32f
            val strand = Path()
            if (hairStyle == HairStyle.WAVY) {
                val midY = (headCy + bottomY) * 0.52f
                strand.moveTo(sx, headCy + headRy * 0.25f)
                strand.cubicTo(sx + headRx * 0.14f, midY - headRy * 0.15f, sx - headRx * 0.14f, midY + headRy * 0.25f, sx + headRx * 0.05f, bottomY - headRy * 0.16f)
            } else {
                strand.moveTo(sx, headCy + headRy * 0.20f)
                strand.lineTo(sx, bottomY - headRy * 0.16f)
            }
            canvas.drawPath(strand, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawBackHairCrown(
        canvas: Canvas,
        cx: Float,
        headCy: Float,
        headRx: Float,
        headRy: Float,
        shoulderY: Float,
        hipY: Float,
        hairStyle: HairStyle,
        hair: HairColor,
        hairInk: Int,
        inkWidth: Float,
        sinY: Float,
        paint: Paint
    ) {
        val grad = LinearGradient(
            cx - headRx * 0.4f, headCy - headRy * 1.15f,
            cx + headRx * 0.4f, headCy + headRy * 1.05f,
            intArrayOf(hair.highlightHex, hair.hex, hair.shadowHex),
            floatArrayOf(0f, 0.46f, 1f),
            Shader.TileMode.CLAMP
        )
        val shift = -sinY * headRx * 0.06f

        when (hairStyle) {
            HairStyle.LONG, HairStyle.WAVY, HairStyle.BOB -> {
                // Smooth seamless upper skull dome connecting directly into the back cascade (ZERO skin gap!)
                val dome = buildFullSkullHairPath(cx + shift, headCy, headRx * 1.11f, headRy * 1.13f, bottomDrop = 1.02f)
                paint.shader = grad
                canvas.drawPath(dome, paint)
                paint.shader = null
                // Outline only upper crown arc so it flows seamlessly into the cascade below
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = inkWidth
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = hairInk
                canvas.drawArc(
                    RectF(cx + shift - headRx * 1.11f, headCy - headRy * 1.13f, cx + shift + headRx * 1.11f, headCy + headRy * 0.90f),
                    175f,
                    190f,
                    false,
                    paint
                )
                paint.style = Paint.Style.FILL
                // Glossy anime halo shine band across the back of the head!
                drawAnimeShineBand(canvas, cx + shift, headCy - headRy * 0.30f, headRx * 0.92f, headRy * 0.32f, hair.highlightHex, paint)
                // Re-stamp gentle center part line at top
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(1f, inkWidth * 0.55f)
                paint.color = withAlpha(hair.shadowHex, 130)
                canvas.drawLine(cx + shift, headCy - headRy * 1.06f, cx + shift, headCy - headRy * 0.55f, paint)
                paint.style = Paint.Style.FILL
            }
            HairStyle.PONYTAIL -> {
                // Full neat swept-up back head covering 100% down to nape
                val dome = buildFullSkullHairPath(cx + shift, headCy, headRx * 1.09f, headRy * 1.10f, bottomDrop = 1.00f)
                paint.shader = grad
                canvas.drawPath(dome, paint)
                paint.shader = null
                strokePath(canvas, dome, hairInk, inkWidth, paint)
                drawAnimeShineBand(canvas, cx + shift, headCy - headRy * 0.32f, headRx * 0.85f, headRy * 0.28f, hair.highlightHex, paint)

                // Upward swept hair lines converging into the scrunchie
                val tieX = cx + shift
                val tieY = headCy - headRy * 0.04f
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(1f, inkWidth * 0.48f)
                paint.color = withAlpha(hair.shadowHex, 140)
                for (i in -2..2) {
                    canvas.drawLine(cx + shift + i * headRx * 0.30f, headCy + headRy * 0.88f, tieX + i * headRx * 0.06f, tieY + headRy * 0.1f, paint)
                }
                paint.style = Paint.Style.FILL

                // Big swinging ponytail cascading down her back!
                val tailBottom = shoulderY + (hipY - shoulderY) * 0.36f
                val tailPath = Path().apply {
                    moveTo(tieX - headRx * 0.16f, tieY)
                    cubicTo(tieX - headRx * 0.62f, tieY + headRy * 0.25f, tieX - headRx * 0.68f, tailBottom - headRy * 0.22f, tieX, tailBottom)
                    cubicTo(tieX + headRx * 0.68f, tailBottom - headRy * 0.22f, tieX + headRx * 0.62f, tieY + headRy * 0.25f, tieX + headRx * 0.16f, tieY)
                    close()
                }
                paint.shader = grad
                canvas.drawPath(tailPath, paint)
                paint.shader = null
                strokePath(canvas, tailPath, hairInk, inkWidth, paint)

                // Cute coral scrunchie right at the center!
                paint.color = SCRUNCHIE_COLOR
                canvas.drawOval(RectF(tieX - headRx * 0.20f, tieY - headRy * 0.13f, tieX + headRx * 0.20f, tieY + headRy * 0.13f), paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = inkWidth * 0.8f
                paint.color = INK_COLOR
                canvas.drawOval(RectF(tieX - headRx * 0.20f, tieY - headRy * 0.13f, tieX + headRx * 0.20f, tieY + headRy * 0.13f), paint)
                paint.style = Paint.Style.FILL
            }
            HairStyle.CURLY -> {
                // Full cloud of cozy curls completely covering the back of the head!
                val cloud = buildCurlyCloudPath(cx + shift, headCy - headRy * 0.02f, headRx * 1.24f, headRy * 1.18f)
                paint.shader = grad
                canvas.drawPath(cloud, paint)
                paint.shader = null
                strokePath(canvas, cloud, hairInk, inkWidth, paint)
                drawCurlSpirals(canvas, cx + shift, headCy, headRx, headRy, hair.shadowHex, hair.highlightHex, inkWidth, paint)
            }
            HairStyle.MESSY -> {
                val dome = buildMessyBackPath(cx + shift, headCy, headRx * 1.14f, headRy * 1.16f)
                paint.shader = grad
                canvas.drawPath(dome, paint)
                paint.shader = null
                strokePath(canvas, dome, hairInk, inkWidth, paint)
                drawAnimeShineBand(canvas, cx + shift, headCy - headRy * 0.34f, headRx * 0.84f, headRy * 0.24f, hair.highlightHex, paint)
            }
            HairStyle.SPIKY -> {
                val dome = buildSpikyBackPath(cx + shift, headCy, headRx * 1.18f, headRy * 1.28f)
                paint.shader = grad
                canvas.drawPath(dome, paint)
                paint.shader = null
                strokePath(canvas, dome, hairInk, inkWidth, paint)
                drawAnimeShineBand(canvas, cx + shift, headCy - headRy * 0.32f, headRx * 0.80f, headRy * 0.24f, hair.highlightHex, paint)
            }
            HairStyle.SHORT -> {
                // Clean, tidy tapered short haircut covering nape smoothly
                val dome = buildShortBackPath(cx + shift, headCy, headRx * 1.08f, headRy * 1.10f)
                paint.shader = grad
                canvas.drawPath(dome, paint)
                paint.shader = null
                strokePath(canvas, dome, hairInk, inkWidth, paint)
                drawAnimeShineBand(canvas, cx + shift, headCy - headRy * 0.32f, headRx * 0.82f, headRy * 0.22f, hair.highlightHex, paint)
            }
        }
    }

    // -------------------------------------------------------------------------
    // HAIR: FRONT & SIDE PROFILE (8 completely distinct silhouettes!)
    // -------------------------------------------------------------------------

    private fun drawFrontHairCrownAndBangs(
        canvas: Canvas,
        cx: Float,
        headCy: Float,
        headRx: Float,
        headRy: Float,
        shoulderY: Float,
        hairStyle: HairStyle,
        hair: HairColor,
        hairInk: Int,
        inkWidth: Float,
        sinY: Float,
        cosY: Float,
        paint: Paint
    ) {
        val grad = LinearGradient(
            cx - headRx, headCy - headRy * 1.25f,
            cx + headRx, headCy + headRy * 0.45f,
            intArrayOf(hair.highlightHex, hair.hex, hair.shadowHex),
            floatArrayOf(0f, 0.44f, 1f),
            Shader.TileMode.CLAMP
        )
        val shift = sinY * headRx * 0.30f

        paint.shader = grad
        when (hairStyle) {
            HairStyle.WAVY -> {
                // Iconic sticker-girl center-parted flowing curtain bangs + wavy cheek-framing locks!
                val p = Path().apply {
                    // Left flowing lock past shoulder
                    moveTo(cx - headRx * 1.12f, headCy + headRy * 0.35f)
                    cubicTo(cx - headRx * 1.24f, headCy - headRy * 0.48f, cx - headRx * 0.88f, headCy - headRy * 1.18f, cx + shift * 0.2f, headCy - headRy * 1.18f)
                    cubicTo(cx + headRx * 0.88f, headCy - headRy * 1.18f, cx + headRx * 1.24f, headCy - headRy * 0.48f, cx + headRx * 1.12f, headCy + headRy * 0.35f)
                    // Right curving lock back up into parted bangs
                    cubicTo(cx + headRx * 1.04f, headCy + headRy * 0.05f, cx + headRx * 0.94f, headCy - headRy * 0.35f, cx + headRx * 0.72f + shift * 0.5f, headCy - headRy * 0.40f)
                    cubicTo(cx + headRx * 0.42f + shift, headCy - headRy * 0.46f, cx + headRx * 0.16f + shift, headCy - headRy * 0.68f, cx + shift, headCy - headRy * 0.82f)
                    cubicTo(cx - headRx * 0.16f + shift, headCy - headRy * 0.68f, cx - headRx * 0.42f + shift, headCy - headRy * 0.46f, cx - headRx * 0.72f + shift * 0.5f, headCy - headRy * 0.40f)
                    cubicTo(cx - headRx * 0.94f, headCy - headRy * 0.35f, cx - headRx * 1.04f, headCy + headRy * 0.05f, cx - headRx * 1.12f, headCy + headRy * 0.35f)
                    close()
                }
                canvas.drawPath(p, paint)
                paint.shader = null
                strokePath(canvas, p, hairInk, inkWidth, paint)

                // Soft wavy side-framing ribbons hugging her cheeks
                drawSideLock(canvas, cx - headRx * 0.96f, headCy - headRy * 0.12f, shoulderY + headRy * 0.36f, -headRx * 0.16f, headRx * 0.18f, hair, hairInk, inkWidth, wavy = true, paint = paint)
                drawSideLock(canvas, cx + headRx * 0.96f, headCy - headRy * 0.12f, shoulderY + headRy * 0.36f, headRx * 0.16f, headRx * 0.18f, hair, hairInk, inkWidth, wavy = true, paint = paint)
                drawAnimeShineBand(canvas, cx + shift * 0.25f, headCy - headRy * 0.68f, headRx * 0.78f, headRy * 0.22f, hair.highlightHex, paint)
            }

            HairStyle.LONG -> {
                // Sleek straight curtain hair with crisp straight-across wispy bangs!
                val p = Path().apply {
                    moveTo(cx - headRx * 1.10f, headCy + headRy * 0.18f)
                    cubicTo(cx - headRx * 1.18f, headCy - headRy * 0.55f, cx - headRx * 0.85f, headCy - headRy * 1.16f, cx, headCy - headRy * 1.16f)
                    cubicTo(cx + headRx * 0.85f, headCy - headRy * 1.16f, cx + headRx * 1.18f, headCy - headRy * 0.55f, cx + headRx * 1.10f, headCy + headRy * 0.18f)
                    lineTo(cx + headRx * 0.82f, headCy - headRy * 0.34f)
                    // Straight wispy fringe splits
                    lineTo(cx + headRx * 0.44f + shift * 0.8f, headCy - headRy * 0.28f)
                    lineTo(cx + headRx * 0.24f + shift * 0.9f, headCy - headRy * 0.48f)
                    lineTo(cx + headRx * 0.08f + shift, headCy - headRy * 0.28f)
                    lineTo(cx - headRx * 0.14f + shift, headCy - headRy * 0.48f)
                    lineTo(cx - headRx * 0.38f + shift * 0.8f, headCy - headRy * 0.28f)
                    lineTo(cx - headRx * 0.82f, headCy - headRy * 0.34f)
                    close()
                }
                canvas.drawPath(p, paint)
                paint.shader = null
                strokePath(canvas, p, hairInk, inkWidth, paint)

                // Long sleek straight side curtains reaching well past shoulders
                drawSideLock(canvas, cx - headRx * 0.98f, headCy - headRy * 0.12f, shoulderY + headRy * 0.86f, -headRx * 0.04f, headRx * 0.16f, hair, hairInk, inkWidth, wavy = false, paint = paint)
                drawSideLock(canvas, cx + headRx * 0.98f, headCy - headRy * 0.12f, shoulderY + headRy * 0.86f, headRx * 0.04f, headRx * 0.16f, hair, hairInk, inkWidth, wavy = false, paint = paint)
                drawAnimeShineBand(canvas, cx + shift * 0.2f, headCy - headRy * 0.68f, headRx * 0.80f, headRy * 0.20f, hair.highlightHex, paint)
            }

            HairStyle.BOB -> {
                // Iconic rounded chin-length C-curl bob + crisp blunt straight bangs!
                val p = Path().apply {
                    moveTo(cx - headRx * 1.14f, headCy + headRy * 0.56f)
                    cubicTo(cx - headRx * 1.24f, headCy - headRy * 0.35f, cx - headRx * 0.88f, headCy - headRy * 1.14f, cx, headCy - headRy * 1.14f)
                    cubicTo(cx + headRx * 0.88f, headCy - headRy * 1.14f, cx + headRx * 1.24f, headCy - headRy * 0.35f, cx + headRx * 1.14f, headCy + headRy * 0.56f)
                    // Right C-curl tucking neatly at jawline!
                    cubicTo(cx + headRx * 0.98f, headCy + headRy * 0.72f, cx + headRx * 0.86f, headCy + headRy * 0.36f, cx + headRx * 0.88f, headCy - headRy * 0.20f)
                    // Neat straight blunt bangs across brow
                    quadTo(cx + shift * 0.5f, headCy - headRy * 0.30f, cx - headRx * 0.88f, headCy - headRy * 0.20f)
                    // Left C-curl tucking neatly at jawline!
                    cubicTo(cx - headRx * 0.86f, headCy + headRy * 0.36f, cx - headRx * 0.98f, headCy + headRy * 0.72f, cx - headRx * 1.14f, headCy + headRy * 0.56f)
                    close()
                }
                canvas.drawPath(p, paint)
                paint.shader = null
                strokePath(canvas, p, hairInk, inkWidth, paint)
                drawAnimeShineBand(canvas, cx + shift * 0.2f, headCy - headRy * 0.64f, headRx * 0.82f, headRy * 0.20f, hair.highlightHex, paint)
            }

            HairStyle.PONYTAIL -> {
                // Sleek pulled-back crown with sweet side-swept bangs
                val p = Path().apply {
                    moveTo(cx - headRx * 1.04f, headCy - headRy * 0.08f)
                    cubicTo(cx - headRx * 1.10f, headCy - headRy * 0.68f, cx - headRx * 0.76f, headCy - headRy * 1.14f, cx, headCy - headRy * 1.14f)
                    cubicTo(cx + headRx * 0.76f, headCy - headRy * 1.14f, cx + headRx * 1.10f, headCy - headRy * 0.68f, cx + headRx * 1.04f, headCy - headRy * 0.08f)
                    // Elegant diagonal side-swept fringe
                    cubicTo(cx + headRx * 0.62f + shift, headCy - headRy * 0.45f, cx + headRx * 0.05f + shift, headCy - headRy * 0.72f, cx - headRx * 0.42f + shift, headCy - headRy * 0.28f)
                    cubicTo(cx - headRx * 0.72f, headCy - headRy * 0.45f, cx - headRx * 0.96f, headCy - headRy * 0.24f, cx - headRx * 1.04f, headCy - headRy * 0.08f)
                    close()
                }
                canvas.drawPath(p, paint)
                paint.shader = null
                strokePath(canvas, p, hairInk, inkWidth, paint)
                drawAnimeShineBand(canvas, cx + shift * 0.2f, headCy - headRy * 0.70f, headRx * 0.72f, headRy * 0.20f, hair.highlightHex, paint)
            }

            HairStyle.MESSY -> {
                // Signature anime boy bedhead (inspired by the user's mustard-hoodie boy sticker!)
                val p = Path().apply {
                    moveTo(cx - headRx * 1.10f, headCy - headRy * 0.06f)
                    lineTo(cx - headRx * 1.24f, headCy - headRy * 0.34f)
                    quadTo(cx - headRx * 1.08f, headCy - headRy * 0.66f, cx - headRx * 1.14f, headCy - headRy * 0.86f)
                    quadTo(cx - headRx * 0.80f, headCy - headRy * 1.06f, cx - headRx * 0.48f, headCy - headRy * 1.22f)
                    quadTo(cx - headRx * 0.16f, headCy - headRy * 1.14f, cx + headRx * 0.06f, headCy - headRy * 1.28f)
                    quadTo(cx + headRx * 0.34f, headCy - headRy * 1.12f, cx + headRx * 0.66f, headCy - headRy * 1.16f)
                    quadTo(cx + headRx * 0.96f, headCy - headRy * 0.92f, cx + headRx * 1.20f, headCy - headRy * 0.68f)
                    lineTo(cx + headRx * 1.10f, headCy - headRy * 0.30f)
                    lineTo(cx + headRx * 1.08f, headCy - headRy * 0.06f)
                    // Layered tousled bangs dipping gently across forehead
                    lineTo(cx + headRx * 0.84f, headCy - headRy * 0.24f)
                    lineTo(cx + headRx * 0.54f + shift * 0.8f, headCy - headRy * 0.18f)
                    lineTo(cx + headRx * 0.36f + shift * 0.9f, headCy - headRy * 0.44f)
                    lineTo(cx + headRx * 0.08f + shift, headCy - headRy * 0.16f)
                    lineTo(cx - headRx * 0.18f + shift, headCy - headRy * 0.46f)
                    lineTo(cx - headRx * 0.48f + shift * 0.8f, headCy - headRy * 0.18f)
                    lineTo(cx - headRx * 0.82f, headCy - headRy * 0.28f)
                    close()
                }
                canvas.drawPath(p, paint)
                paint.shader = null
                strokePath(canvas, p, hairInk, inkWidth, paint)
                drawAnimeShineBand(canvas, cx + shift * 0.2f, headCy - headRy * 0.68f, headRx * 0.72f, headRy * 0.18f, hair.highlightHex, paint)
            }

            HairStyle.SHORT -> {
                // Clean, neat rounded short crop with soft side-part (super distinct from Messy & Spiky!)
                val p = Path().apply {
                    moveTo(cx - headRx * 1.04f, headCy - headRy * 0.12f)
                    cubicTo(cx - headRx * 1.08f, headCy - headRy * 0.72f, cx - headRx * 0.72f, headCy - headRy * 1.12f, cx, headCy - headRy * 1.12f)
                    cubicTo(cx + headRx * 0.72f, headCy - headRy * 1.12f, cx + headRx * 1.08f, headCy - headRy * 0.72f, cx + headRx * 1.04f, headCy - headRy * 0.12f)
                    // Tidy curved side-part fringe
                    cubicTo(cx + headRx * 0.78f, headCy - headRy * 0.38f, cx + headRx * 0.32f + shift, headCy - headRy * 0.44f, cx - headRx * 0.18f + shift, headCy - headRy * 0.56f)
                    cubicTo(cx - headRx * 0.56f + shift * 0.5f, headCy - headRy * 0.36f, cx - headRx * 0.86f, headCy - headRy * 0.32f, cx - headRx * 1.04f, headCy - headRy * 0.12f)
                    close()
                }
                canvas.drawPath(p, paint)
                paint.shader = null
                strokePath(canvas, p, hairInk, inkWidth, paint)
                drawAnimeShineBand(canvas, cx + shift * 0.2f, headCy - headRy * 0.72f, headRx * 0.68f, headRy * 0.18f, hair.highlightHex, paint)
            }

            HairStyle.CURLY -> {
                // Lush cloud of overlapping soft rounded curls framing face nicely!
                val cloud = Path().apply {
                    moveTo(cx - headRx * 1.06f, headCy + headRy * 0.10f)
                    cubicTo(cx - headRx * 1.38f, headCy - headRy * 0.12f, cx - headRx * 1.32f, headCy - headRy * 0.68f, cx - headRx * 1.02f, headCy - headRy * 0.82f)
                    cubicTo(cx - headRx * 1.04f, headCy - headRy * 1.18f, cx - headRx * 0.58f, headCy - headRy * 1.34f, cx - headRx * 0.28f, headCy - headRy * 1.18f)
                    cubicTo(cx - headRx * 0.12f, headCy - headRy * 1.42f, cx + headRx * 0.30f, headCy - headRy * 1.38f, cx + headRx * 0.44f, headCy - headRy * 1.16f)
                    cubicTo(cx + headRx * 0.76f, headCy - headRy * 1.30f, cx + headRx * 1.12f, headCy - headRy * 1.06f, cx + headRx * 1.06f, headCy - headRy * 0.76f)
                    cubicTo(cx + headRx * 1.36f, headCy - headRy * 0.62f, cx + headRx * 1.38f, headCy - headRy * 0.08f, cx + headRx * 1.06f, headCy + headRy * 0.10f)
                    // Scalloped curly bangs dipping over forehead
                    quadTo(cx + headRx * 0.82f, headCy - headRy * 0.26f, cx + headRx * 0.54f + shift * 0.6f, headCy - headRy * 0.34f)
                    quadTo(cx + headRx * 0.24f + shift, headCy - headRy * 0.18f, cx + shift, headCy - headRy * 0.38f)
                    quadTo(cx - headRx * 0.28f + shift, headCy - headRy * 0.18f, cx - headRx * 0.56f + shift * 0.6f, headCy - headRy * 0.34f)
                    quadTo(cx - headRx * 0.82f, headCy - headRy * 0.26f, cx - headRx * 1.06f, headCy + headRy * 0.10f)
                    close()
                }
                canvas.drawPath(cloud, paint)
                paint.shader = null
                strokePath(canvas, cloud, hairInk, inkWidth, paint)
                drawCurlSpirals(canvas, cx + shift * 0.2f, headCy - headRy * 0.52f, headRx * 0.85f, headRy * 0.55f, hair.shadowHex, hair.highlightHex, inkWidth, paint)
            }

            HairStyle.SPIKY -> {
                // Bold dramatic upward-fanning anime spikes (unmistakable silhouette!)
                val p = Path().apply {
                    moveTo(cx - headRx * 1.04f, headCy - headRy * 0.08f)
                    lineTo(cx - headRx * 1.38f, headCy - headRy * 0.42f)
                    lineTo(cx - headRx * 1.02f, headCy - headRy * 0.58f)
                    lineTo(cx - headRx * 1.24f, headCy - headRy * 1.08f)
                    lineTo(cx - headRx * 0.68f, headCy - headRy * 0.96f)
                    lineTo(cx - headRx * 0.52f, headCy - headRy * 1.48f)
                    lineTo(cx - headRx * 0.14f, headCy - headRy * 1.08f)
                    lineTo(cx + headRx * 0.18f, headCy - headRy * 1.54f)
                    lineTo(cx + headRx * 0.46f, headCy - headRy * 1.06f)
                    lineTo(cx + headRx * 0.92f, headCy - headRy * 1.38f)
                    lineTo(cx + headRx * 0.90f, headCy - headRy * 0.84f)
                    lineTo(cx + headRx * 1.38f, headCy - headRy * 0.72f)
                    lineTo(cx + headRx * 1.04f, headCy - headRy * 0.08f)
                    // Sharp dynamic brow spikes
                    lineTo(cx + headRx * 0.72f, headCy - headRy * 0.36f)
                    lineTo(cx + headRx * 0.46f + shift * 0.8f, headCy - headRy * 0.14f)
                    lineTo(cx + headRx * 0.18f + shift, headCy - headRy * 0.46f)
                    lineTo(cx - headRx * 0.08f + shift, headCy - headRy * 0.14f)
                    lineTo(cx - headRx * 0.38f + shift * 0.8f, headCy - headRy * 0.48f)
                    lineTo(cx - headRx * 0.68f, headCy - headRy * 0.18f)
                    close()
                }
                canvas.drawPath(p, paint)
                paint.shader = null
                strokePath(canvas, p, hairInk, inkWidth, paint)
                drawAnimeShineBand(canvas, cx + shift * 0.15f, headCy - headRy * 0.72f, headRx * 0.68f, headRy * 0.18f, hair.highlightHex, paint)
            }
        }
    }

    // --- Shared Hair Silhouette Builders ---

    private fun buildFullSkullHairPath(cx: Float, cy: Float, rx: Float, ry: Float, bottomDrop: Float): Path {
        return Path().apply {
            moveTo(cx, cy - ry)
            cubicTo(cx + rx * 0.72f, cy - ry, cx + rx * 1.04f, cy - ry * 0.42f, cx + rx * 1.0f, cy + ry * 0.15f)
            cubicTo(cx + rx * 0.96f, cy + ry * 0.78f, cx + rx * 0.56f, cy + ry * bottomDrop, cx, cy + ry * bottomDrop)
            cubicTo(cx - rx * 0.56f, cy + ry * bottomDrop, cx - rx * 0.96f, cy + ry * 0.78f, cx - rx * 1.0f, cy + ry * 0.15f)
            cubicTo(cx - rx * 1.04f, cy - ry * 0.42f, cx - rx * 0.72f, cy - ry, cx, cy - ry)
            close()
        }
    }

    private fun buildWavyBackPath(cx: Float, topY: Float, halfW: Float, bottomY: Float, unit: Float): Path {
        val h = bottomY - topY
        return Path().apply {
            moveTo(cx - halfW * 0.88f, topY)
            cubicTo(cx - halfW * 1.12f, topY + h * 0.30f, cx - halfW * 0.96f, topY + h * 0.56f, cx - halfW * 1.16f, topY + h * 0.82f)
            cubicTo(cx - halfW * 1.06f, bottomY + unit * 0.04f, cx - halfW * 0.58f, bottomY - unit * 0.10f, cx - halfW * 0.24f, bottomY + unit * 0.06f)
            quadTo(cx, bottomY - unit * 0.06f, cx + halfW * 0.24f, bottomY + unit * 0.06f)
            cubicTo(cx + halfW * 0.58f, bottomY - unit * 0.10f, cx + halfW * 1.06f, bottomY + unit * 0.04f, cx + halfW * 1.16f, topY + h * 0.82f)
            cubicTo(cx + halfW * 0.96f, topY + h * 0.56f, cx + halfW * 1.12f, topY + h * 0.30f, cx + halfW * 0.88f, topY)
            close()
        }
    }

    private fun buildLongStraightBackPath(cx: Float, topY: Float, halfW: Float, bottomY: Float): Path {
        return Path().apply {
            moveTo(cx - halfW * 0.90f, topY)
            lineTo(cx - halfW * 1.04f, bottomY - (bottomY - topY) * 0.08f)
            quadTo(cx - halfW * 0.50f, bottomY + (bottomY - topY) * 0.06f, cx, bottomY)
            quadTo(cx + halfW * 0.50f, bottomY + (bottomY - topY) * 0.06f, cx + halfW * 1.04f, bottomY - (bottomY - topY) * 0.08f)
            lineTo(cx + halfW * 0.90f, topY)
            close()
        }
    }

    private fun buildBobBackPath(cx: Float, topY: Float, halfW: Float, bottomY: Float): Path {
        val midY = (topY + bottomY) * 0.55f
        return Path().apply {
            moveTo(cx - halfW * 0.90f, topY)
            cubicTo(cx - halfW * 1.12f, midY, cx - halfW * 1.08f, bottomY, cx - halfW * 0.62f, bottomY)
            quadTo(cx, bottomY + (bottomY - topY) * 0.08f, cx + halfW * 0.62f, bottomY)
            cubicTo(cx + halfW * 1.08f, bottomY, cx + halfW * 1.12f, midY, cx + halfW * 0.90f, topY)
            close()
        }
    }

    private fun buildCurlyCloudPath(cx: Float, cy: Float, rx: Float, ry: Float): Path {
        // Fluffy overlapping 10-puff cloud silhouette
        return Path().apply {
            val puffs = 10
            for (i in 0..puffs) {
                val a1 = (i.toDouble() / puffs) * 2.0 * PI
                val a2 = ((i + 1).toDouble() / puffs) * 2.0 * PI
                val aMid = (a1 + a2) * 0.5
                val x1 = cx + cos(a1).toFloat() * rx * 0.88f
                val y1 = cy + sin(a1).toFloat() * ry * 0.88f
                val xc = cx + cos(aMid).toFloat() * rx * 1.14f
                val yc = cy + sin(aMid).toFloat() * ry * 1.14f
                val x2 = cx + cos(a2).toFloat() * rx * 0.88f
                val y2 = cy + sin(a2).toFloat() * ry * 0.88f
                if (i == 0) moveTo(x1, y1)
                quadTo(xc, yc, x2, y2)
            }
            close()
        }
    }

    private fun buildMessyBackPath(cx: Float, cy: Float, rx: Float, ry: Float): Path {
        return Path().apply {
            moveTo(cx, cy - ry * 1.12f)
            lineTo(cx + rx * 0.34f, cy - ry * 0.96f)
            lineTo(cx + rx * 0.68f, cy - ry * 1.04f)
            cubicTo(cx + rx * 1.08f, cy - ry * 0.72f, cx + rx * 1.14f, cy - ry * 0.16f, cx + rx * 1.06f, cy + ry * 0.36f)
            lineTo(cx + rx * 0.92f, cy + ry * 0.82f)
            // Soft messy nape tufts
            lineTo(cx + rx * 0.58f, cy + ry * 0.98f)
            lineTo(cx + rx * 0.34f, cy + ry * 0.88f)
            lineTo(cx, cy + ry * 1.04f)
            lineTo(cx - rx * 0.34f, cy + ry * 0.88f)
            lineTo(cx - rx * 0.58f, cy + ry * 0.98f)
            lineTo(cx - rx * 0.92f, cy + ry * 0.82f)
            lineTo(cx - rx * 1.06f, cy + ry * 0.36f)
            cubicTo(cx - rx * 1.14f, cy - ry * 0.16f, cx - rx * 1.08f, cy - ry * 0.72f, cx - rx * 0.68f, cy - ry * 1.04f)
            lineTo(cx - rx * 0.34f, cy - ry * 0.96f)
            close()
        }
    }

    private fun buildSpikyBackPath(cx: Float, cy: Float, rx: Float, ry: Float): Path {
        return Path().apply {
            moveTo(cx, cy - ry * 1.24f)
            lineTo(cx + rx * 0.32f, cy - ry * 0.92f)
            lineTo(cx + rx * 0.80f, cy - ry * 1.12f)
            lineTo(cx + rx * 0.86f, cy - ry * 0.68f)
            lineTo(cx + rx * 1.24f, cy - ry * 0.50f)
            lineTo(cx + rx * 1.0f, cy - ry * 0.08f)
            lineTo(cx + rx * 1.12f, cy + ry * 0.34f)
            lineTo(cx + rx * 0.76f, cy + ry * 0.86f)
            lineTo(cx + rx * 0.44f, cy + ry * 0.96f)
            lineTo(cx, cy + ry * 0.92f)
            lineTo(cx - rx * 0.44f, cy + ry * 0.96f)
            lineTo(cx - rx * 0.76f, cy + ry * 0.86f)
            lineTo(cx - rx * 1.12f, cy + ry * 0.34f)
            lineTo(cx - rx * 1.0f, cy - ry * 0.08f)
            lineTo(cx - rx * 1.24f, cy - ry * 0.50f)
            lineTo(cx - rx * 0.86f, cy - ry * 0.68f)
            lineTo(cx - rx * 0.80f, cy - ry * 1.12f)
            lineTo(cx - rx * 0.32f, cy - ry * 0.92f)
            close()
        }
    }

    private fun buildShortBackPath(cx: Float, cy: Float, rx: Float, ry: Float): Path {
        return Path().apply {
            moveTo(cx, cy - ry)
            cubicTo(cx + rx * 0.72f, cy - ry, cx + rx * 1.05f, cy - ry * 0.42f, cx + rx * 1.0f, cy + ry * 0.14f)
            cubicTo(cx + rx * 0.94f, cy + ry * 0.76f, cx + rx * 0.54f, cy + ry * 0.94f, cx, cy + ry * 0.94f)
            cubicTo(cx - rx * 0.54f, cy + ry * 0.94f, cx - rx * 0.94f, cy + ry * 0.76f, cx - rx * 1.0f, cy + ry * 0.14f)
            cubicTo(cx - rx * 1.05f, cy - ry * 0.42f, cx - rx * 0.72f, cy - ry, cx, cy - ry)
            close()
        }
    }

    private fun drawSideLock(
        canvas: Canvas,
        startX: Float,
        startY: Float,
        endY: Float,
        outOffset: Float,
        width: Float,
        hair: HairColor,
        hairInk: Int,
        inkWidth: Float,
        wavy: Boolean,
        paint: Paint
    ) {
        val midY = (startY + endY) * 0.52f
        val p = Path().apply {
            moveTo(startX - width * 0.55f, startY)
            if (wavy) {
                cubicTo(startX - width * 0.85f + outOffset, midY - width, startX - width * 0.15f - outOffset * 0.4f, midY + width * 1.2f, startX + outOffset * 0.4f, endY)
                cubicTo(startX + width * 0.55f - outOffset * 0.2f, midY + width * 0.9f, startX + width * 0.25f + outOffset, midY - width, startX + width * 0.55f, startY)
            } else {
                lineTo(startX - width * 0.65f, endY - width * 0.6f)
                quadTo(startX, endY + width * 0.2f, startX + width * 0.45f, endY - width * 0.4f)
                lineTo(startX + width * 0.55f, startY)
            }
            close()
        }
        paint.shader = LinearGradient(startX, startY, startX, endY, intArrayOf(hair.hex, hair.shadowHex), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        canvas.drawPath(p, paint)
        paint.shader = null
        strokePath(canvas, p, hairInk, inkWidth * 0.88f, paint)
    }

    private fun drawAnimeShineBand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        width: Float,
        height: Float,
        highlightHex: Int,
        paint: Paint
    ) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = max(1.6f, height * 0.34f)
        paint.color = withAlpha(highlightHex, 175)
        canvas.drawArc(
            RectF(cx - width * 0.58f, cy - height * 0.6f, cx + width * 0.58f, cy + height * 1.1f),
            202f,
            52f,
            false,
            paint
        )
        canvas.drawArc(
            RectF(cx - width * 0.58f, cy - height * 0.6f, cx + width * 0.58f, cy + height * 1.1f),
            274f,
            34f,
            false,
            paint
        )
        paint.style = Paint.Style.FILL
    }

    private fun drawCurlSpirals(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        shadowHex: Int,
        highlightHex: Int,
        inkWidth: Float,
        paint: Paint
    ) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = max(1.2f, inkWidth * 0.56f)
        val spots = listOf(
            Pair(-0.55f, -0.25f),
            Pair(0.05f, -0.45f),
            Pair(0.55f, -0.18f),
            Pair(-0.32f, 0.25f),
            Pair(0.32f, 0.28f)
        )
        spots.forEachIndexed { i, (ox, oy) ->
            val sx = cx + rx * ox
            val sy = cy + ry * oy
            val r = min(rx, ry) * 0.16f
            paint.color = withAlpha(if (i % 2 == 0) shadowHex else highlightHex, 155)
            canvas.drawArc(RectF(sx - r, sy - r, sx + r, sy + r), 30f, 220f, false, paint)
        }
        paint.style = Paint.Style.FILL
    }

    // -------------------------------------------------------------------------
    // COZY HOODIE, ARMS, LEGS & SNEAKERS
    // -------------------------------------------------------------------------

    private fun drawHoodie(
        canvas: Canvas,
        cx: Float,
        shoulderY: Float,
        hipY: Float,
        rx: Float,
        h: Float,
        outfit: OutfitColor,
        outfitInk: Int,
        inkWidth: Float,
        sinY: Float,
        cosY: Float,
        isBackView: Boolean,
        paint: Paint
    ) {
        val topY = shoulderY
        val botY = hipY + h * 0.08f
        val cornerR = rx * 0.16f

        paint.shader = LinearGradient(
            cx - rx, topY, cx + rx, botY,
            intArrayOf(outfit.lightHex, outfit.hex, outfit.darkHex),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )

        val torso = Path().apply {
            moveTo(cx - rx * 0.62f, topY)
            quadTo(cx, topY - h * 0.08f, cx + rx * 0.62f, topY)
            // Soft cozy rounded shoulders sloping outward gently toward ribbed hem
            cubicTo(cx + rx * 1.02f, topY + h * 0.12f, cx + rx * 1.08f, botY - h * 0.24f, cx + rx * 0.94f, botY)
            quadTo(cx, botY + h * 0.08f, cx - rx * 0.94f, botY)
            cubicTo(cx - rx * 1.08f, botY - h * 0.24f, cx - rx * 1.02f, topY + h * 0.12f, cx - rx * 0.62f, topY)
            close()
        }
        canvas.drawPath(torso, paint)
        paint.shader = null

        // Ribbed bottom waistband hem
        val hemH = h * 0.16f
        paint.color = outfit.darkHex
        canvas.drawRoundRect(RectF(cx - rx * 0.93f, botY - hemH, cx + rx * 0.93f, botY + h * 0.03f), cornerR, cornerR, paint)

        strokePath(canvas, torso, outfitInk, inkWidth, paint)

        if (isBackView) {
            // Sculpted cozy hood draped softly across the upper back!
            val hoodPath = Path().apply {
                moveTo(cx - rx * 0.64f, topY - h * 0.04f)
                cubicTo(cx - rx * 0.72f, topY + h * 0.36f, cx - rx * 0.26f, topY + h * 0.56f, cx, topY + h * 0.46f)
                cubicTo(cx + rx * 0.26f, topY + h * 0.56f, cx + rx * 0.72f, topY + h * 0.36f, cx + rx * 0.64f, topY - h * 0.04f)
                quadTo(cx, topY - h * 0.14f, cx - rx * 0.64f, topY - h * 0.04f)
                close()
            }
            paint.color = outfit.hex
            canvas.drawPath(hoodPath, paint)
            strokePath(canvas, hoodPath, outfitInk, inkWidth * 0.92f, paint)
        } else {
            // Hood collar ring around neck
            val collarW = rx * 0.62f
            paint.color = outfit.darkHex
            canvas.drawOval(RectF(cx - collarW, topY - h * 0.08f, cx + collarW, topY + h * 0.16f), paint)
            strokeOval(canvas, RectF(cx - collarW, topY - h * 0.08f, cx + collarW, topY + h * 0.16f), outfitInk, inkWidth * 0.85f, paint)

            // Cute kangaroo pocket with crisp seam outline!
            val pocketCx = cx + sinY * rx * 0.30f
            val pw = rx * 0.56f * max(0.32f, cosY)
            val pocketRect = RectF(pocketCx - pw, topY + h * 0.44f, pocketCx + pw, botY - hemH * 0.75f)
            paint.color = withAlpha(outfit.darkHex, 85)
            canvas.drawRoundRect(pocketRect, cornerR, cornerR, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(1.0f, inkWidth * 0.58f)
            paint.color = withAlpha(outfitInk, 180)
            canvas.drawRoundRect(pocketRect, cornerR, cornerR, paint)
            paint.style = Paint.Style.FILL

            // Cream hoodie drawstrings with cute rounded aglets!
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = max(1.6f, rx * 0.072f)
            paint.color = DRAWSTRING_COLOR
            val stringL = pocketCx - pw * 0.30f
            val stringR = pocketCx + pw * 0.30f
            canvas.drawLine(stringL, topY + h * 0.12f, stringL - rx * 0.03f, topY + h * 0.40f, paint)
            canvas.drawLine(stringR, topY + h * 0.12f, stringR + rx * 0.03f, topY + h * 0.35f, paint)
            paint.style = Paint.Style.FILL
            paint.color = outfitInk
            canvas.drawCircle(stringL - rx * 0.03f, topY + h * 0.40f, max(1.2f, rx * 0.042f), paint)
            canvas.drawCircle(stringR + rx * 0.03f, topY + h * 0.35f, max(1.2f, rx * 0.042f), paint)
        }
    }

    private fun drawChibiLeg(
        canvas: Canvas,
        cx: Float,
        hipY: Float,
        feetY: Float,
        w: Float,
        pantsColor: Int,
        shoeColor: Int,
        soleColor: Int,
        inkWidth: Float,
        paint: Paint
    ) {
        val legRect = RectF(cx - w, hipY, cx + w, feetY - w * 0.42f)
        paint.color = pantsColor
        canvas.drawRoundRect(legRect, w * 0.65f, w * 0.65f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = inkWidth * 0.90f
        paint.color = INK_COLOR
        canvas.drawRoundRect(legRect, w * 0.65f, w * 0.65f, paint)
        paint.style = Paint.Style.FILL

        // Cozy sneaker with crisp light sole!
        val shoeRect = RectF(cx - w * 1.18f, feetY - w * 0.98f, cx + w * 1.18f, feetY + w * 0.18f)
        paint.color = shoeColor
        canvas.drawOval(shoeRect, paint)
        // Crisp sole strip at bottom
        paint.color = soleColor
        canvas.drawRoundRect(RectF(cx - w * 1.06f, feetY - w * 0.24f, cx + w * 1.06f, feetY + w * 0.14f), w * 0.3f, w * 0.3f, paint)
        strokeOval(canvas, shoeRect, INK_COLOR, inkWidth * 0.90f, paint)
    }

    private fun drawChibiArm(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        unit: Float,
        outfit: OutfitColor,
        skin: SkinTone,
        outfitInk: Int,
        skinInk: Int,
        inkWidth: Float,
        pose: PetPoseState,
        isRightArm: Boolean,
        isFar: Boolean,
        sinY: Float,
        isBackView: Boolean,
        paint: Paint
    ) {
        val dir = if (isRightArm) 1f else -1f
        val armAngle = when {
            isRightArm && pose.visitAmount > 0.1f -> -108f + sin(pose.particleProgress * 22f) * 24f * pose.visitAmount
            isRightArm && pose.waveStrength > 0.02f -> -132f * pose.waveStrength + sin(pose.wavePhase) * 26f * pose.waveStrength
            isRightArm && pose.kissAmount > 0.05f -> -96f * pose.kissAmount
            pose.hugAmount > 0.05f -> dir * (-46f + 22f * sin(pose.particleProgress * PI).toFloat())
            pose.angryAmount > 0.05f -> dir * (-40f - sin(pose.walkCycle * 3f) * 18f * pose.angryAmount)
            else -> (if (isBackView) -dir * 20f else dir * 20f) + sin(pose.walkCycle) * 19f * dir
        }

        val sleeveColor = if (isFar) outfit.darkHex else outfit.hex
        val handColor = if (isFar) skin.darkHex else skin.midHex
        val sw = unit * 0.125f
        val armLen = unit * 0.35f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(armAngle - sinY * 6f)

        // Sleeve tube
        val sleeveRect = RectF(-sw, -sw * 0.45f, sw, armLen)
        paint.color = sleeveColor
        canvas.drawRoundRect(sleeveRect, sw * 0.9f, sw * 0.9f, paint)

        // Ribbed sleeve cuff
        paint.color = outfit.darkHex
        canvas.drawRoundRect(RectF(-sw * 1.02f, armLen - sw * 0.65f, sw * 1.02f, armLen), sw * 0.45f, sw * 0.45f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = inkWidth * 0.90f
        paint.color = outfitInk
        canvas.drawRoundRect(sleeveRect, sw * 0.9f, sw * 0.9f, paint)
        paint.style = Paint.Style.FILL

        // Soft rounded chibi hand
        val handR = unit * 0.10f
        val handCy = armLen + handR * 0.25f
        paint.color = handColor
        canvas.drawCircle(0f, handCy, handR, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = inkWidth * 0.85f
        paint.color = skinInk
        canvas.drawCircle(0f, handCy, handR, paint)
        paint.style = Paint.Style.FILL

        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // EXPRESSIVE FACE
    // -------------------------------------------------------------------------

    private fun drawChibiEye(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        unit: Float,
        fw: Float,
        alpha: Float,
        isGirl: Boolean,
        isLeft: Boolean,
        browColor: Int,
        pose: PetPoseState,
        paint: Paint
    ) {
        val eyeInk = withAlpha(EYE_DARK, (alpha * 255).toInt())
        val isWinking = pose.kissAmount > 0.35f && !isLeft

        if (isWinking || pose.blinkAmount > 0.6f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(1.8f, unit * 0.056f)
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = eyeInk
            val rx = unit * 0.105f * fw
            canvas.drawArc(RectF(cx - rx, cy - unit * 0.03f, cx + rx, cy + unit * 0.07f), 200f, 140f, false, paint)
            paint.style = Paint.Style.FILL
            return
        }

        val rX = unit * 0.098f * fw
        val rY = unit * 0.118f * (1f - pose.blinkAmount * 0.85f)
        paint.color = eyeInk
        canvas.drawOval(RectF(cx - rX, cy - rY, cx + rX, cy + rY), paint)

        // Warm amber-brown lower iris glow (gives cute anime depth!)
        paint.color = withAlpha(Color.parseColor("#6B3A2A"), (alpha * 180).toInt())
        canvas.drawOval(RectF(cx - rX * 0.72f, cy + rY * 0.08f, cx + rX * 0.72f, cy + rY * 0.82f), paint)

        // Glossy double catchlights
        paint.color = withAlpha(Color.WHITE, (alpha * 255).toInt())
        canvas.drawCircle(cx - rX * 0.28f + pose.lookX * unit * 0.02f, cy - rY * 0.30f, max(1.4f, rX * 0.37f), paint)
        canvas.drawCircle(cx + rX * 0.26f, cy + rY * 0.28f, max(0.9f, rX * 0.16f), paint)

        // Crisp upper lid + adorable double eyelash flick for Girl!
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1.6f, unit * 0.044f)
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = eyeInk
        canvas.drawArc(RectF(cx - rX * 1.12f, cy - rY * 1.04f, cx + rX * 1.12f, cy + rY * 0.65f), 205f, 130f, false, paint)
        if (isGirl) {
            val dir = if (isLeft) -1f else 1f
            canvas.drawLine(cx + dir * rX * 0.78f, cy - rY * 0.56f, cx + dir * rX * 1.48f, cy - rY * 0.88f, paint)
            canvas.drawLine(cx + dir * rX * 0.88f, cy - rY * 0.22f, cx + dir * rX * 1.38f, cy - rY * 0.42f, paint)
        }

        // Soft matching eyebrows
        paint.strokeWidth = max(1.6f, unit * 0.044f)
        paint.color = withAlpha(browColor, (alpha * 230).toInt())
        val dir = if (isLeft) 1f else -1f
        if (pose.angryAmount > 0.1f) {
            canvas.drawLine(cx - dir * unit * 0.11f * fw, cy - unit * 0.22f, cx + dir * unit * 0.10f * fw, cy - unit * 0.13f, paint)
        } else {
            canvas.drawArc(
                RectF(cx - unit * 0.095f * fw, cy - unit * 0.21f, cx + unit * 0.095f * fw, cy - unit * 0.13f),
                200f,
                140f,
                false,
                paint
            )
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawChibiMouth(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        unit: Float,
        fw: Float,
        alpha: Float,
        pose: PetPoseState,
        paint: Paint
    ) {
        when {
            pose.kissAmount > 0.2f -> {
                val s = 0.76f + pose.kissAmount * 0.44f
                paint.color = withAlpha(Color.parseColor("#FF477E"), (alpha * 255).toInt())
                canvas.drawOval(RectF(cx - unit * 0.072f * s * fw, cy - unit * 0.055f * s, cx + unit * 0.072f * s * fw, cy + unit * 0.065f * s), paint)
            }
            pose.angryAmount > 0.2f -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(1.6f, unit * 0.045f)
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = withAlpha(INK_COLOR, (alpha * 255).toInt())
                canvas.drawArc(RectF(cx - unit * 0.10f * fw, cy - unit * 0.01f, cx + unit * 0.10f * fw, cy + unit * 0.10f), 200f, 140f, false, paint)
                paint.style = Paint.Style.FILL
            }
            pose.visitAmount > 0.2f -> {
                paint.color = withAlpha(Color.parseColor("#D95367"), (alpha * 255).toInt())
                canvas.drawOval(RectF(cx - unit * 0.065f * fw, cy - unit * 0.048f, cx + unit * 0.065f * fw, cy + unit * 0.075f), paint)
            }
            else -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(1.6f, unit * 0.044f)
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = withAlpha(Color.parseColor("#542B27"), (alpha * 255).toInt())
                canvas.drawArc(RectF(cx - unit * 0.095f * fw, cy - unit * 0.05f, cx + unit * 0.095f * fw, cy + unit * 0.06f), 20f, 140f, false, paint)
                paint.style = Paint.Style.FILL
            }
        }
    }

    // -------------------------------------------------------------------------
    // PARTICLES & FX
    // -------------------------------------------------------------------------

    private fun drawHumanAura(canvas: Canvas, cx: Float, cy: Float, unit: Float, pose: PetPoseState, paint: Paint) {
        val p = pose.particleProgress
        if (pose.hugAmount > 0.1f && p > 0f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(2.5f, unit * 0.07f * (1f - p))
            paint.color = withAlpha(Color.parseColor("#FF8552"), ((1f - p) * 145).toInt())
            canvas.drawCircle(cx, cy, unit * (0.9f + p * 0.9f), paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawHumanParticles(
        canvas: Canvas,
        cx: Float,
        lipX: Float,
        lipY: Float,
        knockX: Float,
        knockY: Float,
        headCy: Float,
        unit: Float,
        pose: PetPoseState,
        paint: Paint
    ) {
        val p = pose.particleProgress.coerceIn(0f, 1f)
        val fade = (1f - p).coerceIn(0f, 1f)

        // Door-Knock ripple rings ("tak-tak-tak" visual!)
        if (pose.visitAmount > 0.1f) {
            val kp = (p * 3f) % 1f
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(2.5f, unit * 0.07f * (1f - kp))
            paint.color = withAlpha(Color.parseColor("#2EC4B6"), ((1f - kp) * 240).toInt())
            canvas.drawCircle(knockX, knockY, unit * (0.14f + kp * 0.58f), paint)
            paint.color = withAlpha(Color.WHITE, ((1f - kp) * 210).toInt())
            canvas.drawCircle(knockX, knockY, unit * (0.08f + kp * 0.36f), paint)
            paint.style = Paint.Style.FILL
        }

        // Flying Pücük hearts from lips!
        if (pose.kissAmount > 0.08f) {
            val kp = if (p > 0.01f) p else 0.35f
            for (i in 0 until 6) {
                val localP = (kp + i * 0.14f) % 1f
                val hx = lipX + sin(i * 1.4f + localP * 4f) * unit * (0.25f + localP * 0.52f) + localP * unit * 0.42f
                val hy = lipY - localP * unit * 1.0f
                val hSize = unit * (0.14f + (1f - localP) * 0.12f)
                paint.color = withAlpha(if (i % 2 == 0) Color.parseColor("#FF477E") else Color.parseColor("#FF85A1"), ((1f - localP) * 245).toInt())
                drawHeart(canvas, hx, hy, hSize, paint)
            }
        }

        // Angry steam puffs
        if (pose.angryAmount > 0.1f) {
            val sp = if (p > 0.01f) p else 0.4f
            for (i in 0 until 4) {
                val side = if (i % 2 == 0) -1f else 1f
                val lp = (sp + i * 0.22f) % 1f
                paint.color = withAlpha(Color.WHITE, ((1f - lp) * 220).toInt())
                canvas.drawCircle(cx + side * unit * (0.58f + lp * 0.35f), headCy - unit * (0.1f + lp * 0.65f), unit * (0.1f + lp * 0.1f), paint)
            }
        }

        // Wave confetti dots
        if (pose.waveStrength > 0.15f && p > 0f && p < 1f) {
            val colors = intArrayOf(Color.parseColor("#FFB703"), Color.parseColor("#FF5C8A"), Color.parseColor("#2EC4B6"), Color.parseColor("#8B5CF6"))
            for (i in 0 until 8) {
                val a = (i / 8f) * 2f * PI.toFloat()
                val dist = unit * (0.76f + p * 0.85f)
                paint.color = withAlpha(colors[i % colors.size], (fade * 235).toInt())
                canvas.drawCircle(cx + cos(a) * dist, headCy + sin(a) * dist * 0.7f, unit * 0.068f, paint)
            }
        }

        // Sparkle stars
        if (pose.sparkleAmount > 0.1f) {
            val sp = if (p > 0.01f) p else 0.35f
            for (i in 0 until 6) {
                val a = (i / 6f) * 2f * PI.toFloat() + sp * 3.5f
                val dist = unit * (0.78f + sin(sp * PI).toFloat() * 0.35f)
                paint.color = withAlpha(if (i % 2 == 0) Color.parseColor("#FFD166") else Color.parseColor("#A78BFA"), (max(0.25f, fade) * 245).toInt())
                drawStar(canvas, cx + cos(a) * dist, headCy + sin(a) * dist * 0.72f, unit * 0.13f, paint)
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

    // -------------------------------------------------------------------------
    // HELPERS
    // -------------------------------------------------------------------------

    private fun strokePath(canvas: Canvas, path: Path, color: Int, width: Float, paint: Paint) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = color
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
    }

    private fun strokeOval(canvas: Canvas, rect: RectF, color: Int, width: Float, paint: Paint) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.color = color
        canvas.drawOval(rect, paint)
        paint.style = Paint.Style.FILL
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun darken(color: Int, factor: Float): Int {
        val mult = (1f - factor).coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(color) * mult).toInt(),
            (Color.green(color) * mult).toInt(),
            (Color.blue(color) * mult).toInt()
        )
    }

    private fun blendColor(a: Int, b: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val inv = 1f - t
        return Color.rgb(
            (Color.red(a) * inv + Color.red(b) * t).toInt(),
            (Color.green(a) * inv + Color.green(b) * t).toInt(),
            (Color.blue(a) * inv + Color.blue(b) * t).toInt()
        )
    }
}
