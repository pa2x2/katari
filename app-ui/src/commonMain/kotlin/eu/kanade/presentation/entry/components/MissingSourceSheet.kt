package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.core.platform.currentPlatformContext
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Add
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.SwapHoriz
import app.katari.icons.materialsymbols.rounded.VerifiedUser
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.browse.components.description
import eu.kanade.tachiyomi.extension.missing.MissingSourceCause
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.connectionProblemMessage
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What an entry offers when its source is missing: trusting its installed extension or installing one from a store that
 * lists it, or migrating to another source. It says why an installed one doesn't run, and without a listing to add a
 * store that lists it.
 */
@Composable
internal fun MissingSourceSheet(
    sourceName: String,
    cause: MissingSourceCause,
    listing: Extension.Available?,
    installStep: InstallStep,
    onInstall: (Extension.Available) -> Unit,
    onTrust: () -> Unit,
    onAddStore: () -> Unit,
    onMigrate: (() -> Unit)?,
    onDismissRequest: () -> Unit,
) {
    Sheet(onDismissRequest = onDismissRequest) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = KatariTheme.spacing.l)) {
            SheetHeader(title = missingSourceTitle(cause, sourceName))
            RowGroupNote(text = missingSourceNote(cause, isListed = listing != null))
            (installStep as? InstallStep.Error)?.let {
                val failed = stringResource(MR.strings.ext_install_error)
                val context = currentPlatformContext()
                RowGroupNote(
                    text = it.connection?.let { problem ->
                        stringResource(MR.strings.name_value, failed, context.connectionProblemMessage(problem))
                    } ?: failed,
                    tone = ContentTone.Error,
                )
            }
            RowGroup(
                rows = listOfNotNull(
                    (cause as? MissingSourceCause.NotLoaded)?.takeIf { it.isUntrusted }?.let {
                        {
                            SettingsRow(
                                title = stringResource(MR.strings.action_trust_extension),
                                subtitle = joinToLine(it.extension.name, it.extension.versionName),
                                icon = MaterialSymbols.Rounded.VerifiedUser,
                                onClick = onTrust,
                            )
                        }
                    },
                    listing?.let {
                        {
                            SettingsRow(
                                title = stringResource(MR.strings.missing_source_install, it.name),
                                subtitle = if (installStep.isCompleted()) {
                                    stringResource(
                                        MR.strings.missing_source_install_from,
                                        it.store.name,
                                        it.versionName,
                                    )
                                } else {
                                    stringResource(MR.strings.ext_installing)
                                },
                                icon = MaterialSymbols.Rounded.Download,
                                enabled = installStep.isCompleted(),
                                onClick = { onInstall(it) },
                            )
                        }
                    },
                    if (cause is MissingSourceCause.NotInstalled && listing == null) {
                        {
                            SettingsRow(
                                title = stringResource(MR.strings.missing_source_add_store),
                                icon = MaterialSymbols.Rounded.Add,
                                opensPage = true,
                                onClick = {
                                    onDismissRequest()
                                    onAddStore()
                                },
                            )
                        }
                    } else {
                        null
                    },
                    onMigrate?.let {
                        {
                            SettingsRow(
                                title = stringResource(MR.strings.missing_source_migrate),
                                icon = MaterialSymbols.Rounded.SwapHoriz,
                                onClick = {
                                    onDismissRequest()
                                    it()
                                },
                            )
                        }
                    },
                ),
            )
        }
    }
}

@Composable
private fun missingSourceTitle(cause: MissingSourceCause, sourceName: String): String = when (cause) {
    MissingSourceCause.NotInstalled -> stringResource(MR.strings.name_not_installed, sourceName)
    is MissingSourceCause.NotLoaded -> stringResource(
        if (cause.isUntrusted) {
            MR.strings.missing_source_untrusted_title
        } else {
            MR.strings.missing_source_not_loaded_title
        },
        sourceName,
    )
}

@Composable
private fun missingSourceNote(cause: MissingSourceCause, isListed: Boolean): String = when (cause) {
    MissingSourceCause.NotInstalled -> stringResource(
        if (isListed) MR.strings.missing_source_listed else MR.strings.missing_source_unlisted,
    )
    is MissingSourceCause.NotLoaded -> if (cause.isUntrusted) {
        stringResource(MR.strings.missing_source_untrusted)
    } else {
        val compatibility = LocalAppUiGraph.current.extensionCompatibility
        val sdk = remember(cause.extension) { compatibility.unsupportedSdk(cause.extension) }
        cause.extension.reason.description(cause.extension.name, sdk)
    }
}
