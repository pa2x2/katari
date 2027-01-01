package app.katari.presentation.kit.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.KeyboardArrowUp
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.OneTabStop
import app.katari.presentation.kit.focus.framedRipple
import app.katari.presentation.kit.focus.selectedPlace
import app.katari.presentation.kit.mascot.PonOnLine
import app.katari.presentation.kit.mascot.PonSpeech
import app.katari.presentation.kit.pointer.LocalWindowHasMouse
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.surface.HorizontalDivider
import app.katari.presentation.kit.surface.OnSelectionFill
import app.katari.presentation.kit.surface.VerticalDivider
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariSizes
import app.katari.presentation.kit.theme.KatariSpacing
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/**
 * What a [Sidebar] holds: its [SidebarItem]s with the [SidebarSubItem]s under them, [SidebarSectionLabel]s and the
 * [SidebarFootButton] at its foot.
 */
sealed interface SidebarScope {
    /**
     * Ends the selection the screen beside the sidebar makes way for ([HideDocksForSelection]), as picking a page does.
     * A [SidebarItem] does it by itself; a menu opened from the foot calls it before an item of its own opens a page.
     */
    fun endSelection()
}

private class SidebarScopeImpl(private val endSelections: () -> Unit) : SidebarScope {
    override fun endSelection() = endSelections()
}

/**
 * The home destinations down the start edge of a wide window
 * ([app.katari.presentation.kit.window.WindowLayout.usesSidebar]), laid by a [FloatingDockHost] at
 * [DockPlacement.Sidebar]: the app's [logo], a one-colour mark, and [title] pinned at the head, [foot] pinned at the
 * foot, such as the profile's [SidebarFootButton], and between them [content], every destination as a [SidebarItem]
 * under [SidebarSectionLabel]s, scrolling in a short window with a fade where it's cut. It runs the window's full
 * height and stays beside a selection; the screens beside it get its room through the [Scaffold]. Pon stands over the
 * foot to say [speech], while the destinations leave it room.
 */
@Composable
fun Sidebar(
    title: String,
    logo: Painter,
    foot: @Composable SidebarScope.() -> Unit,
    modifier: Modifier = Modifier,
    speech: PonSpeech? = null,
    content: @Composable SidebarScope.() -> Unit,
) {
    val scope = SidebarScopeImpl(LocalEndDockSelections.current)
    val colors = KatariTheme.colors
    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(colors.surfaceContainer),
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .windowInsetsPadding(
                        WindowInsets.systemBars.union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Start + WindowInsetsSides.Vertical),
                    )
                    .width(SidebarContentWidth),
            ) {
                // As tall as an app bar, so the name sits level with the bar of the screen beside it
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(TopAppBarDefaults.TopAppBarExpandedHeight)
                        .padding(horizontal = KatariTheme.spacing.l),
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = logo,
                        contentDescription = null,
                        modifier = Modifier.size(SidebarLogoSize),
                        tone = ContentTone.Primary,
                    )
                    Text(text = title, role = TextRole.SectionTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val scroll = rememberScrollState()
                WhereRoomIsLeft(
                    modifier = Modifier.weight(1f),
                    extra = { PonOnLine(speech, Modifier.padding(horizontal = KatariTheme.spacing.s)) },
                ) {
                    OneTabStop {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fadeScrolledEdges(scroll, Orientation.Vertical, SidebarEdgeFade)
                                .verticalScroll(scroll)
                                .padding(horizontal = KatariTheme.spacing.s)
                                .selectableGroup(),
                            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs),
                        ) {
                            scope.content()
                        }
                    }
                }
                HorizontalDivider()
                Box(modifier = Modifier.padding(KatariTheme.spacing.s)) {
                    scope.foot()
                }
            }
        }
        VerticalDivider()
    }
}

/** Stands [extra] at the bottom under [content] when both fit, and leaves it out otherwise, so it never scrolls it. */
@Composable
private fun WhereRoomIsLeft(extra: @Composable () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(contents = listOf(content, extra), modifier = modifier) { (contents, extras), constraints ->
        val main = contents.map { it.measure(constraints.copy(minHeight = 0)) }
        val added = extras.map { it.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            main.forEach { it.placeRelative(0, 0) }
            val room = constraints.maxHeight - main.maxOf { it.height }
            added.filter { it.height <= room }.forEach { it.placeRelative(0, constraints.maxHeight - it.height) }
        }
    }
}

/**
 * One destination of a [Sidebar]: its [icon] and [label], on a tonal panel while [selected]. [trailing] marks it at the
 * end, such as a count of new chapters or a paused download queue. A long [label] takes a second line, since a
 * destination's name is longer in some languages. Picking it ends a selection first.
 */
@Composable
fun SidebarScope.SidebarItem(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    SidebarRow(
        selected = selected,
        onClick = onClick,
        label = label,
        icon = icon,
        height = sidebarItemHeight(),
        indent = KatariTheme.spacing.m,
        iconGap = KatariTheme.spacing.m,
        labelLines = 2,
        modifier = modifier,
        trailing = trailing,
    )
}

