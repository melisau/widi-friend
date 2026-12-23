package com.example.model

import com.example.model.CharacterRig.Companion.smooth
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** What a character does by itself while nobody asks it for anything. */
enum class IdleActivity {
    STAND, LOOK_AROUND, WINK, WAVE, HANDS_ON_HIPS, LEAN_LEFT, LEAN_RIGHT, TURN_AWAY, DRINK_WATER,
    LIE_ON_BACK, LIE_ON_FRONT, LIE_ON_SIDE;

    val isLying: Boolean get() = this == LIE_ON_BACK || this == LIE_ON_FRONT || this == LIE_ON_SIDE
}

/**
 * Chooses and poses the idle activities. The mood decides which ones are possible, so an angry
 * character sulks and never winks; the free mood ([PetMood.GREETING]) may do anything.
 */
object IdleLife {

    /** The widget keeps an activity this long. */
    const val SLOT_MS = 15 * 60 * 1000L

    fun choicesFor(mood: PetMood?): List<IdleActivity> = when (mood) {
            PetMood.GRUMPY -> listOf(IdleActivity.HANDS_ON_HIPS, IdleActivity.HANDS_ON_HIPS, IdleActivity.TURN_AWAY, IdleActivity.LEAN_LEFT, IdleActivity.LEAN_RIGHT, IdleActivity.STAND)
            PetMood.SLEEPY -> listOf(IdleActivity.LIE_ON_BACK, IdleActivity.LIE_ON_FRONT, IdleActivity.LIE_ON_SIDE, IdleActivity.LIE_ON_SIDE, IdleActivity.LEAN_LEFT, IdleActivity.LEAN_RIGHT)
            PetMood.SAD, PetMood.UNHAPPY -> listOf(IdleActivity.STAND, IdleActivity.LEAN_LEFT, IdleActivity.LEAN_RIGHT, IdleActivity.LIE_ON_FRONT, IdleActivity.TURN_AWAY)
            PetMood.NERVOUS -> listOf(IdleActivity.LOOK_AROUND, IdleActivity.LOOK_AROUND, IdleActivity.STAND, IdleActivity.DRINK_WATER)
            PetMood.EXCITED, PetMood.MOTIVATED -> listOf(IdleActivity.WINK, IdleActivity.WAVE, IdleActivity.HANDS_ON_HIPS, IdleActivity.STAND, IdleActivity.DRINK_WATER)
            PetMood.HAPPY, PetMood.LOVED, null -> listOf(IdleActivity.STAND, IdleActivity.WINK, IdleActivity.WAVE, IdleActivity.HANDS_ON_HIPS, IdleActivity.LOOK_AROUND, IdleActivity.LEAN_LEFT, IdleActivity.LEAN_RIGHT, IdleActivity.DRINK_WATER)
            PetMood.GREETING -> IdleActivity.entries
        }

    fun pick(mood: PetMood?, random: Random, hour: Int, previous: IdleActivity? = null): IdleActivity {
        var choices = choicesFor(mood)
        // Somebody who may do anything gets tired at night.
        if (mood == PetMood.GREETING && (hour >= 23 || hour < 7)) choices = choices.filter { it.isLying }
        return choices.filter { it != previous }.random(random)
    }

    /**
     * The widget's activity: the same one for every redraw within a quarter of an hour, until
     * [taps] changes.
     */
    fun current(mood: PetMood?, now: Long, taps: Int): IdleActivity {
        val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return pick(mood, Random(now / SLOT_MS * 1_009 + taps), hour)
    }

    /**
     * [base] while it is doing [activity]. [amount] runs 0..1 while it begins and 1..0 while it ends
     * ([ending]); [phase] is an endless 0..2*PI loop.
     */
    fun pose(activity: IdleActivity, amount: Float, base: PetPoseState, phase: Float, ending: Boolean = false): PetPoseState {
        val a = smooth(amount)
        if (a <= 0f) return base
        return when (activity) {
            IdleActivity.STAND -> base
            IdleActivity.LOOK_AROUND -> base.copy(yawDeg = base.yawDeg + sin(phase) * 38f * a, lookX = base.lookX + sin(phase) * 0.6f * a)
            IdleActivity.WINK -> base.copy(winkAmount = a, yawDeg = base.yawDeg + 10f * a)
            IdleActivity.WAVE -> base.copy(waveStrength = a, wavePhase = phase * 3f)
            IdleActivity.HANDS_ON_HIPS -> base.copy(hipsAmount = a, yawDeg = base.yawDeg + sin(phase) * 8f * a)
            IdleActivity.TURN_AWAY -> base.copy(hipsAmount = a, yawDeg = base.yawDeg + 148f * a)
            IdleActivity.DRINK_WATER -> base.copy(
                prop = HeldProp.WATER, holdAmount = a, yawDeg = base.yawDeg + 16f * a,
                sipAmount = smooth((sin(phase) - 0.1f) / 0.5f) * a
            )
            IdleActivity.LEAN_LEFT, IdleActivity.LEAN_RIGHT -> {
                val side = if (activity == IdleActivity.LEAN_LEFT) -1f else 1f
                // It walks to the edge first and only leans over when it is there.
                val walk = smooth(amount / 0.75f)
                val lean = smooth((amount - 0.70f) / 0.30f)
                val heading = (if (ending) -side else side) * 62f * smooth(sin(walk * PI.toFloat()) * 1.6f)
                base.copy(
                    walkX = base.walkX * (1f - walk) + side * walk,
                    hopOffset = base.hopOffset * (1f - lean),
                    walkCycle = if (walk < 1f) walk * 15f else base.walkCycle,
                    leanAmount = side * lean,
                    yawDeg = base.yawDeg + heading - side * 30f * lean
                )
            }
            IdleActivity.LIE_ON_BACK, IdleActivity.LIE_ON_FRONT, IdleActivity.LIE_ON_SIDE -> {
                val yaw = when (activity) {
                    IdleActivity.LIE_ON_BACK -> 78f   // head to the left, face up
                    IdleActivity.LIE_ON_FRONT -> -58f // head to the left, face down and to the viewer
                    else -> 0f
                }
                base.copy(
                    lieAmount = a,
                    yawDeg = base.yawDeg * (1f - a) + yaw * a,
                    blinkAmount = maxOf(base.blinkAmount, smooth((a - 0.5f) * 2f)),
                    squashY = base.squashY + (1f - base.squashY) * a + abs(sin(phase)) * 0.012f * a,
                    hopOffset = base.hopOffset * (1f - a)
                )
            }
        }
    }
}
