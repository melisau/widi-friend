package com.example.data

import com.example.model.FriendCodeEntry
import com.example.model.PetInteraction
import com.example.model.PetSpecies
import com.example.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FriendshipTest {

    private fun ask(iSaved: Boolean = false, theySaved: Boolean = false, theyAsked: Boolean = false, iBlocked: Boolean = false) =
        Friendship.outcomeOfAsking(iSaved, theySaved, theyAsked, iBlocked)

    @Test
    fun `adding a stranger only sends a request`() {
        assertEquals(FriendRequestOutcome.SENT, ask())
    }

    @Test
    fun `two requests that cross make a friendship`() {
        assertEquals(FriendRequestOutcome.CONNECTED, ask(theyAsked = true))
    }

    @Test
    fun `an old one-sided record asks for approval, or is completed by adding back`() {
        assertEquals(FriendRequestOutcome.SENT, ask(iSaved = true))
        assertEquals(FriendRequestOutcome.CONNECTED, ask(theySaved = true))
    }

    @Test
    fun `friends on both sides stay as they are`() {
        assertEquals(FriendRequestOutcome.ALREADY_FRIENDS, ask(iSaved = true, theySaved = true))
    }

    @Test
    fun `someone I blocked has to be unblocked first`() {
        assertEquals(FriendRequestOutcome.BLOCKED_BY_ME, ask(iBlocked = true, theyAsked = true, theySaved = true))
    }

    @Test
    fun `only friends known to be one-sided need approval`() {
        assertEquals(FriendStatus.MUTUAL, Friendship.statusOf(theySaved = true, iAsked = false))
        assertEquals(FriendStatus.REQUEST_SENT, Friendship.statusOf(theySaved = false, iAsked = true))
        assertEquals(FriendStatus.ONE_SIDED, Friendship.statusOf(theySaved = false, iAsked = false))
        assertTrue(FriendStatus.ONE_SIDED.needsApproval)
        assertTrue(FriendStatus.REQUEST_SENT.needsApproval)
        assertFalse(FriendStatus.MUTUAL.needsApproval)
        assertFalse(FriendStatus.UNKNOWN.needsApproval)
    }

    /** The same field names as in firestore.rules, which refuses anything missing or extra. */
    @Test
    fun `records carry exactly the fields that the rules allow`() {
        val card = FriendCard.of(FriendCodeEntry(code = "bob456", ownerUid = "bob", petName = " Leo ", petSpecies = "BOY", ownerLabel = ""))
        val look = setOf("petName", "petSpecies", "ownerLabel", "avatarStyle", "createdAt")

        assertEquals(look + setOf("friendUid", "friendCode", "lastAction", "updatedAt"), card.asFriend().keys)
        assertEquals(look + setOf("fromUid", "friendCode", "updatedAt"), card.asRequest().keys)
        assertEquals(look + "blockedUid", card.asBlock().keys)

        val friend = card.asFriend()
        assertEquals("bob", friend["friendUid"])
        assertEquals("BOB456", friend["friendCode"])
        assertEquals("Leo", friend["petName"])
        assertEquals("Friend", friend["ownerLabel"])
        assertEquals("BOY", friend["petSpecies"])
    }

    @Test
    fun `a card can come from my profile or from a visitor`() {
        val mine = FriendCard.of(UserProfile(userId = "me", friendCode = "PAW123", petName = "Luna", displayName = "Alice"))
        assertEquals("me", mine.asRequest()["fromUid"])
        assertEquals("Alice", mine.asRequest()["ownerLabel"])

        val visitor = FriendCard.ofSender(PetInteraction(senderUid = "bob", senderFriendCode = "BOB456", senderPetName = "Leo", senderPetSpecies = "BOY"))
        assertEquals("bob", visitor.uid)
        assertEquals(PetSpecies.BOY, visitor.species)
    }
}
