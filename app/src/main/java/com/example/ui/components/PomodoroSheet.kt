package com.example.ui.components

import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pomodoro.Pomodoro
import com.example.pomodoro.PomodoroPlan
import com.example.pomodoro.PomodoroSession
import kotlinx.coroutines.delay

/** The running pomodoro, also when the notification or the alarm changes it. */
@Composable
fun rememberPomodoro(): State<PomodoroSession?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(Pomodoro.session(context)) }
    DisposableEffect(context) {
        val listener = OnSharedPreferenceChangeListener { _, _ -> state.value = Pomodoro.session(context) }
        val store = Pomodoro.prefs(context)
        store.registerOnSharedPreferenceChangeListener(listener)
        state.value = Pomodoro.session(context)
        onDispose { store.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return state
}

/** The way to the pomodoro on the home page; a dot shows that one is running. */
@Composable
fun PomodoroButton(isRunning: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp).testTag("pomodoro_button")) {
        BadgedBox(badge = { if (isRunning) Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
            Icon(Icons.Rounded.Timer, stringResource(R.string.pomodoro_title), tint = MaterialTheme.colorScheme.onBackground)
        }
    }
}

/** The countdown with its buttons. */
@Composable
fun PomodoroCard(session: PomodoroSession, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier.testTag("pomodoro_card")) { PomodoroCountdown(session) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PomodoroCountdown(session: PomodoroSession) {
    val context = LocalContext.current.applicationContext
    val now by produceState(System.currentTimeMillis(), session) {
        value = System.currentTimeMillis()
        while (!session.isPaused) {
            // Wakes up when the shown second changes
            delay(session.left(value) % 1000 + 1)
            value = System.currentTimeMillis()
            // To the second while somebody watches, even if the alarm is late
            if (value >= session.endsAt) Pomodoro.deliver(context)
        }
    }
    val left = session.left(now)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            SectionTitle(stringResource(session.phase.labelRes))
            Text(
                stringResource(R.string.pomodoro_round, session.round, session.plan.rounds),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            // Full seconds: 25:00 at the start, 0:01 at the end
            DateUtils.formatElapsedTime((left + 999) / 1000),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("pomodoro_time")
        )
    }
    LinearProgressIndicator(
        progress = { 1f - left.toFloat() / session.length },
        modifier = Modifier.fillMaxWidth().height(8.dp)
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (session.isPaused) {
            Button(onClick = { Pomodoro.resume(context) }, modifier = Modifier.testTag("pomodoro_resume")) { Text(stringResource(R.string.pomodoro_resume)) }
        } else {
            Button(onClick = { Pomodoro.pause(context) }, modifier = Modifier.testTag("pomodoro_pause")) { Text(stringResource(R.string.pomodoro_pause)) }
        }
        TextButton(onClick = { Pomodoro.skip(context) }, modifier = Modifier.testTag("pomodoro_skip")) { Text(stringResource(R.string.pomodoro_skip)) }
        TextButton(onClick = { Pomodoro.stop(context) }, modifier = Modifier.testTag("pomodoro_stop")) { Text(stringResource(R.string.pomodoro_stop)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PomodoroSheet(petName: String, session: PomodoroSession?, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) { PomodoroSheetContent(petName, session, onStarted = onDismiss) }
    }
}

@Composable
internal fun PomodoroSheetContent(petName: String, session: PomodoroSession?, onStarted: () -> Unit) {
    val context = LocalContext.current.applicationContext
    var plan by remember { mutableStateOf(Pomodoro.plan(context)) }
    Text(stringResource(R.string.pomodoro_title), style = MaterialTheme.typography.headlineSmall)
    if (session != null) PomodoroCountdown(session)
    else {
        Text(
            stringResource(R.string.pomodoro_about, petName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column {
            Stepper(R.string.pomodoro_focus, plan.focus, PomodoroPlan.FOCUS, 5, "focus") { plan = plan.copy(focus = it) }
            Stepper(R.string.pomodoro_break, plan.shortBreak, PomodoroPlan.SHORT_BREAK, 1, "break") { plan = plan.copy(shortBreak = it) }
            Stepper(R.string.pomodoro_long_break, plan.longBreak, PomodoroPlan.LONG_BREAK, 5, "long_break") { plan = plan.copy(longBreak = it) }
            Stepper(R.string.pomodoro_rounds, plan.rounds, PomodoroPlan.ROUNDS, 1, "rounds", isTime = false) { plan = plan.copy(rounds = it) }
        }
        Button(
            onClick = {
                Pomodoro.start(context, plan)
                onStarted()
            },
            modifier = Modifier.fillMaxWidth().height(56.dp).testTag("pomodoro_start")
        ) { Text(stringResource(R.string.pomodoro_start)) }
    }
    SoundSettings(petName)
    PhoneSettingNotes()
}

@Composable
private fun Stepper(label: Int, value: Int, range: IntRange, step: Int, tag: String, isTime: Boolean = true, onChange: (Int) -> Unit) {
    val name = stringResource(label)
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        FilledTonalIconButton(
            onClick = { onChange((value - step).coerceIn(range)) },
            enabled = value > range.first,
            modifier = Modifier.size(48.dp).testTag("pomodoro_${tag}_less")
        ) { Icon(Icons.Rounded.Remove, stringResource(R.string.pomodoro_less, name)) }
        Text(
            if (isTime) stringResource(R.string.pomodoro_minutes, value) else value.toString(),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 72.dp).testTag("pomodoro_$tag")
        )
        FilledTonalIconButton(
            onClick = { onChange((value + step).coerceIn(range)) },
            enabled = value < range.last,
            modifier = Modifier.size(48.dp).testTag("pomodoro_${tag}_more")
        ) { Icon(Icons.Rounded.Add, stringResource(R.string.pomodoro_more, name)) }
    }
}
