package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.DualSceneRenderer
import com.example.model.FriendLink
import com.example.model.QuickWish
import com.example.model.ReactionType
import com.example.model.UserProfile

/**
 * Interactive "Go Visit" bottom sheet where the user chooses:
 * 1) Which friend's screen to visit
 * 2) Live two-character preview WITH optional preserved daily mood
 * 3) Toggle to keep their own daily mood even when visiting
 * 4) All 14 dual behaviors (Hug, Sit, Flowers, Chocolate, Tea/Coffee, Selfie, Make Up, Sulking, GN Kiss, etc.)
 * 5) Quick care wishes (Good night, Good luck, Safe trip, Study well, Stay focused, Drink water)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisitPickerSheet(
    profile: UserProfile,
    friends: List<FriendLink>,
    initialFriendUid: String?,
    onDismiss: () -> Unit,
    onConfirmVisit: (FriendLink, ReactionType, String, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFriend by remember(friends, initialFriendUid) {
        mutableStateOf(friends.firstOrNull { it.friendUid == initialFriendUid } ?: friends.firstOrNull())
    }
    var selectedAttitude by remember { mutableStateOf(ReactionType.HUG) }
    var keepMyMood by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf(ReactionType.HUG.defaultNote) }

    val previewAnim = rememberInfiniteTransition(label = "visit_picker_preview")
    val progress by previewAnim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "dualProgress"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = "Go Visit a Friend",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Pick how your character acts & bring your mood to their screen!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (friends.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Add a friend with their 6-letter code first to go visit their screen!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                // Friend picker strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    friends.forEach { friend ->
                        val isSelected = selectedFriend?.friendUid == friend.friendUid
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .height(48.dp)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(24.dp)
                                )
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { selectedFriend = friend }
                                .testTag("visit_select_friend_${friend.friendUid}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 6.dp, end = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AvatarThumbnail(
                                    species = friend.speciesEnum,
                                    avatarStyle = friend.avatarStyleObj,
                                    contentDescription = friend.petName,
                                    size = 34.dp
                                )
                                Text(
                                    text = friend.petName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Live Two-Character Preview Canvas
                val target = selectedFriend
                if (target != null) {
                    val backdropTop = if (selectedAttitude == ReactionType.GOOD_NIGHT_KISS) {
                        Color(0xFF3949AB).copy(alpha = 0.34f)
                    } else {
                        selectedAttitude.badgeColor.copy(alpha = 0.22f)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(172.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(backdropTop, target.speciesEnum.backdropColor.copy(alpha = 0.65f))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawIntoCanvas { c ->
                                DualSceneRenderer.drawDualScene(
                                    canvas = c.nativeCanvas,
                                    width = size.width,
                                    height = size.height,
                                    visitorSpecies = profile.speciesEnum,
                                    visitorStyle = profile.avatarStyleObj,
                                    hostSpecies = target.speciesEnum,
                                    hostStyle = target.avatarStyleObj,
                                    reaction = selectedAttitude,
                                    progress = progress,
                                    transparentMode = false,
                                    visitorMood = if (keepMyMood) profile.moodEnum else null,
                                    note = note
                                )
                            }
                        }
                    }
                }

                // Keep My Mood Toggle
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = profile.moodEnum.badgeColor.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = profile.moodEnum.icon(),
                            contentDescription = profile.moodEnum.label,
                            tint = profile.moodEnum.badgeColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Keep my mood (${profile.moodEnum.label})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Your character acts this way even when they don't look",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = keepMyMood,
                            onCheckedChange = { keepMyMood = it },
                            modifier = Modifier.testTag("visit_keep_mood_switch")
                        )
                    }
                }

                // Dual Actions & Gifts (2 neat scrollable rows)
                Text(
                    text = "Choose gift, pose, or action",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val rowOne = listOf(
                    ReactionType.HUG,
                    ReactionType.SIT,
                    ReactionType.FLOWER,
                    ReactionType.CHOCOLATE,
                    ReactionType.TEA_COFFEE,
                    ReactionType.SELFIE,
                    ReactionType.MAKE_UP
                )
                val rowTwo = listOf(
                    ReactionType.BACK_TO_BACK,
                    ReactionType.GOOD_NIGHT_KISS,
                    ReactionType.KISS,
                    ReactionType.VISIT,
                    ReactionType.ANGRY,
                    ReactionType.GREETING,
                    ReactionType.SPARKLE
                )
                listOf(rowOne, rowTwo).forEach { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { attitude ->
                            val isSelected = selectedAttitude == attitude
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (isSelected) attitude.badgeColor else MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .height(48.dp)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) attitude.badgeColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        selectedAttitude = attitude
                                        note = attitude.defaultNote
                                    }
                                    .testTag("visit_attitude_${attitude.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = attitude.icon(),
                                        contentDescription = attitude.label,
                                        tint = if (isSelected) Color.White else attitude.badgeColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = attitude.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Care & Good Wishes Strip
                Text(
                    text = "Quick wishes & reminders",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickWish.entries.forEach { wish ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    note = wish.message
                                    selectedAttitude = wish.suggestedReaction
                                }
                                .testTag("visit_wish_${wish.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = wish.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                // Arrival message ("Ben geldim!" notification text)
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 100) note = it },
                    label = { Text("Arrival message (sent as notification)") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("visit_note_input")
                )

                Button(
                    onClick = {
                        val dest = selectedFriend ?: return@Button
                        onConfirmVisit(
                            dest,
                            selectedAttitude,
                            note.ifBlank { selectedAttitude.defaultNote },
                            keepMyMood
                        )
                    },
                    enabled = selectedFriend != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_go_visit_button")
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = selectedFriend?.let { "Go Visit ${it.petName} (${selectedAttitude.label})" } ?: "Go Visit",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
