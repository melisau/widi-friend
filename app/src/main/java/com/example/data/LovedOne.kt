package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AvatarStyle
import com.example.model.DayRhythm
import com.example.model.FriendLink
import com.example.model.PetHome
import com.example.model.PetMood
import com.example.model.PetSpecies
import com.example.widget.PawsyWidgetProvider
import com.example.widget.PawsyWidgetState
import java.util.Locale
import java.util.SimpleTimeZone
import java.util.TimeZone
import kotlin.math.abs

/** The friend who is always on the widget, as their home showed them last. */
data class LovedOne(
    val uid: String,
    /** What the owner calls them, such as "Mum"; blank for the name of their character. */
    val label: String,
    val petName: String,
    val species: PetSpecies,
    val style: AvatarStyle,
    val sharedMood: PetMood?,
    /** Minutes from UTC; null while their app is too old to share it. */
    val utcOffset: Int?,
    val updatedAt: Long
) {
    val name: String get() = label.ifBlank { petName }

    private val zone: TimeZone? get() = utcOffset?.let { SimpleTimeZone(it * 60_000, zoneId) }

    /** As the clock of the widget wants it. */
    val zoneId: String? get() = utcOffset?.let {
        String.format(Locale.ROOT, "GMT%s%02d:%02d", if (it < 0) "-" else "+", abs(it) / 60, abs(it) % 60)
    }

    /**
     * Their mood by their own clock: a phone that sleeps too does not tell that the night has begun.
     * Null if nobody can know it any more.
     */
    fun moodAt(now: Long): PetMood? {
        if (sharedMood == null || now - updatedAt > OUTDATED_MS) return null
        val there = zone ?: return sharedMood
        val isOfTheNight = sharedMood == PetMood.SLEEPY || sharedMood == PetMood.WAKING
        if (isOfTheNight && DayRhythm.partAt(now, there) == DayRhythm.Part.DAY && updatedAt < DayRhythm.startOf(now, there)) return null
        return DayRhythm.shownMood(sharedMood, updatedAt, now, there)
    }

    private companion object {
        /** Night and morning change a home every day, so an older one comes from a phone that is off. */
        const val OUTDATED_MS = 24 * 60 * 60 * 1000L
    }
}

/** Who is always on the widget. Only this phone knows it, and what the owner calls them. */
object LovedOnes {
    internal const val PREFS = "loved_one"
    private const val KEY_OWNER = "owner"
    private const val KEY_UID = "uid"
    private const val KEY_LABEL = "label"
    private const val KEY_NAME = "name"
    private const val KEY_SPECIES = "species"
    private const val KEY_STYLE = "style"
    private const val KEY_MOOD = "mood"
    private const val KEY_OFFSET = "utc_offset"
    private const val KEY_UPDATED = "updated_at"

    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun current(context: Context): LovedOne? {
        val prefs = prefs(context)
        val uid = prefs.getString(KEY_UID, null) ?: return null
        val species = PetSpecies.fromRaw(prefs.getString(KEY_SPECIES, null))
        return LovedOne(
            uid = uid,
            label = prefs.getString(KEY_LABEL, null).orEmpty(),
            petName = prefs.getString(KEY_NAME, null).orEmpty(),
            species = species,
            style = AvatarStyle.decode(prefs.getString(KEY_STYLE, null), species),
            sharedMood = prefs.getString(KEY_MOOD, null)?.let { PetMood.fromRaw(it) },
            utcOffset = if (KEY_OFFSET in prefs) prefs.getInt(KEY_OFFSET, 0) else null,
            updatedAt = prefs.getLong(KEY_UPDATED, 0L)
        )
    }

    /** [friend] of the account [ownerUid]; [home] is null if they share none. */
    fun choose(context: Context, ownerUid: String, friend: FriendLink, home: PetHome?) = change(context) {
        clear()
        putString(KEY_OWNER, ownerUid)
        putString(KEY_UID, friend.friendUid)
        putString(KEY_NAME, friend.petName)
        putString(KEY_SPECIES, friend.speciesEnum.name)
        putString(KEY_STYLE, friend.avatarStyle)
        if (home != null) putHome(home)
    }

    /** News from the home of [uid]; of no interest if somebody else is on the widget. */
    fun update(context: Context, uid: String, home: PetHome) {
        if (current(context)?.uid == uid) change(context) { putHome(home) }
    }

    /** For every letter that is typed, so the characters are not drawn again. */
    fun rename(context: Context, label: String) {
        prefs(context).edit().putString(KEY_LABEL, label.trim()).apply()
        PawsyWidgetProvider.updateLovedOne(context)
    }

    /** The friendship with [uid] has ended. */
    fun forget(context: Context, uid: String) {
        if (current(context)?.uid == uid) forget(context)
    }

    fun forget(context: Context) = change(context) { clear() }

    /** Another account may use this phone now: only the one who chose somebody sees them. */
    fun keepOnlyFor(context: Context, ownerUid: String?) {
        if (current(context) != null && prefs(context).getString(KEY_OWNER, null) != ownerUid) forget(context)
    }

    private fun SharedPreferences.Editor.putHome(home: PetHome) {
        if (home.petName.isNotBlank()) putString(KEY_NAME, home.petName)
        putString(KEY_SPECIES, home.speciesEnum.name)
        putString(KEY_STYLE, home.avatarStyle)
        putString(KEY_MOOD, home.moodEnum.name)
        if (home.utcOffset != null) putInt(KEY_OFFSET, home.utcOffset) else remove(KEY_OFFSET)
        putLong(KEY_UPDATED, home.updatedAt?.toDate()?.time ?: 0L)
    }

    private fun change(context: Context, edit: SharedPreferences.Editor.() -> Unit) {
        val before = current(context)
        prefs(context).edit().apply(edit).apply()
        if (current(context) != before) PawsyWidgetState.refreshAll(context)
    }
}
