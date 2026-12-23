package eu.kanade.tachiyomi.ui.reader.screen

import dev.icerock.moko.resources.StringResource

/** A short message the reader screen shows. */
internal sealed interface MangaReaderNotice {
    data class Resource(val message: StringResource) : MangaReaderNotice

    /** Text already written out. Its Retry calls [onRetry]; null shows none. */
    data class Text(val message: String, val onRetry: (() -> Unit)? = null) : MangaReaderNotice
}
