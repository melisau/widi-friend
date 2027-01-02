package com.example.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h800dp")
class BirthdayCelebrationTest {

    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun start() {
        compose.mainClock.autoAdvance = false
        compose.setContent { BirthdayCelebration("Luna", onDone = { calls += "done" }) }
        compose.mainClock.advanceTimeBy(100)
    }

    private fun wait(seconds: Float) = compose.mainClock.advanceTimeBy((seconds * 1000).toLong())

    @Test
    fun `plays to the end and leaves by itself once`() {
        start()
        wait(CELEBRATION_LENGTH / 2)
        compose.onNodeWithText("Happy birthday, Luna!").assertIsDisplayed()
        assertEquals(emptyList<String>(), calls)
        wait(CELEBRATION_LENGTH)
        assertEquals(listOf("done"), calls)
    }

    @Test
    fun `a tap closes it at any time`() {
        start()
        compose.onNodeWithTag("birthday_celebration").performClick()
        assertEquals(listOf("done"), calls)
    }

    @Test
    fun `without animations it is a picture that waits for the tap`() {
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        start()
        wait(3 * CELEBRATION_LENGTH)
        compose.onNodeWithText("Happy birthday, Luna!").assertIsDisplayed()
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    @Config(qualifiers = "tr-w400dp-h800dp")
    fun `a friend is wished once, then it only plays again`() {
        compose.setContent {
            Column {
                FriendBirthdayCard("Leo", isWished = false, { calls += "wish" }, { calls += "play" }, testTag = "new")
                FriendBirthdayCard("Mia", isWished = true, { calls += "wish" }, { calls += "play" }, testTag = "sent")
            }
        }
        compose.onNodeWithText("Leo bugün doğum gününü kutluyor!").assertIsDisplayed()
        compose.onNodeWithTag("new_button").performClick()
        compose.onNodeWithTag("sent_button").performClick()
        assertEquals(listOf("wish", "play"), calls)
    }
}
