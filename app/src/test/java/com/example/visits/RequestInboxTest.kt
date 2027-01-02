package com.example.visits

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.MainActivity
import com.example.data.LocalData
import com.example.model.FriendRequest
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.util.Date

@RunWith(RobolectricTestRunner::class)
class RequestInboxTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val now = 1_800_000_000_000L

    /** As server/push.js sends it. */
    private fun data(from: String = "mia", at: Long = now) = mapOf(
        "kind" to "friend_request", "recipientUid" to "me", "createdAt" to "$at", "fromUid" to from,
        "petName" to "Pip", "petSpecies" to "PIP", "ownerLabel" to "Mia"
    )

    private fun request(from: String = "mia", at: Long = now) = VisitPush.requestOf(data(from, at), "me")!!

    private fun shown() = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications
    private fun clear() = context.getSystemService(NotificationManager::class.java).cancelAll()

    @Before
    fun allowNotifications() = shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test
    fun `the message of the server and the background check announce a request once`() {
        RequestInbox.announce(context, "me", listOf(request()))
        clear()
        // As the database gives it, with a finer time
        RequestInbox.announce(context, "me", listOf(FriendRequest(fromUid = "mia", createdAt = Timestamp(now / 1000, 999_999))))
        assertEquals(0, shown().size)
        RequestInbox.announce(context, "me", listOf(request(at = now + 5000)))
        assertEquals("Asked again after a no", 1, shown().size)
    }

    @Test
    fun `it says who asks and opens the friend list`() {
        RuntimeEnvironment.setQualifiers("tr")
        RequestInbox.announce(context, "me", listOf(request()))
        val notification = shown().single()
        assertEquals("Mia arkadaşın olmak istiyor!", notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("friend_requests", notification.channelId)
        val intent = shadowOf(notification.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, intent.component!!.className)
        assertTrue(intent.getBooleanExtra(MainActivity.EXTRA_OPEN_FRIENDS, false))
    }

    @Test
    fun `what was seen in the app goes away and stays away`() {
        RequestInbox.announce(context, "me", listOf(request()))
        RequestInbox.seen(context, "me", listOf(request(), request("leo")))
        assertEquals(0, shown().size)
        RequestInbox.announce(context, "me", listOf(request(), request("leo")))
        assertEquals(0, shown().size)
    }

    @Test
    fun `many requests at once do not flood the phone`() {
        RequestInbox.announce(context, "me", (1..9).map { request("user$it", now + it) })
        assertEquals(3, shown().size)
    }

    @Test
    fun `requests to another account and visits are not taken for one`() {
        assertNull(VisitPush.requestOf(data(), "somebody_else"))
        assertNull(VisitPush.requestOf(data() + ("kind" to "visit"), "me"))
        assertNull(VisitPush.visitOf(data()))
    }

    @Test
    fun `a deleted account leaves nothing behind`() {
        RequestInbox.announce(context, "me", listOf(request()))
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        LocalData.forget(context)
        assertEquals(0, shown().size)
        RequestInbox.announce(context, "me", listOf(request()))
        assertEquals(1, shown().size)
    }
}
