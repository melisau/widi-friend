package com.example.model

import com.example.model.CharacterRig.Companion.smooth
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** What a character does by itself while nobody asks it for anything. */
enum class IdleActivity {
    STAND, LOOK_AROUND, WINK, WAVE, HANDS_ON_HIPS, LEAN_LEFT, LEAN_RIGHT, TURN_AWAY, DRINK_WATER,
    LIE_ON_BACK, LIE_ON_FRONT, LIE_ON_SIDE, SIT_ON_SOFA, WORK_AT_DESK, DANCE, SING, CLEAN_SCREEN, STRETCH;

    /** Goes to a fixed place first, which takes a moment. */
    val walksThere: Boolean get() = this == LEAN_LEFT || this == LEAN_RIGHT || seat != Seat.NONE
    val seat: Seat get() = when (this) {
        SIT_ON_SOFA -> Seat.SOFA
        WORK_AT_DESK -> Seat.DESK
        else -> Seat.NONE
    }

    val isLying: Boolean get() = this == LIE_ON_BACK || this == LIE_ON_FRONT || this == LIE_ON_SIDE
}

/**
 * Chooses and poses the idle activities. The mood decides which ones are possible, so an angry
 * character sulks and never winks; the free mood ([PetMood.GREETING]) may do anything.
 */
object IdleLife {

    /** The widget keeps an activity this long. */
    const val SLOT_MS = 15 * 60 * 1000L

    /** The first one is the most typical: it shows a newly chosen mood at once. */
    fun choicesFor(mood: PetMood?): List<IdleActivity> = when (mood) {
        PetMood.GRUMPY -> listOf(IdleActivity.HANDS_ON_HIPS, IdleActivity.HANDS_ON_HIPS, IdleActivity.TURN_AWAY, IdleActivity.LEAN_LEFT, IdleActivity.LEAN_RIGHT, IdleActivity.STAND)
        PetMood.SLEEPY -> listOf(IdleActivity.LIE_ON_SIDE, IdleActivity.LIE_ON_SIDE, IdleActivity.LIE_ON_BACK, IdleActivity.LIE_ON_FRONT)
        PetMood.SAD, PetMood.UNHAPPY -> listOf(IdleActivity.SIT_ON_SOFA, IdleActivity.STAND, IdleActivity.LEAN_LEFT, IdleActivity.LEAN_RIGHT, IdleActivity.LIE_ON_FRONT, IdleActivity.TURN_AWAY)
        PetMood.NERVOUS -> listOf(IdleActivity.LOOK_AROUND, IdleActivity.LOOK_AROUND, IdleActivity.STAND, IdleActivity.DRINK_WATER, IdleActivity.CLEAN_SCREEN)
        PetMood.EXCITED -> listOf(IdleActivity.DANCE, IdleActivity.WAVE, IdleActivity.WINK, IdleActivity.STAND, IdleActivity.DRINK_WATER)
        PetMood.MOTIVATED -> listOf(IdleActivity.HANDS_ON_HIPS, IdleActivity.CLEAN_SCREEN, IdleActivity.WINK, IdleActivity.WAVE, IdleActivity.STAND, IdleActivity.DRINK_WATER)
        PetMood.LOVED -> listOf(IdleActivity.SIT_ON_SOFA, IdleActivity.WINK, IdleActivity.WAVE, IdleActivity.STAND, IdleActivity.LEAN_LEFT, IdleActivity.LEAN_RIGHT)
        PetMood.WORKING -> listOf(IdleActivity.WORK_AT_DESK)
        PetMood.DANCING -> listOf(IdleActivity.DANCE, IdleActivity.SING)
        PetMood.WAKING -> listOf(IdleActivity.STRETCH, IdleActivity.STRETCH, IdleActivity.SIT_ON_SOFA, IdleActivity.DRINK_WATER)
        PetMood.HAPPY, null -> listOf(IdleActivity.WAVE, IdleActivity.STAND, IdleActivity.WINK, IdleActivity.HANDS_ON_HIPS, IdleActivity.LOOK_AROUND, IdleActivity.LEAN_LEFT, IdleActivity.LEAN_RIGHT, IdleActivity.DRINK_WATER, IdleActivity.SIT_ON_SOFA, IdleActivity.CLEAN_SCREEN)
        PetMood.GREETING -> IdleActivity.entries
    }

    fun typical(mood: PetMood?): IdleActivity = choicesFor(mood).first()

