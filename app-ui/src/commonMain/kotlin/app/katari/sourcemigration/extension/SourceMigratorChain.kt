package app.katari.sourcemigration.extension

import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SourceMigrator
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.adapter.toSEntry
import tachiyomi.domain.entry.model.Entry

/**
 * An extension's migrators in the order entries go through them: each entry passes every one above the version it went
 * through before, as the earlier ones left it. [providedElsewhere] are the sources other extensions provide, whose
 * entries stay out of it.
 */
internal class SourceMigratorChain(
    migrators: List<SourceMigrator>,
    ownSourceIds: Set<Long>,
    providedElsewhere: Set<Long>,
) {
    private val steps = migrators
        .filter { it.sourceId in ownSourceIds }
        .sortedBy(SourceMigrator::version)
        .map { Step(it, it.fromSourceIds - providedElsewhere + it.sourceId) }

    /** The sources whose entries can go through it. */
    val sourceIds: Set<Long> = steps.flatMapTo(HashSet(), Step::sourceIds)

    val version: Int = steps.maxOfOrNull { it.migrator.version } ?: 0

    /**
     * Takes [entries], each with the version it went through before, along the migrators without changing the library.
     * An entry whose migrator failed stops before it, so it goes through that one again the next time.
     */
    suspend fun run(entries: List<Pair<Entry, Int>>): List<Result> {
        val travelers = entries.map { (entry, version) -> Traveler(entry, version) }
        steps.forEach { step ->
            val offered = travelers.filter { traveler ->
                traveler.isRunning && step.migrator.version > traveler.formerVersion &&
                    traveler.sourceId in step.sourceIds
            }
            if (offered.isNotEmpty()) step.take(offered)
            travelers.filter(Traveler::isRunning).forEach { it.version = maxOf(it.version, step.migrator.version) }
        }
        return travelers.map { Result(it.entry, it.sourceId, it.series, it.version) }
    }

    private suspend fun Step.take(travelers: List<Traveler>) {
        val results = try {
            migrator.migrate(travelers.map { SourceMigrator.Entry(it.sourceId, it.series) }).also {
                check(it.size == travelers.size) { "Returned ${it.size} entries for ${travelers.size}" }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) {
                "Source migrator ${migrator.version} of source ${migrator.sourceId} failed"
            }
            travelers.forEach { it.isRunning = false }
            return
        }
        travelers.zip(results).forEach { (traveler, result) ->
            if (result == null) return@forEach
            val series = result.completedFrom(traveler.series)
            if (series == null) {
                logcat(LogPriority.ERROR) {
                    "Source migrator ${migrator.version} of source ${migrator.sourceId} returned an entry without URL"
                }
                traveler.isRunning = false
            } else {
                traveler.sourceId = migrator.sourceId
                traveler.series = series
            }
        }
    }

    /** Only the URL is asked of a migrator, so what every entry needs comes from [former]; null without a URL. */
    private fun SEntry.completedFrom(former: SEntry): SEntry? {
        if (textOrNull { url } == null) return null
        if (textOrNull { title } == null) title = former.title
        type = former.type
        return this
    }

    // Reading what an extension never set throws
    private fun textOrNull(read: () -> String): String? = try {
        read().ifBlank { null }
    } catch (_: UninitializedPropertyAccessException) {
        null
    }

    /** [entry] as the series [series] of the source [sourceId], after the migrators up to [version]. */
    data class Result(val entry: Entry, val sourceId: Long, val series: SEntry, val version: Int) {
        val isMoved: Boolean get() = sourceId != entry.source || series.url != entry.url
    }

    private class Step(val migrator: SourceMigrator, val sourceIds: Set<Long>)

    private class Traveler(val entry: Entry, val formerVersion: Int) {
        var sourceId = entry.source
        var series = entry.toSEntry()
        var version = formerVersion
        var isRunning = true
    }
}
