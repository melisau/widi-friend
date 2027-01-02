package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.model.CalendarDay
import com.example.model.Countdown
import com.example.model.DayKind
import com.example.model.FriendDays
import com.example.ui.theme.PawsyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "tr-w400dp-h900dp")
class CountdownCardsTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = CalendarDay(2027, 1, 2).number
    private val calls = mutableListOf<String>()
    private var days by mutableStateOf(FriendDays("anne", "Annem", birthday = "03-12"))

    private fun show() = compose.setContent {
        PawsyTheme {
            Column(
                Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FriendDaysCard(days, today) { kind, day -> calls += "$kind ${day?.encode()}" }
                Countdown.upcoming(listOf(days), today).takeIf { it.isNotEmpty() }?.let { CountdownCard(it) { uid -> calls += "open $uid" } }
            }
        }
    }

    @Test
    fun `days can be added, changed and removed`() {
        show()
        compose.onNodeWithText("Kavuşma gününü ekle").assertIsDisplayed()
        compose.onNodeWithText("Doğum gününe 69 gün").assertIsDisplayed()

        days = days.copy(reunion = "2027-01-14", anniversary = "2019-06-05")
        compose.onNodeWithTag("countdown_reunion_anne").performClick()
        compose.onNodeWithText("Yıldönümüne 154 gün").assertIsDisplayed()

        compose.onNodeWithTag("days_reunion").performClick()
        compose.onNodeWithTag("days_save").performClick()
        compose.onNodeWithTag("days_anniversary").performClick()
        compose.onNodeWithTag("days_remove").performClick()
        assertEquals(listOf("open anne", "REUNION 2027-01-14", "ANNIVERSARY null"), calls)
    }

    @Test
    fun `a reunion that is over makes room for the next one`() {
        days = days.copy(reunion = "2027-01-01")
        show()
        compose.onNodeWithText("Kavuşma gününü ekle").assertIsDisplayed().performClick()
        compose.onNodeWithTag("days_save").performClick()
        assertEquals("Nothing is chosen yet", emptyList<String>(), calls)
    }
}
