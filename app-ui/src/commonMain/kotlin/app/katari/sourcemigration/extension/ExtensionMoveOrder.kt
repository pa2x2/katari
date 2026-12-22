package app.katari.sourcemigration.extension

/** Moves in an order each can run in, and the ones that wait for each other in a circle and so can't. */
internal class ExtensionMoveOrder<T>(val ordered: List<T>, val circular: List<T>)

/**
 * Puts a move onto an entry that itself moves away after that one's own move, so what arrives doesn't leave with it.
 */
internal fun <T> List<T>.inMoveOrder(sourceId: (T) -> Long, targetId: (T) -> Long): ExtensionMoveOrder<T> {
    val ordered = mutableListOf<T>()
    var waiting = this
    while (waiting.isNotEmpty()) {
        val leaving = waiting.mapTo(HashSet(), sourceId)
        val (blocked, free) = waiting.partition { targetId(it) in leaving }
        if (free.isEmpty()) break
        ordered += free
        waiting = blocked
    }
    return ExtensionMoveOrder(ordered, waiting)
}
