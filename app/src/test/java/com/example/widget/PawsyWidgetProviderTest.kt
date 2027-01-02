package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.os.PowerManager
import android.view.View
import android.widget.Chronometer
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextClock
import android.widget.TextView
import android.widget.ViewFlipper
import androidx.test.core.app.ApplicationProvider
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.R
import com.example.data.LovedOnes
import com.example.model.FriendLink
import com.example.model.IdleActivity
import com.example.model.PetHome
import com.example.model.PetInteraction
import com.example.model.PetMood
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.WeatherEffect
import com.example.pomodoro.Pomodoro
import com.example.pomodoro.PomodoroPlan
import com.example.data.DaysTogether
import com.example.model.CalendarDay
import com.example.model.FriendDays
import com.example.model.dayNumber
import com.example.reminders.Reminder
import com.example.reminders.ReminderKind
import com.example.reminders.Reminders
import com.example.visits.VisitReplies
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowAppWidgetManager

/** Robolectric ignores partial updates; the real phone applies them to the views that are there. */
@Implements(AppWidgetManager::class)
class PartialUpdates : ShadowAppWidgetManager() {
    @Implementation
    fun partiallyUpdateAppWidget(ids: IntArray, views: RemoteViews) = updateAppWidget(ids, views)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // otherwise every picture is empty and all are equal
class PawsyWidgetProviderTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = AppWidgetManager.getInstance(context)
    private var widgetId = 0

