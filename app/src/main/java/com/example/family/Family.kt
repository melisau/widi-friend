package com.example.family

import androidx.annotation.Keep
import com.example.data.FriendCard
import com.example.model.AvatarStyle
import com.example.model.FriendRequest
import com.example.model.PetSpecies
import com.example.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/** A family that shares one home. [code] lets relatives ask to come in; one of the members has to open the door. */
@Keep
@IgnoreExtraProperties
data class Family(
    @DocumentId val code: String = "",
    val name: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    /** When somebody last said "I'm fine". Only tells the background check that looking at the members is worth it. */
    val signAt: Timestamp? = null,
    val createdAt: Timestamp? = null
) {
    companion object {
        /** Longer than a friend code, so that one field takes both. */
        const val CODE_LENGTH = 8
        const val MAX_MEMBERS = 20
        const val MAX_NAME = 30
    }
}

/** What the family sees of one member. Mood, weather and birthday stay with approved friends. */
@Keep
@IgnoreExtraProperties
data class FamilyMember(
    val familyCode: String = "",
    val uid: String = "",
    val friendCode: String = "",
    val petName: String = "Luna",
    val petSpecies: String = PetSpecies.GIRL.name,
    val ownerLabel: String = "",
    val avatarStyle: String? = null,
    /** The last "I'm fine". */
    val okAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val speciesEnum: PetSpecies get() = PetSpecies.fromRaw(petSpecies)
    val avatarStyleObj: AvatarStyle get() = AvatarStyle.decode(avatarStyle, speciesEnum)
    val okMillis: Long? get() = okAt?.toDate()?.time

    /** The person, for the friend and the block list. */
    fun asPerson() = FriendCard(uid, friendCode, petName, speciesEnum, ownerLabel, avatarStyle)

    /** Whether [profile] has changed since this card was written. */
    fun isOutdated(profile: UserProfile): Boolean =
        FriendCard.of(profile).asRequest().filterKeys { it in LOOK } !=
            mapOf("petName" to petName, "petSpecies" to petSpecies, "ownerLabel" to ownerLabel, "avatarStyle" to avatarStyle)

    companion object {
        internal val LOOK = setOf("petName", "petSpecies", "ownerLabel", "avatarStyle")
    }
}

/** [members] as far as the server shows them: not those with whom there is a block. */
data class FamilyGroup(
    val family: Family,
    val members: List<FamilyMember>,
    val requests: List<FriendRequest> = emptyList()
) {
    /** At once, without waiting for the server. */
    fun without(blockedUids: Set<String>) = copy(
        members = members.filter { it.uid !in blockedUids },
        requests = requests.filter { it.fromUid !in blockedUids }
    )
}
