package eu.kanade.presentation.entry.cover

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.child.EntryChildListFeature
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.EntryChildProgressRequest
import app.katari.entry.interactions.child.EntryChildProgressResult
import app.katari.entry.interactions.child.resolve
import app.katari.entry.interactions.media.EntryViewerSettingsFeature
import app.katari.entry.interactions.navigation.EntryContinueFeature
import app.katari.entry.interactions.navigation.EntryContinueTargetResult
import app.katari.entry.interactions.presentation.EntryTypePresentation
import app.katari.entry.interactions.presentation.EntryTypePresentationFeature
import app.katari.entry.ui.cover.CoverInsides
import app.katari.entry.ui.length.minutesLeft
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.entry.viewer.settings.ViewerSettingsCategory
import app.katari.presentation.kit.surface.CoverBinding
import app.katari.presentation.kit.surface.CoverInside
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.entry.entryTypePresentation
import kotlinx.coroutines.flow.first
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entry.interactor.GetLibraryEntries
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryCover
import tachiyomi.domain.entry.model.numberLabel
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.service.EntryChildOwnershipResolutionPort
import tachiyomi.domain.entry.service.EntryLibraryProgressSummary
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource

/** Says the same of a title wherever its cover shows: what the resume button would open, and how much is left. */
@Inject
class LibraryCoverInsides(
    private val context: PlatformContext,
    private val entryRepository: EntryRepository,
    private val childOwnership: EntryChildOwnershipResolutionPort,
    private val getLibraryEntries: GetLibraryEntries,
    private val continueFeature: EntryContinueFeature,
    private val childListFeature: EntryChildListFeature,
    private val typePresentation: EntryTypePresentationFeature,
    private val viewerSettings: EntryViewerSettingsFeature,
    private val viewerSettingBinder: ViewerSettingBinder,
) : CoverInsides {
    override suspend fun of(cover: EntryCover): CoverInside? = withIOContext {
        val item = libraryItem(cover.entryId) ?: return@withIOContext null
        val summary = item.availableProgressSummary?.takeIf { it.totalCount > 0 } ?: return@withIOContext null
        val next = (continueFeature.nextTarget(item.entry) as? EntryContinueTargetResult.Available)?.chapter
        val presentation = item.entry.type.entryTypePresentation(typePresentation)
        val words = when {
            next == null -> finished(summary, presentation, item.isSingleTitle)
            item.isSingleTitle -> single(item.entry, next)
            else -> Words(
                lead = next.numberLabel?.let { context.stringResource(presentation.childNumberShortLabel, it) }
                    ?: next.name,
                note = if (summary.hasStarted) {
                    unread(summary, presentation)
                } else {
                    context.stringResource(MR.strings.title_not_started)
                },
            )
        }
        CoverInside(words.lead, words.note, summary.share(), binding(item.entry))
    }

    /** The library's title that [entryId] shows as, which for one of a merge's titles is the whole merge. */
    private suspend fun libraryItem(entryId: Long): LibraryItem? {
        val entry = entryRepository.getEntryById(entryId) ?: return null
        val members = childOwnership.resolveChildOwnership(entry.profileId, entry.id).orderedOwners.map(Entry::id)
        return getLibraryEntries.subscribe(members.ifEmpty { listOf(entry.id) }).first().firstOrNull()
    }

    private fun finished(
        summary: EntryLibraryProgressSummary,
        presentation: EntryTypePresentation,
        isSingleTitle: Boolean,
    ): Words = when {
        // What is left is hidden from the title's list, so nothing comes next though it isn't finished
        summary.unconsumedCount > 0 -> Words(unread(summary, presentation))
        isSingleTitle -> Words(context.stringResource(MR.strings.title_done))
        else -> {
            val count = summary.totalCount.toInt()
            Words(
                lead = context.stringResource(MR.strings.title_done),
                note = context.pluralStringResource(presentation.childCountPlural, count, count),
            )
        }
    }

    private suspend fun single(entry: Entry, chapter: EntryChapter): Words {
        val progress = childListFeature.progressLabels(EntryChildProgressRequest(entry, listOf(chapter)))
        val label = (progress as? EntryChildProgressResult.Available)?.labels?.first()?.get(chapter.id)
            ?: return Words(context.stringResource(MR.strings.title_not_started))
        val left = (label as? EntryChildProgressLabel.Playback)
            ?.let { playback -> playback.durationMs?.minus(playback.positionMs) }
            ?.let(::minutesLeft)
        return Words(
            lead = left?.let {
                context.pluralStringResource(MR.plurals.minutes_left, it, it)
            } ?: label.resolve(context),
            note = context.stringResource(MR.strings.action_resume),
        )
    }

    private fun unread(summary: EntryLibraryProgressSummary, presentation: EntryTypePresentation): String {
        val count = summary.unconsumedCount.toInt()
        return context.pluralStringResource(presentation.unconsumedCountPlural, count, count)
    }

    private suspend fun binding(entry: Entry): CoverBinding {
        val viewers = viewerSettings.destinations.filter { it.type == entry.type }.map { it.settings }
        return when {
            viewers.any { it.category == ViewerSettingsCategory.PLAYER } -> CoverBinding.None
            viewers.any { it.turnsRightToLeft(entry.id, viewerSettingBinder) } -> CoverBinding.Right
            else -> CoverBinding.Left
        }
    }
}

private class Words(val lead: String, val note: String? = null)

/** How much of the title is read or watched, counting the part of the chapter that is open. */
private fun EntryLibraryProgressSummary.share(): Float =
    ((consumedCount + (inProgressFraction ?: 0f)) / totalCount).coerceIn(0f, 1f)
