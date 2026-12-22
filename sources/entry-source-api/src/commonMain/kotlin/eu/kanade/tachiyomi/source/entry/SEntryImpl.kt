package eu.kanade.tachiyomi.source.entry

import app.katari.core.common.extensions.EMPTY
import kotlinx.serialization.json.JsonObject

/**
 * Default mutable implementation returned by [SEntry.create].
 *
 * @suppress Use [SEntry.create] instead of depending on this implementation class.
 */
class SEntryImpl : SEntry {

    override lateinit var url: String

    override lateinit var title: String

    override var alternativeTitles: List<String> = emptyList()

    override var language: String? = null

    override var originalLanguage: String? = null

    override var artist: String? = null

    override var author: String? = null

    override var description: String? = null

    override var genre: List<String>? = null

    override var status: Int = 0

    override var thumbnailUrl: String? = null

    override var backgroundUrl: String? = null

    override var contentRating: EntryContentRating? = null

    override var readingMode: EntryReadingMode? = null

    override var rating: EntryRating? = null

    override var counts: EntryCounts = EntryCounts()

    override var facts: List<EntryFact> = emptyList()

    override var links: List<EntryLink> = emptyList()

    override var updateStrategy: EntryUpdateStrategy? = null

    override var initialized: Boolean = false

    override var memo: JsonObject = JsonObject.EMPTY

    override var type: EntryType = EntryType.MANGA

    override var merged: Boolean = false

    override var singleChapter: Boolean = false

    override var length: EntryLength? = null
}
