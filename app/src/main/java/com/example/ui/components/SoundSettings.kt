package com.example.ui.components

import android.content.Intent
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.reminders.ReminderVoice

/** When the character speaks, with which voice, and whether its knock can be heard. */
@Composable
fun SoundSettings(petName: String) {
    val context = LocalContext.current
    val app = context.applicationContext
    fun read() = Sounds(
        ReminderVoice.speech(app), ReminderVoice.state(app), ReminderVoice.voices(app), ReminderVoice.voice(app), ReminderVoice.isKnockAudible(app)
    )
    var sounds by remember { mutableStateOf(read()) }
    DisposableEffect(app) {
        val listener = OnSharedPreferenceChangeListener { _, _ -> sounds = read() }
        val store = ReminderVoice.prefs(app)
        store.registerOnSharedPreferenceChangeListener(listener)
        sounds = read()
        onDispose { store.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val (speech, state, voices, chosen, isKnockAudible) = sounds
    val isOn = speech != ReminderVoice.Speech.NEVER
    SoundRow(
        Icons.Rounded.RecordVoiceOver,
        stringResource(R.string.voice_when, petName),
        if (isOn && state == ReminderVoice.State.PREPARING) stringResource(R.string.voice_preparing) else stringResource(R.string.voice_about)
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (choice in ReminderVoice.Speech.entries) {
            ChoicePill(
                label = stringResource(choice.labelRes),
                selected = choice == speech,
                onClick = { if (choice != speech) ReminderVoice.speak(app, choice) },
                testTag = "speech_${choice.name.lowercase()}"
            )
        }
    }
    if (isOn && state == ReminderVoice.State.NO_VOICE) {
        SettingNote(stringResource(R.string.voice_missing), stringResource(R.string.voice_install)) {
            ReminderVoice.lookAgain(app)
            open(context, Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        }
    } else if (isOn && voices.isNotEmpty()) {
        // The phone does not say who is a woman or a man: the owner listens and picks
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            voices.forEachIndexed { index, name ->
                ChoicePill(
                    label = stringResource(R.string.voice_number, index + 1),
                    selected = name == chosen,
                    onClick = { ReminderVoice.choose(app, name) },
                    testTag = "voice_${index + 1}"
                )
            }
            TextButton(
                onClick = {
                    ReminderVoice.lookAgain(app)
                    open(context, Intent("com.android.settings.TTS_SETTINGS"))
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("voice_settings")
            ) { Text(stringResource(R.string.voice_more)) }
        }
    }
    SoundRow(
        Icons.Rounded.TouchApp,
        stringResource(R.string.knock_title),
        stringResource(R.string.knock_about),
        Modifier
            .toggleable(isKnockAudible, role = Role.Switch) { ReminderVoice.setKnockAudible(app, it) }
            .testTag("knock_switch")
    ) { Switch(checked = isKnockAudible, onCheckedChange = null) }
}

@Composable
private fun SoundRow(icon: ImageVector, title: String, about: String, modifier: Modifier = Modifier, end: @Composable () -> Unit = {}) = Row(
    modifier = Modifier.fillMaxWidth().then(modifier),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
) {
    Icon(icon, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
    Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    end()
}

private val ReminderVoice.Speech.labelRes: Int
    get() = when (this) {
        ReminderVoice.Speech.NEVER -> R.string.voice_never
        ReminderVoice.Speech.POMODORO -> R.string.voice_pomodoro
        ReminderVoice.Speech.REMINDERS -> R.string.voice_reminders
        ReminderVoice.Speech.ALWAYS -> R.string.voice_always
    }

private data class Sounds(
    val speech: ReminderVoice.Speech,
    val state: ReminderVoice.State,
    val voices: List<String>,
    val chosen: String?,
    val isKnockAudible: Boolean
)
