package com.example.ui.screens

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.FriendStatus
import com.example.model.BlockedUser
import com.example.model.FriendLink
import com.example.model.FriendRequest
import com.example.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h1600dp")
class FriendsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val leo = FriendLink(friendUid = "leo", friendCode = "LEO456", petName = "Leo", ownerLabel = "Bob")

    private fun show(
        friends: List<FriendLink> = emptyList(),
        statuses: Map<String, FriendStatus> = emptyMap(),
        requests: List<FriendRequest> = emptyList(),
        blocked: List<BlockedUser> = emptyList()
    ) = compose.setContent {
        FriendsScreen(
            profile = UserProfile(userId = "me", friendCode = "PAW123"),
            friends = friends,
            friendStatuses = statuses,
            requests = requests,
            blocked = blocked,
            lookupPreview = null,
            isBusy = false,
            onLookupCode = {},
            onConfirmAddFriend = {},
            onDismissPreview = {},
            onOpenHome = { calls += "home ${it.friendUid}" },
            onOpenVisitForFriend = { calls += "visit ${it.friendUid}" },
            onSendToFriend = { friend, _ -> calls += "send ${friend.friendUid}" },
            onRemoveFriend = { calls += "remove ${it.friendUid}" },
            onRequestApproval = { calls += "ask ${it.friendUid}" },
            onAcceptRequest = { calls += "accept ${it.fromUid}" },
            onDeclineRequest = { calls += "decline ${it.fromUid}" },
            onBlockFriend = { calls += "block ${it.friendUid}" },
            onBlockRequester = { calls += "block ${it.fromUid}" },
            onUnblock = { calls += "unblock ${it.blockedUid}" }
        )
    }

    @Test
    fun `an invitation says where to get the app and which code to enter`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val text = inviteText(context, UserProfile(userId = "me", petName = "Luna", friendCode = "PAW123"))
        assertEquals(
            listOf(
                "Luna wants to visit your phone screen!", "",
                "1. Get widifriend: https://play.google.com/store/apps/details?id=com.aistudio.pawsypet.kqxmzp",
                "2. Enter my code in the Friends tab: PAW123"
            ),
            text.lines()
        )
    }

    private fun click(tag: String) = compose.onNodeWithTag(tag).performClick()

    @Test
    fun `an incoming request can be accepted, declined and blocked`() {
        show(requests = listOf(FriendRequest(fromUid = "mia", friendCode = "MIA789", petName = "Mia", ownerLabel = "Eve")))
        compose.onNodeWithText("Friend requests (1)").assertIsDisplayed()
        click("request_accept_btn_mia")
        click("request_decline_btn_mia")
        click("request_block_btn_mia")
        click("confirm_block_button")
        assertEquals(listOf("accept mia", "decline mia", "block mia"), calls)
    }

    @Test
    fun `removing and blocking are in the menu and ask first`() {
        show(friends = listOf(leo), statuses = mapOf("leo" to FriendStatus.MUTUAL))
        click("friend_menu_btn_leo")
        click("friend_remove_btn_leo")
        assertEquals(emptyList<String>(), calls)
        click("confirm_remove_friend_button")
        click("friend_menu_btn_leo")
        click("friend_block_btn_leo")
        assertEquals(listOf("remove leo"), calls)
        click("confirm_block_button")
        assertEquals(listOf("remove leo", "block leo"), calls)
    }

    @Test
    fun `a mutual friend can be visited`() {
        show(friends = listOf(leo), statuses = mapOf("leo" to FriendStatus.MUTUAL))
        click("friend_visit_btn_leo")
        compose.onNodeWithTag("friend_request_btn_leo").assertDoesNotExist()
        assertEquals(listOf("visit leo"), calls)
    }

    @Test
    fun `tapping the card opens the home of an approved friend only`() {
        val mia = FriendLink(friendUid = "mia", petName = "Mia", ownerLabel = "Eve")
        show(
            friends = listOf(leo, mia),
            statuses = mapOf("leo" to FriendStatus.MUTUAL, "mia" to FriendStatus.ONE_SIDED)
        )
        compose.onNodeWithText("Leo").performClick()
        compose.onNodeWithText("Mia").performClick()
        assertEquals(listOf("home leo"), calls)
    }

    @Test
    fun `an old one-sided friend stays listed and can be asked`() {
        show(friends = listOf(leo), statuses = mapOf("leo" to FriendStatus.ONE_SIDED))
        compose.onNodeWithText("Leo").assertIsDisplayed()
        compose.onNodeWithTag("friend_visit_btn_leo").assertDoesNotExist()
        click("friend_request_btn_leo")
        assertEquals(listOf("ask leo"), calls)
    }

    @Test
    @Config(qualifiers = "tr-w400dp-h1600dp")
    fun `a sent request is shown as waiting, in Turkish too`() {
        show(friends = listOf(leo), statuses = mapOf("leo" to FriendStatus.REQUEST_SENT))
        compose.onNodeWithText("Onay bekleniyor").assertIsDisplayed()
        compose.onNodeWithTag("friend_request_btn_leo").assertDoesNotExist()
    }

    @Test
    fun `a blocked person can be unblocked`() {
        show(blocked = listOf(BlockedUser(blockedUid = "max", petName = "Max", ownerLabel = "Tom")))
        click("unblock_btn_max")
        assertEquals(listOf("unblock max"), calls)
    }
}
