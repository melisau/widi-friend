package com.example.model

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders TWO customized characters interacting together side-by-side on the same stage
 * AND on the transparent home screen widget!
 * Supports preserved daily moods (`visitorMood`, `hostMood`) and all 14 dual choreographies.
 */
object DualSceneRenderer {

    private val SOFA_LIGHT = Color.parseColor("#9AD0F5")
    private val SOFA_MID = Color.parseColor("#73B3E6")
    private val SOFA_DARK = Color.parseColor("#4C88B8")
    private val SOFA_INK = Color.parseColor("#355C7D")
    private val PILLOW_LIGHT = Color.parseColor("#DEF0FC")
    private val PILLOW_MID = Color.parseColor("#B8DCF5")
    private val STAR_GOLD = Color.parseColor("#FFD166")
    private val WOOD_LEG = Color.parseColor("#8C5D43")

    fun drawDualScene(
        canvas: Canvas,
        width: Float,
        height: Float,
        visitorSpecies: PetSpecies,
        visitorStyle: AvatarStyle,
        hostSpecies: PetSpecies,
        hostStyle: AvatarStyle,
        reaction: ReactionType,
        progress: Float,
        transparentMode: Boolean = false,
        visitorMood: PetMood? = null,
        hostMood: PetMood? = null,
        note: String? = null
    ) {
        val p = progress.coerceIn(0f, 1f)
        val env = sin(p * PI).toFloat().coerceIn(0f, 1f)
        val phase = p * 2f * PI.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Draw cute star sofa behind both characters when sitting together!
        if (reaction == ReactionType.SIT) {
            drawCozyStarSofa(canvas, width, height, transparentMode, paint)
        }

        val charW = width * 0.54f
        val charH = if (reaction == ReactionType.SIT) height * 0.86f else height * 0.96f
        val baseTopY = if (reaction == ReactionType.SIT) height * 0.04f else height * 0.02f

        // Close enough for a gift to pass from hand to hand, also on a wide widget
        val body = min(charW * 0.42f, charH * 0.34f)
        val giftSpread = min(width * 0.20f, body * 1.02f)
        val brought = HeldProp.forReaction(reaction, note)

        val (visitorXOffset, rawVisitorPose, hostXOffset, rawHostPose) = when (reaction) {
            ReactionType.SIT -> {
                val sway = sin(phase).toFloat() * 0.06f
                Quad(
                    -width * 0.145f,
                    PetPoseState(yawDeg = 22f + sway * 16f, lookX = 0.45f, squashX = 1.04f, squashY = 0.92f, blinkAmount = if (p in 0.42f..0.48f) 1f else 0f, tailWag = p * 8f),
                    width * 0.145f,
                    PetPoseState(yawDeg = -22f - sway * 16f, lookX = -0.45f, squashX = 1.04f, squashY = 0.92f, blinkAmount = if (p in 0.72f..0.78f) 1f else 0f, tailWag = p * 8f + 1.2f)
                )
            }
            ReactionType.HUG -> {
                val approach = min(1f, p * 3.2f)
                val hugEase = sin(min(1f, p * 1.15f) * PI).toFloat().coerceIn(0f, 1f)
                val spread = width * (0.20f - 0.095f * approach)
                Quad(
                    -spread,
                    PetPoseState(yawDeg = 42f * approach, hugAmount = max(0.3f, hugEase), squashX = 1f + 0.08f * hugEase, squashY = 1f - 0.04f * hugEase, hopOffset = hugEase * 0.10f, walkCycle = if (approach < 1f) p * 22f else 0f, particleProgress = p),
                    spread,
                    PetPoseState(yawDeg = -42f * approach, hugAmount = max(0.3f, hugEase), squashX = 1f + 0.08f * hugEase, squashY = 1f - 0.04f * hugEase, hopOffset = hugEase * 0.10f, walkCycle = if (approach < 1f) p * 22f else 0f, particleProgress = p)
                )
            }
            ReactionType.KISS, ReactionType.GOOD_NIGHT_KISS -> {
                val kissPulse = max(0.35f, env)
                val gnSleep = if (reaction == ReactionType.GOOD_NIGHT_KISS) 0.5f else 0f
                Quad(
                    -width * 0.19f,
                    PetPoseState(yawDeg = 38f, kissAmount = kissPulse, lookX = 0.55f, squashX = 1f + 0.07f * kissPulse, squashY = 1f - 0.03f * kissPulse, blinkAmount = gnSleep),
                    width * 0.19f,
                    PetPoseState(yawDeg = -28f, lookX = -0.45f, waveStrength = kissPulse * 0.4f, wavePhase = p * 12f, hopOffset = abs(sin(phase)) * 0.10f, blinkAmount = gnSleep * 1.3f, tailWag = p * 12f)
                )
            }
            ReactionType.FLOWER, ReactionType.CHOCOLATE -> {
                val offer = sin(min(1f, p * 1.4f) * PI).toFloat().coerceIn(0f, 1f)
                Quad(
                    -giftSpread,
                    PetPoseState(yawDeg = 36f, prop = if (p < 0.6f) brought else HeldProp.NONE, holdAmount = 1f, hopOffset = abs(sin(phase)) * 0.08f, lookX = 0.45f),
                    giftSpread,
                    PetPoseState(yawDeg = -32f, prop = if (p < 0.6f) HeldProp.NONE else brought, propOnLeft = true, holdAmount = 1f, waveStrength = max(0.35f, offer * 0.7f), wavePhase = p * 16f, hopOffset = abs(cos(phase)) * 0.14f, sparkleAmount = offer * 0.4f)
                )
            }
            ReactionType.TEA_COFFEE -> {
                val sip = ((sin(phase - 0.6f) - 0.35f) / 0.4f).coerceIn(0f, 1f)
                Quad(
                    -giftSpread,
                    PetPoseState(yawDeg = 28f, prop = brought, holdAmount = 1f, sipAmount = sip, hopOffset = abs(sin(phase)) * 0.06f, squashX = 1.03f, squashY = 0.96f, lookX = 0.35f),
                    giftSpread,
                    PetPoseState(yawDeg = -28f, prop = if (brought == HeldProp.TEA) HeldProp.COFFEE else brought, propOnLeft = true, holdAmount = 1f, sipAmount = sip, hopOffset = abs(cos(phase)) * 0.06f, squashX = 1.03f, squashY = 0.96f, lookX = -0.35f)
                )
            }
            ReactionType.BACK_TO_BACK -> {
                // Sitting far apart in opposite corners, turned AWAY from each other sulking!
                Quad(
                    -width * 0.29f,
                    PetPoseState(yawDeg = -132f, angryAmount = 0.48f, squashY = 0.92f, squashX = 1.05f, lookX = -0.5f),
                    width * 0.29f,
                    PetPoseState(yawDeg = 132f, angryAmount = 0.42f, squashY = 0.92f, squashX = 1.05f, lookX = 0.5f)
                )
            }
            ReactionType.MAKE_UP -> {
                val approach = min(1f, p * 2.2f)
                val spread = width * (0.24f - 0.10f * approach)
                Quad(
                    -spread,
                    PetPoseState(yawDeg = 38f * approach, hugAmount = 0.35f + approach * 0.45f, hopOffset = abs(sin(phase)) * 0.10f, sparkleAmount = 0.4f),
                    spread,
                    PetPoseState(yawDeg = -38f * approach, hugAmount = 0.35f + approach * 0.45f, hopOffset = abs(cos(phase)) * 0.10f, sparkleAmount = 0.4f)
                )
            }
            ReactionType.SELFIE -> {
                // Cozy lean-in shoulder-to-shoulder facing forward for the camera!
                Quad(
                    -width * 0.135f,
                    PetPoseState(yawDeg = 14f, waveStrength = 0.85f, wavePhase = p * 12f, hopOffset = abs(sin(phase)) * 0.08f, sparkleAmount = 0.5f),
                    width * 0.135f,
                    PetPoseState(yawDeg = -14f, waveStrength = 0.65f, wavePhase = p * 12f + 1.5f, hopOffset = abs(sin(phase)) * 0.08f, sparkleAmount = 0.5f)
                )
            }
            ReactionType.ANGRY -> {
                Quad(
                    -width * 0.18f,
                    PetPoseState(yawDeg = 40f + sin(p * 26f) * 10f, angryAmount = max(0.55f, env), walkCycle = p * 22f, hopOffset = abs(sin(p * 14f)) * 0.15f, particleProgress = p),
                    width * 0.21f,
                    PetPoseState(yawDeg = -22f, lookX = -0.5f, hopOffset = abs(sin(p * 10f)) * 0.06f, squashX = 0.96f, squashY = 1.04f)
                )
            }
            ReactionType.VISIT -> {
                val arrive = min(1f, p * 2.2f)
                val visitorOff = -width * (0.34f - 0.15f * arrive)
                Quad(
                    visitorOff,
                    PetPoseState(yawDeg = 44f * (1f - arrive * 0.4f), visitAmount = if (arrive > 0.35f) max(0.4f, env) else 0f, walkCycle = if (arrive < 0.92f) p * 20f else 0f, hopOffset = abs(sin(p * PI * 3f)).toFloat() * 0.14f, particleProgress = p),
                    width * 0.19f,
                    PetPoseState(yawDeg = -32f, waveStrength = if (arrive > 0.4f) max(0.4f, env) else 0.15f, wavePhase = p * 18f, hopOffset = if (arrive > 0.5f) abs(sin(p * PI * 3f)).toFloat() * 0.16f else 0f, tailWag = p * 14f)
                )
            }
            ReactionType.SPARKLE -> {
                val yawSpin = sin(phase).toFloat() * 180f
                Quad(
                    -width * 0.18f,
                    PetPoseState(yawDeg = yawSpin, sparkleAmount = 0.9f, hopOffset = abs(sin(p * PI * 3f)).toFloat() * 0.26f, particleProgress = p),
                    width * 0.18f,
                    PetPoseState(yawDeg = -yawSpin, sparkleAmount = 0.9f, hopOffset = abs(sin(p * PI * 3f)).toFloat() * 0.26f, particleProgress = p)
                )
            }
            ReactionType.GREETING -> {
                Quad(
                    -width * 0.19f,
                    PetPoseState(yawDeg = 28f, waveStrength = 0.95f, wavePhase = p * 20f, hopOffset = abs(sin(p * PI * 3f)).toFloat() * 0.20f, particleProgress = p),
                    width * 0.19f,
                    PetPoseState(yawDeg = -28f, waveStrength = 0.95f, wavePhase = p * 20f + 1.2f, hopOffset = abs(sin(p * PI * 3f)).toFloat() * 0.20f, particleProgress = p)
                )
            }
        }

        // Apply each character's preserved daily mood on top of their dual choreography!
        val visitorPose = MoodEffects.applyMoodToPose(visitorMood, rawVisitorPose, phase)
        val hostPose = MoodEffects.applyMoodToPose(hostMood, rawHostPose, phase + 1.1f)

        // Draw Visitor (Left)
        canvas.save()
        canvas.translate(width * 0.5f + visitorXOffset - charW * 0.5f, baseTopY)
        Pet3DRenderer.drawPet(canvas, charW, charH, visitorSpecies, visitorPose, transparentMode, visitorStyle)
        canvas.restore()

        // Draw Host (Right)
        canvas.save()
        canvas.translate(width * 0.5f + hostXOffset - charW * 0.5f, baseTopY)
        Pet3DRenderer.drawPet(canvas, charW, charH, hostSpecies, hostPose, transparentMode, hostStyle)
        canvas.restore()

        if (reaction == ReactionType.SIT) {
            drawSofaFrontLip(canvas, width, height, paint)
        }

        // Subtle ambient mood badges above visitor & host when they carry a mood!
        val badgeUnit = min(width, height) * 0.14f
        if (visitorMood != null) {
            MoodEffects.drawMoodBadge(canvas, width * 0.5f + visitorXOffset, height * 0.08f, badgeUnit, visitorMood, p)
        }
        if (hostMood != null && reaction != ReactionType.BACK_TO_BACK) {
            MoodEffects.drawMoodBadge(canvas, width * 0.5f + hostXOffset, height * 0.08f, badgeUnit, hostMood, (p + 0.45f) % 1f)
        }

        // Draw gift/scene props & shared heart/steam FX
        DualPropsRenderer.drawReactionProp(canvas, width, height, reaction, p, paint)
        drawSharedDualEffects(canvas, width, height, reaction, p, paint)
    }

