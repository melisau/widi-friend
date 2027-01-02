package com.example.ui.components

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.TwilightBackground
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** In seconds. A present falls down, a cake comes out of it, fireworks go up. */
internal const val CELEBRATION_LENGTH = 9f
private const val OPENS_AT = 1.3f
private const val FADE = 0.5f

/** Everything is there at this moment: the picture for phones with animations switched off. */
internal const val CELEBRATION_STILL = 4.35f

/** A long pause between two frames must not skip a part of it. */
private const val MAX_FRAME = 0.1f

/** How far down the page the present stands. */
private const val GROUND = 0.66f

/**
 * Over the whole app, for the birthday of [name]. Leaves by itself or with a tap; with animations
 * switched off on the phone it is a picture that stays until the tap.
 */
@Composable
fun BirthdayCelebration(name: String, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val resolver = LocalContext.current.contentResolver
    val isStill = remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    var time by remember { mutableFloatStateOf(if (isStill) CELEBRATION_STILL else 0f) }
    val done by rememberUpdatedState(onDone)

    LaunchedEffect(Unit) {
        if (isStill) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (time < CELEBRATION_LENGTH) withFrameNanos { now ->
            time += ((now - last) / 1e9f).coerceAtMost(MAX_FRAME)
            last = now
        }
        done()
    }
    BackHandler { done() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = (min(time, CELEBRATION_LENGTH - time) / FADE).coerceIn(0f, 1f) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = stringResource(R.string.birthday_close),
                onClick = onDone
            )
            .testTag("birthday_celebration")
    ) {
        Canvas(Modifier.fillMaxSize()) { drawCelebration(time) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = maxHeight * GROUND)
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .graphicsLayer {
                    val scale = backOut((time - 2f) / 0.6f)
                    scaleX = scale
                    scaleY = scale
                    alpha = ((time - 2f) / 0.2f).coerceIn(0f, 1f)
                },
            contentAlignment = Alignment.TopCenter
        ) {
            Text(
                text = stringResource(R.string.birthday_greeting, name),
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

private val Pink = Color(0xFFFF6B81)
private val PinkDark = Color(0xFFD9435F)
private val Gold = Color(0xFFFFD166)
private val GoldDark = Color(0xFFE5A92E)
private val Mint = Color(0xFF5EEAD4)
private val Violet = Color(0xFFB79CFF)
private val Cream = Color(0xFFFFF4E6)
private val Sponge = Color(0xFFF3CF9B)
private val PartyColors = listOf(Pink, Gold, Mint, Violet, Color(0xFF7CC6FF), Color.White)

private class Rocket(val start: Float, val x: Float, val y: Float, val size: Float, val color: Color)

/** x and y as parts of the page, the size as a part of its shorter side. */
private val ROCKETS = listOf(
    Rocket(1.4f, 0.24f, 0.20f, 0.24f, Gold),
    Rocket(2.1f, 0.77f, 0.15f, 0.28f, Pink),
    Rocket(2.9f, 0.48f, 0.11f, 0.26f, Mint),
    Rocket(3.2f, 0.16f, 0.31f, 0.20f, Violet),
    Rocket(3.4f, 0.84f, 0.29f, 0.22f, Gold),
    Rocket(4.4f, 0.32f, 0.14f, 0.28f, Pink),
    Rocket(5.1f, 0.72f, 0.20f, 0.26f, Mint),
    Rocket(5.8f, 0.20f, 0.25f, 0.24f, Gold),
    Rocket(6.3f, 0.52f, 0.13f, 0.30f, Violet),
    Rocket(6.7f, 0.83f, 0.24f, 0.22f, Pink)
)
private const val CLIMB = 0.6f
private const val BURST = 1.5f

/** The same for every start, and nothing to keep between two frames. */
private fun noise(seed: Int): Float = (sin(seed * 12.9898f) * 43758.547f).let { it - floor(it) }

private fun part(time: Float, from: Float, length: Float) = ((time - from) / length).coerceIn(0f, 1f)

private fun easeOut(x: Float) = 1f - (1f - x).pow(3)

/** Goes a little too far and comes back. */
private fun backOut(x: Float): Float = x.coerceIn(0f, 1f).let { 1f + 2.7f * (it - 1f).pow(3) + 1.7f * (it - 1f).pow(2) }

private fun bounceOut(x: Float): Float = when {
    x < 0.6f -> (x / 0.6f).pow(2)
    x < 0.85f -> 1f - 0.12f * (1f - ((x - 0.725f) / 0.125f).pow(2))
    else -> 1f - 0.03f * (1f - ((x - 0.925f) / 0.075f).pow(2))
}

/** One moment of the celebration, [time] in seconds. */
internal fun DrawScope.drawCelebration(time: Float) {
    drawRect(TwilightBackground.copy(alpha = 0.95f))
    ROCKETS.forEachIndexed { index, rocket -> drawRocket(rocket, index, time - rocket.start) }

    val unit = min(size.width, size.height * 0.62f) / 100f
    val ground = Offset(size.width / 2f, size.height * GROUND)
    val glow = part(time, OPENS_AT, 0.8f)
    if (glow > 0f) {
        val middle = ground - Offset(0f, 40f * unit)
        drawCircle(
            Brush.radialGradient(listOf(Gold.copy(alpha = 0.34f * glow), Color.Transparent), middle, 62f * unit),
            62f * unit, middle
        )
    }
    val fallen = bounceOut(part(time, 0.1f, 0.7f))
    translate(ground.x, ground.y - (1f - fallen) * size.height * 0.75f) {
        drawOval(Color.Black.copy(alpha = 0.3f * fallen), Offset(-30f * unit, -3f * unit), Size(60f * unit, 7f * unit))
        val trembles = if (time in 0.85f..OPENS_AT) sin(time * 48f) * 3f else 0f
        rotate(trembles, Offset.Zero) { drawPresent(unit, time) }
    }
    drawConfetti(ground - Offset(0f, 30f * unit), unit, time - OPENS_AT)
}

private fun DrawScope.drawRocket(rocket: Rocket, seed: Int, age: Float) {
    if (age < 0f || age > CLIMB + BURST) return
    val top = Offset(rocket.x * size.width, rocket.y * size.height)
    if (age < CLIMB) {
        val from = Offset(size.width * (0.5f + (rocket.x - 0.5f) * 0.6f), size.height)
        fun at(x: Float) = from + (top - from) * easeOut(x.coerceAtLeast(0f))
        val x = age / CLIMB
        drawLine(
            Brush.linearGradient(listOf(Color.Transparent, rocket.color), at(x - 0.18f), at(x)),
            at(x - 0.18f), at(x), 3.dp.toPx(), StrokeCap.Round
        )
        drawCircle(Color.White, 2.5.dp.toPx(), at(x))
        return
    }
    val x = (age - CLIMB) / BURST
    val radius = rocket.size * size.minDimension
    val fade = (1f - x).pow(0.8f)
    if (x < 0.15f) drawCircle(
        Brush.radialGradient(listOf(Color.White.copy(alpha = 1f - x / 0.15f), Color.Transparent), top, radius * 0.5f), radius * 0.5f, top
    )
    fun spark(angle: Float, reach: Float, x: Float) =
        top + Offset(cos(angle), sin(angle)) * (radius * reach * (1f - exp(-4f * x))) + Offset(0f, radius * 0.35f * x * x)
    val rays = 20
    repeat(rays * 2) { i ->
        val isOuter = i < rays
        val angle = (i + noise(seed * 91 + i) * 0.5f) * 2f * PI.toFloat() / rays
        val reach = (if (isOuter) 1f else 0.55f) * (0.85f + 0.15f * noise(seed * 57 + i))
        val color = if (isOuter) rocket.color else Color.White
        // At the end the sparks glitter
        val glitter = if (x > 0.5f) 0.55f + 0.45f * sin(age * 40f + i * 2.4f) else 1f
        val end = spark(angle, reach, x)
        drawLine(
            color.copy(alpha = fade * 0.55f * glitter), spark(angle, reach, (x - 0.1f).coerceAtLeast(0f)), end,
            (if (isOuter) 2.5f else 1.5f).dp.toPx(), StrokeCap.Round
        )
        drawCircle(color.copy(alpha = fade * glitter), (if (isOuter) 2.5f else 1.5f).dp.toPx(), end)
    }
}

/** Stands on the point 0, 0. */
private fun DrawScope.drawPresent(u: Float, time: Float) {
    val width = 50f * u
    val height = 28f * u
    val opened = part(time, OPENS_AT, 0.7f)
    if (opened > 0f) {
        drawRoundRect(PinkDark, Offset(-width / 2f, -height - 1.5f * u), Size(width, 6f * u), CornerRadius(1.5f * u))
        val risen = backOut(part(time, OPENS_AT + 0.05f, 0.8f))
        translate(0f, -height + 4f * u + (1f - risen) * 40f * u) {
            // Until it is out, the cake is behind the front of the box
            if (risen > 0f) drawCake(u, time)
        }
    }
    drawRoundRect(
        Brush.verticalGradient(listOf(Pink, PinkDark), -height, 0f),
        Offset(-width / 2f, -height), Size(width, height), CornerRadius(3f * u)
    )
    drawRect(Brush.verticalGradient(listOf(Gold, GoldDark), -height, 0f), Offset(-4f * u, -height), Size(8f * u, height))
    listOf(-16f to -9f, 15f to -19f, -13f to -21f, 17f to -7f).forEach { (x, y) ->
        drawCircle(Color.White.copy(alpha = 0.35f), 1.6f * u, Offset(x * u, y * u))
    }

    // The lid flies off to the side
    if (opened < 1f) {
        val away = easeOut(opened)
        translate(away * 46f * u, -height - away * 48f * u + opened * opened * 30f * u) {
            rotate(away * 130f, Offset.Zero) { drawLid(u, width, alpha = 1f - part(opened, 0.6f, 0.4f)) }
        }
    }
}

private fun DrawScope.drawLid(u: Float, width: Float, alpha: Float) {
    val lid = width + 6f * u
    drawRoundRect(Pink, Offset(-lid / 2f, -5f * u), Size(lid, 9f * u), CornerRadius(2.5f * u), alpha = alpha)
    drawRect(Gold, Offset(-4f * u, -5f * u), Size(8f * u, 9f * u), alpha = alpha)
    val bow = Stroke(3.2f * u, cap = StrokeCap.Round)
    listOf(-1f, 1f).forEach { side ->
        val loop = Path().apply {
            moveTo(0f, -6f * u)
            cubicTo(side * 6f * u, -20f * u, side * 20f * u, -17f * u, side * 14f * u, -8f * u)
            quadraticTo(side * 8f * u, -4f * u, 0f, -6f * u)
        }
        drawPath(loop, Gold, alpha = alpha, style = bow)
    }
    drawCircle(GoldDark, 3.2f * u, Offset(0f, -6.5f * u), alpha = alpha)
}

/** Two layers with three candles; its bottom is at 0, 0. */
private fun DrawScope.drawCake(u: Float, time: Float) {
    drawTier(u, width = 42f, height = 17f, bottom = 0f, icing = Cream, drips = 7)
    drawTier(u, width = 29f, height = 14f, bottom = -17f, icing = Pink, drips = 5)
    repeat(9) { i ->
        drawCircle(PartyColors[i % PartyColors.size].let { if (it == Color.White) PinkDark else it }, 0.9f * u, Offset((-17f + i * 4.25f) * u, (-3.5f - (i % 2) * 2f) * u))
    }
    listOf(-8f to Mint, 0f to Gold, 8f to Violet).forEachIndexed { i, (x, color) ->
        val foot = -31f * u
        drawRoundRect(color, Offset((x - 1.2f) * u, foot - 9f * u), Size(2.4f * u, 10f * u), CornerRadius(1f * u))
        repeat(2) { stripe ->
            val y = foot - (2.5f + stripe * 3.5f) * u
            drawLine(Color.White.copy(alpha = 0.8f), Offset((x - 1.1f) * u, y), Offset((x + 1.1f) * u, y - 1.2f * u), 0.9f * u)
        }
        val burns = part(time, OPENS_AT + 0.7f + i * 0.15f, 0.25f)
        if (burns > 0f) drawFlame(Offset(x * u, foot - 10f * u), u * burns, time * 9f + i * 2f)
    }
}

private fun DrawScope.drawTier(u: Float, width: Float, height: Float, bottom: Float, icing: Color, drips: Int) {
    val left = -width / 2f * u
    val top = (bottom - height) * u
    drawRoundRect(Sponge, Offset(left, top), Size(width * u, height * u), CornerRadius(2.5f * u))
    drawRoundRect(icing, Offset(left - 0.8f * u, top - 1f * u), Size((width + 1.6f) * u, 5.5f * u), CornerRadius(2.5f * u))
    val step = width * u / drips
    repeat(drips) { i ->
        val long = (6.5f + 3f * noise(i + drips)) * u
        drawRoundRect(icing, Offset(left + i * step + step * 0.14f, top), Size(step * 0.72f, long), CornerRadius(step * 0.36f))
    }
}

private fun DrawScope.drawFlame(foot: Offset, u: Float, phase: Float) {
    val middle = foot - Offset(0f, 3f * u)
    drawCircle(Brush.radialGradient(listOf(Gold.copy(alpha = 0.55f), Color.Transparent), middle, 9f * u), 9f * u, middle)
    val tip = Offset(foot.x + sin(phase) * 0.9f * u, foot.y - (6.6f + 0.6f * sin(phase * 1.7f)) * u)
    fun flame(wide: Float, tip: Offset) = Path().apply {
        moveTo(tip.x, tip.y)
        quadraticTo(foot.x + wide * 1.5f, foot.y - 2f * u, foot.x, foot.y)
        quadraticTo(foot.x - wide * 1.5f, foot.y - 2f * u, tip.x, tip.y)
    }
    drawPath(flame(2.2f * u, tip), Color(0xFFFF9F45))
    drawPath(flame(1.1f * u, Offset(tip.x, foot.y - 4f * u)), Color(0xFFFFF3B0))
}

/** Thrown out of the box, then it sails down. */
private fun DrawScope.drawConfetti(from: Offset, u: Float, age: Float) {
    if (age < 0f) return
    repeat(80) { i ->
        val own = age - noise(i * 7 + 1) * 0.25f
        if (own < 0f) return@repeat
        val aside = (noise(i * 7 + 2) - 0.5f) * 2f
        val thrown = 1f - exp(-3f * own)
        val x = from.x + aside * size.width * 0.62f * thrown + sin(own * 2.2f + i) * 3f * u
        val y = from.y - (45f + 75f * noise(i * 7 + 3)) * u * thrown + (7f + 9f * noise(i * 7 + 4)) * u * own * own.coerceAtMost(1.6f)
        if (y > size.height + 4f * u) return@repeat
        val turn = own * (120f + 240f * noise(i * 7 + 5)) + i * 40f
        // Seen from the side it is thin
        val long = 3.4f * u * (0.25f + 0.75f * abs(cos(own * 5f + i)))
        val color = PartyColors[i % PartyColors.size]
        rotate(turn, Offset(x, y)) {
            if (i % 3 == 0) drawCircle(color, 1.1f * u, Offset(x, y))
            else drawRoundRect(color, Offset(x - 1f * u, y - long / 2f), Size(2f * u, long), CornerRadius(0.5f * u))
        }
    }
}