/**
 * A place inside the [SidebarItem] above it, listed under it and set in from it, such as a feed under Feeds: its
 * [icon], such as a source's logo at its inline size, and [label], on a tonal panel while [selected], when the
 * destination above it isn't. [trailing] marks it at the end, such as a count of new items. Picking it ends a selection
 * first.
 */
@Composable
fun SidebarScope.SidebarSubItem(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    SidebarRow(
        selected = selected,
        onClick = onClick,
        label = label,
        icon = icon,
        height = sidebarSubItemHeight(),
        indent = KatariTheme.spacing.m + KatariTheme.sizes.icon,
        iconGap = KatariTheme.spacing.s,
        labelLines = 1,
        modifier = modifier,
        trailing = trailing,
    )
}

@Composable
private fun SidebarScope.SidebarRow(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    icon: @Composable () -> Unit,
    height: Dp,
    indent: Dp,
    iconGap: Dp,
    labelLines: Int,
    modifier: Modifier,
    trailing: (@Composable () -> Unit)?,
) {
    val colors = KatariTheme.colors
    val shape = KatariTheme.shapes.medium
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .clip(shape)
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .clickTarget(place = selectedPlace(selected))
            .selectable(
                selected = selected,
                interactionSource = null,
                indication = framedRipple(focusRingShape = shape),
                onClick = {
                    endSelection()
                    onClick()
                },
                role = Role.Tab,
            )
            .padding(
                start = indent,
                end = KatariTheme.spacing.m,
                top = KatariTheme.spacing.xs,
                bottom = KatariTheme.spacing.xs,
            ),
        horizontalArrangement = Arrangement.spacedBy(iconGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
        ) {
            OnSelectionFill(selected) {
                icon()
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    role = TextRole.Label,
                    maxLines = labelLines,
                    overflow = TextOverflow.Ellipsis,
                )
                trailing?.invoke()
            }
        }
    }
}

/** Names the [SidebarItem]s that follow it, such as the pages that More holds on a phone. */
@Composable
fun SidebarScope.SidebarSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(
            start = KatariTheme.spacing.m,
            end = KatariTheme.spacing.m,
            top = KatariTheme.spacing.l,
            bottom = KatariTheme.spacing.xs,
        ),
        role = TextRole.Caption,
        tone = ContentTone.Secondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * The button at a [Sidebar]'s foot for who uses the app, such as the active profile: its [avatar] and [title], with
 * [status] under it, such as sync's headline with its [statusIcon] in its [statusTone], or no line where there is
 * nothing to tell. It opens [menu], a dropdown anchored to it that opens upwards, as a profile's menu; [onClickLabel]
 * tells accessibility services what opening it does.
 */
@Composable
fun SidebarScope.SidebarFootButton(
    title: String,
    onClick: () -> Unit,
    avatar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    status: String? = null,
    statusIcon: ImageVector? = null,
    statusTone: ContentTone = ContentTone.Secondary,
    menu: (@Composable () -> Unit)? = null,
) {
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = KatariTheme.sizes.touchTarget)
                .clip(KatariTheme.shapes.medium)
                .pressable(
                    shape = KatariTheme.shapes.medium,
                    role = Role.Button,
                    onClickLabel = onClickLabel,
                    onClick = onClick,
                )
                .padding(horizontal = KatariTheme.spacing.s, vertical = KatariTheme.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            avatar()
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, role = TextRole.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (status != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (statusIcon != null) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = null,
                                modifier = Modifier.size(SidebarStatusIconSize),
                                tone = statusTone,
                            )
                        }
                        Text(
                            text = status,
                            role = TextRole.Supporting,
                            tone = statusTone,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Icon(
                imageVector = MaterialSymbols.Rounded.KeyboardArrowUp,
                contentDescription = null,
                tone = ContentTone.Secondary,
            )
        }
        if (menu != null) {
            Box(modifier = Modifier.matchParentSize()) { menu() }
        }
    }
}

// A pointer aims finer than a finger, so a window worked with a mouse sets its destinations closer, as desktop apps do
@Composable
private fun sidebarItemHeight(): Dp =
    if (LocalWindowHasMouse.current) SidebarPointerItemHeight else KatariTheme.sizes.touchTarget

@Composable
private fun sidebarSubItemHeight(): Dp =
    if (LocalWindowHasMouse.current) SidebarPointerSubItemHeight else KatariTheme.sizes.touchTarget

private val SidebarContentWidth = 216.dp
private val SidebarLogoSize = 28.dp
private val SidebarPointerItemHeight = 40.dp
private val SidebarPointerSubItemHeight = 32.dp
private val SidebarStatusIconSize = 14.dp
private val SidebarEdgeFade = KatariSpacing.xxl

/** The room a [Sidebar] takes from the start edge, its line included, past the system bars and cutout. */
internal val SidebarWidth: Dp = SidebarContentWidth + KatariSizes.border
