package app.katari.translation.provider.server.setup

import androidx.compose.runtime.Composable
import app.katari.translation.api.engine.TranslationEngineProblem
import app.katari.translation.provider.server.setup.components.ProviderSetupStatus
import tachiyomi.i18n.MR
import tachiyomi.i18n.exception_host_timed_out
import tachiyomi.i18n.exception_offline
import tachiyomi.i18n.exception_unknown_host
import tachiyomi.i18n.local_network_access_denied
import tachiyomi.i18n.server_connection_address_help
import tachiyomi.i18n.server_connection_key_missing
import tachiyomi.i18n.server_connection_key_missing_help
import tachiyomi.i18n.server_connection_key_refused
import tachiyomi.i18n.server_connection_key_refused_help
import tachiyomi.i18n.server_connection_problem
import tachiyomi.i18n.server_connection_quota_used_up
import tachiyomi.i18n.server_connection_quota_used_up_help
import tachiyomi.i18n.server_connection_wrong_server
import tachiyomi.i18n.server_connection_wrong_server_help
import tachiyomi.i18n.translation_provider_status_failure
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What the test of a translation server found wrong, and what the person can do about it in the fields above.
 * [serverKind] is whose protocol the server has to speak, as in "a LibreTranslate server".
 */
@Composable
fun ServerSetupResult.Unusable.status(serverKind: String): ProviderSetupStatus.Failure = when (problem) {
    TranslationEngineProblem.ApiKeyRefused -> ProviderSetupStatus.Failure(
        stringResource(MR.strings.server_connection_key_refused),
        stringResource(MR.strings.server_connection_key_refused_help),
    )
    TranslationEngineProblem.ApiKeyMissing -> ProviderSetupStatus.Failure(
        stringResource(MR.strings.server_connection_key_missing),
        stringResource(MR.strings.server_connection_key_missing_help),
    )
    TranslationEngineProblem.Unreachable -> ProviderSetupStatus.Failure(
        stringResource(MR.strings.exception_unknown_host, host),
        stringResource(MR.strings.server_connection_address_help),
    )
    TranslationEngineProblem.TimedOut -> ProviderSetupStatus.Failure(
        stringResource(MR.strings.exception_host_timed_out, host),
        stringResource(MR.strings.server_connection_address_help),
    )
    TranslationEngineProblem.WrongServer -> ProviderSetupStatus.Failure(
        stringResource(MR.strings.server_connection_wrong_server, serverKind),
        stringResource(MR.strings.server_connection_wrong_server_help),
    )
    TranslationEngineProblem.NoNetwork ->
        ProviderSetupStatus.Failure(stringResource(MR.strings.exception_offline), message = null)
    TranslationEngineProblem.LocalNetworkDenied -> ProviderSetupStatus.Failure(
        stringResource(MR.strings.translation_provider_status_failure),
        stringResource(MR.strings.local_network_access_denied, host),
    )
    TranslationEngineProblem.QuotaUsedUp -> ProviderSetupStatus.Failure(
        stringResource(MR.strings.server_connection_quota_used_up),
        stringResource(MR.strings.server_connection_quota_used_up_help),
    )
    // The app a provider translates through isn't a server's to miss
    TranslationEngineProblem.NotInstalled,
    TranslationEngineProblem.Failed,
    -> ProviderSetupStatus.Failure(
        stringResource(MR.strings.server_connection_problem),
        stringResource(MR.strings.server_connection_address_help),
    )
}
