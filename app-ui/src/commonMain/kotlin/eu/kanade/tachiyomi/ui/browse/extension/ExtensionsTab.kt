package eu.kanade.tachiyomi.ui.browse.extension

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Eyeglasses2
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.Store
import app.katari.icons.materialsymbols.rounded.Visibility
import app.katari.icons.materialsymbols.rounded.VisibilityOff
import app.katari.missingextensions.ui.MissingExtensionsSheet
import app.katari.presentation.kit.button.ButtonBadge
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.HideDocksForSelection
import app.katari.presentation.kit.refresh.refreshAppBarAction
import app.katari.presentation.kit.selection.ItemAction
import app.katari.presentation.kit.selection.SelectionActions
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.ExtensionFilterSheet
import eu.kanade.presentation.browse.ExtensionListSelection
import eu.kanade.presentation.browse.ExtensionScreen
import eu.kanade.presentation.browse.components.ExtensionCompatibilityDialog
import eu.kanade.presentation.browse.components.ExtensionReplaceDialog
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.components.TabSelection
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.tachiyomi.ui.browse.extension.details.ExtensionDetailsScreen
import eu.kanade.tachiyomi.ui.browse.extension.uninstall.ExtensionUninstallDialog
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun extensionsTab(
    extensionsViewModel: ExtensionsViewModel,
): TabContent {
    val navigator = LocalNavigator.currentOrThrow
    val graph = LocalAppUiGraph.current
    val webViewDestination = remember { graph.webViewDestination }
    val compatibilityFamilies = remember { graph.extensionCompatibility.families }

    val updatesCount by extensionsViewModel.updatesCount.collectAsStateWithLifecycle()
    val filter by extensionsViewModel.filter.collectAsStateWithLifecycle()
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showCompatibility by rememberSaveable { mutableStateOf(false) }
    var showMissingExtensions by rememberSaveable { mutableStateOf(false) }
    val state by extensionsViewModel.state.collectAsStateWithLifecycle()
    val selectedKeys by extensionsViewModel.selection.collectAsStateWithLifecycle()
    val selected = remember(state.installed, selectedKeys) {
        ExtensionSelection(state.installed.filter { it.key in selectedKeys })
    }
    val selectionActions = extensionSelectionActions(
        selected = selected,
        onUninstall = { extensionsViewModel.uninstallExtensions(selected.extensions) },
        onUpdate = { extensionsViewModel.update(selected) },
        onTurnSources = { on -> extensionsViewModel.turnSources(selected, on) },
        onIncognitoChange = { extensionsViewModel.setIncognito(selected, it) },
    )

    return TabContent(
        titleRes = MR.strings.label_extensions,
        badgeNumber = updatesCount.takeIf { it > 0 },
        actions = listOfNotNull(
            AppBar.Action(
                title = stringResource(MR.strings.action_filter),
                icon = MaterialSymbols.Rounded.FilterList,
                badge = ButtonBadge.Count(filter.activeFilterCount),
                onClick = { showFilters = true },
            ),
            refreshAppBarAction(
                onClick = extensionsViewModel::findAvailableExtensions,
                enabled = !state.isLoading && !state.isRefreshing,
                title = stringResource(MR.strings.check_for_updates),
            ),
            AppBar.OverflowAction(
                title = stringResource(MR.strings.extensionStores),
                onClick = { navigator.push(ExtensionStoresScreen()) },
                icon = MaterialSymbols.Rounded.Store,
            ),
            AppBar.OverflowAction(
                title = stringResource(MR.strings.ext_compatibility),
                onClick = { showCompatibility = true },
                icon = MaterialSymbols.Rounded.Info,
            ).takeIf { compatibilityFamilies.isNotEmpty() },
        ),
        selection = TabSelection(
            count = selected.count,
            actions = selectionActions,
            onSelectAll = extensionsViewModel::selectAll,
            onClear = extensionsViewModel::clearSelection,
        ),
        content = { contentPadding, _ ->
            val selecting = selected.count > 0
            NavigationBackHandler(
                state = rememberNavigationEventState(NavigationEventInfo.None),
                isBackEnabled = selecting || state.searchQuery != null,
                onBackCompleted = {
                    if (selecting) extensionsViewModel.clearSelection() else extensionsViewModel.search(null)
                },
            )
            HideDocksForSelection(selecting = selecting, onEndSelection = extensionsViewModel::clearSelection)

            ExtensionScreen(
                state = state,
                contentPadding = contentPadding,
                searchQuery = state.searchQuery,
                onSearchQueryChange = extensionsViewModel::search,
                selection = ExtensionListSelection(
                    keys = selected.keys,
                    actions = selectionActions,
                    onToggle = extensionsViewModel::toggleSelection,
                    onSelectRange = extensionsViewModel::selectRange,
                    onSelectAll = extensionsViewModel::selectAll,
                    onClear = extensionsViewModel::clearSelection,
                ),
                onSort = extensionsViewModel::sortInstalled,
                onClickItemCancel = extensionsViewModel::cancelInstallUpdateExtension,
                onShowInstallPrompt = extensionsViewModel::showInstallPrompt,
                onClickUpdateAll = extensionsViewModel::updateAllExtensions,
                onOpenWebView = { extension ->
                    extension.sources.getOrNull(0)?.let {
                        navigator.push(
                            webViewDestination.screen(
                                url = it.baseUrl,
                                title = it.name,
                                sourceId = it.id,
                                headers = emptyMap(),
                            ),
                        )
                    }
                },
                onInstallExtension = { extension ->
                    extensionsViewModel.installExtension(extension)
                },
                onOpenExtension = { extension ->
                    navigator.push(ExtensionDetailsScreen(extension.pkgName))
                },
                onTrustExtension = { extensionsViewModel.trustExtension(it) },
                onUninstallExtension = { extensionsViewModel.uninstallExtensions(listOf(it), agreed = true) },
                onReinstallExtension = { extensionsViewModel.reinstallExtension(it) },
                onUpdateExtension = { extension ->
                    extensionsViewModel.updateExtension(extension)
                },
                onShowCompatibility = { showCompatibility = true },
                onReviewMissingExtensions = { showMissingExtensions = true },
                onOpenFilter = { showFilters = true },
                onRefresh = extensionsViewModel::findAvailableExtensions,
            )

            if (showMissingExtensions) {
                MissingExtensionsSheet(
                    onDismissRequest = { showMissingExtensions = false },
                    onOpenStores = {
                        showMissingExtensions = false
                        navigator.push(ExtensionStoresScreen())
                    },
                )
            }

            if (showCompatibility) {
                ExtensionCompatibilityDialog(
                    families = compatibilityFamilies,
                    onDismissRequest = { showCompatibility = false },
                )
            }

            if (showFilters) {
                ExtensionFilterSheet(
                    state = filter,
                    onDismissRequest = { showFilters = false },
                    onReset = extensionsViewModel::resetFilters,
                    onUnusedOnlyChange = extensionsViewModel::setUnusedOnly,
                    onShowAllContentTypes = extensionsViewModel::showAllContentTypes,
                    onToggleContentType = extensionsViewModel::toggleContentType,
                    onToggleUnspecifiedContentType = extensionsViewModel::toggleUnspecifiedContentType,
                    onShowAllStores = extensionsViewModel::showAllStores,
                    onToggleStore = extensionsViewModel::toggleStore,
                    onToggleLanguage = extensionsViewModel::toggleLanguage,
                    onClearLanguages = extensionsViewModel::clearLanguages,
                )
            }

            val replacement by extensionsViewModel.replacement.collectAsStateWithLifecycle()
            replacement?.let {
                ExtensionReplaceDialog(
                    replacement = it,
                    onConfirm = extensionsViewModel::confirmReplacement,
                    onDismissRequest = extensionsViewModel::dismissReplacement,
                )
            }

            val uninstallQuestion by extensionsViewModel.uninstallQuestion.collectAsStateWithLifecycle()
            uninstallQuestion?.let { question ->
                ExtensionUninstallDialog(
                    question = question,
                    onUninstall = { extensionsViewModel.uninstallExtensions(question, everywhere = it) },
                    onDismissRequest = extensionsViewModel::dismissUninstall,
                )
            }
        },
    )
}

