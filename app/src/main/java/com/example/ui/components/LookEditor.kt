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
import com.example.model.Bag
import com.example.model.Beard
import com.example.model.BottomStyle
import com.example.model.Bracelet
import com.example.model.Carried
import com.example.model.ClothColor
import com.example.model.ExtraColor
import com.example.model.EyeColor
import com.example.model.EyeShape
import com.example.model.Figure
import com.example.model.FrameColor
import com.example.model.Glasses
import com.example.model.HairColor
import com.example.model.HairExtra
import com.example.model.HairStyle
import com.example.model.HeightType
import com.example.model.JewelColor
import com.example.model.Lipstick
import com.example.model.Necklace
import com.example.model.OutfitColor
import com.example.model.PetSpecies
import com.example.model.Ring
import com.example.model.ShoeStyle
import com.example.model.SkinTone
import com.example.model.TopStyle
import com.example.ui.theme.BerryInk

private enum class LookTab(@StringRes val labelRes: Int) {
    HAIR(R.string.look_hair), BEARD(R.string.look_beard), CLOTHES(R.string.look_outfit), EXTRAS(R.string.look_extras),
    EYES(R.string.look_eyes), GLASSES(R.string.look_glasses), BODY(R.string.look_body)
}

private enum class ClothesPart(@StringRes val labelRes: Int) {
    TOP(R.string.look_top), BOTTOM(R.string.look_bottom), SHOES(R.string.look_shoes)
}

private enum class ExtrasPart(@StringRes val labelRes: Int) {
    HAIR_EXTRA(R.string.look_hair_extra), BAG(R.string.look_bag), CARRIED(R.string.look_carried), LIPSTICK(R.string.look_lipstick), NECKLACE(R.string.look_necklace), RING(R.string.look_ring), BRACELET(R.string.look_bracelet)
}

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
        Column(modifier = Modifier.heightIn(min = 152.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (tab) {
                LookTab.HAIR -> {
                    Looks(species, HairStyle.entries, style.hairStyle, "hair_style", { it.labelRes }, LookFocus.HEAD, onChange) { style.copy(hairStyle = it) }
                    Colors(HairColor.entries, style.hairColor, "hair_color", { it.labelRes }, { it.hex }, onChange) { style.copy(hairColor = it) }
                }
                LookTab.BEARD -> Looks(species, Beard.entries, style.beard, "beard", { it.labelRes }, LookFocus.FACE, onChange) { style.copy(beard = it) }
                LookTab.CLOTHES -> Clothes(species, style, onChange)
                LookTab.EXTRAS -> Extras(species, style, onChange)
                LookTab.EYES -> {
                    // The pictures leave out the glasses, which would hide the eyes
                    Looks(species, EyeShape.entries, style.eyeShape, "eyes", { it.labelRes }, LookFocus.FACE, onChange, { it.copy(glasses = Glasses.NONE) }) { style.copy(eyeShape = it) }
                    Colors(EyeColor.entries, style.eyeColor, "eye_color", { it.labelRes }, { it.hex }, onChange) { style.copy(eyeColor = it) }
                }
                LookTab.GLASSES -> {
                    Looks(species, Glasses.entries, style.glasses, "glasses", { it.labelRes }, LookFocus.FACE, onChange) { style.copy(glasses = it) }
                    if (style.glasses != Glasses.NONE) {
                        Colors(FrameColor.entries, style.frameColor, "frame", { it.labelRes }, { it.hex }, onChange) { style.copy(frameColor = it) }
                    }
                }
                LookTab.BODY -> {
                    Looks(species, Figure.entries, style.figure, "figure", { it.labelRes }, null, onChange) { style.copy(figure = it) }
                    OptionRow(HeightType.entries, style.height, spacing = 8) { height ->
                        ChoicePill(
                            label = stringResource(height.labelRes),
                            selected = style.height == height,
                            onClick = { onChange(style.copy(height = height)) },
                            testTag = "height_${height.name.lowercase()}"
                        )
                    }
                    Colors(SkinTone.entries, style.skinTone, "skin_tone", { it.labelRes }, { it.midHex }, onChange) { style.copy(skinTone = it) }
                }
            }
        }
    }
}

@Composable
private fun Clothes(species: PetSpecies, style: AvatarStyle, onChange: (AvatarStyle) -> Unit) {
    var part by rememberSaveable { mutableStateOf(ClothesPart.TOP) }
    val isWoman = species == PetSpecies.GIRL
    Parts(ClothesPart.entries, part, { it.labelRes }) { part = it }
    when (part) {
        ClothesPart.TOP -> {
            Looks(species, TopStyle.entries.filter { isWoman || !it.forWomen }, style.top, "top", { it.labelRes }, LookFocus.TOP, onChange) { style.copy(top = it) }
            Colors(OutfitColor.entries, style.outfitColor, "outfit_color", { it.labelRes }, { it.hex }, onChange) { style.copy(outfitColor = it) }
        }
        ClothesPart.BOTTOM -> {
            // A dress covers them, so choosing one takes the dress off
            val isDress = style.top == TopStyle.DRESS
            val dressed = if (isDress) style.copy(top = TopStyle.TEE) else style
            Looks(species, BottomStyle.entries.filter { isWoman || !it.forWomen }, style.bottom.takeIf { !isDress }, "bottom", { it.labelRes }, LookFocus.BOTTOM, onChange) { dressed.copy(bottom = it) }
            if (!isDress) Colors(ClothColor.entries, style.bottomColor, "bottom_color", { it.labelRes }, { it.pants(isWoman) }, onChange) { style.copy(bottomColor = it) }
        }
        ClothesPart.SHOES -> {
            Looks(species, ShoeStyle.entries, style.shoes, "shoes", { it.labelRes }, LookFocus.FEET, onChange) { style.copy(shoes = it) }
            Colors(ClothColor.entries, style.shoeColor, "shoe_color", { it.labelRes }, { it.shoes(isWoman) }, onChange) { style.copy(shoeColor = it) }
        }
    }
}

