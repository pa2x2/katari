package app.katari.entry.interactions.enhance

import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkHandler
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.chapterwork.EntryChapterWorkProgress
import app.katari.entry.interactions.chapterwork.EntryChapterWorkResult
import app.katari.entry.interactions.chapterwork.EntryChapterWorkSetup
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
    private val catalog: () -> EnhancementCatalog,
) : EntryChapterWorkHandler {
    override val kind: EntryChapterWorkKind = EntryEnhanceFeature.KIND

    override val types: Set<EntryType>
        get() = enhance.types

    override val changes: Flow<Unit>
        get() = enhance.changes

    override suspend fun currentSetup(entry: Entry, chapterLanguage: String?): EntryChapterWorkSetup =
        when (val preparation = enhance.prepare(entry)) {
            is EntryEnhancePreparation.Ready -> EntryChapterWorkSetup.Ready(preparation.preset.value)
            EntryEnhancePreparation.NeedsSetup -> EntryChapterWorkSetup.NeedsUser(
                EntryChapterWorkFailure.SetupRequired,
            )
            EntryEnhancePreparation.Off -> EntryChapterWorkSetup.Off
        }

    override fun turnedOff(entry: Entry): Flow<Boolean> = enhance.upscalingOn(entry).map { !it }

    override suspend fun usesNetwork(setup: String): Boolean {
        val catalog = catalog()
        val provider = catalog.presets.value.firstOrNull { it.id.value == setup }?.provider ?: return false
        if (catalog.providers.none { it.id == provider && it.usesNetwork }) return false
        return catalog.servers.first().none { it.provider.id == provider && it.connection?.onThisDevice == true }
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
        return enhance.enhance(entry, chapter, EnhancementPresetId(setup), onProgress)
    }

    // Its enhanced pages show nowhere until the chapter is whole, and save their work if it is queued again
    override suspend fun discardUnfinished(entry: Entry, chapters: List<EntryChapter>) = Unit

    override suspend fun deleteResults(entry: Entry, chapters: List<EntryChapter>) {
        enhance.deleteEnhancement(entry, chapters)
    }
}
