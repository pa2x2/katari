package app.katari.sync.ui.localsource

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CloudDone
import app.katari.icons.materialsymbols.rounded.CloudDownload
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.Lock
import app.katari.presentation.kit.navigation.AppBar
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What the menu of a title of the local source offers while it syncs; each is null where it isn't to be chosen. */
class LocalTitleMenu(
    private val serverChoice: TitleServerChoice?,
    private val filesKept: TitleFilesKept?,
    /** Asks first. */
    private val onDeleteFromServer: (() -> Unit)?,
) {
    @Composable
    fun actions(group: Int): List<AppBar.OverflowAction> = buildList {
        if (serverChoice != null) {
            add(
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.sync_local_title_keep_on_server),
                    onClick = serverChoice.onKeepOnServer,
                    icon = MaterialSymbols.Rounded.CloudDone,
                    group = group,
                    selected = serverChoice.keepsOnServer,
                ),
            )
            add(
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.sync_local_title_keep_here),
                    onClick = serverChoice.onKeepHere,
                    icon = MaterialSymbols.Rounded.Lock,
                    group = group,
                    selected = !serverChoice.keepsOnServer,
                ),
            )
        }
        if (filesKept != null) {
            add(
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.sync_local_title_keep_files),
                    onClick = { filesKept.onChange(!filesKept.keepsFiles) },
                    icon = MaterialSymbols.Rounded.CloudDownload,
                    group = group,
                    selected = filesKept.keepsFiles,
                ),
            )
        }
        if (onDeleteFromServer != null) {
            add(
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.sync_local_title_delete),
                    onClick = onDeleteFromServer,
                    icon = MaterialSymbols.Rounded.Delete,
                    group = group,
                ),
            )
        }
    }
}

/** For the entry [entryId]. [onGone] runs once the person deleted its title from the server and none of it stays here. */
@Composable
fun rememberLocalTitleMenu(entryId: Long, onGone: () -> Unit) = LocalTitleMenu(
    serverChoice = rememberTitleServerChoice(entryId),
    filesKept = rememberTitleFilesKept(entryId),
    onDeleteFromServer = rememberTitleDeletion(entryId, onGone),
)
