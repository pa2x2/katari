package app.katari.sync.host

import app.katari.entry.interactions.download.EntryAutomaticDownloadFeature
import app.katari.entry.interactions.source.EntrySourceRefreshFeature
import app.katari.entry.interactions.source.EntrySourceRefreshRequest
import app.katari.localtitle.LocalTitleKey
import app.katari.localtitle.chapter.chapterPlace
import app.katari.localtitle.file.isPictureFile
import app.katari.sync.client.localsource.news.ChangedLocalTitle
import app.katari.sync.client.localsource.news.ChangedLocalTitleListener
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import tachiyomi.domain.entry.interactor.UpdateEntry
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.source.local.server.LocalTitlePlaces

/**
 * Lists what another device added to a local title right away, and downloads it where Download new items says so. A
 * library update would find it later, as nothing new where sync brought the chapter's own record first.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class ChangedLocalTitleRefresh(
    private val entries: EntryRepository,
    private val chapters: EntryChapterRepository,
    private val updateEntry: UpdateEntry,
    private val refresh: EntrySourceRefreshFeature,
    private val automaticDownloads: EntryAutomaticDownloadFeature,
    private val places: LocalTitlePlaces,
) : ChangedLocalTitleListener {
    override suspend fun onChanged(title: ChangedLocalTitle) {
        // Under the name it had, where the image kept of the title's cover would stay the old one
        if (title.replacedFiles.any(::isPictureFile)) {
            title.entryIds.forEach { val _ = updateEntry.awaitUpdateCoverLastModified(it) }
        }
        title.entryIds.mapNotNull { entries.getEntryById(it) }.forEach { entry ->
            // They look at the files a moment later by themselves, and a file they don't know isn't downloaded
            places.refresh(LocalTitleKey(entry.type, entry.url))
            val _ = refresh.refresh(EntrySourceRefreshRequest(entry, manual = false))
            val new = chapters.getChaptersByEntryIdAwait(entry.id)
                .filter { chapterPlace(entry.type, it.url)?.path in title.newFiles }
            if (new.isNotEmpty()) {
                val _ = automaticDownloads.downloadNew(entry, new)
            }
        }
    }
}
