package app.katari.sync.ui.arrival

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.sync.ui.SyncUiGraph
import app.katari.sync.ui.choice.settingRows
import app.katari.ui.di.LocalAppUiGraph

/** The rows holding a change the person hasn't seen in the sheet a message opens or on Changed on other devices. */
internal fun List<ArrivedRow>.unseen(): List<ArrivedRow> = filter { row -> row.settings.any { !it.seen } }

/**
 * Whether other devices changed settings here that the person hasn't seen, for a mark on sync's status icon. The rows
 * are only worked out while some change is unseen, since that composes every Settings screen. A change no row tells (a
 * setting this platform doesn't offer, or one that reads as before) counts as seen once found, as nothing will show it,
 * so that work isn't redone on every composition until it expires.
 */
@Composable
fun rememberUnseenArrivals(graph: SyncUiGraph = LocalAppUiGraph.current): Boolean {
    val arrivals = graph.settingArrivals
    val changes by remember(arrivals) { arrivals.changes() }.collectAsState(emptyList())
    if (changes.all { it.seen }) return false
    val rows = arrivedRows(changes, settingRows(), graph.changeLookups)
    val told = rows.flatMapTo(HashSet()) { row -> row.settings.map { it.id } }
    val untold = changes.filter { !it.seen && it.id !in told }
    LaunchedEffect(untold) { arrivals.markSeen(untold) }
    return rows.unseen().isNotEmpty()
}
