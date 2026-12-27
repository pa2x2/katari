package app.katari.entry.interactions.download.local

import app.katari.entry.interactions.download.EntrySourceDownloadProcessor
import app.katari.entry.interactions.runtime.SourceIdKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID

@ContributesTo(AppScope::class)
@BindingContainer
object LocalDownloadBindings {
    @Provides
    @IntoMap
    @SourceIdKey(LOCAL_SOURCE_ID)
    internal fun downloads(processor: LocalDownloadProcessor): EntrySourceDownloadProcessor = processor
}
