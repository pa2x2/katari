package app.katari.subtitlesearch.provider.opensubtitles

import app.katari.subtitlesearch.spi.SubtitleProviderContribution
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides

@ContributesTo(AppScope::class)
@BindingContainer
object OpenSubtitlesBindings {
    @Provides
    @IntoSet
    internal fun provider(provider: OpenSubtitlesProvider): SubtitleProviderContribution =
        SubtitleProviderContribution(provider = provider, order = OPENSUBTITLES_ORDER)
}

private const val OPENSUBTITLES_ORDER = 100
