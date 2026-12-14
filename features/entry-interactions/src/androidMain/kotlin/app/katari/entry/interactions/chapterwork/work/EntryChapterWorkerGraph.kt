package app.katari.entry.interactions.chapterwork.work

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject

/**
 * Graph entry point of the chapter work job, which WorkManager constructs. The queue it drains is internal to this
 * module, which a contributed graph interface can't expose, so the graph hands out [EntryChapterWorkerDependencies].
 */
@ContributesTo(AppScope::class)
interface EntryChapterWorkerGraph {
    val entryChapterWorkerDependencies: EntryChapterWorkerDependencies
}

@Inject
class EntryChapterWorkerDependencies internal constructor(
    internal val run: EntryChapterWorkRun,
    internal val foreground: EntryChapterWorkForeground,
)
