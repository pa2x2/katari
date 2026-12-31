package app.katari.entry.interactions.book.document.preparation.bookfile

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Runs [convert] on every document of a book, several at a time, and returns the results in the order of the documents.
 * [onProgress] gets the share done so far, 0..1, and never goes back.
 */
internal suspend fun <T, R> List<T>.convertDocuments(
    onProgress: (Float) -> Unit,
    convert: suspend (T) -> R,
): List<R> = coroutineScope {
    val places = Semaphore(DOCUMENTS_AT_ONCE)
    map { document -> async { places.withPermit { convert(document) } } }.mapIndexed { index, conversion ->
        onProgress(index.toFloat() / size)
        conversion.await()
    }
}

// Each holds a whole document and its parsed tree in memory while it is converted
private const val DOCUMENTS_AT_ONCE = 4
