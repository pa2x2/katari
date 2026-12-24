package app.katari.library.update.report

import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.update.model.EntryUpdateDecisionReason
import tachiyomi.domain.library.update.model.EntryUpdateOutcome
import tachiyomi.domain.library.update.model.EntryUpdateStatus
import tachiyomi.domain.library.update.model.LibraryUpdateRun

/**
 * What the latest library update did, grouped the way the report shows it.
 *
 * Entries checked on their own afterwards, by a later update of part of the library, are listed apart from the update's
 * as [checkedSeparately]. Those such an update left out again stay among the update's with the later reason.
 *
 * Failures that keep happening are separated from one-off ones because they need a fix rather than a retry. When most
 * of one source's checks failed with the same error, they are one problem with the source and are listed once. When
 * one error is behind most of the failures across several sources, such as the device being offline, the cause lies
 * outside the sources, and those failures are listed once as the [sharedFailure].
 *
 * Entries left out because their source was paused are listed by source, so each source can be resumed from the report.
 * Entries of a still paused source that were checked after the run stay with it, so checking whether a source is back
 * doesn't take away the way to resume it.
 */
data class LibraryUpdateReport(
    val run: LibraryUpdateRun,
    /** Its entries are listed nowhere else. */
    val sharedFailure: SharedFailure?,
    val failingSources: List<FailingSource>,
    val failingRepeatedly: List<Item>,
    val failed: List<Item>,
    val newChapters: List<Item>,
    val noChanges: List<Item>,
    val skipped: Map<EntryUpdateDecisionReason, List<Item>>,
    val notChecked: Map<EntryUpdateDecisionReason, List<Item>>,
    /** Their entries are listed nowhere else. */
    val pausedSources: List<PausedSource>,
    /** Entries the update checked, whatever came of it, without the ones checked again since. */
    val checked: Int,
    /** Null when nothing was checked on its own since. */
    val checkedSeparately: CheckedSeparately?,
) {
    val skippedCount: Int
        get() = skipped.values.sumOf { it.size }

    data class Item(val entry: Entry, val status: EntryUpdateStatus)

    /** The entries checked on their own, with failures collapsed as the update's are. */
    data class CheckedSeparately(
        val sharedFailure: SharedFailure?,
        val failingSources: List<FailingSource>,
        /** The rest, newest check first. */
        val items: List<Item>,
        /** Entries without changes too many to list one by one, such as after checking everything that was skipped. */
        val noChanges: List<Item>,
    ) {
        val count: Int
            get() = sharedFailure?.items.orEmpty().size + failingSources.sumOf { it.items.size } +
                items.size + noChanges.size
    }

    data class FailingSource(val sourceId: Long, val error: String?, val items: List<Item>) {
        val isFailingRepeatedly: Boolean
            get() = items.all { it.status.isFailingRepeatedly }
    }

    /** Failures of entries on [sources] different sources that all ended with [error]. */
    data class SharedFailure(val error: String, val sources: Int, val items: List<Item>)

    data class PausedSource(val sourceId: Long, val items: List<Item>) {
        /** The entries checked after the run, such as by checking the source while it stays paused. */
        val checked: List<Item>
            get() = items.filter { it.status.outcome in CHECKED_OUTCOMES }
    }

    companion object {
        private const val SOURCE_COLLAPSE_MINIMUM = 3
        private const val NO_CHANGES_LISTED_MAXIMUM = 3

        /**
         * @param entries the entries the statuses belong to; statuses of entries no longer around are dropped.
         * @param pausedSourceIds the sources paused now.
         */
        fun build(
            run: LibraryUpdateRun,
            statuses: List<EntryUpdateStatus>,
            entries: Map<Long, Entry>,
            pausedSourceIds: Set<Long>,
        ): LibraryUpdateReport {
            val allItems = statuses
                .filter { it.decidedAt >= run.startedAt }
                .mapNotNull { status -> entries[status.entryId]?.let { Item(it, status) } }
                .sortedBy { it.entry.title.lowercase() }
            val (checkedLater, ofRun) = allItems
                .partition { it.status.decidedAt > run.startedAt && it.status.outcome in CHECKED_OUTCOMES }
            val (checkedWhilePaused, separate) = checkedLater.partition { it.entry.source in pausedSourceIds }
            val (leftOutPaused, items) = ofRun
                .partition { it.status.reason == EntryUpdateDecisionReason.SOURCE_OFF }
            val pausedItems = (leftOutPaused + checkedWhilePaused).sortedBy { it.entry.title.lowercase() }
            val byOutcome = items.groupBy { it.status.outcome }
            val failures = failuresOf(items)
            val (failingRepeatedly, failedOnce) = failures.rest.partition { it.status.isFailingRepeatedly }

            return LibraryUpdateReport(
                run = run,
                sharedFailure = failures.shared,
                failingSources = failures.sources,
                failingRepeatedly = failingRepeatedly,
                failed = failedOnce,
                newChapters = byOutcome[EntryUpdateOutcome.NEW_CHAPTERS].orEmpty(),
                noChanges = byOutcome[EntryUpdateOutcome.NO_CHANGES].orEmpty(),
                skipped = byOutcome[EntryUpdateOutcome.SKIPPED].orEmpty().groupByReason(),
                notChecked = byOutcome[EntryUpdateOutcome.NOT_CHECKED].orEmpty().groupByReason(),
                pausedSources = pausedItems
                    .groupBy { it.entry.source }
                    .map { (sourceId, group) -> PausedSource(sourceId, group) },
                checked = ofRun.count { it.status.outcome in CHECKED_OUTCOMES },
                checkedSeparately = separate.takeIf { it.isNotEmpty() }?.let(::checkedSeparatelyOf),
            )
        }

        private fun checkedSeparatelyOf(items: List<Item>): CheckedSeparately {
            val failures = failuresOf(items)
            val noChanges = items.filter { it.status.outcome == EntryUpdateOutcome.NO_CHANGES }
                .takeIf { it.size > NO_CHANGES_LISTED_MAXIMUM }
                .orEmpty()
            val elsewhere = noChanges + failures.collapsed
            return CheckedSeparately(
                sharedFailure = failures.shared,
                failingSources = failures.sources,
                items = (items - elsewhere.toSet()).sortedByDescending { it.status.decidedAt },
                noChanges = noChanges,
            )
        }

        /** The failures among [items], the ones with one cause collapsed into it. */
        private fun failuresOf(items: List<Item>): Failures {
            val checkedPerSource = items
                .filter { it.status.outcome in CHECKED_OUTCOMES }
                .groupingBy { it.entry.source }
                .eachCount()
            val allFailed = items.filter { it.status.outcome == EntryUpdateOutcome.FAILED }
            val shared = sharedFailureOf(allFailed)
            val failed = allFailed - shared?.items.orEmpty().toSet()
            val sources = failed
                .groupBy { it.entry.source to it.status.error }
                .filter { (key, group) ->
                    group.size >= SOURCE_COLLAPSE_MINIMUM && group.size * 2 > (checkedPerSource[key.first] ?: 0)
                }
                .map { (key, group) -> FailingSource(sourceId = key.first, error = key.second, items = group) }
            return Failures(shared, sources, rest = failed - sources.flatMap { it.items }.toSet())
        }

        private fun sharedFailureOf(failed: List<Item>): SharedFailure? {
            val (error, items) = failed
                .mapNotNull { item -> item.status.error?.let { it to item } }
                .groupBy({ it.first }, { it.second })
                .maxByOrNull { it.value.size }
                ?: return null
            val sources = items.distinctBy { it.entry.source }.size
            val isShared = sources > 1 && items.size >= SOURCE_COLLAPSE_MINIMUM && items.size * 2 > failed.size
            return SharedFailure(error, sources, items).takeIf { isShared }
        }

        private val CHECKED_OUTCOMES = setOf(
            EntryUpdateOutcome.NEW_CHAPTERS,
            EntryUpdateOutcome.NO_CHANGES,
            EntryUpdateOutcome.FAILED,
        )

        private fun List<Item>.groupByReason(): Map<EntryUpdateDecisionReason, List<Item>> {
            return mapNotNull { item -> item.status.reason?.let { it to item } }
                .groupBy({ it.first }, { it.second })
                .toSortedMap(compareBy { it.ordinal })
        }
    }

    private class Failures(val shared: SharedFailure?, val sources: List<FailingSource>, val rest: List<Item>) {
        val collapsed: List<Item>
            get() = shared?.items.orEmpty() + sources.flatMap { it.items }
    }
}
