package com.example.model

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.widget.PawsyWidgetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class VisitTextsTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private val readyMade = ReactionType.entries.map { it to it.defaultNote } +
        QuickWish.entries.map { it.suggestedReaction to it.message }

    @Test
    fun `an English phone shows what is sent`() {
        for ((type, note) in readyMade) {
            assertEquals(note, VisitTexts.shown(context, type, note))
            assertEquals(note, VisitTexts.sent(context, type, note))
        }
        for (type in ReactionType.entries) assertEquals(type.label, context.getString(type.labelRes))
        for (mood in PetMood.entries) assertEquals(mood.label, context.getString(mood.labelRes))
    }

    @Test
    fun `ready-made notes are Turkish on the phone and travel in English`() {
        RuntimeEnvironment.setQualifiers("tr")
        for ((type, note) in readyMade) {
            val shown = VisitTexts.shown(context, type, note)
            assertNotEquals(note, shown)
            assertEquals(note, VisitTexts.sent(context, type, shown))
            assertEquals("Water stays water", HeldProp.forReaction(type, note), HeldProp.forReaction(type, shown))
        }
        assertEquals(ReactionType.HUG.defaultNote, VisitTexts.sent(context, ReactionType.HUG, "  "))
    }

    @Test
    fun `a note that somebody wrote is never changed`() {
        RuntimeEnvironment.setQualifiers("tr")
        assertEquals("100% yoldayım", VisitTexts.sent(context, ReactionType.HUG, " 100% yoldayım "))
        assertEquals("On my way", VisitTexts.shown(context, ReactionType.HUG, "On my way"))
    }

    @Test
    fun `the widget tells of a visit in Turkish`() {
        RuntimeEnvironment.setQualifiers("tr")
        val visit = PetInteraction(id = "v1", senderUid = "pip", senderPetName = "Pip", type = "TEA_COFFEE", note = QuickWish.DRINK_WATER.message)
        PawsyWidgetState.saveVisit(context, visit, null)
        val widget = PawsyWidgetState.read(context)
        assertEquals("Pip geldi!", widget.title)
        assertEquals("Pip: Su içmeyi unutma!", widget.message)
        assertEquals(HeldProp.WATER, HeldProp.forReaction(widget.reactionType, widget.message))
    }
}
