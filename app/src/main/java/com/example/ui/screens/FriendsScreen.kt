package com.example.ui.screens

import android.content.Context
import android.content.Intent
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.PlumDeep
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FriendStatus
import com.example.family.Family
import com.example.model.AvatarStyle
import com.example.model.BlockedUser
import com.example.model.FriendCodeEntry
import com.example.model.FriendLink
import com.example.model.FriendRequest
import com.example.model.FriendStreak
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.UserProfile
import com.example.ui.UiState
import com.example.ui.components.AppCard
import com.example.ui.components.AvatarThumbnail
import com.example.ui.components.EmptyState
import com.example.ui.components.ListLoading
import com.example.ui.components.LoadFailed
import com.example.ui.components.ScreenHeader
import com.example.ui.components.ScreenPadding
import com.example.ui.components.SectionTitle
import com.example.ui.components.StreakLine
import com.example.ui.components.fieldColors
import com.example.ui.theme.KissColor

@Composable
fun FriendsScreen(
    profile: UserProfile,
    friends: List<FriendLink>,
    friendStatuses: Map<String, FriendStatus>,
    requests: List<FriendRequest>,
    blocked: List<BlockedUser>,
    lookupPreview: FriendCodeEntry?,
    isBusy: Boolean,
    onLookupCode: (String) -> Unit,
    onConfirmAddFriend: (FriendCodeEntry) -> Unit,
    onDismissPreview: () -> Unit,
    onOpenHome: (FriendLink) -> Unit,
    onOpenVisitForFriend: (FriendLink) -> Unit,
    onSendToFriend: (FriendLink, ReactionType) -> Unit,
    onRemoveFriend: (FriendLink) -> Unit,
    onRequestApproval: (FriendLink) -> Unit,
    onAcceptRequest: (FriendRequest) -> Unit,
    onDeclineRequest: (FriendRequest) -> Unit,
    onBlockFriend: (FriendLink) -> Unit,
    onBlockRequester: (FriendRequest) -> Unit,
    onUnblock: (BlockedUser) -> Unit,
    /** Whether [friends] are there yet. */
    loadState: UiState<*> = UiState.Success(Unit),
    onRetry: () -> Unit = {},
    streaks: Map<String, FriendStreak> = emptyMap(),
    onJoinFamily: (code: String) -> Unit = {},
    /** The family group, above the friends. */
    family: LazyListScope.() -> Unit = {}
) {
    val context = LocalContext.current
    var codeInput by rememberSaveable { mutableStateOf("") }
    var friendToRemove by remember { mutableStateOf<FriendLink?>(null) }
    var friendToBlock by remember { mutableStateOf<FriendLink?>(null) }
    var requesterToBlock by remember { mutableStateOf<FriendRequest?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = ScreenPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ScreenHeader(stringResource(R.string.friends_title)) }

            // Both ways to a new friend: the own code to give away and a field for theirs
            item { FriendCodeCard(profile, onCopy = { copyCodeToClipboard(context, profile.friendCode) }, onShare = { shareFriendCode(context, profile) }) }
            item {
                AppCard {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextField(
                            value = codeInput,
                            onValueChange = { raw ->
                                codeInput = raw.uppercase().filter { it.isLetterOrDigit() }.take(Family.CODE_LENGTH)
                            },
                            placeholder = { Text(stringResource(R.string.friends_or_family_code_hint)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            shape = MaterialTheme.shapes.medium,
                            colors = fieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("friend_code_input")
                        )
                        FilledIconButton(
                            onClick = { if (codeInput.length == Family.CODE_LENGTH) onJoinFamily(codeInput) else onLookupCode(codeInput) },
                            enabled = (codeInput.length == 6 || codeInput.length == Family.CODE_LENGTH) && !isBusy,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .size(56.dp)
                                .testTag("find_friend_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.friends_find))
                            }
                        }
                    }
                }
            }

            // Lookup Preview Card
            if (lookupPreview != null) {
                item {
                    AppCard(color = MaterialTheme.colorScheme.tertiaryContainer) {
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
                                    text = stringResource(R.string.friends_owner, lookupPreview.ownerLabel, stringResource(lookupPreview.speciesEnum.taglineRes)),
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
                                Text(stringResource(R.string.friend_cancel))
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
                                Text(stringResource(R.string.friend_request_send))
                            }
                        }
                    }
                }
            }

            family()

            // Requests waiting for an answer
            if (requests.isNotEmpty()) {
                item {
                    SectionTitle(stringResource(R.string.friend_requests_title, requests.size), Modifier.padding(top = 8.dp))
                }
                items(requests, key = { "request_${it.fromUid}" }) { request ->
                    FriendRequestCard(
                        request = request,
                        isBusy = isBusy,
                        onAccept = { onAcceptRequest(request) },
                        onDecline = { onDeclineRequest(request) },
                        onBlock = { requesterToBlock = request }
                    )
                }
            }

            if (loadState is UiState.Loading) {
                item { ListLoading() }
            } else if (loadState is UiState.Error) {
                item { LoadFailed(loadState.message, onRetry) }
            } else if (friends.isEmpty()) {
                item { EmptyState(stringResource(R.string.friends_none), stringResource(R.string.friends_empty_hint)) }
            } else {
                item { SectionTitle(stringResource(R.string.friends_connected, friends.size), Modifier.padding(top = 8.dp)) }
                items(friends, key = { it.friendUid }) { friend ->
                    FriendCard(
                        friend = friend,
                        status = friendStatuses[friend.friendUid] ?: FriendStatus.UNKNOWN,
                        streak = streaks[friend.friendUid],
                        isBusy = isBusy,
                        onOpenHome = { onOpenHome(friend) },
                        onVisit = { onOpenVisitForFriend(friend) },
                        onKiss = { onSendToFriend(friend, ReactionType.KISS) },
                        onRemove = { friendToRemove = friend },
                        onBlock = { friendToBlock = friend },
                        onRequestApproval = { onRequestApproval(friend) }
                    )
                }
            }

            if (blocked.isNotEmpty()) {
                item {
                    SectionTitle(stringResource(R.string.blocked_title, blocked.size), Modifier.padding(top = 8.dp))
                }
                items(blocked, key = { "blocked_${it.blockedUid}" }) { person ->
                    BlockedCard(person = person, onUnblock = { onUnblock(person) })
                }
            }
        }
    }

    friendToRemove?.let { friend ->
        AlertDialog(
            onDismissRequest = { friendToRemove = null },
            title = { Text(stringResource(R.string.friend_remove_title, friend.petName)) },
            text = { Text(stringResource(R.string.friend_remove_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        friendToRemove = null
                        onRemoveFriend(friend)
                    },
                    modifier = Modifier.testTag("confirm_remove_friend_button")
                ) { Text(stringResource(R.string.friend_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { friendToRemove = null }) { Text(stringResource(R.string.friend_cancel)) }
            }
        )
    }

    friendToBlock?.let { friend ->
        BlockDialog(
            petName = friend.petName,
            onDismiss = { friendToBlock = null },
            onBlock = {
                friendToBlock = null
                onBlockFriend(friend)
            }
        )
    }

    requesterToBlock?.let { request ->
        BlockDialog(
            petName = request.petName,
            onDismiss = { requesterToBlock = null },
            onBlock = {
                requesterToBlock = null
                onBlockRequester(request)
            }
        )
    }
}

@Composable
private fun BlockDialog(petName: String, onDismiss: () -> Unit, onBlock: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.friend_block_title, petName)) },
        text = { Text(stringResource(R.string.friend_block_text)) },
        confirmButton = {
            TextButton(
                onClick = onBlock,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_block_button")
            ) { Text(stringResource(R.string.friend_block)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.friend_cancel)) }
        }
    )
}

