package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.family.Family
import com.example.family.FamilyGroup
import com.example.family.FamilyMember
import com.example.family.OkState
import com.example.model.FriendRequest
import com.example.model.Pet3DRenderer
import com.example.model.PetPoseState
import com.example.model.PetSpecies
import com.example.model.WeatherEffect
import com.example.model.dayNumber
import com.example.ui.components.AppCard
import com.example.ui.components.AvatarThumbnail
import com.example.ui.components.FamilyOkButton
import com.example.ui.components.RoomBackdrop
import com.example.ui.components.SectionTitle
import com.example.ui.components.fieldColors
import com.example.ui.components.okTime
import com.example.ui.components.rememberNow

/** In the friend list: the way into the family home, who wants to come in, or how to start one. */
fun LazyListScope.familySection(
    /** Null while nobody knows. */
    groups: List<FamilyGroup>?,
    /** Codes of families that have not answered yet. */
    asked: Set<String>,
    isBusy: Boolean,
    onCreate: (name: String) -> Unit,
    onOpen: (Family) -> Unit,
    onTakeBack: (code: String) -> Unit,
    onLetIn: (Family, FriendRequest) -> Unit,
    onDecline: (Family, FriendRequest) -> Unit
) {
    if (groups == null) return
    groups.forEach { group ->
        item(key = "family_${group.family.code}") { FamilyCard(group, onOpen = { onOpen(group.family) }) }
        items(group.requests, key = { "family_${group.family.code}_${it.fromUid}" }) { request ->
            JoinRequestCard(
                group.family, request, isBusy,
                onLetIn = { onLetIn(group.family, request) },
                onDecline = { onDecline(group.family, request) }
            )
        }
    }
    items(asked.sorted(), key = { "family_asked_$it" }) { code ->
        AppCard(modifier = Modifier.testTag("family_waiting_$code")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.family_waiting, code),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onTakeBack(code) }, enabled = !isBusy, modifier = Modifier.testTag("family_take_back_$code")) {
                    Text(stringResource(R.string.family_take_back))
                }
            }
        }
    }
    if (groups.isEmpty() && asked.isEmpty()) item(key = "family_none") { StartFamilyCard(isBusy, onCreate) }
}

@Composable
private fun FamilyCard(group: FamilyGroup, onOpen: () -> Unit) = AppCard(
    modifier = Modifier
        .clip(MaterialTheme.shapes.large)
        .clickable(onClickLabel = stringResource(R.string.family_open, group.family.name), onClick = onOpen)
        .testTag("family_card_${group.family.code}"),
    color = MaterialTheme.colorScheme.tertiaryContainer
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
            group.members.take(3).forEach {
                AvatarThumbnail(it.speciesEnum, it.avatarStyleObj, contentDescription = "", size = 48.dp)
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = group.family.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.family_members, group.members.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer
        )
    }
}

