package app.katari.entry.interactions.library

import app.katari.entry.interactions.navigation.EntryContinueFeature
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapterCounts
import tachiyomi.domain.entry.model.EntryChapterProgressSummary
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.service.EntryChapterProgress
import tachiyomi.domain.entry.service.EntryLibraryContinueTarget
import tachiyomi.domain.entry.service.EntryLibraryProgressMember
import tachiyomi.domain.entry.service.EntryLibraryProgressResolution
import tachiyomi.domain.entry.service.EntryLibraryProgressSummary

internal class DefaultEntryLibraryProgressFeature(
    private val types: EntryLibraryProgressTypes,
    private val interaction: EntryLibraryProgressInteraction,
    private val continueFeature: EntryContinueFeature,
    private val entryProgressRepository: EntryProgressRepository,
) : EntryLibraryProgressFeature {
    override fun isApplicable(type: EntryType): Boolean = type in types.applicable

    override suspend fun calculateBatch(
        members: List<EntryLibraryProgressMember>,
    ): Map<Long, EntryLibraryProgressResolution> {
        val entries = members.map(EntryLibraryProgressMember::entry).filter { isApplicable(it.type) }
        val progressByEntryId = entryProgressRepository
            .getChapterProgressSummaries(entries.mapTo(mutableSetOf(), Entry::id))
        val canContinueByEntryId = continueFeature.canContinue(entries.filter { it.type in types.continueTarget })

        return members.associate { member ->
            val entry = member.entry
            entry.id to if (!isApplicable(entry.type)) {
                EntryLibraryProgressResolution.Inapplicable(entry.type)
            } else {
                val evidence = interaction.evidence(
                    entry = entry,
                    progress = progressByEntryId[entry.id] ?: EntryChapterProgressSummary.None,
                )
                val continueTarget = when {
                    entry.type !in types.continueTarget -> EntryLibraryContinueTarget.Inapplicable
                    canContinueByEntryId[entry.id] ?: error(
                        "Library progress selected Continue for ${entry.type}, but Continue doesn't apply to it",
                    ) -> EntryLibraryContinueTarget.Available
                    else -> EntryLibraryContinueTarget.NoNext
                }
                buildResolution(entry, member.chapterCounts, member.lastRead, evidence, continueTarget)
            }
        }
    }

    private fun buildResolution(
        entry: Entry,
        chapterCounts: EntryChapterCounts,
        lastRead: Long,
        evidence: EntryLibraryProgressEvidence,
        continueTarget: EntryLibraryContinueTarget,
    ): EntryLibraryProgressResolution {
        return EntryLibraryProgressResolution.Available(
            EntryLibraryProgressSummary(
                totalCount = chapterCounts.total,
                consumedCount = chapterCounts.read,
                hasStarted = chapterCounts.read > 0 || evidence.hasMediaProgress,
                bookmarkCount = chapterCounts.bookmarked.takeIf { entry.type in types.bookmark },
                inProgressItemId = evidence.inProgressItemId,
                inProgressFraction = evidence.inProgressFraction,
                lastRead = maxOf(lastRead, evidence.lastActivityAt),
                continueTarget = continueTarget,
            ),
        )
    }

    override fun merge(
        entryType: EntryType,
        members: List<EntryLibraryProgressSummary>,
        versions: EntryChapterProgress?,
    ): EntryLibraryProgressResolution {
        if (!isApplicable(entryType)) return EntryLibraryProgressResolution.Inapplicable(entryType)
        require(members.isNotEmpty()) { "Cannot merge an empty Library progress group" }

        val inProgress = members.firstOrNull { it.inProgressItemId != null }
        val continueTarget = when {
            entryType !in types.continueTarget -> EntryLibraryContinueTarget.Inapplicable
            members.any { it.continueTarget == EntryLibraryContinueTarget.Available } ->
                EntryLibraryContinueTarget.Available
            else -> EntryLibraryContinueTarget.NoNext
        }
        val bookmarkCount = if (entryType in types.bookmark) {
            members.sumOf { member ->
                checkNotNull(member.bookmarkCount) {
                    "Library progress Bookmark behavior selected $entryType without bookmark summary evidence"
                }
            }
        } else {
            null
        }

        val consumedCount = versions?.readCount?.toLong()
            ?: members.sumOf(EntryLibraryProgressSummary::consumedCount)
        return EntryLibraryProgressResolution.Available(
            EntryLibraryProgressSummary(
                totalCount = versions?.let { consumedCount + it.unreadCount }
                    ?: members.sumOf(EntryLibraryProgressSummary::totalCount),
                consumedCount = consumedCount,
                hasStarted = members.any(EntryLibraryProgressSummary::hasStarted),
                bookmarkCount = bookmarkCount,
                inProgressItemId = inProgress?.inProgressItemId,
                inProgressFraction = inProgress?.inProgressFraction,
                lastRead = members.maxOf(EntryLibraryProgressSummary::lastRead),
                continueTarget = continueTarget,
            ),
        )
    }
}

/** The types each Library progress capability applies to, read from the providers the type modules contribute. */
internal class EntryLibraryProgressTypes(
    val applicable: Set<EntryType>,
    val continueTarget: Set<EntryType>,
    val bookmark: Set<EntryType>,
)
