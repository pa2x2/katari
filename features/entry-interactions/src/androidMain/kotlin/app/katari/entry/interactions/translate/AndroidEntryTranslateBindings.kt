package app.katari.entry.interactions.translate

import android.app.Application
import androidx.work.ListenableWorker
import app.katari.entry.interactions.translate.work.DefaultEntryTranslateWorkController
import app.katari.entry.interactions.translate.work.EntryTranslateJob
import app.katari.entry.interactions.translate.work.EntryTranslateWorkController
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
object AndroidEntryTranslateBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun workController(application: Application): EntryTranslateWorkController =
        DefaultEntryTranslateWorkController(application)

    @Provides
    @IntoMap
    @StringKey("mihon.entry.interactions.translate.work.EntryTranslateJob")
    fun retiredEntryTranslateJob(): KClass<out ListenableWorker> = EntryTranslateJob::class
}