@Composable
private fun JoinRequestCard(family: Family, request: FriendRequest, isBusy: Boolean, onLetIn: () -> Unit, onDecline: () -> Unit) =
    AppCard(modifier = Modifier.testTag("family_request_${request.fromUid}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarThumbnail(request.speciesEnum, request.avatarStyleObj, contentDescription = "", size = 56.dp)
            Column(Modifier.padding(start = 12.dp)) {
                Text(
                    text = "${request.ownerLabel} • ${request.petName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.family_request_title, family.name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = onDecline,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("family_decline_${request.fromUid}")
            ) { Text(stringResource(R.string.friend_request_decline)) }
            Button(
                onClick = onLetIn,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("family_let_in_${request.fromUid}")
            ) { Text(stringResource(R.string.friend_request_accept)) }
        }
    }

@Composable
private fun StartFamilyCard(isBusy: Boolean, onCreate: (String) -> Unit) {
    var isNaming by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Home, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
            SectionTitle(stringResource(R.string.family_title))
        }
        Text(
            text = stringResource(R.string.family_about) + " " + stringResource(R.string.family_have_code),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (isNaming) {
            TextField(
                value = name,
                onValueChange = { name = it.take(Family.MAX_NAME) },
                placeholder = { Text(stringResource(R.string.family_name_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = MaterialTheme.shapes.medium,
                colors = fieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("family_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = { isNaming = false },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Text(stringResource(R.string.friend_cancel)) }
                // The name stays until the family is there, so that a lost connection does not cost it
                Button(
                    onClick = { onCreate(name) },
                    enabled = !isBusy && name.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("family_create_confirm")
                ) { Text(stringResource(R.string.family_create_confirm)) }
            }
        } else {
            Button(
                onClick = { isNaming = true },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("family_create_button")
            ) { Text(stringResource(R.string.family_create)) }
        }
    }
}

/** The home that the family shares: everybody in one room, and when they last said "I'm fine". */
@Composable
fun FamilyScreen(
    group: FamilyGroup,
    ownUid: String,
    /** Who is a friend already: their own home can be visited. */
    friendUids: Set<String>,
    ok: OkState?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOk: () -> Unit,
    onOpenHome: (uid: String) -> Unit,
    onAddFriend: (FamilyMember) -> Unit,
    onBlock: (FamilyMember) -> Unit,
    onRemove: (FamilyMember) -> Unit,
    onLeave: () -> Unit
) {
    val context = LocalContext.current
    val family = group.family
    val now by rememberNow()
    var toRemove by remember { mutableStateOf<FamilyMember?>(null) }
    var toBlock by remember { mutableStateOf<FamilyMember?>(null) }
    var isLeaving by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("family_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("family_back")) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.friend_home_back),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = family.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FamilyRoom(group.members)

            FamilyOkButton(ok ?: OkState(hasFamily = true), onOk)

            AppCard {
                SectionTitle(stringResource(R.string.family_who))
                group.members.sortedByDescending { it.okMillis ?: 0L }.forEach { member ->
                    MemberRow(
                        member = member,
                        isOwn = member.uid == ownUid,
                        isFriend = member.uid in friendUids,
                        canRemove = family.ownerUid == ownUid,
                        now = now,
                        onOpenHome = { onOpenHome(member.uid) },
                        onAddFriend = { onAddFriend(member) },
                        onRemove = { toRemove = member },
                        onBlock = { toBlock = member }
                    )
                }
            }

            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        SectionTitle(stringResource(R.string.family_code))
                        Text(
                            text = family.code,
                            style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 1.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = { copyCodeToClipboard(context, family.code) }, modifier = Modifier.testTag("family_copy")) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.home_copy_code))
                    }
                    IconButton(onClick = { shareFamilyCode(context, family) }, modifier = Modifier.testTag("family_share")) {
                        Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.family_share))
                    }
                }
                Text(
                    text = stringResource(R.string.family_code_about),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TextButton(
                onClick = { isLeaving = true },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("family_leave")
            ) { Text(stringResource(R.string.family_leave), color = MaterialTheme.colorScheme.error) }
        }
    }

    toRemove?.let { member ->
        ConfirmDialog(
            title = stringResource(R.string.family_remove_title, member.ownerLabel),
            text = stringResource(R.string.family_remove_text),
            action = stringResource(R.string.family_remove),
            onDismiss = { toRemove = null },
            onConfirm = { onRemove(member) }
        )
    }
    toBlock?.let { member ->
        ConfirmDialog(
            title = stringResource(R.string.friend_block_title, member.ownerLabel),
            text = stringResource(R.string.friend_block_text),
            action = stringResource(R.string.friend_block),
            onDismiss = { toBlock = null },
            onConfirm = { onBlock(member) }
        )
    }
    if (isLeaving) ConfirmDialog(
        title = stringResource(R.string.family_leave_title, family.name),
        text = stringResource(R.string.family_leave_text),
        action = stringResource(R.string.family_leave),
        onDismiss = { isLeaving = false },
        onConfirm = onLeave
    )
}

@Composable
private fun ConfirmDialog(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = {
        TextButton(
            onClick = {
                onDismiss()
                onConfirm()
            },
            modifier = Modifier.testTag("family_confirm")
        ) { Text(action, color = MaterialTheme.colorScheme.error) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.friend_cancel)) } }
)

