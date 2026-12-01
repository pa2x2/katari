package app.katari.backup.googledrive.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import app.katari.codesignin.SignInCode
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.content.QrCode
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.layout.FigureWithText
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.util.toCountdownString
import kotlinx.coroutines.delay
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * The code to enter on Google's page (D007): copied as it appears, with Google's page a press away and the time the
 * code has left. A computer also shows a QR code that opens the page on a phone.
 */
@Composable
internal fun SignInCodeDialog(code: SignInCode, onDismissRequest: () -> Unit) {
    val clipboard = LocalAppUiGraph.current.textClipboard
    val uriHandler = LocalUriHandler.current
    val codeLabel = stringResource(MR.strings.google_drive_code_title)
    val copy = { clipboard.copy(codeLabel, code.userCode) }
    LaunchedEffect(code) { copy() }
    val now by produceState(Clock.System.now().toEpochMilliseconds()) {
        while (true) {
            delay(1.seconds)
            value = Clock.System.now().toEpochMilliseconds()
        }
    }
    val page = code.pageUrl.substringAfter("://").removePrefix("www.")

    Dialog(
        onDismissRequest = onDismissRequest,
        title = codeLabel,
        confirm = DialogAction(stringResource(MR.strings.google_drive_open_page, page), {
            uriHandler.openUri(code.pageUrl)
        }),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        neutral = DialogAction(stringResource(MR.strings.google_drive_copy_code), copy),
    ) {
        val qrNote = platformPresentation.signInPageQrNote
        if (qrNote != null) {
            FigureWithText(
                figure = {
                    QrCode(
                        text = code.pageUrl,
                        contentDescription = stringResource(MR.strings.google_drive_qr_description),
                    )
                },
            ) {
                CodeWords(code, now)
                Text(stringResource(qrNote, page), role = TextRole.Supporting, textAlign = TextAlign.Center)
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
            ) {
                CodeWords(code, now)
            }
        }
    }
}

/** The code, that it was copied, what to do with it, and how long it still works. */
@Composable
private fun ColumnScope.CodeWords(code: SignInCode, now: Long) {
    Text(code.userCode, role = TextRole.TypedCode, textAlign = TextAlign.Center)
    Text(stringResource(MR.strings.google_drive_code_copied), tone = ContentTone.Success, textAlign = TextAlign.Center)
    Text(
        stringResource(MR.strings.google_drive_code_instructions),
        role = TextRole.Supporting,
        textAlign = TextAlign.Center,
    )
    LoadingIndicator()
    Text(
        stringResource(MR.strings.google_drive_waiting, (code.expiresAt - now).milliseconds.toCountdownString()),
        role = TextRole.Supporting,
        textAlign = TextAlign.Center,
    )
}
