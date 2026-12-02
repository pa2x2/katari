package app.katari.entry.interactions.book.content

import app.katari.book.api.BookResourceAvailability
import kotlinx.serialization.Serializable

/**
 * Processor-facing metadata and access capabilities for one publication resource.
 *
 * @property id stable publication-scoped resource identity.
 * @property title optional user-visible resource title.
 * @property order optional zero-based ordering hint.
 * @property groupId optional stable resource-group identity.
 * @property mediaType optional resource media type.
 * @property size optional resource size in bytes.
 * @property revision optional resource revision independent of its containing catalog.
 * @property availability current source-side availability.
 * @property cacheState current state in Katari-owned durable storage.
 * @property capabilities access modes Katari can provide to a processor.
 */
@Serializable
internal data class BookContentResource(
    val id: String,
    val title: String? = null,
    val order: Long? = null,
    val groupId: String? = null,
    val mediaType: String? = null,
    val size: Long? = null,
    val revision: String? = null,
    val availability: BookResourceAvailability = BookResourceAvailability.UNKNOWN,
    val cacheState: BookResourceCacheState = BookResourceCacheState.UNKNOWN,
    val capabilities: Set<BookResourceCapability> = emptySet(),
) {
    init {
        require(id.isNotBlank()) { "resource id must not be blank" }
        require(order == null || order >= 0L) { "resource order must not be negative" }
        require(groupId == null || groupId.isNotBlank()) { "resource group id must not be blank" }
        require(mediaType == null || mediaType.isNotBlank()) { "resource media type must not be blank" }
        require(size == null || size >= 0) { "resource size must not be negative" }
        require(revision == null || revision.isNotBlank()) { "resource revision must not be blank" }
    }
}

/**
 * Processor-facing nested grouping hints for catalog resources.
 *
 * @property id stable group identity.
 * @property title optional user-visible group title.
 * @property resourceIds resource identities directly contained by this group.
 * @property children nested resource groups.
 */
@Serializable
internal data class BookContentResourceGroup(
    val id: String,
    val title: String? = null,
    val resourceIds: List<String> = emptyList(),
    val children: List<BookContentResourceGroup> = emptyList(),
) {
    init {
        require(id.isNotBlank()) { "resource group id must not be blank" }
        require(resourceIds.none(String::isBlank)) { "group resource ids must not be blank" }
        require(resourceIds.distinct().size == resourceIds.size) { "group resource ids must be unique" }
    }
}

/**
 * One cursor-paged segment of processor-facing resources.
 *
 * @property resources resources in this page.
 * @property nextCursor opaque cursor for the next page, or `null` when complete.
 */
@Serializable
internal data class BookContentResourcePage(
    val resources: List<BookContentResource>,
    val nextCursor: String? = null,
) {
    init {
        require(nextCursor == null || nextCursor.isNotBlank()) { "next cursor must not be blank" }
        require(resources.distinctBy(BookContentResource::id).size == resources.size) {
            "resource page ids must be unique"
        }
    }
}

/** Access modes that Katari can provide for a resource. */
@Serializable
internal enum class BookResourceCapability {
    STREAM,
    RANGE,
    MATERIALIZE,
}

/** Current state of a resource in Katari-owned durable storage. */
@Serializable
internal enum class BookResourceCacheState {
    UNKNOWN,
    NOT_CACHED,
    PARTIALLY_CACHED,
    CACHED,
}