@Composable
private fun MemberRow(
    member: FamilyMember,
    isOwn: Boolean,
    isFriend: Boolean,
    canRemove: Boolean,
    now: Long,
    onOpenHome: () -> Unit,
    onAddFriend: () -> Unit,
    onRemove: () -> Unit,
    onBlock: () -> Unit
) {
    val context = LocalContext.current
    val at = member.okMillis
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                enabled = isFriend,
                onClickLabel = stringResource(R.string.friend_home_open, member.petName),
                onClick = onOpenHome
            )
            .testTag("family_member_${member.uid}")
    ) {
        AvatarThumbnail(member.speciesEnum, member.avatarStyleObj, contentDescription = member.petName, size = 56.dp)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = if (isOwn) stringResource(R.string.family_you, member.ownerLabel) else member.ownerLabel,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (at != null && dayNumber(at) == dayNumber(now)) Icon(
                    Icons.Rounded.CheckCircle, contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (at == null) stringResource(R.string.family_ok_never)
                    else stringResource(R.string.family_ok_said, okTime(context, at, now)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!isOwn) {
            var isOpen by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { isOpen = true }, modifier = Modifier.testTag("family_menu_${member.uid}")) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.friends_more, member.ownerLabel),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
                    @Composable
                    fun entry(text: Int, tag: String, isHarsh: Boolean, onClick: () -> Unit) = DropdownMenuItem(
                        text = { Text(stringResource(text), color = if (isHarsh) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) },
                        onClick = {
                            isOpen = false
                            onClick()
                        },
                        modifier = Modifier.testTag("${tag}_${member.uid}")
                    )
                    if (!isFriend) entry(R.string.family_add_friend, "family_add_friend", false, onAddFriend)
                    if (canRemove) entry(R.string.family_remove, "family_remove", false, onRemove)
                    entry(R.string.friend_block, "family_block", true, onBlock)
                }
            }
        }
    }
}

/** Nobody moves here, so the room costs nothing while it is open. */
@Composable
private fun FamilyRoom(members: List<FamilyMember>) {
    val front = members.take(if (members.size > FRONT) FRONT - 1 else FRONT)
    val back = members.drop(front.size).take(FRONT)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(232.dp)
            .clip(MaterialTheme.shapes.large)
            .testTag("family_room")
    ) {
        RoomBackdrop(PetSpecies.LULU, WeatherEffect.NONE)
        // The feet of a figure are at 0.89 of its picture
        @Composable
        fun line(people: List<FamilyMember>, size: Dp, ground: Dp) = people.forEachIndexed { i, member ->
            val center = maxWidth * ((i + 0.5f) / people.size)
            Figure(member, size, Modifier.offset(center - size / 2, ground - size * 0.89f))
        }
        line(back, 124.dp, 172.dp)
        line(front, if (back.isNotEmpty()) 136.dp else if (front.size <= 3) 176.dp else 152.dp, 222.dp)
    }
}

private const val FRONT = 5

@Composable
private fun Figure(member: FamilyMember, size: Dp, modifier: Modifier) {
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val picture = remember(member.petSpecies, member.avatarStyle, pixels) {
        Bitmap.createBitmap(pixels, pixels, Bitmap.Config.ARGB_8888).also {
            Pet3DRenderer.drawPet(
                android.graphics.Canvas(it), pixels.toFloat(), pixels.toFloat(), member.speciesEnum, PetPoseState(),
                transparentMode = true, avatarStyle = member.avatarStyleObj
            )
        }.asImageBitmap()
    }
    // The names are in the list below
    Image(picture, contentDescription = null, modifier = modifier.requiredSize(size))
}

internal fun familyInviteText(context: Context, family: Family): String = context.getString(
    R.string.family_share_text,
    family.name,
    "https://play.google.com/store/apps/details?id=${context.packageName}",
    family.code
)

private fun shareFamilyCode(context: Context, family: Family) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.family_share_subject))
        putExtra(Intent.EXTRA_TEXT, familyInviteText(context, family))
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.family_share)))
}