    fun pick(mood: PetMood?, random: Random, previous: IdleActivity? = null): IdleActivity {
        val choices = choicesFor(mood)
        return choices.filter { it != previous }.ifEmpty { choices }.random(random)
    }

    /**
     * The widget's activity: the same one for every redraw within a quarter of an hour, until
     * [taps] changes.
     */
    fun current(mood: PetMood?, now: Long, taps: Int): IdleActivity =
        pick(mood, Random(now / SLOT_MS * 1_009 + taps))

    /**
     * Waves with one hand, or taps on the glass of the screen, and shows with the other one what it
     * is about. Water also gets a sip.
     */
    fun remindPose(prop: HeldProp, phase: Float): PetPoseState {
        val sip = if (prop == HeldProp.WATER) smooth((sin(phase) - 0.35f) / 0.4f) else 0f
        // In the other half of the loop
        val tap = smooth((-sin(phase) - 0.25f) / 0.3f)
        return PetPoseState(
            yawDeg = 6f - 28f * sip, prop = prop, propOnLeft = true, holdAmount = 1f, sipAmount = sip,
            visitAmount = tap, particleProgress = if (tap > 0.9f) ((phase - PI.toFloat()) / PI.toFloat()).mod(1f) else 0f,
            waveStrength = (1f - sip) * (1f - tap), wavePhase = phase * 4f + 0.8f, hopOffset = abs(sin(phase * 2f)) * 0.10f * (1f - sip)
        )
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
            IdleActivity.SIT_ON_SOFA, IdleActivity.WORK_AT_DESK -> {
                val desk = activity == IdleActivity.WORK_AT_DESK
                val walk = smooth(amount / 0.75f)
                val sit = smooth((amount - 0.70f) / 0.30f)
                val side = if (desk) 1f else -1f
                val heading = (if (ending) -side else side) * 62f * smooth(sin(walk * PI.toFloat()) * 1.6f)
                val turned = if (desk) 54f else 16f + sin(phase) * 7f
                base.copy(
                    seat = activity.seat, seatPull = walk, sitAmount = sit,
                    typeAmount = if (desk) sit else 0f, busyPhase = if (desk) phase * 5f else base.busyPhase,
                    hopOffset = base.hopOffset * (1f - sit),
                    walkCycle = if (walk < 1f) walk * 15f else 0f,
                    lookY = base.lookY + (if (desk) 0.45f * sit else 0f),
                    yawDeg = base.yawDeg * (1f - sit) + heading + turned * sit
                )
            }
            // Everything here repeats twice in a loop of [phase], so the widget needs half the pictures.
            IdleActivity.DANCE -> {
                val beat = sin(phase * 2f)
                base.copy(
                    danceAmount = a, busyPhase = phase * 2f, walkCycle = beat * 0.9f * a,
                    hopOffset = base.hopOffset * (1f - a) + abs(beat) * 0.20f * a,
                    yawDeg = base.yawDeg + beat * 24f * a
                )
            }
            IdleActivity.SING -> {
                val beat = sin(phase * 2f)
                base.copy(
                    prop = HeldProp.MICROPHONE, holdAmount = a, sipAmount = 0.55f * a,
                    singAmount = (0.25f + 0.75f * abs(beat)) * a, yawDeg = base.yawDeg + (10f + beat * 12f) * a,
                    hopOffset = base.hopOffset * (1f - a), blinkAmount = maxOf(base.blinkAmount, if (beat > 0.8f) a else 0f)
                )
            }
            IdleActivity.STRETCH -> {
                // The arms go up with a yawn and come down again
                val up = smooth(0.5f + 0.5f * sin(phase)) * a
                base.copy(
                    stretchAmount = up, singAmount = up, blinkAmount = maxOf(base.blinkAmount, up),
                    squashY = base.squashY * (1f + 0.035f * up), squashX = base.squashX * (1f - 0.02f * up),
                    hopOffset = base.hopOffset * (1f - a)
                )
            }
            IdleActivity.CLEAN_SCREEN -> base.copy(
                wipeAmount = a, busyPhase = phase, yawDeg = base.yawDeg * (1f - a) + sin(phase) * 9f * a,
                lookX = sin(phase) * 0.6f * a, hopOffset = base.hopOffset * (1f - a)
            )
            IdleActivity.LIE_ON_BACK, IdleActivity.LIE_ON_FRONT, IdleActivity.LIE_ON_SIDE -> {
                val yaw = when (activity) {
                    IdleActivity.LIE_ON_BACK -> 46f   // head to the left, face up
                    IdleActivity.LIE_ON_FRONT -> -26f // head to the left, face half in the pillow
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
