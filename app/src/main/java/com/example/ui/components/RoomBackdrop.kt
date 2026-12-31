package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.unit.dp
import com.example.model.PetSpecies
import com.example.model.WeatherEffect
import java.util.Calendar

/** What is outside the window. */
enum class WindowSky(val top: Color, val bottom: Color) {
    MORNING(Color(0xFF9FD3F5), Color(0xFFFFE3C2)),
    DAY(Color(0xFF7CC4F5), Color(0xFFD9F1FF)),
    EVENING(Color(0xFF8A6FC0), Color(0xFFFFB088)),
    NIGHT(Color(0xFF1E2350), Color(0xFF4B4A8C)),
    GREY(Color(0xFF9FB0C3), Color(0xFFDCE4EC));

    companion object {
        /** The chosen weather goes before the hour, but it never makes a night bright. */
        fun of(hour: Int, weather: WeatherEffect): WindowSky = when {
            weather == WeatherEffect.MOON -> NIGHT
            weather == WeatherEffect.SUN -> DAY
            hour >= 20 || hour < 6 -> NIGHT
            weather != WeatherEffect.NONE -> GREY
            hour < 9 -> MORNING
            hour < 17 -> DAY
            else -> EVENING
        }
    }
}

/**
 * The room behind the furniture: wallpaper, window, pictures, floor and rug. Wall and floor go on
 * beyond the bounds, so that they fill a whole card around the stage; the card has to clip them.
 *
 * It has a layer of its own and nothing in it moves, so the animation in front never redraws it.
 */
@Composable
fun RoomBackdrop(
    species: PetSpecies,
    weather: WeatherEffect,
    modifier: Modifier = Modifier,
    /** Colors the wall, for what is going on. */
    tint: Color = Color.Transparent,
    /** Without it only wall, floor and rug, for a close look at the character. */
    decorated: Boolean = true
) {
    val now by rememberNow()
    val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
    val sky = WindowSky.of(hour, weather)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Canvas(modifier.fillMaxSize().graphicsLayer()) {
        drawRoom(RoomColors(species, isDark), sky, tint, decorated)
    }
}

private class RoomColors(species: PetSpecies, isDark: Boolean) {
    val accent = species.accentColor
    val wall = if (isDark) lerp(Color(0xFF342943), accent, 0.08f) else lerp(species.backdropColor, accent, 0.07f)
    val stripe = Color.White.copy(alpha = if (isDark) 0.025f else 0.38f)
    val trim = if (isDark) Color(0xFF54456A) else Color.White
    val trimShade = if (isDark) Color(0xFF251C31) else Color(0xFFD9BFB2)
    val floorFar = if (isDark) Color(0xFF55404F) else Color(0xFFEFCBA5)
    val floorNear = if (isDark) Color(0xFF3B2C3E) else Color(0xFFF9E3CB)
    val plank = if (isDark) Color(0x40140C1A) else Color(0x3DA8683A)
    val rug = lerp(if (isDark) Color(0xFF4A3B5E) else Color.White, accent, if (isDark) 0.30f else 0.34f)
    val rugRing = lerp(rug, if (isDark) Color(0xFF241A30) else Color.White, 0.5f)
}

