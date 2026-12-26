package app.katari.sync.ui.signin

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.theme.ContentTone
import app.katari.sync.client.account.JoinResult
import app.katari.sync.client.account.ServerCheck
import app.katari.sync.client.server.Refusal
import app.katari.sync.client.server.shownAddress
import app.katari.sync.protocol.version.ProtocolCompatibility
import app.katari.sync.ui.guide.ServerFix
import app.katari.sync.ui.guide.ServerFixAction
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.ceil

/**
 * How a device was joining an account, which decides how a refusal of what it sent is worded. [CODE] is a typed or
 * scanned code looked up before anyone knows whether it is a link code or an invite.
 */
enum class JoinPath { PASSWORD, CODE, LINK_CODE, INVITE, RESET_CODE }

/**
 * Why joining failed, in words (D027, D031, D061); null for a result that isn't a failure. Every refusal says why,
 * since the server tells nothing more than its error code and the person has to know what to change.
 */
@Composable
fun joinProblemText(result: JoinResult, path: JoinPath): String? = when (result) {
    is JoinResult.Joined -> null
    is JoinResult.ServerNotReady -> serverCheckProblemText(result.check)
    JoinResult.Unreachable -> stringResource(MR.strings.sync_join_unreachable)
    JoinResult.NoSecretStore -> stringResource(MR.strings.sync_no_keyring)
    is JoinResult.Refused -> when (val reason = result.reason) {
        Refusal.NotAccepted, Refusal.TokenNotAccepted -> stringResource(
            when (path) {
                JoinPath.PASSWORD -> MR.strings.sync_refused_credentials
                JoinPath.CODE -> MR.strings.sync_refused_code
                JoinPath.LINK_CODE -> MR.strings.sync_refused_link_code
                JoinPath.INVITE -> MR.strings.sync_refused_invite
                JoinPath.RESET_CODE -> MR.strings.sync_refused_reset_code
            },
        )
        is Refusal.Throttled -> {
            val minutes = ceil(reason.retryAfter.inWholeSeconds / 60.0).toInt().coerceAtLeast(1)
            stringResource(
                MR.strings.sync_refused_throttled,
                pluralStringResource(MR.plurals.sync_minutes, minutes, minutes),
            )
        }
        Refusal.UsernameTaken -> stringResource(MR.strings.sync_refused_username_taken)
        Refusal.CredentialsBreakRules -> stringResource(MR.strings.sync_refused_credentials_rules)
        Refusal.AccountDisabled -> stringResource(MR.strings.sync_refused_account_disabled)
        is Refusal.Incompatible -> compatibilityText(reason.compatibility)
        Refusal.DeviceRemoved, Refusal.PositionExpired, Refusal.PositionUnknown, Refusal.FileTooLarge,
        Refusal.StorageFull,
        ->
            stringResource(MR.strings.sync_refused_other)
    }
}

/** What checking a server address found, in words; null when the server is ready and nothing needs saying. */
@Composable
fun serverCheckProblemText(check: ServerCheck): String? = when (check) {
    is ServerCheck.Ready -> null
    is ServerCheck.NeedsSetup -> stringResource(MR.strings.sync_server_needs_setup, check.webPage.shownAddress)
    is ServerCheck.Incompatible -> compatibilityText(check.compatibility)
    ServerCheck.Malformed -> stringResource(MR.strings.sync_server_malformed)
    ServerCheck.PlainHttpOutsideLocalNetwork -> stringResource(MR.strings.sync_server_plain_http_refused)
    ServerCheck.Unreachable -> stringResource(MR.strings.sync_server_unreachable)
    ServerCheck.NotASyncServer -> stringResource(MR.strings.sync_server_not_sync)
}

/** Why joining failed, as an error note between row group cards, with how to fix the server when it needs fixing. */
@Composable
fun JoinProblemNote(result: JoinResult, path: JoinPath) {
    val text = joinProblemText(result, path) ?: return
    RowGroupNote(text, tone = ContentTone.Error)
    val fix = when (result) {
        is JoinResult.ServerNotReady -> serverCheckFix(result.check)
        is JoinResult.Refused -> (result.reason as? Refusal.Incompatible)?.let { compatibilityFix(it.compatibility) }
        else -> null
    }
    fix?.let { ServerFixAction(it) }
}

/** What checking a server address found, as an error note with how to fix the server; nothing when it is ready. */
@Composable
fun ServerCheckProblemNote(check: ServerCheck) {
    val text = serverCheckProblemText(check) ?: return
    RowGroupNote(text, tone = ContentTone.Error)
    serverCheckFix(check)?.let { ServerFixAction(it) }
}

/** The guide section for a server [check] found wanting, such as one without its admin account yet. */
fun serverCheckFix(check: ServerCheck): ServerFix? = when (check) {
    is ServerCheck.NeedsSetup -> ServerFix.SET_UP_ADMIN
    is ServerCheck.Incompatible -> compatibilityFix(check.compatibility)
    else -> null
}

private fun compatibilityFix(compatibility: ProtocolCompatibility): ServerFix? = when (compatibility) {
    ProtocolCompatibility.APP_TOO_OLD -> null
    ProtocolCompatibility.SERVER_TOO_OLD, ProtocolCompatibility.SUPPORTED -> ServerFix.UPDATE
}

@Composable
private fun compatibilityText(compatibility: ProtocolCompatibility): String = stringResource(
    when (compatibility) {
        ProtocolCompatibility.APP_TOO_OLD -> MR.strings.sync_server_needs_newer_app
        ProtocolCompatibility.SERVER_TOO_OLD, ProtocolCompatibility.SUPPORTED -> MR.strings.sync_server_needs_update
    },
)
