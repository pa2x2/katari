package eu.kanade.tachiyomi.ui.reader.loader

import app.katari.entry.interactions.viewer.missingsource.ViewedMissingSource
import tachiyomi.domain.source.service.WordedError

internal class ReaderLoadException(
    message: String,
    val canRetry: Boolean,
    cause: Throwable? = null,
    /** The chapter's source, when it couldn't load for want of it. */
    val missingSource: ViewedMissingSource? = null,
) : RuntimeException(message, cause), WordedError
