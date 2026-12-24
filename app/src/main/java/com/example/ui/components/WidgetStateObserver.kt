package com.example.ui.components

import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.reminders.Reminder
import com.example.reminders.Reminders
import com.example.widget.PawsyWidgetState
import kotlinx.coroutines.delay

/** What the widget shows, also when the weather or the mood changes in the background. */
@Composable
fun rememberWidgetState(): State<PawsyWidgetState.WidgetSnapshot> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(PawsyWidgetState.read(context)) }
    DisposableEffect(context) {
        val listener = OnSharedPreferenceChangeListener { _, _ -> state.value = PawsyWidgetState.read(context) }
        val stores = PawsyWidgetState.stores(context)
        stores.forEach { it.registerOnSharedPreferenceChangeListener(listener) }
        state.value = PawsyWidgetState.read(context)
        onDispose { stores.forEach { it.unregisterOnSharedPreferenceChangeListener(listener) } }
    }
    return state
}

/** All reminders, also when one is changed somewhere else. */
@Composable
fun rememberReminders(): State<List<Reminder>> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(Reminders.all(context)) }
    DisposableEffect(context) {
        val listener = OnSharedPreferenceChangeListener { _, _ -> state.value = Reminders.all(context) }
        val store = Reminders.prefs(context)
        store.registerOnSharedPreferenceChangeListener(listener)
        state.value = Reminders.all(context)
        onDispose { store.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return state
}

/** The time, for things that change with the hour. */
@Composable
fun rememberNow(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        delay(30_000L)
        value = System.currentTimeMillis()
    }
}
