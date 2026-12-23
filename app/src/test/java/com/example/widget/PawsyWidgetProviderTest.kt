package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.os.PowerManager
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.ViewFlipper
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.model.IdleActivity
import com.example.model.PetMood
import com.example.model.PetSpecies
import com.example.model.ReactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // otherwise every picture is empty and all are equal
class PawsyWidgetProviderTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = AppWidgetManager.getInstance(context)
    private var widgetId = 0

    @Before
    fun placeWidget() {
        // Power saving skips the motion, so a tap goes straight to its resting picture.
        shadowOf(context.getSystemService(Context.POWER_SERVICE) as PowerManager).setIsPowerSaveMode(true)
        widgetId = shadowOf(manager).createWidget(PawsyWidgetProvider::class.java, R.layout.widget_pawsy)
        save("Hello")
        waitFor { message() == "Hello" }
    }

    @Test
    fun `resting picture is drawn at full size`() {
        assertEquals(720, picture()!!.width)
        assertNotNull(view().findViewById<View>(R.id.widget_btn_turn))
    }

    @Test
    fun `identical update does not redraw`() {
        val before = picture()
        save("Hello")
        Thread.sleep(400)
        assertSame(before, picture())

        save("Changed")
        waitFor { message() == "Changed" }
        assertNotSame(before, picture())
    }

    @Test
    fun `tap updates the label and does not leave the pet stuck in the reaction`() {
        save("Kiss", ReactionType.KISS)
        waitFor { message() == "Kiss" }
        tap(PawsyWidgetState.MODE_WAVE)
        waitFor { message() == "Mochi: Hii!" }
        assertNull(PawsyWidgetState.read(context).reactionType)
    }

    @Test
    fun `an angry pet is still angry after a tap`() {
        save("Angry", mood = PetMood.GRUMPY)
        waitFor { message() == "Angry" }
        tap(PawsyWidgetState.MODE_KISS)
        waitFor { message() == "Mochi: Mwah! Kiss!" }
        val afterTap = picture()!!
        PawsyWidgetState.refreshAll(context)
        waitFor { picture() !== afterTap }
        // The tap ends in the picture that the mood asks for, not in a neutral one.
        assertTrue(afterTap.sameAs(picture()))

        save("Mochi: Mwah! Kiss!", mood = null)
        waitFor { !afterTap.sameAs(picture()) }
    }

    @Test
    fun `a tap during a visit keeps the visitor and both moods`() {
        PawsyWidgetState.saveAndRefresh(
            context = context, title = "Pip arrived!", message = "Pip: Don't forget to drink water!", badge = "",
            species = PetSpecies.BOY, reactionType = ReactionType.TEA_COFFEE, isDualScene = true,
            companionSpecies = PetSpecies.GIRL, mood = PetMood.HAPPY, visitorMood = PetMood.GRUMPY
        )
        waitFor { message().startsWith("Pip:") }
        val visit = PawsyWidgetState.read(context)
        val before = picture()!!
        tap(PawsyWidgetState.MODE_WAVE)
        waitFor { picture() !== before }
        assertEquals(visit, PawsyWidgetState.read(context))
        assertTrue(before.sameAs(picture()))
    }

    @Test
    fun `narrow widget gets the compact layout`() {
        manager.updateAppWidgetOptions(
            widgetId,
            Bundle().apply { putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 150) }
        )
        save("Small")
        waitFor { message() == "Small" }
        assertNull(view().findViewById<View>(R.id.widget_btn_turn))
        assertEquals(360, picture()!!.width)
    }

    @Test
    fun `the resting pet moves by itself and stays small in memory`() {
        assertEquals(0, live().childCount) // power saving: one still picture
        shadowOf(context.getSystemService(Context.POWER_SERVICE) as PowerManager).setIsPowerSaveMode(false)
        for (mood in PetMood.selectableMoods) {
            save("Live $mood", mood = mood)
            waitFor { message() == "Live $mood" }
            Thread.sleep(300) // the label is set first, the frames follow one by one
            val pictures = List(live().childCount) { (live().getChildAt(it) as ImageView).drawable as BitmapDrawable }.map { it.bitmap }
            assertTrue("$mood: ${pictures.size} frames", pictures.size in 20..80)
            assertTrue("$mood moves", pictures.any { !it.sameAs(pictures[0]) })
            assertEquals(View.VISIBLE, live().visibility)
        }
    }

    @Test
    fun `a visit moves by itself too`() {
        shadowOf(context.getSystemService(Context.POWER_SERVICE) as PowerManager).setIsPowerSaveMode(false)
        PawsyWidgetState.saveAndRefresh(
            context = context, title = "Pip arrived!", message = "Pip: Hi!", badge = "",
            species = PetSpecies.BOY, reactionType = ReactionType.TEA_COFFEE, isDualScene = true,
            companionSpecies = PetSpecies.GIRL, mood = PetMood.HAPPY, visitorMood = PetMood.LOVED
        )
        waitFor { message() == "Pip: Hi!" }
        Thread.sleep(300) // the label is set first, the frames follow one by one
        val pictures = List(live().childCount) { ((live().getChildAt(it) as ImageView).drawable as BitmapDrawable).bitmap }
        assertEquals(20, pictures.size)
        assertTrue(pictures.any { !it.sameAs(pictures[0]) })
        assertEquals(View.VISIBLE, live().visibility)
    }

    @Test
    fun `an awake pet walks to both edges, a sleepy one stays`() {
        val walk = LiveScript.frames(IdleActivity.WINK, PetMood.HAPPY, compact = false)
        assertEquals(1f, walk.maxOf { it.shift })
        assertEquals(-1f, walk.minOf { it.shift })
        assertEquals(walk.first().shift, walk.last().shift)
        for (activity in IdleActivity.entries) for (mood in PetMood.entries) {
            val pictures = LiveScript.frames(activity, mood, compact = false).map { it.pose }.toSet().size
            assertTrue("$activity $mood: $pictures pictures", pictures <= 18)
        }
        assertEquals(1, LiveScript.frames(IdleActivity.LIE_ON_SIDE, PetMood.SLEEPY, compact = false).map { it.shift }.toSet().size)
    }

    private fun live(): ViewFlipper = view().findViewById(R.id.widget_live)

    private fun tap(mode: String) = PawsyWidgetProvider().onReceive(
        context,
        Intent(PawsyWidgetState.ACTION_WIDGET_REACT).putExtra(PawsyWidgetState.EXTRA_REACTION_TYPE, mode)
    )

    private fun save(message: String, reaction: ReactionType? = null, mood: PetMood? = null) = PawsyWidgetState.saveAndRefresh(
        context = context, title = "Mochi", message = message, badge = "", species = PetSpecies.GIRL,
        reactionType = reaction, mood = mood
    )

    private fun view(): View = shadowOf(manager).getViewFor(widgetId)
    private fun message() = view().findViewById<TextView>(R.id.widget_message).text.toString()
    private fun picture(): Bitmap? =
        (view().findViewById<ImageView>(R.id.widget_pet_image).drawable as? BitmapDrawable)?.bitmap

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out, label is '${message()}'" }
            Thread.sleep(20)
        }
    }
}
