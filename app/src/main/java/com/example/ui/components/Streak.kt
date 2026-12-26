package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FriendStreak

private val Flame = Color(0xFFFF7043)

/** The flame burns once the two have met today. */
@Composable
fun StreakLine(streak: FriendStreak, modifier: Modifier = Modifier) = Row(
    modifier = modifier.semantics(mergeDescendants = true) {},
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
    Icon(
        imageVector = Icons.Rounded.LocalFireDepartment,
        contentDescription = null,
        tint = if (streak.metToday) Flame else MaterialTheme.colorScheme.outline,
        modifier = Modifier.size(20.dp)
    )
    Text(
        text = pluralStringResource(R.plurals.streak_days, streak.days, streak.days),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface
    )
    if (!streak.metToday) Text(
        text = stringResource(R.string.streak_today_open),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** On the home screen, only while a streak is about to end. */
@Composable
fun StreakReminder(friendName: String, streak: FriendStreak, onClick: () -> Unit) = AppCard(
    modifier = Modifier
        .clip(MaterialTheme.shapes.large)
        .clickable(role = Role.Button, onClick = onClick)
        .testTag("streak_reminder"),
    color = MaterialTheme.colorScheme.secondaryContainer
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = Flame, modifier = Modifier.size(28.dp))
        Text(
            text = stringResource(R.string.streak_at_risk, friendName, streak.days),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}
