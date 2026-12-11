package app.katari.ui.notification

import app.katari.entry.interactions.download.EntryDownloadActionFeature
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.state.EntryConsumptionFeature
import app.katari.entry.interactions.translate.EntryTranslateFeature
import dev.zacsweers.metro.Inject
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository

/** Carries out the [NotificationCommand]s that notifications' answers ask for, on every platform. */
@Inject
class NotificationCommandRunner(
    private val entryRepository: EntryRepository,
    private val entryChapterRepository: EntryChapterRepository,
    private val entryConsumptionFeature: EntryConsumptionFeature,
    private val entryDownloadActionFeature: EntryDownloadActionFeature,
    private val entryDownloadRuntimeFeature: EntryDownloadRuntimeFeature,
    private val entryTranslateFeature: EntryTranslateFeature,
) {
    suspend fun carryOut(command: NotificationCommand) {
        when (command) {
            is NotificationCommand.MarkConsumed -> forEachOwner(command.profileId, command.childIds) {
                    entry,
                    chapters,
                ->
                val _ = entryConsumptionFeature.setConsumed(entry, chapters, consumed = true)
            }
            is NotificationCommand.Download -> forEachOwner(command.profileId, command.childIds) { entry, chapters ->
                val _ = entryDownloadActionFeature.download(entry = entry, chapters = chapters)
            }
            NotificationCommand.PauseDownloads -> entryDownloadRuntimeFeature.pause()
            NotificationCommand.ResumeDownloads -> entryDownloadRuntimeFeature.start()
            NotificationCommand.CancelDownloads -> entryDownloadRuntimeFeature.clearQueue()
            NotificationCommand.PauseTranslations -> entryTranslateFeature.pause()
            NotificationCommand.ResumeTranslations -> entryTranslateFeature.resume()
            NotificationCommand.CancelTranslations -> entryTranslateFeature.cancelAll()
        }
    }

    /** Runs [action] for each title the children belong to, as a merged entry's notification holds several. */
    private suspend fun forEachOwner(
        profileId: Long,
        childIds: List<Long>,
        action: suspend (Entry, List<EntryChapter>) -> Unit,
    ) {
        childIds.mapNotNull { entryChapterRepository.getChapterById(it) }
            .groupBy(EntryChapter::entryId)
            .forEach { (entryId, chapters) ->
                val entry = entryRepository.getEntryById(entryId, profileId) ?: return@forEach
                action(entry, chapters)
            }
    }
}
