package app.katari.upgrade

import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.plusAssign
import tachiyomi.core.common.util.system.logcat

/**
 * The [migrations] this install has yet to run as [versionCode], in their order. They go by the names it remembers, not
 * by the version it last ran as, since builds between two releases may each bring some.
 */
class PendingMigrations(
    migrations: List<Migration>,
    private val versionCode: Int,
    store: PreferenceStore,
) {
    private val lastVersionCode = store.getInt(Preference.appStateKey("last_version_code"), 0)
    private val finished = store.getStringSet(Preference.appStateKey("finished_migrations"), emptySet())
    private val isUpdate = lastVersionCode.get() < versionCode

    private val finishedBefore: Set<String> = when {
        // A new install has nothing older to migrate
        lastVersionCode.get() == 0 -> migrations.names { !it.isAlways }
        finished.isSet() -> finished.get()
        else -> migrations.names { migration -> migration.version?.let { it <= lastVersionCode.get() } == true }
    }

    private val pending = migrations.filter { if (it.isAlways) isUpdate else it.name !in finishedBefore }

    val isEmpty: Boolean
        get() = pending.isEmpty() && !isUpdate

    suspend fun run(graph: MigrationGraph) {
        logcat { "Migrating from ${lastVersionCode.get()} to $versionCode: ${pending.map { it.name }}" }
        finished.set(finishedBefore)
        pending.forEach { migration ->
            // One that fails must not keep the rest from running, nor what starts once they have, such as sync
            try {
                migration(graph)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Migration failed: ${migration.name}" }
            }
            if (!migration.isAlways) finished += migration.name
        }
        if (isUpdate) lastVersionCode.set(versionCode)
    }
}

private fun List<Migration>.names(matching: (Migration) -> Boolean): Set<String> =
    filter(matching).mapTo(mutableSetOf()) { it.name }
