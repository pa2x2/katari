package eu.kanade.domain.source.model

import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

const val BUILTIN_POPULAR_PRESET_ID = "builtin:popular"
const val BUILTIN_LATEST_PRESET_ID = "builtin:latest"
const val SOURCE_FEED_PRESET_ID_PREFIX = "source-feed:"

/**
 * One item of a feed. In a feed made from a catalogue listing the item is the entry [id]; a feed its source pages
 * itself names each item by the source's [key], and an item may be a release of some of the entry's chapters.
 *
 * Refs are equal by the item they name, whatever else came with them: a feed's synced position and "seen before" line
 * name items without a [cursor] or chapters.
 */
@Serializable(with = FeedItemRef.Serializer::class)
class FeedItemRef(
    val id: Long,
    val type: EntryType,
    val key: String? = null,
    /** What the source continues its feed from at this item; set with [key]. */
    val cursor: String? = null,
    /** The chapters of a release, newest first; empty when the item is the entry itself. */
    val chapterIds: List<Long> = emptyList(),
    /** Epoch milliseconds the item appeared on the source's site, when it says. */
    val publishedAt: Long? = null,
) {

    override fun equals(other: Any?): Boolean {
        return other is FeedItemRef && id == other.id && type == other.type && key == other.key
    }

    override fun hashCode(): Int {
        return (id.hashCode() * 31 + type.hashCode()) * 31 + key.hashCode()
    }

    override fun toString(): String = "FeedItemRef(id=$id, type=$type, key=$key)"

    object Serializer : KSerializer<FeedItemRef> {
        override val descriptor = buildClassSerialDescriptor("FeedItemRef") {
            element<Long>("id")
            element<String>("type")
            element<String>("key", isOptional = true)
            element<String>("cursor", isOptional = true)
            element<List<Long>>("chapterIds", isOptional = true)
            element<Long>("publishedAt", isOptional = true)
        }

        override fun serialize(encoder: Encoder, value: FeedItemRef) {
            val jsonEncoder = encoder as? JsonEncoder
                ?: throw SerializationException("FeedItemRef can only be serialized as JSON")
            jsonEncoder.encodeJsonElement(
                buildJsonObject {
                    put("id", value.id)
                    put("type", value.type.name)
                    value.key?.let { put("key", it) }
                    value.cursor?.let { put("cursor", it) }
                    if (value.chapterIds.isNotEmpty()) {
                        put("chapterIds", JsonArray(value.chapterIds.map(::JsonPrimitive)))
                    }
                    value.publishedAt?.let { put("publishedAt", it) }
                },
            )
        }

        override fun deserialize(decoder: Decoder): FeedItemRef {
            val jsonDecoder = decoder as? JsonDecoder
                ?: throw SerializationException("FeedItemRef can only be deserialized from JSON")
            val jsonObject = jsonDecoder.decodeJsonElement().jsonObject
            val id = jsonObject["id"]?.jsonPrimitive?.longOrNull
                ?: throw SerializationException("FeedItemRef.id is missing")
            val type = jsonObject["type"]?.jsonPrimitive?.contentOrNull
                ?.toEntryType()
                ?: throw SerializationException("FeedItemRef.type is missing")
            return FeedItemRef(
                id = id,
                type = type,
                key = jsonObject["key"]?.jsonPrimitive?.contentOrNull,
                cursor = jsonObject["cursor"]?.jsonPrimitive?.contentOrNull,
                chapterIds = jsonObject["chapterIds"]?.jsonArray?.mapNotNull { it.jsonPrimitive.longOrNull }.orEmpty(),
                publishedAt = jsonObject["publishedAt"]?.jsonPrimitive?.longOrNull,
            )
        }

        private fun String.toEntryType(): EntryType {
            return when (this) {
                EntryType.MANGA.name, "manga" -> EntryType.MANGA
                EntryType.ANIME.name, "anime" -> EntryType.ANIME
                EntryType.BOOK.name, "book" -> EntryType.BOOK
                else -> throw SerializationException("Unknown FeedItemRef.type: $this")
            }
        }
    }
}

