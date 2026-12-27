package app.katari.desktop.di

import app.katari.desktop.source.InProcessChapterListWalkScheduler
import app.katari.desktop.work.ResumableWork
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.IntoSet
import tachiyomi.domain.entry.service.ChapterListWalkScheduler

@BindingContainer
interface SourceBindings {
    @Binds
    val InProcessChapterListWalkScheduler.chapterListWalkScheduler: ChapterListWalkScheduler

    @Binds
    @IntoSet
    val InProcessChapterListWalkScheduler.resumableChapterListWalks: ResumableWork
}
