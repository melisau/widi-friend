package com.example.notifications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.model.FriendRequest
import com.example.model.Pet3DRenderer
import com.example.model.PetPoseState

/** Somebody wants to be friends. A tap opens the friend list, where the request can be answered. */
object RequestNotification {
    private const val TAG = "friend_request"

    private val channel = PopupChannel(
        id = "friend_requests",
        nameRes = R.string.request_channel_name,
        descriptionRes = R.string.request_channel_description,
        sound = R.raw.notify_visit,
        vibration = longArrayOf(0, 70, 110, 70, 110, 120)
    )

    fun show(context: Context, request: FriendRequest) {
        val notifications = NotificationManagerCompat.from(context)
        if (!notifications.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context,
            TAG.hashCode(),
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_FRIENDS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = cardOf(context, request).builder(context, channel)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            notifications.notify(TAG, request.fromUid.hashCode(), notification)
        } catch (_: SecurityException) {
            // the permission was just taken away
        }
    }

    fun cancel(context: Context, fromUid: String) =
        NotificationManagerCompat.from(context).cancel(TAG, fromUid.hashCode())

    private fun cardOf(context: Context, request: FriendRequest): CharacterCard {
        val who = request.ownerLabel.ifBlank { request.petName }.ifBlank { context.getString(R.string.visit_unknown_sender) }
        val text = context.getString(R.string.request_notification_text)
        val pose = PetPoseState(yawDeg = -12f, waveStrength = 0.95f, wavePhase = 0.6f)
        return CharacterCard(
            title = context.getString(R.string.request_notification_title, who),
            text = text,
            shortText = text,
            color = CharacterCard.BLUE,
            face = CharacterCard.face(request.speciesEnum, request.avatarStyleObj, pose),
            scene = CharacterCard.scene { canvas ->
                Pet3DRenderer.drawPet(
                    canvas, CharacterCard.SCENE_WIDTH.toFloat(), CharacterCard.SCENE_HEIGHT.toFloat(),
                    request.speciesEnum, pose, transparentMode = true, avatarStyle = request.avatarStyleObj
                )
            }
        )
    }
}
