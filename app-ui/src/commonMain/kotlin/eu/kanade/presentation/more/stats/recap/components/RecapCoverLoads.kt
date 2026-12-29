package eu.kanade.presentation.more.stats.recap.components

import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** The covers of a page that haven't been drawn yet, so the page is only captured once they are. */
internal class RecapCoverLoads {
    private val loading = mutableStateSetOf<Any>()

    fun started(cover: Any) {
        loading += cover
    }

    fun settled(cover: Any) {
        loading -= cover
    }

    /** Waits for the covers, but not for ever: one that hangs is shared as its placeholder. */
    suspend fun await() {
        withTimeoutOrNull(LONGEST_WAIT) { snapshotFlow { loading.isEmpty() }.first { it } }
    }
}

private val LONGEST_WAIT = 5.seconds
