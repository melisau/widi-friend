package com.example.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.example.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h1600dp")
class IntroScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun show() = compose.setContent {
        IntroScreen(
            profile = UserProfile(userId = "me", displayName = "Ada", petName = "Luna", petSpecies = "GIRL", friendCode = "PAW123"),
            onSaveProfile = { owner, name, species, _ -> calls += "$owner $name $species" },
            onDone = { calls += "done" }
        )
    }

    private fun click(tag: String) = compose.onNodeWithTag(tag).performClick()

    @Test
    fun `the character is saved, then the code and the widget are shown`() {
        show()
        click("intro_species_kind_men")
        click("intro_species_boy")
        compose.onNodeWithTag("intro_pet_name").assertTextContains("Leo")
        click("intro_next")
        compose.onNodeWithText("PAW123").assertIsDisplayed()
        click("intro_next")
        compose.onNodeWithTag("intro_pin_widget").assertIsDisplayed()
        click("intro_next")
        assertEquals(listOf("Ada Leo BOY", "done"), calls)
    }

    @Test
    fun `a typed name stays when another character is chosen`() {
        show()
        compose.onNodeWithTag("intro_pet_name").performTextReplacement("Rex")
        click("intro_species_kind_men")
        click("intro_species_boy")
        compose.onNodeWithTag("intro_pet_name").assertTextContains("Rex")
    }

    @Test
    fun `it can be skipped, and without a change nothing is saved`() {
        show()
        click("intro_next")
        click("intro_skip")
        assertEquals(listOf("done"), calls)
    }
}
