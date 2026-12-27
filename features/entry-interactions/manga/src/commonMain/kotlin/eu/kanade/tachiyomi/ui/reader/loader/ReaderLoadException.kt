package eu.kanade.tachiyomi.ui.reader.loader

import app.katari.entry.interactions.viewer.arrival.ChapterDownloadRequest
import app.katari.entry.interactions.viewer.missingsource.ViewedMissingSource
import tachiyomi.domain.source.service.SourceFix
import tachiyomi.domain.source.service.WordedError

internal class ReaderLoadException(
    message: String,
    val canRetry: Boolean,
    cause: Throwable? = null,
    /** The chapter's source, when it couldn't load for want of it. */
    val missingSource: ViewedMissingSource? = null,
    /** What the chapter's source needs of the person before it answers. */
    val fix: SourceFix? = null,
    /** The download the chapter waits for, which the person hasn't agreed to yet. */
    val neededDownload: ChapterDownloadRequest? = null,
) : RuntimeException(message, cause), WordedError
