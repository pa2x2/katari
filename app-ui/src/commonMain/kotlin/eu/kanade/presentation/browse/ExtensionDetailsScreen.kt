package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.core.platform.currentPlatformContext
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Cookie
import app.katari.icons.materialsymbols.rounded.DeleteSweep
import app.katari.icons.materialsymbols.rounded.DoneAll
import app.katari.icons.materialsymbols.rounded.RemoveDone
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.browse.components.ContentWarningDialog
import eu.kanade.presentation.browse.components.ExtensionDetailsHeader
import eu.kanade.presentation.browse.components.ExtensionSourceConflictRow
import eu.kanade.presentation.browse.components.ExtensionSourceRow
import eu.kanade.presentation.browse.components.ExtensionUsageCard
import eu.kanade.presentation.browse.components.label
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstalledForm
import eu.kanade.tachiyomi.ui.browse.extension.details.ExtensionDetailsSourceUiModel
import eu.kanade.tachiyomi.ui.browse.extension.details.ExtensionDetailsState
import eu.kanade.tachiyomi.ui.browse.extension.details.ExtensionUsageUiModel
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ExtensionDetailsScreen(
    navigateUp: () -> Unit,
    state: ExtensionDetailsState.Success,
    onClickSourcePreferences: (sourceId: Long) -> Unit,
    onClickEnableAll: () -> Unit,
    onClickDisableAll: () -> Unit,
    onClickClearCookies: () -> Unit,
    onClickClearData: () -> Unit,
    onClickUninstall: () -> Unit,
    onShowTitles: (librarySearch: String) -> Unit,
    onOpenSource: (sourceId: Long) -> Unit,
    onToggleSource: (sourceId: Long) -> Unit,
    onClickUseForSource: (sourceKey: Long) -> Unit,
    onClickIncognito: (Boolean) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    var showClearData by remember { mutableStateOf(false) }

    if (showClearData) {
        ClearDataDialog(
            extension = state.extension,
            profileName = state.profileName,
            onConfirm = onClickClearData,
            onDismissRequest = { showClearData = false },
        )
    }

    Scaffold(
        topBar = {
            AppBar(
                title = stringResource(MR.strings.label_extension_info),
                navigateUp = navigateUp,
                actions = {
                    AppBarActions(
                        actions = listOf(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_enable_all),
                                onClick = onClickEnableAll,
                                icon = MaterialSymbols.Rounded.DoneAll,
                            ),
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_disable_all),
                                onClick = onClickDisableAll,
                                icon = MaterialSymbols.Rounded.RemoveDone,
                            ),
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.pref_clear_cookies),
                                onClick = onClickClearCookies,
                                icon = MaterialSymbols.Rounded.Cookie,
                                group = 1,
                            ),
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_clear_data),
                                onClick = { showClearData = true },
                                icon = MaterialSymbols.Rounded.DeleteSweep,
                                group = 1,
                            ),
                        ),
                    )
                },
            )
        },
    ) { paddingValues ->
        ExtensionDetails(
            contentPadding = paddingValues,
            extension = state.extension,
            website = state.website,
            onClickStore = state.extension.store
                ?.contact
                ?.website
                ?.takeIf { it.isNotBlank() }
                ?.let { website -> { uriHandler.openUri(website) } },
            sources = state.sources,
            usage = state.usage,
            incognitoMode = state.isIncognito,
            onClickSourcePreferences = onClickSourcePreferences,
            onClickUninstall = onClickUninstall,
            onShowTitles = onShowTitles,
            onOpenSource = onOpenSource,
            onToggleSource = onToggleSource,
            onClickUseForSource = onClickUseForSource,
            onClickIncognito = onClickIncognito,
        )
    }
}

@Composable
private fun ClearDataDialog(
    extension: Extension.Loaded,
    profileName: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val text = stringResource(MR.strings.extension_clear_data_text, profileName)
    ConfirmDialog(
        title = stringResource(MR.strings.extension_clear_data_title, extension.name),
        // A file extension's sources are made anew from their settings; an apk's keep what they copied when loaded
        text = if (extension.form is InstalledForm.Package) {
            text + "\n\n" + stringResource(MR.strings.extension_clear_data_restart)
        } else {
            text
        },
        confirmLabel = stringResource(MR.strings.action_clear_data),
        onConfirm = {
            onDismissRequest()
            onConfirm()
        },
        onDismissRequest = onDismissRequest,
        destructive = true,
        icon = MaterialSymbols.Rounded.DeleteSweep,
    )
}

@Composable
private fun ExtensionDetails(
    contentPadding: PaddingValues,
    extension: Extension.Loaded,
    website: String?,
    onClickStore: (() -> Unit)?,
    sources: ImmutableList<ExtensionDetailsSourceUiModel>,
    usage: ExtensionUsageUiModel,
    incognitoMode: Boolean,
    onClickSourcePreferences: (sourceId: Long) -> Unit,
    onClickUninstall: () -> Unit,
    onShowTitles: (librarySearch: String) -> Unit,
    onOpenSource: (sourceId: Long) -> Unit,
    onToggleSource: (sourceId: Long) -> Unit,
    onClickUseForSource: (sourceKey: Long) -> Unit,
    onClickIncognito: (Boolean) -> Unit,
) {
    val context = currentPlatformContext()
    val graph = LocalAppUiGraph.current
    val systemPackages = remember { graph.extensionSystemPackages }
    val linkOpener = remember { graph.linkOpener }
    var showContentWarning by remember { mutableStateOf(false) }
    val contentWarning = extension.contentWarning.label

    RowList(
        contentPadding = contentPadding,
    ) {
        if (extension.isObsolete) {
            item {
                NoticeCard(
                    text = stringResource(MR.strings.obsolete_extension_message),
                    tone = NoticeTone.Warning,
                    modifier = Modifier.padding(bottom = KatariTheme.spacing.m),
                )
            }
        }

        item {
            ExtensionDetailsHeader(
                extension = extension,
                extIncognitoMode = incognitoMode,
                onClickUninstall = onClickUninstall,
                onClickAppInfo = systemPackages?.takeIf { it.hasAppInfo(extension) }
                    ?.let { packages -> { packages.openAppInfo(context, extension) } },
                onClickWebsite = website?.let { url -> { linkOpener.open(context, url) } },
                onClickStore = onClickStore,
                onClickContentWarning = {
                    showContentWarning = true
                },
                onExtIncognitoChange = onClickIncognito,
                usage = { ExtensionUsageCard(usage = usage, onShowTitles = onShowTitles) },
            )
        }

        if (sources.isNotEmpty()) {
            item(key = "sources-header") {
                RowGroupHeader(stringResource(MR.strings.label_sources))
            }
        }
        rowGroupItems(items = sources, key = { source -> source.id }) { source ->
            ExtensionSourceRow(
                source = source,
                onClickSourcePreferences = onClickSourcePreferences,
                onOpenSource = onOpenSource,
                onToggleSource = onToggleSource,
            )
        }

        if (extension.sourceConflicts.isNotEmpty()) {
            item(key = "source-conflicts-header") {
                RowGroupHeader(stringResource(MR.strings.ext_provided_by_other_extensions))
            }
        }
        rowGroupItems(items = extension.sourceConflicts) { conflict ->
            ExtensionSourceConflictRow(conflict = conflict, onClickUseForSource = onClickUseForSource)
        }
    }
    if (showContentWarning && contentWarning != null) {
        ContentWarningDialog(
            label = contentWarning,
            onDismissRequest = { showContentWarning = false },
        )
    }
}
