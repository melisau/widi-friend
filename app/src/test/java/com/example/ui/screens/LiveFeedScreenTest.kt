package com.example.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.model.PetInteraction
import com.example.ui.UiState
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import java.util.Date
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

    @Test
    fun `loading and errors do not look like an empty feed`() {
        var retried = 0
        val state = mutableStateOf<UiState<Unit>>(UiState.Loading)
        compose.setContent {
            LiveFeedScreen("me", emptyList(), onReply = { _, _ -> }, loadState = state.value, onRetry = { retried++ })
        }
        compose.onNodeWithTag("list_loading").assertIsDisplayed()
        compose.onNodeWithText("Quiet sky right now").assertDoesNotExist()
        state.value = UiState.Error("No luck")
        compose.onNodeWithText("No luck").assertIsDisplayed()
        compose.onNodeWithTag("retry_button").performClick()
        assertEquals(1, retried)
        state.value = UiState.Success(Unit)
        compose.onNodeWithText("Quiet sky right now").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "tr-w400dp-h1600dp")
    fun `moments are under their day`() {
        val now = System.currentTimeMillis()
        fun daysAgo(days: Int) = Timestamp(Date(now - days * 24 * 60 * 60_000L))
        show(
            visit("a", "SENT").copy(createdAt = daysAgo(0)),
            visit("b", "SENT").copy(createdAt = daysAgo(1))
        )
        compose.onNodeWithText("Bugün").assertIsDisplayed()
        compose.onNodeWithText("Dün").assertIsDisplayed()
    }

    @Test
    fun `older moments come on demand`() {
        show(*Array(31) { visit("v$it", "SENT") })
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("feed_older_button"))
        compose.onNodeWithTag("feed_older_button").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("interaction_card_v30"))
        compose.onNodeWithTag("feed_older_button").assertDoesNotExist()
    }
}
