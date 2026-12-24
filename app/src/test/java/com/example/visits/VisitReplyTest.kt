package com.example.visits

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.model.ReactionType
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.util.concurrent.TimeoutException

@RunWith(RobolectricTestRunner::class)
class VisitReplyTest {
    private val reply = VisitReply("visit1", "pip_uid", "Pip", "me_uid", ReactionType.KISS)

    private fun failure(code: Code) = FirebaseFirestoreException("test", code)

    @Test
    fun `an answer keeps its id through every try, so that it arrives once`() {
        assertEquals(reply, VisitReply.from(reply.toData()))
        assertEquals(reply.id, VisitReply.from(reply.toData())?.id)
        assertNull(VisitReply.from(Data.EMPTY))
        // The rules accept only such ids
        assertTrue(Regex("^[a-zA-Z0-9_-]{1,128}$").matches(reply.id))
        assertNotEquals("another tap", reply.id, VisitReply("visit1", "pip_uid", "Pip", "me_uid", ReactionType.KISS).id)
    }

    @Test
    fun `a bad connection is tried again, a refusal is not`() {
        for (code in listOf(Code.UNAVAILABLE, Code.DEADLINE_EXCEEDED, Code.ABORTED, Code.UNAUTHENTICATED)) {
            assertTrue("$code", VisitReplies.shouldRetry(failure(code), tries = 1))
        }
        assertTrue(VisitReplies.shouldRetry(IOException(), tries = 1))
        assertTrue(VisitReplies.shouldRetry(TimeoutException(), tries = 1))
        assertFalse("friendship ended", VisitReplies.shouldRetry(failure(Code.PERMISSION_DENIED), tries = 1))
        assertFalse("wrapped", VisitReplies.shouldRetry(RuntimeException(failure(Code.PERMISSION_DENIED)), tries = 1))
        assertFalse("other account", VisitReplies.shouldRetry(IllegalStateException(), tries = 1))
        assertFalse("not forever", VisitReplies.shouldRetry(failure(Code.UNAVAILABLE), tries = 10))
    }

    @Test
    fun `nothing is sent without an account`() {
        val worker = TestListenableWorkerBuilder<VisitReplyWorker>(ApplicationProvider.getApplicationContext<Context>())
            .setInputData(reply.toData()).build()
        assertEquals(ListenableWorker.Result.failure(), runBlocking { worker.doWork() })
    }
}
