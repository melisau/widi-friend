package com.example.notifications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.family.FamilyMember
import com.example.model.AvatarStyle
import com.example.model.FriendRequest
import com.example.model.Pet3DRenderer
import com.example.model.PetPoseState
import com.example.model.PetSpecies

/** News from the family. A tap opens the friend list, where the family is. */
object FamilyNotification {
    private const val TAG_OK = "family_ok"
    private const val TAG_REQUEST = "family_request"

    private val channel = PopupChannel(
        id = "family_popup",
        nameRes = R.string.family_channel_name,
        descriptionRes = R.string.family_channel_description,
        sound = R.raw.notify_visit,
        vibration = longArrayOf(0, 90, 120, 90)
    )

    fun showOk(context: Context, member: FamilyMember) {
        val time = DateUtils.formatDateTime(context, member.okMillis ?: System.currentTimeMillis(), DateUtils.FORMAT_SHOW_TIME)
        show(
            context, TAG_OK, member.uid,
            title = context.getString(R.string.family_ok_notification_title, name(context, member.ownerLabel, member.petName)),
            text = context.getString(R.string.family_ok_notification_text, time),
            color = CharacterCard.MINT, species = member.speciesEnum, style = member.avatarStyleObj
        )
    }

    fun showRequest(context: Context, familyName: String, request: FriendRequest) = show(
        context, TAG_REQUEST, request.fromUid,
        title = context.getString(R.string.family_request_notification_title, name(context, request.ownerLabel, request.petName)),
        text = context.getString(R.string.family_request_notification_text, familyName),
        color = CharacterCard.BLUE, species = request.speciesEnum, style = request.avatarStyleObj
    )

    fun cancelOk(context: Context, uid: String) = NotificationManagerCompat.from(context).cancel(TAG_OK, uid.hashCode())

    fun cancelRequest(context: Context, uid: String) = NotificationManagerCompat.from(context).cancel(TAG_REQUEST, uid.hashCode())

    private fun name(context: Context, ownerLabel: String, petName: String) =
        ownerLabel.ifBlank { petName }.ifBlank { context.getString(R.string.visit_unknown_sender) }

    private fun show(
        context: Context, tag: String, uid: String, title: String, text: String, color: Int, species: PetSpecies, style: AvatarStyle
    ) {
        val notifications = NotificationManagerCompat.from(context)
        if (!notifications.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context,
            tag.hashCode(),
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_FRIENDS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pose = PetPoseState(yawDeg = -12f, waveStrength = 0.95f, wavePhase = 0.6f)
        val card = CharacterCard(
            title = title, text = text, shortText = text, color = color,
            face = CharacterCard.face(species, style, pose),
            scene = CharacterCard.scene { canvas ->
                Pet3DRenderer.drawPet(
                    canvas, CharacterCard.SCENE_WIDTH.toFloat(), CharacterCard.SCENE_HEIGHT.toFloat(),
                    species, pose, transparentMode = true, avatarStyle = style
                )
            }
        )
        try {
            notifications.notify(
                tag, uid.hashCode(),
                card.builder(context, channel)
                    .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                    .setAutoCancel(true)
                    .setContentIntent(open)
                    .build()
            )
        } catch (_: SecurityException) {
            // the permission was just taken away
        }
    }
}
