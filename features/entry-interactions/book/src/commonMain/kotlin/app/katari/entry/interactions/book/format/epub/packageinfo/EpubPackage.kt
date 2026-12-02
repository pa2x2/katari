package app.katari.entry.interactions.book.format.epub.packageinfo

import app.katari.entry.interactions.book.publication.BookReadingDirection
import app.katari.entry.interactions.book.publication.BookWritingMode

internal data class EpubPackage(
    val packageResource: String,
    val manifest: Map<String, EpubManifestItem>,
    val documents: List<EpubManifestItem>,
    val readingOrder: List<EpubManifestItem>,
    val navigationResource: EpubManifestItem?,
    val legacyNavigationResource: EpubManifestItem?,
    val uniqueIdentifier: String?,
    val resourceProtectionAlgorithms: Map<String, String>,
    val languages: List<String>,
    /** The spine's `page-progression-direction`; null where it declares none. */
    val pageProgression: BookReadingDirection?,
    /** The `primary-writing-mode` its metadata declares; null where it declares none. */
    val primaryWritingMode: BookWritingMode?,
)
