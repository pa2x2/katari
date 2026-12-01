package app.katari.appupdate.ui

import androidx.compose.foundation.layout.Arrangement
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
import app.katari.presentation.kit.mascot.PonFace
import app.katari.presentation.kit.progress.LinearProgressIndicator
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.surface.Card
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The frame both update sheets share: title, a one-line summary, [warnings] to read before updating, what the update
 * brings in a card that scrolls inside the capped sheet, then where the download or install stands, then [actions].
 * Swiping it away is "Not now".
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
            Text(
                text = summary,
                modifier = Modifier.padding(horizontal = KatariTheme.spacing.rowInset),
                role = TextRole.Body,
                tone = ContentTone.Secondary,
            )
            warnings.forEach { warning ->
                NoticeCard(
                    text = warning,
                    tone = NoticeTone.Warning,
                    modifier = Modifier.padding(top = KatariTheme.spacing.m),
                )
            }
            if (notes != null) {
                // Inset like the notices above it, which keeps its text in line with the title's
                Card(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(
                            start = KatariTheme.spacing.m,
                            end = KatariTheme.spacing.m,
                            top = KatariTheme.spacing.m,
                        )
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(KatariTheme.spacing.m),
                        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
                        content = notes,
                    )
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

/** Where a download or install stands, under the notes. */
sealed interface UpdateSheetDetail {
    /** [fraction] is 0–1, or null while the size is unknown. */
    data class Progress(val fraction: Float?) : UpdateSheetDetail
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
            LinearProgressIndicator(
                progress = detail.fraction?.let { fraction -> { fraction } },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(text = downloadingText(detail.fraction), role = TextRole.Body, tone = ContentTone.Secondary)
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
