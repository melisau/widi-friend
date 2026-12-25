package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.PetInteraction
import com.example.model.HeldProp
import com.example.model.PetMood
import com.example.model.ReactionType

/**
 * Posts a friendly real-time Android system notification ("Ben geldim!")
 * when a friend character arrives on the user's screen.
 */
object VisitNotificationHelper {
    private const val CHANNEL_ID = "pawsy_visits"

    fun showVisitNotification(context: Context, interaction: PetInteraction) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            interaction.id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sender = interaction.senderPetName
            .ifBlank { interaction.senderOwnerLabel }
            .ifBlank { context.getString(R.string.visit_unknown_sender) }
        val title = context.getString(titleOf(interaction), sender)
        val note = noteOf(context, interaction)
        val body = interaction.senderMoodEnum
            ?.let { context.getString(R.string.visit_note_with_mood, context.getString(labelOf(it)), note) }
            ?: note

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(
                interaction.id.hashCode(),
                notification
            )
        } catch (_: SecurityException) {
            // Gracefully ignore if notification permission was revoked
        }
    }

    @StringRes
    private fun titleOf(visit: PetInteraction): Int = when (visit.typeEnum) {
        ReactionType.HUG -> R.string.visit_title_hug
        ReactionType.SIT -> R.string.visit_title_sit
        ReactionType.FLOWER -> R.string.visit_title_flower
        ReactionType.CHOCOLATE -> R.string.visit_title_chocolate
        ReactionType.TEA_COFFEE ->
            if (HeldProp.forReaction(ReactionType.TEA_COFFEE, visit.note) == HeldProp.WATER) R.string.visit_title_water
            else R.string.visit_title_tea_coffee
        ReactionType.BACK_TO_BACK -> R.string.visit_title_back_to_back
        ReactionType.MAKE_UP -> R.string.visit_title_make_up
        ReactionType.SELFIE -> R.string.visit_title_selfie
        ReactionType.GOOD_NIGHT_KISS -> R.string.visit_title_good_night_kiss
        ReactionType.ANGRY -> R.string.visit_title_angry
        ReactionType.KISS -> R.string.visit_title_kiss
        ReactionType.VISIT -> R.string.visit_title_knock
        ReactionType.GREETING -> R.string.visit_title_greeting
        ReactionType.SPARKLE -> R.string.visit_title_sparkle
    }

    /** A note that the friend wrote stays as it is; the ready-made one is shown in the language of this phone. */
    private fun noteOf(context: Context, visit: PetInteraction): String {
        val type = visit.typeEnum
        return if (visit.note.isBlank() || visit.note == type.defaultNote) context.getString(defaultNoteOf(type)) else visit.note
    }

    @StringRes
    private fun defaultNoteOf(type: ReactionType): Int = when (type) {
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

    @StringRes
    private fun labelOf(mood: PetMood): Int = when (mood) {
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

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        // Also when it exists already: Android then only takes over the name and description, in the current language
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.visit_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.visit_channel_description)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }
}
