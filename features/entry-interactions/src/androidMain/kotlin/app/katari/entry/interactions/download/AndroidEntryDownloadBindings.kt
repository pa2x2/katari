package app.katari.entry.interactions.download

import android.app.Application
import androidx.work.ListenableWorker
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.StringKey
import kotlin.reflect.KClass

@ContributesTo(AppScope::class)
@BindingContainer
object AndroidEntryDownloadBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun workController(application: Application): EntryDownloadWorkController =
        DefaultEntryDownloadWorkController(application)

    @Provides
    internal fun workerDependencies(
        run: EntryDownloadRun,
        foreground: EntryDownloadForeground,
    ): EntryDownloadWorkerDependencies = EntryDownloadWorkerDependencies(
        run = run,
        foreground = foreground,
    )

    @Provides
    @IntoMap
    @StringKey("mihon.entry.interactions.download.EntryDownloadJob")
    fun retiredEntryDownloadJob(): KClass<out ListenableWorker> = EntryDownloadJob::class

    @Provides
    @IntoMap
    @StringKey("mihon.entry.interactions.manga.download.DownloadJob")
    fun retiredMangaDownloadJob(): KClass<out ListenableWorker> = LegacyDownloadJob::class

    @Provides
    @IntoMap
    @StringKey("mihon.entry.interactions.book.download.BookDownloadJob")
    fun retiredBookDownloadJob(): KClass<out ListenableWorker> = LegacyDownloadJob::class
}
