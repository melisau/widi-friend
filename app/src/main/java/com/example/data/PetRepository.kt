package com.example.data

import com.example.model.AvatarStyle
import com.example.model.FriendCodeEntry
import com.example.model.FriendLink
import com.example.model.InteractionStatus
import com.example.model.PetInteraction
import com.example.model.PetMood
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class PetRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "Please sign in with Google first." }
        return uid
    }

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
        displayNameHint: String?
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

    suspend fun lookupFriendByCode(rawCode: String): Result<FriendCodeEntry> {
        val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }
        if (code.length != 6) {
            return Result.failure(IllegalArgumentException("Friend code must be 6 letters or numbers."))
        }
        val path = "friendCodes/$code"
        return try {
            val uid = requireUserId()
            val snapshot = db.collection("friendCodes").document(code).get().await()
            if (!snapshot.exists()) {
                return Result.failure(NoSuchElementException("No pet found with code $code."))
            }
            val entry = snapshot.toObject(
                FriendCodeEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(NoSuchElementException("Could not load friend pet."))
            if (entry.ownerUid == uid) {
                return Result.failure(IllegalArgumentException("That's your own friend code! Share it with another phone."))
            }
            Result.success(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun addFriendAndVisit(
        myProfile: UserProfile,
        target: FriendCodeEntry,
        sendVisit: Boolean = true
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (target.ownerUid == uid || target.ownerUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid friend target."))
        }
        val friendRef = db.collection("users").document(uid)
            .collection("friends").document(target.ownerUid)
        return try {
            val friendPayload = mapOf(
                "friendUid" to target.ownerUid,
                "friendCode" to target.code.uppercase().take(6),
                "petName" to sanitizeLabel(target.petName, 24, "Pet"),
                "petSpecies" to PetSpecies.fromRaw(target.petSpecies).name,
                "ownerLabel" to sanitizeLabel(target.ownerLabel, 40, "Friend"),
                "avatarStyle" to (target.avatarStyle ?: AvatarStyle.defaultFor(target.speciesEnum).encode()).take(80),
                "lastAction" to if (sendVisit) ReactionType.VISIT.name else ReactionType.GREETING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            friendRef.set(friendPayload).await()

            if (sendVisit) {
                sendReaction(
                    myProfile = myProfile,
                    recipientUid = target.ownerUid,
                    recipientPetName = target.petName,
                    type = ReactionType.VISIT,
                    note = "${myProfile.petName} knocked on your screen!",
                    senderMood = myProfile.moodEnum
                ).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, friendRef.path)
            Result.failure(e)
        }
    }

    suspend fun addFriendFromInteraction(
        interaction: PetInteraction
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (interaction.senderUid == uid || interaction.senderUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Cannot add yourself."))
        }
        val friendRef = db.collection("users").document(uid)
            .collection("friends").document(interaction.senderUid)
        return try {
            val payload = mapOf(
                "friendUid" to interaction.senderUid,
                "friendCode" to interaction.senderFriendCode.uppercase().take(6),
                "petName" to sanitizeLabel(interaction.senderPetName, 24, "Pet"),
                "petSpecies" to PetSpecies.fromRaw(interaction.senderPetSpecies).name,
                "ownerLabel" to sanitizeLabel(interaction.senderOwnerLabel, 40, "Friend"),
                "avatarStyle" to (interaction.senderAvatarStyle ?: AvatarStyle.defaultFor(interaction.senderSpeciesEnum).encode()).take(80),
                "lastAction" to interaction.typeEnum.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            friendRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, friendRef.path)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(userId: String, friendUid: String): Result<Unit> {
        val path = "users/$userId/friends/$friendUid"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account changed; please retry." }
            db.collection("users").document(uid)
                .collection("friends").document(friendUid)
                .delete().await()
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
            require(recipientUid.isNotBlank() && recipientUid != uid) { "Choose a friend phone first." }
            val cleanNote = note.trim().ifBlank { type.defaultNote }.take(100)
            val payload = mutableMapOf<String, Any>(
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
                "note" to cleanNote,
                "status" to InteractionStatus.SENT.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (senderMood != null) {
                payload["senderMood"] = senderMood.serverName
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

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

    private fun sanitizeLabel(raw: String, maxLen: Int, fallback: String): String {
        val trimmed = raw.trim().take(maxLen)
        return trimmed.ifBlank { fallback }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
