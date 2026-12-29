package app.katari.backup.googledrive.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import app.katari.codesignin.SignInCode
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
import eu.kanade.presentation.util.rememberCurrentTime
import eu.kanade.presentation.util.toCountdownString
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * The code to enter on Google's page (D007): copied as it appears, with Google's page a press away and the time the
 * code has left. A computer also shows a QR code that opens the page on a phone, and a TV shows only that.
 */
@Composable
internal fun SignInCodeDialog(code: SignInCode, onDismissRequest: () -> Unit) {
    val clipboard = LocalAppUiGraph.current.textClipboard
    val uriHandler = LocalUriHandler.current
    val codeLabel = stringResource(MR.strings.google_drive_code_title)
    val copy = { clipboard.copy(codeLabel, code.userCode) }
    val opening = signInPageOpening()
    val opensHere = opening != SignInPageOpening.Phone
    LaunchedEffect(code) { if (opensHere) copy() }
    val now = rememberCurrentTime(
        every = 1.seconds,
        since = Instant.fromEpochMilliseconds(code.expiresAt),
    ).toEpochMilliseconds()
    val page = code.pageUrl.substringAfter("://").removePrefix("www.")

    Dialog(
        onDismissRequest = onDismissRequest,
        title = codeLabel,
        confirm = DialogAction(stringResource(MR.strings.action_open_named, page), {
            uriHandler.openUri(code.pageUrl)
        }).takeIf { opensHere },
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        neutral = DialogAction(stringResource(MR.strings.google_drive_copy_code), copy).takeIf { opensHere },
    ) {
        if (opening != SignInPageOpening.Here) {
            FigureWithText(
                figure = {
                    QrCode(
                        text = code.pageUrl,
                        contentDescription = stringResource(MR.strings.google_drive_qr_description),
                    )
                },
            ) {
                CodeWords(code, now, entersHere = opensHere)
                Text(
                    text = stringResource(
                        if (opensHere) MR.strings.google_drive_qr_note else MR.strings.google_drive_qr_only_note,
                        page,
                    ),
                    role = TextRole.Supporting,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
            ) {
                CodeWords(code, now, entersHere = true)
            }
        }
    }
}

/** The code, how long it still works and, where it is entered on this device, that it was copied and what to do. */
@Composable
private fun ColumnScope.CodeWords(code: SignInCode, now: Long, entersHere: Boolean) {
    Text(code.userCode, role = TextRole.TypedCode, textAlign = TextAlign.Center)
    if (entersHere) {
        Text(
            stringResource(MR.strings.google_drive_code_copied),
            tone = ContentTone.Success,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(MR.strings.google_drive_code_instructions),
            role = TextRole.Supporting,
            textAlign = TextAlign.Center,
        )
    }
    LoadingIndicator()
    Text(
        stringResource(MR.strings.google_drive_waiting, (code.expiresAt - now).milliseconds.toCountdownString()),
        role = TextRole.Supporting,
        textAlign = TextAlign.Center,
    )
}
