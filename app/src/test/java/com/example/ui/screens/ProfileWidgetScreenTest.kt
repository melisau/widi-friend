package com.example.ui.screens

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.example.model.AvatarStyle
import com.example.model.Beard
import com.example.model.EyeColor
import com.example.model.EyeShape
import com.example.model.FrameColor
import com.example.model.Glasses
import com.example.model.PetSpecies
import com.example.model.ReadyCharacter
import com.example.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h2200dp")
class ProfileWidgetScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val restoration by lazy { StateRestorationTester(compose) }
    private var saved: Triple<String, PetSpecies, AvatarStyle>? = null
    private var signedOut = 0
    private var deleted = 0

    @Before
    fun show() {
        compose.mainClock.autoAdvance = false // the preview never stands still
        restoration.setContent {
            ProfileWidgetScreen(
                profile = UserProfile(userId = "me", displayName = "Ada", petName = "Luna", petSpecies = "GIRL"),
                isBusy = false,
                onSaveProfile = { _, name, species, style -> saved = Triple(name, species, style) },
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

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        tick()
    }

    @Test
    fun `a ready character can be chosen and changed part by part`() {
        click("select_species_kind_men")
        click("select_species_can")
        compose.onNodeWithTag("edit_pet_name_input").assertTextContains("Can")
        click("look_tab_eyes")
        click("eyes_big")
        click("eye_color_green")
        click("look_tab_glasses")
        compose.onNodeWithTag("frame_black").assertDoesNotExist()
        click("glasses_round")
        click("frame_brown")
        click("look_tab_beard")
        click("beard_mustache")
        restoration.emulateSavedInstanceStateRestore()
        tick()
        click("save_pet_profile_button")
        val ready = ReadyCharacter.men.first { it.name == "Can" }.style
        val changed = ready.copy(
            eyeShape = EyeShape.BIG, eyeColor = EyeColor.GREEN, glasses = Glasses.ROUND, frameColor = FrameColor.BROWN, beard = Beard.MUSTACHE
        )
        assertEquals(Triple("Can", PetSpecies.BOY, changed), saved)
    }

    @Test
    fun `women have no beard to choose`() {
        click("select_species_kind_men")
        click("select_species_boy")
        click("look_tab_beard")
        click("select_species_kind_women")
        click("select_species_girl")
        compose.onNodeWithTag("look_tab_beard").assertDoesNotExist()
        compose.onNodeWithTag("hair_style_long").assertExists()
    }

    @Test
    fun `signing out asks first`() {
        compose.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("sign_out_button"))
        compose.onNodeWithTag("sign_out_button").performClick()
        tick()
        assertEquals(0, signedOut)
        compose.onNodeWithTag("confirm_sign_out_button").performClick()
        assertEquals(1, signedOut)
    }

    @Test
    fun `deleting the account asks first and can be called off`() {
        compose.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("delete_account_button"))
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
