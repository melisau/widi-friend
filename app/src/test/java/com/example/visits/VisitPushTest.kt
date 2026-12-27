package com.example.visits

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.example.model.InteractionStatus
import com.example.model.PetMood
import com.example.model.ReactionType
import com.example.widget.PawsyWidgetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class VisitPushTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val now = 1_800_000_000_000L

    /** As functions/push.js sends it. */
    private fun data(id: String = "v1", at: Long = now) = mapOf(
        "kind" to "visit", "id" to id, "createdAt" to "$at", "senderUid" to "mia", "recipientUid" to "me",
        "senderPetName" to "Pip", "senderPetSpecies" to "PIP", "senderOwnerLabel" to "Mia", "senderMood" to "HAPPY",
        "type" to "HUG", "note" to "Hi"
    )

    private fun shown() = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications

    private fun arrive(userId: String, data: Map<String, String>, at: Long = now) =
        VisitInbox.announceNewest(context, userId, listOf(VisitPush.visitOf(data)!!), at)

    @Before
    fun allowNotifications() = shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test
    fun `the message becomes the visit that was sent`() {
        val visit = VisitPush.visitOf(data())!!
        assertEquals("v1", visit.id)
        assertEquals("mia" to "me", visit.senderUid to visit.recipientUid)
        assertEquals(ReactionType.HUG to PetMood.HAPPY, visit.typeEnum to visit.senderMoodEnum)
        assertEquals(InteractionStatus.SENT, visit.statusEnum)
        assertEquals(now, visit.createdAt!!.toDate().time)
    }

    @Test
    fun `anything else is left alone`() {
        assertNull(VisitPush.visitOf(emptyMap()))
        assertNull(VisitPush.visitOf(data() + ("kind" to "news")))
        assertNull(VisitPush.visitOf(data() - "senderUid"))
        assertNull(VisitPush.visitOf(data() + ("createdAt" to "soon")))
    }

    @Test
    fun `a visit is shown once with its answers, also if the server sends it twice`() {
        arrive("me", data())
        arrive("me", data())
        val notification = shown().single()
        assertEquals("Pip came to hug you!", notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(2, notification.actions.size)
        assertEquals("v1", PawsyWidgetState.read(context).visitor?.visitId)
    }

    @Test
    fun `visits to another account or from long ago stay silent`() {
        arrive("somebody_else", data())
        arrive("me", data(), at = now + 25 * 60 * 60 * 1000L)
        assertEquals(0, shown().size)
    }
}
