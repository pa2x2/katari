package eu.kanade.tachiyomi.extension.kind

import eu.kanade.tachiyomi.source.adapter.asEntryMigrators
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SourceMigrator
import eu.kanade.tachiyomi.source.entry.SourceMigrators
import eu.kanade.tachiyomi.source.failure.runExtensionCode
import eu.kanade.tachiyomi.source.SourceMigrators as LegacySourceMigrators

/**
 * The migrators of the class [className] of a package. The class is only loaded when they are asked for, so one that
 * can't be costs the extension its migrators and not its sources, and every call into it is contained.
 */
internal class PackageMigrators(private val className: String, private val classLoader: ClassLoader) : SourceMigrators {
    override fun createMigrators(): List<SourceMigrator> = runExtensionCode {
        val migrators = when (val obj = newInstance(className, classLoader)) {
            is SourceMigrators -> obj
            is LegacySourceMigrators -> obj.asEntryMigrators()
            else -> throw Exception("Unknown migrator class type: ${obj.javaClass}")
        }
        migrators.createMigrators().map(::ContainedMigrator)
    }
}

private class ContainedMigrator(private val migrator: SourceMigrator) : SourceMigrator {
    override val version = migrator.version
    override val sourceId = migrator.sourceId
    override val fromSourceIds = migrator.fromSourceIds

    override suspend fun migrate(entries: List<SourceMigrator.Entry>): List<SEntry?> =
        runExtensionCode { migrator.migrate(entries) }
}