@Serializable
enum class SourceFeedContentMode {
    @SerialName("browse")
    Browse,

    @SerialName("video")
    Video,
}

/**
 * What a feed lists: one of its source's catalogue listings, or, with [sourceFeedId], one of the feeds the source
 * offers itself. Versions of Katari before source feeds read a preset of one as its [listingMode].
 */
@Serializable
data class SourceFeedPreset(
    val id: String,
    val sourceId: Long,
    val name: String,
    val listingMode: FeedListingMode,
    val chronological: Boolean = true,
    val query: String? = null,
    val filters: List<FilterStateNode> = emptyList(),
    /** The id the source gives the feed it offers ([eu.kanade.tachiyomi.source.entry.feed.EntryFeed.id]). */
    val sourceFeedId: String? = null,
)

@Serializable
data class SourceFeed(
    val id: String,
    val contentMode: SourceFeedContentMode = SourceFeedContentMode.Browse,
    val sourceId: Long,
    val presetId: String,
    val enabled: Boolean = true,
    /** A name the user gave the feed; the preset name is shown when it is null. */
    val title: String? = null,
    /**
     * Whether the feed leaves out entries already in the library; null follows Browse's setting, or keeps them in a feed
     * its source offers.
     */
    val hideInLibraryItems: Boolean? = null,
    /**
     * Whether the person knows the feed's source offers feeds of its own: they closed the note saying so, or the source
     * offered them when the feed was added.
     */
    val sourceFeedsNoted: Boolean = false,
)

/** Built-in presets are never saved; their names are resolved from their ids where they are shown. */
fun popularFeedPreset(sourceId: Long): SourceFeedPreset {
    return SourceFeedPreset(
        id = BUILTIN_POPULAR_PRESET_ID,
        sourceId = sourceId,
        name = "",
        listingMode = FeedListingMode.Popular,
        chronological = false,
    )
}

/**
 * A feed [sourceId] offers, with the source's own filter values. It is saved when the person adds the feed, so the feed
 * keeps its name while the source can't be asked; its id is made from both ids, as presets are kept by id alone.
 */
fun sourceFeedPreset(sourceId: Long, sourceFeedId: String, name: String): SourceFeedPreset {
    return SourceFeedPreset(
        id = "$SOURCE_FEED_PRESET_ID_PREFIX$sourceId:$sourceFeedId",
        sourceId = sourceId,
        name = name,
        listingMode = FeedListingMode.Latest,
        chronological = true,
        sourceFeedId = sourceFeedId,
    )
}

fun latestFeedPreset(sourceId: Long): SourceFeedPreset {
    return SourceFeedPreset(
        id = BUILTIN_LATEST_PRESET_ID,
        sourceId = sourceId,
        name = "",
        listingMode = FeedListingMode.Latest,
        chronological = true,
    )
}

/** The preset the feed shows, [saved] holding its profile's own; null once that one is deleted. */
fun SourceFeed.preset(saved: List<SourceFeedPreset>): SourceFeedPreset? = when (presetId) {
    BUILTIN_POPULAR_PRESET_ID -> popularFeedPreset(sourceId)
    BUILTIN_LATEST_PRESET_ID -> latestFeedPreset(sourceId)
    else -> saved.firstOrNull { it.id == presetId && it.sourceId == sourceId }
}

/**
 * A feed's loaded items, newest first. A chronological feed that could not catch up with the items it already had
 * keeps both, with a [SourceFeedGap] between them, and remembers which items arrived since the reader last looked in
 * [newItems]. The items are this device's own; [newItems] is stored and synced with the feed's state instead
 * ([eu.kanade.domain.source.feed.SourceFeedState]).
 */
