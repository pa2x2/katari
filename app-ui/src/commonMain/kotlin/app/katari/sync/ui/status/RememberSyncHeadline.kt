package app.katari.sync.ui.status

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.ui.SyncUiGraph
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.util.rememberCurrentTime
import kotlin.time.Duration.Companion.seconds

@Composable
fun rememberSyncStatus(graph: SyncUiGraph = LocalAppUiGraph.current): SyncStatus? {
    val status by graph.syncStatusState.status.collectAsState()
    return status
}

/** The headline of [status], read again as time passes: a server is trouble only once long unreachable. */
@Composable
fun rememberSyncHeadline(status: SyncStatus? = rememberSyncStatus()): SyncHeadline? {
    if (status == null) return null
    return status.headline(rememberCurrentTime(every = 30.seconds).toEpochMilliseconds())
}
