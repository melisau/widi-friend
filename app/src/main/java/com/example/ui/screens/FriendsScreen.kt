package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AvatarStyle
import com.example.model.FriendCodeEntry
import com.example.model.FriendLink
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.UserProfile
import com.example.ui.components.AvatarThumbnail
import com.example.ui.theme.KissColor

@Composable
fun FriendsScreen(
    profile: UserProfile,
    friends: List<FriendLink>,
    lookupPreview: FriendCodeEntry?,
    isBusy: Boolean,
    onLookupCode: (String) -> Unit,
    onConfirmAddFriend: (FriendCodeEntry) -> Unit,
    onDismissPreview: () -> Unit,
    onOpenVisitForFriend: (FriendLink) -> Unit,
    onSendToFriend: (FriendLink, ReactionType) -> Unit,
    onRemoveFriend: (FriendLink) -> Unit
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Friends",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Connect phones using 6-letter widifriend codes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Share My Friend Code Card
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "MY FRIEND CODE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                            letterSpacing = 1.5.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = profile.friendCode.ifBlank { "------" },
                            style = MaterialTheme.typography.displaySmall.copy(letterSpacing = 6.sp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalButton(
                                onClick = { copyCodeToClipboard(context, profile.friendCode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("copy_my_code_button"),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy", style = MaterialTheme.typography.labelLarge)
                            }
                            Button(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_code_subject))
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Add my widifriend character ${profile.petName}! My friend code is: ${profile.friendCode}"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Friend Code"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("share_my_code_button")
                            ) {
                                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Connect by Code Input Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Add a friend's phone",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = codeInput,
                                onValueChange = { raw ->
                                    codeInput = raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
                                },
                                placeholder = { Text("Enter 6-letter code") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                shape = RoundedCornerShape(18.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("friend_code_input")
                            )
                            Button(
                                onClick = { onLookupCode(codeInput) },
                                enabled = codeInput.length == 6 && !isBusy,
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("find_friend_button"),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.Search, contentDescription = "Find friend")
                                }
                            }
                        }
                    }
                }
            }

            // Lookup Preview Card
            if (lookupPreview != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(2.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(24.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AvatarThumbnail(
                                    species = lookupPreview.speciesEnum,
                                    avatarStyle = lookupPreview.avatarStyleObj,
                                    contentDescription = lookupPreview.petName,
                                    size = 64.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lookupPreview.petName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = "${lookupPreview.ownerLabel}'s ${lookupPreview.speciesEnum.tagline}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = onDismissPreview,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel")
                                }
                                Button(
                                    onClick = {
                                        onConfirmAddFriend(lookupPreview)
                                        codeInput = ""
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .height(48.dp)
                                        .testTag("confirm_connect_friend_button")
                                ) {
                                    Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Connect & Visit")
                                }
                            }
                        }
                    }
                }
            }

            // Connected Friends List
            item {
                Text(
                    text = "Connected Friends (${friends.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (friends.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy((-12).dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarThumbnail(
                                    species = PetSpecies.GIRL,
                                    avatarStyle = AvatarStyle.defaultFor(PetSpecies.GIRL),
                                    contentDescription = "Girl friend",
                                    size = 64.dp
                                )
                                AvatarThumbnail(
                                    species = PetSpecies.BOY,
                                    avatarStyle = AvatarStyle.defaultFor(PetSpecies.BOY),
                                    contentDescription = "Boy friend",
                                    size = 64.dp
                                )
                            }
                            Text(
                                text = "No friends yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Share your code above or enter a friend's code to visit their screen instantly!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(friends, key = { it.friendUid }) { friend ->
                    FriendCard(
                        friend = friend,
                        onVisit = { onOpenVisitForFriend(friend) },
                        onKiss = { onSendToFriend(friend, ReactionType.KISS) },
                        onRemove = { onRemoveFriend(friend) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun FriendCard(
    friend: FriendLink,
    onVisit: () -> Unit,
    onKiss: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("friend_card_${friend.friendUid}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AvatarThumbnail(
                species = friend.speciesEnum,
                avatarStyle = friend.avatarStyleObj,
                contentDescription = friend.petName,
                size = 56.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = friend.petName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${friend.ownerLabel} • ${friend.friendCode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onVisit,
                modifier = Modifier.testTag("friend_visit_btn_${friend.friendUid}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = "Visit ${friend.petName}",
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }
            IconButton(
                onClick = onKiss,
                modifier = Modifier.testTag("friend_kiss_btn_${friend.friendUid}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = "Blow kiss to ${friend.petName}",
                    tint = KissColor
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("friend_remove_btn_${friend.friendUid}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove ${friend.petName}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
