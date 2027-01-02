package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.example.R
import com.example.model.Birthday
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

/** On the day itself. [action] celebrates with the friend, or plays the celebration once more. */
@Composable
fun BirthdayCard(text: String, action: String, onClick: () -> Unit, testTag: String) =
    AppCard(modifier = Modifier.testTag(testTag), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                Icons.Rounded.Cake, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Button(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("${testTag}_button")
        ) { Text(action) }
    }

/** For a friend: once the wish is sent, the button only plays the celebration again. */
@Composable
fun FriendBirthdayCard(friendName: String, isWished: Boolean, onCelebrate: () -> Unit, onReplay: () -> Unit, testTag: String) =
    BirthdayCard(
        text = stringResource(if (isWished) R.string.birthday_friend_wished else R.string.birthday_friend, friendName),
        action = stringResource(if (isWished) R.string.birthday_replay else R.string.birthday_celebrate),
        onClick = if (isWished) onReplay else onCelebrate,
        testTag = testTag
    )

/** In the settings: the own birthday, which friends see too. */
@Composable
fun BirthdaySetting(birthday: Birthday?, onChange: (Birthday?) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    AppCard {
        SectionTitle(stringResource(R.string.birthday_title))
        Text(
            text = stringResource(R.string.birthday_about),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ChoicePill(
            label = birthday?.label(LocalContext.current) ?: stringResource(R.string.birthday_add),
            selected = false,
            onClick = { choosing = true },
            testTag = "birthday_button",
            icon = Icons.Rounded.Cake
        )
    }
    if (choosing) BirthdayDialog(
        birthday,
        onDismiss = { choosing = false },
        onChoose = {
            choosing = false
            if (it != birthday) onChange(it)
        }
    )
}

@Composable
private fun BirthdayDialog(birthday: Birthday?, onDismiss: () -> Unit, onChoose: (Birthday?) -> Unit) {
    var month by rememberSaveable { mutableStateOf(birthday?.month) }
    var day by rememberSaveable { mutableStateOf(birthday?.day) }
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val months = remember(locale) { DateFormatSymbols.getInstance(locale).shortMonths.take(Calendar.UNDECIMBER) }
    val chosen = month?.let { m -> day?.let { Birthday(m, it) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.birthday_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ChoiceGrid((1..12).toList(), columns = 4, selected = month, label = { months[it - 1] }, tag = "birthday_month") {
                    month = it
                    day = day?.coerceAtMost(Birthday.daysIn(it))
                }
                ChoiceGrid((1..Birthday.daysIn(month ?: 1)).toList(), columns = 7, selected = day, label = { "$it" }, tag = "birthday_day") {
                    day = it
                }
                if (birthday != null) TextButton(
                    onClick = { onChoose(null) },
                    modifier = Modifier.testTag("birthday_remove")
                ) { Text(stringResource(R.string.birthday_remove), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { chosen?.let(onChoose) },
                enabled = chosen != null,
                modifier = Modifier.testTag("birthday_save")
            ) { Text(stringResource(R.string.birthday_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.friend_cancel)) } }
    )
}

@Composable
private fun ChoiceGrid(
    choices: List<Int>,
    columns: Int,
    selected: Int?,
    label: (Int) -> String,
    tag: String,
    onSelect: (Int) -> Unit
) = Column {
    choices.chunked(columns).forEach { row ->
        Row {
            row.forEach { choice ->
                val isSelected = choice == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .selectable(isSelected, role = Role.RadioButton) { onSelect(choice) }
                        .testTag("${tag}_$choice")
                ) {
                    Text(
                        text = label(choice),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            repeat(columns - row.size) { Box(Modifier.weight(1f)) }
        }
    }
}
