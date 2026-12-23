package app.katari.entry.interactions.download

import app.katari.core.platform.PlatformContext
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

internal class DefaultEntryDownloadOptionsFeature(
    private val applicableTypes: Set<EntryType>,
    private val interaction: EntryDownloadInteraction,
) : EntryDownloadOptionsFeature {

    override fun isApplicable(type: EntryType): Boolean = type in applicableTypes

    override fun resolve(
        context: PlatformContext,
        entry: Entry,
        chapter: EntryChapter,
        selection: EntryDownloadOptionSelection?,
    ): Flow<EntryDownloadOptionsResolution> {
        if (!isApplicable(entry.type)) return flowOf(EntryDownloadOptionsResolution.Inapplicable)
        return interaction.resolveDownloadOptions(context, entry, chapter, selection)
            ?.map(EntryDownloadOptionsResolution::Resolved)
            ?: flowOf(EntryDownloadOptionsResolution.ContextuallyUnavailable)
    }

    override suspend fun download(
        entry: Entry,
        chapters: List<EntryChapter>,
        selection: EntryDownloadOptionSelection,
        startNow: Boolean,
    ): EntryDownloadOptionsActionResult {
        if (!isApplicable(entry.type)) return EntryDownloadOptionsActionResult.Inapplicable
        interaction.downloadWithOptions(entry, chapters, selection, startNow)
        return EntryDownloadOptionsActionResult.Performed
    }
}
