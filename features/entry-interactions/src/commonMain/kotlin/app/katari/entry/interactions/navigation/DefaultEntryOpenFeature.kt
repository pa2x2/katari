package app.katari.entry.interactions.navigation

import app.katari.core.platform.PlatformContext
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

internal class DefaultEntryOpenFeature(
    private val viewerTypes: Set<EntryType>,
    private val interaction: EntryOpenInteraction,
) : EntryOpenFeature {
    override fun isApplicable(type: EntryType): Boolean = type in viewerTypes

    override fun open(
        context: PlatformContext,
        entry: Entry,
        chapter: EntryChapter,
        options: EntryOpenOptions,
    ): EntryOpenResult = when (entry.type) {
        in viewerTypes -> {
            interaction.open(context, entry, chapter, options)
            EntryOpenResult.Opened
        }
        else -> EntryOpenResult.Inapplicable
    }
}
