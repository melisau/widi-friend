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
import com.example.model.HeightType
import com.example.model.Pet3DRenderer
import com.example.model.PetPoseState
import com.example.model.PetSpecies

/**
 * The part of a person that a small picture shows, [zoom] times as large: the point [x], [y] of the
 * whole square picture of somebody of medium height comes to the middle, or to [at] of the height.
 */
enum class LookFocus(val zoom: Float, val y: Float, val x: Float = 0.5f, val at: Float = 0.5f) {
    HEAD(1.55f, 0.39f, at = 0.54f),
    /** Eyes and beards are small. */
    FACE(2.1f, 0.39f, at = 0.54f),
    NECK(3f, 0.6f),
    TOP(2.2f, 0.66f),
    BOTTOM(2.6f, 0.78f),
    FEET(3.4f, 0.85f),
    RING(4f, 0.7f, x = 0.67f),
    WRIST(4f, 0.68f, x = 0.33f)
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
                    val body = pixels * (focus?.zoom ?: 1f)
                    if (focus != null) canvas.translate(pixels / 2f - body * focus.x, pixels * focus.at - body * focus.y)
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
