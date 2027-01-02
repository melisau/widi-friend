package com.example.data

import com.example.R
import com.example.family.FamilyRepository
import com.example.model.AvatarStyle
import com.example.model.Birthday
import com.example.model.BlockedUser
import com.example.model.CalendarDay
import com.example.model.DayKind
import com.example.model.FriendCodeEntry
import com.example.model.FriendLink
import com.example.model.FriendRequest
import com.example.model.InteractionStatus
import com.example.model.PetHome
import com.example.model.PetInteraction
import com.example.model.PetMood
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.SharedDays
import com.example.model.UserProfile
import com.example.visits.VisitReply
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await

class PetRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "Please sign in with Google first." }
        return uid
    }

    private fun friendRef(ownerUid: String, friendUid: String) =
        db.collection("users").document(ownerUid).collection("friends").document(friendUid)

    /** Lies in the inbox of [toUid]. */
    private fun requestRef(toUid: String, fromUid: String) =
        db.collection("users").document(toUid).collection("friendRequests").document(fromUid)

    private fun blockRef(ownerUid: String, blockedUid: String) =
        db.collection("users").document(ownerUid).collection("blocks").document(blockedUid)

    private fun deviceRef(ownerUid: String, deviceId: String) =
        db.collection("users").document(ownerUid).collection("devices").document(deviceId)

    /** One record for the two, whoever looks: the uid that comes first in the alphabet leads. */
    private fun sharedDaysRef(uid: String, friendUid: String) =
        db.collection("sharedDays").document(minOf(uid, friendUid)).collection("with").document(maxOf(uid, friendUid))

    private fun homeRef(ownerUid: String) = db.collection("homes").document(ownerUid)

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeFriends(userId: String): Flow<List<FriendLink>> = flow {
        val path = "users/$userId/friends"
        emitAll(
            db.collection("users").document(userId).collection("friends")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FriendLink::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /** Requests from others that wait for an answer of [userId]. */
    fun observeFriendRequests(userId: String): Flow<List<FriendRequest>> =
        db.collection("users").document(userId).collection("friendRequests")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    FriendRequest::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    /** The same once, for when the app is closed. */
    suspend fun friendRequests(userId: String): List<FriendRequest> =
        db.collection("users").document(userId).collection("friendRequests")
            .get(Source.SERVER).await().toObjects(FriendRequest::class.java)

    fun observeBlocked(userId: String): Flow<List<BlockedUser>> =
        db.collection("users").document(userId).collection("blocks")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    BlockedUser::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    /**
     * The home that [friendUid] shares with friends, null if they share none yet. A friendship that
     * was approved a moment ago may not be on the server yet, so a refusal is tried again.
     */
    fun observeHome(friendUid: String): Flow<PetHome?> =
        homeRef(friendUid).snapshots()
            .map { it.toObject(PetHome::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .untilAllowed()

    private fun <T> Flow<T>.untilAllowed(): Flow<T> = retryWhen { error, attempt ->
        if (unwrapFirestoreError(error) == null) return@retryWhen false
        delay((HOME_RETRY_MS shl attempt.coerceAtMost(6).toInt()).coerceAtMost(HOME_RETRY_MAX_MS))
        true
    }

    /** The days that the two share, without any if nobody has set one yet. */
    fun observeSharedDays(userId: String, friendUid: String): Flow<SharedDays> =
        sharedDaysRef(userId, friendUid).snapshots()
            // Without a connection nobody knows whether there are none
            .filter { it.exists() || !it.metadata.isFromCache }
            .map(::sharedDaysOf)
            .untilAllowed()

    /** The same once, for when the app is closed. Null if the two are not friends any more. */
    suspend fun sharedDays(userId: String, friendUid: String): SharedDays? = try {
        sharedDaysOf(sharedDaysRef(userId, friendUid).get(Source.SERVER).await())
    } catch (e: FirebaseFirestoreException) {
        if (!isRefused(e)) throw e
        null
    }

    private fun sharedDaysOf(snapshot: DocumentSnapshot): SharedDays =
        snapshot.toObject(SharedDays::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: SharedDays()

    /** Null takes the day away again, for both. */
    suspend fun setSharedDay(userId: String, friendUid: String, kind: DayKind, day: CalendarDay?): Result<Unit> {
        val path = "sharedDays"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account changed; please retry." }
            val field = when (kind) {
                DayKind.REUNION -> "reunion"
                DayKind.ANNIVERSARY -> "anniversary"
                DayKind.BIRTHDAY -> error("Everybody enters their own birthday.")
            }
            sharedDaysRef(uid, friendUid).set(
                mapOf(field to (day?.encode() ?: FieldValue.delete()), "updatedAt" to FieldValue.serverTimestamp()),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Ends the friendship with [endIt] and forgets the shared days. They go on their own, so that a
     * refusal by rules from before there were any does not keep the friendship alive.
     */
    private suspend fun withoutSharedDays(uid: String, friendUid: String, endIt: suspend () -> Unit) {
        val days = sharedDaysRef(uid, friendUid).delete()
        endIt()
        try {
            days.await()
        } catch (e: FirebaseFirestoreException) {
            if (!isRefused(e)) throw e
        }
    }

    /** Once, for the check in the background; fails with a refusal if [friendUid] is no friend any more. */
    suspend fun homeOf(friendUid: String): PetHome? =
        homeRef(friendUid).get(Source.SERVER).await()
            .toObject(PetHome::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

    /** Shows [home] to approved friends. */
    suspend fun shareHome(userId: String, home: PetHome): Result<Unit> {
        val path = "homes/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account changed; please retry." }
            try {
                homeRef(uid).set(OwnHome.asDocument(home)).await()
            } catch (e: FirebaseFirestoreException) {
                // Rules from before the local time refuse the whole home
                if (!isRefused(e) || home.utcOffset == null) throw e
                homeRef(uid).set(OwnHome.asDocument(home.copy(utcOffset = null))).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /** From now on the server tells the phone [deviceId] about visits to [userId]. */
    suspend fun rememberDevice(userId: String, deviceId: String): Result<Unit> =
        changeDevice(userId, deviceId) { it.set(mapOf("updatedAt" to FieldValue.serverTimestamp())) }

    suspend fun forgetDevice(userId: String, deviceId: String): Result<Unit> =
        changeDevice(userId, deviceId) { it.delete() }

    private suspend fun changeDevice(
        userId: String,
        deviceId: String,
        change: (DocumentReference) -> Task<Void>
    ): Result<Unit> = try {
        check(requireUserId() == userId) { "Account changed; please retry." }
        change(deviceRef(userId, deviceId)).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/devices")
        Result.failure(e)
    }

    /** Whether a saved friend has saved me too, or at least has a request of mine. */
    suspend fun friendStatus(userId: String, friendUid: String): FriendStatus = try {
        val theySaved = friendRef(friendUid, userId).get().await().exists()
        Friendship.statusOf(
            theySaved = theySaved,
            iAsked = !theySaved && requestRef(friendUid, userId).get().await().exists()
        )
    } catch (e: FirebaseFirestoreException) {
        FriendStatus.UNKNOWN
    }

    fun observeInteractions(userId: String): Flow<List<PetInteraction>> = flow {
        val path = "interactions"
        emitAll(
            db.collection("interactions")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PetInteraction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayNameHint: String?,
        /** Before a new profile is written. */
        onNew: (userId: String) -> Unit = {}
    ): Result<UserProfile> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            currentPath = userRef.path
            val existing = userRef.get().await()
            if (existing.exists()) {
                val profile = existing.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (profile != null) return Result.success(profile)
            } else if (existing.metadata.isFromCache) {
                // Only the server knows whether there is none; a new one would replace it
                throw FirebaseFirestoreException("Profile unknown while offline", FirebaseFirestoreException.Code.UNAVAILABLE)
            }

            val cleanDisplay = sanitizeLabel(displayNameHint ?: "Friend", 40, "Friend")
            val species = PetSpecies.GIRL
            val defaultAvatarStyle = AvatarStyle.defaultFor(species).encode()
            val friendCode = generateUniqueFriendCode()

            val profilePayload = mapOf(
                "userId" to uid,
                "displayName" to cleanDisplay,
                "petName" to species.defaultName,
                "petSpecies" to species.name,
                "petMood" to PetMood.HAPPY.name,
                "friendCode" to friendCode,
                "avatarStyle" to defaultAvatarStyle,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val codePayload = mapOf(
                "ownerUid" to uid,
                "petName" to species.defaultName,
                "petSpecies" to species.name,
                "ownerLabel" to cleanDisplay,
                "avatarStyle" to defaultAvatarStyle,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            onNew(uid)
            val batch = db.batch()
            batch.set(userRef, profilePayload)
            batch.set(db.collection("friendCodes").document(friendCode), codePayload)
            batch.commit().await()

            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = cleanDisplay,
                    petName = species.defaultName,
                    petSpecies = species.name,
                    petMood = PetMood.HAPPY.name,
                    friendCode = friendCode,
                    avatarStyle = defaultAvatarStyle
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun updatePetProfile(
        profile: UserProfile,
        newDisplayName: String,
        newPetName: String,
        newSpecies: PetSpecies,
        newAvatarStyle: AvatarStyle
    ): Result<Unit> {
        val cleanDisplay = sanitizeLabel(newDisplayName, 40, "Friend")
        val cleanPetName = sanitizeLabel(newPetName, 24, newSpecies.defaultName)
        val encodedStyle = newAvatarStyle.encode().take(80)
        var path = "users/${profile.userId}"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId) { "Account changed; please retry." }
            val userRef = db.collection("users").document(uid)
            val codeRef = db.collection("friendCodes").document(profile.friendCode)
            path = userRef.path

            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "displayName" to cleanDisplay,
                    "petName" to cleanPetName,
                    "petSpecies" to newSpecies.name,
                    "avatarStyle" to encodedStyle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                codeRef,
                mapOf(
                    "petName" to cleanPetName,
                    "petSpecies" to newSpecies.name,
                    "ownerLabel" to cleanDisplay,
                    "avatarStyle" to encodedStyle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Remembers the reaction. The mood stays what the user chose for the day. */
    suspend fun recordLocalReaction(
        userId: String,
        reactionType: ReactionType,
        visitorName: String?,
        visitorSpecies: PetSpecies?,
        note: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account changed; please retry." }
            val updates = mutableMapOf<String, Any>(
                "lastReactionType" to reactionType.name,
                "lastReactionNote" to note.take(100),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!visitorName.isNullOrBlank()) {
                updates["lastVisitorName"] = visitorName.take(40)
            }
            if (visitorSpecies != null) {
                updates["lastVisitorSpecies"] = visitorSpecies.name
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMood(
        userId: String,
        mood: PetMood
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account changed; please retry." }
            db.collection("users").document(uid).update(
                mapOf(
                    "petMood" to mood.serverName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Null takes it away again. */
    suspend fun updateBirthday(
        userId: String,
        birthday: Birthday?
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account changed; please retry." }
            db.collection("users").document(uid).update(
                mapOf(
                    "birthday" to (birthday?.encode() ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun lookupFriendByCode(rawCode: String): Result<FriendCodeEntry> {
        val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }
        if (code.length != 6) {
            return Result.failure(FriendCodeException(R.string.code_invalid))
        }
        val path = "friendCodes/$code"
        return try {
            val uid = requireUserId()
            val snapshot = db.collection("friendCodes").document(code).get().await()
            if (!snapshot.exists()) {
                return Result.failure(FriendCodeException(R.string.code_unknown, code))
            }
            val entry = snapshot.toObject(
                FriendCodeEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(FriendCodeException(R.string.code_unreadable))
            if (entry.ownerUid == uid) {
                return Result.failure(FriendCodeException(R.string.code_own))
            }
            Result.success(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Asks [target] to be friends. If they asked first, or had saved me before requests existed,
     * the friendship is complete at once.
     */
    suspend fun requestFriend(
        myProfile: UserProfile,
        target: FriendCard
    ): Result<FriendRequestOutcome> {
        var path = "users/${target.uid}/friendRequests"
        return try {
            val uid = requireUserId()
            check(uid == myProfile.userId) { "Account changed; please retry." }
            require(target.uid.isNotBlank() && target.uid != uid) { "Invalid friend target." }
            path = requestRef(target.uid, uid).path

            val theyAsked = requestRef(uid, target.uid).get().await().exists()
            val outcome = Friendship.outcomeOfAsking(
                iSaved = friendRef(uid, target.uid).get().await().exists(),
                theySaved = friendRef(target.uid, uid).get().await().exists(),
                theyAsked = theyAsked,
                iBlocked = blockRef(uid, target.uid).get().await().exists()
            )
            when (outcome) {
                FriendRequestOutcome.SENT ->
                    requestRef(target.uid, uid).set(FriendCard.of(myProfile).asRequest()).await()
                FriendRequestOutcome.CONNECTED ->
                    if (theyAsked) connect(uid, myProfile, target)
                    else friendRef(uid, target.uid).set(target.asFriend()).await()
                FriendRequestOutcome.ALREADY_FRIENDS, FriendRequestOutcome.BLOCKED_BY_ME -> Unit
            }
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(myProfile: UserProfile, request: FriendRequest): Result<Unit> {
        val path = "users/${myProfile.userId}/friendRequests/${request.fromUid}"
        return try {
            val uid = requireUserId()
            check(uid == myProfile.userId) { "Account changed; please retry." }
            connect(uid, myProfile, FriendCard.of(request))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /** Saves the friendship on both sides and uses the request up, all or nothing. */
    private suspend fun connect(uid: String, myProfile: UserProfile, friend: FriendCard) {
        db.batch()
            .set(friendRef(uid, friend.uid), friend.asFriend())
            .set(friendRef(friend.uid, uid), FriendCard.of(myProfile).asFriend())
            .delete(requestRef(uid, friend.uid))
            .delete(requestRef(friend.uid, uid))
            .commit().await()
    }

    suspend fun declineFriendRequest(userId: String, fromUid: String): Result<Unit> {
        val path = "users/$userId/friendRequests/$fromUid"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account changed; please retry." }
            requestRef(uid, fromUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /** Ends the friendship on both sides. */
    suspend fun removeFriend(userId: String, friendUid: String): Result<Unit> {
        val path = "users/$userId/friends/$friendUid"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account changed; please retry." }
            withoutSharedDays(uid, friendUid) {
                db.batch()
                    .delete(friendRef(uid, friendUid))
                    .delete(friendRef(friendUid, uid))
                    .delete(requestRef(friendUid, uid))
                    .commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /** Ends the friendship, drops open requests and keeps new requests and visits out. */
    suspend fun blockUser(userId: String, person: FriendCard): Result<Unit> {
        val path = "users/$userId/blocks/${person.uid}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account changed; please retry." }
            withoutSharedDays(uid, person.uid) {
                db.batch()
                    .set(blockRef(uid, person.uid), person.asBlock())
                    .delete(friendRef(uid, person.uid))
                    .delete(friendRef(person.uid, uid))
                    .delete(requestRef(uid, person.uid))
                    .delete(requestRef(person.uid, uid))
                    .commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(userId: String, blockedUid: String): Result<Unit> {
        val path = "users/$userId/blocks/$blockedUid"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account changed; please retry." }
            blockRef(uid, blockedUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun sendReaction(
        myProfile: UserProfile,
        recipientUid: String,
        recipientPetName: String,
        type: ReactionType,
        note: String,
        senderMood: PetMood? = null
    ): Result<Unit> {
        val docRef = db.collection("interactions").document()
        return try {
            val uid = requireUserId()
            val payload = interactionDocument(uid, myProfile, recipientUid, recipientPetName, type, note, senderMood)
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    private fun interactionDocument(
        uid: String,
        myProfile: UserProfile,
        recipientUid: String,
        recipientPetName: String,
        type: ReactionType,
        note: String,
        senderMood: PetMood?
    ): Map<String, Any> {
        require(recipientUid.isNotBlank() && recipientUid != uid) { "Choose a friend phone first." }
        val document = mutableMapOf<String, Any>(
            "senderUid" to uid,
            "recipientUid" to recipientUid,
            "participantUids" to listOf(uid, recipientUid),
            "senderPetName" to sanitizeLabel(myProfile.petName, 24, "Pet"),
            "senderPetSpecies" to myProfile.speciesEnum.name,
            "senderOwnerLabel" to sanitizeLabel(myProfile.displayName, 40, "Friend"),
            "senderFriendCode" to myProfile.friendCode.uppercase().take(6),
            "senderAvatarStyle" to myProfile.avatarStyleObj.encode().take(80),
            "recipientPetName" to sanitizeLabel(recipientPetName, 24, "Pet"),
            "type" to type.name,
            "note" to note.trim().ifBlank { type.defaultNote }.take(100),
            "status" to InteractionStatus.SENT.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (senderMood != null) document["senderMood"] = senderMood.serverName
        return document
    }

    /**
     * Answers a visit from the widget. Safe to call again with the same [VisitReply.id] when nobody
     * knows whether the last try arrived: the friend gets it once. Nothing waits in the offline
     * queue of Firestore, because the caller tries again itself.
     */
    suspend fun sendVisitReply(reply: VisitReply): Result<Unit> {
        val interactions = db.collection("interactions")
        val docRef = interactions.document(reply.id)
        return try {
            val uid = requireUserId()
            check(uid == reply.ownUid) { "Account changed; please retry." }
            val profile = db.collection("users").document(uid).get(Source.SERVER).await()
                .toObject(UserProfile::class.java)
            checkNotNull(profile) { "No profile yet." }
            val document = interactionDocument(
                uid, profile, reply.friendUid, reply.friendPetName, reply.type, reply.type.defaultNote, profile.moodEnum
            )
            try {
                db.runTransaction { it.set(docRef, document) }.await()
            } catch (e: Exception) {
                // The rules let nobody write it twice, so a refusal may mean that it is there already
                if (!isRefused(e) || !canRead(docRef)) throw e
            }
            answered(interactions.document(reply.visitId))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    /** The friend sees that their visit was answered. It may have been answered or deleted before. */
    private suspend fun answered(visitRef: DocumentReference) {
        val visit = try {
            visitRef.get(Source.SERVER).await().toObject(PetInteraction::class.java) ?: return
        } catch (e: FirebaseFirestoreException) {
            if (isRefused(e)) return
            throw e
        }
        markInteractionStatus(visit, InteractionStatus.REPLIED).onFailure { if (!isRefused(it)) throw it }
    }

    /** The rules refuse to read an interaction that does not exist. */
    private suspend fun canRead(ref: DocumentReference): Boolean = try {
        ref.get(Source.SERVER).await().exists()
    } catch (e: FirebaseFirestoreException) {
        if (!isRefused(e)) throw e
        false
    }

    internal fun isRefused(error: Throwable) =
        unwrapFirestoreError(error)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED

    /** Asks the server only for visits that are still unseen, so a check costs next to nothing. */
    suspend fun unseenVisits(userId: String): List<PetInteraction> {
        val mine = db.collection("interactions").whereArrayContains("participantUids", userId)
        val unseen = mine
            .whereEqualTo("recipientUid", userId)
            .whereEqualTo("status", InteractionStatus.SENT.name)
        val found = try {
            unseen.get(Source.SERVER).await()
        } catch (e: FirebaseFirestoreException) {
            // Only if the database wants an index for it: the same query as in the app
            if (e.code != FirebaseFirestoreException.Code.FAILED_PRECONDITION) throw e
            mine.get(Source.SERVER).await()
        }
        return found.toObjects(PetInteraction::class.java)
    }

    suspend fun markInteractionStatus(
        interaction: PetInteraction,
        newStatus: InteractionStatus
    ): Result<Unit> {
        if (interaction.id.isBlank()) return Result.success(Unit)
        if (interaction.statusEnum == InteractionStatus.REPLIED) return Result.success(Unit)
        val path = "interactions/${interaction.id}"
        return try {
            val uid = requireUserId()
            if (interaction.recipientUid != uid) return Result.success(Unit)
            db.collection("interactions").document(interaction.id)
                .update(
                    mapOf(
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Deletes everything about [profile] on the server, also what lies with other people: friendships,
     * requests to [asked] and all visits. First the family group, with the requests to [askedFamilies]. The profile goes last, so that a try that was cut short can
     * be repeated.
     */
    suspend fun deleteAllData(profile: UserProfile, asked: Set<String>, askedFamilies: Set<String>): Result<Unit> {
        val path = "users/${profile.userId}"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId) { "Account changed; please retry." }
            FamilyRepository(db, auth).forget(uid, askedFamilies)
            val userRef = db.collection("users").document(uid)
            suspend fun own(collection: String) =
                userRef.collection(collection).get(Source.SERVER).await().documents.map { it.reference }

            val friends = own("friends")
            // Before the friendships: another try finds them through these
            try {
                delete(friends.map { sharedDaysRef(uid, it.id) })
            } catch (e: FirebaseFirestoreException) {
                // Rules from before there were shared days: then none could be saved either
                if (!isRefused(e)) throw e
            }
            delete(
                listOf(homeRef(uid)) + friends + own("friendRequests") + own("blocks") +
                    friends.map { friendRef(it.id, uid) } +
                    (friends.map { it.id } + asked).distinct().map { requestRef(it, uid) }
            )
            // Nobody can send one any more
            delete(
                db.collection("interactions").whereArrayContains("participantUids", uid)
                    .get(Source.SERVER).await().documents.map { it.reference }
            )
            val code = db.collection("friendCodes").document(profile.friendCode).get(Source.SERVER).await()
            val devices = try {
                own("devices")
            } catch (e: FirebaseFirestoreException) {
                // Rules from before there were devices: then none could be saved either
                if (!isRefused(e)) throw e
                emptyList()
            }
            delete(devices + listOfNotNull(code.reference.takeIf { code.getString("ownerUid") == uid }, userRef))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /** One batch takes 500 at most. */
    private suspend fun delete(documents: List<DocumentReference>) = documents.chunked(400).forEach { some ->
        db.batch().also { batch -> some.forEach(batch::delete) }.commit().await()
    }

    private suspend fun generateUniqueFriendCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        repeat(8) {
            val candidate = buildString(6) {
                repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
            }
            val exists = db.collection("friendCodes").document(candidate).get().await().exists()
            if (!exists) return candidate
        }
        return buildString(6) {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val HOME_RETRY_MS = 5_000L
        const val HOME_RETRY_MAX_MS = 5 * 60_000L
    }
}