/** Picture, name and a line below, with whatever can be done at the end of the row. */
@Composable
private fun PersonRow(
    species: PetSpecies,
    avatarStyle: AvatarStyle,
    name: String,
    detail: String,
    actions: @Composable RowScope.() -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AvatarThumbnail(species = species, avatarStyle = avatarStyle, contentDescription = name, size = 56.dp)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        actions()
    }
}

@Composable
private fun FriendRequestCard(
    request: FriendRequest,
    isBusy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onBlock: () -> Unit
) {
    AppCard(modifier = Modifier.testTag("friend_request_${request.fromUid}")) {
        PersonRow(request.speciesEnum, request.avatarStyleObj, request.petName, "${request.ownerLabel} • ${request.friendCode}") {
            IconButton(
                onClick = onBlock,
                modifier = Modifier.testTag("request_block_btn_${request.fromUid}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = stringResource(R.string.friend_block_title, request.petName),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = onDecline,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("request_decline_btn_${request.fromUid}")
            ) { Text(stringResource(R.string.friend_request_decline)) }
            Button(
                onClick = onAccept,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("request_accept_btn_${request.fromUid}")
            ) { Text(stringResource(R.string.friend_request_accept)) }
        }
    }
}

@Composable
private fun BlockedCard(person: BlockedUser, onUnblock: () -> Unit) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${person.petName} • ${person.ownerLabel}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onUnblock,
                modifier = Modifier.testTag("unblock_btn_${person.blockedUid}")
            ) { Text(stringResource(R.string.friend_unblock)) }
        }
    }
}

