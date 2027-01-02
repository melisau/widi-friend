package com.example.ui.screens

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.LovedOnes
import com.example.model.AvatarStyle
import com.example.model.Bag
import com.example.model.Beard
import com.example.model.Birthday
import com.example.model.BottomStyle
import com.example.model.Bracelet
import com.example.model.Carried
import com.example.model.ClothColor
import com.example.model.ExtraColor
import com.example.model.EyeColor
import com.example.model.EyeShape
import com.example.model.Figure
import com.example.model.FrameColor
import com.example.model.FriendLink
import com.example.model.Glasses
import com.example.model.HairExtra
import com.example.model.HairStyle
import com.example.model.JewelColor
import com.example.model.Necklace
import com.example.model.OutfitColor
import com.example.model.PetSpecies
import com.example.model.ReadyCharacter
import com.example.model.Ring
import com.example.model.ShoeStyle
import com.example.model.TopStyle
import com.example.model.UserProfile
import com.example.reminders.ReminderVoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h2600dp")
class ProfileWidgetScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val restoration by lazy { StateRestorationTester(compose) }
    private var saved: Triple<String, PetSpecies, AvatarStyle>? = null
    private val birthdays = mutableListOf<Birthday?>()
    private var birthday by mutableStateOf<String?>(null)
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var friends by mutableStateOf(emptyList<FriendLink>())
    private var signedOut = 0
    private var deleted = 0

    @Before
    fun show() {
        compose.mainClock.autoAdvance = false // the preview never stands still
        restoration.setContent {
            ProfileWidgetScreen(
                profile = UserProfile(userId = "me", displayName = "Ada", petName = "Luna", petSpecies = "GIRL", birthday = birthday),
                isBusy = false,
                onSaveProfile = { _, name, species, style -> saved = Triple(name, species, style) },
                onSignOut = { signedOut++ },
                onOpenPrivacy = {},
                onDeleteAccount = { deleted++ },
                onSetBirthday = { birthdays += it },
                friends = friends,
                onChooseLovedOne = { friend ->
                    if (friend == null) LovedOnes.forget(context) else LovedOnes.choose(context, "me", friend, home = null)
                }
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

    /** performScrollToNode and performScrollTo never end here, because the clock stands still. */
    private fun scrollTo(tag: String) {
        var item = 0
        while (!compose.onNodeWithTag(tag).isDisplayed()) {
            compose.onNodeWithTag("settings_list").performScrollToIndex(item++)
            tick()
        }
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        tick()
    }

    @Test
    fun `a birthday is a real day, and can be taken away again`() {
        click("birthday_button")
        compose.onNodeWithTag("birthday_remove").assertDoesNotExist()
        compose.onNodeWithTag("birthday_save").assertIsNotEnabled()
        click("birthday_day_31")
        click("birthday_month_2")
        compose.onNodeWithTag("birthday_day_30").assertDoesNotExist()
        click("birthday_save")
        assertEquals(listOf<Birthday?>(Birthday(2, 29)), birthdays)

        birthday = "02-29"
        tick()
        compose.onNodeWithTag("birthday_button").assertTextEquals("February 29")
        click("birthday_button")
        click("birthday_remove")
        assertEquals(listOf(Birthday(2, 29), null), birthdays)
    }

    @Test
    fun `a loved one is chosen, named and taken away again`() {
        fun chosen() = LovedOnes.current(context)?.let { it.uid to it.name }
        click("loved_one_switch")
        assertEquals("Nobody to choose yet", null, chosen())
        friends = listOf(FriendLink(friendUid = "mia", petName = "Mia"), FriendLink(friendUid = "leo", petName = "Leo", petSpecies = "BOY"))
        tick()
        compose.onNodeWithTag("loved_one_label_input").assertDoesNotExist()
        click("loved_one_switch")
        assertEquals("mia" to "Mia", chosen())
        click("loved_one_leo")
        compose.onNodeWithTag("loved_one_label_input").performTextReplacement("Aşkım")
        tick()
        assertEquals("leo" to "Aşkım", chosen())
        click("loved_one_switch")
        assertEquals(null, chosen())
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
        click("beard_handlebar")
        restoration.emulateSavedInstanceStateRestore()
        tick()
        click("save_pet_profile_button")
        val ready = ReadyCharacter.men.first { it.name == "Can" }.style
        val changed = ready.copy(
            eyeShape = EyeShape.BIG, eyeColor = EyeColor.GREEN, glasses = Glasses.ROUND, frameColor = FrameColor.BROWN, beard = Beard.HANDLEBAR
        )
        assertEquals(Triple("Can", PetSpecies.BOY, changed), saved)
    }

    @Test
    fun `women have no beard to choose`() {
        click("select_species_kind_men")
        click("look_tab_beard")
        click("select_species_kind_women")
        compose.onNodeWithTag("look_tab_beard").assertDoesNotExist()
        compose.onNodeWithTag("hair_style_long").assertExists()
    }

    /** The list showed men while the character and the pictures of the hair were still the woman. */
    @Test
    fun `choosing men shows a man at once, and the woman is still there afterwards`() {
        click("hair_style_bob")
        click("select_species_kind_men")
        compose.onNodeWithTag("edit_pet_name_input").assertTextContains("Leo")
        compose.onNodeWithTag("look_tab_beard").assertExists()
        click("save_pet_profile_button")
        assertEquals(Triple("Leo", PetSpecies.BOY, AvatarStyle.defaultFor(PetSpecies.BOY)), saved)
        click("select_species_kind_women")
        click("save_pet_profile_button")
        assertEquals(Triple("Luna", PetSpecies.GIRL, AvatarStyle.defaultFor(PetSpecies.GIRL).copy(hairStyle = HairStyle.BOB)), saved)
    }

    @Test
    fun `clothes and accessories can be chosen`() {
        click("look_tab_clothes")
        click("top_tee")
        click("outfit_color_red")
        click("look_part_bottom")
        click("bottom_jeans")
        click("bottom_color_black")
        click("look_part_shoes")
        click("shoes_boots")
        click("shoe_color_white")
        click("look_tab_extras")
        compose.onNodeWithTag("extra_color_red").assertDoesNotExist()
        click("hair_extra_crown")
        click("extra_color_red")
        click("look_part_necklace")
        click("necklace_heart")
        click("look_part_ring")
        compose.onNodeWithTag("jewel_color_silver").assertDoesNotExist()
        click("ring_stone")
        click("jewel_color_silver")
        click("look_part_bracelet")
        click("bracelet_double")
        click("save_pet_profile_button")
        val changed = AvatarStyle.defaultFor(PetSpecies.GIRL).copy(
            top = TopStyle.TEE, outfitColor = OutfitColor.RED, bottom = BottomStyle.JEANS, bottomColor = ClothColor.BLACK,
            shoes = ShoeStyle.BOOTS, shoeColor = ClothColor.WHITE, hairExtra = HairExtra.CROWN, extraColor = ExtraColor.RED,
            necklace = Necklace.HEART, ring = Ring.STONE, bracelet = Bracelet.DOUBLE, jewelColor = JewelColor.SILVER
        )
        assertEquals(Triple("Luna", PetSpecies.GIRL, changed), saved)
    }

    @Test
    fun `women and men can be grown up and carry a bag`() {
        for ((kind, species) in listOf("women" to PetSpecies.GIRL, "men" to PetSpecies.BOY)) {
            click("select_species_kind_$kind")
            click("look_tab_body")
            click("figure_adult")
            click("look_tab_extras")
            click("look_part_bag")
            click("bag_beige")
            click("look_part_carried")
            click("carried_cup")
            // Only women are offered lipstick
            if (kind == "women") compose.onNodeWithTag("look_part_lipstick").assertExists() else compose.onNodeWithTag("look_part_lipstick").assertDoesNotExist()
            click("save_pet_profile_button")
            assertEquals(AvatarStyle.defaultFor(species).copy(figure = Figure.ADULT, bag = Bag.BEIGE, carried = Carried.CUP), saved?.third)
        }
    }

    @Test
    fun `men are not offered a dress or a skirt`() {
        click("select_species_kind_men")
        click("look_tab_clothes")
        compose.onNodeWithTag("top_tee").assertExists()
        compose.onNodeWithTag("top_dress").assertDoesNotExist()
        click("look_part_bottom")
        compose.onNodeWithTag("bottom_shorts").assertExists()
        compose.onNodeWithTag("bottom_skirt").assertDoesNotExist()
    }

    @Test
    fun `speaking and knocking are chosen apart from each other`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fun pick(tag: String) {
            scrollTo(tag)
            click(tag)
        }
        pick("speech_pomodoro")
        assertEquals(ReminderVoice.Speech.POMODORO, ReminderVoice.speech(context))
        assertTrue(ReminderVoice.isKnockAudible(context))
        pick("speech_never")
        pick("knock_switch")
        assertEquals(ReminderVoice.Speech.NEVER, ReminderVoice.speech(context))
        assertFalse(ReminderVoice.isKnockAudible(context))
    }

    @Test
    fun `signing out asks first`() {
        scrollTo("sign_out_button")
        compose.onNodeWithTag("sign_out_button").performClick()
        tick()
        assertEquals(0, signedOut)
        compose.onNodeWithTag("confirm_sign_out_button").performClick()
        assertEquals(1, signedOut)
    }

    @Test
    fun `deleting the account asks first and can be called off`() {
        scrollTo("delete_account_button")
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
