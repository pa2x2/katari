package app.katari.entry.interactions.viewer.missingsource

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.merge.EntryMergeNavigationFeature
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.extension.missing.MissingSource
import eu.kanade.tachiyomi.extension.missing.MissingSourceCause
import eu.kanade.tachiyomi.extension.missing.MissingSources
import eu.kanade.tachiyomi.extension.model.Extension
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource

/** Finds why a chapter can't open when its title's source is missing. */
@Inject
class ViewedMissingSources(
    private val missingSources: MissingSources,
    private val mergeNavigation: EntryMergeNavigationFeature,
    private val sourceManager: SourceManager,
    @AppCoroutineScope private val appScope: CoroutineScope,
) {
    /** The missing source of [owner], the title the chapter belongs to; null when it has its source. */
    suspend fun of(owner: Entry): ViewedMissingSource? {
        if (sourceManager.get(owner.source) != null) return null
        val source = missingSources.of(owner.source)
        return ViewedMissingSource(
            sourceId = owner.source,
            title = mergeNavigation.ownTitle(owner),
            source = source,
            foundCause = source.cause.first(),
            sourceManager = sourceManager,
            appScope = appScope,
        )
    }
}

/** The missing source of the title [title], whose chapter a viewer can't open until it's back. */
class ViewedMissingSource internal constructor(
    private val sourceId: Long,
    private val title: String,
    internal val source: MissingSource,
    internal val foundCause: MissingSourceCause,
    private val sourceManager: SourceManager,
    private val appScope: CoroutineScope,
) {
    fun message(context: PlatformContext): String = message(context, foundCause)

    internal fun message(context: PlatformContext, cause: MissingSourceCause): String = when (cause) {
        MissingSourceCause.NotInstalled ->
            context.stringResource(MR.strings.missing_source_chapter_not_installed, title)
        is MissingSourceCause.NotLoaded -> context.stringResource(
            if (cause.isUntrusted) {
                MR.strings.missing_source_chapter_untrusted
            } else {
                MR.strings.missing_source_chapter_not_loaded
            },
            cause.extension.name,
            title,
        )
    }

    /** Goes on when the person leaves the page it was started from. */
    internal fun install(listing: Extension.Available) {
        appScope.launchIO { val _ = source.install(listing) }
    }

    internal suspend fun awaitSource() {
        val _ = sourceManager.sources.first { sources -> sources.any { it.id == sourceId } }
    }
}
