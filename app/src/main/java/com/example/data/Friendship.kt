package com.example.data

import androidx.annotation.StringRes
import com.example.model.AvatarStyle
import com.example.model.FriendCodeEntry
import com.example.model.FriendLink
import com.example.model.FriendRequest
import com.example.model.PetInteraction
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.UserProfile
import com.google.firebase.firestore.FieldValue

/** What came of asking somebody to be friends. */
enum class FriendRequestOutcome { SENT, CONNECTED, ALREADY_FRIENDS, BLOCKED_BY_ME }

/** Why a friend code leads to nobody, in words for the user. */
class FriendCodeException(@StringRes val messageRes: Int, vararg val args: Any) : Exception()

/** Where a saved friend stands. Older versions saved friends on one side only. */
enum class FriendStatus {
    MUTUAL,
    ONE_SIDED,
    REQUEST_SENT,

    /** Could not be checked, for example offline. Shown like a normal friend; the server decides. */
    UNKNOWN;

    val needsApproval: Boolean get() = this == ONE_SIDED || this == REQUEST_SENT
}

object Friendship {
    /**
     * [iSaved] and [theySaved] tell who has the other one as a friend already,
     * [theyAsked] whether a request of theirs is waiting for me.
     */
    fun outcomeOfAsking(
        iSaved: Boolean,
        theySaved: Boolean,
        theyAsked: Boolean,
        iBlocked: Boolean
    ): FriendRequestOutcome = when {
        iBlocked -> FriendRequestOutcome.BLOCKED_BY_ME
        iSaved && theySaved -> FriendRequestOutcome.ALREADY_FRIENDS
        theySaved || theyAsked -> FriendRequestOutcome.CONNECTED
        else -> FriendRequestOutcome.SENT
    }

    fun statusOf(theySaved: Boolean, iAsked: Boolean): FriendStatus = when {
        theySaved -> FriendStatus.MUTUAL
        iAsked -> FriendStatus.REQUEST_SENT
        else -> FriendStatus.ONE_SIDED
    }
}

/** How a person appears in the friend list, a request or the block list of somebody else. */
data class FriendCard(
    val uid: String,
    val friendCode: String,
    val petName: String,
    val species: PetSpecies,
    val ownerLabel: String,
    val avatarStyle: String?
) {
    private fun look(): Map<String, Any> = mapOf(
        "petName" to sanitizeLabel(petName, 24, "Pet"),
        "petSpecies" to species.name,
        "ownerLabel" to sanitizeLabel(ownerLabel, 40, "Friend"),
        "avatarStyle" to (avatarStyle ?: AvatarStyle.defaultFor(species).encode()).take(80),
        "createdAt" to FieldValue.serverTimestamp()
    )

    private fun lookWithCode(): Map<String, Any> = look() + mapOf(
        "friendCode" to friendCode.uppercase().take(6),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun asFriend(): Map<String, Any> =
        lookWithCode() + mapOf("friendUid" to uid, "lastAction" to ReactionType.GREETING.name)

    fun asRequest(): Map<String, Any> = lookWithCode() + mapOf("fromUid" to uid)

    fun asBlock(): Map<String, Any> = look() + mapOf("blockedUid" to uid)

    companion object {
        fun of(profile: UserProfile) = FriendCard(
            profile.userId, profile.friendCode, profile.petName,
            profile.speciesEnum, profile.displayName, profile.avatarStyleObj.encode()
        )

        fun of(entry: FriendCodeEntry) = FriendCard(
            entry.ownerUid, entry.code, entry.petName, entry.speciesEnum, entry.ownerLabel, entry.avatarStyle
        )

        fun of(friend: FriendLink) = FriendCard(
            friend.friendUid, friend.friendCode, friend.petName,
            friend.speciesEnum, friend.ownerLabel, friend.avatarStyle
        )

        fun of(request: FriendRequest) = FriendCard(
            request.fromUid, request.friendCode, request.petName,
            request.speciesEnum, request.ownerLabel, request.avatarStyle
        )

        fun ofSender(visit: PetInteraction) = FriendCard(
            visit.senderUid, visit.senderFriendCode, visit.senderPetName,
            visit.senderSpeciesEnum, visit.senderOwnerLabel, visit.senderAvatarStyle
        )
    }
}

internal fun sanitizeLabel(raw: String, maxLen: Int, fallback: String): String =
    raw.trim().take(maxLen).ifBlank { fallback }
