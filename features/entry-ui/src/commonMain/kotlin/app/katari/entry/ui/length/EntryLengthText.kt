package app.katari.entry.ui.length

import androidx.compose.runtime.Composable
import app.katari.core.common.time.formatPlaybackTimestamp
import eu.kanade.tachiyomi.source.entry.EntryLength
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource

/** How long a title is, such as 14:48 or 9 pages. */
@Composable
fun EntryLength.text(): String = when (this) {
    is EntryLength.Duration -> formatPlaybackTimestamp(value.inWholeMilliseconds)
    is EntryLength.Pages -> pluralStringResource(MR.plurals.pref_pages, count, count)
}

/** Who made a title and how long it is, as far as its source says; null when it says neither. */
@Composable
fun entryByline(entry: Entry): String? =
    listOfNotNull(entry.author?.takeIf(String::isNotBlank), entry.length?.text()).joinToLine().ifEmpty { null }

/** Rounded up, so the last seconds of a video still read "1 min left" rather than 0. */
fun minutesLeft(remainingMs: Long): Int = ((remainingMs + MS_PER_MINUTE - 1) / MS_PER_MINUTE).toInt().coerceAtLeast(1)

private const val MS_PER_MINUTE = 60_000L
