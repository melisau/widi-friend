package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.PetInteraction
import com.example.model.HeldProp
import com.example.model.ReactionType

/**
 * Posts a friendly real-time Android system notification ("Ben geldim!")
 * when a friend character arrives on the user's screen.
 */
object VisitNotificationHelper {
    private const val CHANNEL_ID = "pawsy_visits"
    private const val CHANNEL_NAME = "Friend Visits"
    private const val CHANNEL_DESC = "Alerts when a friend character arrives on your screen."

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

        val sender = interaction.senderPetName.ifBlank { interaction.senderOwnerLabel.ifBlank { "Friend" } }
        val title = when (interaction.typeEnum) {
            ReactionType.HUG -> "$sender came to hug you!"
            ReactionType.SIT -> "$sender came to sit with you!"
            ReactionType.FLOWER -> "$sender brought you flowers!"
            ReactionType.CHOCOLATE -> "$sender brought you chocolate!"
            ReactionType.TEA_COFFEE ->
                if (HeldProp.forReaction(ReactionType.TEA_COFFEE, interaction.note) == HeldProp.WATER) "$sender brought you water!"
                else "$sender brought tea & coffee!"
            ReactionType.BACK_TO_BACK -> "$sender is sulking back-to-back!"
            ReactionType.MAKE_UP -> "$sender came to make up!"
            ReactionType.SELFIE -> "$sender wants a selfie with you!"
            ReactionType.GOOD_NIGHT_KISS -> "$sender sent a good night kiss!"
            ReactionType.ANGRY -> "$sender is here and grumpy!"
            ReactionType.KISS -> "$sender sent a big kiss!"
            ReactionType.VISIT -> "$sender knocked — I'm here!"
            ReactionType.GREETING -> "$sender arrived to say hi!"
            ReactionType.SPARKLE -> "$sender dropped by with sparkles!"
        }
        val moodPrefix = interaction.senderMoodEnum?.let { "[Feeling ${it.label}] " } ?: ""
        val body = moodPrefix + interaction.note.ifBlank { interaction.typeEnum.defaultNote }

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
                (System.currentTimeMillis() and 0x7FFFFFFF).toInt(),
                notification
            )
        } catch (_: SecurityException) {
            // Gracefully ignore if notification permission was revoked
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = CHANNEL_DESC
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }
}
