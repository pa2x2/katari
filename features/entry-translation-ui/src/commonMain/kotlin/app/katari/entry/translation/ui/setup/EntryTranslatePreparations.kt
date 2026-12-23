package app.katari.entry.translation.ui.setup

import app.katari.entry.interactions.translate.EntryTranslateFeature
import app.katari.entry.interactions.translate.EntryTranslatePreparation
import app.katari.entry.interactions.translation.EntryTranslationLanguageChoices
import app.katari.entry.interactions.translation.EntryTranslationLanguagesFeature
import app.katari.translation.api.engine.TranslationEngineId
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.first

/**
 * Prepares many groups in one go, asking once for those that are prepared alike: an engine may ask its server each
 * time. For one look only, as what it found soon gets old.
 */
internal class EntryTranslatePreparations(
    private val feature: EntryTranslateFeature,
    private val languages: EntryTranslationLanguagesFeature,
) {
    private val prepared = mutableMapOf<Alike, EntryTranslatePreparation?>()

    /** What [group] would be translated with, or what it still needs; null when it can't be translated. */
    suspend fun of(group: EntryTranslateGroup): EntryTranslatePreparation? {
        val entry = group.entry
        val alike = Alike(entry.type, entry.source, group.language, languages.observe(entry).first(), group.engine)
        return prepared.getOrPut(alike) { feature.prepare(entry, group.language, group.engine) }
    }

    /** All that a preparation depends on. */
    private data class Alike(
        val type: EntryType,
        val source: Long,
        val language: String?,
        val choices: EntryTranslationLanguageChoices,
        val engine: TranslationEngineId?,
    )
}
