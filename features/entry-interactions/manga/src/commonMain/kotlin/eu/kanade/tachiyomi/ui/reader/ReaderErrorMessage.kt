package eu.kanade.tachiyomi.ui.reader

import eu.kanade.tachiyomi.ui.reader.loader.ReaderLoadException

/** The error as the reader shows it: its message, after its class's name unless that says nothing more. */
val Throwable.readerFormattedMessage: String
    get() = when (val className = this::class.simpleName) {
        null, "Exception", "IOException", ReaderLoadException::class.simpleName -> message ?: className.orEmpty()
        else -> "$className: $message"
    }
