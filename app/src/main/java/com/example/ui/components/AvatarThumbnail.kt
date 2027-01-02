package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.example.model.AvatarStyle
import com.example.model.Figure
import com.example.model.HeightType
import com.example.model.Pet3DRenderer
import com.example.model.PetPoseState
import com.example.model.PetSpecies

/** A part of a person: [zoom] times as large, with the point [x], [y] of the whole picture in the middle. */
private class Spot(val zoom: Float, val y: Float, val x: Float = 0.5f)

/** The part of a person of medium height that a small picture shows; an [adult] has it elsewhere. */
enum class LookFocus(private val small: Spot, private val adult: Spot, private val at: Float = 0.5f) {
    HEAD(Spot(1.62f, 0.36f), Spot(1.86f, 0.30f), at = 0.54f),
    /** Eyes and beards are small. */
    FACE(Spot(2.25f, 0.37f), Spot(2.55f, 0.32f), at = 0.54f),
    NECK(Spot(3.2f, 0.56f), Spot(3.7f, 0.49f)),
    TOP(Spot(2.2f, 0.62f), Spot(2.5f, 0.55f)),
    BOTTOM(Spot(2.6f, 0.77f), Spot(2.1f, 0.75f)),
    FEET(Spot(3.4f, 0.85f), Spot(3.6f, 0.86f)),
    RING(Spot(4f, 0.67f, x = 0.70f), Spot(4.6f, 0.60f, x = 0.66f)),
    WRIST(Spot(4f, 0.65f, x = 0.31f), Spot(4.6f, 0.58f, x = 0.35f));

    private fun spot(isAdult: Boolean) = if (isAdult) adult else small

    fun zoom(isAdult: Boolean) = spot(isAdult).zoom

    /** Moves a picture that is zoomed already, so that the spot comes to its place in one of the size [pixels]. */
    fun place(canvas: Canvas, pixels: Float, isAdult: Boolean) = spot(isAdult).run {
        canvas.translate(pixels / 2f - pixels * zoom * x, pixels * at - pixels * zoom * y)
    }
}

/**
 * Renders a circular avatar thumbnail showing the real customized chibi character
 * for human species (GIRL / BOY) or the adorable plushie photo for pet species. With a
 * [focus] it shows that part of a person, and everybody at the same height.
 */
@Composable
fun AvatarThumbnail(
    species: PetSpecies,
    avatarStyle: AvatarStyle,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier,
    focus: LookFocus? = null
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(species.backdropColor)
    ) {
        if (species.isHuman) {
            // Drawn once and kept as a picture, so lists and moving screens stay light
            val pixels = with(LocalDensity.current) { size.roundToPx() }.coerceAtLeast(1)
            val picture = remember(species, avatarStyle, pixels, focus) {
                Bitmap.createBitmap(pixels, pixels, Bitmap.Config.ARGB_8888).also { bitmap ->
                    val canvas = Canvas(bitmap)
                    val isAdult = species.isHuman && avatarStyle.figure == Figure.ADULT
                    val body = pixels * (focus?.zoom(isAdult) ?: 1f)
                    focus?.place(canvas, pixels.toFloat(), isAdult)
                    Pet3DRenderer.drawPet(
                        canvas = canvas,
                        width = body,
                        height = body,
                        species = species,
                        pose = PetPoseState(),
                        avatarStyle = if (focus == null) avatarStyle else avatarStyle.copy(height = HeightType.MEDIUM)
                    )
                }.asImageBitmap()
            }
            Image(
                bitmap = picture,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = species.drawableRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
