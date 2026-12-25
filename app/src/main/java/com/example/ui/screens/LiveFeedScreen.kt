package com.example.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.SentimentVeryDissatisfied
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AvatarStyle
import com.example.model.InteractionStatus
import com.example.model.PetInteraction
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.VisitTexts
import com.example.model.labelRes
import com.example.model.momentRes
import com.example.ui.components.AvatarThumbnail
import com.example.ui.components.icon
import com.example.ui.theme.AngryColor
import com.example.ui.theme.GreetingColor
import com.example.ui.theme.KissColor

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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = stringResource(R.string.feed_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.feed_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (interactions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy((-12).dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarThumbnail(
                                    species = PetSpecies.GIRL,
                                    avatarStyle = AvatarStyle.defaultFor(PetSpecies.GIRL),
                                    contentDescription = "",
                                    size = 68.dp
                                )
                                AvatarThumbnail(
                                    species = PetSpecies.BOY,
                                    avatarStyle = AvatarStyle.defaultFor(PetSpecies.BOY),
                                    contentDescription = "",
                                    size = 68.dp
                                )
                            }
                            Text(
                                text = stringResource(R.string.feed_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.feed_empty_text),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(interactions, key = { it.id.ifBlank { "${it.senderUid}_${it.createdAt}" } }) { ix ->
                    InteractionCard(
                        interaction = ix,
                        isIncoming = ix.recipientUid == currentUserId,
                        onReply = { type -> onReply(ix, type) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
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

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("interaction_card_${interaction.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box {
                    AvatarThumbnail(
                        species = interaction.senderSpeciesEnum,
                        avatarStyle = interaction.senderAvatarStyleObj,
                        contentDescription = interaction.senderPetName,
                        size = 52.dp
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
                            tint = androidx.compose.ui.graphics.Color.White,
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
                        style = MaterialTheme.typography.titleSmall,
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
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = reaction.badgeColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "“${VisitTexts.shown(LocalContext.current, reaction, interaction.note)}”",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = { onReply(ReactionType.GREETING) },
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = GreetingColor.copy(alpha = 0.16f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.testTag("reply_wave_${interaction.id}")
                ) {
                    Icon(Icons.Rounded.WavingHand, null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(stringResource(R.string.reply_wave), style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = { onReply(ReactionType.KISS) },
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = KissColor.copy(alpha = 0.14f),
                        contentColor = KissColor
                    ),
                    modifier = Modifier.testTag("reply_kiss_${interaction.id}")
                ) {
                    Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(stringResource(R.string.reply_kiss), style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = { onReply(ReactionType.ANGRY) },
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = AngryColor.copy(alpha = 0.14f),
                        contentColor = AngryColor
                    ),
                    modifier = Modifier.testTag("reply_angry_${interaction.id}")
                ) {
                    Icon(Icons.Rounded.SentimentVeryDissatisfied, null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(stringResource(R.string.reply_grump), style = MaterialTheme.typography.labelMedium)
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
