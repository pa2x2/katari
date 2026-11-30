package eu.kanade.tachiyomi.data.backup.destination

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** Every backup destination of this build, in the order the settings and restore lists show them. */
@Inject
@SingleIn(AppScope::class)
class BackupDestinations(destinations: Set<BackupDestination>) {
    val all: List<BackupDestination> = destinations.sortedBy { it.id }

    operator fun get(id: String): BackupDestination? = all.firstOrNull { it.id == id }
}
