package app.katari.appupdate.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.OpenInNew
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.DialogScrollEdges
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.mascot.PonFace
import app.katari.presentation.kit.progress.WavyProgressIndicator
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.surface.Card
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The frame both update sheets share: title and a one-line summary, then a page that scrolls inside the capped sheet
 * with the [warnings] to read before updating and what the update brings as [UpdateNotesSection]s, then where the
 * download or install stands, then [actions]. Swiping it away is "Not now".
 */
@Composable
fun UpdateSheetFrame(
    title: String,
    summary: String,
    detail: UpdateSheetDetail?,
    onOpenReleasePage: (() -> Unit)?,
    onDismiss: () -> Unit,
    actions: @Composable () -> Unit,
    notes: (@Composable ColumnScope.() -> Unit)?,
    warnings: List<String> = emptyList(),
) {
    Sheet(onDismissRequest = onDismiss, capHeight = true) {
        Column {
            SheetHeader(
                title = title,
                subtitle = summary,
                mascot = PonFace.Hello,
                actions = if (onOpenReleasePage != null) {
                    {
                        IconButton(
                            icon = MaterialSymbols.AutoMirroredRounded.OpenInNew,
                            contentDescription = stringResource(MR.strings.update_check_open),
                            onClick = onOpenReleasePage,
                        )
                    }
                } else {
                    null
                },
            )
            val scroll = rememberScrollState()
            DialogScrollEdges(scroll, Modifier.weight(1f, fill = false)) {
                Column(Modifier.verticalScroll(scroll).padding(bottom = KatariTheme.spacing.m)) {
                    Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                        warnings.forEach { NoticeCard(text = it, tone = NoticeTone.Warning) }
                    }
                    notes?.invoke(this)
                }
            }
            if (detail != null) {
                Detail(
                    detail = detail,
                    modifier = Modifier.padding(
                        start = KatariTheme.spacing.rowInset,
                        end = KatariTheme.spacing.rowInset,
                        top = KatariTheme.spacing.m,
                    ),
                )
            }
            actions()
        }
    }
}

/**
 * One part of what an update brings on a card of its own, such as its fixes, headed by [title] with how many changes it
 * holds as [count]. [highlighted] sets the part to read first apart from the others. [footer] is a button at the card's
 * end, lined up with the text above it.
 */
@Composable
fun UpdateNotesSection(
    title: String?,
    modifier: Modifier = Modifier,
    count: Int? = null,
    highlighted: Boolean = false,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = KatariTheme.spacing
    Column(modifier) {
        if (title != null) {
            RowGroupHeader(
                text = title,
                actions = count?.let {
                    { Text(text = it.toString(), role = TextRole.Label, tone = ContentTone.Secondary) }
                },
            )
        } else {
            RowGroupGap()
        }
        Card(
            modifier = Modifier.padding(horizontal = spacing.m).fillMaxWidth(),
            container = if (highlighted) SurfaceContainer.SecondaryContainer else null,
        ) {
            Column(
                modifier = Modifier.padding(
                    start = spacing.l,
                    end = spacing.l,
                    top = spacing.l,
                    bottom = if (footer == null) spacing.l else KatariTheme.sizes.none,
                ),
                content = content,
            )
            // A text button's label starts inside its own padding
            footer?.let { Box(Modifier.padding(horizontal = spacing.xs)) { it() } }
        }
    }
}

/** Where a download or install stands, under the notes. */
sealed interface UpdateSheetDetail {
    /** [fraction] is 0–1, or null while it is unknown; [text] says what is under way, and [note] what goes with it. */
    data class Progress(val fraction: Float?, val text: String, val note: String? = null) : UpdateSheetDetail
    data class Note(val text: String) : UpdateSheetDetail
    data class Error(val text: String) : UpdateSheetDetail
}

@Composable
private fun Detail(detail: UpdateSheetDetail, modifier: Modifier = Modifier) {
    when (detail) {
        is UpdateSheetDetail.Progress -> Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        ) {
            WavyProgressIndicator(
                progress = detail.fraction?.let { fraction -> { fraction } },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(text = detail.text, role = TextRole.Body, tone = ContentTone.Secondary)
            detail.note?.let { Text(text = it, role = TextRole.Body, tone = ContentTone.Secondary) }
        }
        is UpdateSheetDetail.Note -> Text(
            text = detail.text,
            modifier = modifier,
            role = TextRole.Body,
            tone = ContentTone.Secondary,
        )
        is UpdateSheetDetail.Error -> Text(
            text = detail.text,
            modifier = modifier,
            role = TextRole.Body,
            tone = ContentTone.Error,
        )
    }
}
