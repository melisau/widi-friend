package com.example.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.model.FriendLink
import com.example.model.PetHome
import com.example.model.PetInteraction
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.ui.StageAnimationEvent
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h1200dp")
class FriendHomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val leo = FriendLink(friendUid = "leo", friendCode = "LEO456", petName = "Leo", petSpecies = "BOY", ownerLabel = "Bob")
    private var home by mutableStateOf<PetHome?>(null)
    private var event by mutableStateOf<StageAnimationEvent?>(null)

    private val myVisit = StageAnimationEvent(
        id = 1, type = ReactionType.HUG, displaySpecies = PetSpecies.GIRL, displayPetName = "Luna", note = "Hug!",
        companionSpecies = PetSpecies.BOY, companionName = "Leo", isDualScene = true, hostUid = "leo"
    )

    /** The stage never rests, so the clock is moved by hand. */
    @Before
    fun stopClock() {
        compose.mainClock.autoAdvance = false
    }

    private fun show() {
        compose.setContent {
            FriendHomeScreen(
                friend = leo.lookingLike(home),
                home = home,
                activeEvent = event,
                onBack = { calls += "back" },
                onSend = { calls += "send $it" },
                onOpenVisitPicker = { calls += "note" },
                onDismissEvent = { calls += "dismiss" },
                onReplyVisitor = { calls += "reply $it" }
            )
        }
        step()
    }

    private fun step() = compose.mainClock.advanceTimeBy(100)

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        step()
    }

    @Test
    fun `shows the friend's character and mood, and follows changes`() {
        home = PetHome(petName = "Leon", petSpecies = "BOY", mood = "WORKING", weatherEffect = "RAIN", updatedAt = Timestamp(Date()))
        show()
        compose.onNodeWithText("Leon's home").assertIsDisplayed()
        compose.onNodeWithText("Working").assertIsDisplayed()
        compose.onNodeWithText("Updated just now").assertIsDisplayed()

        home = home!!.copy(mood = "SLEEPY", weatherEffect = "MOON")
        step()
        compose.onNodeWithText("Sleepy").assertIsDisplayed()
    }

    @Test
    fun `a friend who shares nothing yet is shown as last known`() {
        show()
        compose.onNodeWithText("Leo's home").assertIsDisplayed()
        compose.onNodeWithText("Last known look. It goes live once your friend uses the new version.").assertIsDisplayed()
    }

    @Test
    fun `sends with one tap, a double tap sends once`() {
        show()
        click("home_send_hug")
        click("home_send_hug")
        assertEquals(listOf("send HUG"), calls)
        compose.onNodeWithTag("friend_home_note_button").performScrollTo()
        click("friend_home_note_button")
        click("friend_home_back")
        assertEquals(listOf("send HUG", "note", "back"), calls)
    }

    @Test
    fun `both characters are on the stage during a visit`() {
        show()
        event = myVisit
        step()
        compose.onNodeWithText("Luna & Leo").assertIsDisplayed()
    }

    @Test
    fun `what the friend sends back can be answered here`() {
        show()
        event = myVisit.copy(
            id = 2, isVisitor = true, displayPetName = "Leo", companionName = "Luna", hostUid = null,
            incomingInteraction = PetInteraction(id = "x", senderUid = "leo")
        )
        step()
        click("reply_visitor_kiss_button")
        assertEquals(listOf("reply KISS"), calls)
    }

    @Test
    fun `only events between the two belong to the home`() {
        val fromMia = myVisit.copy(isVisitor = true, hostUid = null, incomingInteraction = PetInteraction(senderUid = "mia"))
        assertTrue(myVisit.isWith("leo"))
        assertFalse(myVisit.isWith("mia"))
        assertTrue(fromMia.isWith("mia"))
        assertFalse(fromMia.isWith("leo"))
        assertFalse(myVisit.copy(hostUid = null).isWith("leo"))
    }

    @Test
    @Config(qualifiers = "tr-w400dp-h1200dp")
    fun `the new texts are there in Turkish`() {
        home = PetHome(petName = "Leo", updatedAt = Timestamp(Date()))
        show()
        compose.onNodeWithText("Leo evinde").assertIsDisplayed()
        compose.onNodeWithText("Az önce güncellendi").assertIsDisplayed()
        compose.onNodeWithText("Birlikte bir şey yapın").assertIsDisplayed()
    }
}
