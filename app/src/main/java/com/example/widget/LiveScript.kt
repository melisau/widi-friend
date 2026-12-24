package com.example.widget

import com.example.model.HeldProp
import com.example.model.IdleActivity
import com.example.model.IdleLife
import com.example.model.MoodEffects
import com.example.model.PetMood
import com.example.model.PetPoseState
import com.example.model.Seat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil

/**
 * What the pet does on the home screen while nobody touches it, as a loop of a few pictures. The
 * launcher plays the loop, and only while the home screen is visible; the app itself sleeps.
 *
 * Equal poses share one picture, so the many frames of a loop cost the memory of about 15 pictures.
 */
internal object LiveScript {

    /** [shift] is the place on the stage, from -1 at the left edge to 1 at the right edge. */
    data class Frame(val pose: PetPoseState, val shift: Float)

    private const val REST_FRAMES = 27
    private const val PHASES = 4
    private const val REMIND_PICTURES = 16
    private val QUICK = setOf(IdleActivity.DANCE, IdleActivity.SING, IdleActivity.CLEAN_SCREEN)

    /** With [stays] the pet was asked to rest, so it keeps its place. */
    fun frames(activity: IdleActivity, mood: PetMood?, compact: Boolean, stays: Boolean = false): List<Frame> {
        val home = when (activity) {
            IdleActivity.LEAN_LEFT -> -1f
            IdleActivity.LEAN_RIGHT -> 1f
            else -> 0f
        }
        // A song and a dance take turns
        val parts = if (mood == PetMood.DANCING) listOf(IdleActivity.DANCE, IdleActivity.SING) else listOf(activity)
        val rest = parts.flatMap { rest(it, mood) }.map { Frame(it, home) }
        // Somebody who is tired, busy or sitting does not walk around.
        if (stays || activity.isLying || activity.seat != Seat.NONE || mood == PetMood.SLEEPY || mood == PetMood.WAKING || mood == PetMood.DANCING) return rest

        val frames = rest.toMutableList()
        var place = home
        for (target in listOf(1f, -1f, home)) {
            if (target == place) continue
            frames += walk(place, target, mood, stepsPerHalf = if (compact) 3 else 8)
            if (target != home) frames += pause(mood).map { Frame(it, target) }
            place = target
        }
        return frames
    }

    /** Stays in the middle and waves until the reminder is answered. */
    fun reminding(prop: HeldProp, mood: PetMood?): List<Frame> = List(REMIND_PICTURES) { index ->
        val phase = index * 2f * PI.toFloat() / REMIND_PICTURES
        Frame(mooded(mood, IdleLife.remindPose(prop, phase), 0f).copy(walkX = 0f), 0f)
    }

    private fun mooded(mood: PetMood?, pose: PetPoseState, phase: Float) = MoodEffects.applyMoodToPose(mood, pose, phase)

    private fun phase(step: Int) = (step % PHASES) * 2f * PI.toFloat() / PHASES

    private fun rest(activity: IdleActivity, mood: PetMood?): List<PetPoseState> {
        val quick = activity in QUICK
        val count = if (quick) 2 * PHASES else PHASES
        val hold = if (quick || activity == IdleActivity.WAVE || activity == IdleActivity.WORK_AT_DESK) 1 else 3
        // Dance and song repeat after half a loop
        val loop = (if (activity == IdleActivity.CLEAN_SCREEN) 2f else 1f) * PI.toFloat()
        val poses = List(count) { step ->
            val phase = if (quick) step * loop / count else phase(step)
            val breath = if (step == 1) 1.015f else 1f
            IdleLife.pose(activity, 1f, mooded(mood, PetPoseState(squashY = breath), phase), phase).copy(walkX = 0f)
        }
        val frames = if (quick) 3 * count else REST_FRAMES
        return List(frames) { index ->
            val pose = poses[(index / hold) % count]
            if (index == frames / 2 && !quick && pose.winkAmount == 0f) pose.copy(blinkAmount = 1f) else pose
        }
    }

    private fun walk(from: Float, to: Float, mood: PetMood?, stepsPerHalf: Int): List<Frame> {
        val steps = ceil(abs(to - from) * stepsPerHalf).toInt()
        val direction = if (to > from) 1f else -1f
        return List(steps) { index ->
            val pose = PetPoseState(yawDeg = 62f * direction, lookX = 0.4f * direction, walkCycle = phase(index))
            Frame(mooded(mood, pose, 0f), from + (to - from) * (index + 1) / steps)
        }
    }

    private fun pause(mood: PetMood?): List<PetPoseState> {
        val pose = mooded(mood, PetPoseState(), 0f)
        return listOf(pose, pose, pose.copy(blinkAmount = 1f), pose, pose)
    }
}
