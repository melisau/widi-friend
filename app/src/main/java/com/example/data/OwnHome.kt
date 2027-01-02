package com.example.data

import android.content.Context
import com.example.model.DayRhythm
import com.example.model.PetHome
import com.example.model.PetMood
import com.example.model.UserProfile
import com.example.widget.PawsyWidgetState
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.TimeZone

/**
 * The own home as friends see it: the same mood and weather as on the own screen. The app remembers
 * the character here, so that the background check can go on sharing the night and the weather.
 */
object OwnHome {
    private const val PREFS = "own_home"
    private const val KEY_USER = "user"
    private const val KEY_NAME = "name"
    private const val KEY_SPECIES = "species"
    private const val KEY_STYLE = "style"
    private const val KEY_MOOD = "mood"
    private const val KEY_BIRTHDAY = "birthday"
    private const val KEY_SHARED = "shared"

    private val oneAtATime = Mutex()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun remember(context: Context, profile: UserProfile) {
        val prefs = prefs(context)
        val edit = prefs.edit()
        if (prefs.getString(KEY_USER, null) != profile.userId) edit.clear()
        edit.putString(KEY_USER, profile.userId)
            .putString(KEY_NAME, profile.petName)
            .putString(KEY_SPECIES, profile.speciesEnum.name)
            .putString(KEY_STYLE, profile.avatarStyleObj.encode())
            .putString(KEY_MOOD, profile.moodEnum.name)
            .putString(KEY_BIRTHDAY, profile.birthdayDate?.encode())
            .apply()
    }

    /** Nothing is shared any more until the app shows a profile again. */
    fun forget(context: Context) = prefs(context).edit().clear().apply()

    /** Null until the app has seen the profile of [userId] on this phone. */
    fun current(context: Context, userId: String, now: Long): PetHome? {
        val prefs = prefs(context)
        if (prefs.getString(KEY_USER, null) != userId) return null
        val widget = PawsyWidgetState.read(context)
        return PetHome(
            petName = prefs.getString(KEY_NAME, null).orEmpty(),
            petSpecies = prefs.getString(KEY_SPECIES, null).orEmpty(),
            avatarStyle = prefs.getString(KEY_STYLE, null),
            mood = DayRhythm.shownMood(PetMood.fromRaw(prefs.getString(KEY_MOOD, null)), widget.moodAt, now).name,
            weatherEffect = widget.weatherEffect.name,
            birthday = prefs.getString(KEY_BIRTHDAY, null),
            utcOffset = TimeZone.getDefault().getOffset(now) / 60_000
        )
    }

    /** Sends the home only if friends do not have it like this yet. */
    suspend fun shareIfChanged(
        context: Context,
        userId: String,
        now: () -> Long = System::currentTimeMillis,
        send: suspend (PetHome) -> Result<Unit>
    ) = oneAtATime.withLock {
        val home = current(context, userId, now()) ?: return@withLock
        val key = home.toString()
        if (prefs(context).getString(KEY_SHARED, null) == key) return@withLock
        if (send(home).isSuccess) prefs(context).edit().putString(KEY_SHARED, key).apply()
    }

    /** The same field names as in firestore.rules, which refuses anything missing or extra. */
    fun asDocument(home: PetHome): Map<String, Any> = listOfNotNull(
        "petName" to sanitizeLabel(home.petName, 24, "Pet"),
        "petSpecies" to home.speciesEnum.name,
        "avatarStyle" to home.avatarStyle.orEmpty().take(80),
        "mood" to home.moodEnum.name,
        "weatherEffect" to home.weatherEnum.name,
        home.birthday?.let { "birthday" to it },
        home.utcOffset?.let { "utcOffset" to it },
        "updatedAt" to FieldValue.serverTimestamp()
    ).toMap()
}
