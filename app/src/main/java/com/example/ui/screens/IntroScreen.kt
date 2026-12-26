package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AvatarStyle
import com.example.model.PetSpecies
import com.example.model.UserProfile
import com.example.ui.components.AvatarChoice
import com.example.ui.components.AvatarThumbnail
import com.example.ui.components.fieldColors
import com.example.widget.PawsyWidgetState

private const val STEPS = 3

/** Once for a new account: who the character is, how friends find it, and where it lives. */
@Composable
fun IntroScreen(
    profile: UserProfile,
    onSaveProfile: (String, String, PetSpecies, AvatarStyle) -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var species by rememberSaveable { mutableStateOf(profile.speciesEnum) }
    var petName by rememberSaveable { mutableStateOf(profile.petName) }
    var displayName by rememberSaveable { mutableStateOf(profile.displayName) }

    BackHandler(enabled = step > 0) { step-- }

    fun next() {
        if (step == 0 && (species != profile.speciesEnum || petName != profile.petName || displayName != profile.displayName)) {
            val style = if (species == profile.speciesEnum) profile.avatarStyleObj else AvatarStyle.defaultFor(species)
            onSaveProfile(displayName, petName, species, style)
        }
        if (step == STEPS - 1) onDone() else step++
    }

    Box(modifier = Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(modifier = Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                StepDots(step, Modifier.weight(1f))
                TextButton(onClick = onDone, modifier = Modifier.testTag("intro_skip")) {
                    Text(stringResource(R.string.intro_skip))
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AvatarThumbnail(
                    species = species,
                    avatarStyle = if (species == profile.speciesEnum) profile.avatarStyleObj else AvatarStyle.defaultFor(species),
                    contentDescription = petName,
                    size = 176.dp
                )
                when (step) {
                    0 -> {
                        StepText(R.string.intro_character_title, R.string.intro_character_text)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PetSpecies.entries.forEach { choice ->
                                AvatarChoice(
                                    label = choice.defaultName,
                                    species = choice,
                                    avatarStyle = AvatarStyle.defaultFor(choice),
                                    selected = species == choice,
                                    onClick = {
                                        // A name that nobody typed goes with the character
                                        if (petName.isBlank() || PetSpecies.entries.any { it.defaultName == petName }) {
                                            petName = choice.defaultName
                                        }
                                        species = choice
                                    },
                                    testTag = "intro_species_${choice.name.lowercase()}"
                                )
                            }
                        }
                        NameField(petName, 24, R.string.settings_character_name, "intro_pet_name") { petName = it }
                        NameField(displayName, 40, R.string.settings_nickname, "intro_display_name") { displayName = it }
                    }
                    1 -> {
                        StepText(R.string.intro_friend_title, R.string.intro_friend_text)
                        Text(
                            text = profile.friendCode,
                            style = MaterialTheme.typography.displaySmall.copy(letterSpacing = 2.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                        StepAction(Icons.Rounded.Share, R.string.friends_share_title, "intro_share") {
                            shareFriendCode(context, profile)
                        }
                    }
                    else -> {
                        StepText(R.string.intro_widget_title, R.string.intro_widget_text)
                        StepAction(Icons.Rounded.Widgets, R.string.pin_widget_cta, "intro_pin_widget") {
                            if (!PawsyWidgetState.requestPinWidget(context)) {
                                Toast.makeText(context, R.string.settings_pin_help, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
            Button(
                onClick = ::next,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("intro_next")
            ) { Text(stringResource(if (step == STEPS - 1) R.string.intro_start else R.string.intro_next)) }
        }
    }
}

@Composable
private fun StepDots(step: Int, modifier: Modifier) {
    val description = stringResource(R.string.intro_step, step + 1, STEPS)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(STEPS) {
            val color = if (it == step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest
            Box(Modifier.width(if (it == step) 24.dp else 8.dp).height(8.dp).background(color, CircleShape))
        }
    }
}

@Composable
private fun StepText(title: Int, text: Int) = Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp)
) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() }
    )
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun NameField(value: String, maxLength: Int, label: Int, tag: String, onChange: (String) -> Unit) = TextField(
    value = value,
    onValueChange = { if (it.length <= maxLength) onChange(it) },
    label = { Text(stringResource(label)) },
    singleLine = true,
    shape = MaterialTheme.shapes.medium,
    colors = fieldColors(MaterialTheme.colorScheme.surfaceContainerLowest),
    modifier = Modifier
        .fillMaxWidth()
        .testTag(tag)
)

@Composable
private fun StepAction(icon: ImageVector, label: Int, tag: String, onClick: () -> Unit) = FilledTonalButton(
    onClick = onClick,
    colors = ButtonDefaults.filledTonalButtonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ),
    modifier = Modifier
        .height(48.dp)
        .testTag(tag)
) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
    Spacer(Modifier.width(8.dp))
    Text(stringResource(label))
}
