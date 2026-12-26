package com.example.data

import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.withTimeoutOrNull

/** The change waits on this phone. Firestore sends it by itself once there is a connection. */
class NotYetSaved : Exception("Waiting for a connection")

private const val ANSWER_TIMEOUT_MS = 8_000L

/**
 * For a [change] that Firestore keeps when the phone is offline: it would wait without an end for the
 * server, so after a moment this gives [NotYetSaved] instead.
 */
suspend fun <T> answerSoon(timeoutMs: Long = ANSWER_TIMEOUT_MS, change: suspend () -> Result<T>): Result<T> =
    withTimeoutOrNull(timeoutMs) { change() } ?: Result.failure(NotYetSaved())

/** For a [question] that has to reach the server first: without an answer it counts as offline. */
suspend fun <T> answerNow(timeoutMs: Long = ANSWER_TIMEOUT_MS, question: suspend () -> Result<T>): Result<T> =
    withTimeoutOrNull(timeoutMs) { question() } ?: Result.failure(
        FirebaseFirestoreException("No answer in time", FirebaseFirestoreException.Code.UNAVAILABLE)
    )

/** Arrived, or certain to be sent later. */
val Result<*>.isOnItsWay: Boolean get() = isSuccess || exceptionOrNull() is NotYetSaved
