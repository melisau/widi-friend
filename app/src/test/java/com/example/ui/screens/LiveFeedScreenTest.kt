package com.example.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.model.PetInteraction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h1600dp")
class LiveFeedScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private fun visit(id: String, status: String, from: String = "me", to: String = "leo") =
        PetInteraction(id = id, senderUid = from, recipientUid = to, status = status)

    private fun show(vararg visits: PetInteraction) = compose.setContent {
        LiveFeedScreen(currentUserId = "me", interactions = visits.toList(), onReply = { _, _ -> })
    }

    @Test
    fun `the sender sees whether a visit was seen or answered`() {
        show(visit("a", "SENT"), visit("b", "SEEN"), visit("c", "REPLIED"))
        listOf("Sent", "Seen", "Replied").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun `a received visit has no such line`() {
        show(visit("a", "SEEN", from = "leo", to = "me"))
        compose.onNodeWithTag("interaction_card_a").assertIsDisplayed()
        compose.onNodeWithTag("visit_status_a").assertDoesNotExist()
    }

    @Test
    fun `only a received visit can be answered`() {
        show(visit("a", "SEEN", from = "leo", to = "me"), visit("b", "SENT"))
        compose.onNodeWithTag("reply_kiss_a").assertIsDisplayed()
        compose.onNodeWithTag("reply_kiss_b").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "tr-w400dp-h1600dp")
    fun `the status is there in Turkish`() {
        show(visit("a", "SENT"), visit("b", "SEEN"), visit("c", "REPLIED"))
        listOf("Gönderildi", "Görüldü", "Yanıtlandı").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    @Config(qualifiers = "tr-w400dp-h1600dp")
    fun `visits are told in Turkish, but not what the friend wrote`() {
        show(
            visit("a", "SEEN", from = "leo", to = "me").copy(senderPetName = "Leo", type = "HUG", note = "I'm here! Big warm hug!"),
            visit("b", "SENT").copy(recipientPetName = "Leo", type = "KISS", note = "See you at 8")
        )
        listOf("Leo sana sarılmaya geldi!", "“Geldim! Kocaman sıcacık bir sarılma!”", "Sen → Leo: Öpücük", "“See you at 8”")
            .forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }
}
