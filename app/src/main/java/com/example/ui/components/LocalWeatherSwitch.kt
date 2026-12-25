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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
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
                    LocalWeather.Outcome.NO_PLACE -> context.getString(R.string.weather_no_place)
                    LocalWeather.Outcome.NO_WEATHER -> context.getString(R.string.weather_no_connection)
                }
            } finally {
                isLooking = false
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) turnOn() else problem = context.getString(R.string.weather_no_permission)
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
                text = stringResource(R.string.weather_here),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = when {
                    isLooking -> stringResource(R.string.weather_looking)
                    problem != null -> problem.orEmpty()
                    isOn && effect != WeatherEffect.NONE -> stringResource(R.string.weather_now, stringResource(effect.labelRes))
                    isOn -> stringResource(R.string.weather_waiting)
                    else -> stringResource(R.string.weather_about)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = isOn, onCheckedChange = null, enabled = !isLooking)
    }
}
