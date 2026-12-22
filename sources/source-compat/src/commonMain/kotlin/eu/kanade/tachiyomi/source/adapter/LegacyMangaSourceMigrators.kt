package eu.kanade.tachiyomi.source.adapter

import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SourceMigrator
import eu.kanade.tachiyomi.source.entry.SourceMigrators
import eu.kanade.tachiyomi.source.SourceMigrator as LegacySourceMigrator
import eu.kanade.tachiyomi.source.SourceMigrators as LegacySourceMigrators

/** The migrators of a tachiyomix extension as the Entry SDK's. */
fun LegacySourceMigrators.asEntryMigrators(): SourceMigrators = object : SourceMigrators {
    override fun createMigrators(): List<SourceMigrator> = this@asEntryMigrators().map(::LegacySourceMigratorAdapter)
}

private class LegacySourceMigratorAdapter(private val migrator: LegacySourceMigrator) : SourceMigrator {
    override val version: Int get() = migrator.version
    override val sourceId: Long get() = migrator.sourceId
    override val fromSourceIds: Set<Long> get() = migrator.fromSourceIds

    override suspend fun migrate(entries: List<SourceMigrator.Entry>): List<SEntry?> =
        migrator.migrate(entries.map { LegacySourceMigrator.Entry(it.sourceId, it.entry.toSManga()) })
            .mapIndexed { index, manga -> manga?.toSEntry(fallback = entries.getOrNull(index)?.entry) }
}
