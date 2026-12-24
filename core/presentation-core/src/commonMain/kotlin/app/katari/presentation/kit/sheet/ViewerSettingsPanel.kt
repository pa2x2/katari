package app.katari.presentation.kit.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.dialog.DialogBackHandler
import app.katari.presentation.kit.feedback.SnackbarHost
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.field.isSoftKeyboardVisible
import app.katari.presentation.kit.focus.FocusArea
import app.katari.presentation.kit.focus.rememberFocusScroller
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.list.LocalSettingOverrides
import app.katari.presentation.kit.list.ProvideRowDensity
import app.katari.presentation.kit.list.RowDensity
import app.katari.presentation.kit.list.SettingOverrides
import app.katari.presentation.kit.menu.OverflowMenu
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.WindowWidth
import app.katari.presentation.kit.window.currentWindowLayout
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.reflect.KClass

/**
 * A viewer's settings over its pages or video: the comic and book readers' settings and the player's are this one
 * panel, holding [ViewerSettingsPages]. Outside a narrow upright window it is an [OverlayDrawer] at the window's end,
 * drawn in the viewer's window so the system bars stay hidden; in a narrow upright window it is a [Sheet] that opens at
 * half the window's height, so what it changes stays in view above it, and is dragged or scrolled up for the rest.
 * Either way the viewer stays undimmed, so a change shows as it is made.
 *
 * Its content is disposed while hidden, so what it remembers, such as a page it shows or a choice drafted on one, starts
 * afresh each time it opens. [snackbarHostState] shows
 * messages about changes made in it. [modifier] places the side panel's area, such as one half of a half-open fold.
 * [overrides] are the settings the open title keeps values of its own for, which its rows mark ([SettingOverrides]).
 */
@Composable
fun ViewerSettingsPanel(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
    overrides: SettingOverrides? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val window = currentWindowLayout()
    // A sheet beside a phone held sideways would leave room for about two rows
    val sidePanel = window.width != WindowWidth.Compact || window.size.width > window.size.height
    // Kept across a subpage, which takes the tabs' place, so the panel doesn't narrow under it
    val tabLineWidth = remember { mutableStateOf<Dp?>(null) }
    if (sidePanel) {
        OverlayDrawer(
            visible = visible,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            // Drawn in the viewer's window, it keeps clear of the bars, cutout and keyboard the viewer shows under
            drawerModifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
            backdrop = SheetBackdrop.Clear,
            // Where the header gives way and its buttons follow the tabs, the panel grows to hold them
            panelFitting = tabLineWidth.value.takeIf { window.isShort },
        ) {
            // The panel is drawn in the viewer's window rather than a window of its own, so it takes Back itself
            DialogBackHandler(enabled = true, onBack = onDismissRequest)
            CompositionLocalProvider(
                LocalSheetClose provides onDismissRequest,
                LocalViewerSettingsForm provides ViewerSettingsForm.SidePanel,
                LocalViewerSettingsTabLineWidth provides tabLineWidth,
                LocalSettingOverrides provides overrides,
            ) {
                ProvideRowDensity(RowDensity.Compact) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize(), content = content)
                        snackbarHostState?.let {
                            SnackbarHost(it, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth())
                        }
                    }
                }
            }
        }
    } else if (visible) {
        Sheet(
            onDismissRequest = onDismissRequest,
            modifier = Modifier,
            // Only a compact window opens it as a sheet, from the bottom
            frame = ScreenFrame.Rows,
            enableImplicitDismiss = true,
            capHeight = true,
            backdrop = SheetBackdrop.Clear,
            snackbarHostState = snackbarHostState,
            opensHalfway = true,
        ) {
            CompositionLocalProvider(
                LocalViewerSettingsForm provides ViewerSettingsForm.Sheet,
                LocalSettingOverrides provides overrides,
            ) {
                Column(content = content)
            }
        }
    }
}

/**
 * What a [ViewerSettingsPanel] shows. Its header says whose settings these are ([scope], such as "Pepper&Carrot", shown
 * as "For Pepper&Carrot"; null while it isn't known yet), with [menu] behind the overflow button and a close button.
 * Below it, [tabs] titled by [tabTitle] over pages that each scroll on their own. It opens at [initialTab], such as the
 * one a quick button stands for, and otherwise at the tab of its kind, the enum [tabs] are, shown last while the app
 * runs, and tells [onTabShown] each tab it shows. In a short window, such as a phone held sideways, the header gives
 * its room to the settings: its buttons follow the tabs, as in a [TabbedSheet], and a side panel grows to hold them.
 * With one tab there is nothing to switch to, so its page shows without the tabs. While [subpage] is set it takes the
 * tabs' place under its own title and a back button, which Back presses too, such as the list behind a "Change source"
 * row.
 */
