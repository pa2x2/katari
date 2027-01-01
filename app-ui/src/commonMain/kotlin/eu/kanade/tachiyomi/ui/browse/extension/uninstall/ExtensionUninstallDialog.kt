package eu.kanade.tachiyomi.ui.browse.extension.uninstall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.theme.KatariTheme
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.browse.migration.entry.MigrateEntriesScreen
import eu.kanade.tachiyomi.ui.main.destination.openBrowse
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** Asks [question]; the titles of a single extension can be migrated to another source instead. */
@Composable
internal fun ExtensionUninstallDialog(
    question: UninstallQuestion,
    onUninstall: (everywhere: Boolean) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val navigator = LocalNavigator.currentOrThrow
    var everywhere by rememberSaveable { mutableStateOf(false) }
    val extensions = question.extensions
    val only = extensions.singleOrNull()
    val details: List<@Composable () -> Unit> = buildList {
        if (only == null) add { Text(extensions.map { it.name }.joinToNames()) }
        if (question.titleCount > 0) {
            add {
                Text(
                    pluralStringResource(
                        if (only != null) {
                            MR.plurals.extension_uninstall_titles
                        } else {
                            MR.plurals.extensions_uninstall_titles
                        },
                        question.titleCount,
                        question.titleCount,
                    ),
                )
            }
        }
        if (question.otherDevices.isNotEmpty()) {
            add {
                CheckRow(
                    title = stringResource(MR.strings.ext_remove_other_devices),
                    checked = everywhere,
                    onCheckedChange = { everywhere = it },
                    subtitle = question.otherDevices.joinToNames(),
                )
            }
        }
    }
    Dialog(
        onDismissRequest = onDismissRequest,
        title = only?.let { stringResource(MR.strings.extension_uninstall_title, it.name) }
            ?: pluralStringResource(MR.plurals.extensions_uninstall_title, extensions.size, extensions.size),
        icon = MaterialSymbols.Rounded.Delete,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_uninstall),
            onClick = { onUninstall(everywhere) },
            destructive = true,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        neutral = DialogAction(
            label = stringResource(MR.strings.extension_migrate_titles),
            onClick = {
                onDismissRequest()
                navigator.openMigration(question.migratableSources)
            },
        ).takeIf { question.migratableSources.isNotEmpty() },
        content = if (details.isEmpty()) {
            null
        } else {
            {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
                ) {
                    details.forEach { it() }
                }
            }
        },
    )
}

/** The titles of one source to pick from, or the list of sources where the extension has titles from several. */
private fun Navigator.openMigration(sources: List<Long>) {
    val source = sources.singleOrNull()
    if (source != null) {
        push(MigrateEntriesScreen(source))
    } else {
        openBrowse(BrowseTab.Page.Migration)
    }
}
