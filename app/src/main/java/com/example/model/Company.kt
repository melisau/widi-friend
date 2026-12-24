package com.example.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Poses of two characters who are together but not busy with the thing that the visit was about. */
data class Company(val left: PetPoseState, val right: PetPoseState) {
    companion object {
        /** Turns a character towards its friend. [side] is -1 for the left one and 1 for the right one. */
        fun yawToFriend(side: Float) = -side * 24f

        fun of(own: PetPoseState, friend: PetPoseState, ownIsLeft: Boolean) =
            if (ownIsLeft) Company(own, friend) else Company(friend, own)

        /** Standing together quietly; [phase] is an endless 0..2*PI loop. */
        fun calm(side: Float, phase: Float) = PetPoseState(
            yawDeg = yawToFriend(side) + sin(phase) * 5f,
            lookX = -side * 0.35f,
            squashY = 1f + 0.012f * sin(phase),
            blinkAmount = if (sin(phase + side) > 0.93f) 1f else 0f,
            tailWag = phase
        )

        /** What the friend at [side] does while the owner's character plays [reaction] or something else. */
        fun friend(side: Float, reaction: ReactionType?, t: Float): PetPoseState {
            val env = sin(t * PI).toFloat().coerceIn(0f, 1f)
            val base = calm(side, t * 2f * PI.toFloat())
            return when (reaction) {
                ReactionType.KISS -> base.copy(hopOffset = env * 0.16f, blinkAmount = if (env > 0.6f) 1f else 0f, squashX = 1f + 0.05f * env)
                ReactionType.GREETING -> base.copy(waveStrength = env, wavePhase = t * 20f + 1.2f)
                ReactionType.ANGRY -> base.copy(hopOffset = abs(sin(t * 10f)) * 0.06f, squashX = 1f - 0.04f * env, squashY = 1f + 0.04f * env)
                else -> base.copy(lookX = -side * (0.35f + 0.25f * env))
            }
        }
    }
}
