package app.katari.sync.ui.choice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.ui.status.rememberSyncStatus
import app.katari.ui.di.LocalAppUiGraph

/** Which groups of the open profile's data this device syncs, so a dialog can say what it asks about reaches others. */
@Composable
fun rememberOpenProfileSyncs(): (DataGroup) -> Boolean {
    val graph = LocalAppUiGraph.current
    val linked = rememberSyncStatus()?.link is SyncStatus.Link.Linked
    val openProfile by graph.profileManager.activeProfile.collectAsState()
    val choices by remember(graph) { graph.syncPreferences.choicesChanges() }
        .collectAsState(graph.syncPreferences.choices())
    val syncsProfile = linked && openProfile?.let { choices.syncsProfile(it.uuid) } == true
    return { group -> syncsProfile && choices.syncs(group) }
}
