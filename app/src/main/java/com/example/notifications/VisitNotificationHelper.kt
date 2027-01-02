package com.example.notifications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.model.DualSceneRenderer
import com.example.model.HeldProp
import com.example.model.Pet3DRenderer
import com.example.model.PetInteraction
import com.example.model.PetPoseState
import com.example.model.ReactionType
import com.example.model.VisitTexts
import com.example.model.labelRes
import com.example.widget.PawsyWidgetState

/**
 * Posts a friendly real-time Android system notification ("Ben geldim!")
 * when a friend character arrives on the user's screen.
 */
object VisitNotificationHelper {
    private val channel = PopupChannel(
        id = "visits_popup",
        formerIds = listOf("pawsy_visits"),
        nameRes = R.string.visit_channel_name,
        descriptionRes = R.string.visit_channel_description,
        sound = R.raw.notify_visit,
        // Three knocks, like the sound
        vibration = longArrayOf(0, 70, 110, 70, 110, 120)
    )

    /** True if the notification knocks on its own, so that the app does not have to. */
    fun showVisitNotification(context: Context, interaction: PetInteraction): Boolean {
        val notifications = NotificationManagerCompat.from(context)
        if (!notifications.areNotificationsEnabled()) return false

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            interaction.id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = cardOf(context, interaction).builder(context, channel)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
        for (type in answersTo(interaction.typeEnum)) {
            val answer = VisitReplyReceiver.answer(context, interaction, type) ?: break
            builder.addAction(0, context.getString(type.labelRes), answer)
        }

        return try {
            notifications.notify(idOf(interaction), builder.build())
            channel.isAudible(context)
        } catch (_: SecurityException) {
            false // the permission was just taken away
        }
    }

    /** Whether a notification that is already there has knocked. */
    fun isAudible(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() && channel.isAudible(context)

    /** The visit plays in the app now, or it has been answered. */
    fun cancel(context: Context, visitId: String) = NotificationManagerCompat.from(context).cancel(visitId.hashCode())

    private fun idOf(visit: PetInteraction) = visit.id.hashCode()

    private fun cardOf(context: Context, visit: PetInteraction): CharacterCard {
        val type = visit.typeEnum
        val sender = visit.senderPetName
            .ifBlank { visit.senderOwnerLabel }
            .ifBlank { context.getString(R.string.visit_unknown_sender) }
        val note = VisitTexts.shown(context, type, visit.note)
        val home = PawsyWidgetState.home(context)
        return CharacterCard(
            title = context.getString(titleOf(visit), sender),
            text = visit.senderMoodEnum
                ?.let { context.getString(R.string.visit_note_with_mood, context.getString(it.labelRes), note) }
                ?: note,
            shortText = note,
            color = colorOf(type),
            face = CharacterCard.face(visit.senderSpeciesEnum, visit.senderAvatarStyleObj, faceOf(type)),
            scene = CharacterCard.scene { canvas ->
                val width = CharacterCard.SCENE_WIDTH.toFloat()
                val height = CharacterCard.SCENE_HEIGHT.toFloat()
                if (home == null) {
                    Pet3DRenderer.drawPet(
                        canvas, width, height, visit.senderSpeciesEnum, faceOf(type), transparentMode = true, avatarStyle = visit.senderAvatarStyleObj
                    )
                } else DualSceneRenderer.drawDualScene(
                    canvas, width, height,
                    visitorSpecies = visit.senderSpeciesEnum, visitorStyle = visit.senderAvatarStyleObj,
                    hostSpecies = home.species, hostStyle = home.style,
                    reaction = type, progress = 0.5f, transparentMode = true,
                    visitorMood = visit.senderMoodEnum, hostMood = home.mood, note = visit.note
                )
            }
        )
    }

    private fun colorOf(type: ReactionType): Int = when (type) {
        ReactionType.VISIT, ReactionType.GREETING, ReactionType.SIT, ReactionType.TEA_COFFEE, ReactionType.MAKE_UP -> CharacterCard.MINT
        ReactionType.GOOD_NIGHT_KISS -> CharacterCard.NIGHT
        ReactionType.ANGRY, ReactionType.BACK_TO_BACK, ReactionType.SPARKLE, ReactionType.SELFIE -> CharacterCard.PLUM
        ReactionType.HUG, ReactionType.KISS, ReactionType.FLOWER, ReactionType.CHOCOLATE -> CharacterCard.CORAL
    }

    private fun faceOf(type: ReactionType): PetPoseState = when (type) {
        ReactionType.ANGRY, ReactionType.BACK_TO_BACK -> PetPoseState(yawDeg = -12f, angryAmount = 0.8f)
        ReactionType.KISS, ReactionType.GOOD_NIGHT_KISS -> PetPoseState(yawDeg = -12f, kissAmount = 0.85f)
        else -> PetPoseState(yawDeg = -12f, waveStrength = 0.95f, wavePhase = 0.6f)
    }

    /** Somebody who sulks wants to make up. */
    private fun answersTo(type: ReactionType): List<ReactionType> = when (type) {
        ReactionType.ANGRY, ReactionType.BACK_TO_BACK -> listOf(ReactionType.MAKE_UP, ReactionType.HUG)
        else -> listOf(ReactionType.HUG, ReactionType.KISS)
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
}