@Composable
private fun Extras(species: PetSpecies, style: AvatarStyle, onChange: (AvatarStyle) -> Unit) {
    var chosenPart by rememberSaveable { mutableStateOf(ExtrasPart.HAIR_EXTRA) }
    val parts = if (species == PetSpecies.GIRL) ExtrasPart.entries else ExtrasPart.entries - ExtrasPart.LIPSTICK
    val part = if (chosenPart in parts) chosenPart else ExtrasPart.HAIR_EXTRA
    Parts(parts, part, { it.labelRes }) { chosenPart = it }
    val isWorn = when (part) {
        ExtrasPart.HAIR_EXTRA -> {
            Looks(species, HairExtra.entries, style.hairExtra, "hair_extra", { it.labelRes }, LookFocus.HEAD, onChange) { style.copy(hairExtra = it) }
            if (style.hairExtra != HairExtra.NONE) {
                Colors(ExtraColor.entries, style.extraColor, "extra_color", { it.labelRes }, { it.hex }, onChange) { style.copy(extraColor = it) }
            }
            false
        }
        ExtrasPart.BAG -> {
            Looks(species, Bag.entries, style.bag, "bag", { it.labelRes }, LookFocus.BOTTOM, onChange) { style.copy(bag = it) }
            false
        }
        ExtrasPart.CARRIED -> {
            Looks(species, Carried.entries, style.carried, "carried", { it.labelRes }, LookFocus.TOP, onChange) { style.copy(carried = it) }
            false
        }
        ExtrasPart.LIPSTICK -> {
            Looks(species, Lipstick.entries, style.lipstick, "lipstick", { it.labelRes }, LookFocus.FACE, onChange) { style.copy(lipstick = it) }
            false
        }
        ExtrasPart.NECKLACE -> {
            Looks(species, Necklace.entries, style.necklace, "necklace", { it.labelRes }, LookFocus.NECK, onChange) { style.copy(necklace = it) }
            style.necklace != Necklace.NONE
        }
        ExtrasPart.RING -> {
            Looks(species, Ring.entries, style.ring, "ring", { it.labelRes }, LookFocus.RING, onChange) { style.copy(ring = it) }
            style.ring != Ring.NONE
        }
        ExtrasPart.BRACELET -> {
            Looks(species, Bracelet.entries, style.bracelet, "bracelet", { it.labelRes }, LookFocus.WRIST, onChange) { style.copy(bracelet = it) }
            style.bracelet != Bracelet.NONE
        }
    }
    // Necklace, ring and bracelet are of the same metal
    if (isWorn) Colors(JewelColor.entries, style.jewelColor, "jewel_color", { it.labelRes }, { it.hex }, onChange) { style.copy(jewelColor = it) }
}

@Composable
private fun <T : Enum<T>> Parts(parts: List<T>, chosen: T, label: (T) -> Int, onChoose: (T) -> Unit) = PillRow {
    parts.forEach { part ->
        ChoicePill(
            label = stringResource(label(part)),
            selected = part == chosen,
            onClick = { onChoose(part) },
            testTag = "look_part_${part.name.lowercase()}"
        )
    }
}

/** Choices shown on the character itself, each picture [shown] with the change that the choice makes. */
@Composable
private fun <T : Enum<T>> Looks(
    species: PetSpecies, options: List<T>, chosen: T?, tag: String, label: (T) -> Int, focus: LookFocus?,
    onChange: (AvatarStyle) -> Unit, shown: (AvatarStyle) -> AvatarStyle = { it }, with: (T) -> AvatarStyle
) = OptionRow(options, chosen, spacing = 4) { option ->
    AvatarChoice(
        label = stringResource(label(option)),
        species = species,
        avatarStyle = shown(with(option)),
        selected = option == chosen,
        onClick = { onChange(with(option)) },
        testTag = "${tag}_${option.name.lowercase()}",
        focus = focus
    )
}

@Composable
private fun <T : Enum<T>> Colors(
    options: List<T>, chosen: T, tag: String, label: (T) -> Int, color: (T) -> Int,
    onChange: (AvatarStyle) -> Unit, with: (T) -> AvatarStyle
) = OptionRow(options, chosen, spacing = 8) { option ->
    ColorSwatch(
        swatchColor = Color(color(option)),
        label = stringResource(label(option)),
        selected = option == chosen,
        onClick = { onChange(with(option)) },
        testTag = "${tag}_${option.name.lowercase()}"
    )
}

/** More choices than this stand in two lines, so that they are found without much scrolling. */
private const val ONE_LINE = 7

/** Choices that start where the [chosen] one is. */
@Composable
private fun <T : Enum<T>> OptionRow(options: List<T>, chosen: T?, spacing: Int, option: @Composable (T) -> Unit) {
    val columns = options.chunked(if (options.size > ONE_LINE) 2 else 1)
    key(options) {
        LazyRow(
            state = rememberLazyListState(initialFirstVisibleItemIndex = (columns.indexOfFirst { chosen in it } - 1).coerceAtLeast(0)),
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.dp)
        ) {
            items(columns, key = { it.first().name }) { column ->
                Column(verticalArrangement = Arrangement.spacedBy(spacing.dp)) { column.forEach { option(it) } }
            }
        }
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
