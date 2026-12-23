package eu.kanade.tachiyomi.ui.reader.loader

import tachiyomi.domain.source.service.WordedError

internal class ReaderLoadException(
    message: String,
    val canRetry: Boolean,
    cause: Throwable? = null,
) : RuntimeException(message, cause), WordedError
