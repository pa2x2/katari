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
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

const val BUILTIN_POPULAR_PRESET_ID = "builtin:popular"
const val BUILTIN_LATEST_PRESET_ID = "builtin:latest"

@Serializable(with = FeedItemRef.Serializer::class)
data class FeedItemRef(
    val id: Long,
    val type: EntryType,
) {

    object Serializer : KSerializer<FeedItemRef> {
        override val descriptor = buildClassSerialDescriptor("FeedItemRef") {
            element<Long>("id")
            element<String>("type")
        }

        override fun serialize(encoder: Encoder, value: FeedItemRef) {
            val jsonEncoder = encoder as? JsonEncoder
                ?: throw SerializationException("FeedItemRef can only be serialized as JSON")
            jsonEncoder.encodeJsonElement(
                buildJsonObject {
                    put("id", value.id)
                    put("type", value.type.name)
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
            return FeedItemRef(id = id, type = type)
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

@Serializable
data class SourceFeedPreset(
    val id: String,
    val sourceId: Long,
    val name: String,
    val listingMode: FeedListingMode,
    val chronological: Boolean = true,
    val query: String? = null,
    val filters: List<FilterStateNode> = emptyList(),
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
    /** Whether the feed leaves out entries already in the library; null follows Browse's setting. */
    val hideInLibraryItems: Boolean? = null,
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

fun latestFeedPreset(sourceId: Long): SourceFeedPreset {
    return SourceFeedPreset(
        id = BUILTIN_LATEST_PRESET_ID,
        sourceId = sourceId,
        name = "",
        listingMode = FeedListingMode.Latest,
        chronological = true,
    )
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