@Composable
inline fun <reified T : Enum<T>> ColumnScope.ViewerSettingsPages(
    scope: String?,
    tabs: List<T>,
    noinline tabTitle: @Composable (T) -> String,
    noinline menu: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null,
    subpage: ViewerSettingsSubpage? = null,
    initialTab: T? = null,
    noinline onTabShown: ((T) -> Unit)? = null,
    noinline content: @Composable ColumnScope.(tab: T) -> Unit,
) {
    ViewerSettingsPages(T::class, scope, tabs, tabTitle, menu, subpage, initialTab, onTabShown, content)
}

@PublishedApi
@Composable
internal fun <T : Enum<T>> ColumnScope.ViewerSettingsPages(
    kind: KClass<T>,
    scope: String?,
    tabs: List<T>,
    tabTitle: @Composable (T) -> String,
    menu: (@Composable ColumnScope.(close: () -> Unit) -> Unit)?,
    subpage: ViewerSettingsSubpage?,
    initialTab: T?,
    onTabShown: ((T) -> Unit)?,
    content: @Composable ColumnScope.(tab: T) -> Unit,
) {
    val pagerState = rememberTabPagerState(kind, tabs, initialTab)
    val shownTab = tabs.getOrNull(pagerState.currentPage)
    LaunchedEffect(shownTab) {
        if (shownTab != null) onTabShown?.invoke(shownTab)
    }
    val form = LocalViewerSettingsForm.current
    // A full-height side panel keeps its pages from the top; a sheet shrinks to them.
    val fill = form == ViewerSettingsForm.SidePanel
    // On a phone held sideways the keyboard leaves room for little more than the field typed in
    val header = form == ViewerSettingsForm.Sheet || !isSoftKeyboardVisible()
    val buttonsFollowTabs = currentWindowLayout().isShort && tabs.size > 1
    val tabLineWidth = LocalViewerSettingsTabLineWidth.current
    LaunchedEffect(buttonsFollowTabs) {
        if (!buttonsFollowTabs) tabLineWidth?.value = null
    }
    if (subpage != null) {
        DialogBackHandler(enabled = true, onBack = subpage.onBack)
        if (header) SheetHeader(title = subpage.title, actions = subpage.actions, onBack = subpage.onBack)
        Column(modifier = Modifier.weight(1f, fill = fill), content = subpage.content)
        return
    }
    if (header && !buttonsFollowTabs) {
        SheetHeader(
            title = stringResource(MR.strings.label_settings),
            subtitle = scope?.let { stringResource(MR.strings.viewer_settings_scope, it) },
            menu = menu,
        )
    }
    if (tabs.size == 1) {
        val scroll = rememberScrollState()
        FocusArea(Modifier.weight(1f, fill = fill), rememberFocusScroller(scroll)) {
            Column(
                modifier = Modifier
                    .verticalScroll(scroll)
                    .padding(top = KatariTheme.spacing.s, bottom = KatariTheme.spacing.m),
            ) {
                content(tabs.single())
            }
        }
        return
    }
    TabPages(
        tabTitles = tabs.map { tabTitle(it) },
        pagerState = pagerState,
        fill = fill,
        buttonsFollow = buttonsFollowTabs && (menu != null || LocalSheetClose.current != null),
        rowEnd = {
            if (buttonsFollowTabs) {
                menu?.let { OverflowMenu(content = it) }
                SheetCloseButton()
            }
        },
        onLineWidth = tabLineWidth?.takeIf { buttonsFollowTabs }?.let { state -> { width -> state.value = width } },
    ) { page ->
        content(tabs[page])
    }
}

/**
 * A page opened inside [ViewerSettingsPages] in place of its tabs, under [title], left by [onBack]. [actions] end its
 * title row, such as a button that resets what the page sets.
 */
class ViewerSettingsSubpage(
    val title: String,
    val onBack: () -> Unit,
    val actions: (@Composable RowScope.() -> Unit)? = null,
    val content: @Composable ColumnScope.() -> Unit,
)

private enum class ViewerSettingsForm { SidePanel, Sheet }

private val LocalViewerSettingsForm = staticCompositionLocalOf { ViewerSettingsForm.Sheet }

/** The width a [ViewerSettingsPanel]'s tabs and buttons need on their line, while its buttons follow the tabs. */
private val LocalViewerSettingsTabLineWidth = staticCompositionLocalOf<MutableState<Dp?>?> { null }
