package com.example.ui.components

import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.R
import com.example.reminders.Reminder
import com.example.reminders.ReminderKind
import com.example.reminders.ReminderNotification
import com.example.reminders.Reminders
import java.util.Calendar
import java.util.Date

private val INTERVALS = listOf(
    30 to R.string.reminder_every_30,
    60 to R.string.reminder_every_60,
    90 to R.string.reminder_every_90,
    120 to R.string.reminder_every_120,
    180 to R.string.reminder_every_180,
    240 to R.string.reminder_every_240,
)

fun ReminderKind.icon(): ImageVector = when (this) {
    ReminderKind.WATER -> Icons.Rounded.LocalDrink
    ReminderKind.MEDICINE -> Icons.Rounded.Medication
    ReminderKind.WORK -> Icons.Rounded.LaptopMac
    ReminderKind.OTHER -> Icons.Rounded.Alarm
}

private fun clock(context: Context, minutes: Int): String {
    val time = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minutes / 60)
        set(Calendar.MINUTE, minutes % 60)
    }
    return DateFormat.getTimeFormat(context).format(Date(time.timeInMillis))
}

fun Reminder.schedule(context: Context): String {
    val whenText = if (everyMinutes == 0) clock(context, start) else {
        val every = INTERVALS.firstOrNull { it.first == everyMinutes }?.let { context.getString(it.second) }
            ?: context.getString(R.string.reminder_every_minutes, everyMinutes)
        context.getString(R.string.reminder_span, every, clock(context, start), clock(context, end))
    }
    val dayText = when (days) {
        Reminder.EVERY_DAY -> context.getString(R.string.reminder_every_day)
        Reminder.WEEKDAYS -> context.getString(R.string.reminder_weekdays)
        else -> context.resources.getStringArray(R.array.days_short).filterIndexed { index, _ -> days and (1 shl index) != 0 }.joinToString(" ")
    }
    return "$whenText, $dayText"
}

/** The way to the reminders on the home page; a dot shows that some are on. */
@Composable
fun ReminderButton(all: List<Reminder>, onClick: () -> Unit) {
    val active = all.count { it.isOn }
    val description = stringResource(R.string.reminder_channel_name) +
        if (active == 0) "" else ", " + pluralStringResource(R.plurals.reminders_on, active, active)
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp).testTag("reminders_button")) {
        BadgedBox(badge = { if (active > 0) Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
            Icon(Icons.Rounded.Alarm, description, tint = MaterialTheme.colorScheme.onBackground)
        }
    }
}

