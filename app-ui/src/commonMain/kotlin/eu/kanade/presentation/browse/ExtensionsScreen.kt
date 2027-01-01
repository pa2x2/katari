package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.ui.extension.ExtensionTrustDialog
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Sort
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.missingextensions.ui.AskedUninstallsNotice
import app.katari.missingextensions.ui.MissingExtensionsNotice
import app.katari.missingextensions.ui.OtherDeviceExtensionsNotice
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.field.SearchField
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.RowListHeader
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.RadioMenuItem
import app.katari.presentation.kit.refresh.PullRefresh
import app.katari.presentation.kit.selection.ItemAction
import app.katari.presentation.kit.selection.ItemSelection
import app.katari.presentation.kit.selection.SelectableItems
import app.katari.presentation.kit.selection.SelectionActions
import app.katari.presentation.kit.selection.selectableItem
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.extension.model.InstalledExtensionSort
import eu.kanade.presentation.browse.components.ContentTypeFilterSummary
import eu.kanade.presentation.browse.components.ExtensionInstallErrorDialog
import eu.kanade.presentation.browse.components.ExtensionItem
import eu.kanade.presentation.browse.components.ExtensionNotLoadedDialog
import eu.kanade.presentation.browse.components.ExtensionTorrentListingDialog
import eu.kanade.presentation.browse.components.ExtensionUnsupportedSdkListingDialog
import eu.kanade.presentation.browse.components.FilterSummaryPill
import eu.kanade.presentation.browse.components.libraryTitlesText
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionListState
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionUiModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** The installed extensions picked on the list, by [ExtensionUiModel.Item.key], and how more are picked. */
class ExtensionListSelection(
    val keys: Set<String>,
    val actions: SelectionActions,
    val onToggle: (ExtensionUiModel.Item) -> Unit,
    val onSelectRange: (ExtensionUiModel.Item) -> Unit,
    val onSelectAll: () -> Unit,
    val onClear: () -> Unit,
) {
    val active: Boolean get() = keys.isNotEmpty()
}

@Composable
fun ExtensionScreen(
    state: ExtensionListState,
    contentPadding: PaddingValues,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    selection: ExtensionListSelection,
    onSort: (InstalledExtensionSort) -> Unit,
    onClickItemCancel: (Extension) -> Unit,
    onShowInstallPrompt: (Extension) -> Unit,
    onOpenWebView: (Extension.Available) -> Unit,
    onInstallExtension: (Extension.Available) -> Unit,
    onUninstallExtension: (Extension.Installed) -> Unit,
    onReinstallExtension: (Extension.Installed) -> Unit,
    onUpdateExtension: (Extension.Installed) -> Unit,
    onTrustExtension: (Extension.NotLoaded) -> Unit,
    onOpenExtension: (Extension.Loaded) -> Unit,
    onClickUpdateAll: () -> Unit,
    onShowCompatibility: () -> Unit,
    onReviewMissingExtensions: () -> Unit,
    onOpenFilter: () -> Unit,
    onRefresh: () -> Unit,
) {
    val filtered = !searchQuery.isNullOrEmpty() || state.filter.activeFilterCount > 0

    Column {
        if (state.isLoading || !state.isEmpty || filtered) {
            RowListHeader(wrapGroups = true) {
                SearchField(
                    query = searchQuery.orEmpty(),
                    onQueryChange = { onSearchQueryChange(it.ifEmpty { null }) },
                    placeholder = stringResource(MR.strings.extension_find_hint),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s),
                )
            }
        }
        ExtensionList(
            state = state,
            filtered = filtered,
            contentPadding = contentPadding,
            selection = selection,
            onSort = onSort,
            onClickItemCancel = onClickItemCancel,
            onShowInstallPrompt = onShowInstallPrompt,
            onOpenWebView = onOpenWebView,
            onInstallExtension = onInstallExtension,
            onUninstallExtension = onUninstallExtension,
            onReinstallExtension = onReinstallExtension,
            onUpdateExtension = onUpdateExtension,
            onTrustExtension = onTrustExtension,
            onOpenExtension = onOpenExtension,
            onClickUpdateAll = onClickUpdateAll,
            onShowCompatibility = onShowCompatibility,
            onReviewMissingExtensions = onReviewMissingExtensions,
            onOpenFilter = onOpenFilter,
            onRefresh = onRefresh,
        )
    }
}

