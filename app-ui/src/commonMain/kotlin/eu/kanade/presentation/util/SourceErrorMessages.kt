package eu.kanade.presentation.util

import app.katari.core.platform.PlatformContext
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.entry.interactions.source.sourceSignIn
import dev.zacsweers.metro.Inject
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource

/**
 * Words an error that reaching a source raised, such as a failed refresh's, for the user: what an HTTP status, a lost
 * connection or a failing source script means rather than the exception's own text. A source that needs the person
 * signed in is named, where the caller says which source failed ([message]'s sourceId). A platform's [explanations]
 * come first, for errors only it can tell apart.
 */
@Inject
class SourceErrorMessages(
    private val explanations: Set<SourceErrorExplanation>,
    private val network: NetworkConnectivity,
    private val sourceManager: SourceManager,
) {
    fun message(context: PlatformContext, error: Throwable, sourceId: Long? = null): String {
        if (sourceId != null && error.sourceSignIn() != null) {
            return context.stringResource(MR.strings.sign_in_to, sourceManager.getDisplayInfo(sourceId).name)
        }
        return explanations.firstNotNullOfOrNull { it.explain(context, error) }
            ?: context.formattedSourceError(error, network)
    }
}
