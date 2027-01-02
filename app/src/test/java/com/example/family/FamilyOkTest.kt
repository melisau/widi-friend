package com.example.family

import android.app.Application
import android.content.Context
import android.content.Intent
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.Worker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.MainActivity
import com.example.R
import com.example.family.OkState.Step
import com.example.model.AvatarStyle
import com.example.model.FriendRequest
import com.example.model.PetSpecies
import com.example.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class FamilyOkTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val now = 1_800_000_000_000L

    /** Nobody answers by themselves: that takes a server. */
    @Before
    fun holdWork() {
        val idle = object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                object : Worker(appContext, workerParameters) {
                    override fun doWork() = Result.success()
                }
        }
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().setWorkerFactory(idle).build())
        FamilyOk.change(context) { OkState() }
    }

    private fun widgetText(state: OkState): String {
        val view = FamilyOkWidget.views(context, state).apply(context, FrameLayout(context))
        return view.findViewById<TextView>(R.id.family_ok_status).text.toString()
    }

    @Test
    fun `a tap is being sent, and a second one right after the answer changes nothing`() {
        FamilyOk.sync(context, hasFamily = true, okAt = null)
        FamilyOk.send(context, now)
        assertEquals(Step.SENDING, FamilyOk.state(context).step)

        FamilyOk.change(context) { OkState(hasFamily = true, okAt = now) }
        FamilyOk.send(context, now + 30_000)
        assertEquals(Step.READY, FamilyOk.state(context).step)
        FamilyOk.send(context, now + FamilyOk.MIN_GAP_MS)
        assertEquals(Step.SENDING, FamilyOk.state(context).step)
    }

    @Test
    fun `after a failure a tap tries again at once`() {
        FamilyOk.change(context) { OkState(hasFamily = true, okAt = now, step = Step.FAILED) }
        FamilyOk.send(context, now + 1_000)
        assertEquals(Step.SENDING, FamilyOk.state(context).step)
    }

    @Test
    fun `an older list from the server does not take the answer back, a newer one settles a failure`() {
        FamilyOk.change(context) { OkState(hasFamily = true, okAt = now, step = Step.FAILED) }
        FamilyOk.sync(context, hasFamily = true, okAt = now - 5_000)
        assertEquals(OkState(true, now, Step.FAILED), FamilyOk.state(context))
        FamilyOk.sync(context, hasFamily = true, okAt = now + 5_000)
        assertEquals(OkState(true, now + 5_000, Step.READY), FamilyOk.state(context))
        FamilyOk.sync(context, hasFamily = false, okAt = null)
        assertEquals(OkState(), FamilyOk.state(context))
    }

    @Test
    fun `the widget says what has happened, in Turkish`() {
        RuntimeEnvironment.setQualifiers("tr")
        assertEquals("Uygulamayı aç, ailene katıl", widgetText(OkState()))
        assertEquals("Aileme haber ver", widgetText(OkState(hasFamily = true)))
        assertEquals("Gönderiliyor…", widgetText(OkState(true, now, Step.SENDING)))
        assertEquals("Gönderilemedi. Tekrar dokun.", widgetText(OkState(true, now, Step.FAILED)))
        val told = widgetText(OkState(true, now))
        assertTrue(told, told.startsWith("Ailen haberdar: ") && told.contains(Regex("\\d:\\d\\d")))
    }

    @Test
    fun `a tap on the widget tells the family, without one it opens the app`() {
        fun tap(state: OkState) =
            FamilyOkWidget.views(context, state).apply(context, FrameLayout(context)).performClick()
        tap(OkState())
        assertEquals(MainActivity::class.java.name, shadowOf(context).nextStartedActivity.component!!.className)
        tap(OkState(hasFamily = true))
        assertEquals(FamilyOkWidget.ACTION_OK, shadowOf(context).broadcastIntents.last().action)

        FamilyOk.sync(context, hasFamily = true, okAt = null)
        FamilyOkWidget().onReceive(context, Intent(FamilyOkWidget.ACTION_OK))
        assertEquals(Step.SENDING, FamilyOk.state(context).step)
    }

    @Test
    fun `a card is outdated only when the look has changed`() {
        val profile = UserProfile(userId = "me", displayName = "Gran", petName = "Lulu", petSpecies = "LULU", friendCode = "AAA111")
        val card = FamilyMember(
            uid = "me", petName = "Lulu", petSpecies = "LULU", ownerLabel = "Gran",
            avatarStyle = AvatarStyle.defaultFor(PetSpecies.LULU).encode()
        )
        assertFalse(card.isOutdated(profile))
        assertTrue(card.isOutdated(profile.copy(petName = "Lola")))
        assertTrue(card.isOutdated(profile.copy(displayName = "Grandma")))
    }

    @Test
    fun `codes are as the rules want them and not the same twice`() {
        val code = FamilyRepository.newCode()
        assertTrue(code, code.matches(Regex("[A-HJ-NP-Z2-9]{8}")))
        assertNotEquals(code, FamilyRepository.newCode())
    }

    @Test
    fun `whom a block hides is gone at once`() {
        val group = FamilyGroup(
            Family(code = "AHMET234"), listOf(FamilyMember(uid = "me"), FamilyMember(uid = "max")),
            listOf(FriendRequest(fromUid = "zoe"))
        )
        assertEquals(listOf("me"), group.without(setOf("max", "zoe")).members.map { it.uid })
        assertEquals(0, group.without(setOf("max", "zoe")).requests.size)
    }
}
