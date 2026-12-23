package app.katari.entry.viewer.chrome.ui.tools

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.entry.viewer.settings.tools.ViewerToolPlace
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Edit
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.chip.AssistChip
import app.katari.presentation.kit.chip.ChipRow
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.DragPreview
import app.katari.presentation.kit.control.DropTargetPanel
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.dialog.DialogActions
import app.katari.presentation.kit.dialog.DialogScrollEdges
import app.katari.presentation.kit.list.ToggleRow
import app.katari.presentation.kit.surface.OverlayPanel
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.currentWindowLayout
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The shade over a viewer's pages or picture while its tools are arranged, under its bars, which stay up. It takes
 * every press and scroll, so arranging doesn't turn a page or hide the bars.
 */
@Composable
fun ViewerToolsArrangingScrim(state: ViewerToolsState<*>, modifier: Modifier = Modifier) {
    if (!state.arranging) return
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SurfaceContainer.Scrim)
            .pointerInput(Unit) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                    }
                }
            },
    )
}

/**
 * What arranging adds between a viewer's bars: the places off the bars, In the menu and Not shown, whose tools a drag
 * moves to and from the bars; whether the bottom row names its tools; and Reset and Done. Every change is kept as it is
 * made, so Back leaves arranging as Done does. Settings stays in a bar, and a drop of it elsewhere says so.
 */
@Composable
fun <T : Enum<T>> ViewerToolsArrangingPanel(
    state: ViewerToolsState<T>,
    items: List<ViewerToolItem<T>>,
    modifier: Modifier = Modifier,
) {
    if (!state.arranging) return
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = true,
        onBackCompleted = state::finishArranging,
    )
    val byTool = items.associateBy { it.tool }
    val short = state.arrangingNeedsRoom()
    OverlayPanel(
        modifier = modifier
            .padding(
                horizontal = KatariTheme.spacing.m,
                vertical = if (short) KatariTheme.spacing.s else KatariTheme.spacing.m,
            )
            .widthIn(max = KatariTheme.sizes.readableWidth),
    ) {
        if (short) ShortArranging(state, byTool) else TallArranging(state, byTool)
    }
}

/**
 * Whether arranging [this] leaves its panel so little room, as on a phone held sideways, that the viewer's position and
 * what floats over its bottom bar step aside.
 */
@Composable
fun ViewerToolsState<*>.arrangingNeedsRoom(): Boolean = arranging && currentWindowLayout().isShort

/** The panel where it has room: everything in one column, which scrolls when large text makes it longer. */
@Composable
private fun <T : Enum<T>> TallArranging(state: ViewerToolsState<T>, byTool: Map<T, ViewerToolItem<T>>) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = KatariTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
    ) {
        val inset = Modifier.padding(horizontal = KatariTheme.spacing.contentInset)
        ArrangingTitle(modifier = inset) { InstructionsNote() }
        PLACES_OFF_BARS.forEach { place ->
            ViewerToolPlacePanel(state, byTool, place, modifier = inset.fillMaxWidth())
        }
        ToggleRow(
            title = stringResource(MR.strings.viewer_tools_show_names),
            checked = state.layout.showsNames,
            onCheckedChange = state::setShowsNames,
        )
        if (state.refusedBarOnly) SettingsStaysNote(inset)
        if (state.hasToolsPastRow(byTool)) PastRowNote(inset)
        DialogActions(
            confirm = DialogAction(stringResource(MR.strings.action_done), state::finishArranging),
            modifier = inset,
            neutral = DialogAction(stringResource(MR.strings.action_reset), state::resetArranging),
        )
    }
}

/**
 * The panel in a short window: the title and the actions on one line over the places side by side in the rest of its
 * height, so every place to drop a tool stays in view.
 */
@Composable
private fun <T : Enum<T>> ShortArranging(state: ViewerToolsState<T>, byTool: Map<T, ViewerToolItem<T>>) {
    val spacing = KatariTheme.spacing
    // Beside the actions, large text would wrap the note into more lines than the panel has height for
    val noteOnItsOwnLine = LocalDensity.current.fontScale > MAX_FONT_SCALE_BESIDE_ACTIONS
    Column(
        modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.s),
        verticalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArrangingTitle(modifier = Modifier.weight(1f)) {
                if (!noteOnItsOwnLine) ShortArrangingNote(state, byTool)
            }
            FilterChip(
                label = stringResource(MR.strings.viewer_tools_show_names),
                selected = state.layout.showsNames,
                onClick = { state.setShowsNames(!state.layout.showsNames) },
            )
            Button(stringResource(MR.strings.action_reset), state::resetArranging, style = ButtonStyle.Text)
            Button(stringResource(MR.strings.action_done), state::finishArranging)
        }
        if (noteOnItsOwnLine) ShortArrangingNote(state, byTool)
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            PLACES_OFF_BARS.forEach { place ->
                ViewerToolPlacePanel(
                    state,
                    byTool,
                    place,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    scrolls = true,
                )
            }
        }
    }
}

