package app.katari.entry.interactions.enhance

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeature
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import tachiyomi.domain.entry.model.Entry

/**
 * Enhances the pages of downloaded chapters in the background with their series' upscaling and keeps the results with
 * their downloads, so a chapter opened later shows them straight away.
 */
interface EntryEnhanceFeature : EntryChapterWorkFeature {
    /** What [entry]'s chapters would be enhanced with now. `null` when the feature does not apply to [entry]. */
    suspend fun prepare(entry: Entry): EntryEnhancePreparation?

    companion object {
        val KIND = EntryChapterWorkKind("enhancement")
    }
}
