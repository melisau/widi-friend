package com.example.ui.screens

import android.os.SystemClock
import android.text.format.DateUtils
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CalendarDay
import com.example.model.DayKind
import com.example.model.FriendDays
import com.example.model.FriendLink
import com.example.model.FriendStreak
import com.example.model.PetHome
import com.example.model.PetMood
import com.example.model.ReactionType
import com.example.model.WeatherEffect
import com.example.model.dayNumber
import com.example.ui.StageAnimationEvent
import com.example.ui.components.AppCard
import com.example.ui.components.FriendBirthdayCard
import com.example.ui.components.FriendDaysCard
import com.example.ui.components.InteractivePetStage
import com.example.ui.components.ReactionGrid
import com.example.ui.components.SectionTitle
import com.example.ui.components.StreakLine
import com.example.ui.components.rememberNow

/** Two taps in quick succession are one visit. */
private const val MIN_GAP_MS = 1_500L

/**
 * A friend's room with their character, mood and weather, live. Whatever is sent from here plays
 * here too, with both characters.
 */
@Composable
fun FriendHomeScreen(
    friend: FriendLink,
    /** Null while it is not known, or if the friend has an older version. */
    home: PetHome?,
    /** Only what happens between the two, see [StageAnimationEvent.isWith]. */
    activeEvent: StageAnimationEvent?,
    onBack: () -> Unit,
    onSend: (ReactionType) -> Unit,
    onOpenVisitPicker: () -> Unit,
    onDismissEvent: () -> Unit,
    onReplyVisitor: (ReactionType) -> Unit,
    streak: FriendStreak? = null,
    isBirthday: Boolean = false,
    /** The friend has the birthday wish already. */
    isWished: Boolean = false,
    onWish: () -> Unit = {},
    /** Plays the celebration again. */
    onCelebrate: () -> Unit = {},
    /** The days of the two, see [com.example.data.DaysTogether]. */
    days: FriendDays? = null,
    onSetDay: (DayKind, CalendarDay?) -> Unit = { _, _ -> }
) {
    var lastSentAt by remember { mutableStateOf<Long?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("friend_home_${friend.friendUid}"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("friend_home_back")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.friend_home_back),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.friend_home_title, friend.petName),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = updatedLabel(home),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("friend_home_updated")
                    )
                }
            }

            InteractivePetStage(
                ownSpecies = friend.speciesEnum,
                ownAvatarStyle = friend.avatarStyleObj,
                ownPetName = friend.petName,
                ownMood = home?.moodEnum ?: PetMood.HAPPY,
                activeEvent = activeEvent,
                isSenderAlreadyFriend = true,
                onPetTapped = {},
                onDismissVisitor = onDismissEvent,
                onAddVisitorAsFriend = {},
                onReplyVisitor = onReplyVisitor,
                weatherEffect = home?.weatherEnum ?: WeatherEffect.NONE
            )

            if (isBirthday) FriendBirthdayCard(friend.petName, isWished, onWish, onCelebrate, testTag = "friend_home_birthday")

            if (streak != null) StreakLine(streak, Modifier.testTag("friend_home_streak"))

            if (days != null) {
                val now by rememberNow()
                FriendDaysCard(days, dayNumber(now), onSetDay)
            }

            AppCard {
                SectionTitle(stringResource(R.string.friend_home_actions))
                ReactionGrid(
                    selected = activeEvent?.takeIf { !it.isVisitor }?.type,
                    onSelect = { type ->
                        val now = SystemClock.elapsedRealtime()
                        if (lastSentAt?.let { now - it < MIN_GAP_MS } != true) {
                            lastSentAt = now
                            onSend(type)
                        }
                    },
                    tagPrefix = "home_send"
                )
            }
            Button(
                onClick = onOpenVisitPicker,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("friend_home_note_button")
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.friend_home_with_note), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun updatedLabel(home: PetHome?): String {
    if (home == null) return stringResource(R.string.friend_home_not_shared)
    val now by rememberNow()
    val at = home.updatedAt?.toDate()?.time ?: now
    return if (now - at < DateUtils.MINUTE_IN_MILLIS) {
        stringResource(R.string.friend_home_updated_now)
    } else {
        stringResource(
            R.string.friend_home_updated,
            DateUtils.getRelativeTimeSpanString(at, now, DateUtils.MINUTE_IN_MILLIS).toString()
        )
    }
}