@Composable
private fun <T : Enum<T>> ShortArrangingNote(state: ViewerToolsState<T>, byTool: Map<T, ViewerToolItem<T>>) {
    when {
        state.refusedBarOnly -> SettingsStaysNote()
        state.hasToolsPastRow(byTool) -> PastRowNote()
        else -> InstructionsNote()
    }
}

@Composable
private fun InstructionsNote() {
    Text(
        text = stringResource(platformPresentation.viewerToolsArrangingInstructions),
        role = TextRole.Supporting,
        tone = ContentTone.Secondary,
    )
}

@Composable
private fun ArrangingTitle(modifier: Modifier = Modifier, note: @Composable () -> Unit) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(MaterialSymbols.Rounded.Edit, contentDescription = null)
        Column {
            Text(stringResource(MR.strings.viewer_tools_arrange), role = TextRole.SectionTitle)
            note()
        }
    }
}

@Composable
private fun SettingsStaysNote(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(MR.strings.viewer_tools_settings_stays),
        modifier = modifier,
        role = TextRole.Supporting,
        tone = ContentTone.Error,
    )
}

@Composable
private fun PastRowNote(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(MR.strings.viewer_tools_past_row),
        modifier = modifier,
        role = TextRole.Supporting,
        tone = ContentTone.Secondary,
    )
}

private const val MAX_FONT_SCALE_BESIDE_ACTIONS = 1.3f

private val PLACES_OFF_BARS = listOf(ViewerToolPlace.Menu, ViewerToolPlace.NotShown)

/**
 * One of [PLACES_OFF_BARS], holding its tools as chips a drag picks up, and taking tools dropped on it. In a place of a
 * fixed height the chips scroll ([scrolls]), with a line where more of them are cut off.
 */
@Composable
private fun <T : Enum<T>> ViewerToolPlacePanel(
    state: ViewerToolsState<T>,
    byTool: Map<T, ViewerToolItem<T>>,
    place: ViewerToolPlace,
    modifier: Modifier,
    scrolls: Boolean = false,
) {
    DropTargetPanel(
        active = state.target?.place == place,
        valid = !state.dropRefused,
        modifier = modifier.viewerToolPlace(state, place),
    ) {
        Text(
            text = stringResource(
                if (place ==
                    ViewerToolPlace.Menu
                ) {
                    MR.strings.viewer_tools_in_menu
                } else {
                    MR.strings.viewer_tools_not_shown
                },
            ),
            modifier = Modifier.padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.xs),
            role = TextRole.Label,
            tone = ContentTone.Secondary,
        )
        if (scrolls) {
            val scroll = rememberScrollState()
            DialogScrollEdges(scroll) {
                ViewerToolChips(state, byTool, place, Modifier.fillMaxSize().verticalScroll(scroll))
            }
        } else {
            ViewerToolChips(state, byTool, place, Modifier.padding(bottom = KatariTheme.spacing.s))
        }
    }
}

@Composable
private fun <T : Enum<T>> ViewerToolChips(
    state: ViewerToolsState<T>,
    byTool: Map<T, ViewerToolItem<T>>,
    place: ViewerToolPlace,
    modifier: Modifier,
) {
    val shown = state.shown(place, byTool)
    val shownTools = shown.map { it.tool }
    ChipRow(wrap = true, modifier = modifier) {
        shown.forEach { item ->
            key(item.tool) {
                AssistChip(
                    label = item.name,
                    onClick = {},
                    modifier = Modifier.viewerToolDragSource(state, item, place, shownTools),
                    icon = item.icon,
                )
            }
        }
    }
}

/** The tool a drag carries, under the pointer, over everything else of the viewer. */
@Composable
fun ViewerToolDragPreview(state: ViewerToolsState<*>, modifier: Modifier = Modifier) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(modifier = modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        val item = state.dragged ?: return@Box
        if (state.pointer == Offset.Unspecified) return@Box
        DragPreview(pointerPosition = state.pointer - origin, valid = !state.dropRefused) {
            Icon(item.icon, contentDescription = null)
            Text(item.name, maxLines = 1)
        }
    }
}
