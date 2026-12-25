package eu.kanade.presentation.util

import app.katari.core.platform.PlatformContext
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.network.connectionProblem
import app.katari.core.platform.network.repeatedCauses
import app.katari.entry.interactions.catalogue.EntryCatalogueNoResultsException
import app.katari.script.runtime.ScriptException
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.source.entry.SignInRequiredException
import eu.kanade.tachiyomi.source.entry.SourceSettingsRequiredException
import eu.kanade.tachiyomi.source.failure.ExtensionCodeException
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferencesDestination
import eu.kanade.tachiyomi.ui.webview.WebViewDestination
import tachiyomi.domain.source.model.SourceNotInstalledException
import tachiyomi.domain.source.service.SourceErrorMessages
import tachiyomi.domain.source.service.SourceFix
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.source.service.WordedError
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.connectionProblemMessage
import tachiyomi.i18n.platform.stringResource

/** A platform's [explanations] come first, for errors only it can tell apart. */
@Inject
@ContributesBinding(AppScope::class)
class DefaultSourceErrorMessages(
    private val explanations: Set<SourceErrorExplanation>,
    private val network: NetworkConnectivity,
    private val sourceManager: SourceManager,
    private val webView: WebViewDestination,
    private val settings: SourcePreferencesDestination,
) : SourceErrorMessages {
    override fun explanation(context: PlatformContext, error: Throwable, sourceId: Long?): String? {
        if (error.asked<SourceSettingsRequiredException>() != null) return null
        if (sourceId != null && error.asked<SignInRequiredException>() != null) {
            return context.stringResource(MR.strings.sign_in_to, sourceManager.getDisplayInfo(sourceId).name)
        }
        return explanations.firstNotNullOfOrNull { it.explain(context, error) }
            ?: network.connectionProblem(error)?.let { context.connectionProblemMessage(it) }
            ?: error.repeatedCauses().firstNotNullOfOrNull { context.meaning(it) }
    }

    override fun message(context: PlatformContext, error: Throwable, sourceId: Long?): String =
        explanation(context, error, sourceId)
            ?: error.asked<SourceSettingsRequiredException>()?.message
            ?: error.ownWords()

    override fun fix(error: Throwable, sourceId: Long): SourceFix? {
        error.asked<SignInRequiredException>()?.takeIf { webView.isAvailable }?.let {
            return SourceFix.SignIn(sourceId, sourceManager.getDisplayInfo(sourceId).name, it.url)
        }
        return error.asked<SourceSettingsRequiredException>()?.takeIf { settings.isAvailable(sourceId) }?.let {
            SourceFix.Settings(sourceId, it.message, it.preferenceKeys)
        }
    }

    /** What a source asked of the person by throwing it, which whatever runs its calls may have wrapped. */
    private inline fun <reified T : Throwable> Throwable.asked(): T? =
        generateSequence(this) { it.cause }.firstNotNullOfOrNull { it as? T }

    private fun PlatformContext.meaning(error: Throwable): String? = when (error) {
        is HttpException -> stringResource(MR.strings.exception_http, error.code)
        is EntryCatalogueNoResultsException -> stringResource(MR.strings.no_results_found)
        is SourceNotInstalledException -> stringResource(MR.strings.loader_not_implemented_error)
        is SignInRequiredException -> stringResource(MR.strings.action_sign_in)
        is ScriptException.Stalled -> stringResource(MR.strings.exception_source_stopped)
        is ScriptException.TimedOut -> stringResource(MR.strings.exception_source_timed_out)
        is ScriptException.OutOfMemory -> stringResource(MR.strings.exception_source_out_of_memory)
        is ScriptException.LoadFailed -> stringResource(MR.strings.exception_source_load_failed)
        is ExtensionCodeException -> stringResource(MR.strings.exception_source_code_failed, error.errorType)
        else -> null
    }

    private fun Throwable.ownWords(): String {
        val name = if (this is ScriptException.Thrown) jsName else this::class.simpleName.orEmpty()
        val words = message?.takeIf(String::isNotBlank) ?: return name
        return when {
            // What sources throw with words for the user: a script's own error, as its app shows it, and Kotlin's error()
            this is WordedError || this is ScriptException.Thrown || name in PLAIN_EXCEPTIONS -> words
            else -> "$name: $words"
        }
    }

    private companion object {
        val PLAIN_EXCEPTIONS =
            setOf("Exception", "IOException", "RuntimeException", "IllegalStateException", "IllegalArgumentException")
    }
}
