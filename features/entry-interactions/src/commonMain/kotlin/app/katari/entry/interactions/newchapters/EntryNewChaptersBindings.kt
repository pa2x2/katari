package app.katari.entry.interactions.newchapters

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeatures
import app.katari.entry.interactions.download.EntryAutomaticDownloadFeature
import app.katari.entry.interactions.download.EntryAutomaticDownloadPolicy
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository

@ContributesTo(AppScope::class)
@BindingContainer
object EntryNewChaptersBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun feature(
        automaticDownload: EntryAutomaticDownloadFeature,
        policy: EntryAutomaticDownloadPolicy,
        work: EntryChapterWorkFeatures,
        modes: EntryNewChapterModesRepository,
        getCategories: GetCategories,
        downloadPreferences: DownloadPreferences,
    ): EntryNewChaptersFeature = DefaultEntryNewChaptersFeature(
        automaticDownload = automaticDownload,
        policy = policy,
        work = work,
        modes = modes,
        getCategories = getCategories,
        downloadPreferences = downloadPreferences,
    )
}
