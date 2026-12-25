package eu.kanade.tachiyomi.ui.reader.screen

import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.source.service.SourceFix

/** A short message the reader screen shows. */
internal sealed interface MangaReaderNotice {
    data class Resource(val message: StringResource) : MangaReaderNotice

    /**
     * Text already written out. Its Retry calls [onRetry]; null shows none. [fix], what a source needs of the person
     * first, is offered in its place and followed by the same retry.
     */
    data class Text(
        val message: String,
        val onRetry: (() -> Unit)? = null,
        val fix: SourceFix? = null,
    ) : MangaReaderNotice
}
