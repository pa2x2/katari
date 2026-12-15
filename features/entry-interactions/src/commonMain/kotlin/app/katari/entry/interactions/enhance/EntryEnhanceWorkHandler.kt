package app.katari.entry.interactions.enhance

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkHandler
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.chapterwork.EntryChapterWorkProgress
import app.katari.entry.interactions.chapterwork.EntryChapterWorkResult
import app.katari.entry.interactions.chapterwork.EntryChapterWorkSetup
import app.katari.image.enhancement.api.ImageEnhancementFeature
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/**
 * Enhancement as a kind of background chapter work: chapters are enhanced with their series' upscaling, whose preset
 * is the queued setup.
 */
internal class EntryEnhanceWorkHandler(
    private val enhance: EntryEnhanceInteraction,
    override val preferences: EntryEnhancePreferences,
    private val enhancement: () -> ImageEnhancementFeature,
) : EntryChapterWorkHandler {
    override val kind: EntryChapterWorkKind = EntryEnhanceFeature.KIND

    override val types: Set<EntryType>
        get() = enhance.types

    override val changes: Flow<Unit>
        get() = enhance.changes

    override suspend fun currentSetup(entry: Entry): EntryChapterWorkSetup =
        when (val preparation = enhance.prepare(entry)) {
            is EntryEnhancePreparation.Ready -> EntryChapterWorkSetup.Ready(preparation.preset.value)
            EntryEnhancePreparation.NeedsSetup -> EntryChapterWorkSetup.NeedsUser
            EntryEnhancePreparation.Off -> EntryChapterWorkSetup.Off
        }

    override fun turnedOff(entry: Entry): Flow<Boolean> = enhance.upscalingOn(entry).map { !it }

    override fun usesNetwork(setup: String): Boolean {
        val feature = enhancement()
        val provider = feature.presets.value.firstOrNull { it.id.value == setup }?.provider ?: return false
        return feature.providers.any { it.id == provider && it.usesNetwork }
    }

    override suspend fun doneChapters(entry: Entry, chapters: List<EntryChapter>): Set<Long> =
        enhance.enhancedChapters(entry, chapters)

    override suspend fun process(
        entry: Entry,
        chapter: EntryChapter,
        setup: String,
        onProgress: (EntryChapterWorkProgress) -> Unit,
    ): EntryChapterWorkResult {
        if (setup.isEmpty()) return EntryChapterWorkResult.Failed(EntryChapterWorkFailure.SetupRequired)
        return enhance.enhance(entry, chapter, ImageEnhancementPresetId(setup), onProgress)
    }

    override suspend fun deleteResults(entry: Entry, chapters: List<EntryChapter>) {
        enhance.deleteEnhancement(entry, chapters)
    }
}
