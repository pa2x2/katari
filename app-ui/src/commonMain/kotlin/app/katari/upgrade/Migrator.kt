package app.katari.upgrade

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

object Migrator {

    private var running: Job? = null
    val scope = CoroutineScope(Dispatchers.IO + Job())

    val isRunning: Boolean
        get() = running?.isCompleted == false

    fun start(pending: PendingMigrations, graph: MigrationGraph) {
        if (pending.isEmpty) return
        running = scope.launch { pending.run(graph) }
    }

    suspend fun await() {
        running?.join()
    }
}