    @Before
    fun placeWidget() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        // Power saving skips the motion, so a tap goes straight to its resting picture.
        shadowOf(context.getSystemService(Context.POWER_SERVICE) as PowerManager).setIsPowerSaveMode(true)
        widgetId = shadowOf(manager).createWidget(PawsyWidgetProvider::class.java, R.layout.widget_pawsy)
        save("Hello")
        waitFor { message() == "Hello" }
    }

    /** All tests share the drawing thread, so nothing may be left on it for the next one. */
    @After
    fun finishDrawing() {
        PawsyWidgetProvider.cancelAnimation()
        waitUntilDrawn()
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
        waitUntilDrawn()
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
        val coffee = picture()!!
        tap(PawsyWidgetState.MODE_WAVE)
        waitFor { picture() !== coffee }
        val after = PawsyWidgetState.read(context)
        assertTrue(after.isVisit)
        assertEquals(visit.message, after.message)
        assertEquals(visit.mood to visit.visitorMood, after.mood to after.visitorMood)
        assertEquals("Pip: Don't forget to drink water!", message())
        assertTrue("They stop drinking", !coffee.sameAs(picture()))

        // Sleep and Rest last, and only the owner's character does them
        val calm = picture()!!
        tap(PawsyWidgetState.MODE_SLEEP)
        waitFor { picture() !== calm }
        val asleep = picture()!!
        assertTrue(!calm.sameAs(asleep))
        assertEquals(IdleActivity.LIE_ON_SIDE, PawsyWidgetState.read(context).activity(System.currentTimeMillis()))
        val visitorsHalf = { b: Bitmap -> Bitmap.createBitmap(b, 0, 60, 230, 160) }
        assertTrue(visitorsHalf(calm).sameAs(visitorsHalf(asleep)))
        tap(PawsyWidgetState.MODE_WALK)
        waitFor { picture() !== asleep }
        assertTrue(calm.sameAs(picture()))
    }

    @Test
    fun `the four buttons answer the visitor, once for quick taps`() {
        val visit = PetInteraction(
            id = "v1", senderUid = "pip_uid", recipientUid = "me_uid", senderPetName = "Pip", senderPetSpecies = "BOY", type = "TEA_COFFEE"
        )
        PawsyWidgetState.saveVisit(context, visit, host = null)
        for (local in listOf(PawsyWidgetState.MODE_REST, PawsyWidgetState.MODE_SLEEP, PawsyWidgetState.MODE_WALK, PawsyWidgetState.MODE_TURN, PawsyWidgetState.MODE_CLEAN)) tap(local)
        // Touching the characters knocks on this phone only
        tap(PawsyWidgetState.MODE_KNOCK, fromPicture = true)
        assertEquals(emptyList<WorkInfo>(), replies("pip_uid"))

        tap(PawsyWidgetState.MODE_WAVE)
        tap(PawsyWidgetState.MODE_WAVE)
        tap(PawsyWidgetState.MODE_KISS)
        val waiting = replies("pip_uid").filter { !it.state.isFinished }
        assertEquals(1, waiting.size)
        assertEquals(NetworkType.CONNECTED, waiting[0].constraints.requiredNetworkType)
        assertEquals(VisitReplies.SETTLE_MS, waiting[0].initialDelayMillis)
        assertTrue("The visitor stays", PawsyWidgetState.read(context).run { isVisit && visitOver })

        val sent = listOf(PawsyWidgetState.MODE_WAVE, PawsyWidgetState.MODE_KISS, PawsyWidgetState.MODE_KNOCK, PawsyWidgetState.MODE_ANGRY)
            .map { VisitReplies.of(PawsyWidgetState.read(context), it)!! }
        assertEquals(listOf(ReactionType.GREETING, ReactionType.KISS, ReactionType.VISIT, ReactionType.ANGRY), sent.map { it.type })
        assertEquals(setOf(listOf("v1", "pip_uid", "Pip", "me_uid")), sent.map { listOf(it.visitId, it.friendUid, it.friendPetName, it.ownUid) }.toSet())
    }

    @Test
    fun `without a visitor the buttons stay on this phone`() {
        fun nothingLeaves() {
            tap(PawsyWidgetState.MODE_KISS)
            assertNull(PawsyWidgetState.read(context).visitor)
            assertNull(VisitReplies.of(PawsyWidgetState.read(context), PawsyWidgetState.MODE_KISS))
            assertEquals(emptyList<WorkInfo>(), replies("pip_uid"))
        }
        nothingLeaves()
        // The visit is over
        val visit = PetInteraction(id = "v1", senderUid = "pip_uid", recipientUid = "me_uid", senderPetName = "Pip")
        PawsyWidgetState.saveVisit(context, visit, host = null)
        assertEquals("v1", PawsyWidgetState.read(context).visitor?.visitId)
        save("Home again")
        nothingLeaves()
        // The own character is away
        PawsyWidgetState.saveAndRefresh(
            context = context, title = "Mochi → Pip", message = "Hi", badge = "", species = PetSpecies.GIRL,
            reactionType = ReactionType.HUG, isDualScene = true, companionSpecies = PetSpecies.BOY, ownIsVisitor = true
        )
        nothingLeaves()
    }

    @Test
    fun `without a tap the coffee ends after a quarter of an hour`() {
        val visit = PetInteraction(id = "v", senderPetName = "Pip", senderPetSpecies = "BOY", type = "TEA_COFFEE", note = "Coffee?")
        PawsyWidgetState.saveVisit(context, visit, host = null)
        PawsyWidgetState.endVisitWhenDue(context, screenOn = true, now = 1_000_000L)
        assertTrue(!PawsyWidgetState.read(context).visitOver)
        PawsyWidgetState.endVisitWhenDue(context, screenOn = false, now = 1_900_000L)
        assertTrue(PawsyWidgetState.read(context).run { isVisit && visitOver })
        PawsyWidgetState.saveVisit(context, visit.copy(id = "w"), host = null)
        assertTrue(!PawsyWidgetState.read(context).visitOver)
    }

    @Test
    fun `a reminder shows with its answers, also in the night and during a visit`() {
        fun buttons() = listOf(R.id.widget_btn_done, R.id.widget_btn_later).map { view().findViewById<View>(it).visibility }.toSet()
        fun remind(): Reminder {
            val reminder = Reminder.suggestion(ReminderKind.MEDICINE).copy(text = "Vitamin D")
            Reminders.save(context, reminder)
            // As if its time had come right now
            val now = System.currentTimeMillis()
            Reminders.prefs(context).edit().putString("waiting", """[{"id":"${reminder.id}","at":$now,"from":$now}]""").apply()
            PawsyWidgetState.refreshAll(context)
            return reminder
        }
        save("Sleeping", mood = PetMood.SLEEPY)
        waitFor { message() == "Sleeping" }
        assertEquals(setOf(View.GONE), buttons())
        val first = remind()
        waitFor { message() == "Mochi: Vitamin D" }
        assertEquals(setOf(View.VISIBLE), buttons())
        assertNull("awake", PawsyWidgetState.read(context).at(System.currentTimeMillis()).mood)

        tap(PawsyWidgetState.MODE_KISS)
        waitUntilDrawn()
        assertEquals("The reminder comes back after a tap", "Mochi: Vitamin D", message())
        Reminders.done(context, first.id)
        waitFor { message() == "Mochi: Well done!" }
        assertEquals(setOf(View.GONE), buttons())

        val visit = PetInteraction(id = "v", senderPetName = "Pip", senderPetSpecies = "BOY", type = "TEA_COFFEE", note = "Coffee?")
        PawsyWidgetState.saveVisit(context, visit, host = null)
        waitFor { message() == "Pip: Coffee?" }
        val second = remind()
        waitFor { message() == "Mochi: Vitamin D" }
        assertTrue(PawsyWidgetState.read(context).isVisit)
        Reminders.done(context, second.id)
        waitFor { message() == "Pip: Coffee?" }
        for (reminder in Reminders.all(context)) Reminders.remove(context, reminder.id)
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
            waitUntilDrawn()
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
        waitUntilDrawn()
        val pictures = List(live().childCount) { ((live().getChildAt(it) as ImageView).drawable as BitmapDrawable).bitmap }
        assertEquals(20, pictures.size)
        assertTrue(pictures.any { !it.sameAs(pictures[0]) })
        assertEquals(View.VISIBLE, live().visibility)
    }

    @Test
    fun `the weather moves around the pet and goes away again`() {
        shadowOf(context.getSystemService(Context.POWER_SERVICE) as PowerManager).setIsPowerSaveMode(false)
        fun loop(id: Int) = view().findViewById<ViewFlipper>(id)
        // An empty loop finishes its old interval first, so a long one would freeze new weather.
        assertTrue(loop(R.id.widget_weather_front).flipInterval <= 1000)
        assertTrue(loop(R.id.widget_weather_back).flipInterval <= 1000)
        for ((effect, id) in listOf(
            WeatherEffect.SNOW to R.id.widget_weather_front,
            WeatherEffect.RAIN to R.id.widget_weather_front,
            WeatherEffect.SUN to R.id.widget_weather_back,
            WeatherEffect.CLOUDS to R.id.widget_weather_back,
            WeatherEffect.MOON to R.id.widget_weather_back
        )) {
            PawsyWidgetState.setWeatherEffect(context, effect)
            save("$effect")
            waitFor { message() == "$effect" }
            waitUntilDrawn()
            val pictures = List(loop(id).childCount) { ((loop(id).getChildAt(it) as ImageView).drawable as BitmapDrawable).bitmap }
            assertEquals("$effect", 12, pictures.size)
            assertTrue("$effect moves", !pictures[0].sameAs(pictures[1]))
            assertEquals(View.VISIBLE, loop(id).visibility)
        }
        PawsyWidgetState.setWeatherEffect(context, WeatherEffect.NONE)
        save("Clear")
        waitFor { message() == "Clear" }
        waitUntilDrawn()
        assertEquals(0, loop(R.id.widget_weather_back).childCount + loop(R.id.widget_weather_front).childCount)
    }

    @Test
    fun `rest and sleep last until another button or a new mood`() {
        fun resting() = PawsyWidgetState.read(context).resting
        tap(PawsyWidgetState.MODE_REST)
        waitFor { message() == "Mochi is resting" }
        assertEquals(IdleActivity.LEAN_LEFT, resting())
        tap(PawsyWidgetState.MODE_REST)
        assertEquals(IdleActivity.LEAN_RIGHT, resting())
        tap(PawsyWidgetState.MODE_SLEEP)
        waitFor { message() == "Mochi: Zzz..." }
        assertTrue(resting()!!.isLying)
        save("Same mood")
        assertTrue(resting()!!.isLying)
        save("New mood", mood = PetMood.GRUMPY)
        assertNull(resting())
        tap(PawsyWidgetState.MODE_SLEEP)
        tap(PawsyWidgetState.MODE_WAVE)
        assertNull(resting())
        assertNotNull(view().findViewById<View>(R.id.widget_btn_rest))
        assertNotNull(view().findViewById<View>(R.id.widget_btn_sleep))
        val places = LiveScript.frames(IdleActivity.LEAN_LEFT, PetMood.HAPPY, compact = false, stays = true).map { it.shift }
        assertEquals(setOf(-1f), places.toSet())
    }

    @Test
    fun `a chosen mood shows at once, and cleaning ends by itself`() {
        fun activity() = PawsyWidgetState.read(context).activity(System.currentTimeMillis())
        for (mood in PetMood.selectableMoods.shuffled()) {
            save("$mood", mood = mood)
            assertEquals(com.example.model.IdleLife.typical(mood), activity())
        }
        save("Busy", mood = PetMood.WORKING)
        repeat(3) {
            tap(PawsyWidgetState.MODE_CLEAN)
            assertEquals(IdleActivity.WORK_AT_DESK, activity())
        }
        waitFor { message() == "Mochi cleans your screen!" }
        assertNotNull(view().findViewById<View>(R.id.widget_btn_clean))
        assertEquals(1, LiveScript.frames(IdleActivity.WORK_AT_DESK, PetMood.WORKING, compact = false).map { it.shift }.toSet().size)
    }

    @Test
    fun `visits are looked for regularly until the owner signs out`() {
        fun states(name: String) = WorkManager.getInstance(context).getWorkInfosForUniqueWork(name).get().map { it.state }
        com.example.visits.VisitChecks.start(context)
        com.example.visits.VisitChecks.start(context)
        assertEquals(listOf(WorkInfo.State.ENQUEUED), states("visit_check"))
        com.example.visits.VisitChecks.stop(context)
        assertEquals(listOf(WorkInfo.State.CANCELLED), states("visit_check"))
    }

    @Test
    fun `a visitor leaves an hour after the screen was on`() {
        val hour = 60 * 60 * 1000L
        save("At home", mood = PetMood.WORKING)
        val home = PawsyWidgetState.home(context)!!
        val visit = PetInteraction(id = "v", senderPetName = "Pip", senderPetSpecies = "BOY", type = "HUG", note = "Hi!")
        PawsyWidgetState.saveVisit(context, visit, host = null)
        assertTrue(PawsyWidgetState.read(context).isVisit)
        assertEquals(PetSpecies.GIRL, PawsyWidgetState.read(context).companionSpecies)
        assertEquals(home, PawsyWidgetState.home(context))
        PawsyWidgetState.endVisitWhenDue(context, screenOn = false, now = 1 * hour)
        PawsyWidgetState.endVisitWhenDue(context, screenOn = false, now = 9 * hour)
        PawsyWidgetState.endVisitWhenDue(context, screenOn = true, now = 10 * hour)
        PawsyWidgetState.endVisitWhenDue(context, screenOn = true, now = 10 * hour + hour / 2)
        assertTrue(PawsyWidgetState.read(context).isVisit)
        PawsyWidgetState.endVisitWhenDue(context, screenOn = false, now = 11 * hour)
        val after = PawsyWidgetState.read(context)
        assertTrue(!after.isVisit)
        assertEquals("Mochi", after.title)
        assertEquals(PetMood.WORKING, after.mood)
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

    private fun tap(mode: String, fromPicture: Boolean = false) = PawsyWidgetProvider().onReceive(
        context,
        Intent(PawsyWidgetState.ACTION_WIDGET_REACT)
            .putExtra(PawsyWidgetState.EXTRA_REACTION_TYPE, mode)
            .putExtra(PawsyWidgetState.EXTRA_FROM_PICTURE, fromPicture)
    )

    private fun replies(friendUid: String): List<WorkInfo> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(VisitReplies.workName(friendUid)).get()

    private fun save(message: String, reaction: ReactionType? = null, mood: PetMood? = null) = PawsyWidgetState.saveAndRefresh(
        context = context, title = "Mochi", message = message, badge = "", species = PetSpecies.GIRL,
        reactionType = reaction, mood = mood, chosenNow = mood != null // or the hour of the test decides
    )

    private fun pomodoro() = view().findViewById<Chronometer>(R.id.widget_pomodoro)

    private fun beside(): View = view().findViewById(R.id.widget_loved_one)
    private fun besideName() = view().findViewById<TextView>(R.id.widget_loved_one_name).text.toString()
    private fun clock() = view().findViewById<TextClock>(R.id.widget_loved_one_clock)

    /** Somebody who lives three and a half hours ahead of UTC. */
    private fun chooseMum(mood: PetMood = PetMood.SAD) = LovedOnes.choose(
        context, "me", FriendLink(friendUid = "mum", petName = "Luna", petSpecies = "GIRL"),
        PetHome(petName = "Luna", petSpecies = "GIRL", mood = mood.name, utcOffset = 210, updatedAt = Timestamp.now())
    )

    @Test
    @Config(shadows = [PartialUpdates::class])
    fun `a loved one stays next to the stage with name, clock and mood`() {
        assertEquals(View.GONE, beside().visibility)
        chooseMum()
        waitUntilDrawn()
        assertEquals(View.VISIBLE, beside().visibility)
        assertEquals("Luna", besideName())
        assertEquals("GMT+03:30", clock().timeZone)
        assertEquals("HH:mm, 'sad'", clock().format24Hour.toString())
        assertEquals("h:mm a, 'sad'", clock().format12Hour.toString())
        assertEquals("Power saving: one still picture", 1, lovedOneLive().childCount)
        assertEquals("The stage is narrower", 560, picture()!!.width)

        val before = picture()
        LovedOnes.rename(context, " Mum ")
        waitUntilDrawn()
        assertEquals("Mum", besideName())
        assertSame("Typing draws nothing again", before, picture())
        assertEquals(1, lovedOneLive().childCount)

        shadowOf(context.getSystemService(Context.POWER_SERVICE) as PowerManager).setIsPowerSaveMode(false)
        for (mood in PetMood.entries) {
            chooseMum(mood)
            waitUntilDrawn()
            val pictures = List(lovedOneLive().childCount) { ((lovedOneLive().getChildAt(it) as ImageView).drawable as BitmapDrawable).bitmap }
            assertTrue("$mood moves", pictures.any { !it.sameAs(pictures[0]) })
        }

        LovedOnes.forget(context)
        waitUntilDrawn()
        assertEquals(View.GONE, beside().visibility)
        assertEquals(0, lovedOneLive().childCount)
    }

    @Test
    fun `a loved one without a known clock shows the mood alone`() {
        LovedOnes.choose(
            context, "me", FriendLink(friendUid = "mum", petName = "Luna"),
            PetHome(petName = "Luna", mood = "SAD", updatedAt = Timestamp.now())
        )
        waitUntilDrawn()
        assertEquals("'sad'", clock().format24Hour.toString())
        // Nothing shared at all
        LovedOnes.choose(context, "me", FriendLink(friendUid = "dad", petName = "Leo"), home = null)
        waitUntilDrawn()
        assertEquals("Leo", besideName())
        assertEquals(View.GONE, clock().visibility)
    }

    @Test
    fun `during a visit nobody is on the widget twice`() {
        chooseMum()
        fun visitOf(uid: String) = PetInteraction(id = "v_$uid", senderUid = uid, recipientUid = "me", senderPetName = uid, senderPetSpecies = "BOY", type = "HUG")
        fun besides() = PawsyWidgetState.read(context).let { now -> listOf(false, true).map { now.beside(compact = it)?.uid } }
        assertEquals(listOf("mum", "mum"), besides())
        PawsyWidgetState.saveVisit(context, visitOf("mum"), host = null)
        assertEquals(listOf(null, null), besides())
        PawsyWidgetState.saveVisit(context, visitOf("pip"), host = null)
        assertEquals(listOf("mum", null), besides())
        waitUntilDrawn()
        assertEquals(560, picture()!!.width)
        save("Home again")
        assertEquals(listOf("mum", "mum"), besides())
    }

    private fun lovedOneLive(): ViewFlipper = view().findViewById(R.id.widget_loved_one_live)

    @Test
    @Config(shadows = [PartialUpdates::class])
    fun `a running pomodoro counts down next to the label`() {
        assertEquals(View.GONE, pomodoro().visibility)
        val before = picture()
        Pomodoro.start(context, PomodoroPlan(focus = 50, shortBreak = 10))
        waitUntilDrawn()
        assertEquals(View.VISIBLE, pomodoro().visibility)
        assertTrue(pomodoro().isCountDown)
        assertTrue(pomodoro().text.toString(), Regex("Focus (50:00|49:5\\d)").matches(pomodoro().text))
        assertSame("The character goes on undisturbed", before, picture())

        save("Changed")
        waitFor { message() == "Changed" }
        waitUntilDrawn()
        assertEquals("It stays when the character is drawn again", View.VISIBLE, pomodoro().visibility)

        Pomodoro.pause(context)
        waitUntilDrawn()
        assertTrue(pomodoro().text.toString(), pomodoro().text.startsWith("Paused "))
        Pomodoro.resume(context)
        Pomodoro.skip(context)
        waitUntilDrawn()
        assertTrue(pomodoro().text.toString(), pomodoro().text.startsWith("Break "))
        Pomodoro.stop(context)
        waitUntilDrawn()
        assertEquals(View.GONE, pomodoro().visibility)
    }

    private fun countdown() = view().findViewById<TextView>(R.id.widget_countdown)
    private fun reunionIn(days: Int) = CalendarDay.of(dayNumber(System.currentTimeMillis()) + days).encode()

    @Test
    @Config(shadows = [PartialUpdates::class], qualifiers = "tr")
    fun `counts down to the reunion next to the label`() {
        assertEquals(View.GONE, countdown().visibility)
        val before = picture()
        DaysTogether.save(context, "me", listOf(FriendDays("leo", "Leo", reunion = reunionIn(12))))
        waitUntilDrawn()
        assertEquals(View.VISIBLE, countdown().visibility)
        assertEquals("Kavuşmaya 12 gün", countdown().text.toString())
        assertEquals("Leo: Kavuşmaya 12 gün", countdown().contentDescription)
        assertSame("The character goes on undisturbed", before, picture())

        save("Changed")
        waitFor { message() == "Changed" }
        waitUntilDrawn()
        assertEquals("It stays when the character is drawn again", View.VISIBLE, countdown().visibility)

        Pomodoro.start(context, PomodoroPlan())
        waitUntilDrawn()
        assertEquals("A pomodoro needs the place", View.GONE, countdown().visibility)
        Pomodoro.stop(context)
        waitUntilDrawn()
        assertEquals(View.VISIBLE, countdown().visibility)

        DaysTogether.save(context, "me", emptyList())
        waitUntilDrawn()
        assertEquals(View.GONE, countdown().visibility)
    }

    private fun view(): View = shadowOf(manager).getViewFor(widgetId)
    private fun message() = view().findViewById<TextView>(R.id.widget_message).text.toString()
    private fun picture(): Bitmap? =
        (view().findViewById<ImageView>(R.id.widget_pet_image).drawable as? BitmapDrawable)?.bitmap

    /** The label is set before the pictures, so wait for the end of the drawing thread's queue. */
    private fun waitUntilDrawn() {
        val idle = CountDownLatch(1)
        PawsyWidgetProvider.updateWidgets(context, manager, intArrayOf()) { idle.countDown() }
        assertTrue(idle.await(20, TimeUnit.SECONDS))
    }

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out, label is '${message()}'" }
            Thread.sleep(20)
        }
    }
}
