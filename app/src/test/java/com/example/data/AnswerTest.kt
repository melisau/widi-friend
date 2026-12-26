package com.example.data

import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AnswerTest {

    @Test
    fun `an answer in time is passed on`() = runTest {
        assertEquals(Result.success(1), answerSoon { Result.success(1) })
        val refused = IllegalStateException()
        assertEquals(refused, answerSoon<Unit> { Result.failure(refused) }.exceptionOrNull())
        assertFalse(answerSoon<Unit> { Result.failure(refused) }.isOnItsWay)
    }

    @Test
    fun `without a connection a change counts as on its way after a moment`() = runTest {
        val result = answerSoon<Unit> { awaitCancellation() }
        assertTrue(result.exceptionOrNull() is NotYetSaved)
        assertTrue(result.isOnItsWay)
        assertEquals(8_000L, testScheduler.currentTime)
    }

    @Test
    fun `without a connection a question fails and is not on its way`() = runTest {
        val result = answerNow<Unit> { awaitCancellation() }
        assertEquals(
            FirebaseFirestoreException.Code.UNAVAILABLE,
            (result.exceptionOrNull() as FirebaseFirestoreException).code
        )
        assertFalse(result.isOnItsWay)
    }
}
