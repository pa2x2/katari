package app.katari.entry.interactions.chapterwork

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.metro.StartupWarmup
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.power.PowerSource
import app.katari.core.work.BackgroundTask
import app.katari.core.work.WorkOutcome
import app.katari.entry.interactions.chapterwork.ahead.EntryChapterWorkAhead
import app.katari.entry.interactions.chapterwork.download.EntryChapterWorkDownloadChaining
import app.katari.entry.interactions.chapterwork.download.EntryChapterWorkDownloadRules
import app.katari.entry.interactions.chapterwork.notification.EntryChapterWorkFailureNotification
import app.katari.entry.interactions.chapterwork.notification.EntryChapterWorkPausedNotification
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkConditions
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkController
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkRun
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkRunner
import app.katari.entry.interactions.download.EntryAutomaticDownloadFeature
import app.katari.entry.interactions.download.EntryDownloadProcessor
import app.katari.entry.interactions.merge.EntryMergeDownloadOwnershipProjection
import app.katari.entry.interactions.runtime.EntryInteractions
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.StringKey
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository
import tachiyomi.domain.entry.repository.EntryRepository

@ContributesTo(AppScope::class)
@BindingContainer
object EntryChapterWorkBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun runner(
        repository: EntryChapterWorkQueueRepository,
        handlers: Set<EntryChapterWorkHandler>,
        entries: EntryRepository,
        chapters: EntryChapterRepository,
    ): EntryChapterWorkRunner = EntryChapterWorkRunner(repository, handlers, entries, chapters)

    @Provides
    @SingleIn(AppScope::class)
    internal fun conditions(
        power: PowerSource,
        network: NetworkConnectivity,
        handlers: Set<EntryChapterWorkHandler>,
        repository: EntryChapterWorkQueueRepository,
    ): EntryChapterWorkConditions = EntryChapterWorkConditions(power, network, handlers, repository)

    @Provides
    internal fun run(
        runner: EntryChapterWorkRunner,
        conditions: EntryChapterWorkConditions,
        notifications: EntryChapterWorkNotificationPresenter,
    ): EntryChapterWorkRun = EntryChapterWorkRun(runner, conditions, notifications)

    @Provides
    @IntoMap
    @StringKey(EntryChapterWorkNotificationPresenter.WORK_NAME)
    internal fun backgroundTask(run: EntryChapterWorkRun): BackgroundTask = BackgroundTask { background ->
        run.run(onPending = background::goForeground)
        WorkOutcome.Done
    }

    @Provides
    @SingleIn(AppScope::class)
    internal fun pausedNotification(
        handlers: Set<EntryChapterWorkHandler>,
        conditions: EntryChapterWorkConditions,
        runner: EntryChapterWorkRunner,
        notifications: EntryChapterWorkNotificationPresenter,
    ): EntryChapterWorkPausedNotification = EntryChapterWorkPausedNotification(
        kinds = handlers.mapTo(HashSet()) { it.kind },
        conditions = conditions,
        runner = runner,
        notifications = notifications,
    )

    @Provides
    @SingleIn(AppScope::class)
    internal fun failureNotification(
        handlers: Set<EntryChapterWorkHandler>,
        repository: EntryChapterWorkQueueRepository,
        entries: EntryRepository,
        chapters: EntryChapterRepository,
        ownership: EntryMergeDownloadOwnershipProjection,
        notifications: EntryChapterWorkNotificationPresenter,
    ): EntryChapterWorkFailureNotification = EntryChapterWorkFailureNotification(
        kinds = handlers.mapTo(HashSet()) { it.kind },
        repository = repository,
        entries = entries,
        chapters = chapters,
        ownership = ownership,
        notifications = notifications,
    )

    @Provides
    @SingleIn(AppScope::class)
    internal fun features(
        handlers: Set<EntryChapterWorkHandler>,
        downloadProcessors: Map<EntryType, EntryDownloadProcessor>,
        repository: EntryChapterWorkQueueRepository,
        interactions: EntryInteractions,
        entries: EntryRepository,
        chapters: EntryChapterRepository,
        runner: EntryChapterWorkRunner,
        work: EntryChapterWorkController,
        conditions: EntryChapterWorkConditions,
        modes: EntryNewChapterModesRepository,
    ): EntryChapterWorkFeatures = EntryChapterWorkFeatures(
        handlers.map { handler ->
            DefaultEntryChapterWorkFeature(
                handler = handler,
                applicableTypes = handler.types intersect downloadProcessors.keys,
                repository = repository,
                download = interactions.download,
                entries = entries,
                chapters = chapters,
                runner = runner,
                work = work,
                conditions = conditions,
                modes = modes,
            )
        },
    )

    @Provides
    @SingleIn(AppScope::class)
    internal fun downloadChaining(
        repository: EntryChapterWorkQueueRepository,
        interactions: EntryInteractions,
        entries: EntryRepository,
        chapters: EntryChapterRepository,
        work: EntryChapterWorkController,
    ): EntryChapterWorkDownloadChaining = EntryChapterWorkDownloadChaining(
        repository = repository,
        download = interactions.download,
        entries = entries,
        chapters = chapters,
        startWork = work::start,
    )

    @Provides
    @SingleIn(AppScope::class)
    internal fun downloadRules(
        interactions: EntryInteractions,
        automaticDownload: EntryAutomaticDownloadFeature,
        features: EntryChapterWorkFeatures,
        repository: EntryChapterWorkQueueRepository,
        entries: EntryRepository,
        chapters: EntryChapterRepository,
    ): EntryChapterWorkDownloadRules = EntryChapterWorkDownloadRules(
        download = interactions.download,
        automaticDownload = automaticDownload,
        features = features.all,
        repository = repository,
        entries = entries,
        chapters = chapters,
    )

    @Provides
    @SingleIn(AppScope::class)
    internal fun ahead(
        features: EntryChapterWorkFeatures,
        interactions: EntryInteractions,
        getEntryWithChapters: GetEntryWithChapters,
        entries: EntryRepository,
    ): EntryChapterWorkAhead = EntryChapterWorkAhead(
        features = features.all,
        download = interactions.download,
        getEntryWithChapters = getEntryWithChapters,
        entries = entries,
    )

    @Provides
    @IntoSet
    internal fun backgroundWorkWarmup(
        @AppCoroutineScope scope: () -> CoroutineScope,
        downloadChaining: () -> EntryChapterWorkDownloadChaining,
        downloadRules: () -> EntryChapterWorkDownloadRules,
        pausedNotification: () -> EntryChapterWorkPausedNotification,
        failureNotification: () -> EntryChapterWorkFailureNotification,
    ): StartupWarmup = StartupWarmup {
        val appScope = scope()
        appScope.launch { downloadChaining().run() }
        appScope.launch { downloadRules().run() }
        appScope.launch { pausedNotification().run() }
        appScope.launch { failureNotification().run() }
    }
}
