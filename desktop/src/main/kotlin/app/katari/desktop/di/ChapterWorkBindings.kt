package app.katari.desktop.di

import app.katari.desktop.chapterwork.InProcessEntryChapterWorkController
import app.katari.desktop.work.ResumableWork
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkController
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.IntoSet

@BindingContainer
interface ChapterWorkBindings {
    @Binds
    val InProcessEntryChapterWorkController.entryChapterWorkController: EntryChapterWorkController

    @Binds
    @IntoSet
    val InProcessEntryChapterWorkController.resumableChapterWork: ResumableWork
}