/** The actions on the selected extensions, for the selection bar and for their rows' right-click menus. */
@Composable
private fun extensionSelectionActions(
    selected: ExtensionSelection,
    onUninstall: () -> Unit,
    onUpdate: () -> Unit,
    onTurnSources: (on: Boolean) -> Unit,
    onIncognitoChange: (Boolean) -> Unit,
) = SelectionActions(
    actions = listOfNotNull(
        ItemAction(
            label = stringResource(MR.strings.action_uninstall),
            icon = MaterialSymbols.Rounded.Delete,
            onClick = onUninstall,
        ),
        ItemAction(
            label = stringResource(MR.strings.action_update),
            icon = MaterialSymbols.Rounded.Download,
            onClick = onUpdate,
        ).takeIf { selected.updates.isNotEmpty() },
        when {
            selected.canTurnOff -> ItemAction(
                label = stringResource(MR.strings.action_disable),
                icon = MaterialSymbols.Rounded.VisibilityOff,
                onClick = { onTurnSources(false) },
            )
            selected.canTurnOn -> ItemAction(
                label = stringResource(MR.strings.action_turn_on),
                icon = MaterialSymbols.Rounded.Visibility,
                onClick = { onTurnSources(true) },
            )
            else -> null
        },
        ItemAction(
            label = stringResource(
                if (selected.allIncognito) MR.strings.extension_incognito_turn_off else MR.strings.extension_incognito,
            ),
            icon = MaterialSymbols.Rounded.Eyeglasses2,
            onClick = { onIncognitoChange(!selected.allIncognito) },
        ).takeIf { selected.loaded.isNotEmpty() },
    ),
)
