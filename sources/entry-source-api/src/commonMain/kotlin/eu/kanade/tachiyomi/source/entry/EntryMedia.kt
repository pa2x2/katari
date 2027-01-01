package eu.kanade.tachiyomi.source.entry

import app.katari.book.api.BookContentDescriptor
import dev.drewhamilton.poko.Poko

/**
 * Sealed media payload returned by [UnifiedSource.getMedia].
 *
 * The player/reader consumes this value and dispatches to the appropriate renderer.
 */
sealed interface EntryMedia {

    /**
     * Image-based media for manga.
     *
     * @property pages ordered image descriptors consumed by the reader.
     */
    @Poko
    class ImagePages(val pages: List<EntryImagePage>) : EntryMedia

    /**
     * Playback media for anime. The descriptor contains the resolved selection
     * and playable streams; the player picks the best matching stream.
     *
     * @property descriptor resolved playback options and streams.
     */
    @Poko
    class Playback(val descriptor: PlaybackDescriptor) : EntryMedia

    /**
     * Readable book content. The payload describes source-owned resources and
     * data-only access locations; format processors never call the source directly.
     *
     * @property descriptor open format, profile, and protection identifiers used for processor selection.
     * @property publicationKeyOverride optional discriminator when one entry contains multiple publications.
     * @property publicationRevision optional revision of the logical publication, independent of its catalog.
     * @property catalog bounded snapshot of source-known resources.
     * @property hierarchy optional entry-screen grouping hints.
     * @property initialResourceId optional resource selected by this source child.
     * @property initialResourceLocation resolved location for [initialResourceId], when known.
     * @property linkedResources base URL and headers for resources the documents name by URL.
     * @property styleSheets CSS applied to the book's HTML chapters before each chapter's own styles, such as a
     * publisher's styling of its notes and boxes; an EPUB keeps only its own. URLs in it, such as `@font-face` sources,
     * resolve like the chapter's own; downloads keep it with the chapter. At most [MAX_STYLE_SHEET_LENGTH]
     * characters in total.
     */
    @Poko
    class Book(
        val descriptor: BookContentDescriptor,
        val publicationKeyOverride: String? = null,
        val publicationRevision: String? = null,
        val catalog: BookResourceCatalog = BookResourceCatalog(),
        val hierarchy: List<BookResourceHierarchyNode> = emptyList(),
        val initialResourceId: String? = null,
        val initialResourceLocation: BookResourceLocation? = null,
        val linkedResources: BookLinkedResources = BookLinkedResources(),
        val styleSheets: List<String> = emptyList(),
    ) : EntryMedia {
        init {
            require(publicationKeyOverride == null || publicationKeyOverride.isNotBlank()) {
                "publication key override must not be blank"
            }
            require(publicationRevision == null || publicationRevision.isNotBlank()) {
                "publication revision must not be blank"
            }
            require(initialResourceId == null || initialResourceId.isNotBlank()) {
                "initial resource id must not be blank"
            }
            require(initialResourceLocation == null || initialResourceId != null) {
                "an initial resource location requires an initial resource id"
            }
            require(styleSheets.sumOf(String::length) <= MAX_STYLE_SHEET_LENGTH) {
                "style sheets must not exceed $MAX_STYLE_SHEET_LENGTH characters in total"
            }
        }

        companion object {
            const val MAX_STYLE_SHEET_LENGTH = 262_144
        }
    }
}
