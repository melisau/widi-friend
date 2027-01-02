package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.pomodoro.Pomodoro
import com.example.pomodoro.PomodoroPhase
import com.example.pomodoro.PomodoroPlan
import com.example.ui.components.PomodoroSheetContent
import com.example.ui.components.rememberPomodoro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h1200dp")
class PomodoroSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun show() {
        compose.mainClock.autoAdvance = false // the countdown never stands still
        compose.setContent {
            val session by rememberPomodoro()
            Column { PomodoroSheetContent("Luna", session, onStarted = {}) }
        }
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.mainClock.advanceTimeBy(100)
    }

    @Test
    fun `the times can be chosen, and then it runs with them`() {
        show()
        compose.onNodeWithTag("pomodoro_focus").assertTextEquals("25 min")
        repeat(3) { click("pomodoro_focus_more") }
        click("pomodoro_break_less")
        click("pomodoro_long_break_more")
        repeat(3) { click("pomodoro_rounds_less") }
        compose.onNodeWithTag("pomodoro_rounds").assertTextEquals("1")
        compose.onNodeWithTag("pomodoro_rounds_less").assertIsNotEnabled()
        click("pomodoro_start")
        assertEquals(PomodoroPlan(40, 4, 20, 1), Pomodoro.session(context)!!.plan)
        compose.onNodeWithTag("pomodoro_time").assertIsDisplayed()
        compose.onNodeWithTag("pomodoro_start").assertDoesNotExist()
    }

    @Test
    fun `it can be paused, skipped and stopped`() {
        Pomodoro.start(context, PomodoroPlan())
        show()
        click("pomodoro_pause")
        assertTrue(Pomodoro.session(context)!!.isPaused)
        click("pomodoro_resume")
        click("pomodoro_skip")
        assertEquals(PomodoroPhase.BREAK, Pomodoro.session(context)!!.phase)
        click("pomodoro_stop")
        assertNull(Pomodoro.session(context))
        compose.onNodeWithTag("pomodoro_start").assertIsDisplayed()
    }
}
