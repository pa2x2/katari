package app.katari.entry.interactions.book.document.reader

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.book.document.resource.PendingBookRemoteResourceConsent
import app.katari.entry.interactions.book.preparation.BookRemoteResourceRequest
import app.katari.entry.interactions.book.preparation.BookRemoteResourceType
import app.katari.entry.interactions.runtime.usage.WaitsOnUser
import app.katari.presentation.kit.dialog.ConfirmDialog
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun BookDocumentExternalLinkDialog(
    host: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmDialog(
        title = stringResource(MR.strings.book_document_external_link_title),
        text = stringResource(MR.strings.book_document_external_link_message, host),
        confirmLabel = stringResource(MR.strings.book_document_external_link_open),
        onConfirm = onOpen,
        onDismissRequest = onDismiss,
        dismissLabel = stringResource(MR.strings.action_cancel),
    )
}

@Composable
internal fun BookRemoteResourceConsentDialog(
    pending: PendingBookRemoteResourceConsent,
    onAllow: () -> Unit,
    onBlock: () -> Unit,
) {
    WaitsOnUser()
    val imageLabel = stringResource(MR.strings.book_remote_resource_images)
    val fontLabel = stringResource(MR.strings.book_remote_resource_fonts)
    ConfirmDialog(
        title = stringResource(MR.strings.book_remote_resources_title),
        text = pending.requests
            .sortedWith(compareBy(BookRemoteResourceRequest::origin, BookRemoteResourceRequest::type))
            .joinToString("\n") { request ->
                val type = when (request.type) {
                    BookRemoteResourceType.IMAGE -> imageLabel
                    BookRemoteResourceType.FONT -> fontLabel
                }
                "• " + listOf(request.origin, type).joinToLine(" — ")
            },
        confirmLabel = stringResource(MR.strings.action_allow),
        onConfirm = onAllow,
        onDismissRequest = onBlock,
        dismissLabel = stringResource(MR.strings.book_remote_resources_block),
    )
}