/** A reminder that waits for the answer. */
@Composable
fun ReminderCard(petName: String, now: Reminder, onOpen: () -> Unit) {
    val context = LocalContext.current.applicationContext
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag("reminder_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(now.kind.icon(), null, Modifier.size(24.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(now.message(context), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.reminder_from, petName), style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { Reminders.done(context, now.id) }, modifier = Modifier.testTag("reminder_done")) { Text(stringResource(R.string.reminder_done)) }
                TextButton(
                    onClick = { Reminders.later(context, now.id) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                ) { Text(stringResource(R.string.reminder_later)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSheet(petName: String, reminders: List<Reminder>, onDismiss: () -> Unit) {
    var edited by remember { mutableStateOf<Reminder?>(null) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
            val current = edited
            if (current == null) ReminderList(petName, reminders, onEdit = { edited = it })
            else ReminderEditor(current, isNew = reminders.none { it.id == current.id }, onChange = { edited = it }, onClose = { edited = null })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderList(petName: String, reminders: List<Reminder>, onEdit: (Reminder) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    Text(stringResource(R.string.reminder_channel_name), style = MaterialTheme.typography.headlineSmall)
    Text(
        stringResource(R.string.reminder_about, petName),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    for (reminder in reminders.sortedBy { it.start }) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onEdit(reminder) }.testTag("reminder_${reminder.kind.name.lowercase()}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(reminder.kind.icon(), stringResource(reminder.kind.labelRes), Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(reminder.message(context), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(reminder.schedule(context), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = reminder.isOn,
                onCheckedChange = { Reminders.save(app, reminder.copy(isOn = it)) },
                modifier = Modifier.semantics { contentDescription = reminder.message(context) }
            )
        }
    }
    Text(stringResource(R.string.reminder_add), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (kind in ReminderKind.entries) {
            FilterChip(
                selected = false,
                onClick = { onEdit(Reminder.suggestion(kind)) },
                label = { Text(stringResource(kind.labelRes)) },
                leadingIcon = { Icon(kind.icon(), null, Modifier.size(18.dp)) },
                modifier = Modifier.testTag("add_reminder_${kind.name.lowercase()}")
            )
        }
    }
    SoundSettings(petName)
    PhoneSettingNotes()
}

/** What keeps the character from reminding on time, and the way to change it. */
@Composable
internal fun PhoneSettingNotes() {
    val context = LocalContext.current
    val app = context.applicationContext
    var mayNotify by remember { mutableStateOf(true) }
    var isPunctual by remember { mutableStateOf(true) }
    // Both can change in the settings of the phone
    LifecycleResumeEffect(Unit) {
        mayNotify = ReminderNotification.isAllowed(app)
        isPunctual = Reminders.isPunctual(app)
        onPauseOrDispose { }
    }
    if (!mayNotify) {
        SettingNote(stringResource(R.string.reminder_no_notifications), stringResource(R.string.reminder_turn_on)) {
            open(context, if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            } else details(context))
        }
    }
    if (!isPunctual && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        SettingNote(stringResource(R.string.reminder_late), stringResource(R.string.reminder_allow)) {
            open(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", context.packageName, null)))
        }
    }
}

private fun details(context: Context) =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

internal fun open(context: Context, settings: Intent) = try {
    context.startActivity(settings)
} catch (_: ActivityNotFoundException) {
    context.startActivity(details(context))
}

@Composable
internal fun SettingNote(text: String, action: String, onClick: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(modifier = Modifier.padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
            TextButton(onClick = onClick) { Text(action) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderEditor(reminder: Reminder, isNew: Boolean, onChange: (Reminder) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    val repeats = reminder.everyMinutes > 0

    @Composable
    fun TimeButton(@StringRes label: Int, minutes: Int, onPick: (Int) -> Unit) {
        OutlinedButton(onClick = {
            TimePickerDialog(
                context, { _, hour, minute -> onPick(hour * 60 + minute) },
                minutes / 60, minutes % 60, DateFormat.is24HourFormat(context)
            ).show()
        }) { Text(stringResource(label, clock(context, minutes))) }
    }

    Text(stringResource(if (isNew) R.string.reminder_new else R.string.reminder_change), style = MaterialTheme.typography.headlineSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (kind in ReminderKind.entries) {
            FilterChip(
                selected = reminder.kind == kind,
                onClick = { onChange(reminder.copy(kind = kind)) },
                label = { Text(stringResource(kind.labelRes)) },
                leadingIcon = { Icon(kind.icon(), null, Modifier.size(18.dp)) }
            )
        }
    }
    TextField(
        value = reminder.text,
        onValueChange = { onChange(reminder.copy(text = it.replace('\n', ' ').take(Reminder.MAX_TEXT))) },
        label = { Text(stringResource(R.string.reminder_what)) },
        placeholder = { Text(stringResource(reminder.kind.textRes)) },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth().testTag("reminder_text")
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !repeats, onClick = { onChange(reminder.copy(everyMinutes = 0)) }, label = { Text(stringResource(R.string.reminder_once)) })
        FilterChip(
            selected = repeats,
            onClick = {
                if (!repeats) onChange(
                    reminder.copy(everyMinutes = 120, end = if (reminder.end != reminder.start) reminder.end else 21 * 60)
                )
            },
            label = { Text(stringResource(R.string.reminder_several)) }
        )
    }
    if (repeats) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((minutes, label) in INTERVALS) {
                FilterChip(
                    selected = reminder.everyMinutes == minutes,
                    onClick = { onChange(reminder.copy(everyMinutes = minutes)) },
                    label = { Text(stringResource(label)) }
                )
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TimeButton(if (repeats) R.string.reminder_time_from else R.string.reminder_time_at, reminder.start) { onChange(reminder.copy(start = it)) }
        if (repeats) TimeButton(R.string.reminder_time_to, reminder.end) { onChange(reminder.copy(end = it)) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        stringArrayResource(R.array.days_short).forEachIndexed { index, name ->
            val bit = 1 shl index
            FilterChip(
                selected = reminder.days and bit != 0,
                onClick = { onChange(reminder.copy(days = reminder.days xor bit)) },
                label = { Text(name) }
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(
            onClick = {
                Reminders.save(app, reminder.copy(text = reminder.text.trim(), isOn = true))
                onClose()
            },
            enabled = reminder.days != 0,
            modifier = Modifier.testTag("reminder_save")
        ) { Text(stringResource(R.string.reminder_save)) }
        TextButton(onClick = onClose) { Text(stringResource(R.string.friend_cancel)) }
        if (!isNew) {
            TextButton(onClick = {
                Reminders.remove(app, reminder.id)
                onClose()
            }) { Text(stringResource(R.string.reminder_delete), color = MaterialTheme.colorScheme.error) }
        }
    }
}
