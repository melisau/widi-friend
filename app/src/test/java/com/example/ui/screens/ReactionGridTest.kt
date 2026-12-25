package com.example.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.model.ReactionType
import com.example.ui.components.ReactionGrid
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h1200dp")
class ReactionGridTest {

    @get:Rule
    val compose = createComposeRule()

    private var selected by mutableStateOf<ReactionType?>(null)
    private val picked = mutableListOf<ReactionType>()

    private fun show() = compose.setContent { ReactionGrid(selected, onSelect = { picked += it }, tagPrefix = "do") }

    private fun node(reaction: ReactionType) = compose.onNodeWithTag("do_${reaction.name.lowercase()}")

    @Test
    fun `every reaction can be reached and sent`() {
        show()
        node(ReactionType.SELFIE).assertDoesNotExist()
        compose.onNodeWithTag("do_more").performClick()
        ReactionType.entries.forEach { node(it).performClick() }
        assertEquals(ReactionType.entries.toList(), picked)
        compose.onNodeWithTag("do_more").performClick()
        node(ReactionType.SELFIE).assertDoesNotExist()
    }

    @Test
    fun `a chosen reaction is never hidden`() {
        show()
        selected = ReactionType.GOOD_NIGHT_KISS
        node(ReactionType.GOOD_NIGHT_KISS).assertIsDisplayed()
    }
}
