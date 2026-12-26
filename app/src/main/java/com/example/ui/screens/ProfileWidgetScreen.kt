package com.example.ui.screens

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Doorbell
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.KnockSoundPlayer
import com.example.model.AvatarStyle
import com.example.model.HairColor
import com.example.model.HairStyle
import com.example.model.HeightType
import com.example.model.HomeScene
import com.example.model.OutfitColor
import com.example.model.Pet3DRenderer
import com.example.model.PetPoseState
import com.example.model.PetSpecies
import com.example.model.SkinTone
import com.example.model.UserProfile
import com.example.model.WeatherEffect
import com.example.model.WeatherLayer
import com.example.model.WeatherOverlayRenderer
import com.example.ui.components.AppCard
import com.example.ui.components.AvatarChoice
import com.example.ui.components.ChoicePill
import com.example.ui.components.LocalWeatherSwitch
import com.example.ui.components.ScreenHeader
import com.example.ui.components.ScreenPadding
import com.example.ui.components.SectionTitle
import com.example.ui.components.fieldColors
import com.example.ui.components.rememberWidgetState
import com.example.ui.theme.BerryInk
import com.example.widget.PawsyWidgetState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ProfileWidgetScreen(
    profile: UserProfile,
    isBusy: Boolean,
    onSaveProfile: (String, String, PetSpecies, AvatarStyle) -> Unit,
    onSignOut: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    val context = LocalContext.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    // Not saved yet: stays when the phone is turned or another tab is opened
    var selectedSpecies by rememberSaveable(profile.petSpecies) { mutableStateOf(profile.speciesEnum) }
    var selectedAvatarStyle by rememberSaveable(
        profile.avatarStyle, profile.petSpecies,
        stateSaver = Saver<AvatarStyle, String>({ it.encode() }, { AvatarStyle.decode(it, profile.speciesEnum) })
    ) { mutableStateOf(profile.avatarStyleObj) }
    var petName by rememberSaveable(profile.petName) { mutableStateOf(profile.petName) }
    var displayName by rememberSaveable(profile.displayName) { mutableStateOf(profile.displayName) }
    var previewBackView by remember { mutableStateOf(false) }
    var customizerYaw by remember { mutableFloatStateOf(0f) }
    val widget by rememberWidgetState()
    val weatherEffect = widget.weatherEffect

    val isChanged = selectedSpecies != profile.speciesEnum || selectedAvatarStyle != profile.avatarStyleObj ||
        petName != profile.petName || displayName != profile.displayName

    // Live walking preview animation directly inside the transparent widget preview!
    val previewAnim = rememberInfiniteTransition(label = "transparent_widget_preview")
    val previewTime by previewAnim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4600, easing = LinearEasing), RepeatMode.Restart),
        label = "previewTime"
    )
    val previewWalkX = sin(previewTime * 2f * PI).toFloat() * 0.85f
    val previewYaw = if (cos(previewTime * 2f * PI) >= 0.0) 62f else -62f

    if (confirmSignOut) ConfirmDialog(
        R.string.sign_out_title, R.string.sign_out_text, R.string.settings_sign_out, "confirm_sign_out_button",
        onDismiss = { confirmSignOut = false }, onConfirm = onSignOut
    )
    if (confirmDelete) ConfirmDialog(
        R.string.delete_title, R.string.delete_text, R.string.delete_continue, "confirm_delete_button",
        onDismiss = { confirmDelete = false }, onConfirm = onDeleteAccount
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = ScreenPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { ScreenHeader(stringResource(R.string.settings_title)) }

            // The character: drag to spin, pick who it is, then how it looks
            item {
                AppCard {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(selectedSpecies.backdropColor)
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures { _, dragAmount ->
                                    var v = (customizerYaw + dragAmount * 0.85f) % 360f
                                    if (v > 180f) v -= 360f
                                    if (v < -180f) v += 360f
                                    customizerYaw = v
                                    previewBackView = kotlin.math.abs(v) > 90f
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawIntoCanvas { c ->
                                Pet3DRenderer.drawPet(
                                    canvas = c.nativeCanvas,
                                    width = size.width,
                                    height = size.height,
                                    species = selectedSpecies,
                                    pose = PetPoseState(
                                        yawDeg = customizerYaw + sin(previewTime * 2f * PI).toFloat() * 10f,
                                        waveStrength = if (!previewBackView) 0.45f else 0f,
                                        wavePhase = previewTime * 16f
                                    ),
                                    transparentMode = false,
                                    avatarStyle = selectedAvatarStyle
                                )
                            }
                        }
                        FilledIconButton(
                            onClick = {
                                previewBackView = !previewBackView
                                customizerYaw = if (previewBackView) 180f else 0f
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.8f),
                                contentColor = BerryInk
                            ),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .size(48.dp)
                                .testTag("toggle_customizer_view_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RotateRight,
                                contentDescription = stringResource(if (previewBackView) R.string.settings_front else R.string.settings_back)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PetSpecies.entries.forEach { species ->
                            AvatarChoice(
                                label = species.defaultName,
                                species = species,
                                avatarStyle = if (selectedSpecies == species) selectedAvatarStyle else AvatarStyle.defaultFor(species),
                                selected = selectedSpecies == species,
                                onClick = {
                                    if (species != selectedSpecies) {
                                        selectedSpecies = species
                                        // Hair and outfit that go with the new character
                                        if (species.isHuman) selectedAvatarStyle = AvatarStyle.defaultFor(species)
                                        if (petName.isBlank() || PetSpecies.entries.any { it.defaultName.equals(petName, ignoreCase = true) }) {
                                            petName = species.defaultName
                                        }
                                    }
                                },
                                testTag = "select_species_${species.name.lowercase()}",
                                description = when (species) {
                                    PetSpecies.GIRL -> stringResource(R.string.settings_woman)
                                    PetSpecies.BOY -> stringResource(R.string.settings_man)
                                    else -> "${species.defaultName}, ${stringResource(species.taglineRes)}"
                                }
                            )
                        }
                    }

                    AnimatedVisibility(visible = selectedSpecies.isHuman) {
                        LookEditor(selectedAvatarStyle, onChange = { selectedAvatarStyle = it })
                    }

                    TextField(
                        value = petName,
                        onValueChange = { if (it.length <= 24) petName = it },
                        label = { Text(stringResource(if (selectedSpecies.isHuman) R.string.settings_character_name else R.string.settings_pet_name)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = fieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_pet_name_input")
                    )
                    TextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 40) displayName = it },
                        label = { Text(stringResource(R.string.settings_nickname)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = fieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_display_name_input")
                    )
                    Button(
                        onClick = { onSaveProfile(displayName, petName, selectedSpecies, selectedAvatarStyle) },
                        enabled = !isBusy && isChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("save_pet_profile_button")
                    ) {
                        if (isBusy) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Text(stringResource(R.string.settings_save))
                    }
                }
            }

            // The widget: how it looks on a wallpaper, its weather, and the way to the home screen
            item {
                AppCard {
                    SectionTitle(stringResource(R.string.settings_preview))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(168.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF4C3F7D), Color(0xFF835EA1), Color(0xFFE07A8E))
                                )
                            )
                            .padding(8.dp)
                    ) {
                        Canvas(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            drawIntoCanvas { c ->
                                WeatherOverlayRenderer.drawWeather(
                                    canvas = c.nativeCanvas,
                                    width = size.width,
                                    height = size.height,
                                    effect = weatherEffect,
                                    progress = previewTime,
                                    loopSeconds = 4.6f,
                                    layer = WeatherLayer.BACK
                                )
                                HomeScene.draw(
                                    canvas = c.nativeCanvas,
                                    width = size.width,
                                    height = size.height,
                                    species = selectedSpecies,
                                    pose = PetPoseState(
                                        yawDeg = previewYaw,
                                        walkX = previewWalkX,
                                        walkCycle = previewTime * 22f,
                                        tailWag = previewTime * 18f,
                                        lookX = if (previewYaw > 0f) 0.4f else -0.4f
                                    ),
                                    mood = null,
                                    progress = previewTime,
                                    transparent = true,
                                    style = selectedAvatarStyle
                                )
                                WeatherOverlayRenderer.drawWeather(
                                    canvas = c.nativeCanvas,
                                    width = size.width,
                                    height = size.height,
                                    effect = weatherEffect,
                                    progress = previewTime,
                                    loopSeconds = 4.6f,
                                    layer = WeatherLayer.FRONT
                                )
                            }
                        }
                    }
                    LocalWeatherSwitch(isOn = widget.localWeather, effect = weatherEffect)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WeatherEffect.entries.forEach { effect ->
                            ChoicePill(
                                label = stringResource(effect.labelRes),
                                selected = !widget.localWeather && weatherEffect == effect,
                                onClick = { PawsyWidgetState.setWeatherEffect(context, effect) },
                                testTag = "weather_effect_${effect.name.lowercase()}",
                                icon = when (effect) {
                                    WeatherEffect.NONE -> Icons.Rounded.FilterNone
                                    WeatherEffect.SNOW -> Icons.Rounded.AcUnit
                                    WeatherEffect.RAIN -> Icons.Rounded.WaterDrop
                                    WeatherEffect.SUN -> Icons.Rounded.WbSunny
                                    WeatherEffect.CLOUDS -> Icons.Rounded.Cloud
                                    WeatherEffect.MOON -> Icons.Rounded.NightsStay
                                }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                val requested = PawsyWidgetState.requestPinWidget(context)
                                if (!requested) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.settings_pin_help),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pin_widget_button")
                        ) {
                            Icon(Icons.Rounded.Widgets, null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.pin_widget_cta), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(
                            onClick = { KnockSoundPlayer.playKnock(3) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("test_knock_sound_button")
                        ) {
                            Icon(Icons.Rounded.Doorbell, contentDescription = stringResource(R.string.settings_test_knock))
                        }
                    }
                }
            }

            item {
                AppCard {
                    SectionTitle(stringResource(R.string.settings_account))
                    Column {
                        AccountAction(R.string.privacy_title, "privacy_button", onClick = onOpenPrivacy)
                        AccountAction(R.string.settings_sign_out, "sign_out_button") { confirmSignOut = true }
                        AccountAction(R.string.settings_delete, "delete_account_button", isDangerous = true) { confirmDelete = true }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountAction(label: Int, testTag: String, isDangerous: Boolean = false, onClick: () -> Unit) = Box(
    contentAlignment = Alignment.CenterStart,
    modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(MaterialTheme.shapes.small)
        .clickable(role = Role.Button, onClick = onClick)
        .testTag(testTag)
) {
    Text(
        text = stringResource(label),
        style = MaterialTheme.typography.bodyLarge,
        color = if (isDangerous) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun ConfirmDialog(
    title: Int,
    text: Int,
    action: Int,
    testTag: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(title)) },
    text = { Text(stringResource(text)) },
    confirmButton = {
        TextButton(
            onClick = {
                onDismiss()
                onConfirm()
            },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.testTag(testTag)
        ) { Text(stringResource(action)) }
    },
    dismissButton = {
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.friend_cancel)) }
    }
)

