package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AvatarStyle
import com.example.model.DayRhythm
import com.example.model.FriendLink
import com.example.model.PetMood
import com.example.model.PetSpecies
import com.example.model.QuickWish
import com.example.model.ReactionType
import com.example.model.UserProfile
import com.example.model.labelRes
import com.example.ui.StageAnimationEvent
import com.example.ui.components.AvatarThumbnail
import com.example.ui.components.InteractivePetStage
import com.example.ui.components.icon
import com.example.ui.components.ReminderCard
import com.example.ui.components.ReminderSheet
import com.example.ui.components.rememberNow
import com.example.ui.components.rememberReminders
import com.example.ui.components.rememberWidgetState

@Composable
fun HomePetScreen(
    profile: UserProfile,
    friends: List<FriendLink>,
    selectedFriendUid: String?,
    activeEvent: StageAnimationEvent?,
    onSelectFriend: (String?) -> Unit,
    onSelectMood: (PetMood) -> Unit,
    onTriggerReaction: (ReactionType, String) -> Unit,
    onPetTapped: () -> Unit,
    onDismissVisitor: () -> Unit,
    onAddVisitorAsFriend: () -> Unit,
    onReplyVisitor: (ReactionType) -> Unit,
    onOpenVisitPicker: () -> Unit,
    onGoToFriends: () -> Unit
) {
    val context = LocalContext.current
    val widget by rememberWidgetState()
    val now by rememberNow()
    val reminders by rememberReminders()
    var showReminders by remember { mutableStateOf(false) }
    // At night and in the morning it follows the hour, until a mood is picked
    val shownMood = DayRhythm.shownMood(profile.moodEnum, widget.moodAt, now)
    var customNote by remember { mutableStateOf("") }
    val selectedFriend = friends.firstOrNull { it.friendUid == selectedFriendUid }
    val isVisitorFriend = activeEvent?.incomingInteraction?.senderUid?.let { senderUid ->
        friends.any { it.friendUid == senderUid }
    } ?: true

    if (showReminders) ReminderSheet(profile.petName, reminders, onDismiss = { showReminders = false })

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Greeting & Friend Code Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "widifriend",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (selectedFriend != null) {
                                stringResource(R.string.home_sending_to, selectedFriend.petName)
                            } else {
                                stringResource(R.string.home_playing_with, profile.petName)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .clickable {
                                copyCodeToClipboard(context, profile.friendCode)
                            }
                            .testTag("header_friend_code_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = profile.friendCode.ifBlank { "------" },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.home_copy_code),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Target Friend Selector Strip
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        TargetChip(
                            label = stringResource(R.string.home_solo),
                            species = profile.speciesEnum,
                            avatarStyle = profile.avatarStyleObj,
                            isSelected = selectedFriendUid == null,
                            onClick = { onSelectFriend(null) },
                            testTag = "target_solo_chip"
                        )
                    }
                    items(friends, key = { it.friendUid }) { friend ->
                        TargetChip(
                            label = friend.petName,
                            species = friend.speciesEnum,
                            avatarStyle = friend.avatarStyleObj,
                            isSelected = selectedFriendUid == friend.friendUid,
                            onClick = { onSelectFriend(friend.friendUid) },
                            testTag = "target_friend_${friend.friendUid}"
                        )
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(onClick = onGoToFriends)
                                .testTag("add_friend_strip_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GroupAdd,
                                    contentDescription = stringResource(R.string.home_add_friend),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.home_add),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Interactive Animated Pet Stage
            item {
                InteractivePetStage(
                    ownSpecies = profile.speciesEnum,
                    ownAvatarStyle = profile.avatarStyleObj,
                    ownPetName = profile.petName,
                    ownMood = shownMood,
                    activeEvent = activeEvent,
                    isSenderAlreadyFriend = isVisitorFriend,
                    onPetTapped = onPetTapped,
                    onDismissVisitor = onDismissVisitor,
                    onAddVisitorAsFriend = onAddVisitorAsFriend,
                    onReplyVisitor = onReplyVisitor,
                    weatherEffect = widget.weatherEffect,
                    reminder = widget.reminder
                )
            }

            item {
                ReminderCard(profile.petName, widget.reminder, reminders, onOpen = { showReminders = true })
            }

            // Daily Mood Picker Strip ("How are you feeling today?")
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.home_mood_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (shownMood != profile.moodEnum) {
                        Text(
                            text = if (shownMood == PetMood.WAKING) {
                                stringResource(R.string.home_waking, profile.petName)
                            } else {
                                stringResource(R.string.home_sleeps, profile.petName, DayRhythm.Part.MORNING.startHour)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("day_rhythm_note")
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PetMood.selectableMoods, key = { it.name }) { mood ->
                            val isSelected = shownMood == mood
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSelected) mood.badgeColor else MaterialTheme.colorScheme.surfaceContainerLowest,
                                modifier = Modifier
                                    .height(48.dp)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) mood.badgeColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onSelectMood(mood) }
                                    .testTag("mood_chip_${mood.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = mood.icon(),
                                        contentDescription = stringResource(mood.labelRes),
                                        tint = if (isSelected) Color.White else mood.badgeColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(mood.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional Speech Note Input
            item {
                OutlinedTextField(
                    value = customNote,
                    onValueChange = { if (it.length <= 100) customNote = it },
                    placeholder = {
                        Text(
                            text = if (selectedFriend != null) {
                                stringResource(R.string.home_note_for, selectedFriend.petName)
                            } else {
                                stringResource(R.string.home_note)
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    trailingIcon = {
                        if (customNote.isNotBlank()) {
                            Icon(
                                imageVector = Icons.Rounded.Send,
                                contentDescription = stringResource(R.string.home_note_send),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        onTriggerReaction(ReactionType.GREETING, customNote)
                                        customNote = ""
                                    }
                                    .padding(8.dp)
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reaction_note_input")
                )
            }

            // Prominent "Go Visit" Dual-Character CTA
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .clickable {
                            if (friends.isEmpty()) onGoToFriends() else onOpenVisitPicker()
                        }
                        .testTag("go_visit_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DirectionsWalk,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.visit_title_sheet),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = if (friends.isEmpty()) {
                                    stringResource(R.string.home_visit_no_friends)
                                } else {
                                    stringResource(R.string.home_visit_hint)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            // Balanced 3 + 3 + Featured Sit Together Reaction Buttons
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (selectedFriend != null) {
                            stringResource(R.string.home_send_to, selectedFriend.petName)
                        } else {
                            stringResource(R.string.home_play)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val topRows = listOf(
                        listOf(ReactionType.GREETING, ReactionType.KISS, ReactionType.HUG),
                        listOf(ReactionType.ANGRY, ReactionType.VISIT, ReactionType.SPARKLE)
                    )
                    topRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { reaction ->
                                ReactionActionTile(
                                    reaction = reaction,
                                    onClick = {
                                        onTriggerReaction(reaction, customNote)
                                        customNote = ""
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    // Full-width featured "Sit Together" card matching the cozy star sofa scene
                    val sitReaction = ReactionType.SIT
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 1.dp,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .border(
                                width = 1.5.dp,
                                color = sitReaction.badgeColor.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(22.dp)
                            )
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                onTriggerReaction(sitReaction, customNote)
                                customNote = ""
                            }
                            .testTag("reaction_btn_${sitReaction.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = sitReaction.badgeColor.copy(alpha = 0.16f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Weekend,
                                        contentDescription = stringResource(sitReaction.labelRes),
                                        tint = sitReaction.badgeColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_sofa),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (selectedFriend != null) {
                                        stringResource(R.string.home_sofa_with, selectedFriend.petName)
                                    } else {
                                        stringResource(R.string.home_sofa_preview)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    val giftReactions = listOf(
                        ReactionType.FLOWER,
                        ReactionType.CHOCOLATE,
                        ReactionType.TEA_COFFEE,
                        ReactionType.SELFIE,
                        ReactionType.MAKE_UP,
                        ReactionType.BACK_TO_BACK,
                        ReactionType.GOOD_NIGHT_KISS
                    )
                    Text(
                        text = stringResource(R.string.home_gifts),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(giftReactions, key = { it.name }) { reaction ->
                            ReactionActionTile(
                                reaction = reaction,
                                onClick = {
                                    onTriggerReaction(reaction, customNote)
                                    customNote = ""
                                },
                                modifier = Modifier.width(96.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.visit_wishes),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(QuickWish.entries, key = { it.name }) { wish ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        onTriggerReaction(wish.suggestedReaction, wish.message)
                                        customNote = ""
                                    }
                                    .testTag("home_wish_${wish.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                ) {
                                    Text(
                                        text = stringResource(wish.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // First-launch Friend Connect Prompt
            if (friends.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_connect_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = stringResource(R.string.home_connect_text),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = onGoToFriends,
                                colors = ButtonDefaults.textButtonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                ),
                                modifier = Modifier.testTag("empty_connect_friend_cta")
                            ) {
                                Text(stringResource(R.string.home_connect), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun TargetChip(
    label: String,
    species: PetSpecies,
    avatarStyle: AvatarStyle,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        modifier = Modifier
            .height(48.dp)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(24.dp)
            )
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AvatarThumbnail(
                species = species,
                avatarStyle = avatarStyle,
                contentDescription = label,
                size = 34.dp
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ReactionActionTile(
    reaction: ReactionType,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        modifier = modifier
            .height(86.dp)
            .border(
                width = 1.5.dp,
                color = reaction.badgeColor.copy(alpha = 0.35f),
                shape = RoundedCornerShape(22.dp)
            )
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("reaction_btn_${reaction.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = reaction.badgeColor.copy(alpha = 0.16f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = reaction.icon(),
                        contentDescription = stringResource(reaction.labelRes),
                        tint = reaction.badgeColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(reaction.labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

fun copyCodeToClipboard(context: Context, code: String) {
    if (code.isBlank()) return
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("widifriend Code", code))
    Toast.makeText(context, context.getString(R.string.code_copied, code), Toast.LENGTH_SHORT).show()
}
