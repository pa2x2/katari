package app.katari.entry.interactions.child

import app.katari.core.common.time.formatPlaybackTimestamp
import app.katari.core.platform.PlatformContext
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import kotlin.math.roundToInt

fun EntryChildProgressLabel.resolve(context: PlatformContext): String = when (this) {
    is EntryChildProgressLabel.Playback ->
        listOfNotNull(positionMs, durationMs).joinToString(" / ", transform = ::formatPlaybackTimestamp)
    is EntryChildProgressLabel.Page -> context.stringResource(MR.strings.chapter_progress, page)
    is EntryChildProgressLabel.Resource -> context.stringResource(resource, *args.toTypedArray())
}

/** The place alone, out of the whole where that is known, for after a label; null for one that names no place. */
fun EntryChildProgressLabel.resolvePlace(context: PlatformContext): String? = when (this) {
    is EntryChildProgressLabel.Playback -> resolve(context)
    is EntryChildProgressLabel.Page ->
        pageCount?.let { context.stringResource(MR.strings.page_of_pages, page, it) } ?: resolve(context)
    is EntryChildProgressLabel.Resource ->
        fraction?.let { context.stringResource(MR.strings.percent, (it * 100).roundToInt()) }
}
