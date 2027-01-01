package app.katari.entry.interactions.viewer.arrival

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.LoadingSubject
import app.katari.presentation.kit.feedback.ProblemAction
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.fileSize
import tachiyomi.presentation.core.i18n.shortFileSize
import tachiyomi.presentation.core.i18n.stringResource

/** What a reader shows while the first chapter it opens downloads; [onCancel] leaves the reader. */
@Composable
fun ChapterArrivalScreen(arrival: ChapterArrival, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    LoadingScreen(
        modifier = modifier,
        message = arrival.text(),
        progress = { arrival.progress.fraction },
        subject = { LoadingSubject(title = arrival.name, caption = null) },
        action = { Button(stringResource(MR.strings.action_cancel), onCancel, style = ButtonStyle.Text) },
    )
}

/** Such as "Downloading · 92 MB of 148 MB". */
@Composable
fun ChapterArrival.text(): String = stringResource(
    MR.strings.downloading_amount_of_total,
    shortFileSize(progress.receivedBytes),
    shortFileSize(progress.totalBytes),
)

/**
 * Offers the download of a chapter the reader came to and that needs the person's word, such as "Download · 12 MB", in
 * place of a retry, which would only need their word again.
 */
@Composable
fun chapterDownloadAction(request: ChapterDownloadRequest, onDownload: () -> Unit): ProblemAction = ProblemAction(
    label = joinToLine(stringResource(MR.strings.action_download), fileSize(request.size)),
    onClick = onDownload,
    icon = MaterialSymbols.Rounded.Download,
)
