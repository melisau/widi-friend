package com.example.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.InteractionStatus
import com.example.model.PetInteraction
import com.example.model.ReactionType
import com.example.model.VisitTexts
import com.example.model.labelRes
import com.example.model.momentRes
import com.example.ui.components.AppCard
import com.example.ui.components.AvatarThumbnail
import com.example.ui.components.ChoicePill
import com.example.ui.components.EmptyState
import com.example.ui.components.PillRow
import com.example.ui.components.ScreenHeader
import com.example.ui.components.ScreenPadding
import com.example.ui.components.icon

@Composable
fun LiveFeedScreen(
    currentUserId: String,
    interactions: List<PetInteraction>,
    onReply: (PetInteraction, ReactionType) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = ScreenPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ScreenHeader(stringResource(R.string.feed_title)) }

            if (interactions.isEmpty()) {
                item { EmptyState(stringResource(R.string.feed_empty_title), stringResource(R.string.feed_empty_text)) }
            } else {
                items(interactions, key = { it.id.ifBlank { "${it.senderUid}_${it.createdAt}" } }) { ix ->
                    InteractionCard(
                        interaction = ix,
                        isIncoming = ix.recipientUid == currentUserId,
                        onReply = { type -> onReply(ix, type) }
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractionCard(
    interaction: PetInteraction,
    isIncoming: Boolean,
    onReply: (ReactionType) -> Unit
) {
    val reaction = interaction.typeEnum
    val millis = interaction.createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val timeLabel = DateUtils.getRelativeTimeSpanString(
        millis,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS
    ).toString()

    AppCard(modifier = Modifier.testTag("interaction_card_${interaction.id}")) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box {
                AvatarThumbnail(
                    species = interaction.senderSpeciesEnum,
                    avatarStyle = interaction.senderAvatarStyleObj,
                    contentDescription = interaction.senderPetName,
                    size = 48.dp
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(reaction.badgeColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = reaction.icon(),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isIncoming) {
                        stringResource(reaction.momentRes, interaction.senderPetName)
                    } else {
                        stringResource(R.string.feed_sent, interaction.recipientPetName, stringResource(reaction.labelRes))
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${interaction.senderOwnerLabel} • $timeLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!isIncoming) DeliveryStatus(interaction)
            }
        }

        if (interaction.note.isNotBlank()) {
            Text(
                text = "“${VisitTexts.shown(LocalContext.current, reaction, interaction.note)}”",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // An own visit waits for the friend's answer
        if (isIncoming) {
            PillRow {
                listOf(
                    Triple(ReactionType.GREETING, R.string.reply_wave, "wave"),
                    Triple(ReactionType.KISS, R.string.reply_kiss, "kiss"),
                    Triple(ReactionType.ANGRY, R.string.reply_grump, "angry")
                ).forEach { (type, label, tag) ->
                    ChoicePill(
                        label = stringResource(label),
                        selected = false,
                        onClick = { onReply(type) },
                        testTag = "reply_${tag}_${interaction.id}",
                        icon = type.icon(),
                        iconTint = type.badgeColor
                    )
                }
            }
        }
    }
}

/** Tells the sender whether the friend has seen or answered the visit. */
@Composable
private fun DeliveryStatus(interaction: PetInteraction) {
    val (icon, text) = when (interaction.statusEnum) {
        InteractionStatus.SENT -> Icons.Rounded.Done to R.string.visit_status_sent
        InteractionStatus.SEEN -> Icons.Rounded.DoneAll to R.string.visit_status_seen
        InteractionStatus.REPLIED -> Icons.AutoMirrored.Rounded.Reply to R.string.visit_status_replied
    }
    val color = if (interaction.statusEnum == InteractionStatus.SENT) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.primary
    }
    Row(
        modifier = Modifier
            .padding(top = 2.dp)
            .testTag("visit_status_${interaction.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(text = stringResource(text), style = MaterialTheme.typography.labelSmall, color = color)
    }
}
