package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.katari.entry.ui.cover.LengthBadge
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Folder
import app.katari.icons.materialsymbols.roundedfilled.Star
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.DotBadge
import app.katari.presentation.kit.content.SpineBadge
import app.katari.presentation.kit.theme.KatariPreviewTheme
import eu.kanade.presentation.browse.components.CatalogTypeBadge
import eu.kanade.presentation.entry.components.EntryActionIcons
import eu.kanade.presentation.entry.components.outOfTen
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryRating
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun DownloadsBadge(count: Int) {
    if (count > 0) {
        Badge(
            text = "$count",
            icon = MaterialSymbols.Rounded.Download,
            tone = BadgeTone.Neutral,
            contentDescription = pluralStringResource(MR.plurals.downloaded_count, count, count),
        )
    }
}

@Composable
internal fun UnreadBadge(count: Long, entryType: EntryType) {
    if (count > 0) {
        Badge(
            text = "$count",
            tone = BadgeTone.Primary,
            contentDescription = pluralStringResource(
                entryType.entryTypePresentation().unconsumedCountPlural,
                count.toInt(),
                count.toInt(),
            ),
        )
    }
}

@Composable
internal fun LocalBadge(isLocal: Boolean) {
    if (isLocal) {
        Badge(
            icon = MaterialSymbols.Rounded.Folder,
            contentDescription = stringResource(MR.strings.local_source),
            tone = BadgeTone.Tertiary,
        )
    }
}

@Composable
internal fun LanguageBadge(languages: List<String>) {
    if (languages.isNotEmpty()) {
        Badge(
            text = languageBadgeText(languages),
            tone = BadgeTone.Tertiary,
        )
    }
}

/** Names up to two languages and counts the rest, so a cross-source merge's badge stays cover-sized. */
internal fun languageBadgeText(languages: List<String>): String {
    val shown = languages.take(MAX_BADGE_LANGUAGES).map { it.uppercase() }.joinToLine()
    val hidden = languages.size - MAX_BADGE_LANGUAGES
    return if (hidden > 0) "$shown +$hidden" else shown
}

private const val MAX_BADGE_LANGUAGES = 2

@Composable
internal fun MergedBadge(titleCount: Int) {
    Badge(
        text = "$titleCount",
        tone = BadgeTone.Neutral,
        icon = EntryActionIcons.merge,
        contentDescription = pluralStringResource(MR.plurals.merge_versions_count, titleCount, titleCount),
    )
}

@Composable
internal fun EntryTypeBadge(entryType: EntryType) {
    CatalogTypeBadge(entryType = entryType)
}

@Composable
internal fun RatingBadge(rating: EntryRating) {
    Badge(
        text = rating.outOfTen(),
        icon = MaterialSymbols.RoundedFilled.Star,
        tone = BadgeTone.Neutral,
        contentDescription = stringResource(
            MR.strings.name_value,
            stringResource(MR.strings.rating),
            rating.outOfTen(),
        ),
    )
}

/**
 * Progress badges: the unread count, or a dot on a title that is always one chapter, leads; downloads follow with their own
 * glyph so the two never read alike.
 */
@Composable
internal fun LibraryItemProgressBadges(item: LibraryItem, settings: LibraryDisplaySettings) {
    if (settings.unreadBadge) {
        val unread = item.unconsumedCount ?: 0L
        if (item.isSingleTitle && unread > 0) {
            DotBadge(
                contentDescription = stringResource(item.entry.type.entryTypePresentation().unconsumedIndicatorLabel),
                tone = BadgeTone.Primary,
            )
        } else {
            UnreadBadge(count = unread, entryType = item.entry.type)
        }
    }
    if (settings.downloadBadge) {
        DownloadsBadge(count = item.downloadCount)
    }
}

/** What stands at the foot of [item]'s spine: how much is unread, or the dot that says so without counting. */
@Composable
internal fun librarySpineFoot(item: LibraryItem, settings: LibraryDisplaySettings): (@Composable () -> Unit)? {
    val unread = item.unconsumedCount ?: 0L
    if (!settings.unreadBadge || unread == 0L) return null
    val presentation = item.entry.type.entryTypePresentation()
    if (item.isSingleTitle) {
        return {
            DotBadge(
                contentDescription = stringResource(presentation.unconsumedIndicatorLabel),
                tone = BadgeTone.Primary,
            )
        }
    }
    return {
        SpineBadge(
            text = unread.toString(),
            contentDescription = pluralStringResource(
                presentation.unconsumedCountPlural,
                unread.toInt(),
                unread.toInt(),
            ),
        )
    }
}

/** Origin badges: rating, entry type, merge, length, local source and language. */
@Composable
internal fun LibraryItemOriginBadges(item: LibraryItem, settings: LibraryDisplaySettings) {
    if (settings.ratingBadge) {
        item.entry.rating?.let { RatingBadge(it) }
    }
    if (settings.entryTypeBadge) {
        EntryTypeBadge(entryType = item.entry.type)
    }
    if (settings.mergedBadge && item.isMerged) {
        MergedBadge(titleCount = item.titleCount)
    }
    if (settings.lengthBadge && item.isSingleTitle) {
        LengthBadge(item.entry)
    }
    if (settings.localBadge) {
        LocalBadge(isLocal = item.isLocal)
    }
    if (settings.languageBadge) {
        LanguageBadge(languages = item.languages)
    }
}

@PreviewLightDark
@Composable
private fun BadgePreview() {
    KatariPreviewTheme {
        Column {
            DownloadsBadge(count = 10)
            UnreadBadge(count = 10, entryType = EntryType.MANGA)
            LocalBadge(isLocal = true)
            LanguageBadge(languages = listOf("en"))
            RatingBadge(EntryRating(score = 92))
            MergedBadge(titleCount = 6)
            EntryTypeBadge(entryType = EntryType.MANGA)
        }
    }
}
