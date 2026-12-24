package com.example.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.model.WeatherEffect
import com.example.widget.PawsyWidgetState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

/**
 * The weather where the phone is, for the widget and the stage. The approximate place is read only
 * while the app is open and is kept on this phone, rounded to about ten kilometres. The background
 * check then asks for the weather of that place, together with its look for visits.
 */
object LocalWeather {
    enum class Outcome { SHOWN, NO_PLACE, NO_WEATHER }

    /** Also the name in the backup rules: the place does not leave the phone with a backup. */
    private const val PREFS = "local_weather"
    private const val KEY_ON = "on"
    private const val KEY_PLACE = "place"
    private const val KEY_EFFECT = "effect"
    private const val KEY_AT = "at"

    private const val REFRESH_MS = 30 * 60 * 1000L

    /** Older than this it would be a guess, so nothing is shown. */
    private const val VALID_MS = 3 * 60 * 60 * 1000L
    private const val RECENT_PLACE_MS = 60 * 60 * 1000L
    private const val PLACE_TIMEOUT_MS = 15_000L

    internal var download: (String) -> String = ::httpGet

    internal fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isOn(context: Context): Boolean = prefs(context).getBoolean(KEY_ON, false)

    fun effect(context: Context, now: Long = System.currentTimeMillis()): WeatherEffect {
        val prefs = prefs(context)
        return if (now - prefs.getLong(KEY_AT, 0L) in 0 until VALID_MS) {
            WeatherEffect.fromRaw(prefs.getString(KEY_EFFECT, null))
        } else WeatherEffect.NONE
    }

    fun mayUsePlace(context: Context): Boolean = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    /** After the permission was given. Stays off when the phone does not know where it is. */
    suspend fun turnOn(context: Context): Outcome {
        val place = findPlace(context) ?: return Outcome.NO_PLACE
        return turnOn(context, place)
    }

    internal suspend fun turnOn(context: Context, place: String): Outcome {
        prefs(context).edit().putBoolean(KEY_ON, true).putString(KEY_PLACE, place).remove(KEY_AT).apply()
        PawsyWidgetState.refreshAll(context)
        return if (refresh(context)) Outcome.SHOWN else Outcome.NO_WEATHER
    }

    /** Forgets the place too. */
    fun turnOff(context: Context) = prefs(context).edit().clear().apply()

    /** The app was opened: the phone may be somewhere else now. */
    suspend fun followPhone(context: Context) {
        if (!isOn(context)) return
        val place = findPlace(context)
        if (!isOn(context)) return
        if (place != null && place != prefs(context).getString(KEY_PLACE, null)) turnOn(context, place)
        else refreshIfDue(context)
    }

    suspend fun refreshIfDue(context: Context, now: Long = System.currentTimeMillis()) {
        if (isOn(context) && now - prefs(context).getLong(KEY_AT, 0L) !in 0 until REFRESH_MS) refresh(context)
    }

    private suspend fun refresh(context: Context): Boolean {
        val place = prefs(context).getString(KEY_PLACE, null) ?: return false
        val effect = try {
            withContext(Dispatchers.IO) {
                parse(download("https://api.open-meteo.com/v1/forecast?$place&current=weather_code,is_day"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("LocalWeather", "No weather: ${e.javaClass.simpleName}") // the message has the place in it
            return false
        }
        // Switched off or moved while waiting
        if (prefs(context).getString(KEY_PLACE, null) != place) return false
        val before = effect(context)
        prefs(context).edit().putString(KEY_EFFECT, effect.name).putLong(KEY_AT, System.currentTimeMillis()).apply()
        if (before != effect) PawsyWidgetState.refreshAll(context)
        return true
    }

    internal fun parse(json: String): WeatherEffect {
        val current = JSONObject(json).getJSONObject("current")
        return effectFor(current.getInt("weather_code"), current.getInt("is_day") == 1)
    }

    /** [code] is a WMO weather code. */
    internal fun effectFor(code: Int, day: Boolean): WeatherEffect = when (code) {
        0, 1 -> if (day) WeatherEffect.SUN else WeatherEffect.MOON
        in 71..77, 85, 86 -> WeatherEffect.SNOW
        in 51..67, in 80..82, in 95..99 -> WeatherEffect.RAIN
        else -> WeatherEffect.CLOUDS
    }

    /** One decimal is about ten kilometres: enough for the weather, too little for an address. */
    internal fun place(latitude: Double, longitude: Double): String =
        String.format(Locale.ROOT, "latitude=%.1f&longitude=%.1f", latitude, longitude)

    @SuppressLint("MissingPermission") // checked first
    private suspend fun findPlace(context: Context): String? {
        if (!mayUsePlace(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = buildList {
            add(LocationManager.NETWORK_PROVIDER)
            // Older versions give the approximate place only from the network
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
                add(LocationManager.GPS_PROVIDER)
            }
        }.filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        val now = System.currentTimeMillis()
        val known = providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        val found = known?.takeIf { now - it.time < RECENT_PLACE_MS }
            // All at once, the first answer is good enough
            ?: withTimeoutOrNull(PLACE_TIMEOUT_MS) {
                providers.map { provider -> flow { emit(currentPlace(context, manager, provider)) } }
                    .merge().filterNotNull().firstOrNull()
            }
            ?: known
        return found?.let { place(it.latitude, it.longitude) }
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentPlace(context: Context, manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { waiting ->
            val signal = CancellationSignal()
            waiting.invokeOnCancellation { signal.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(
                    manager, provider, signal, ContextCompat.getMainExecutor(context)
                ) { if (waiting.isActive) waiting.resume(it) }
            } catch (e: SecurityException) {
                if (waiting.isActive) waiting.resume(null)
            }
        }

    private fun httpGet(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