private fun DrawScope.drawRoom(colors: RoomColors, sky: WindowSky, tint: Color, decorated: Boolean) {
    val far = 1200.dp.toPx()
    // The feet are at 0.89 of the height, see RoomLayout
    val horizon = size.height * 0.75f

    drawRect(colors.wall, Offset(-far, -far), Size(size.width + 2 * far, far + horizon))
    val stripe = 14.dp.toPx()
    var x = size.width / 2 - stripe / 2
    while (x > -40.dp.toPx()) x -= stripe * 2
    while (x < size.width + 40.dp.toPx()) {
        drawRect(colors.stripe, Offset(x, -far), Size(stripe, far + horizon))
        x += stripe * 2
    }
    drawRect(tint, Offset(-far, -far), Size(size.width + 2 * far, far + horizon))

    // Floor, with boards that run towards the viewer
    drawRect(
        Brush.verticalGradient(listOf(colors.floorFar, colors.floorNear), horizon, size.height * 1.3f),
        Offset(-far, horizon), Size(size.width + 2 * far, far)
    )
    val center = Offset(size.width / 2, horizon - size.height * 0.9f)
    for (i in -9..9) {
        val atHorizon = size.width / 2 + (i + 0.5f) * 44.dp.toPx()
        val slope = (atHorizon - center.x) / (horizon - center.y)
        val end = size.height * 2.2f
        drawLine(colors.plank, Offset(atHorizon, horizon), Offset(center.x + slope * (end - center.y), end), 1.dp.toPx())
    }
    val skirting = 7.dp.toPx()
    drawRect(colors.trim, Offset(-far, horizon - skirting), Size(size.width + 2 * far, skirting))
    drawRect(colors.trimShade, Offset(-far, horizon), Size(size.width + 2 * far, 1.5.dp.toPx()))

    val rug = Size(size.width * 0.66f, size.height * 0.17f)
    val rugAt = Offset((size.width - rug.width) / 2, size.height * 0.89f - rug.height * 0.46f)
    drawOval(colors.plank, rugAt + Offset(0f, 2.dp.toPx()), rug)
    drawOval(colors.rug, rugAt, rug)
    val inset = 5.dp.toPx()
    drawOval(
        colors.rugRing, rugAt + Offset(inset * 2, inset), Size(rug.width - inset * 4, rug.height - inset * 2),
        style = Stroke(1.5.dp.toPx())
    )

    if (decorated) {
        drawWindow(colors, sky)
        drawPictures(colors)
    }
}

/** On the right, above the desk. */
private fun DrawScope.drawWindow(colors: RoomColors, sky: WindowSky) {
    val pane = Size(76.dp.toPx(), size.height * 0.40f)
    val at = Offset(size.width - pane.width - 18.dp.toPx(), 9.dp.toPx())
    val frame = 5.dp.toPx()
    val round = CornerRadius(pane.width / 2)
    val low = CornerRadius(3.dp.toPx())
    fun arch(grow: Float) = Path().apply {
        addRoundRect(
            RoundRect(
                Rect(at.x - grow, at.y - grow, at.x + pane.width + grow, at.y + pane.height + grow),
                topLeft = round, topRight = round, bottomLeft = low, bottomRight = low
            )
        )
    }
    drawPath(arch(frame + 1.dp.toPx()), colors.trimShade)
    drawPath(arch(frame), colors.trim)
    clipPath(arch(0f)) {
        drawRect(Brush.verticalGradient(listOf(sky.top, sky.bottom), at.y, at.y + pane.height), at, pane)
        fun spot(x: Float, y: Float) = at + Offset(pane.width * x, pane.height * y)
        when (sky) {
            WindowSky.NIGHT -> {
                val moon = 9.dp.toPx()
                drawCircle(Color(0x33FFF3C4), moon * 1.7f, spot(0.70f, 0.32f))
                drawCircle(Color(0xFFFFF3C4), moon, spot(0.70f, 0.32f))
                listOf(0.22f to 0.36f, 0.38f to 0.18f, 0.32f to 0.58f, 0.62f to 0.62f, 0.86f to 0.56f).forEach { (x, y) ->
                    drawCircle(Color.White, 1.2.dp.toPx(), spot(x, y))
                }
            }
            WindowSky.GREY -> {
                cloud(spot(0.36f, 0.34f), 9.dp.toPx(), Color(0xFFF4F7FA))
                cloud(spot(0.72f, 0.54f), 8.dp.toPx(), Color(0xFFE6ECF2))
            }
            else -> {
                val low = sky != WindowSky.DAY
                drawCircle(Color(0x40FFF1B8), 15.dp.toPx(), spot(0.70f, if (low) 0.58f else 0.32f))
                drawCircle(Color(0xFFFFE08A), 9.dp.toPx(), spot(0.70f, if (low) 0.58f else 0.32f))
                cloud(spot(0.30f, 0.44f), 7.dp.toPx(), Color.White.copy(alpha = 0.9f))
            }
        }
        // Hills
        val isNight = sky == WindowSky.NIGHT
        drawCircle(if (isNight) Color(0xFF2F4A5C) else Color(0xFF9ED3A0), pane.width * 0.62f, spot(0.16f, 1.34f))
        drawCircle(if (isNight) Color(0xFF263E50) else Color(0xFF7CC08A), pane.width * 0.62f, spot(0.88f, 1.42f))
    }
    val bar = 3.dp.toPx()
    drawRect(colors.trim, at + Offset((pane.width - bar) / 2, 0f), Size(bar, pane.height))
    drawRect(colors.trim, at + Offset(0f, pane.height * 0.52f), Size(pane.width, bar))
    val sill = Offset(at.x - 11.dp.toPx(), at.y + pane.height + 2.dp.toPx())
    val board = Size(pane.width + 22.dp.toPx(), 6.dp.toPx())
    drawRoundRect(colors.trimShade, sill + Offset(0f, 1.5.dp.toPx()), board, CornerRadius(3.dp.toPx()))
    drawRoundRect(colors.trim, sill, board, CornerRadius(3.dp.toPx()))
}

