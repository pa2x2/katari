package app.katari.android.di

import app.katari.android.work.NotifiedWorkForeground
import app.katari.core.work.BackgroundWork
import app.katari.core.work.workmanager.WorkForeground
import app.katari.core.work.workmanager.WorkManagerWork
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface BackgroundWorkBindings {
    @Binds
    val WorkManagerWork.backgroundWork: BackgroundWork

    @Binds
    val NotifiedWorkForeground.workForeground: WorkForeground
}
