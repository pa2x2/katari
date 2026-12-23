package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.domain.source.model.FilterPresetRepairException
import eu.kanade.domain.source.model.SourceFeedGap
import eu.kanade.presentation.util.SourceErrorPresentation
import eu.kanade.presentation.util.rememberSourceErrorPresentation
import eu.kanade.tachiyomi.source.entry.filter.EntryFilterValidationException
import eu.kanade.tachiyomi.ui.browse.catalog.SourceFeedWithdrawnException
import tachiyomi.domain.source.service.SourceErrorMessages
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource as coreStringResource

internal fun Throwable.requiresFilterRepair(): Boolean {
    return this is FilterPresetRepairException || this is EntryFilterValidationException
}

/** Whether the feed says so in a notice of its own, as a filter that needs repair and a withdrawn feed do. */
internal fun Throwable.hasOwnNotice(): Boolean = requiresFilterRepair() || this is SourceFeedWithdrawnException

internal fun SourceErrorMessages.feedErrorMessage(
    context: PlatformContext,
    error: Throwable,
    sourceId: Long?,
    sourceName: (Long) -> String,
): String {
    if (error.requiresFilterRepair()) return context.coreStringResource(MR.strings.filter_repair_help)
    if (error is SourceFeedWithdrawnException) {
        return context.coreStringResource(MR.strings.browse_feed_withdrawn, sourceName(error.sourceId))
    }

    // For errors it has no wording of its own for, the formatter prefixes the exception's class name, which reads
    // like a crash. A source's own message is written for the reader, so it is shown as is.
    val formatted = message(context, error, sourceId)
    val ownMessage = error.message
    return if (!ownMessage.isNullOrBlank() && formatted == "${error::class.simpleName}: $ownMessage") {
        ownMessage
    } else {
        formatted
    }
}

/**
 * Words a feed's load failures as [feedErrorMessage] does and offers to sign in to [sourceId] where a failure asks for
 * it, for the screen it's called from; once the person comes back, [onSignedIn] loads again what failed.
 */
@Composable
internal fun rememberFeedErrorPresentation(sourceId: Long?, onSignedIn: () -> Unit): SourceErrorPresentation {
    val sourceErrors = rememberSourceErrorPresentation(sourceId, onSignedIn)
    val context = currentPlatformContext()
    val graph = LocalAppUiGraph.current
    val errorMessages = graph.sourceErrorMessages
    val sourceManager = graph.sourceManager
    return remember(sourceErrors, context, errorMessages, sourceManager, sourceId) {
        SourceErrorPresentation(
            words = { error ->
                errorMessages.feedErrorMessage(context, error, sourceId) { sourceManager.getDisplayInfo(it).name }
            },
            signIn = sourceErrors.signIn,
        )
    }
}

internal fun FeedViewModel.State.gapStatus(gap: SourceFeedGap, errors: SourceErrorPresentation): FeedGapStatus {
    val load = gapLoad
    val failure = gapError
    return when {
        load != null && load.after == gap.after -> FeedGapStatus.Loading(load.pagesLoaded)
        failure != null && failure.gap == gap -> FeedGapStatus.Failed(
            errors.message(failure.error),
            errors.signIn(failure.error),
        )
        else -> FeedGapStatus.Idle
    }
}
