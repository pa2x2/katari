package eu.kanade.tachiyomi.ui.browse.catalog

import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueSourceResolution
import eu.kanade.domain.source.model.BUILTIN_LATEST_PRESET_ID
import eu.kanade.domain.source.model.BUILTIN_POPULAR_PRESET_ID
import eu.kanade.domain.source.model.FeedListingMode
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.domain.source.model.latestFeedPreset
import eu.kanade.domain.source.model.popularFeedPreset
import eu.kanade.domain.source.service.BrowseFeedService

/**
 * Helpers for feed presets in the unified catalog screen.
 */
class CatalogPresetHelper(
    private val sourceId: Long,
    private val browseFeedService: BrowseFeedService,
    private val catalogueFeature: EntryCatalogueFeature,
) {

    val supportsLatest: Boolean
        get() = (catalogueFeature.source(sourceId) as? EntryCatalogueSourceResolution.Available)
            ?.source
            ?.supportsLatest == true

    fun feedPresets(): List<SourceFeedPreset> {
        val custom = browseFeedService.presetsSnapshot()
            .filter { it.sourceId == sourceId && it.sourceFeedId == null }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

        return buildList {
            add(popularFeedPreset(sourceId))
            if (supportsLatest) {
                add(latestFeedPreset(sourceId))
            }
            addAll(custom)
        }
    }

    /** The built-in preset a draft listing in [listingMode] with untouched filters equals, if the source offers it. */
    fun builtInPreset(listingMode: FeedListingMode): SourceFeedPreset? {
        val presetId = when (listingMode) {
            FeedListingMode.Popular -> BUILTIN_POPULAR_PRESET_ID
            FeedListingMode.Latest -> BUILTIN_LATEST_PRESET_ID
            FeedListingMode.Search -> return null
        }
        return feedPresets().firstOrNull { it.id == presetId }
    }

    fun customPreset(presetId: String?): SourceFeedPreset? {
        val targetPresetId = presetId ?: return null
        return browseFeedService.presetsSnapshot().firstOrNull {
            it.id == targetPresetId && it.sourceId == sourceId
        }
    }

    fun canDeletePreset(presetId: String): Boolean {
        return presetId != BUILTIN_POPULAR_PRESET_ID && presetId != BUILTIN_LATEST_PRESET_ID
    }

    fun hasPresetName(name: String, excludingPresetId: String? = null): Boolean {
        val trimmed = name.trim()
        return browseFeedService.presetsSnapshot().any {
            it.sourceId == sourceId &&
                it.id != excludingPresetId && it.name.equals(trimmed, ignoreCase = true)
        }
    }

    suspend fun savePreset(preset: SourceFeedPreset) {
        browseFeedService.savePreset(preset)
    }

    suspend fun removePreset(presetId: String) {
        browseFeedService.removePreset(presetId)
    }
}
