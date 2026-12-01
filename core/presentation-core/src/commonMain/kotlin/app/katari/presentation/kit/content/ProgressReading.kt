package app.katari.presentation.kit.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlin.time.Duration.Companion.seconds

/**
 * What accessibility services read of a [text] that follows work under way, such as a sync's percent: the text as it
 * was at most [READ_EVERY] ago, while the screen shows every change. Services that wait for a screen to stop changing,
 * as UI automation does, find it settled, and a screen reader isn't told of every step.
 */
@Composable
internal fun progressReading(text: String): String {
    val latest by rememberUpdatedState(text)
    var read by remember { mutableStateOf(text) }
    LaunchedEffect(Unit) {
        snapshotFlow { latest }.conflate().collect {
            read = it
            delay(READ_EVERY)
        }
    }
    return read
}

private val READ_EVERY = 2.seconds
