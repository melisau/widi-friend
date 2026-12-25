package com.example.notifications

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.PetInteraction
import com.example.model.PetMood
import com.example.model.ReactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class VisitNotificationHelperTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val manager get() = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Before
    fun allowNotifications() = shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    /** Title and text of the notification about a visit of Pip. */
    private fun shown(type: ReactionType, note: String = type.defaultNote, mood: PetMood? = null, name: String = "Pip"): Pair<String, String> {
        manager.cancelAll()
        VisitNotificationHelper.showVisitNotification(
            context,
            PetInteraction(id = "visit1", senderUid = "pip_uid", senderPetName = name, type = type.name, note = note, senderMood = mood?.name)
        )
        val extras = shadowOf(manager).allNotifications.single().extras
        return extras.getCharSequence(Notification.EXTRA_TITLE).toString() to extras.getCharSequence(Notification.EXTRA_TEXT).toString()
    }

    @Test
    fun `English stays as it was`() {
        assertEquals("Pip came to hug you!" to "[Feeling Happy] I'm here! Big warm hug!", shown(ReactionType.HUG, mood = PetMood.HAPPY))
        assertEquals("Pip brought tea & coffee!" to "Warm drink break together!", shown(ReactionType.TEA_COFFEE))
        assertEquals("Friend knocked — I'm here!" to "Knock knock! Open up!", shown(ReactionType.VISIT, note = "", name = ""))
        for (type in ReactionType.entries) assertEquals("$type", type.defaultNote, shown(type).second)
        for (mood in PetMood.entries) assertEquals("[Feeling ${mood.label}] hi", shown(ReactionType.KISS, "hi", mood).second)
    }

    @Test
    fun `a Turkish phone tells it in Turkish`() {
        RuntimeEnvironment.setQualifiers("tr")
        assertEquals("Pip sana sarılmaya geldi!" to "[Modu: Mutlu] Geldim! Kocaman sıcacık bir sarılma!", shown(ReactionType.HUG, mood = PetMood.HAPPY))
        assertEquals("Pip sana su getirdi!" to "Su iç!", shown(ReactionType.TEA_COFFEE, "Su iç!"))
        for (type in ReactionType.entries) assertNotEquals("$type", type.defaultNote, shown(type).second)
    }

    @Test
    fun `a note of the friend is never changed`() {
        RuntimeEnvironment.setQualifiers("tr")
        assertEquals("See you at 8, 100% sure", shown(ReactionType.KISS, "See you at 8, 100% sure").second)
    }

    @Test
    fun `the channel follows the language of the phone`() {
        shown(ReactionType.HUG)
        assertEquals("Friend Visits", manager.getNotificationChannel("pawsy_visits").name.toString())
        RuntimeEnvironment.setQualifiers("tr")
        shown(ReactionType.HUG)
        assertEquals("Arkadaş ziyaretleri", manager.getNotificationChannel("pawsy_visits").name.toString())
    }
}
