package app.katari.library.update.planning

import tachiyomi.domain.entry.service.nextupdate.FetchInterval
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.update.model.EntryUpdateDecisionReason
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** When automatic updates check one library title next. */
sealed interface NextAutomaticCheck {
    /** Nothing checks the title by itself, as neither the library nor its categories are updated automatically. */
    data object Off : NextAutomaticCheck

    /** @param waitsForRelease whether an update before then leaves the title out as its release isn't near yet. */
    data class At(val time: Instant, val waitsForRelease: Boolean) : NextAutomaticCheck

    /** Every automatic update leaves the title out for [reason]. */
    data class Never(val reason: EntryUpdateDecisionReason) : NextAutomaticCheck

    /** Plans the coming automatic updates one by one until one of them checks the title. */
    class Finder(
        private val planner: LibraryUpdatePlanner,
        private val settingsReader: LibraryUpdateSettings.Reader,
        private val contextReader: LibraryUpdatePlanningContext.Reader,
    ) {
        /** @param nextRunAt when the next automatic update starts, or null when none is scheduled. */
        suspend fun find(item: LibraryItem, nextRunAt: Instant?): NextAutomaticCheck {
            if (nextRunAt == null) return Off
            val settings = settingsReader.read(nextRunAt.toEpochMilliseconds())
            val period = settings.schedulePeriodHours?.hours ?: return Off
            val runs = generateSequence(nextRunAt) { it + period }.takeWhile { it <= nextRunAt + LOOKAHEAD }
            val reasons = mutableSetOf<EntryUpdateDecisionReason>()
            for (context in contextReader.readAll(runs)) {
                val decision = planner.plan(
                    request = LibraryUpdateRequest.FollowRules(automatic = true),
                    items = listOf(item),
                    settings = settings,
                    context = context,
                ).single()
                when (decision) {
                    is LibraryUpdateDecision.Check -> return At(
                        time = Instant.fromEpochMilliseconds(context.now),
                        waitsForRelease = EntryUpdateDecisionReason.OUTSIDE_RELEASE_PERIOD in reasons,
                    )
                    is LibraryUpdateDecision.Leave -> {
                        if (!decision.reason.passesWithTime) return Never(decision.reason)
                        reasons += decision.reason
                    }
                }
            }
            // Never due within the longest interval means the title's own categories are left to manual updates
            return Off
        }
    }

    private companion object {
        /** Past the furthest a release is predicted and the longest interval a category can have, a week. */
        val LOOKAHEAD = (FetchInterval.MAX_INTERVAL + 14).days
    }
}

/** Whether a later update checks a title left out for this reason without anything about it changing. */
val EntryUpdateDecisionReason.passesWithTime: Boolean
    get() = this == EntryUpdateDecisionReason.OUTSIDE_RELEASE_PERIOD || this == EntryUpdateDecisionReason.NOT_DUE
