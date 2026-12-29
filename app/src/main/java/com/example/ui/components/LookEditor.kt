package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AvatarStyle
import com.example.model.Beard
import com.example.model.EyeColor
import com.example.model.EyeShape
import com.example.model.FrameColor
import com.example.model.Glasses
import com.example.model.HairColor
import com.example.model.HairStyle
import com.example.model.HeightType
import com.example.model.OutfitColor
import com.example.model.PetSpecies
import com.example.model.SkinTone
import com.example.ui.theme.BerryInk

private enum class LookTab(@StringRes val labelRes: Int) {
    HAIR(R.string.look_hair), EYES(R.string.look_eyes), GLASSES(R.string.look_glasses),
    BEARD(R.string.look_beard), OUTFIT(R.string.look_outfit), BODY(R.string.look_body)
}

/** Eyes and beards are small, so their pictures show little more than the face. */
private const val FACE_ZOOM = 2.1f

/** Everything about the look of a human character, one part at a time. */
@Composable
fun LookEditor(species: PetSpecies, style: AvatarStyle, onChange: (AvatarStyle) -> Unit) {
    var chosenTab by rememberSaveable { mutableStateOf(LookTab.HAIR) }
    val tabs = if (species == PetSpecies.BOY) LookTab.entries else LookTab.entries - LookTab.BEARD
    val tab = if (chosenTab in tabs) chosenTab else LookTab.HAIR
    Column(
        modifier = Modifier.testTag("avatar_customizer_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SecondaryScrollableTabRow(selectedTabIndex = tabs.indexOf(tab), containerColor = Color.Transparent, edgePadding = 0.dp, minTabWidth = 64.dp) {
            tabs.forEach { entry ->
                Tab(
                    selected = tab == entry,
                    onClick = { chosenTab = entry },
                    text = { Text(stringResource(entry.labelRes), style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("look_tab_${entry.name.lowercase()}")
                )
            }
        }

        /** Choices shown on the character itself. */
        @Composable
        fun <T : Enum<T>> Looks(options: List<T>, chosen: T, tag: String, label: (T) -> Int, zoom: Float = HEAD_ZOOM, shown: (AvatarStyle) -> AvatarStyle = { it }, with: (T) -> AvatarStyle) =
            OptionRow(options, chosen, spacing = 4) { option ->
                AvatarChoice(
                    label = stringResource(label(option)),
                    species = species,
                    avatarStyle = shown(with(option)),
                    selected = option == chosen,
                    onClick = { onChange(with(option)) },
                    testTag = "${tag}_${option.name.lowercase()}",
                    headZoom = zoom
                )
            }

        @Composable
        fun <T : Enum<T>> Colors(options: List<T>, chosen: T, tag: String, label: (T) -> Int, color: (T) -> Int, with: (T) -> AvatarStyle) =
            OptionRow(options, chosen, spacing = 8) { option ->
                ColorSwatch(
                    swatchColor = Color(color(option)),
                    label = stringResource(label(option)),
                    selected = option == chosen,
                    onClick = { onChange(with(option)) },
                    testTag = "${tag}_${option.name.lowercase()}"
                )
            }

        // As high as the highest part, so that nothing below jumps
        Column(modifier = Modifier.heightIn(min = 152.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (tab) {
                LookTab.HAIR -> {
                    Looks(HairStyle.entries, style.hairStyle, "hair_style", { it.labelRes }) { style.copy(hairStyle = it) }
                    Colors(HairColor.entries, style.hairColor, "hair_color", { it.labelRes }, { it.hex }) { style.copy(hairColor = it) }
                }
                LookTab.EYES -> {
                    // The pictures leave out the glasses, which would hide the eyes
                    Looks(EyeShape.entries, style.eyeShape, "eyes", { it.labelRes }, FACE_ZOOM, { it.copy(glasses = Glasses.NONE) }) { style.copy(eyeShape = it) }
                    Colors(EyeColor.entries, style.eyeColor, "eye_color", { it.labelRes }, { it.hex }) { style.copy(eyeColor = it) }
                }
                LookTab.GLASSES -> {
                    Looks(Glasses.entries, style.glasses, "glasses", { it.labelRes }, FACE_ZOOM) { style.copy(glasses = it) }
                    if (style.glasses != Glasses.NONE) {
                        Colors(FrameColor.entries, style.frameColor, "frame", { it.labelRes }, { it.hex }) { style.copy(frameColor = it) }
                    }
                }
                LookTab.BEARD -> Looks(Beard.entries, style.beard, "beard", { it.labelRes }, FACE_ZOOM) { style.copy(beard = it) }
                LookTab.OUTFIT -> Colors(OutfitColor.entries, style.outfitColor, "outfit_color", { it.labelRes }, { it.hex }) { style.copy(outfitColor = it) }
                LookTab.BODY -> {
                    OptionRow(HeightType.entries, style.height, spacing = 8) { height ->
                        ChoicePill(
                            label = stringResource(height.labelRes),
                            selected = style.height == height,
                            onClick = { onChange(style.copy(height = height)) },
                            testTag = "height_${height.name.lowercase()}"
                        )
                    }
                    Colors(SkinTone.entries, style.skinTone, "skin_tone", { it.labelRes }, { it.midHex }) { style.copy(skinTone = it) }
                }
            }
        }
    }
}

/** One line of choices that starts where the [chosen] one is. */
@Composable
private fun <T : Enum<T>> OptionRow(options: List<T>, chosen: T, spacing: Int, option: @Composable (T) -> Unit) = key(options) {
    LazyRow(
        state = rememberLazyListState(initialFirstVisibleItemIndex = (options.indexOf(chosen) - 1).coerceAtLeast(0)),
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.dp)
    ) {
        items(options, key = { it.name }) { option(it) }
    }
}

@Composable
private fun ColorSwatch(
    swatchColor: Color,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(selected, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                .padding(4.dp)
                .size(36.dp)
                .background(swatchColor, CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (swatchColor.luminance() > 0.4f) BerryInk else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
