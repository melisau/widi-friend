package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LovedOne
import com.example.data.LovedOnes
import com.example.model.FriendLink

/** In the settings: who is always on the widget, and what the owner calls them. */
@Composable
fun LovedOneSetting(chosen: LovedOne?, friends: List<FriendLink>, onChoose: (FriendLink?) -> Unit) {
    val context = LocalContext.current
    val canTurn = chosen != null || friends.isNotEmpty()
    AppCard {
        SectionTitle(stringResource(R.string.loved_one_title))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = chosen != null, enabled = canTurn, role = Role.Switch) { on ->
                    onChoose(if (on) friends.first() else null)
                }
                .testTag("loved_one_switch"),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.loved_one_switch),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(if (canTurn) R.string.loved_one_about else R.string.loved_one_no_friends),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = chosen != null, onCheckedChange = null, enabled = canTurn)
        }
        if (chosen == null) return@AppCard

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            friends.forEach { friend ->
                AvatarChoice(
                    label = friend.petName,
                    species = friend.speciesEnum,
                    avatarStyle = friend.avatarStyleObj,
                    selected = friend.friendUid == chosen.uid,
                    onClick = { if (friend.friendUid != chosen.uid) onChoose(friend) },
                    testTag = "loved_one_${friend.friendUid}"
                )
            }
        }
        var label by rememberSaveable(chosen.uid) { mutableStateOf(chosen.label) }
        TextField(
            value = label,
            onValueChange = {
                if (it.length <= 24) {
                    label = it
                    LovedOnes.rename(context, it)
                }
            },
            label = { Text(stringResource(R.string.loved_one_label)) },
            placeholder = { Text(chosen.petName) },
            supportingText = { Text(stringResource(R.string.loved_one_label_hint)) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = fieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("loved_one_label_input")
        )
        if (chosen.utcOffset == null) Text(
            text = stringResource(R.string.loved_one_no_time),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
