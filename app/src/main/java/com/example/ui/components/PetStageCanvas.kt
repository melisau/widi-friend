package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentNeutral
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.SentimentVeryDissatisfied
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.reminders.Reminder
import com.example.model.AvatarStyle
import com.example.model.Company
import com.example.model.DualSceneRenderer
import com.example.model.MoodEffects
import com.example.model.PetMood
import com.example.model.PetPoseState
import com.example.model.HeldProp
import com.example.model.HomeScene
import com.example.model.IdleActivity
import com.example.model.IdleLife
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.WeatherEffect
import com.example.model.WeatherLayer
import com.example.model.WeatherOverlayRenderer
import com.example.model.labelRes
import com.example.model.momentRes
import com.example.ui.StageAnimationEvent
import com.example.ui.theme.AngryColor
import com.example.ui.theme.GreetingColor
import com.example.ui.theme.HugColor
import com.example.ui.theme.KissColor
import com.example.ui.theme.SparkleColor
import com.example.ui.theme.VisitColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

fun ReactionType.icon(): ImageVector = when (this) {
    ReactionType.GREETING -> Icons.Rounded.WavingHand
    ReactionType.KISS -> Icons.Rounded.Favorite
    ReactionType.ANGRY -> Icons.Rounded.SentimentVeryDissatisfied
    ReactionType.VISIT -> Icons.Rounded.Home
    ReactionType.HUG -> Icons.Rounded.VolunteerActivism
    ReactionType.SIT -> Icons.Rounded.Weekend
    ReactionType.FLOWER -> Icons.Rounded.LocalFlorist
    ReactionType.CHOCOLATE -> Icons.Rounded.Cake
    ReactionType.TEA_COFFEE -> Icons.Rounded.LocalCafe
    ReactionType.BACK_TO_BACK -> Icons.Rounded.SwapHoriz
    ReactionType.MAKE_UP -> Icons.Rounded.Handshake
    ReactionType.SELFIE -> Icons.Rounded.CameraAlt
    ReactionType.GOOD_NIGHT_KISS -> Icons.Rounded.NightsStay
    ReactionType.SPARKLE -> Icons.Rounded.AutoAwesome
}

fun PetMood.icon(): ImageVector = when (this) {
    PetMood.HAPPY -> Icons.Rounded.SentimentSatisfiedAlt
    PetMood.MOTIVATED -> Icons.Rounded.Bolt
    PetMood.UNHAPPY -> Icons.Rounded.SentimentNeutral
    PetMood.EXCITED -> Icons.Rounded.EmojiEmotions
    PetMood.NERVOUS -> Icons.Rounded.Psychology
    PetMood.SAD -> Icons.Rounded.SentimentDissatisfied
    PetMood.GRUMPY -> Icons.Rounded.SentimentVeryDissatisfied
    PetMood.LOVED -> Icons.Rounded.Favorite
    PetMood.SLEEPY -> Icons.Rounded.Bedtime
    PetMood.GREETING -> Icons.Rounded.Shuffle
    PetMood.WORKING -> Icons.Rounded.LaptopMac
    PetMood.DANCING -> Icons.Rounded.MusicNote
    PetMood.WAKING -> Icons.Rounded.WbTwilight
}

