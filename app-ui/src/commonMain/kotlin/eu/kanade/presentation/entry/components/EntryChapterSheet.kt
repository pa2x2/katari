package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.sheet.ChapterSheet
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.util.compactCount
import eu.kanade.tachiyomi.source.entry.ChapterCounts
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a source says about [chapter] of [owner], with the action that opens it. A chapter locked at [lockTime] can't be
 * opened, so its action opens its page at the source instead, where it can be unlocked. Its title follows the display
 * mode of [entry], the one listing it, which for a merged entry isn't its [owner]. With [showLanguage], it names the
 * language the chapter is in.
 */
@Composable
fun EntryChapterSheet(
    entry: Entry,
    owner: Entry,
    chapter: EntryChapter,
    lockTime: Long,
    showLanguage: Boolean,
    /** Whether [chapter] is all there is of [entry], which then names it. */
    isSingleTitle: Boolean,
    onDismissRequest: () -> Unit,
    onOpen: (() -> Unit)?,
    onOpenInWebView: (() -> Unit)?,
) {
    val presentation = owner.type.entryTypePresentation()
    val lock = entryChapterLock(chapter, lockTime)
    val open = if (lock != null) onOpenInWebView else onOpen
    ChapterSheet(
        title = if (isSingleTitle) entry.displayTitle else entryChapterTitle(entry, chapter),
        onDismissRequest = onDismissRequest,
        action = DialogAction(
            label = stringResource(
                if (lock != null) MR.strings.action_open_in_web_view else presentation.openChildLabel,
            ),
            onClick = {
                onDismissRequest()
                open?.invoke()
            },
            enabled = open != null,
        ),
        language = chapter.language?.takeIf { showLanguage }
            ?.let { LocaleHelper.getSourceDisplayName(it, currentPlatformContext()) },
        kind = entryChapterKindLabel(owner.type, chapter),
        date = entryChapterDate(chapter),
        scanlator = chapter.scanlator?.takeIf { it.isNotBlank() },
        summary = chapter.summary,
        preview = chapterPreview(owner.source, chapter.previewUrl),
        previewAspectRatio = chapter.previewAspectRatio,
        lock = lock,
        note = chapter.note,
        counts = chapterCountsText(chapter.counts),
    )
}

@Composable
internal fun chapterCountsText(counts: ChapterCounts): String? = listOf(
    MR.plurals.view_count to counts.views,
    MR.plurals.like_count to counts.likes,
).mapNotNull { (text, count) ->
    count?.let { pluralStringResource(text, it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), compactCount(it)) }
}.joinToLine(" • ").ifEmpty { null }