    private fun drawCozyStarSofa(canvas: Canvas, width: Float, height: Float, transparentMode: Boolean, paint: Paint) {
        val unit = min(width * 0.34f, height * 0.42f)
        val cx = width * 0.5f
        val baseY = height * (if (transparentMode) 0.90f else 0.89f)
        val sofaW = min(width * 0.88f, unit * 2.55f)
        val left = cx - sofaW * 0.5f
        val right = cx + sofaW * 0.5f
        val seatY = baseY - unit * 0.44f
        val backTopY = baseY - unit * 1.18f
        val inkW = max(1.4f, unit * 0.036f)

        paint.color = WOOD_LEG
        val footW = sofaW * 0.07f
        val footH = unit * 0.14f
        canvas.drawRoundRect(RectF(left + sofaW * 0.08f, baseY - footH, left + sofaW * 0.08f + footW, baseY), footW * 0.3f, footW * 0.3f, paint)
        canvas.drawRoundRect(RectF(right - sofaW * 0.08f - footW, baseY - footH, right - sofaW * 0.08f, baseY), footW * 0.3f, footW * 0.3f, paint)

        val backRect = RectF(left + sofaW * 0.05f, backTopY, right - sofaW * 0.05f, seatY + unit * 0.18f)
        paint.shader = LinearGradient(cx, backTopY, cx, seatY, SOFA_LIGHT, SOFA_MID, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(backRect, unit * 0.24f, unit * 0.24f, paint)
        paint.shader = null
        strokeRoundRect(canvas, backRect, unit * 0.24f, SOFA_INK, inkW, paint)

        for (side in listOf(-1f, 1f)) {
            canvas.save()
            canvas.translate(cx + side * sofaW * 0.30f, seatY - unit * 0.10f)
            canvas.rotate(side * 12f)
            val pillRect = RectF(-sofaW * 0.13f, -unit * 0.26f, sofaW * 0.13f, unit * 0.26f)
            paint.shader = LinearGradient(0f, -unit * 0.26f, 0f, unit * 0.26f, PILLOW_LIGHT, PILLOW_MID, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(pillRect, unit * 0.18f, unit * 0.18f, paint)
            paint.shader = null
            strokeRoundRect(canvas, pillRect, unit * 0.18f, SOFA_INK, inkW * 0.8f, paint)
            canvas.restore()
        }

        val baseRect = RectF(left + sofaW * 0.03f, seatY - unit * 0.08f, right - sofaW * 0.03f, baseY - footH * 0.72f)
        paint.color = SOFA_MID
        canvas.drawRoundRect(baseRect, unit * 0.18f, unit * 0.18f, paint)
        strokeRoundRect(canvas, baseRect, unit * 0.18f, SOFA_INK, inkW, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = inkW * 0.65f
        paint.color = withAlpha(SOFA_DARK, 175)
        canvas.drawLine(cx, seatY - unit * 0.06f, cx, baseY - footH * 0.8f, paint)
        paint.style = Paint.Style.FILL

        val armW = sofaW * 0.11f
        for (side in listOf(-1f, 1f)) {
            val ax = if (side < 0f) left else right - armW
            val armRect = RectF(ax, seatY - unit * 0.28f, ax + armW, baseY - footH * 0.6f)
            paint.shader = LinearGradient(ax, armRect.top, ax + armW, armRect.bottom, SOFA_LIGHT, SOFA_DARK, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(armRect, armW * 0.45f, armW * 0.45f, paint)
            paint.shader = null
            strokeRoundRect(canvas, armRect, armW * 0.45f, SOFA_INK, inkW, paint)
            MoodEffects.drawFourStar(canvas, armRect.centerX(), armRect.centerY() - unit * 0.02f, armW * 0.29f, STAR_GOLD, paint)
        }
    }

    private fun drawSofaFrontLip(canvas: Canvas, width: Float, height: Float, paint: Paint) {
        val unit = min(width * 0.34f, height * 0.42f)
        val cx = width * 0.5f
        val baseY = height * 0.89f
        val sofaW = min(width * 0.88f, unit * 2.55f)
        val lipH = unit * 0.09f
        paint.color = withAlpha(SOFA_DARK, 110)
        canvas.drawRoundRect(RectF(cx - sofaW * 0.38f, baseY - unit * 0.15f, cx + sofaW * 0.38f, baseY - unit * 0.15f + lipH), lipH * 0.5f, lipH * 0.5f, paint)
    }

    private fun drawSharedDualEffects(canvas: Canvas, width: Float, height: Float, reaction: ReactionType, p: Float, paint: Paint) {
        val cx = width * 0.5f
        val midY = height * 0.38f
        val unit = min(width, height) * 0.16f

        when (reaction) {
            ReactionType.HUG -> {
                for (i in 0 until 5) {
                    val lp = (p + i * 0.18f) % 1f
                    val hx = cx + sin(i * 1.9f + lp * 4f) * width * 0.11f
                    val hy = midY - lp * height * 0.28f
                    paint.color = withAlpha(if (i % 2 == 0) Color.parseColor("#FF5C8A") else Color.parseColor("#FF8552"), ((1f - lp) * 245).toInt())
                    MoodEffects.drawHeart(canvas, hx, hy, unit * (0.42f + (1f - lp) * 0.28f), paint)
                }
            }
            ReactionType.SIT -> {
                for (i in 0 until 3) {
                    val lp = (p + i * 0.33f) % 1f
                    val hx = cx + sin(i * 2.3f + lp * 3f) * width * 0.08f
                    val hy = height * 0.34f - lp * height * 0.20f
                    paint.color = withAlpha(if (i == 1) Color.parseColor("#FFD166") else Color.parseColor("#FF7FA3"), ((1f - lp) * 225).toInt())
                    if (i == 1) MoodEffects.drawFourStar(canvas, hx, hy, unit * 0.36f, paint.color, paint)
                    else MoodEffects.drawHeart(canvas, hx, hy, unit * 0.32f, paint)
                }
            }
            ReactionType.KISS -> {
                for (i in 0 until 4) {
                    val lp = (p + i * 0.24f) % 1f
                    val hx = width * (0.36f + lp * 0.26f)
                    val hy = height * 0.44f - sin(lp * PI).toFloat() * height * 0.14f
                    paint.color = withAlpha(Color.parseColor("#FF477E"), ((1f - lp * 0.6f) * 255).toInt())
                    MoodEffects.drawHeart(canvas, hx, hy, unit * (0.34f + sin(lp * PI).toFloat() * 0.24f), paint)
                }
            }
            ReactionType.ANGRY -> {
                val scale = 0.8f + sin(p * PI * 4f).toFloat() * 0.2f
                val ax = cx - width * 0.05f
                val ay = height * 0.26f
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(2f, unit * 0.10f)
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = Color.parseColor("#E63946")
                val r = unit * 0.32f * scale
                canvas.drawArc(RectF(ax - r, ay - r, ax, ay), 10f, 70f, false, paint)
                canvas.drawArc(RectF(ax, ay - r, ax + r, ay), 100f, 70f, false, paint)
                canvas.drawArc(RectF(ax, ay, ax + r, ay + r), 190f, 70f, false, paint)
                canvas.drawArc(RectF(ax - r, ay, ax, ay + r), 280f, 70f, false, paint)
                paint.style = Paint.Style.FILL
            }
            else -> Unit
        }
    }

    private fun strokeRoundRect(canvas: Canvas, rect: RectF, radius: Float, color: Int, width: Float, paint: Paint) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.color = color
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.style = Paint.Style.FILL
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private data class Quad(val vX: Float, val vPose: PetPoseState, val hX: Float, val hPose: PetPoseState)
}
