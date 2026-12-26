package com.example.notifications

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.R
import com.example.model.PetInteraction
import com.example.model.PetMood
import com.example.model.ReactionType
import com.example.visits.VisitReplies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    private fun visit(type: ReactionType) =
        PetInteraction(id = "visit1", senderUid = "pip_uid", recipientUid = "own_uid", senderPetName = "Pip", type = type.name, note = "")

    @Test
    fun `it drops onto the screen with a knock and the character`() {
        assertTrue(VisitNotificationHelper.showVisitNotification(context, visit(ReactionType.HUG)))
        val channel = manager.getNotificationChannel("visits_popup")
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
        assertEquals("android.resource://${context.packageName}/raw/notify_visit", channel.sound.toString())
        assertTrue(channel.shouldVibrate())

        val popup = Notification.Builder.recoverBuilder(context, shadowOf(manager).allNotifications.single())
            .createHeadsUpContentView().apply(context, FrameLayout(context))
        assertEquals("Pip came to hug you!", popup.findViewById<TextView>(R.id.notification_title).text.toString())
        assertNotNull(popup.findViewById<ImageView>(R.id.notification_character).drawable)
    }

    @Test
    fun `who made visits quiet keeps them quiet`() {
        manager.createNotificationChannel(NotificationChannel("pawsy_visits", "Friend Visits", NotificationManager.IMPORTANCE_LOW))
        repeat(2) { assertFalse(VisitNotificationHelper.showVisitNotification(context, visit(ReactionType.HUG))) }
        assertEquals(NotificationManager.IMPORTANCE_LOW, manager.getNotificationChannel("visits_popup").importance)
        assertNull(manager.getNotificationChannel("pawsy_visits"))
    }

    @Test
    fun `without permission the app knocks itself`() {
        shadowOf(manager).setNotificationsEnabled(false)
        assertFalse(VisitNotificationHelper.showVisitNotification(context, visit(ReactionType.HUG)))
        assertEquals(0, shadowOf(manager).size())
    }

    @Test
    fun `it can be answered without opening the app`() {
        VisitNotificationHelper.showVisitNotification(context, visit(ReactionType.ANGRY))
        val actions = shadowOf(manager).allNotifications.single().actions
        val replies = actions.map { VisitReplyReceiver.replyOf(shadowOf(it.actionIntent).savedIntent)!! }
        assertEquals("A sulking friend can be reconciled", listOf(ReactionType.MAKE_UP, ReactionType.HUG), replies.map { it.type })
        for (reply in replies) assertEquals(listOf("visit1", "pip_uid", "Pip", "own_uid"), listOf(reply.visitId, reply.friendUid, reply.friendPetName, reply.ownUid))

        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        VisitReplyReceiver().onReceive(context, shadowOf(actions[1].actionIntent).savedIntent)
        assertEquals(1, WorkManager.getInstance(context).getWorkInfosForUniqueWork(VisitReplies.workName("pip_uid")).get().size)
        assertEquals("An answered visit is over", 0, shadowOf(manager).size())
    }

    @Test
    fun `the channel follows the language of the phone`() {
        shown(ReactionType.HUG)
        assertEquals("Friend Visits", manager.getNotificationChannel("visits_popup").name.toString())
        RuntimeEnvironment.setQualifiers("tr")
        shown(ReactionType.HUG)
        assertEquals("Arkadaş ziyaretleri", manager.getNotificationChannel("visits_popup").name.toString())
    }
}