@Composable
fun InteractivePetStage(
    ownSpecies: PetSpecies,
    ownAvatarStyle: AvatarStyle,
    ownPetName: String,
    ownMood: PetMood,
    activeEvent: StageAnimationEvent?,
    isSenderAlreadyFriend: Boolean,
    onPetTapped: () -> Unit,
    onDismissVisitor: () -> Unit,
    onAddVisitorAsFriend: () -> Unit,
    onReplyVisitor: (ReactionType) -> Unit,
    weatherEffect: WeatherEffect = WeatherEffect.NONE,
    reminder: Reminder? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val shownSpecies = activeEvent?.displaySpecies ?: ownSpecies
    val shownAvatarStyle = activeEvent?.avatarStyle ?: ownAvatarStyle
    val shownName = activeEvent?.displayPetName ?: ownPetName
    val reaction = activeEvent?.type

    // Interactive 3D controls (user can drag to spin 360°, look left/right, turn back, or stroll!)
    var targetYaw by remember { mutableFloatStateOf(0f) }
    var targetLookX by remember { mutableFloatStateOf(0f) }
    var isStrolling by remember { mutableStateOf(false) }

    val smoothYaw by animateFloatAsState(
        targetValue = targetYaw,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "yaw"
    )
    val smoothLookX by animateFloatAsState(
        targetValue = targetLookX,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "lookX"
    )

    val burstProgress = remember { Animatable(0f) }
    val walkXAnim = remember { Animatable(0f) }
    val walkCycleAnim = remember { Animatable(0f) }
    val hopAnim = remember { Animatable(0f) }
    val squashXAnim = remember { Animatable(1f) }
    val squashYAnim = remember { Animatable(1f) }
    val waveStrengthAnim = remember { Animatable(0f) }
    val kissAmountAnim = remember { Animatable(0f) }
    val angryAmountAnim = remember { Animatable(0f) }
    val hugAmountAnim = remember { Animatable(0f) }
    val sparkleAmountAnim = remember { Animatable(0f) }
    val visitAmountAnim = remember { Animatable(0f) }

    // Continuous lively idle motion (tail wag + blink + breathing)
    val idleTransition = rememberInfiniteTransition(label = "pet_3d_idle")
    val tailWag by idleTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "tail"
    )
    val waveOsc by idleTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Restart),
        label = "waveOsc"
    )
    val idleBreath by idleTransition.animateFloat(
        initialValue = 0.99f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath"
    )
    val blinkTimer by idleTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Restart),
        label = "blink"
    )
    val dualProgress by idleTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "dualProgress"
    )
    val blinkAmount = if (blinkTimer > 0.93f) sin(((blinkTimer - 0.93f) / 0.07f) * PI).toFloat() else 0f
    val isDualActive = activeEvent?.isDualScene == true && activeEvent.companionSpecies != null

    // Continuous stroll mode across the wide stage!
    LaunchedEffect(isStrolling) {
        if (!isStrolling) {
            walkXAnim.animateTo(0f, spring(stiffness = Spring.StiffnessLow))
            walkCycleAnim.snapTo(0f)
            return@LaunchedEffect
        }
        while (isStrolling) {
            targetYaw = 62f
            targetLookX = 0.45f
            launch { walkCycleAnim.animateTo(walkCycleAnim.value + 14f, tween(2100, easing = LinearEasing)) }
            walkXAnim.animateTo(0.88f, tween(2100, easing = FastOutSlowInEasing))
            if (!isStrolling) break

            targetYaw = -62f
            targetLookX = -0.45f
            launch { walkCycleAnim.animateTo(walkCycleAnim.value + 24f, tween(3400, easing = LinearEasing)) }
            walkXAnim.animateTo(-0.88f, tween(3400, easing = FastOutSlowInEasing))
            if (!isStrolling) break

            targetYaw = 0f
            targetLookX = 0f
            delay(500)
        }
    }

    // By itself it does whatever fits the mood of the day, until somebody asks for something.
    var idleActivity by remember { mutableStateOf(IdleActivity.STAND) }
    var idleEnding by remember { mutableStateOf(false) }
    val idleAmount = remember { Animatable(0f) }
    val leftAlone = activeEvent == null && !isStrolling && targetYaw == 0f
    // Counts the taps on "Clean"
    var cleanRequest by remember { mutableIntStateOf(0) }
    var cleanDone by remember { mutableIntStateOf(0) }
    LaunchedEffect(ownMood, leftAlone, cleanRequest) {
        idleEnding = true
        idleAmount.animateTo(0f, tween(260))
        if (!leftAlone) return@LaunchedEffect
        // A chosen mood starts at once with what is most typical for it.
        var next = IdleLife.typical(ownMood)
        if (cleanRequest != cleanDone) {
            cleanDone = cleanRequest
            next = IdleActivity.CLEAN_SCREEN
        } else {
            delay(350L)
        }
        while (true) {
            idleActivity = next
            val duration = if (next.walksThere) 1_900 else if (next.isLying) 1_100 else 380
            idleEnding = false
            idleAmount.animateTo(1f, tween(duration, easing = LinearEasing))
            while (next == idleActivity) {
                delay(if (next.isLying || next.walksThere) 12_000L else if (next == IdleActivity.WINK) 1_100L else 5_600L)
                next = IdleLife.pick(ownMood, Random.Default, idleActivity)
            }
            idleEnding = true
            idleAmount.animateTo(0f, tween(duration, easing = LinearEasing))
            delay(Random.nextLong(700L, 1_800L))
        }
    }

    // A gift is handed over and enjoyed for a while, then the two just stay together.
    var visitOver by remember { mutableStateOf(false) }
    LaunchedEffect(activeEvent?.id) {
        visitOver = false
        if (activeEvent?.isVisitor != true) return@LaunchedEffect
        delay(20_000L)
        visitOver = true
    }

    // The own reaction is over after a moment, then the mood of the day is back. Visitors stay.
    LaunchedEffect(activeEvent?.id) {
        val event = activeEvent ?: return@LaunchedEffect
        if (event.isVisitor) return@LaunchedEffect
        delay(if (event.isDualScene) 12_000L else 4_500L)
        onDismissVisitor()
    }

    // Play 3D reaction choreography immediately on every reaction event!
    LaunchedEffect(activeEvent?.id) {
        if (activeEvent == null) return@LaunchedEffect
        isStrolling = false
        targetYaw = 0f
        targetLookX = 0f
        burstProgress.snapTo(0f)
        waveStrengthAnim.snapTo(0f)
        kissAmountAnim.snapTo(0f)
        angryAmountAnim.snapTo(0f)
        hugAmountAnim.snapTo(0f)
        sparkleAmountAnim.snapTo(0f)
        visitAmountAnim.snapTo(0f)
        hopAnim.snapTo(0f)
        squashXAnim.snapTo(1f)
        squashYAnim.snapTo(1f)

        launch { burstProgress.animateTo(1f, tween(2200, easing = LinearEasing)) }

        when (activeEvent.type) {
            ReactionType.GREETING -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                launch {
                    waveStrengthAnim.animateTo(1f, spring(dampingRatio = 0.5f))
                    delay(1700)
                    waveStrengthAnim.animateTo(0f, tween(320))
                }
                launch {
                    repeat(3) {
                        hopAnim.animateTo(0.46f, tween(170, easing = FastOutSlowInEasing))
                        hopAnim.animateTo(0f, spring(dampingRatio = 0.5f))
                    }
                }
            }
            ReactionType.KISS -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                targetYaw = 18f
                targetLookX = 0.25f
                launch {
                    kissAmountAnim.animateTo(1f, tween(220))
                    delay(1750)
                    kissAmountAnim.animateTo(0f, tween(350))
                    targetYaw = 0f
                    targetLookX = 0f
                }
                launch {
                    squashXAnim.animateTo(1.12f, tween(200))
                    squashYAnim.animateTo(0.94f, tween(200))
                    hopAnim.animateTo(0.24f, tween(240))
                    delay(360)
                    hopAnim.animateTo(0f, spring(dampingRatio = 0.5f))
                    squashXAnim.animateTo(1f, spring())
                    squashYAnim.animateTo(1f, spring())
                }
            }
            ReactionType.ANGRY -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                launch {
                    angryAmountAnim.animateTo(1f, tween(120))
                    delay(1800)
                    angryAmountAnim.animateTo(0f, tween(320))
                }
                launch {
                    walkCycleAnim.animateTo(walkCycleAnim.value + 20f, tween(1600, easing = LinearEasing))
                }
                launch {
                    repeat(6) { idx ->
                        targetYaw = if (idx % 2 == 0) 20f else -20f
                        hopAnim.animateTo(0.22f, tween(110))
                        hopAnim.animateTo(0f, tween(110))
                    }
                    targetYaw = 0f
                }
            }
            ReactionType.VISIT -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                walkXAnim.snapTo(-0.85f)
                targetYaw = 65f
                launch {
                    visitAmountAnim.animateTo(1f, tween(220))
                    launch { walkCycleAnim.animateTo(walkCycleAnim.value + 16f, tween(1100, easing = LinearEasing)) }
                    walkXAnim.animateTo(0f, tween(1100, easing = FastOutSlowInEasing))
                    targetYaw = 0f
                    waveStrengthAnim.animateTo(1f, spring())
                    delay(1000)
                    waveStrengthAnim.animateTo(0f, tween(300))
                    visitAmountAnim.animateTo(0f, tween(350))
                }
            }
            ReactionType.HUG -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                launch {
                    hugAmountAnim.animateTo(1f, tween(240))
                    squashXAnim.animateTo(1.18f, tween(260))
                    squashYAnim.animateTo(0.92f, tween(260))
                    delay(1400)
                    hugAmountAnim.animateTo(0f, tween(320))
                    squashXAnim.animateTo(1f, spring())
                    squashYAnim.animateTo(1f, spring())
                }
            }
            ReactionType.SIT, ReactionType.TEA_COFFEE, ReactionType.CHOCOLATE, ReactionType.FLOWER -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                launch {
                    squashXAnim.animateTo(1.06f, tween(220))
                    squashYAnim.animateTo(0.92f, tween(220))
                    delay(1600)
                    squashXAnim.animateTo(1f, spring())
                    squashYAnim.animateTo(1f, spring())
                }
            }
            ReactionType.BACK_TO_BACK -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                targetYaw = -132f
                launch {
                    angryAmountAnim.animateTo(0.6f, tween(180))
                    delay(1750)
                    angryAmountAnim.animateTo(0f, tween(320))
                    targetYaw = 0f
                }
            }
            ReactionType.MAKE_UP -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                launch {
                    hugAmountAnim.animateTo(0.9f, tween(220))
                    sparkleAmountAnim.animateTo(0.6f, tween(220))
                    delay(1600)
                    hugAmountAnim.animateTo(0f, tween(320))
                    sparkleAmountAnim.animateTo(0f, tween(320))
                }
            }
            ReactionType.SELFIE -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                launch {
                    waveStrengthAnim.animateTo(0.9f, spring())
                    sparkleAmountAnim.animateTo(0.75f, tween(200))
                    delay(1600)
                    waveStrengthAnim.animateTo(0f, tween(300))
                    sparkleAmountAnim.animateTo(0f, tween(300))
                }
            }
            ReactionType.GOOD_NIGHT_KISS -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                targetYaw = 18f
                launch {
                    kissAmountAnim.animateTo(1f, tween(220))
                    delay(1750)
                    kissAmountAnim.animateTo(0f, tween(350))
                    targetYaw = 0f
                }
            }
            ReactionType.SPARKLE -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                launch {
                    sparkleAmountAnim.animateTo(1f, tween(180))
                    delay(1750)
                    sparkleAmountAnim.animateTo(0f, tween(350))
                }
                launch {
                    // Full joyful 360-degree spin!
                    targetYaw = 180f
                    hopAnim.animateTo(0.55f, tween(320))
                    delay(320)
                    targetYaw = 360f
                    hopAnim.animateTo(0f, spring(dampingRatio = 0.48f))
                    delay(360)
                    targetYaw = 0f
                }
            }
        }
    }

    val stageTopColor = when (reaction) {
        ReactionType.ANGRY -> AngryColor.copy(alpha = 0.16f)
        ReactionType.KISS -> KissColor.copy(alpha = 0.18f)
        ReactionType.GOOD_NIGHT_KISS -> Color(0xFF3949AB).copy(alpha = 0.30f)
        ReactionType.VISIT -> VisitColor.copy(alpha = 0.18f)
        ReactionType.GREETING -> GreetingColor.copy(alpha = 0.22f)
        ReactionType.HUG -> HugColor.copy(alpha = 0.20f)
        ReactionType.SIT -> Color(0xFF4A90D9).copy(alpha = 0.18f)
        ReactionType.FLOWER -> Color(0xFFE06D94).copy(alpha = 0.18f)
        ReactionType.CHOCOLATE -> Color(0xFF8D5B4C).copy(alpha = 0.18f)
        ReactionType.TEA_COFFEE -> Color(0xFFB07D56).copy(alpha = 0.18f)
        ReactionType.BACK_TO_BACK -> Color(0xFF607D8B).copy(alpha = 0.22f)
        ReactionType.MAKE_UP -> Color(0xFF39A388).copy(alpha = 0.20f)
        ReactionType.SELFIE -> Color(0xFF7B61FF).copy(alpha = 0.18f)
        ReactionType.SPARKLE -> SparkleColor.copy(alpha = 0.18f)
        null -> ownMood.badgeColor.copy(alpha = 0.20f)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pet_stage_card"),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            stageTopColor,
                            shownSpecies.backdropColor.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Status Badge Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val badgeColor = reaction?.badgeColor ?: shownSpecies.accentColor
                val badgeText = when {
                    isDualActive && activeEvent?.isVisitor == true -> stringResource(activeEvent.type.momentRes, activeEvent.displayPetName)
                    isDualActive && activeEvent != null -> activeEvent.companionName
                        ?.let { stringResource(R.string.stage_visiting, it) } ?: stringResource(R.string.stage_visiting_someone)
                    activeEvent?.isVisitor == true && activeEvent.type == ReactionType.VISIT -> stringResource(R.string.stage_knocked, activeEvent.displayPetName)
                    activeEvent?.isVisitor == true -> stringResource(R.string.stage_visitor, activeEvent.displayPetName)
                    reaction != null -> "${stringResource(reaction.labelRes)} 3D"
                    isStrolling -> stringResource(R.string.stage_walking)
                    abs(wrapYaw(smoothYaw)) > 125f -> stringResource(R.string.stage_back_view)
                    abs(wrapYaw(smoothYaw)) > 35f -> stringResource(if (wrapYaw(smoothYaw) > 0f) R.string.stage_look_right else R.string.stage_look_left)
                    else -> stringResource(ownMood.labelRes)
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = badgeColor.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(badgeColor)
                        )
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (activeEvent != null) {
                    IconButton(
                        onClick = onDismissVisitor,
                        modifier = Modifier.testTag("dismiss_stage_event_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.stage_back),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.stage_drag),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Speech Bubble
            AnimatedVisibility(
                visible = activeEvent != null,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut()
            ) {
                val event = activeEvent
                if (event != null) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .widthIn(max = 280.dp)
                    ) {
                        Text(
                            text = event.note,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // LIVE 60FPS 3D CHARACTER CANVAS (drag horizontally to rotate 360°, tap for sparkles!)
            val burst = burstProgress.value
            val prop = if (activeEvent == null || isDualActive) HeldProp.NONE else HeldProp.forReaction(activeEvent.type, activeEvent.note)
            val drinks = prop == HeldProp.WATER || prop == HeldProp.TEA
            val rawSoloPose = PetPoseState(
                prop = prop,
                holdAmount = if (prop == HeldProp.NONE) 0f else (burst * 7f).coerceAtMost(1f),
                sipAmount = if (drinks) ((sin(burst * PI).toFloat() - 0.6f) * 4f).coerceIn(0f, 1f) else 0f,
                yawDeg = wrapYaw(smoothYaw),
                lookX = smoothLookX,
                walkX = walkXAnim.value,
                walkCycle = walkCycleAnim.value,
                wavePhase = waveOsc,
                waveStrength = waveStrengthAnim.value,
                kissAmount = kissAmountAnim.value,
                angryAmount = angryAmountAnim.value,
                hugAmount = hugAmountAnim.value,
                sparkleAmount = sparkleAmountAnim.value,
                visitAmount = visitAmountAnim.value,
                hopOffset = hopAnim.value,
                squashX = squashXAnim.value * idleBreath,
                squashY = squashYAnim.value * (2f - idleBreath),
                tailWag = tailWag * 1.4f,
                blinkAmount = blinkAmount,
                particleProgress = burstProgress.value
            )
            val livePhase = dualProgress * 2f * PI.toFloat()
            val reminding = reminder.takeIf { activeEvent == null && leftAlone }
            val livePose = if (reminding != null) IdleLife.remindPose(reminding.kind.prop, livePhase) else IdleLife.pose(
                activity = idleActivity,
                amount = idleAmount.value,
                base = MoodEffects.applyMoodToPose(
                    mood = if (activeEvent == null) ownMood else activeEvent.visitorMood,
                    base = rawSoloPose,
                    phase = livePhase
                ),
                phase = livePhase,
                ending = idleEnding
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            isStrolling = false
                            targetYaw = wrapYaw(targetYaw + dragAmount * 0.72f)
                            targetLookX = (dragAmount / 40f).coerceIn(-0.8f, 0.8f)
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPetTapped()
                    }
                    .testTag("tap_pet_avatar")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawIntoCanvas { composeCanvas ->
                        WeatherOverlayRenderer.drawWeather(
                            canvas = composeCanvas.nativeCanvas,
                            width = size.width,
                            height = size.height,
                            effect = weatherEffect,
                            progress = dualProgress,
                            loopSeconds = 2.8f,
                            layer = WeatherLayer.BACK
                        )
                        if (isDualActive && activeEvent != null && activeEvent.companionSpecies != null) {
                            DualSceneRenderer.drawDualScene(
                                canvas = composeCanvas.nativeCanvas,
                                width = size.width,
                                height = size.height,
                                visitorSpecies = shownSpecies,
                                visitorStyle = shownAvatarStyle,
                                hostSpecies = activeEvent.companionSpecies,
                                hostStyle = activeEvent.companionAvatarStyle ?: AvatarStyle.defaultFor(activeEvent.companionSpecies),
                                reaction = activeEvent.type,
                                progress = dualProgress,
                                transparentMode = false,
                                visitorMood = activeEvent.visitorMood,
                                hostMood = activeEvent.hostMood,
                                note = activeEvent.note,
                                company = if (!visitOver) null
                                else Company(Company.calm(-1f, livePhase), Company.calm(1f, livePhase + 1.1f))
                            )
                        } else {
                            HomeScene.draw(
                                canvas = composeCanvas.nativeCanvas,
                                width = size.width,
                                height = size.height,
                                species = shownSpecies,
                                style = shownAvatarStyle,
                                pose = livePose,
                                mood = if (reminding != null) null else if (activeEvent == null) ownMood else activeEvent.visitorMood,
                                progress = dualProgress,
                                transparent = false,
                                furniture = activeEvent?.isVisitor != true
                            )
                        }
                        WeatherOverlayRenderer.drawWeather(
                            canvas = composeCanvas.nativeCanvas,
                            width = size.width,
                            height = size.height,
                            effect = weatherEffect,
                            progress = dualProgress,
                            loopSeconds = 2.8f,
                            layer = WeatherLayer.FRONT
                        )
                    }
                }
            }

            Text(
                text = if (isDualActive && activeEvent?.companionName != null) {
                    "$shownName & ${activeEvent.companionName}"
                } else {
                    shownName
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 3D Look Left / Turn Around / Look Right / Walk Controls (solo mode) OR Visit status hint
            if (!isDualActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StagePoseChip(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        label = stringResource(R.string.pose_left),
                        isActive = !isStrolling && wrapYaw(targetYaw) < -30f && wrapYaw(targetYaw) > -130f,
                        onClick = {
                            isStrolling = false
                            targetYaw = -62f
                            targetLookX = -0.6f
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "pose_look_left_btn"
                    )
                    StagePoseChip(
                        icon = Icons.Rounded.RotateRight,
                        label = stringResource(if (abs(wrapYaw(targetYaw)) > 125f) R.string.pose_front else R.string.pose_back),
                        isActive = !isStrolling && abs(wrapYaw(targetYaw)) > 125f,
                        onClick = {
                            isStrolling = false
                            targetYaw = if (abs(wrapYaw(targetYaw)) > 125f) 0f else 180f
                            targetLookX = 0f
                            scope.launch {
                                hopAnim.animateTo(0.24f, tween(140))
                                hopAnim.animateTo(0f, spring(dampingRatio = 0.5f))
                            }
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "pose_turn_back_btn"
                    )
                    StagePoseChip(
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        label = stringResource(R.string.pose_right),
                        isActive = !isStrolling && wrapYaw(targetYaw) > 30f && wrapYaw(targetYaw) < 130f,
                        onClick = {
                            isStrolling = false
                            targetYaw = 62f
                            targetLookX = 0.6f
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "pose_look_right_btn"
                    )
                    StagePoseChip(
                        icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        label = stringResource(if (isStrolling) R.string.pose_stop else R.string.widget_action_walk),
                        isActive = isStrolling,
                        onClick = { isStrolling = !isStrolling },
                        modifier = Modifier.weight(1f),
                        testTag = "pose_walk_btn"
                    )
                    StagePoseChip(
                        icon = Icons.Rounded.CleaningServices,
                        label = stringResource(R.string.widget_action_clean),
                        isActive = idleActivity == IdleActivity.CLEAN_SCREEN,
                        onClick = {
                            isStrolling = false
                            targetYaw = 0f
                            targetLookX = 0f
                            cleanRequest++
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "pose_clean_btn"
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.stage_together),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Quick Reply / Add Back Row when a friend phone visits!
            val incomingIx = activeEvent?.incomingInteraction
            if (activeEvent?.isVisitor == true && incomingIx != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isSenderAlreadyFriend) {
                        TextButton(
                            onClick = onAddVisitorAsFriend,
                            colors = ButtonDefaults.textButtonColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ),
                            modifier = Modifier.testTag("add_visitor_friend_button")
                        ) {
                            Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.stage_be_friends), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    TextButton(
                        onClick = { onReplyVisitor(ReactionType.KISS) },
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = KissColor.copy(alpha = 0.14f),
                            contentColor = KissColor
                        ),
                        modifier = Modifier.testTag("reply_visitor_kiss_button")
                    ) {
                        Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(stringResource(R.string.reply_kiss), style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(
                        onClick = { onReplyVisitor(ReactionType.GREETING) },
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = GreetingColor.copy(alpha = 0.18f),
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("reply_visitor_wave_button")
                    ) {
                        Icon(Icons.Rounded.WavingHand, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(stringResource(R.string.reply_wave), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun StagePoseChip(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f)
        },
        tonalElevation = 1.dp,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

private fun wrapYaw(deg: Float): Float {
    var v = deg % 360f
    if (v > 180f) v -= 360f
    if (v < -180f) v += 360f
    return v
}
