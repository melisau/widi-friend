package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Doorbell
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import com.example.R
import com.example.audio.KnockSoundPlayer
import com.example.model.AvatarStyle
import com.example.model.HairColor
import com.example.model.HairStyle
import com.example.model.HeightType
import com.example.model.OutfitColor
import com.example.model.HomeScene
import com.example.model.Pet3DRenderer
import com.example.model.PetPoseState
import com.example.model.PetSpecies
import com.example.model.SkinTone
import com.example.model.UserProfile
import com.example.model.WeatherEffect
import com.example.model.WeatherLayer
import com.example.model.WeatherOverlayRenderer
import com.example.ui.components.LocalWeatherSwitch
import com.example.ui.components.rememberWidgetState
import com.example.widget.PawsyWidgetState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ProfileWidgetScreen(
    profile: UserProfile,
    isBusy: Boolean,
    onSaveProfile: (String, String, PetSpecies, AvatarStyle) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var selectedSpecies by remember(profile.petSpecies) { mutableStateOf(profile.speciesEnum) }
    var selectedAvatarStyle by remember(profile.avatarStyle, profile.petSpecies) {
        mutableStateOf(profile.avatarStyleObj)
    }
    var petName by remember(profile.petName) { mutableStateOf(profile.petName) }
    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var previewBackView by remember { mutableStateOf(false) }
    var customizerYaw by remember { mutableFloatStateOf(0f) }
    val widget by rememberWidgetState()
    val weatherEffect = widget.weatherEffect

    LaunchedEffect(profile.userId) {
        selectedSpecies = profile.speciesEnum
        selectedAvatarStyle = profile.avatarStyleObj
        petName = profile.petName
        displayName = profile.displayName
    }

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

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live Transparent Home Screen Widget Preview
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 2.dp,
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_preview),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_transparent),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // Simulated phone wallpaper showing the transparent 3D walking widget!
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF4C3F7D),
                                            Color(0xFF835EA1),
                                            Color(0xFFE07A8E)
                                        )
                                    )
                                )
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xAAFF5C8A)
                                ) {
                                    Text(
                                        text = stringResource(R.string.widget_tap_walk, petName.ifBlank { selectedSpecies.defaultName }),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                    )
                                }

                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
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

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf(
                                        R.string.widget_action_wave,
                                        R.string.widget_action_kiss,
                                        R.string.widget_action_knock,
                                        R.string.widget_action_angry,
                                        R.string.widget_action_walk,
                                        R.string.widget_action_turn,
                                        R.string.widget_action_rest,
                                        R.string.widget_action_sleep,
                                        R.string.widget_action_clean 
                                    ).forEach { label ->
                                        Surface(
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(14.dp),
                                            color = Color(0x8C231830)
                                        ) {
                                            Text(
                                                text = stringResource(label),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 1.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Transparent Weather Effect Overlay Picker (background always stays transparent!)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.settings_weather),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LocalWeatherSwitch(isOn = widget.localWeather, effect = weatherEffect)
                            WeatherEffect.entries.chunked(3).forEach { effects ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    effects.forEach { effect ->
                                        val selected = !widget.localWeather && weatherEffect == effect
                                        val icon = when (effect) {
                                            WeatherEffect.NONE -> Icons.Rounded.FilterNone
                                            WeatherEffect.SNOW -> Icons.Rounded.AcUnit
                                            WeatherEffect.RAIN -> Icons.Rounded.WaterDrop
                                            WeatherEffect.SUN -> Icons.Rounded.WbSunny
                                            WeatherEffect.CLOUDS -> Icons.Rounded.Cloud
                                            WeatherEffect.MOON -> Icons.Rounded.NightsStay
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    PawsyWidgetState.setWeatherEffect(context, effect)
                                                }
                                                .testTag("weather_effect_${effect.name.lowercase()}")
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = stringResource(effect.labelRes),
                                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = stringResource(effect.labelRes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.settings_knock_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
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
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("pin_widget_button")
                            ) {
                                Icon(Icons.Rounded.Widgets, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.pin_widget_cta),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { KnockSoundPlayer.playKnock(3) },
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("test_knock_sound_button"),
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                Icon(Icons.Rounded.Doorbell, contentDescription = stringResource(R.string.settings_test_knock), modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.settings_knock), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Character & Pet Picker (3 rows of 2: Woman, Man, Mochi, Pip, Boba, Lulu)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.settings_choose),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    PetSpecies.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { species ->
                                val isSelected = selectedSpecies == species
                                val cardStyle = when {
                                    isSelected -> selectedAvatarStyle
                                    species.isHuman -> AvatarStyle.defaultFor(species)
                                    else -> selectedAvatarStyle
                                }
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = species.backdropColor,
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = RoundedCornerShape(24.dp)
                                        )
                                        .clip(RoundedCornerShape(24.dp))
                                        .clickable {
                                            selectedSpecies = species
                                            if (species.isHuman) {
                                                // Switch default hair & outfit when switching between Woman & Man
                                                selectedAvatarStyle = AvatarStyle.defaultFor(species)
                                            }
                                            if (petName.isBlank() || PetSpecies.entries.any { it.defaultName.equals(petName, ignoreCase = true) }) {
                                                petName = species.defaultName
                                            }
                                        }
                                        .testTag("select_species_${species.name.lowercase()}")
                                ) {
                                    Box(modifier = Modifier.padding(12.dp)) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = stringResource(R.string.settings_selected),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(22.dp)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Canvas(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(96.dp)
                                            ) {
                                                drawIntoCanvas { c ->
                                                    Pet3DRenderer.drawPet(
                                                        canvas = c.nativeCanvas,
                                                        width = size.width,
                                                        height = size.height,
                                                        species = species,
                                                        pose = PetPoseState(
                                                            yawDeg = if (isSelected) sin(previewTime * 2f * PI).toFloat() * 28f else 0f,
                                                            waveStrength = if (isSelected) 0.85f else 0f,
                                                            wavePhase = previewTime * 18f,
                                                            tailWag = previewTime * 10f
                                                        ),
                                                        transparentMode = false,
                                                        avatarStyle = cardStyle
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = if (species == PetSpecies.GIRL) stringResource(R.string.settings_woman) else if (species == PetSpecies.BOY) stringResource(R.string.settings_man) else species.defaultName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = stringResource(species.taglineRes),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Full Chibi Human Avatar Customizer (visible when Woman or Man is selected!)
            item {
                AnimatedVisibility(visible = selectedSpecies.isHuman) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("avatar_customizer_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_look),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_look_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            previewBackView = !previewBackView
                                            customizerYaw = if (previewBackView) 180f else 0f
                                        }
                                        .testTag("toggle_customizer_view_btn")
                                ) {
                                    Text(
                                        text = stringResource(if (previewBackView) R.string.settings_front else R.string.settings_back),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }

                            // Big Live 360° Customizer Preview (drag to spin front ↔ side ↔ back!)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(186.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(selectedSpecies.backdropColor)
                                    .pointerInput(Unit) {
                                        detectHorizontalDragGestures { _, dragAmount ->
                                            var v = (customizerYaw + dragAmount * 0.85f) % 360f
                                            if (v > 180f) v -= 360f
                                            if (v < -180f) v += 360f
                                            customizerYaw = v
                                            previewBackView = kotlin.math.abs(v) > 90f
                                        }
                                    },
                                contentAlignment = Alignment.Center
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
                                Text(
                                    text = stringResource(R.string.stage_drag),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp)
                                )
                            }

                            // Hair Style Chips
                            CustomizerSectionTitle(stringResource(R.string.settings_hair))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HairStyle.entries.forEach { hair ->
                                    OptionPill(
                                        label = stringResource(hair.labelRes),
                                        selected = selectedAvatarStyle.hairStyle == hair,
                                        onClick = { selectedAvatarStyle = selectedAvatarStyle.copy(hairStyle = hair) },
                                        testTag = "hair_style_${hair.name.lowercase()}"
                                    )
                                }
                            }

                            // Hair Color Swatches
                            CustomizerSectionTitle(stringResource(R.string.settings_hair_color))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HairColor.entries.forEach { color ->
                                    ColorSwatch(
                                        swatchColor = Color(color.hex),
                                        label = stringResource(color.labelRes),
                                        selected = selectedAvatarStyle.hairColor == color,
                                        onClick = { selectedAvatarStyle = selectedAvatarStyle.copy(hairColor = color) },
                                        testTag = "hair_color_${color.name.lowercase()}"
                                    )
                                }
                            }

                            // Height / Build
                            CustomizerSectionTitle(stringResource(R.string.settings_height))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HeightType.entries.forEach { h ->
                                    OptionPill(
                                        label = stringResource(h.labelRes),
                                        selected = selectedAvatarStyle.height == h,
                                        onClick = { selectedAvatarStyle = selectedAvatarStyle.copy(height = h) },
                                        modifier = Modifier.weight(1f),
                                        testTag = "height_${h.name.lowercase()}"
                                    )
                                }
                            }

                            // Outfit Color Swatches
                            CustomizerSectionTitle(stringResource(R.string.settings_outfit))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutfitColor.entries.forEach { outfit ->
                                    ColorSwatch(
                                        swatchColor = Color(outfit.hex),
                                        label = stringResource(outfit.labelRes),
                                        selected = selectedAvatarStyle.outfitColor == outfit,
                                        onClick = { selectedAvatarStyle = selectedAvatarStyle.copy(outfitColor = outfit) },
                                        testTag = "outfit_color_${outfit.name.lowercase()}"
                                    )
                                }
                            }

                            // Skin Tone Swatches
                            CustomizerSectionTitle(stringResource(R.string.settings_skin))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SkinTone.entries.forEach { skin ->
                                    ColorSwatch(
                                        swatchColor = Color(skin.midHex),
                                        label = stringResource(skin.labelRes),
                                        selected = selectedAvatarStyle.skinTone == skin,
                                        onClick = { selectedAvatarStyle = selectedAvatarStyle.copy(skinTone = skin) },
                                        testTag = "skin_tone_${skin.name.lowercase()}"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Edit Names Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_profile),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = petName,
                            onValueChange = { if (it.length <= 24) petName = it },
                            label = { Text(stringResource(if (selectedSpecies.isHuman) R.string.settings_character_name else R.string.settings_pet_name)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_pet_name_input")
                        )
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { if (it.length <= 40) displayName = it },
                            label = { Text(stringResource(R.string.settings_nickname)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_display_name_input")
                        )
                        Button(
                            onClick = { onSaveProfile(displayName, petName, selectedSpecies, selectedAvatarStyle) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_pet_profile_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Rounded.Save, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.settings_save), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Sign Out
            item {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button"),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_sign_out), style = MaterialTheme.typography.labelLarge)
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun CustomizerSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun OptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .height(48.dp)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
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
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(swatchColor)
                .border(
                    width = if (selected) 3.dp else 1.5.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    shape = CircleShape
                )
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.settings_selected_option, label),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
