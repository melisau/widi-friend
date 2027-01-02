package com.example.model

import android.graphics.Canvas

/**
 * Continuous pose state for the pseudo-3D articulated plushie pet renderer.
 * Shared 1:1 between the in-app 60fps Jetpack Compose stage and the transparent home screen widget.
 */
data class PetPoseState(
    val yawDeg: Float = 0f,         // -180..180 (0 = front, +-90 = side profile, +-180 = back view w/ tail)
    val lookX: Float = 0f,          // -1..1 horizontal gaze
    val lookY: Float = 0f,          // -1..1 vertical gaze
    val walkX: Float = 0f,          // -1..1 horizontal position across a wide canvas/widget
    val walkCycle: Float = 0f,      // radians for stepping legs/arms/bob
    val wavePhase: Float = 0f,      // >0 waves right arm back and forth
    val waveStrength: Float = 0f,   // 0..1 raises right arm
    val kissAmount: Float = 0f,     // 0..1 puckered kiss lips + blush + arm blow kiss + hearts
    val angryAmount: Float = 0f,    // 0..1 furrowed brows + steam + stomp + anger cross
    val hugAmount: Float = 0f,      // 0..1 open/squeeze arms + warm rings
    val sparkleAmount: Float = 0f,  // 0..1 orbiting 4-point stars
    val visitAmount: Float = 0f,    // 0..1 peeking/bouncing pop-in rays
    val hopOffset: Float = 0f,      // 0..1 normalized jump height
    val squashX: Float = 1f,
    val squashY: Float = 1f,
    val tailWag: Float = 0f,        // radians
    val blinkAmount: Float = 0f,    // 0..1 eyelid closed
    val particleProgress: Float = 0f, // 0..1 timeline for floating hearts/steam/confetti
    val winkAmount: Float = 0f,     // 0..1 one eye closed with a half smile
    val sadAmount: Float = 0f,      // 0..1 corners of the mouth down, worried brows
    val hipsAmount: Float = 0f,     // 0..1 both hands on the hips
    val leanAmount: Float = 0f,     // -1..1 leaning against the left or right edge
    val lieAmount: Float = 0f,      // 0..1 lying down with the head to the left
    val prop: HeldProp = HeldProp.NONE,
    val propOnLeft: Boolean = false, // hand that holds the prop, as seen on screen
    val holdAmount: Float = 0f,     // 0..1 holding the prop out in front
    val sipAmount: Float = 0f,      // 0..1 lifting the prop to the mouth
    val seat: Seat = Seat.NONE,     // furniture that is used, see [HomeScene]
    val seatPull: Float = 0f,       // 0..1 way from walkX to the seat
    val sitAmount: Float = 0f,      // 0..1 sitting
    val typeAmount: Float = 0f,     // 0..1 hands on the keyboard
    val stretchAmount: Float = 0f,  // 0..1 both arms up, as after waking up
    val danceAmount: Float = 0f,    // 0..1 arms up in turn, swaying
    val singAmount: Float = 0f,     // 0..1 mouth open
    val wipeAmount: Float = 0f,     // 0..1 wiping the inside of the screen with a cloth
    val busyPhase: Float = 0f       // radians of typing, dancing or wiping
)

object Pet3DRenderer {

    /**
     * Draws a character at any angle: people through [ChibiHumanRenderer], animals through [AnimalDrawing]. Supports the
     * full turn, walking across the width, waving, kisses, anger, hugs and sparkles.
     */
    fun drawPet(
        canvas: Canvas,
        width: Float,
        height: Float,
        species: PetSpecies,
        pose: PetPoseState,
        transparentMode: Boolean = false,
        avatarStyle: AvatarStyle? = null
    ) {
        if (species.isHuman) {
            ChibiHumanRenderer.drawHuman(
                canvas, width, height, species, avatarStyle ?: AvatarStyle.defaultFor(species), pose, transparentMode
            )
        } else {
            AnimalDrawing(canvas, pose, species).draw(width, height, transparentMode)
        }
    }
}
