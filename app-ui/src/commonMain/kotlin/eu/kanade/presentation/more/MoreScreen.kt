package eu.kanade.presentation.more

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Help
import app.katari.icons.materialsymbols.automirroredrounded.Label
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.DownloadDone
import app.katari.icons.materialsymbols.rounded.Eyeglasses2
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.Keyboard
import app.katari.icons.materialsymbols.rounded.QueryStats
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.rounded.Storage
import app.katari.presentation.kit.content.NotificationBadge
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.profiles.ui.switcher.ActiveProfileCard
import app.katari.sync.ui.status.SyncRow
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import tachiyomi.core.common.Constants
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun MoreScreen(
    downloadQueueStateProvider: () -> DownloadQueueState,
    downloadedOnly: Boolean,
    onDownloadedOnlyChange: (Boolean) -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    onClickDownloadQueue: () -> Unit,
    onClickSync: () -> Unit,
    onClickCategories: () -> Unit,
    onClickStats: () -> Unit,
    hasNewRecap: Boolean,
    onClickDataAndStorage: () -> Unit,
    onClickSettings: () -> Unit,
    onClickAbout: () -> Unit,
    onClickKeyboardShortcuts: (() -> Unit)?,
) {
    val uriHandler = LocalUriHandler.current

    Scaffold { contentPadding ->
        RowList(contentPadding = contentPadding) {
            item {
                LogoHeader(
                    iconPadding = PaddingValues(top = KatariTheme.spacing.xxl, bottom = KatariTheme.spacing.m),
                    below = {
                        ActiveProfileCard(
                            modifier = Modifier.padding(
                                start = KatariTheme.spacing.m,
                                end = KatariTheme.spacing.m,
                                bottom = KatariTheme.spacing.m,
                            ),
                        )
                    },
                )
            }

            item {
                RowGroupItem(RowGroupPosition.First) {
                    SwitchPreferenceWidget(
                        title = stringResource(MR.strings.label_downloaded_only),
                        subtitle = stringResource(MR.strings.downloaded_only_summary),
                        icon = MaterialSymbols.Rounded.DownloadDone,
                        checked = downloadedOnly,
                        onCheckedChanged = onDownloadedOnlyChange,
                    )
                }
            }
            item {
                RowGroupItem(RowGroupPosition.Last) {
                    SwitchPreferenceWidget(
                        title = stringResource(MR.strings.pref_incognito_mode),
                        subtitle = stringResource(MR.strings.pref_incognito_mode_summary),
                        icon = MaterialSymbols.Rounded.Eyeglasses2,
                        checked = incognitoMode,
                        onCheckedChanged = onIncognitoModeChange,
                    )
                }
            }
            item { RowGroupGap() }

            item {
                RowGroupItem(RowGroupPosition.First) {
                    val downloadQueueState = downloadQueueStateProvider()
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.label_download_queue),
                        subtitle = when (downloadQueueState) {
                            DownloadQueueState.Stopped -> null
                            is DownloadQueueState.Paused -> {
                                val pending = downloadQueueState.pending
                                if (pending == 0) {
                                    stringResource(MR.strings.paused)
                                } else {
                                    "${stringResource(MR.strings.paused)} • ${
                                        pluralStringResource(
                                            MR.plurals.download_queue_summary,
                                            count = pending,
                                            pending,
                                        )
                                    }"
                                }
                            }
                            is DownloadQueueState.Downloading -> {
                                val pending = downloadQueueState.pending
                                pluralStringResource(MR.plurals.download_queue_summary, count = pending, pending)
                            }
                        },
                        icon = MaterialSymbols.Rounded.Download,
                        opensPage = true,
                        onPreferenceClick = onClickDownloadQueue,
                    )
                }
            }
            item {
                RowGroupItem(RowGroupPosition.Middle) {
                    SyncRow(onClick = onClickSync)
                }
            }
            item {
                RowGroupItem(RowGroupPosition.Middle) {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.categories),
                        icon = MaterialSymbols.AutoMirroredRounded.Label,
                        opensPage = true,
                        onPreferenceClick = onClickCategories,
                    )
                }
            }
            item {
                RowGroupItem(RowGroupPosition.Middle) {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.label_stats),
                        icon = MaterialSymbols.Rounded.QueryStats,
                        widget = if (hasNewRecap) {
                            {
                                val description = stringResource(MR.strings.statistics_recap_new)
                                NotificationBadge(
                                    modifier = Modifier.semantics { contentDescription = description },
                                )
                            }
                        } else {
                            null
                        },
                        opensPage = true,
                        onPreferenceClick = onClickStats,
                    )
                }
            }
            item {
                RowGroupItem(RowGroupPosition.Last) {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.label_data_storage),
                        icon = MaterialSymbols.Rounded.Storage,
                        opensPage = true,
                        onPreferenceClick = onClickDataAndStorage,
                    )
                }
            }
            item { RowGroupGap() }

            item {
                RowGroupItem(RowGroupPosition.First) {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.label_settings),
                        icon = MaterialSymbols.Rounded.Settings,
                        opensPage = true,
                        onPreferenceClick = onClickSettings,
                    )
                }
            }
            item {
                RowGroupItem(RowGroupPosition.Middle) {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.pref_category_about),
                        icon = MaterialSymbols.Rounded.Info,
                        opensPage = true,
                        onPreferenceClick = onClickAbout,
                    )
                }
            }
            if (onClickKeyboardShortcuts != null) {
                item {
                    RowGroupItem(RowGroupPosition.Middle) {
                        TextPreferenceWidget(
                            title = stringResource(MR.strings.keyboard_shortcuts),
                            icon = MaterialSymbols.Rounded.Keyboard,
                            onPreferenceClick = onClickKeyboardShortcuts,
                        )
                    }
                }
            }
            item {
                RowGroupItem(RowGroupPosition.Last) {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.label_help),
                        icon = MaterialSymbols.AutoMirroredRounded.Help,
                        onPreferenceClick = { uriHandler.openUri(Constants.URL_HELP) },
                    )
                }
            }
        }
    }
}
