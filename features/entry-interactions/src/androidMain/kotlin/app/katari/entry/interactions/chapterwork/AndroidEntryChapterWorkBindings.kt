package app.katari.entry.interactions.chapterwork

import android.app.Application
import androidx.work.ListenableWorker
import app.katari.entry.interactions.chapterwork.work.DefaultEntryChapterWorkController
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkController
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkJob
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
object AndroidEntryChapterWorkBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun workController(application: Application): EntryChapterWorkController =
        DefaultEntryChapterWorkController(application)

    @Provides
    @IntoMap
    @StringKey("mihon.entry.interactions.translate.work.EntryTranslateJob")
    fun retiredMihonEntryTranslateJob(): KClass<out ListenableWorker> = EntryChapterWorkJob::class

    @Provides
    @IntoMap
    @StringKey("app.katari.entry.interactions.translate.work.EntryTranslateJob")
    fun retiredEntryTranslateJob(): KClass<out ListenableWorker> = EntryChapterWorkJob::class
}
