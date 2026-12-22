package app.katari.entry.interactions.child

import app.katari.core.common.time.formatPlaybackTimestamp
import app.katari.core.platform.PlatformContext
import tachiyomi.i18n.platform.stringResource

fun EntryChildProgressLabel.resolve(context: PlatformContext): String = when (this) {
    is EntryChildProgressLabel.Playback ->
        listOfNotNull(positionMs, durationMs).joinToString(" / ", transform = ::formatPlaybackTimestamp)
    is EntryChildProgressLabel.Resource -> context.stringResource(resource, *args.toTypedArray())
}
