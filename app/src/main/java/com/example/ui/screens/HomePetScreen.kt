package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Countdown
import com.example.model.DayRhythm
import com.example.model.FriendLink
import com.example.model.FriendStreak
import com.example.model.PetMood
import com.example.model.QuickWish
import com.example.model.ReactionType
import com.example.model.UserProfile
import com.example.model.labelRes
import com.example.ui.StageAnimationEvent
import com.example.ui.components.AppCard
import com.example.ui.components.AvatarChoice
import com.example.ui.components.BirthdayCard
import com.example.ui.components.ChoicePill
import com.example.ui.components.CircleChoice
import com.example.ui.components.CountdownCard
import com.example.ui.components.FriendBirthdayCard
import com.example.ui.components.InteractivePetStage
import com.example.ui.components.PomodoroButton
import com.example.ui.components.PomodoroCard
import com.example.ui.components.PomodoroSheet
import com.example.ui.components.ReactionGrid
import com.example.ui.components.ReminderButton
import com.example.ui.components.ReminderCard
import com.example.ui.components.ReminderSheet
import com.example.ui.components.ScreenHeader
import com.example.ui.components.ScreenPadding
import com.example.ui.components.SectionTitle
import com.example.ui.components.StreakReminder
import com.example.ui.components.fieldColors
import com.example.ui.components.icon
import com.example.ui.components.rememberNow
import com.example.ui.components.rememberPomodoro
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
    onGoToFriends: () -> Unit,
    /** Whether [friends] are there yet. */
    friendsLoaded: Boolean = true,
    streaks: Map<String, FriendStreak> = emptyMap(),
    onKeepStreak: (FriendLink) -> Unit = {},
    isOwnBirthday: Boolean = false,
    /** Whose birthday is today. */
    birthdayFriends: List<FriendLink> = emptyList(),
    /** By uid: who has the wish already. */
    wishedFriends: Set<String> = emptySet(),
    onWish: (FriendLink) -> Unit = {},
    /** Plays the celebration for this name. */
    onCelebrate: (String) -> Unit = {},
    /** What comes next with friends, the nearest first. */
    countdowns: List<Countdown> = emptyList(),
    onOpenFriend: (uid: String) -> Unit = {},
    /** For members of a family group: the "I'm fine" button. */
    familyOk: (@Composable () -> Unit)? = null
) {
    val widget by rememberWidgetState()
    val now by rememberNow()
    val reminders by rememberReminders()
    val pomodoro by rememberPomodoro()
    var showReminders by remember { mutableStateOf(false) }
    var showPomodoro by remember { mutableStateOf(false) }
    // At night and in the morning it follows the hour, until a mood is picked
    val shownMood = DayRhythm.shownMood(profile.moodEnum, widget.moodAt, now)
    var customNote by rememberSaveable { mutableStateOf("") }
    val selectedFriend = friends.firstOrNull { it.friendUid == selectedFriendUid }
    val isVisitorFriend = activeEvent?.incomingInteraction?.senderUid?.let { senderUid ->
        friends.any { it.friendUid == senderUid }
    } ?: true

    fun send(reaction: ReactionType, note: String = customNote) {
        onTriggerReaction(reaction, note)
        customNote = ""
    }

    if (showReminders) ReminderSheet(profile.petName, reminders, onDismiss = { showReminders = false })
    if (showPomodoro) PomodoroSheet(profile.petName, pomodoro, onDismiss = { showPomodoro = false })

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = ScreenPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ScreenHeader("widifriend") {
                    PomodoroButton(isRunning = pomodoro != null, onClick = { showPomodoro = true })
                    ReminderButton(reminders, onClick = { showReminders = true })
                }
            }

            // On top, where nobody has to look for it
            if (familyOk != null) item { familyOk() }

            // With whom: alone or with a friend
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    item {
                        AvatarChoice(
                            label = stringResource(R.string.home_solo),
                            species = profile.speciesEnum,
                            avatarStyle = profile.avatarStyleObj,
                            selected = selectedFriend == null,
                            onClick = { onSelectFriend(null) },
                            testTag = "target_solo_chip"
                        )
                    }
                    items(friends, key = { it.friendUid }) { friend ->
                        AvatarChoice(
                            label = friend.petName,
                            species = friend.speciesEnum,
                            avatarStyle = friend.avatarStyleObj,
                            selected = selectedFriendUid == friend.friendUid,
                            onClick = { onSelectFriend(friend.friendUid) },
                            testTag = "target_friend_${friend.friendUid}"
                        )
                    }
                    item {
                        CircleChoice(
                            label = stringResource(R.string.home_add),
                            selected = false,
                            source = remember { MutableInteractionSource() },
                            onClick = onGoToFriends,
                            modifier = Modifier.testTag("add_friend_strip_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.home_add_friend),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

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

            if (isOwnBirthday) item {
                BirthdayCard(
                    text = stringResource(R.string.birthday_own, profile.petName),
                    action = stringResource(R.string.birthday_replay),
                    onClick = { onCelebrate(profile.petName) },
                    testTag = "own_birthday"
                )
            }
            items(birthdayFriends, key = { "birthday_${it.friendUid}" }) { friend ->
                FriendBirthdayCard(
                    friendName = friend.petName,
                    isWished = friend.friendUid in wishedFriends,
                    onCelebrate = { onWish(friend) },
                    onReplay = { onCelebrate(friend.petName) },
                    testTag = "birthday_${friend.friendUid}"
                )
            }

            if (countdowns.isNotEmpty()) item { CountdownCard(countdowns, onOpenFriend) }

            widget.reminder?.let { due ->
                item { ReminderCard(profile.petName, due, onOpen = { showReminders = true }) }
            }

            pomodoro?.let { running -> item { PomodoroCard(running) } }

            item {
                if (friends.isEmpty() && friendsLoaded) ConnectCard(onGoToFriends)
                else Button(
                    enabled = friends.isNotEmpty(),
                    onClick = onOpenVisitPicker,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("go_visit_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.visit_title_sheet))
                }
            }

            // The longest streak that would end tonight
            friends.filter { streaks[it.friendUid]?.isAtRisk == true }.maxByOrNull { streaks.getValue(it.friendUid).days }?.let { friend ->
                item { StreakReminder(friend.petName, streaks.getValue(friend.friendUid), onClick = { onKeepStreak(friend) }) }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(stringResource(R.string.home_mood_title))
                    if (shownMood != profile.moodEnum) {
                        Text(
                            text = if (shownMood == PetMood.WAKING) {
                                stringResource(R.string.home_waking, profile.petName)
                            } else {
                                stringResource(R.string.home_sleeps, profile.petName, DayRhythm.Part.MORNING.startHour)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("day_rhythm_note")
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PetMood.selectableMoods, key = { it.name }) { mood ->
                            ChoicePill(
                                label = stringResource(mood.labelRes),
                                selected = shownMood == mood,
                                onClick = { onSelectMood(mood) },
                                testTag = "mood_chip_${mood.name.lowercase()}",
                                icon = mood.icon(),
                                iconTint = mood.badgeColor,
                                container = MaterialTheme.colorScheme.surfaceContainerLowest
                            )
                        }
                    }
                }
            }

            // Everything that can be sent: a note goes along with whatever is tapped next
            item {
                AppCard {
                    SectionTitle(
                        if (selectedFriend != null) stringResource(R.string.home_send_to, selectedFriend.petName)
                        else stringResource(R.string.home_play)
                    )
                    TextField(
                        value = customNote,
                        onValueChange = { if (it.length <= 100) customNote = it },
                        placeholder = { Text(stringResource(R.string.home_note)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        trailingIcon = if (customNote.isBlank()) null else {
                            {
                                IconButton(onClick = { send(ReactionType.GREETING) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = stringResource(R.string.home_note_send),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        },
                        colors = fieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reaction_note_input")
                    )
                    ReactionGrid(selected = null, onSelect = { send(it) }, tagPrefix = "reaction_btn")
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(stringResource(R.string.visit_wishes))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(QuickWish.entries, key = { it.name }) { wish ->
                            ChoicePill(
                                label = stringResource(wish.labelRes),
                                selected = false,
                                onClick = { send(wish.suggestedReaction, wish.message) },
                                testTag = "home_wish_${wish.name.lowercase()}",
                                container = MaterialTheme.colorScheme.surfaceContainerLowest
                            )
                        }
                    }
                }
            }
        }
    }
}

/** In the place of the visit button, until there is somebody to visit. */
@Composable
private fun ConnectCard(onGoToFriends: () -> Unit) {
    AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.home_connect_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = stringResource(R.string.home_connect_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Button(
            onClick = onGoToFriends,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("empty_connect_friend_cta")
        ) { Text(stringResource(R.string.home_add_friend)) }
    }
}

fun copyCodeToClipboard(context: Context, code: String) {
    if (code.isBlank()) return
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("widifriend Code", code))
    Toast.makeText(context, context.getString(R.string.code_copied, code), Toast.LENGTH_SHORT).show()
}
