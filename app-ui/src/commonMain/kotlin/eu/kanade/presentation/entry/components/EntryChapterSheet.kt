package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.sheet.ChapterSheet
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a source says about [item], opened from its row's still, with the action that opens it. A chapter locked at
 * [lockTime] can't be opened, so its action opens its page at the source instead, where it can be unlocked.
 */
@Composable
fun EntryChapterSheet(
    entry: Entry,
    item: EntryChapterList.Item,
    lockTime: Long,
    onDismissRequest: () -> Unit,
    onOpen: (() -> Unit)?,
    onOpenInWebView: (() -> Unit)?,
) {
    val presentation = item.entry.type.entryTypePresentation()
    val lock = entryChapterLock(item.chapter, lockTime)
    val open = if (lock != null) onOpenInWebView else onOpen
    ChapterSheet(
        title = entryChapterTitle(entry, item.chapter),
        onDismissRequest = onDismissRequest,
        action = DialogAction(
            label = stringResource(
                if (lock !=
                    null
                ) {
                    MR.strings.action_open_in_web_view
                } else {
                    presentation.openChildLabel
                },
            ),
            onClick = {
                onDismissRequest()
                open?.invoke()
            },
            enabled = open != null,
        ),
        kind = entryChapterKindLabel(item),
        date = entryChapterDate(item.chapter),
        scanlator = item.chapter.scanlator?.takeIf { it.isNotBlank() },
        summary = item.chapter.summary,
        preview = entryChapterPreview(item),
        previewAspectRatio = item.chapter.previewAspectRatio,
        lock = lock,
        note = item.chapter.note,
    )
}
