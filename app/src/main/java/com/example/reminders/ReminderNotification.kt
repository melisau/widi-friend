package com.example.reminders

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.ArrayRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.model.AvatarStyle
import com.example.model.HeldProp
import com.example.model.HomeScene
import com.example.model.IdleLife
import com.example.model.PetSpecies
import com.example.notifications.CharacterCard
import com.example.notifications.PopupChannel
import com.example.widget.PawsyWidgetState

internal object ReminderNotification {
    private const val TAG = "reminder"
    private const val HOUR_MS = 60 * 60_000L
    private const val WAVING = 0.6f

    private val channel = PopupChannel(
        id = "reminders_knock",
        formerIds = listOf("reminders_popup", "reminders"),
        nameRes = R.string.reminder_channel_name,
        descriptionRes = R.string.reminder_channel_description,
        sound = R.raw.notify_knock,
        vibration = ScreenTap.VIBRATION
    )

    /** For owners who switched the sound of the knock off. */
    private val quiet = PopupChannel(
        id = "reminders_quiet",
        nameRes = R.string.reminder_quiet_channel_name,
        descriptionRes = R.string.reminder_channel_description,
        sound = null,
        vibration = ScreenTap.VIBRATION,
        twin = channel
    )

    fun isAllowed(context: Context) = NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun show(context: Context, reminder: Reminder, now: Long = System.currentTimeMillis()) {
        if (!isAllowed(context)) return
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val card = cardOf(context, reminder, now)
        val channel = ReminderVoice.channelFor(context, ReminderVoice.Topic.REMINDER, reminder.message(context), channel, quiet)
        val name = PawsyWidgetState.home(context)?.name ?: context.getString(R.string.app_name)
        val notification = card.builder(context, channel)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.reminder_done), ReminderReceiver.answer(context, ReminderReceiver.ACTION_DONE, reminder.id))
            .addAction(0, context.getString(R.string.reminder_later), ReminderReceiver.answer(context, ReminderReceiver.ACTION_LATER, reminder.id))
            // A medicine is nobody else's business on a locked screen
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(channel.builder(context).setContentTitle(context.getString(R.string.reminder_private, name)).build())
            .build()
        try {
            NotificationManagerCompat.from(context).notify(TAG, reminder.id.hashCode(), notification)
        } catch (_: SecurityException) {
            // The permission was just taken away; the widget still shows it
        }
    }

    fun cancel(context: Context, id: String) = NotificationManagerCompat.from(context).cancel(TAG, id.hashCode())

    private fun cardOf(context: Context, reminder: Reminder, now: Long): CharacterCard {
        // Another line every time, so that it does not become wallpaper
        val lines = context.resources.getStringArray(linesOf(reminder.kind))
        val line = lines[(now / HOUR_MS).mod(lines.size)]
        val color = when (reminder.kind) {
            ReminderKind.WATER -> CharacterCard.BLUE
            ReminderKind.MEDICINE -> CharacterCard.MINT
            ReminderKind.WORK -> CharacterCard.PLUM
            ReminderKind.OTHER -> CharacterCard.CORAL
        }
        return ownCharacterSays(context, reminder.message(context), line, color, reminder.kind.prop)
    }

    /** The owner's character with [prop] in the hand. */
    fun ownCharacterSays(context: Context, title: String, line: String, color: Int, prop: HeldProp): CharacterCard {
        val home = PawsyWidgetState.home(context)
        val species = home?.species ?: PetSpecies.GIRL
        val style = home?.style ?: AvatarStyle.defaultFor(species)
        val pose = IdleLife.remindPose(prop, WAVING)
        return CharacterCard(
            title = title,
            text = context.getString(R.string.reminder_says, home?.name ?: context.getString(R.string.app_name), line),
            shortText = line,
            color = color,
            face = CharacterCard.face(species, style, pose),
            scene = CharacterCard.scene { canvas ->
                HomeScene.draw(
                    canvas, CharacterCard.SCENE_WIDTH.toFloat(), CharacterCard.SCENE_HEIGHT.toFloat(),
                    species, style, pose, home?.mood, progress = 0.35f, transparent = true
                )
            }
        )
    }

    @ArrayRes
    private fun linesOf(kind: ReminderKind): Int = when (kind) {
        ReminderKind.WATER -> R.array.reminder_lines_water
        ReminderKind.MEDICINE -> R.array.reminder_lines_medicine
        ReminderKind.WORK -> R.array.reminder_lines_work
        ReminderKind.OTHER -> R.array.reminder_lines_other
    }
}
