package app.katari.entry.interactions.enhance

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeature
import tachiyomi.domain.entry.model.Entry

internal class DefaultEntryEnhanceFeature(
    work: EntryChapterWorkFeature,
    private val enhance: EntryEnhanceInteraction,
) : EntryEnhanceFeature, EntryChapterWorkFeature by work {
    override suspend fun prepare(entry: Entry): EntryEnhancePreparation? =
        if (isApplicable(entry.type, entry.source)) enhance.prepare(entry) else null
}
