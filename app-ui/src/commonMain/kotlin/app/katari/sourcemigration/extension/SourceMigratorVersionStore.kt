package app.katari.sourcemigration.extension

import tachiyomi.data.DatabaseHandler

/** The highest version of each extension's source migrators the entries went through on this device. */
internal class SourceMigratorVersionStore(private val handler: DatabaseHandler) {
    /** Versions by entry id; an entry that went through none has no value. */
    suspend fun versions(profileId: Long, packageName: String): Map<Long, Int> {
        return handler.awaitList { source_migrator_versionsQueries.versionsByPackage(profileId, packageName) }
            .associate { it.entry_id to it.version.toInt() }
    }

    /** Records [versions] by entry id, where a higher one recorded before stays. */
    suspend fun raise(packageName: String, versions: Map<Long, Int>) {
        if (versions.isEmpty()) return
        handler.await(inTransaction = true) {
            versions.forEach { (entryId, version) ->
                source_migrator_versionsQueries.raise(entryId, packageName, version.toLong())
            }
        }
    }
}
