package app.katari.presentation.kit.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.min
import app.katari.presentation.kit.content.MouseSelectableText
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.focus.FocusArea
import app.katari.presentation.kit.focus.rememberFocusScroller
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.list.ChapterDetails
import app.katari.presentation.kit.list.ChapterLock
import app.katari.presentation.kit.list.ChapterPreview
import app.katari.presentation.kit.list.UNKNOWN_STILL_ASPECT_RATIO
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.currentWindowLayout
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.max

/**
 * What a source says about one chapter or episode, opened from its row's still or info button: the [preview], its
 * [title] and details line as in the row but with the name of its [language], the [counts] of its readers at the source,
 * the source's whole [note] and [summary], and [action], such as Play, at the bottom. A chapter with a [lock] says how
 * to unlock it, which [action] then helps with, such as by opening its page in the web view. The still goes across the
 * top, or beside the text in a sheet wide enough for two columns or in a short window, where under the still the text
 * would be pushed out of the sheet.
 *
 * The still shows whole, in its own shape, [previewAspectRatio]: as wide as its column, or a taller one centred at a
 * square's height, and never past half the window's height. A still of unknown shape fills a 16:9 frame.
 *
 * @param preview draws the still with the modifier it is given, which sizes and clips it.
 */
@Composable
fun ChapterSheet(
    title: String,
    onDismissRequest: () -> Unit,
    action: DialogAction,
    modifier: Modifier = Modifier,
    language: String? = null,
    kind: String? = null,
    date: String? = null,
    duration: String? = null,
    scanlator: String? = null,
    summary: String? = null,
    preview: (@Composable (Modifier) -> Unit)? = null,
    previewAspectRatio: Float? = null,
    lock: ChapterLock? = null,
    note: String? = null,
    counts: String? = null,
) {
    val spacing = KatariTheme.spacing
    Sheet(onDismissRequest = onDismissRequest, modifier = modifier) {
        val text = @Composable { textModifier: Modifier ->
            ChapterText(title, language, kind, date, duration, scanlator, summary, lock, note, counts, textModifier)
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            val scroll = rememberScrollState()
            FocusArea(Modifier.weight(1f, fill = false), rememberFocusScroller(scroll)) {
                Column(
                    modifier = Modifier
                        .verticalScroll(scroll)
                        .padding(start = spacing.rowInset, end = spacing.rowInset, top = spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(spacing.m),
                ) {
                    when {
                        preview == null -> text(Modifier)
                        LocalSheetColumns.current > 1 || currentWindowLayout().isShort -> Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.l),
                        ) {
                            SheetStill(preview, previewAspectRatio, Modifier.weight(1f))
                            text(Modifier.weight(1f))
                        }
                        else -> {
                            SheetStill(preview, previewAspectRatio, Modifier.fillMaxWidth())
                            text(Modifier)
                        }
                    }
                }
            }
            SheetActions(confirm = action)
        }
    }
}

@Composable
private fun SheetStill(
    preview: @Composable (Modifier) -> Unit,
    aspectRatio: Float?,
    modifier: Modifier,
) {
    val frame = aspectRatio ?: UNKNOWN_STILL_ASPECT_RATIO
    val windowHeight = currentWindowLayout().size.height
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        ChapterPreview(
            preview = preview,
            onClick = null,
            modifier = Modifier.height(min(maxWidth / max(frame, 1f), windowHeight * STILL_MAX_WINDOW_SHARE)),
            aspectRatio = aspectRatio,
            frameAspectRatio = frame,
        )
    }
}

/** How much of the window's height the still may take, so a tall still leaves room in the sheet for its text. */
private const val STILL_MAX_WINDOW_SHARE = 0.5f

/** The chapter's title, ending with the sheet's close button, over its details, counts, note, lock hint and summary. */
@Composable
private fun ChapterText(
    title: String,
    language: String?,
    kind: String?,
    date: String?,
    duration: String?,
    scanlator: String?,
    summary: String?,
    lock: ChapterLock?,
    note: String?,
    counts: String?,
    modifier: Modifier = Modifier,
) {
    val spacing = KatariTheme.spacing
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.m)) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, role = TextRole.SheetTitle, modifier = Modifier.weight(1f))
                SheetCloseButton()
            }
            ChapterDetails(
                read = false,
                languageName = language,
                kind = kind,
                date = date,
                duration = duration,
                progress = null,
                scanlator = scanlator,
                lock = lock,
            )
            if (counts != null) Text(counts, role = TextRole.Supporting, tone = ContentTone.Secondary)
            if (note != null) Text(note, role = TextRole.Supporting, tone = ContentTone.Secondary)
        }
        if (lock != null) Text(stringResource(MR.strings.chapter_locked_hint), role = TextRole.Body)
        if (summary != null) {
            MouseSelectableText { Text(summary, role = TextRole.Body, tone = ContentTone.Secondary) }
        }
    }
}
