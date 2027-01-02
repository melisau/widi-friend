package com.example.visits

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.PetRepository
import com.example.data.answerSoon
import com.example.family.FamilyInbox
import com.example.model.FriendRequest
import com.example.model.PetInteraction
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.Date

/**
 * Lets the server tell this phone about a visit or a friend request at once (server/push.js). [VisitChecks] goes on
 * next to it, for phones without Google Play services and for messages that got lost.
 */
object VisitPush {
    private const val TAG = "VisitPush"
    private const val TIMEOUT_MS = 20_000L
    private const val SIGN_OUT_MS = 3_000L

    /** At every start of the app, so that a phone which the server lost comes back. */
    suspend fun start(context: Context, userId: String) = quietly {
        withTimeout(TIMEOUT_MS) { FirebaseMessaging.getInstance().register().await() }
        remember(context, userId, deviceId())
    }

    /** Before signing out: visits to [userId] are nothing for the next one who uses this phone. */
    suspend fun stop(context: Context, userId: String) = quietly {
        val deviceId = deviceId()
        answerSoon(SIGN_OUT_MS) { repository(context).forgetDevice(userId, deviceId) }
    }

    internal suspend fun remember(context: Context, userId: String, deviceId: String) {
        answerSoon { repository(context).rememberDevice(userId, deviceId) }
    }

    /** What server/push.js has sent, null if it is something else. */
    internal fun visitOf(data: Map<String, String>): PetInteraction? {
        if (data["kind"] != "visit") return null
        return PetInteraction(
            id = data["id"] ?: return null,
            senderUid = data["senderUid"] ?: return null,
            recipientUid = data["recipientUid"] ?: return null,
            senderPetName = data["senderPetName"].orEmpty(),
            senderPetSpecies = data["senderPetSpecies"].orEmpty(),
            senderOwnerLabel = data["senderOwnerLabel"].orEmpty(),
            senderAvatarStyle = data["senderAvatarStyle"],
            senderMood = data["senderMood"],
            type = data["type"].orEmpty(),
            note = data["note"].orEmpty(),
            createdAt = Timestamp(Date(data["createdAt"]?.toLongOrNull() ?: return null))
        )
    }

    /** The friend request to [userId] that server/push.js has sent, null if it is something else. */
    internal fun requestOf(data: Map<String, String>, userId: String): FriendRequest? {
        if (data["kind"] != "friend_request" || data["recipientUid"] != userId) return null
        return FriendRequest(
            fromUid = data["fromUid"] ?: return null,
            petName = data["petName"].orEmpty(),
            petSpecies = data["petSpecies"].orEmpty(),
            ownerLabel = data["ownerLabel"].orEmpty(),
            avatarStyle = data["avatarStyle"],
            createdAt = Timestamp(Date(data["createdAt"]?.toLongOrNull() ?: return null))
        )
    }

    private suspend fun deviceId(): String =
        withTimeout(SIGN_OUT_MS) { FirebaseInstallations.getInstance().id.await() }

    private fun repository(context: Context) =
        PetRepository(FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)))

    /** Without push the visits still come with the regular check. */
    private suspend fun quietly(work: suspend () -> Unit) {
        try {
            work()
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "No answer in time")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Push is not available", e)
        }
    }
}

class VisitPushService : FirebaseMessagingService() {

    /** Shows it with what the message holds: there is no time to ask the server. */
    override fun onMessageReceived(message: RemoteMessage) {
        val userId = Firebase.auth.currentUser?.uid ?: return
        if (FamilyInbox.receive(applicationContext, userId, message.data)) return
        VisitPush.visitOf(message.data)?.let { VisitInbox.announceNewest(applicationContext, userId, listOf(it)) }
        VisitPush.requestOf(message.data, userId)?.let { RequestInbox.announce(applicationContext, userId, listOf(it)) }
    }

    /** This phone has a new id. Runs on a thread of its own. */
    override fun onRegistered(installationId: String) {
        val userId = Firebase.auth.currentUser?.uid ?: return
        runBlocking { VisitPush.remember(applicationContext, userId, installationId) }
    }
}
