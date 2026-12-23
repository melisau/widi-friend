package com.example.visits

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.InteractionStatus
import com.example.model.PetInteraction
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Date

@RunWith(RobolectricTestRunner::class)
class VisitInboxTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val now = 1_800_000_000_000L
    private val hour = 60 * 60 * 1000L

    private fun visit(id: String, at: Long, to: String = "me", status: InteractionStatus = InteractionStatus.SENT) =
        PetInteraction(id = id, senderUid = "friend", recipientUid = to, status = status.name, createdAt = Timestamp(Date(at)))

    @Test
    fun `a visit is announced once, only the newest`() {
        val visits = listOf(visit("a", now - 2 * hour), visit("b", now - hour), visit("mine", now, to = "friend"), visit("seen", now, status = InteractionStatus.SEEN))
        val newest = VisitInbox.newest(context, "me", visits, now)!!
        assertEquals("b", newest.id)
        assertTrue(VisitInbox.claim(context, newest))
        assertFalse(VisitInbox.claim(context, newest))
        assertNull(VisitInbox.newest(context, "me", visits, now))
        assertEquals("c", VisitInbox.newest(context, "me", visits + visit("c", now + 1000), now + 2000)!!.id)
    }

    @Test
    fun `old visits do not come up after the update`() {
        assertNull(VisitInbox.newest(context, "me", listOf(visit("old", now - 48 * hour)), now))
    }
}
