package app.katari.sync.ui.localsource

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CloudDone
import app.katari.icons.materialsymbols.rounded.CloudDownload
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.Lock
import app.katari.presentation.kit.navigation.AppBar
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What the menu of a title of the local source offers while it syncs. */
class LocalTitleMenu internal constructor(
    /** Null for an entry of another source. */
    private val options: LocalTitleOptions?,
    private val model: LocalTitleMenuViewModel,
    private val onAsk: (LocalTitleQuestion) -> Unit,
) {
    @Composable
    fun actions(group: Int): List<AppBar.OverflowAction> = buildList {
        val title = options?.title ?: return@buildList
        options.choice?.let { choice ->
            // One that is there already stays when its type is no longer sent
            val isKeptOnServer = choice.isSent || choice.isOnServer
            add(
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.sync_local_title_keep_on_server),
                    onClick = { model.keepOnServer(title) },
                    icon = MaterialSymbols.Rounded.CloudDone,
                    group = group,
                    selected = isKeptOnServer,
                ),
            )
            add(
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.sync_local_title_keep_here),
                    onClick = { if (choice.isOnServer) onAsk(LocalTitleQuestion.TAKE_OFF) else model.keepHere(title) },
                    icon = MaterialSymbols.Rounded.Lock,
                    group = group,
                    selected = !isKeptOnServer,
                ),
            )
        }
        options.keepsFiles?.let { keepsFiles ->
            add(
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.sync_local_title_keep_files),
                    onClick = { model.keepFiles(title, !keepsFiles) },
                    icon = MaterialSymbols.Rounded.CloudDownload,
                    group = group,
                    selected = keepsFiles,
                ),
            )
        }
        if (options.loss != null) {
            add(
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.sync_local_title_delete),
                    onClick = { onAsk(LocalTitleQuestion.DELETE) },
                    icon = MaterialSymbols.Rounded.Delete,
                    group = group,
                ),
            )
        }
    }
}

/** What is asked before a title leaves the server. */
internal enum class LocalTitleQuestion { TAKE_OFF, DELETE }

/** For the entry [entryId]. [onGone] runs once the person deleted its title from the server and none of it stays here. */
@Composable
fun rememberLocalTitleMenu(entryId: Long, onGone: () -> Unit): LocalTitleMenu {
    val model = assistedMetroViewModel<LocalTitleMenuViewModel, LocalTitleMenuViewModel.Factory>(
        key = "sync-title-menu-$entryId",
    ) { create(entryId) }
    val options by model.options.collectAsStateWithLifecycle()
    var question by rememberSaveable { mutableStateOf<LocalTitleQuestion?>(null) }
    options?.let { shown ->
        LocalTitleDialog(question, shown, model, onGone, onDismissRequest = { question = null })
    }
    return LocalTitleMenu(options, model, onAsk = { question = it })
}

@Composable
private fun LocalTitleDialog(
    question: LocalTitleQuestion?,
    options: LocalTitleOptions,
    model: LocalTitleMenuViewModel,
    onGone: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    when (question) {
        LocalTitleQuestion.TAKE_OFF -> TakeOffServerDialog(
            title = options.name,
            filesNotHere = options.choice?.filesNotHere ?: 0,
            onTakeOff = {
                onDismissRequest()
                model.keepHere(options.title)
            },
            onDismissRequest = onDismissRequest,
        )
        LocalTitleQuestion.DELETE -> options.loss?.let { loss ->
            DeleteFromServerDialog(
                title = options.name,
                loss = loss,
                onDelete = { ownFilesToo ->
                    onDismissRequest()
                    if (model.delete(options.title, ownFilesToo)) onGone()
                },
                onDismissRequest = onDismissRequest,
            )
        }
        null -> Unit
    }
}
