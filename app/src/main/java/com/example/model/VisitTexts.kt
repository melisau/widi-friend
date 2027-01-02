package com.example.model

import android.content.Context
import androidx.annotation.StringRes
import com.example.R

/**
 * The ready-made notes of a visit travel in English, as [ReactionType.defaultNote] and
 * [QuickWish.message], so that every phone can show them in its own language.
 */
object VisitTexts {
    /** [note] as it is shown on this phone. What somebody wrote stays as it is. */
    fun shown(context: Context, type: ReactionType, note: String): String {
        if (note.isBlank() || note == type.defaultNote) return context.getString(type.noteRes)
        val wish = QuickWish.entries.firstOrNull { it.message == note } ?: return note
        return context.getString(wish.noteRes)
    }

    /** The opposite of [shown]: [note] as it is sent. */
    fun sent(context: Context, type: ReactionType, note: String): String {
        val written = note.trim()
        if (written.isBlank() || written == context.getString(type.noteRes)) return type.defaultNote
        return QuickWish.entries.firstOrNull { context.getString(it.noteRes) == written }?.message ?: written
    }
}

@get:StringRes
val ReactionType.labelRes: Int get() = when (this) {
    ReactionType.HUG -> R.string.reaction_hug
    ReactionType.SIT -> R.string.reaction_sit
    ReactionType.FLOWER -> R.string.reaction_flower
    ReactionType.CHOCOLATE -> R.string.reaction_chocolate
    ReactionType.TEA_COFFEE -> R.string.reaction_tea_coffee
    ReactionType.BACK_TO_BACK -> R.string.reaction_back_to_back
    ReactionType.MAKE_UP -> R.string.reaction_make_up
    ReactionType.SELFIE -> R.string.reaction_selfie
    ReactionType.GOOD_NIGHT_KISS -> R.string.reaction_good_night_kiss
    ReactionType.ANGRY -> R.string.reaction_angry
    ReactionType.KISS -> R.string.reaction_kiss
    ReactionType.VISIT -> R.string.reaction_knock
    ReactionType.GREETING -> R.string.reaction_greeting
    ReactionType.SPARKLE -> R.string.reaction_sparkle
}

/** A sentence about the visitor, whose name it takes. */
@get:StringRes
val ReactionType.momentRes: Int get() = when (this) {
    ReactionType.HUG -> R.string.visit_moment_hug
    ReactionType.SIT -> R.string.visit_moment_sit
    ReactionType.FLOWER -> R.string.visit_moment_flower
    ReactionType.CHOCOLATE -> R.string.visit_moment_chocolate
    ReactionType.TEA_COFFEE -> R.string.visit_moment_tea_coffee
    ReactionType.BACK_TO_BACK -> R.string.visit_moment_back_to_back
    ReactionType.MAKE_UP -> R.string.visit_moment_make_up
    ReactionType.SELFIE -> R.string.visit_moment_selfie
    ReactionType.GOOD_NIGHT_KISS -> R.string.visit_moment_good_night_kiss
    ReactionType.ANGRY -> R.string.visit_moment_angry
    ReactionType.KISS -> R.string.visit_moment_kiss
    ReactionType.VISIT -> R.string.visit_moment_knock
    ReactionType.GREETING -> R.string.visit_moment_greeting
    ReactionType.SPARKLE -> R.string.visit_moment_sparkle
}

@get:StringRes
val ReactionType.noteRes: Int get() = when (this) {
    ReactionType.HUG -> R.string.visit_note_hug
    ReactionType.SIT -> R.string.visit_note_sit
    ReactionType.FLOWER -> R.string.visit_note_flower
    ReactionType.CHOCOLATE -> R.string.visit_note_chocolate
    ReactionType.TEA_COFFEE -> R.string.visit_note_tea_coffee
    ReactionType.BACK_TO_BACK -> R.string.visit_note_back_to_back
    ReactionType.MAKE_UP -> R.string.visit_note_make_up
    ReactionType.SELFIE -> R.string.visit_note_selfie
    ReactionType.GOOD_NIGHT_KISS -> R.string.visit_note_good_night_kiss
    ReactionType.ANGRY -> R.string.visit_note_angry
    ReactionType.KISS -> R.string.visit_note_kiss
    ReactionType.VISIT -> R.string.visit_note_knock
    ReactionType.GREETING -> R.string.visit_note_greeting
    ReactionType.SPARKLE -> R.string.visit_note_sparkle
}

@get:StringRes
val PetMood.labelRes: Int get() = when (this) {
    PetMood.HAPPY -> R.string.mood_happy
    PetMood.MOTIVATED -> R.string.mood_motivated
    PetMood.UNHAPPY -> R.string.mood_unhappy
    PetMood.EXCITED -> R.string.mood_excited
    PetMood.NERVOUS -> R.string.mood_nervous
    PetMood.SAD -> R.string.mood_sad
    PetMood.GRUMPY -> R.string.mood_grumpy
    PetMood.LOVED -> R.string.mood_loved
    PetMood.SLEEPY -> R.string.mood_sleepy
    PetMood.GREETING -> R.string.mood_greeting
    PetMood.WORKING -> R.string.mood_working
    PetMood.DANCING -> R.string.mood_dancing
    PetMood.WAKING -> R.string.mood_waking
}

@get:StringRes
val QuickWish.labelRes: Int get() = when (this) {
    QuickWish.GOOD_NIGHT -> R.string.wish_good_night
    QuickWish.GN_KISS -> R.string.wish_gn_kiss
    QuickWish.GOOD_LUCK -> R.string.wish_good_luck
    QuickWish.SAFE_TRIP -> R.string.wish_safe_trip
    QuickWish.STUDY_WELL -> R.string.wish_study_well
    QuickWish.STAY_FOCUSED -> R.string.wish_stay_focused
    QuickWish.DRINK_WATER -> R.string.wish_drink_water
    QuickWish.BIRTHDAY -> R.string.wish_birthday
}

@get:StringRes
val QuickWish.noteRes: Int get() = when (this) {
    QuickWish.GOOD_NIGHT -> R.string.wish_note_good_night
    QuickWish.GN_KISS -> R.string.wish_note_gn_kiss
    QuickWish.GOOD_LUCK -> R.string.wish_note_good_luck
    QuickWish.SAFE_TRIP -> R.string.wish_note_safe_trip
    QuickWish.STUDY_WELL -> R.string.wish_note_study_well
    QuickWish.STAY_FOCUSED -> R.string.wish_note_stay_focused
    QuickWish.DRINK_WATER -> R.string.wish_note_drink_water
    QuickWish.BIRTHDAY -> R.string.wish_note_birthday
}

/** What the character with [name] is like in this mood. */
fun PetMood.status(context: Context, name: String): String = context.getString(
    when (this) {
        PetMood.WORKING -> R.string.mood_status_working
        PetMood.DANCING -> R.string.mood_status_dancing
        PetMood.WAKING -> R.string.mood_status_waking
        PetMood.HAPPY -> R.string.mood_status_happy
        PetMood.MOTIVATED -> R.string.mood_status_motivated
        PetMood.UNHAPPY -> R.string.mood_status_unhappy
        PetMood.EXCITED -> R.string.mood_status_excited
        PetMood.NERVOUS -> R.string.mood_status_nervous
        PetMood.SAD -> R.string.mood_status_sad
        PetMood.GRUMPY -> R.string.mood_status_grumpy
        PetMood.LOVED -> R.string.mood_status_loved
        PetMood.SLEEPY -> R.string.mood_status_sleepy
        PetMood.GREETING -> R.string.mood_status_greeting
    },
    name
)
