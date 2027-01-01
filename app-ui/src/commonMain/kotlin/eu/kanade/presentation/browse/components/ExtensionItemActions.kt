package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.OpenInBrowser
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.rounded.VerifiedUser
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.ui.browse.extension.supportedEntryTypesForDisplay
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun ExtensionItemActions(
    extension: Extension,
    installStep: InstallStep,
    modifier: Modifier = Modifier,
    /** Without them their room stays empty, so the row's texts don't move. */
    buttons: Boolean = true,
    onClickItemCancel: (Extension) -> Unit = {},
    onClickItemShowPrompt: (Extension) -> Unit = {},
    onClickItemError: (InstallStep.Error) -> Unit = {},
    onClickItemAction: (Extension) -> Unit = {},
    onClickItemSecondaryAction: (Extension) -> Unit = {},
) {
    val isIdle = installStep.isCompleted()
    val graph = LocalAppUiGraph.current
    val catalogue = remember { graph.entryCatalogueFeature }
    val compatibility = remember { graph.extensionCompatibility }
    val webViewAvailable = remember { graph.webViewDestination.isAvailable }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceEntryTypeIndicators(extension.supportedEntryTypesForDisplay(catalogue))
        Row(
            modifier = if (buttons) Modifier else Modifier.keepsRoom(),
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                !isIdle -> {
                    if (installStep == InstallStep.AwaitingConfirmation) {
                        InstallPromptButton(onClick = { onClickItemShowPrompt(extension) })
                    }
                    IconButton(
                        icon = MaterialSymbols.Rounded.Close,
                        contentDescription = stringResource(MR.strings.action_cancel),
                        onClick = { onClickItemCancel(extension) },
                    )
                }
                installStep is InstallStep.Error -> {
                    IconButton(
                        icon = MaterialSymbols.Rounded.Info,
                        contentDescription = stringResource(MR.strings.ext_install_error_details),
                        onClick = { onClickItemError(installStep) },
                    )
                    IconButton(
                        icon = MaterialSymbols.Rounded.Refresh,
                        contentDescription = stringResource(MR.strings.action_retry),
                        onClick = { onClickItemAction(extension) },
                    )
                }
                installStep == InstallStep.RequiresUserAction -> {
                    IconButton(
                        icon = MaterialSymbols.Rounded.Download,
                        contentDescription = stringResource(MR.strings.action_update),
                        onClick = { onClickItemAction(extension) },
                    )
                }
                installStep == InstallStep.Idle -> {
                    when (extension) {
                        is Extension.Loaded -> {
                            IconButton(
                                icon = MaterialSymbols.Rounded.Settings,
                                contentDescription = stringResource(MR.strings.label_settings),
                                onClick = { onClickItemSecondaryAction(extension) },
                            )

                            if (extension.hasUpdate) {
                                IconButton(
                                    icon = MaterialSymbols.Rounded.Download,
                                    contentDescription = stringResource(MR.strings.action_update),
                                    onClick = { onClickItemAction(extension) },
                                )
                            }
                        }
                        is Extension.NotLoaded -> {
                            val isUntrusted = extension.reason is Extension.NotLoaded.Reason.Untrusted
                            IconButton(
                                icon = if (isUntrusted) {
                                    MaterialSymbols.Rounded.VerifiedUser
                                } else {
                                    MaterialSymbols.Rounded.Info
                                },
                                contentDescription = if (isUntrusted) {
                                    stringResource(MR.strings.ext_trust)
                                } else {
                                    stringResource(MR.strings.ext_not_loaded_details)
                                },
                                onClick = { onClickItemSecondaryAction(extension) },
                            )

                            if (extension.hasUpdate) {
                                IconButton(
                                    icon = MaterialSymbols.Rounded.Download,
                                    contentDescription = stringResource(MR.strings.action_update),
                                    onClick = { onClickItemAction(extension) },
                                )
                            }
                        }
                        is Extension.Available -> if (!compatibility.isInstallable(extension)) {
                            IconButton(
                                icon = MaterialSymbols.Rounded.Info,
                                contentDescription = stringResource(MR.strings.ext_unsupported_details),
                                onClick = { onClickItemAction(extension) },
                            )
                        } else {
                            if (extension.sources.isNotEmpty() && webViewAvailable) {
                                IconButton(
                                    icon = MaterialSymbols.Rounded.OpenInBrowser,
                                    contentDescription = stringResource(MR.strings.action_open_in_web_view),
                                    onClick = { onClickItemSecondaryAction(extension) },
                                )
                            }

                            IconButton(
                                icon = MaterialSymbols.Rounded.Download,
                                contentDescription = stringResource(MR.strings.action_install),
                                onClick = { onClickItemAction(extension) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Measures the content without placing it, so it takes its room but can't be seen, pressed or read out. */
private fun Modifier.keepsRoom(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {}
}
