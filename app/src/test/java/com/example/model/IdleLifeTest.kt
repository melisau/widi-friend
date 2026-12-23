package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class IdleLifeTest {
    private val cheerful = setOf(IdleActivity.WINK, IdleActivity.WAVE)

    @Test
    fun `an angry or sad pet never winks or waves by itself`() {
        for (mood in listOf(PetMood.GRUMPY, PetMood.SAD, PetMood.UNHAPPY, PetMood.SLEEPY)) {
            assertTrue("$mood", IdleLife.choicesFor(mood).none { it in cheerful })
        }
    }

    @Test
    fun `anger is visible in everything it does`() {
        for (reaction in listOf(PetPoseState(), PetPoseState(kissAmount = 1f), PetPoseState(hugAmount = 1f), PetPoseState(waveStrength = 1f))) {
            assertTrue(MoodEffects.applyMoodToPose(PetMood.GRUMPY, reaction, 1f).angryAmount > 0.5f)
        }
    }

    @Test
    fun `a free pet does everything, and rests at night`() {
        val random = Random(1)
        assertEquals(IdleActivity.entries.toSet(), List(500) { IdleLife.pick(PetMood.GREETING, random, 14) }.toSet())
        assertTrue(List(50) { IdleLife.pick(PetMood.GREETING, random, 2) }.all { it.isLying })
    }

    @Test
    fun `working stays at the desk and dancing goes on`() {
        val random = Random(2)
        assertEquals(setOf(IdleActivity.WORK_AT_DESK), List(30) { IdleLife.pick(PetMood.WORKING, random, 14, IdleActivity.WORK_AT_DESK) }.toSet())
        assertEquals(setOf(IdleActivity.DANCE, IdleActivity.SING), List(50) { IdleLife.pick(PetMood.DANCING, random, 14) }.toSet())
        val pose = IdleLife.pose(IdleActivity.WORK_AT_DESK, 1f, PetPoseState(), 0.3f)
        assertEquals(Seat.DESK, pose.seat)
        assertTrue(pose.sitAmount > 0.99f && pose.typeAmount > 0.99f)
    }

    @Test
    fun `the server gets only moods it knows`() {
        val known = setOf("HAPPY", "MOTIVATED", "UNHAPPY", "EXCITED", "NERVOUS", "SAD", "GRUMPY", "LOVED", "SLEEPY", "GREETING")
        assertTrue(PetMood.entries.all { it.serverName in known })
    }

    @Test
    fun `the widget keeps an activity until the quarter ends or somebody taps`() {
        val start = 1_000 * IdleLife.SLOT_MS
        val first = IdleLife.current(PetMood.HAPPY, start, 0)
        assertEquals(first, IdleLife.current(PetMood.HAPPY, start + IdleLife.SLOT_MS - 1, 0))
        assertTrue((1..20).map { IdleLife.current(PetMood.HAPPY, start, it) }.toSet().size > 3)
        assertTrue((1..20).map { IdleLife.current(PetMood.HAPPY, start + it * IdleLife.SLOT_MS, 0) }.toSet().size > 3)
    }

    @Test
    fun `gifts are in the hand, the water reminder brings water`() {
        assertEquals(HeldProp.WATER, HeldProp.forReaction(QuickWish.DRINK_WATER.suggestedReaction, QuickWish.DRINK_WATER.message))
        assertEquals(HeldProp.WATER, HeldProp.forReaction(ReactionType.TEA_COFFEE, "Hadi su iç"))
        assertEquals(HeldProp.TEA, HeldProp.forReaction(ReactionType.TEA_COFFEE, "Su: Tea?"))
        assertEquals(HeldProp.CHOCOLATE, HeldProp.forReaction(ReactionType.CHOCOLATE, null))
        assertFalse(HeldProp.forReaction(ReactionType.HUG, "water") != HeldProp.NONE)
    }
}
