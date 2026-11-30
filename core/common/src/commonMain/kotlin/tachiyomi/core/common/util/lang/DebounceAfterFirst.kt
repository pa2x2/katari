package tachiyomi.core.common.util.lang

import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration

/**
 * [debounce], except that the first value passes straight through: a screen shows what it loads as soon as it has it,
 * and only the changes that follow wait for a burst of them to settle.
 */
@OptIn(FlowPreview::class)
fun <T> Flow<T>.debounceAfterFirst(timeout: Duration): Flow<T> = flow {
    var first = true
    emitAll(
        debounce {
            if (first) {
                first = false
                Duration.ZERO
            } else {
                timeout
            }
        },
    )
}
