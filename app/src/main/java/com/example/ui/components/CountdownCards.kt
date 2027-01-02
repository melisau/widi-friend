package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Birthday
import com.example.model.CalendarDay
import com.example.model.Countdown
import com.example.model.DayKind
import com.example.model.FriendDays

/** More would push everything else off the home screen. */
private const val MOST_ROWS = 3
private const val DAY_MS = 86_400_000L

private val DayKind.icon: ImageVector
    get() = when (this) {
        DayKind.REUNION -> Icons.Rounded.Favorite
        DayKind.ANNIVERSARY -> Icons.Rounded.Star
        DayKind.BIRTHDAY -> Icons.Rounded.Cake
    }

/** On the home screen: the next days, each leads to the friend it is about. */
@Composable
fun CountdownCard(countdowns: List<Countdown>, onOpen: (uid: String) -> Unit) =
    AppCard(modifier = Modifier.testTag("countdown_card"), color = MaterialTheme.colorScheme.secondaryContainer) {
        countdowns.take(MOST_ROWS).forEach { next ->
            DayRow(
                kind = next.kind, title = next.text(LocalContext.current), detail = next.name,
                onClick = { onOpen(next.uid) }, testTag = "countdown_${next.kind.name.lowercase()}_${next.uid}"
            )
        }
    }

/** In the friend's home: the days of the two, to look at and to change. */
@Composable
fun FriendDaysCard(days: FriendDays, today: Long, onChange: (DayKind, CalendarDay?) -> Unit) {
    val context = LocalContext.current
    val countdowns = days.countdowns(today).associateBy { it.kind }
    var choosing by rememberSaveable { mutableStateOf<DayKind?>(null) }

    AppCard(modifier = Modifier.testTag("friend_days")) {
        SectionTitle(stringResource(R.string.days_title))
        DayRow(
            kind = DayKind.REUNION,
            title = countdowns[DayKind.REUNION]?.text(context) ?: stringResource(R.string.days_reunion_add),
            detail = days.reunionDay?.takeIf { DayKind.REUNION in countdowns }?.label(context)
                ?: stringResource(R.string.days_reunion_about),
            onClick = { choosing = DayKind.REUNION },
            testTag = "days_reunion"
        )
        DayRow(
            kind = DayKind.ANNIVERSARY,
            title = countdowns[DayKind.ANNIVERSARY]?.text(context) ?: stringResource(R.string.days_anniversary_add),
            detail = days.anniversaryDay?.label(context) ?: stringResource(R.string.days_anniversary_about),
            onClick = { choosing = DayKind.ANNIVERSARY },
            testTag = "days_anniversary"
        )
        countdowns[DayKind.BIRTHDAY]?.let { birthday ->
            DayRow(
                kind = DayKind.BIRTHDAY,
                title = birthday.text(context),
                detail = Birthday.parse(days.birthday)?.label(context).orEmpty(),
                onClick = null,
                testTag = "days_birthday"
            )
        }
        Text(
            text = stringResource(R.string.days_both, days.name),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    choosing?.let { kind ->
        DayDialog(
            kind = kind,
            current = when (kind) {
                DayKind.REUNION -> days.reunionDay?.takeIf { it.number >= today }
                else -> days.anniversaryDay
            },
            today = today,
            onDismiss = { choosing = null },
            onChoose = {
                choosing = null
                onChange(kind, it)
            }
        )
    }
}

@Composable
private fun DayRow(kind: DayKind, title: String, detail: String, onClick: (() -> Unit)?, testTag: String) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.small)
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
        .heightIn(min = 48.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
) {
    Icon(kind.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
    Column(Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A reunion is still to come, an anniversary has begun already. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayDialog(
    kind: DayKind,
    current: CalendarDay?,
    today: Long,
    onDismiss: () -> Unit,
    onChoose: (CalendarDay?) -> Unit
) {
    val isReunion = kind == DayKind.REUNION
    val thisYear = CalendarDay.of(today).year
    val state = rememberDatePickerState(
        initialSelectedDateMillis = current?.let { it.number * DAY_MS },
        initialDisplayedMonthMillis = (current?.number ?: today) * DAY_MS,
        yearRange = if (isReunion) thisYear..thisYear + 5 else 1940..thisYear,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val day = Math.floorDiv(utcTimeMillis, DAY_MS)
                return if (isReunion) day >= today else day <= today
            }
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let { onChoose(CalendarDay.of(Math.floorDiv(it, DAY_MS))) } },
                enabled = state.selectedDateMillis != null,
                modifier = Modifier.testTag("days_save")
            ) { Text(stringResource(R.string.birthday_save)) }
        },
        dismissButton = {
            if (current != null) TextButton(onClick = { onChoose(null) }, modifier = Modifier.testTag("days_remove")) {
                Text(stringResource(R.string.days_remove), color = MaterialTheme.colorScheme.error)
            }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.friend_cancel)) }
        }
    ) {
        DatePicker(
            state = state,
            title = {
                Text(
                    text = stringResource(if (isReunion) R.string.days_reunion else R.string.days_anniversary),
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                )
            }
        )
    }
}