private fun DrawScope.cloud(at: Offset, r: Float, color: Color) {
    drawCircle(color, r, at)
    drawCircle(color, r * 0.75f, at + Offset(-r, r * 0.3f))
    drawCircle(color, r * 0.75f, at + Offset(r, r * 0.3f))
}

/** On the left, above the sofa: a heart and a landscape. */
private fun DrawScope.drawPictures(colors: RoomColors) {
    fun framed(left: Float, top: Float, width: Float, height: Float, paper: Color): Rect {
        val rect = Rect(Offset(left.dp.toPx(), size.height * top), Size(width.dp.toPx(), height.dp.toPx()))
        val edge = 3.dp.toPx()
        drawRoundRect(colors.trimShade, rect.topLeft + Offset(0f, 1.5.dp.toPx()), rect.size, CornerRadius(4.dp.toPx()))
        drawRoundRect(colors.trim, rect.topLeft, rect.size, CornerRadius(4.dp.toPx()))
        drawRoundRect(paper, rect.topLeft + Offset(edge, edge), Size(rect.width - 2 * edge, rect.height - 2 * edge), CornerRadius(2.dp.toPx()))
        return rect
    }

    val first = framed(18f, 0.12f, 32f, 38f, Color(0xFFFFDCE3))
    val r = 5.dp.toPx()
    val c = first.center
    drawPath(Path().apply {
        moveTo(c.x, c.y + r * 1.4f)
        cubicTo(c.x - r * 2.6f, c.y - r * 0.4f, c.x - r * 1.1f, c.y - r * 2f, c.x, c.y - r * 0.6f)
        cubicTo(c.x + r * 1.1f, c.y - r * 2f, c.x + r * 2.6f, c.y - r * 0.4f, c.x, c.y + r * 1.4f)
        close()
    }, Color(0xFFFF6B81))

    val second = framed(58f, 0.18f, 38f, 28f, Color(0xFFBFE5F2))
    val edge = 3.dp.toPx()
    clipPath(Path().apply { addRect(Rect(second.left + edge, second.top + edge, second.right - edge, second.bottom - edge)) }) {
        drawCircle(Color(0xFFFFD166), 4.dp.toPx(), second.topLeft + Offset(second.width * 0.70f, second.height * 0.38f))
        drawCircle(Color(0xFF6DB58A), 14.dp.toPx(), second.topLeft + Offset(second.width * 0.32f, second.height * 1.12f))
        drawCircle(Color(0xFF8FCB9B), 14.dp.toPx(), second.topLeft + Offset(second.width * 0.78f, second.height * 1.22f))
    }
}
