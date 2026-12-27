package app.katari.entry.interactions.viewer.arrival

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.entry.interactions.runtime.usage.WaitsOnUser
import app.katari.presentation.kit.dialog.ConfirmDialog
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.fileSize
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Asks [question] while a chapter waits for its answer: whether to download it on a network that costs the person.
 * [title] asks it in the words of the viewer's type, and [onCancel] hears that they'd rather not.
 */
@Composable
fun ChapterDownloadDialog(question: ChapterDownloadQuestion, title: StringResource, onCancel: () -> Unit = {}) {
    val asked by question.asked.collectAsState()
    val request = asked ?: return
    WaitsOnUser()
    ConfirmDialog(
        title = stringResource(if (request.isWholeTitle) MR.strings.download_title_question else title),
        text = stringResource(MR.strings.chapter_download_explanation, request.name, fileSize(request.size)),
        confirmLabel = stringResource(MR.strings.action_download),
        onConfirm = { question.answer(true) },
        onDismissRequest = {
            question.answer(false)
            onCancel()
        },
    )
}
