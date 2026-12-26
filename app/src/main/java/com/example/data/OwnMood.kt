package com.example.data

import android.content.Context
import com.example.model.PetMood
import com.example.model.UserProfile

/**
 * Remembers a mood that the server does not know yet (see [PetMood.serverName]). It counts only as
 * long as the server still holds its substitute, so a mood chosen on another phone wins.
 */
object OwnMood {
    internal const val PREFS = "own_mood"
    private const val KEY = "mood"

    fun save(context: Context, mood: PetMood) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, mood.name).apply()

    fun applyTo(context: Context, profile: UserProfile): UserProfile {
        val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        val mood = PetMood.entries.firstOrNull { it.name == name } ?: return profile
        return if (mood.serverName == profile.petMood) profile.copy(petMood = mood.name) else profile
    }
}
