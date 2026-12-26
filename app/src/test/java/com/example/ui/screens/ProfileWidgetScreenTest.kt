package com.example.ui.screens

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.example.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h1600dp")
class ProfileWidgetScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val restoration by lazy { StateRestorationTester(compose) }
    private var signedOut = 0
    private var deleted = 0

    @Before
    fun show() {
        compose.mainClock.autoAdvance = false // the preview never stands still
        restoration.setContent {
            ProfileWidgetScreen(
                profile = UserProfile(userId = "me", displayName = "Ada", petName = "Luna", petSpecies = "GIRL"),
                isBusy = false,
                onSaveProfile = { _, _, _, _ -> },
                onSignOut = { signedOut++ },
                onOpenPrivacy = {},
                onDeleteAccount = { deleted++ }
            )
        }
    }

    private fun tick() = compose.mainClock.advanceTimeBy(500)

    @Test
    fun `there is something to save only after a change, which survives turning the phone`() {
        compose.onNodeWithTag("save_pet_profile_button").assertIsNotEnabled()
        compose.onNodeWithTag("edit_pet_name_input").performTextReplacement("Mia")
        tick()
        compose.onNodeWithTag("save_pet_profile_button").assertIsEnabled()
        restoration.emulateSavedInstanceStateRestore()
        tick()
        compose.onNodeWithTag("edit_pet_name_input").assertTextContains("Mia")
        compose.onNodeWithTag("save_pet_profile_button").assertIsEnabled()
    }

    @Test
    fun `signing out asks first`() {
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("sign_out_button"))
        compose.onNodeWithTag("sign_out_button").performClick()
        tick()
        assertEquals(0, signedOut)
        compose.onNodeWithTag("confirm_sign_out_button").performClick()
        assertEquals(1, signedOut)
    }

    @Test
    fun `deleting the account asks first and can be called off`() {
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("delete_account_button"))
        compose.onNodeWithTag("delete_account_button").performClick()
        tick()
        compose.onNodeWithText("Cancel").performClick()
        tick()
        compose.onNodeWithTag("confirm_delete_button").assertDoesNotExist()
        assertEquals(0, deleted)
        compose.onNodeWithTag("delete_account_button").performClick()
        tick()
        compose.onNodeWithTag("confirm_delete_button").performClick()
        assertEquals(1, deleted)
    }
}
