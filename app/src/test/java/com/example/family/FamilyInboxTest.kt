package com.example.family

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.example.MainActivity
import com.example.model.FriendRequest
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.util.Date

@RunWith(RobolectricTestRunner::class)
class FamilyInboxTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val now = 1_800_000_000_000L

    /** As server/push.js sends it. */
    private fun data(kind: String = "family_ok", uid: String = "gran", at: Long = now) = mapOf(
        "kind" to kind, "recipientUid" to "me", "familyName" to "Yılmaz ailesi", "uid" to uid, "createdAt" to "$at",
        "petName" to "Lulu", "petSpecies" to "LULU", "ownerLabel" to "Anneanne"
    )

    private fun receive(data: Map<String, String>, at: Long = now) = FamilyInbox.receive(context, "me", data, at)
    private fun member(uid: String, at: Long) = FamilyMember(uid = uid, ownerLabel = uid, okAt = Timestamp(Date(at)))
    private val manager get() = context.getSystemService(NotificationManager::class.java)
    private fun shown() = shadowOf(manager).allNotifications
    private fun title(notification: Notification) = notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()

    @Before
    fun allowNotifications() = shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test
    fun `it says who is fine and opens the friend list`() {
        RuntimeEnvironment.setQualifiers("tr")
        assertTrue(receive(data()))
        val notification = shown().single()
        assertEquals("Anneanne iyi!", title(notification))
        assertEquals("family_popup", notification.channelId)
        val intent = shadowOf(notification.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, intent.component!!.className)
        assertTrue(intent.getBooleanExtra(MainActivity.EXTRA_OPEN_FRIENDS, false))
    }

    @Test
    fun `the push and the background check announce it once, and the next day again`() {
        receive(data())
        manager.cancelAll()
        FamilyInbox.announceOks(context, "me", listOf(member("gran", now)), now)
        assertEquals(0, shown().size)
        FamilyInbox.announceOks(context, "me", listOf(member("gran", now + 1_000)), now + 1_000)
        assertEquals(1, shown().size)
    }

    @Test
    fun `the own one, one from two days ago and members who never said it stay silent`() {
        FamilyInbox.announceOks(
            context, "me", listOf(member("me", now), member("gran", now - 2 * 24 * 3_600_000L), FamilyMember(uid = "leo")), now
        )
        assertEquals(0, shown().size)
    }

    @Test
    fun `a request to join names the person and the family`() {
        assertTrue(receive(data("family_request", "mia")))
        assertEquals("Anneanne wants to join", title(shown().single()))
        FamilyInbox.seen(context, "me", listOf(FamilyGroup(Family("AHMET234"), emptyList(), listOf(FriendRequest(fromUid = "mia")))))
        assertEquals(0, shown().size)
    }

    @Test
    fun `what was seen in the app is not announced any more`() {
        FamilyInbox.seen(context, "me", listOf(FamilyGroup(Family("AHMET234"), listOf(member("gran", now)))))
        receive(data())
        assertEquals(0, shown().size)
    }

    @Test
    fun `messages for another account or of another kind are left alone`() {
        assertFalse(receive(data() + ("recipientUid" to "somebody_else")))
        assertFalse(receive(data() + ("kind" to "visit")))
        assertFalse(receive(data() - "uid"))
        assertFalse(receive(data() + ("createdAt" to "soon")))
        assertEquals(0, shown().size)
    }
}
