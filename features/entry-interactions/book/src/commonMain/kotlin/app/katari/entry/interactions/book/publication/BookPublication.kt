package app.katari.entry.interactions.book.publication

import kotlinx.serialization.Serializable

/**
 * Preparer-normalized publication metadata used by Katari and reader implementations.
 *
 * @property id stable normalized publication identity.
 * @property revision normalized publication revision.
 * @property title optional publication title.
 * @property languages publication language tags.
 * @property readingDirection optional logical reading direction.
 * @property writingMode how the publication declares its text is set; null where it declares nothing.
 * @property readingOrder ordered readable resources.
 * @property navigation recursive publication navigation tree.
 */
@Serializable
internal data class BookPublication(
    val id: String,
    val revision: String,
    val title: String?,
    val languages: List<String>,
    val readingDirection: BookReadingDirection?,
    val readingOrder: List<BookResource>,
    val navigation: List<BookNavigationItem>,
    val writingMode: BookWritingMode? = null,
) {
    init {
        require(id.isNotBlank()) { "publication id must not be blank" }
        require(revision.isNotBlank()) { "publication revision must not be blank" }
        require(languages.none(String::isBlank)) { "publication languages must not be blank" }
        require(readingOrder.distinctBy(BookResource::id).size == readingOrder.size) {
            "reading order resource ids must be unique"
        }
    }
}

/**
 * A normalized readable publication resource.
 *
 * @property id stable publication-scoped resource identity.
 * @property mediaType optional normalized resource media type.
 * @property title optional user-visible resource title.
 */
@Serializable
internal data class BookResource(
    val id: String,
    val mediaType: String?,
    val title: String?,
) {
    init {
        require(id.isNotBlank()) { "resource id must not be blank" }
        require(mediaType == null || mediaType.isNotBlank()) { "resource media type must not be blank" }
    }
}

/**
 * A recursive publication navigation item targeting a [BookLocator].
 *
 * @property title optional user-visible navigation label.
 * @property target location opened by this item.
 * @property children nested navigation items.
 */
@Serializable
internal data class BookNavigationItem(
    val title: String?,
    val target: BookLocator,
    val children: List<BookNavigationItem> = emptyList(),
)

/** Logical reading direction of a publication. */
@Serializable
internal enum class BookReadingDirection {
    LEFT_TO_RIGHT,
    RIGHT_TO_LEFT,
}

/** How text is set: in lines running left to right, or in columns running top to bottom, the next one to the left. */
@Serializable
internal enum class BookWritingMode {
    HORIZONTAL,
    VERTICAL,
}
