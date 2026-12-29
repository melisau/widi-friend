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

/** How far down the head of a person of medium height is in a square picture. */
private const val HEAD_CENTER = 0.39f

/**
 * Renders a circular avatar thumbnail showing the real customized chibi character
 * for human species (GIRL / BOY) or the adorable plushie photo for pet species. With [headZoom] it
 * shows a person's head that much larger, and everybody at the same height.
 */
@Composable
fun AvatarThumbnail(
    species: PetSpecies,
    avatarStyle: AvatarStyle,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier,
    headZoom: Float? = null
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
            val picture = remember(species, avatarStyle, pixels, headZoom) {
                Bitmap.createBitmap(pixels, pixels, Bitmap.Config.ARGB_8888).also { bitmap ->
                    val canvas = Canvas(bitmap)
                    val body = pixels * (headZoom ?: 1f)
                    if (headZoom != null) canvas.translate((pixels - body) / 2f, pixels * 0.54f - body * HEAD_CENTER)
                    Pet3DRenderer.drawPet(
                        canvas = canvas,
                        width = body,
                        height = body,
                        species = species,
                        pose = PetPoseState(),
                        avatarStyle = if (headZoom == null) avatarStyle else avatarStyle.copy(height = HeightType.MEDIUM)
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
