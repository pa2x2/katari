package app.katari.sync.ui.signin

import app.katari.sync.client.account.AfterJoin
import app.katari.sync.ui.firstsync.FirstSyncScreen
import app.katari.sync.ui.serveruse.ServerUseScreen
import cafe.adriel.voyager.navigator.Navigator

/** A screen that opens signing in or linking, such as the Sync page or the first-run guide; joining returns to it. */
interface SyncJoinOrigin

/**
 * Leaves the screens of signing in or linking for the screen they were opened from, and goes on to what the device
 * asks next: whether it syncs or only keeps backups (D017), or the first-sync choices it has to make, so joining never
 * stops short of them (D027).
 */
internal fun Navigator.leaveJoined(joined: SyncJoinViewModel.JoinState.Joined) {
    popUntil { it is SyncJoinOrigin }
    when (joined.next) {
        AfterJoin.SYNCING -> Unit
        AfterJoin.FIRST_SYNC_CHOICES -> push(FirstSyncScreen())
        AfterJoin.ASKS_USE -> push(ServerUseScreen())
    }
}
