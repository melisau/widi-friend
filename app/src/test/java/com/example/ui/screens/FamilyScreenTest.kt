package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.family.Family
import com.example.family.FamilyGroup
import com.example.family.FamilyMember
import com.example.family.OkState
import com.example.model.FriendRequest
import com.example.model.UserProfile
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h1600dp")
class FamilyScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val family = Family(code = "AHMET234", name = "Smith family", ownerUid = "me", memberUids = listOf("me", "gran", "leo"))
    private val group = FamilyGroup(
        family,
        listOf(
            FamilyMember("AHMET234", "me", petName = "Luna", ownerLabel = "Mia"),
            FamilyMember("AHMET234", "gran", petName = "Lulu", petSpecies = "LULU", ownerLabel = "Gran", okAt = Timestamp.now()),
            FamilyMember("AHMET234", "leo", petName = "Leo", petSpecies = "BOY", ownerLabel = "Dad")
        )
    )

    private fun section(groups: List<FamilyGroup>?, asked: Set<String> = emptySet()) = compose.setContent {
        LazyColumn {
            familySection(
                groups, asked, isBusy = false,
                onCreate = { calls += "create $it" },
                onOpen = { calls += "open ${it.code}" },
                onTakeBack = { calls += "take back $it" },
                onLetIn = { family, request -> calls += "let in ${request.fromUid} ${family.code}" },
                onDecline = { family, request -> calls += "decline ${request.fromUid} ${family.code}" }
            )
        }
    }

    private fun home(ownUid: String = "me", ok: OkState? = null) = compose.setContent {
        FamilyScreen(
            group, ownUid, friendUids = setOf("leo"), ok = ok, isBusy = false,
            onBack = { calls += "back" },
            onOk = { calls += "ok" },
            onOpenHome = { calls += "home $it" },
            onAddFriend = { calls += "add ${it.uid}" },
            onBlock = { calls += "block ${it.uid}" },
            onRemove = { calls += "remove ${it.uid}" },
            onLeave = { calls += "leave" }
        )
    }

    private fun click(tag: String) = compose.onNodeWithTag(tag).performClick()

    @Test
    fun `without a family one can be started, and it needs a name`() {
        section(emptyList())
        click("family_create_button")
        compose.onNodeWithTag("family_create_confirm").assertIsNotEnabled()
        compose.onNodeWithTag("family_name_input").performTextInput("Smith family")
        click("family_create_confirm")
        assertEquals(listOf("create Smith family"), calls)
    }

    @Test
    fun `who waits for an answer can take the request back`() {
        section(emptyList(), asked = setOf("AHMET234"))
        compose.onNodeWithTag("family_create_button").assertDoesNotExist()
        click("family_take_back_AHMET234")
        assertEquals(listOf("take back AHMET234"), calls)
    }

    @Test
    fun `a member opens the home and answers who wants to come in`() {
        section(listOf(group.copy(requests = listOf(FriendRequest(fromUid = "zoe", petName = "Pip", ownerLabel = "Zoe")))))
        compose.onNodeWithText("3 people").assertIsDisplayed()
        click("family_card_AHMET234")
        click("family_let_in_zoe")
        click("family_decline_zoe")
        assertEquals(listOf("open AHMET234", "let in zoe AHMET234", "decline zoe AHMET234"), calls)
    }

    @Test
    fun `the home shows who is fine, and friends can be visited from there`() {
        home()
        compose.onNodeWithText("Fine: today", substring = true).assertIsDisplayed()
        click("family_member_gran") // not a friend yet: nothing opens
        click("family_member_leo")
        click("family_ok_button")
        click("family_menu_gran")
        click("family_add_friend_gran")
        assertEquals(listOf("home leo", "ok", "add gran"), calls)
    }

    @Test
    fun `removing, blocking and leaving ask first, and only the owner removes`() {
        home()
        click("family_menu_gran")
        click("family_remove_gran")
        assertEquals(emptyList<String>(), calls)
        click("family_confirm")
        click("family_menu_gran")
        click("family_block_gran")
        click("family_confirm")
        compose.onNodeWithTag("family_leave").performScrollTo()
        click("family_leave")
        click("family_confirm")
        assertEquals(listOf("remove gran", "block gran", "leave"), calls)
    }

    @Test
    fun `a member who does not own the group cannot remove anybody`() {
        home(ownUid = "leo")
        click("family_menu_gran")
        compose.onNodeWithTag("family_remove_gran").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "tr-w400dp-h1600dp")
    fun `a tap that did not arrive is said plainly, in Turkish`() {
        home(ok = OkState(true, null, OkState.Step.FAILED))
        compose.onNodeWithText("Gönderilemedi. İnternetini kontrol edip tekrar dokun.").assertIsDisplayed()
    }

    @Test
    fun `one field takes both codes`() {
        compose.setContent {
            FriendsScreen(
                profile = UserProfile(userId = "me", friendCode = "PAW123"), friends = emptyList(), friendStatuses = emptyMap(),
                requests = emptyList(), blocked = emptyList(), lookupPreview = null, isBusy = false,
                onLookupCode = { calls += "friend $it" }, onConfirmAddFriend = {}, onDismissPreview = {}, onOpenHome = {},
                onOpenVisitForFriend = {}, onSendToFriend = { _, _ -> }, onRemoveFriend = {}, onRequestApproval = {},
                onAcceptRequest = {}, onDeclineRequest = {}, onBlockFriend = {}, onBlockRequester = {}, onUnblock = {},
                onJoinFamily = { calls += "family $it" }
            )
        }
        compose.onNodeWithTag("friend_code_input").performTextInput("leo456")
        click("find_friend_button")
        compose.onNodeWithTag("friend_code_input").performTextInput("7")
        compose.onNodeWithTag("find_friend_button").assertIsNotEnabled()
        compose.onNodeWithTag("friend_code_input").performTextInput("8")
        click("find_friend_button")
        assertTrue(calls.toString(), calls.size == 2 && calls[0] == "friend LEO456" && calls[1].startsWith("family ") && calls[1].length == 15)
    }

    @Test
    fun `an invitation holds the link and the family code`() {
        val text = familyInviteText(ApplicationProvider.getApplicationContext<Context>(), family)
        assertTrue(text, text.startsWith("Smith family") && "play.google.com/store/apps/details" in text && text.endsWith("AHMET234"))
    }
}
