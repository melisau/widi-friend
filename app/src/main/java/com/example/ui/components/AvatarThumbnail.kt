package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.example.model.AvatarStyle
import com.example.model.Pet3DRenderer
import com.example.model.PetPoseState
import com.example.model.PetSpecies

/**
 * Renders a circular avatar thumbnail showing the real customized chibi character
 * for human species (GIRL / BOY) or the adorable plushie photo for pet species.
 */
@Composable
fun AvatarThumbnail(
    species: PetSpecies,
    avatarStyle: AvatarStyle,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(species.backdropColor)
    ) {
        if (species.isHuman) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawIntoCanvas { composeCanvas ->
                    Pet3DRenderer.drawPet(
                        canvas = composeCanvas.nativeCanvas,
                        width = this.size.width,
                        height = this.size.height,
                        species = species,
                        pose = PetPoseState(yawDeg = 0f, lookY = 0f),
                        transparentMode = false,
                        avatarStyle = avatarStyle
                    )
                }
            }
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
