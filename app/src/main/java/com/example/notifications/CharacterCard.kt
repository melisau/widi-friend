package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.RawRes
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.model.AvatarStyle
import com.example.model.Pet3DRenderer
import com.example.model.PetPoseState
import com.example.model.PetSpecies

/** A colored notification in which a character speaks; opened, it shows the whole [scene]. */
internal class CharacterCard(
    val title: String,
    val text: String,
    /** The part of [text] that matters most: the closed notification has room for one line. */
    private val shortText: String,
    /** Dark enough for white text. */
    val color: Int,
    private val face: Bitmap,
    private val scene: Bitmap
) {
    fun builder(context: Context, channel: PopupChannel): NotificationCompat.Builder {
        val small = views(context, R.layout.notification_card, shortText, face)
        return channel.builder(context)
            // Also for watches, screen readers and phones that draw notifications in their own way
            .setContentTitle(title)
            .setContentText(text)
            .setColor(color)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(small)
            .setCustomHeadsUpContentView(small)
            .setCustomBigContentView(views(context, R.layout.notification_card_big, text, scene))
    }

    private fun views(context: Context, layout: Int, words: String, picture: Bitmap) = RemoteViews(context.packageName, layout).apply {
        setTextViewText(R.id.notification_title, title)
        setTextViewText(R.id.notification_text, words)
        setInt(R.id.notification_background, "setColorFilter", color)
        setImageViewBitmap(R.id.notification_character, picture)
    }

    companion object {
        const val CORAL = 0xFFCF3557.toInt()
        const val MINT = 0xFF0E7C72.toInt()
        const val BLUE = 0xFF1B6CA8.toInt()
        const val PLUM = 0xFF5B4B8A.toInt()
        const val NIGHT = 0xFF3F4C9A.toInt()

        private const val FACE_SIZE = 192
        const val SCENE_WIDTH = 640
        const val SCENE_HEIGHT = 288

        /** Head and shoulders, in front of a light disc so that dark hair stands out. */
        fun face(species: PetSpecies, style: AvatarStyle, pose: PetPoseState): Bitmap = draw(FACE_SIZE, FACE_SIZE) { canvas ->
            val size = FACE_SIZE.toFloat()
            canvas.drawCircle(size / 2, size / 2, size / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x4DFFFFFF })
            val body = size * 1.55f
            canvas.translate((size - body) / 2, 0f)
            Pet3DRenderer.drawPet(canvas, body, body, species, pose, transparentMode = true, avatarStyle = style)
        }

        fun scene(draw: (Canvas) -> Unit): Bitmap = draw(SCENE_WIDTH, SCENE_HEIGHT, draw)

        private fun draw(width: Int, height: Int, draw: (Canvas) -> Unit): Bitmap =
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
    }
}

/**
 * A channel whose notifications drop onto the screen, with their own sound and vibration. Android
 * never changes the sound of a channel that exists, so this one takes the place of [formerIds],
 * the latest one first. It only vibrates if [sound] is null.
 */
internal class PopupChannel(
    private val id: String,
    private val formerIds: List<String> = emptyList(),
    private val nameRes: Int,
    private val descriptionRes: Int,
    @param:RawRes private val sound: Int?,
    private val vibration: LongArray,
    /** Instead of [sound]: a file of the app that the phone is allowed to read. */
    private val soundFile: ((Context) -> Uri)? = null,
    /** The channel for the same news with another sound. It stays, and its importance counts here too. */
    private val twin: PopupChannel? = null
) {
    fun builder(context: Context): NotificationCompat.Builder {
        ensure(context)
        return NotificationCompat.Builder(context, id)
            .setSmallIcon(R.drawable.ic_notification)
            // For Android 7, which has no channels
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(soundUri(context))
            .setVibrate(vibration)
    }

    /** Whether the owner lets this channel make a sound. */
    fun isAudible(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            (manager(context).getNotificationChannel(id)?.importance ?: 0) >= NotificationManager.IMPORTANCE_DEFAULT

    private fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = manager(context)
        // Somebody who made the former channel quiet or switched it off wants this one to be the same
        val relatives = formerIds + twin?.let { listOf(it.id) + it.formerIds }.orEmpty()
        val importance = relatives.firstNotNullOfOrNull { manager.getNotificationChannel(it) }?.importance ?: NotificationManager.IMPORTANCE_HIGH
        // Also when it exists already: Android then only takes over the name and description, in the current language
        val channel = NotificationChannel(id, context.getString(nameRes), importance)
        channel.description = context.getString(descriptionRes)
        channel.enableVibration(true)
        channel.vibrationPattern = vibration
        channel.setSound(
            soundUri(context),
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        manager.createNotificationChannel(channel)
        formerIds.forEach { manager.deleteNotificationChannel(it) }
    }

    private fun manager(context: Context) = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    /** By name, because the numbers of resources change with every version of the app. */
    private fun soundUri(context: Context): Uri? = soundFile?.invoke(context) ?: sound?.let { uriOf(context, it) }

    private fun uriOf(context: Context, @RawRes sound: Int): Uri = Uri.Builder()
        .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
        .authority(context.packageName)
        .appendPath("raw")
        .appendPath(context.resources.getResourceEntryName(sound))
        .build()
}
