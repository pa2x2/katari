package app.katari.entry.interactions.failure

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps one notification of everything that failed, which only something newly failed brings back: [show] gets all of
 * it then, and returns false to be asked again with the next change. Once some is retried or removed the notification
 * counts too many, and [withdraw] takes it away, as showing it again with fewer would alert again.
 *
 * @param key tells a failure from the others and from the same thing failing for another reason.
 * @param tellsFirst whether what had failed before this started is told of too.
 */
internal suspend fun <T> Flow<List<T>>.tellFailures(
    key: (T) -> Any,
    tellsFirst: Boolean,
    show: suspend (List<T>) -> Boolean,
    withdraw: () -> Unit,
) {
    var told: Set<Any>? = if (tellsFirst) emptySet() else null
    distinctUntilChanged().conflate().collect { failed ->
        val keys = failed.mapTo(HashSet(), key)
        val before = told ?: keys
        val isTold = when {
            keys.any { it !in before } -> show(failed)
            else -> {
                if (keys.size < before.size) withdraw()
                true
            }
        }
        if (isTold) told = keys
        // What fails for one reason, such as a source or server that is down, fails one right after the other
        delay(INTERVAL)
    }
}

private val INTERVAL = 1.seconds
