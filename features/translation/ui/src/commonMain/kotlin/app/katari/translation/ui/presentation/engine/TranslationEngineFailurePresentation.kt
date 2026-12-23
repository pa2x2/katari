package app.katari.translation.ui.presentation.engine

import androidx.compose.runtime.Composable
import app.katari.core.platform.PlatformContext
import app.katari.translation.api.engine.TranslationEngineFailure
import app.katari.translation.api.engine.TranslationEngineProblem
import app.katari.translation.ui.presentation.TranslationSessionExternalAction
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_check_key
import tachiyomi.i18n.action_install
import tachiyomi.i18n.action_retry
import tachiyomi.i18n.action_set_up
import tachiyomi.i18n.exception_host_timed_out
import tachiyomi.i18n.exception_offline
import tachiyomi.i18n.exception_unknown_host
import tachiyomi.i18n.local_network_access_denied
import tachiyomi.i18n.name_not_installed
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.translation_engine_key_missing
import tachiyomi.i18n.translation_engine_key_refused
import tachiyomi.i18n.translation_engine_problem
import tachiyomi.i18n.translation_engine_quota_used_up
import tachiyomi.i18n.translation_engine_wrong_server
import tachiyomi.presentation.core.i18n.stringResource

/** One plain sentence on why the engine doesn't work, the same wherever something is translated. */
@Composable
fun TranslationEngineFailure.message(): String = stringResource(problem.message, engineName)

/** As [message], for text put together outside a composition. */
fun TranslationEngineFailure.message(context: PlatformContext): String =
    context.stringResource(problem.message, engineName)

/** Takes the engine's name. */
private val TranslationEngineProblem.message: StringResource
    get() = when (this) {
        TranslationEngineProblem.NotInstalled -> MR.strings.name_not_installed
        TranslationEngineProblem.NoNetwork -> MR.strings.exception_offline
        TranslationEngineProblem.Unreachable -> MR.strings.exception_unknown_host
        TranslationEngineProblem.LocalNetworkDenied -> MR.strings.local_network_access_denied
        TranslationEngineProblem.TimedOut -> MR.strings.exception_host_timed_out
        TranslationEngineProblem.ApiKeyRefused -> MR.strings.translation_engine_key_refused
        TranslationEngineProblem.ApiKeyMissing -> MR.strings.translation_engine_key_missing
        TranslationEngineProblem.QuotaUsedUp -> MR.strings.translation_engine_quota_used_up
        TranslationEngineProblem.WrongServer -> MR.strings.translation_engine_wrong_server
        TranslationEngineProblem.Failed -> MR.strings.translation_engine_problem
    }

/** What the person can do about an engine that doesn't work, besides changing the engine. */
enum class TranslationEngineHelp(val label: StringResource) {
    Install(MR.strings.action_install),
    CheckKey(MR.strings.action_check_key),
    SetUp(MR.strings.action_set_up),
    Retry(MR.strings.action_retry),
}

val TranslationEngineProblem.help: TranslationEngineHelp
    get() = when (this) {
        TranslationEngineProblem.NotInstalled -> TranslationEngineHelp.Install
        TranslationEngineProblem.ApiKeyRefused,
        TranslationEngineProblem.ApiKeyMissing,
        -> TranslationEngineHelp.CheckKey
        TranslationEngineProblem.WrongServer -> TranslationEngineHelp.SetUp
        TranslationEngineProblem.NoNetwork,
        TranslationEngineProblem.Unreachable,
        TranslationEngineProblem.LocalNetworkDenied,
        TranslationEngineProblem.TimedOut,
        TranslationEngineProblem.QuotaUsedUp,
        TranslationEngineProblem.Failed,
        -> TranslationEngineHelp.Retry
    }

/** Starts [TranslationEngineProblem.help]: the engine's own setup through [act], or [retry]. */
fun TranslationEngineFailure.help(act: (TranslationSessionExternalAction) -> Unit, retry: () -> Unit) {
    when (problem.help) {
        TranslationEngineHelp.Install,
        TranslationEngineHelp.CheckKey,
        TranslationEngineHelp.SetUp,
        -> act(TranslationSessionExternalAction.OpenSetup(engine))
        TranslationEngineHelp.Retry -> retry()
    }
}
