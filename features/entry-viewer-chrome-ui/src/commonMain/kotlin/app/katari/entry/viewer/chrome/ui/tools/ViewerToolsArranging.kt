package app.katari.entry.viewer.chrome.ui.tools

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.entry.viewer.settings.tools.ViewerToolPlace
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Edit
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.chip.AssistChip
import app.katari.presentation.kit.chip.ChipRow
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.DragPreview
import app.katari.presentation.kit.control.DropTargetPanel
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.dialog.DialogActions
import app.katari.presentation.kit.list.ToggleRow
import app.katari.presentation.kit.sheet.OverlayDrawerHeader
import app.katari.presentation.kit.surface.OverlayPanel
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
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
 * moves to and from the bars; whether the bottom row names its tools; and Reset and Done. Back or Close drops the
 * changes. Settings stays in a bar, and a drop of it elsewhere says so.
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
        onBackCompleted = state::cancelArranging,
    )
    val byTool = items.associateBy { it.tool }
    OverlayPanel(modifier = modifier.widthIn(max = KatariTheme.sizes.readableWidth)) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = KatariTheme.spacing.m),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        ) {
            OverlayDrawerHeader(
                title = stringResource(MR.strings.viewer_tools_arrange),
                icon = MaterialSymbols.Rounded.Edit,
                closeDescription = stringResource(MR.strings.action_cancel),
                onClose = state::cancelArranging,
                setting = state.setting,
            )
            val inset = Modifier.padding(horizontal = KatariTheme.spacing.contentInset)
            Text(
                text = stringResource(platformPresentation.viewerToolsArrangingInstructions),
                modifier = inset,
                role = TextRole.Supporting,
                tone = ContentTone.Secondary,
            )
            ViewerToolPlacePanel(state, byTool, ViewerToolPlace.Menu, stringResource(MR.strings.viewer_tools_in_menu))
            ViewerToolPlacePanel(
                state,
                byTool,
                ViewerToolPlace.NotShown,
                stringResource(MR.strings.viewer_tools_not_shown),
            )
            ToggleRow(
                title = stringResource(MR.strings.viewer_tools_show_names),
                checked = state.layout.showsNames,
                onCheckedChange = state::setShowsNames,
            )
            if (state.refusedBarOnly) {
                Text(
                    text = stringResource(MR.strings.viewer_tools_settings_stays),
                    modifier = inset,
                    role = TextRole.Supporting,
                    tone = ContentTone.Error,
                )
            }
            if (state.rowFit(byTool).inMenu.isNotEmpty()) {
                Text(
                    text = stringResource(MR.strings.viewer_tools_past_row),
                    modifier = inset,
                    role = TextRole.Supporting,
                    tone = ContentTone.Secondary,
                )
            }
            DialogActions(
                confirm = DialogAction(stringResource(MR.strings.action_done), state::finishArranging),
                modifier = inset,
                neutral = DialogAction(stringResource(MR.strings.action_reset), state::resetArranging),
            )
        }
    }
}

/** One of the places off the bars, holding its tools as chips a drag picks up, and taking tools dropped on it. */
@Composable
private fun <T : Enum<T>> ViewerToolPlacePanel(
    state: ViewerToolsState<T>,
    byTool: Map<T, ViewerToolItem<T>>,
    place: ViewerToolPlace,
    title: String,
) {
    val shown = state.shown(place, byTool)
    val shownTools = shown.map { it.tool }
    DropTargetPanel(
        active = state.target?.place == place,
        valid = !state.dropRefused,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KatariTheme.spacing.contentInset)
            .viewerToolPlace(state, place),
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.xs),
            role = TextRole.Label,
            tone = ContentTone.Secondary,
        )
        ChipRow(wrap = true, modifier = Modifier.padding(bottom = KatariTheme.spacing.s)) {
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
