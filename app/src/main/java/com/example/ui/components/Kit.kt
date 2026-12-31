package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AvatarStyle
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.labelRes

/** The parts that every screen is made of. */

val ScreenPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)

/** Behind every screen: a warm glow at the top that fades into the page. */
@Composable
fun Modifier.pageGlow(): Modifier {
    val page = MaterialTheme.colorScheme.background
    val glow = lerp(page, MaterialTheme.colorScheme.primaryContainer, if (page.luminance() < 0.5f) 0.28f else 0.75f)
    return drawBehind { drawRect(Brush.verticalGradient(listOf(glow, page), endY = 360.dp.toPx())) }
}

@Composable
fun ScreenHeader(title: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        actions()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.semantics { heading() }
    )
}

/** A flat card; it stands out from the page by its color alone. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(shape = MaterialTheme.shapes.large, color = color, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/** Filled fields without a border, on a card or on the page. */
@Composable
fun fieldColors(container: Color = MaterialTheme.colorScheme.surfaceContainer): TextFieldColors =
    TextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        unfocusedContainerColor = container,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent
    )

/** Short choices side by side; what does not fit, as with large text, goes to the next line. */
@Composable
fun PillRow(content: @Composable () -> Unit) = FlowRow(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalArrangement = Arrangement.spacedBy(8.dp)
) { content() }

/** Gives in a little under the finger. */
@Composable
fun Modifier.pressScale(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, tween(if (pressed) 90 else 160), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** One of several choices, or with [selected] always false a shortcut. */
@Composable
fun ChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    container: Color = MaterialTheme.colorScheme.surfaceContainer
) {
    val source = remember { MutableInteractionSource() }
    val background by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.inverseSurface else container, tween(150), label = "pill"
    )
    val content = if (selected) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .pressScale(source)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(background)
            .selectable(selected, source, ripple(), role = Role.Button, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = if (icon == null) 16.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), tint = if (selected) content else iconTint)
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = MaterialTheme.typography.titleSmall, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A round picture with the name below; the chosen one has a ring. */
@Composable
fun AvatarChoice(
    label: String,
    species: PetSpecies,
    avatarStyle: AvatarStyle,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    description: String = label,
    headZoom: Float? = null
) {
    val source = remember { MutableInteractionSource() }
    CircleChoice(label, selected, source, onClick, Modifier.testTag(testTag).semantics { contentDescription = description }) {
        AvatarThumbnail(species = species, avatarStyle = avatarStyle, contentDescription = "", size = 56.dp, headZoom = headZoom)
    }
}

/** What [AvatarChoice] looks like, with any picture of 56 dp. */
@Composable
fun CircleChoice(
    label: String,
    selected: Boolean,
    source: MutableInteractionSource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit
) {
    val ring by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, tween(150), label = "ring"
    )
    Column(
        modifier = modifier
            .pressScale(source)
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected, source, null, role = Role.Button, onClick = onClick)
            .width(72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.border(2.dp, ring, CircleShape).padding(4.dp)) { picture() }
        Text(
            text = label,
            style = if (selected) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val COMMON_REACTIONS = listOf(
    ReactionType.HUG, ReactionType.KISS, ReactionType.GREETING, ReactionType.VISIT,
    ReactionType.SIT, ReactionType.FLOWER, ReactionType.ANGRY
)
private val MORE_REACTIONS = listOf(
    ReactionType.CHOCOLATE, ReactionType.TEA_COFFEE, ReactionType.SELFIE, ReactionType.MAKE_UP,
    ReactionType.BACK_TO_BACK, ReactionType.GOOD_NIGHT_KISS, ReactionType.SPARKLE
)

/** Everything that can be done or given, the same on every screen: the common ones, the rest on demand. */
@Composable
fun ReactionGrid(
    selected: ReactionType?,
    onSelect: (ReactionType) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    var opened by rememberSaveable { mutableStateOf(false) }
    // What is chosen is never hidden
    val showsAll = opened || selected in MORE_REACTIONS
    val shown: List<ReactionType?> = (if (showsAll) COMMON_REACTIONS + MORE_REACTIONS else COMMON_REACTIONS) + null
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        shown.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { reaction ->
                    if (reaction != null) {
                        GridTile(
                            label = stringResource(reaction.labelRes),
                            icon = reaction.icon(),
                            tint = reaction.badgeColor,
                            selected = selected == reaction,
                            onClick = { onSelect(reaction) },
                            modifier = Modifier.weight(1f).testTag("${tagPrefix}_${reaction.name.lowercase()}")
                        )
                    } else if (selected !in MORE_REACTIONS) {
                        GridTile(
                            label = stringResource(if (showsAll) R.string.reactions_less else R.string.reactions_more),
                            icon = if (showsAll) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            selected = false,
                            onClick = { opened = !opened },
                            modifier = Modifier.weight(1f).testTag("${tagPrefix}_more")
                        )
                    } else Spacer(Modifier.weight(1f))
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun GridTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val ring by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, tween(150), label = "ring"
    )
    Column(
        modifier = modifier
            .pressScale(source)
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected, source, null, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .border(2.dp, ring, CircleShape)
                .padding(4.dp)
                .size(48.dp)
                .background(tint.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, Modifier.size(24.dp), tint = tint) }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** While a list loads for the first time. */
@Composable
fun ListLoading() = Box(
    modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 48.dp)
        .testTag("list_loading"),
    contentAlignment = Alignment.Center
) { CircularProgressIndicator() }

/** What went wrong, and the way to try it again. */
@Composable
fun LoadFailed(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) = Column(
    modifier = modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp, vertical = 32.dp)
        .testTag("load_failed"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp)
) {
    AvatarThumbnail(PetSpecies.GIRL, AvatarStyle.defaultFor(PetSpecies.GIRL), contentDescription = "", size = 72.dp)
    Text(
        text = message,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center
    )
    Button(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp).testTag("retry_button")) {
        Text(stringResource(R.string.retry))
    }
}

/** Two friends and a word, where a list has nothing to show yet. */
@Composable
fun EmptyState(title: String, text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
            listOf(PetSpecies.GIRL, PetSpecies.BOY).forEach {
                AvatarThumbnail(species = it, avatarStyle = AvatarStyle.defaultFor(it), contentDescription = "", size = 72.dp)
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