@Composable
private fun ExtensionList(
    state: ExtensionListState,
    filtered: Boolean,
    contentPadding: PaddingValues,
    selection: ExtensionListSelection,
    onSort: (InstalledExtensionSort) -> Unit,
    onClickItemCancel: (Extension) -> Unit,
    onShowInstallPrompt: (Extension) -> Unit,
    onOpenWebView: (Extension.Available) -> Unit,
    onInstallExtension: (Extension.Available) -> Unit,
    onUninstallExtension: (Extension.Installed) -> Unit,
    onReinstallExtension: (Extension.Installed) -> Unit,
    onUpdateExtension: (Extension.Installed) -> Unit,
    onTrustExtension: (Extension.NotLoaded) -> Unit,
    onOpenExtension: (Extension.Loaded) -> Unit,
    onClickUpdateAll: () -> Unit,
    onShowCompatibility: () -> Unit,
    onReviewMissingExtensions: () -> Unit,
    onOpenFilter: () -> Unit,
    onRefresh: () -> Unit,
) {
    val navigator = LocalNavigator.currentOrThrow

    PullRefresh(
        refreshing = state.isRefreshing,
        onRefresh = onRefresh,
        enabled = !state.isLoading && !selection.active,
    ) {
        when {
            state.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
            state.isEmpty -> {
                EmptyScreen(
                    stringRes = if (filtered) MR.strings.no_results_found else MR.strings.empty_screen,
                    modifier = Modifier.padding(contentPadding),
                    reason = if (filtered) EmptyReason.NoMatch else EmptyReason.Nothing,
                    actions = listOf(
                        EmptyScreenAction(
                            stringRes = MR.strings.extensionStores,
                            icon = MaterialSymbols.Rounded.Settings,
                            onClick = { navigator.push(ExtensionStoresScreen()) },
                        ),
                    ),
                )
            }
            else -> {
                ExtensionContent(
                    state = state,
                    contentPadding = contentPadding,
                    selection = selection,
                    onSort = onSort,
                    onClickItemCancel = onClickItemCancel,
                    onShowInstallPrompt = onShowInstallPrompt,
                    onOpenWebView = onOpenWebView,
                    onInstallExtension = onInstallExtension,
                    onUninstallExtension = onUninstallExtension,
                    onReinstallExtension = onReinstallExtension,
                    onUpdateExtension = onUpdateExtension,
                    onTrustExtension = onTrustExtension,
                    onOpenExtension = onOpenExtension,
                    onClickUpdateAll = onClickUpdateAll,
                    onShowCompatibility = onShowCompatibility,
                    onReviewMissingExtensions = onReviewMissingExtensions,
                    onOpenFilter = onOpenFilter,
                )
            }
        }
    }
}

