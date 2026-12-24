package com.example.visits

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.data.PetRepository
import com.example.model.ReactionType
import com.example.widget.PawsyWidgetState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** What the account [ownUid] answers to the visit [visitId]. [id] is the same for every try to send it. */
data class VisitReply(
    val visitId: String,
    val friendUid: String,
    val friendPetName: String,
    val ownUid: String,
    val type: ReactionType,
    val id: String = UUID.randomUUID().toString()
) {
    fun toData(): Data = workDataOf(
        "visitId" to visitId, "friendUid" to friendUid, "friendPetName" to friendPetName,
        "ownUid" to ownUid, "type" to type.name, "id" to id
    )

    companion object {
        fun from(data: Data): VisitReply? {
            return VisitReply(
                visitId = data.getString("visitId") ?: return null,
                friendUid = data.getString("friendUid") ?: return null,
                friendPetName = data.getString("friendPetName").orEmpty(),
                ownUid = data.getString("ownUid") ?: return null,
                type = ReactionType.entries.firstOrNull { it.name == data.getString("type") } ?: return null,
                id = data.getString("id") ?: return null
            )
        }
    }
}

/** Sends the buttons of the widget to the friend whose character is visiting. */
object VisitReplies {
    /** Taps that follow each other this quickly are one answer: the last one. */
    const val SETTLE_MS = 3_000L
    private const val BACKOFF_SECONDS = 30L
    private const val MAX_TRIES = 10

    internal fun workName(friendUid: String) = "visit_reply_$friendUid"

    /** Null if the button [mode] stays on this phone, as it always does without a visitor. */
    fun of(widget: PawsyWidgetState.WidgetSnapshot, mode: String): VisitReply? {
        val visitor = widget.visitor?.takeIf { widget.isVisit } ?: return null
        val type = when (mode) {
            PawsyWidgetState.MODE_WAVE -> ReactionType.GREETING
            PawsyWidgetState.MODE_KISS -> ReactionType.KISS
            PawsyWidgetState.MODE_KNOCK -> ReactionType.VISIT
            PawsyWidgetState.MODE_ANGRY -> ReactionType.ANGRY
            else -> return null
        }
        return VisitReply(visitor.visitId, visitor.uid, visitor.petName, visitor.ownUid, type)
    }

    /** Waits for the internet, also after the app was closed or the phone restarted. */
    fun send(context: Context, reply: VisitReply) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName(reply.friendUid),
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<VisitReplyWorker>()
                .setInputData(reply.toData())
                .setInitialDelay(SETTLE_MS, TimeUnit.MILLISECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                .build()
        )
    }

    /** False if the friendship has ended, the account has changed or the answer can never be accepted. */
    internal fun shouldRetry(error: Throwable, tries: Int): Boolean {
        if (tries >= MAX_TRIES) return false
        val firestore = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        return when (firestore?.code) {
            Code.PERMISSION_DENIED, Code.INVALID_ARGUMENT, Code.NOT_FOUND, Code.FAILED_PRECONDITION -> false
            null -> error !is IllegalStateException && error !is IllegalArgumentException
            else -> true
        }
    }
}

class VisitReplyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val reply = VisitReply.from(inputData) ?: return Result.failure()
        val error = try {
            // Somebody else may use the app on this phone by now
            if (Firebase.auth.currentUser?.uid != reply.ownUid) return Result.failure()
            val db = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
            withTimeout(TIMEOUT_MS) { PetRepository(db).sendVisitReply(reply) }.exceptionOrNull() ?: return Result.success()
        } catch (e: TimeoutCancellationException) {
            TimeoutException("Sending took too long")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e
        }
        Log.w("VisitReply", "Could not answer the visit", error)
        return if (VisitReplies.shouldRetry(error, runAttemptCount + 1)) Result.retry() else Result.failure()
    }

    private companion object {
        const val TIMEOUT_MS = 45_000L
    }
}
