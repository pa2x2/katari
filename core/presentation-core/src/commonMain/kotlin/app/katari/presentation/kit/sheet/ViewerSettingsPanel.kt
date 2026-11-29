package app.katari.presentation.kit.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.dialog.DialogBackHandler
import app.katari.presentation.kit.feedback.SnackbarHost
import app.katari.presentation.kit.feedback.SnackbarHostState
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
import tachiyomi.presentation.core.util.isSoftKeyboardVisible

/**
 * A viewer's settings over its pages or video: the comic and book readers' settings and the player's are this one
 * panel, holding [ViewerSettingsPages]. Outside a narrow upright window it is an [OverlayDrawer] at the window's end,
 * drawn in the viewer's window so the system bars stay hidden; in a narrow upright window it is a [Sheet] that opens at
 * half the window's height, so what it changes stays in view above it, and is dragged or scrolled up for the rest.
 * Either way the viewer stays undimmed, so a change shows as it is made.
 *
 * Its content is disposed while hidden, so what it remembers, such as a page it shows or a choice drafted on one, starts
 * afresh each time it opens; only the tab last shown is kept, which it opens at again. [snackbarHostState] shows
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
    // By title rather than place, since a viewer shows a tab only while it has settings for it
    val lastTab = rememberSaveable { mutableStateOf<String?>(null) }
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
                LocalViewerSettingsLastTab provides lastTab,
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
            enableImplicitDismiss = true,
            capHeight = true,
            backdrop = SheetBackdrop.Clear,
            snackbarHostState = snackbarHostState,
            opensHalfway = true,
        ) {
            CompositionLocalProvider(
                LocalViewerSettingsForm provides ViewerSettingsForm.Sheet,
                LocalViewerSettingsLastTab provides lastTab,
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
 * Below it, [tabTitles] over pages that each scroll on their own. It opens at [initialTab], such as the one a quick
 * button stands for, and otherwise at the tab shown last, and tells [onTabShown] each tab it shows. In a short window,
 * such as a phone held sideways, the header gives its room to the settings: its buttons follow the tabs, as in a
 * [TabbedSheet], and a side panel grows to hold them. With one title there is nothing to switch to, so its page shows without the tabs. While [subpage] is set it takes the tabs' place
 * under its own title and a back button, which Back presses too, such as the list behind a "Change source" row.
 */
@Composable
fun ColumnScope.ViewerSettingsPages(
    scope: String?,
    tabTitles: List<String>,
    menu: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null,
    subpage: ViewerSettingsSubpage? = null,
    initialTab: Int? = null,
    onTabShown: ((Int) -> Unit)? = null,
    content: @Composable ColumnScope.(page: Int) -> Unit,
) {
    val lastTab = LocalViewerSettingsLastTab.current
    val pagerState = rememberPagerState(
        initialPage = initialTab ?: tabTitles.indexOf(lastTab.value).coerceAtLeast(0),
    ) { tabTitles.size }
    val shownTitle = tabTitles.getOrNull(pagerState.currentPage)
    LaunchedEffect(shownTitle) {
        lastTab.value = shownTitle
        onTabShown?.invoke(pagerState.currentPage)
    }
    val form = LocalViewerSettingsForm.current
    // A full-height side panel keeps its pages from the top; a sheet shrinks to them.
    val fill = form == ViewerSettingsForm.SidePanel
    // On a phone held sideways the keyboard leaves room for little more than the field typed in
    val header = form == ViewerSettingsForm.Sheet || !isSoftKeyboardVisible()
    val buttonsFollowTabs = currentWindowLayout().isShort && tabTitles.size > 1
    val tabLineWidth = LocalViewerSettingsTabLineWidth.current
    LaunchedEffect(buttonsFollowTabs) {
        if (!buttonsFollowTabs) tabLineWidth?.value = null
    }
    if (subpage != null) {
        DialogBackHandler(enabled = true, onBack = subpage.onBack)
        if (header) SheetHeader(title = subpage.title, onBack = subpage.onBack)
        Column(modifier = Modifier.weight(1f, fill = fill), content = subpage.content)
        return
    }
    if (header && !buttonsFollowTabs) {
        SheetHeader(
            title = stringResource(MR.strings.action_settings),
            subtitle = scope?.let { stringResource(MR.strings.viewer_settings_scope, it) },
            menu = menu,
        )
    }
    if (tabTitles.size == 1) {
        Column(
            modifier = Modifier
                .weight(1f, fill = fill)
                .verticalScroll(rememberScrollState())
                .padding(top = KatariTheme.spacing.s, bottom = KatariTheme.spacing.m),
        ) {
            content(0)
        }
        return
    }
    TabPages(
        tabTitles = tabTitles,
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
        content = content,
    )
}

/** A page opened inside [ViewerSettingsPages] in place of its tabs, under [title], left by [onBack]. */
class ViewerSettingsSubpage(
    val title: String,
    val onBack: () -> Unit,
    val content: @Composable ColumnScope.() -> Unit,
)

private enum class ViewerSettingsForm { SidePanel, Sheet }

private val LocalViewerSettingsForm = staticCompositionLocalOf { ViewerSettingsForm.Sheet }

/** The width a [ViewerSettingsPanel]'s tabs and buttons need on their line, while its buttons follow the tabs. */
private val LocalViewerSettingsTabLineWidth = staticCompositionLocalOf<MutableState<Dp?>?> { null }

/** The title of the tab a [ViewerSettingsPanel] showed last, kept while its content is disposed. */
private val LocalViewerSettingsLastTab = staticCompositionLocalOf { mutableStateOf<String?>(null) }