/** The own code with the own character, like a card to hand over. */
@Composable
private fun FriendCodeCard(profile: UserProfile, onCopy: () -> Unit, onShare: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(CoralDeep, PlumDeep)))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarThumbnail(profile.speciesEnum, profile.avatarStyleObj, contentDescription = "", size = 64.dp)
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                text = stringResource(R.string.friends_my_code),
                style = MaterialTheme.typography.titleSmall,
                color = Color.White
            )
            Text(
                text = profile.friendCode.ifBlank { "------" },
                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 1.sp),
                color = Color.White,
                maxLines = 1
            )
        }
        val colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
        IconButton(onClick = onCopy, colors = colors, modifier = Modifier.size(48.dp).testTag("copy_my_code_button")) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.home_copy_code))
        }
        IconButton(onClick = onShare, colors = colors, modifier = Modifier.size(48.dp).testTag("share_my_code_button")) {
            Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.friends_share_title))
        }
    }
}

@Composable
private fun FriendCard(
    friend: FriendLink,
    status: FriendStatus,
    streak: FriendStreak?,
    isBusy: Boolean,
    onOpenHome: () -> Unit,
    onVisit: () -> Unit,
    onKiss: () -> Unit,
    onRemove: () -> Unit,
    onBlock: () -> Unit,
    onRequestApproval: () -> Unit
) {
    AppCard(
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(
                enabled = !status.needsApproval,
                onClickLabel = stringResource(R.string.friend_home_open, friend.petName),
                onClick = onOpenHome
            )
            .testTag("friend_card_${friend.friendUid}")
    ) {
        PersonRow(friend.speciesEnum, friend.avatarStyleObj, friend.petName, friend.ownerLabel) {
            if (!status.needsApproval) {
                IconButton(
                    onClick = onKiss,
                    modifier = Modifier.testTag("friend_kiss_btn_${friend.friendUid}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = stringResource(R.string.friends_kiss, friend.petName),
                        tint = KissColor
                    )
                }
                FilledTonalIconButton(
                    onClick = onVisit,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("friend_visit_btn_${friend.friendUid}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        contentDescription = stringResource(R.string.friends_visit, friend.petName)
                    )
                }
            }
            FriendMenu(friend, onRemove, onBlock)
        }
        if (streak != null && !status.needsApproval) StreakLine(streak, Modifier.testTag("friend_streak_${friend.friendUid}"))
        // Saved by an older version on this side only: stays here until the friend approves
        if (status.needsApproval) {
            Text(
                text = stringResource(
                    if (status == FriendStatus.REQUEST_SENT) R.string.friend_waiting else R.string.friend_not_mutual
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (status == FriendStatus.ONE_SIDED) {
                FilledTonalButton(
                    onClick = onRequestApproval,
                    enabled = !isBusy,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("friend_request_btn_${friend.friendUid}")
                ) { Text(stringResource(R.string.friend_request_send)) }
            }
        }
    }
}

/** What is rarely needed and hard to undo stays out of the way. */
@Composable
private fun FriendMenu(friend: FriendLink, onRemove: () -> Unit, onBlock: () -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { isOpen = true },
            modifier = Modifier.testTag("friend_menu_btn_${friend.friendUid}")
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.friends_more, friend.petName),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.friend_remove)) },
                onClick = {
                    isOpen = false
                    onRemove()
                },
                modifier = Modifier.testTag("friend_remove_btn_${friend.friendUid}")
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.friend_block), color = MaterialTheme.colorScheme.error) },
                onClick = {
                    isOpen = false
                    onBlock()
                },
                modifier = Modifier.testTag("friend_block_btn_${friend.friendUid}")
            )
        }
    }
}

/** Also for somebody who has never heard of the app: where to get it, then the code. */
internal fun inviteText(context: Context, profile: UserProfile): String = context.getString(
    R.string.friends_share_text,
    profile.petName,
    "https://play.google.com/store/apps/details?id=${context.packageName}",
    profile.friendCode
)

fun shareFriendCode(context: Context, profile: UserProfile) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_code_subject))
        putExtra(Intent.EXTRA_TEXT, inviteText(context, profile))
    }
    context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.friends_share_title)))
}
