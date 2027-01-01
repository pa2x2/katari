package eu.kanade.presentation.browse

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
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.ui.extension.ExtensionTrustDialog
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.missingextensions.ui.AskedUninstallsNotice
import app.katari.missingextensions.ui.MissingExtensionsNotice
import app.katari.missingextensions.ui.OtherDeviceExtensionsNotice
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.button.Button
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
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.refresh.PullRefresh
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.components.ContentTypeFilterSummary
import eu.kanade.presentation.browse.components.ExtensionInstallErrorDialog
import eu.kanade.presentation.browse.components.ExtensionItem
import eu.kanade.presentation.browse.components.ExtensionMenuItems
import eu.kanade.presentation.browse.components.ExtensionNotLoadedDialog
import eu.kanade.presentation.browse.components.ExtensionTorrentListingDialog
import eu.kanade.presentation.browse.components.ExtensionUnsupportedSdkListingDialog
import eu.kanade.presentation.browse.components.FilterSummaryPill
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionListState
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionUiModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ExtensionScreen(
    state: ExtensionListState,
    contentPadding: PaddingValues,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    onLongClickItem: (Extension) -> Unit,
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
            onLongClickItem = onLongClickItem,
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
    onLongClickItem: (Extension) -> Unit,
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
        enabled = !state.isLoading,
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
                    onLongClickItem = onLongClickItem,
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
    onLongClickItem: (Extension) -> Unit,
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
    val installPermissionMissing = systemPackages.isInstallPermissionMissing()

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
                        actions = if (header.textRes == MR.strings.ext_updates_pending) {
                            {
                                Button(
                                    label = stringResource(MR.strings.ext_update_all),
                                    onClick = onClickUpdateAll,
                                )
                            }
                        } else {
                            null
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
            ) { item ->
                ContextMenuBox(
                    menu = { close ->
                        ExtensionMenuItems(
                            extension = item.extension,
                            onInstall = {
                                close()
                                onInstallListing(it)
                            },
                            onOpenInfo = {
                                close()
                                openInfo(it)
                            },
                            onUninstall = {
                                close()
                                onLongClickItem(it)
                            },
                        )
                    },
                    enabled = item.installStep.isCompleted(),
                ) {
                    ExtensionItem(
                        item = item,
                        onClickItem = {
                            when (it) {
                                is Extension.Available -> onInstallListing(it)
                                is Extension.Installed -> openInfo(it)
                            }
                        },
                        onLongClickItem = onLongClickItem,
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
private fun ExtensionFilterSummary(state: ExtensionListState, onClick: () -> Unit) {
    ContentTypeFilterSummary(filter = state.filter.contentTypes, onClick = onClick) {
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