@Serializable
data class SourceFeedTimeline(
    val items: List<FeedItemRef> = emptyList(),
    @SerialName("mangaIds")
    val legacyMangaIds: List<Long> = emptyList(),
    val nextPageKey: Long? = null,
    val gaps: List<SourceFeedGap> = emptyList(),
    val newItems: SourceFeedNewItems? = null,
    /** Epoch milliseconds this device last loaded the feed's first page; null if it never has. */
    val refreshedAt: Long? = null,
) {
    fun resolvedItems(): List<FeedItemRef> {
        return items.takeIf { it.isNotEmpty() }
            ?: legacyMangaIds.map { FeedItemRef(it, EntryType.MANGA) }
    }

    /** How many loaded items sit above the "seen before" line, until the reader reaches the newest of them. */
    fun newItemCount(): Int {
        val line = newItems?.takeUnless { it.viewed } ?: return 0
        return resolvedItems().indexOf(line.firstSeen).coerceAtLeast(0)
    }

    companion object {
        fun fromItems(
            items: List<FeedItemRef>,
            nextPageKey: Long?,
            gaps: List<SourceFeedGap> = emptyList(),
            newItems: SourceFeedNewItems? = null,
            refreshedAt: Long? = null,
        ): SourceFeedTimeline {
            return SourceFeedTimeline(
                items = items,
                legacyMangaIds = emptyList(),
                nextPageKey = nextPageKey,
                gaps = gaps,
                newItems = newItems,
                refreshedAt = refreshedAt,
            )
        }
    }
}

/** What a list of feeds says about one: when this device last loaded its newest items, and how many are new. */
data class SourceFeedSummary(
    val refreshedAt: Long?,
    val newItemCount: Int,
)

/** Listing pages not loaded yet between [after] and the next loaded item; loading resumes at [nextPageKey]. */
@Serializable
data class SourceFeedGap(
    val after: FeedItemRef,
    val nextPageKey: Long,
)

/**
 * The items above [firstSeen] arrived in refreshes the reader has not caught up with. Once [viewed] (the reader
 * scrolled up to the newest item, [seenThrough] then), the next refresh that brings items starts a new batch above
 * [seenThrough]: the newest item the reader reached on any device, which may be newer than what this one had loaded.
 */
@Serializable
data class SourceFeedNewItems(
    val firstSeen: FeedItemRef,
    val viewed: Boolean = false,
    /** Null where the item reached isn't loaded here, or was viewed before this was kept. */
    val seenThrough: FeedItemRef? = null,
)

@Serializable
data class SourceFeedAnchor(
    val item: FeedItemRef? = null,
    @SerialName("mangaId")
    val legacyMangaId: Long? = null,
    val scrollOffset: Int = 0,
) {
    fun resolvedItem(): FeedItemRef? {
        return item ?: legacyMangaId?.let { FeedItemRef(it, EntryType.MANGA) }
    }

    companion object {
        fun fromItem(item: FeedItemRef?, scrollOffset: Int): SourceFeedAnchor {
            return SourceFeedAnchor(
                item = item,
                legacyMangaId = null,
                scrollOffset = scrollOffset,
            )
        }
    }
}

@Serializable
enum class FeedListingMode {
    @SerialName("popular")
    Popular,

    @SerialName("latest")
    Latest,

    @SerialName("search")
    Search,
}

fun SourceFeedPreset.toListing(): FeedSavedListing {
    return FeedSavedListing(
        mode = listingMode,
        query = query,
        filters = filters,
    )
}

data class FeedSavedListing(
    val mode: FeedListingMode,
    val query: String? = null,
    val filters: List<FilterStateNode> = emptyList(),
) {
    val requestQuery: String?
        get() = when (mode) {
            FeedListingMode.Popular -> CATALOGUE_POPULAR_QUERY
            FeedListingMode.Latest -> CATALOGUE_LATEST_QUERY
            FeedListingMode.Search -> query
        }
}