@Composable
private fun ExtensionContent(
    state: ExtensionListState,
    contentPadding: PaddingValues,
    selection: ExtensionListSelection,
    onSort: (InstalledExtensionSort) -> Unit,
    onClickItemCancel: (Extension) -> Unit,
    onShowInstallPrompt: (Extension) -> Unit,
    onOpenWebView: (Extension.Available) -> Unit,
    onInstallExtension: (Extension.Available) -> Unit,
    onUninstallExtension: (Extension.Installed) -> Unit,
    onReinstallExtension: (Extension.Installed) -> Unit,
    onUpdateExtension: (Extension.Installed) -> Unit,
    onTrustExtension: (Extension.NotLoaded) -> Unit,
    onOpenExtension: (Extension.Loaded) -> Unit,
    onClickUpdateAll: () -> Unit,
    onShowCompatibility: () -> Unit,
    onReviewMissingExtensions: () -> Unit,
    onOpenFilter: () -> Unit,
) {
    val context = currentPlatformContext()
    val graph = LocalAppUiGraph.current
    val compatibility = remember { graph.extensionCompatibility }
    val systemPackages = remember { graph.extensionSystemPackages }
    var notLoadedState by remember { mutableStateOf<Extension.NotLoaded?>(null) }
    var torrentListingState by remember { mutableStateOf<Extension.Available?>(null) }
    var unsupportedSdkListingState by remember { mutableStateOf<Extension.Available?>(null) }
    val openInfo = { extension: Extension.Installed ->
        when (extension) {
            is Extension.Loaded -> onOpenExtension(extension)
            is Extension.NotLoaded -> notLoadedState = extension
        }
    }
    val onInstallListing = { extension: Extension.Available ->
        when {
            extension.isTorrent -> torrentListingState = extension
            !compatibility.isInstallable(extension) -> unsupportedSdkListingState = extension
            else -> onInstallExtension(extension)
        }
    }
    var installErrorState by remember { mutableStateOf<InstallStep.Error?>(null) }
    val haptic = LocalHapticFeedback.current
    val installPermissionMissing = systemPackages.isInstallPermissionMissing()

    SelectableItems(
        selection = ItemSelection(
            active = selection.active,
            onSelectAll = selection.onSelectAll,
            onClear = selection.onClear,
        ),
        // An extension to install can't be selected, so its menu has only its own action
        actions = selection.actions.takeIf { selection.active },
    ) {
        RowList(
            fastScroll = true,
            contentPadding = contentPadding + PaddingValues(top = KatariTheme.spacing.s),
            wrapGroups = true,
        ) {
            // The summary's slot stays first in the list even while no filter is on: a row inserted above the first one
            // would leave the list anchored on the row below it, scrolled past the summary
            item(key = "extension-filter-summary") {
                if (state.filter.activeFilterCount > 0) ExtensionFilterSummary(state, onClick = onOpenFilter)
            }

            val installPermissionWarning = platformPresentation.installPermissionWarning
            if (installPermissionMissing && installPermissionWarning != null) {
                item(key = "extension-permissions-warning") {
                    NoticeCard(
                        text = stringResource(installPermissionWarning),
                        tone = NoticeTone.Warning,
                        modifier = Modifier.padding(vertical = KatariTheme.spacing.s),
                        onClick = { systemPackages.requestInstallPermission(context) },
                    )
                }
            }

            item(key = "missing-extensions") {
                MissingExtensionsNotice(
                    onReview = onReviewMissingExtensions,
                    modifier = Modifier.padding(vertical = KatariTheme.spacing.s),
                )
            }

            item(key = "asked-uninstalls") {
                AskedUninstallsNotice(modifier = Modifier.padding(vertical = KatariTheme.spacing.s))
            }

            item(key = "other-device-extensions") {
                OtherDeviceExtensionsNotice(
                    onReview = onReviewMissingExtensions,
                    modifier = Modifier.padding(vertical = KatariTheme.spacing.s),
                )
            }

            state.items.forEach { (header, items) ->
                item(
                    contentType = "header",
                    key = header.key,
                ) {
                    when (header) {
                        is ExtensionUiModel.Header.Resource -> RowGroupHeader(
                            text = stringResource(header.textRes),
                            modifier = itemMotion(),
                            actions = when (header.textRes) {
                                MR.strings.ext_updates_pending -> {
                                    {
                                        Button(
                                            label = stringResource(MR.strings.ext_update_all),
                                            onClick = onClickUpdateAll,
                                        )
                                    }
                                }
                                MR.strings.extensions_installed -> {
                                    { InstalledSortButton(sort = state.sort, onSort = onSort) }
                                }
                                else -> null
                            },
                        )
                        is ExtensionUiModel.Header.Text -> RowGroupHeader(
                            text = header.text,
                            modifier = itemMotion(),
                        )
                    }
                }

                rowGroupItems(
                    items = items,
                    contentType = { "item" },
                    key = { it.key },
                    selected = { it.key in selection.keys },
                ) { item ->
                    val extension = item.extension
                    val selected = item.key in selection.keys
                    ExtensionItem(
                        item = item,
                        libraryTitles = item.usage?.let {
                            libraryTitlesText(it.titlesByProfile, state.openProfileId, state.profileNames)
                        },
                        selecting = selection.active,
                        modifier = when {
                            extension is Extension.Installed ->
                                Modifier
                                    .selectableItem(
                                        selected = selected,
                                        onToggle = { selection.onToggle(item) },
                                        onSelectRange = { selection.onSelectRange(item) },
                                        onOpen = null,
                                        actions = listOf(
                                            ItemAction(
                                                label = stringResource(MR.strings.label_extension_info),
                                                icon = MaterialSymbols.Rounded.Info,
                                                onClick = {
                                                    // Opening the menu selected it, which only its other actions need
                                                    if (selection.keys.singleOrNull() == item.key) selection.onClear()
                                                    openInfo(extension)
                                                },
                                            ),
                                        ),
                                    )
                                    .then(
                                        if (selection.active) {
                                            Modifier.semantics { this.selected = selected }
                                        } else {
                                            Modifier
                                        },
                                    )
                            extension is Extension.Available && !selection.active && item.installStep.isCompleted() ->
                                Modifier.selectableItem(
                                    selected = false,
                                    onToggle = null,
                                    onSelectRange = null,
                                    onOpen = null,
                                    actions = listOf(
                                        ItemAction(
                                            label = stringResource(MR.strings.action_install),
                                            icon = MaterialSymbols.Rounded.Download,
                                            onClick = { onInstallListing(extension) },
                                        ),
                                    ),
                                )
                            else -> Modifier
                        },
                        onClickItem = {
                            when (it) {
                                is Extension.Available -> onInstallListing(it)
                                is Extension.Installed -> if (selection.active) {
                                    selection.onToggle(
                                        item,
                                    )
                                } else {
                                    openInfo(it)
                                }
                            }
                        },
                        onLongClickItem = {
                            when (it) {
                                is Extension.Available -> onInstallExtension(it)
                                is Extension.Installed -> {
                                    selection.onSelectRange(item)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            }
                        },
                        onClickItemSecondaryAction = {
                            when (it) {
                                is Extension.Available -> onOpenWebView(it)
                                is Extension.Installed -> openInfo(it)
                            }
                        },
                        onClickItemCancel = onClickItemCancel,
                        onClickItemShowPrompt = onShowInstallPrompt,
                        onClickItemError = { installErrorState = it },
                        onClickItemAction = {
                            when (it) {
                                is Extension.Available -> onInstallListing(it)
                                is Extension.Installed -> if (it.hasUpdate) onUpdateExtension(it) else openInfo(it)
                            }
                        },
                    )
                }
            }
        }
    }
    notLoadedState?.let { extension ->
        val dismiss = { notLoadedState = null }
        if (extension.reason is Extension.NotLoaded.Reason.Untrusted) {
            ExtensionTrustDialog(
                extension = extension,
                onTrust = { onTrustExtension(extension) },
                onDismissRequest = dismiss,
            )
        } else {
            ExtensionNotLoadedDialog(
                extensionName = extension.name,
                reason = extension.reason,
                sdk = remember(extension) { compatibility.unsupportedSdk(extension) },
                onClickUninstall = {
                    onUninstallExtension(extension)
                    dismiss()
                },
                onClickReinstall = {
                    onReinstallExtension(extension)
                    dismiss()
                },
                onShowCompatibility = {
                    dismiss()
                    onShowCompatibility()
                },
                onDismissRequest = dismiss,
            )
        }
    }
    torrentListingState?.let { extension ->
        ExtensionTorrentListingDialog(
            extensionName = extension.name,
            onDismissRequest = { torrentListingState = null },
        )
    }
    unsupportedSdkListingState?.let { extension ->
        val dismiss = { unsupportedSdkListingState = null }
        ExtensionUnsupportedSdkListingDialog(
            extensionName = extension.name,
            sdk = remember(extension) { compatibility.unsupportedSdk(extension) },
            onShowCompatibility = {
                dismiss()
                onShowCompatibility()
            },
            onDismissRequest = dismiss,
        )
    }
    installErrorState?.let { error ->
        ExtensionInstallErrorDialog(
            error = error,
            onDismissRequest = { installErrorState = null },
        )
    }
}

@Composable
private fun InstalledSortButton(sort: InstalledExtensionSort, onSort: (InstalledExtensionSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            icon = MaterialSymbols.AutoMirroredRounded.Sort,
            contentDescription = stringResource(MR.strings.action_sort),
            onClick = { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            InstalledExtensionSort.entries.forEach { option ->
                RadioMenuItem(
                    label = stringResource(option.label),
                    selected = option == sort,
                    onClick = {
                        expanded = false
                        onSort(option)
                    },
                )
            }
        }
    }
}

private val InstalledExtensionSort.label: StringResource
    get() = when (this) {
        InstalledExtensionSort.NAME -> MR.strings.name
        InstalledExtensionSort.LIBRARY_TITLES -> MR.strings.extension_sort_titles
        InstalledExtensionSort.LAST_READ -> MR.strings.action_sort_last_read
        InstalledExtensionSort.INSTALL_TIME -> MR.strings.extension_sort_installed
    }

@Composable
private fun ExtensionFilterSummary(state: ExtensionListState, onClick: () -> Unit) {
    ContentTypeFilterSummary(filter = state.filter.contentTypes, onClick = onClick) {
        if (state.filter.unusedOnly) {
            FilterSummaryPill(stringResource(MR.strings.extension_filter_unused), onClick)
        }
        if (state.filter.stores.isActive) {
            FilterSummaryPill(
                pluralStringResource(
                    MR.plurals.extension_filter_stores_count,
                    count = state.filter.stores.enabledStoreCount,
                    state.filter.stores.enabledStoreCount,
                ),
                onClick,
            )
        }
        FilterSummaryPill(
            pluralStringResource(
                MR.plurals.extension_filter_languages_count,
                count = state.filter.enabledLanguageCount,
                state.filter.enabledLanguageCount,
            ),
            onClick,
        )
    }
}