private enum class LookTab(@StringRes val labelRes: Int) {
    HAIR(R.string.look_hair), OUTFIT(R.string.look_outfit), BODY(R.string.look_body)
}

/** Everything about the look of a human character, one part at a time. */
@Composable
private fun LookEditor(style: AvatarStyle, onChange: (AvatarStyle) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(LookTab.HAIR) }
    Column(
        modifier = Modifier.testTag("avatar_customizer_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SecondaryTabRow(selectedTabIndex = tab.ordinal, containerColor = Color.Transparent) {
            LookTab.entries.forEach { entry ->
                Tab(
                    selected = tab == entry,
                    onClick = { tab = entry },
                    text = { Text(stringResource(entry.labelRes), style = MaterialTheme.typography.titleSmall) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("look_tab_${entry.name.lowercase()}")
                )
            }
        }
        // As high as the highest part, so that nothing below jumps
        Column(modifier = Modifier.heightIn(min = 112.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (tab) {
                LookTab.HAIR -> {
                    OptionRow {
                        HairStyle.entries.forEach { hair ->
                            ChoicePill(
                                label = stringResource(hair.labelRes),
                                selected = style.hairStyle == hair,
                                onClick = { onChange(style.copy(hairStyle = hair)) },
                                testTag = "hair_style_${hair.name.lowercase()}"
                            )
                        }
                    }
                    OptionRow {
                        HairColor.entries.forEach { color ->
                            ColorSwatch(
                                swatchColor = Color(color.hex),
                                label = stringResource(color.labelRes),
                                selected = style.hairColor == color,
                                onClick = { onChange(style.copy(hairColor = color)) },
                                testTag = "hair_color_${color.name.lowercase()}"
                            )
                        }
                    }
                }
                LookTab.OUTFIT -> OptionRow {
                    OutfitColor.entries.forEach { outfit ->
                        ColorSwatch(
                            swatchColor = Color(outfit.hex),
                            label = stringResource(outfit.labelRes),
                            selected = style.outfitColor == outfit,
                            onClick = { onChange(style.copy(outfitColor = outfit)) },
                            testTag = "outfit_color_${outfit.name.lowercase()}"
                        )
                    }
                }
                LookTab.BODY -> {
                    OptionRow {
                        HeightType.entries.forEach { h ->
                            ChoicePill(
                                label = stringResource(h.labelRes),
                                selected = style.height == h,
                                onClick = { onChange(style.copy(height = h)) },
                                testTag = "height_${h.name.lowercase()}"
                            )
                        }
                    }
                    OptionRow {
                        SkinTone.entries.forEach { skin ->
                            ColorSwatch(
                                swatchColor = Color(skin.midHex),
                                label = stringResource(skin.labelRes),
                                selected = style.skinTone == skin,
                                onClick = { onChange(style.copy(skinTone = skin)) },
                                testTag = "skin_tone_${skin.name.lowercase()}"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionRow(options: @Composable RowScope.() -> Unit) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    content = options
)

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
            .clickable(onClick = onClick)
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
                    contentDescription = stringResource(R.string.settings_selected_option, label),
                    tint = if (swatchColor.luminance() > 0.4f) BerryInk else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
