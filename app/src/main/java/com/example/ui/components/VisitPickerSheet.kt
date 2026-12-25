package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DualSceneRenderer
import com.example.model.FriendLink
import com.example.model.QuickWish
import com.example.model.ReactionType
import com.example.model.UserProfile
import com.example.model.VisitTexts
import com.example.model.labelRes
import com.example.model.noteRes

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
    val context = LocalContext.current
    var note by remember { mutableStateOf(VisitTexts.shown(context, ReactionType.HUG, "")) }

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
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.visit_title_sheet),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (friends.isEmpty()) {
                Text(
                    text = stringResource(R.string.visit_sheet_no_friends),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    friends.forEach { friend ->
                        AvatarChoice(
                            label = friend.petName,
                            species = friend.speciesEnum,
                            avatarStyle = friend.avatarStyleObj,
                            selected = selectedFriend?.friendUid == friend.friendUid,
                            onClick = { selectedFriend = friend },
                            testTag = "visit_select_friend_${friend.friendUid}"
                        )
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
                            .height(176.dp)
                            .clip(MaterialTheme.shapes.large)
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

                ReactionGrid(
                    selected = selectedAttitude,
                    onSelect = { attitude ->
                        selectedAttitude = attitude
                        note = VisitTexts.shown(context, attitude, "")
                    },
                    tagPrefix = "visit_attitude"
                )

                // The note comes filled in; a wish replaces it
                TextField(
                    value = note,
                    onValueChange = { if (it.length <= 100) note = it },
                    label = { Text(stringResource(R.string.visit_note_label)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("visit_note_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickWish.entries.forEach { wish ->
                        ChoicePill(
                            label = stringResource(wish.labelRes),
                            selected = false,
                            onClick = {
                                note = context.getString(wish.noteRes)
                                selectedAttitude = wish.suggestedReaction
                            },
                            testTag = "visit_wish_${wish.name.lowercase()}"
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(keepMyMood, role = Role.Switch) { keepMyMood = it }
                        .testTag("visit_keep_mood_switch"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(profile.moodEnum.icon(), null, Modifier.size(24.dp), tint = profile.moodEnum.badgeColor)
                    Text(
                        text = stringResource(R.string.visit_keep_mood, stringResource(profile.moodEnum.labelRes)),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = keepMyMood, onCheckedChange = null)
                }

                Button(
                    onClick = {
                        val dest = selectedFriend ?: return@Button
                        onConfirmVisit(
                            dest,
                            selectedAttitude,
                            VisitTexts.sent(context, selectedAttitude, note),
                            keepMyMood
                        )
                    },
                    enabled = selectedFriend != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("confirm_go_visit_button")
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = selectedFriend?.let { stringResource(R.string.visit_go_to, it.petName, stringResource(selectedAttitude.labelRes)) }
                            ?: stringResource(R.string.visit_go),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
