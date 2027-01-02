package eu.kanade.tachiyomi.ui.browse.catalog

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Help
import app.katari.icons.materialsymbols.rounded.BookmarkAdd
import app.katari.icons.materialsymbols.rounded.Fullscreen
import app.katari.icons.materialsymbols.rounded.Newsmode
import app.katari.icons.materialsymbols.rounded.PlayCircle
import app.katari.icons.materialsymbols.rounded.Public
import app.katari.icons.materialsymbols.rounded.SelectAll
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.SearchAppBar
import app.katari.presentation.kit.refresh.refreshAppBarAction
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The picked titles, whose [count] takes the bar over while there are any. */
internal class CatalogToolbarSelection(val count: Int, val onSelectAll: () -> Unit, val onCancel: () -> Unit)

@Composable
internal fun CatalogToolbar(
    title: String,
    /** Null where titles can't be picked. */
    selection: CatalogToolbarSelection?,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    displayAction: AppBar.Action,
    navigateUp: () -> Unit,
    onWebViewClick: (() -> Unit)?,
    onSettingsClick: (() -> Unit)?,
    onGuideClick: (() -> Unit)?,
    onLongPressActionsClick: () -> Unit,
    onSingleTitlesClick: (() -> Unit)?,
    onSearch: (String) -> Unit,
    onSaveSearch: (() -> Unit)?,
    onAddSearchAsFeed: (() -> Unit)?,
    onEnterImmersive: (() -> Unit)?,
    onRefresh: () -> Unit,
    refreshEnabled: Boolean,
) {
    val selectAllAction = selection?.let {
        AppBar.Action(
            title = stringResource(MR.strings.action_select_all),
            icon = MaterialSymbols.Rounded.SelectAll,
            onClick = it.onSelectAll,
        )
    }
    if (selection != null && selection.count > 0) {
        AppBar(
            title = title,
            actionModeCounter = selection.count,
            onCancelActionMode = selection.onCancel,
            actionModeActions = { AppBarActions(listOfNotNull(selectAllAction)) },
        )
        return
    }
    SearchAppBar(
        title = title,
        searchQuery = searchQuery,
        onChangeSearchQuery = onSearchQueryChange,
        placeholderText = stringResource(MR.strings.search_hint_named, title),
        navigateUp = navigateUp,
        onSearch = onSearch,
        actions = {
            AppBarActions(
                actions = buildList {
                    onEnterImmersive?.let {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.browse_enter_immersive),
                                icon = MaterialSymbols.Rounded.Fullscreen,
                                onClick = it,
                            ),
                        )
                    }
                    add(displayAction)
                    add(refreshAppBarAction(onClick = onRefresh, enabled = refreshEnabled))
                    selection?.let {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_select_all),
                                onClick = it.onSelectAll,
                                icon = MaterialSymbols.Rounded.SelectAll,
                            ),
                        )
                    }
                    onSaveSearch?.let {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.browse_feed_save_search_as_preset),
                                onClick = it,
                                icon = MaterialSymbols.Rounded.BookmarkAdd,
                            ),
                        )
                    }
                    onAddSearchAsFeed?.let {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.browse_feed_add_search),
                                onClick = it,
                                icon = MaterialSymbols.Rounded.Newsmode,
                            ),
                        )
                    }
                    onWebViewClick?.let {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_open_in_web_view),
                                onClick = it,
                                icon = MaterialSymbols.Rounded.Public,
                            ),
                        )
                    }
                    onSettingsClick?.let {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.label_settings),
                                onClick = it,
                                icon = MaterialSymbols.Rounded.Settings,
                            ),
                        )
                    }
                    add(
                        AppBar.OverflowAction(
                            title = stringResource(platformPresentation.pointer.longPressActionsLabel),
                            onClick = onLongPressActionsClick,
                            icon = platformPresentation.pointer.icon,
                        ),
                    )
                    onSingleTitlesClick?.let {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.single_titles),
                                onClick = it,
                                icon = MaterialSymbols.Rounded.PlayCircle,
                            ),
                        )
                    }
                    onGuideClick?.let {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.local_source_help_guide),
                                onClick = it,
                                icon = MaterialSymbols.AutoMirroredRounded.Help,
                            ),
                        )
                    }
                },
            )
        },
    )
}
