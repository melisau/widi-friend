package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.model.WeatherEffect
import com.example.weather.LocalWeather
import com.example.widget.PawsyWidgetState
import kotlinx.coroutines.launch

/** Switches between the weather outside and an effect that the owner picks. */
@Composable
fun LocalWeatherSwitch(isOn: Boolean, effect: WeatherEffect) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var isLooking by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    fun turnOn() {
        scope.launch {
            isLooking = true
            try {
                problem = when (LocalWeather.turnOn(context)) {
                    LocalWeather.Outcome.SHOWN -> null
                    LocalWeather.Outcome.NO_PLACE -> "Your phone can't tell where it is. Turn on location and try again."
                    LocalWeather.Outcome.NO_WEATHER -> "No connection to the weather service. It will try again by itself."
                }
            } finally {
                isLooking = false
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) turnOn() else problem = "Allow location for widifriend in your phone's settings to use this."
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isOn, enabled = !isLooking, role = Role.Switch) { wanted ->
                problem = null
                when {
                    !wanted -> PawsyWidgetState.setWeatherEffect(context, WeatherEffect.NONE)
                    LocalWeather.mayUsePlace(context) -> turnOn()
                    else -> permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }
            .testTag("local_weather_switch"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Weather where I am",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = when {
                    isLooking -> "Looking outside..."
                    problem != null -> problem.orEmpty()
                    isOn && effect != WeatherEffect.NONE -> "Now: ${effect.label}. Weather data by Open-Meteo.com"
                    isOn -> "Waiting for the weather. Weather data by Open-Meteo.com"
                    else -> "Sends your approximate location to Open-Meteo.com. Read only while the app is open."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = isOn, onCheckedChange = null, enabled = !isLooking)
    }
}
