package eu.kanade.presentation.entry

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.presentation.EntryHistorySubtitlePresentation
import app.katari.entry.interactions.presentation.EntryPartialProgressPresentation
import app.katari.entry.viewer.chrome.ui.group.chapterGroupTitle
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.util.lang.toTimestampString
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.DateTimeFormatter
import java.util.Date
import kotlin.time.Duration.Companion.milliseconds
import eu.kanade.presentation.util.toDurationString as durationToString

@Composable
fun EntryType.EntryTypeIcon(
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tone: ContentTone = ContentTone.Inherit,
) {
    Icon(
        imageVector = entryTypePresentation().badgeIcon,
        contentDescription = contentDescription,
        modifier = modifier,
        tone = tone,
    )
}

/** The entry type's icon at text size, receding so it labels a row without competing with its title. */
@Composable
fun EntryType.InlineEntryTypeIndicator(
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    EntryTypeIcon(
        contentDescription = contentDescription,
        modifier = modifier.size(KatariTheme.sizes.iconSmall),
        tone = ContentTone.Disabled,
    )
}

/**
 * [childNumber] is the number as shown, null for a child without one. [childGroupTitle], such as a volume, leads the
 * line when the child belongs to a group.
 */
@Composable
fun EntryType.historySubtitle(
    childName: String,
    childNumber: String?,
    consumedAt: Date?,
    consumedDuration: Long,
    childGroupTitle: ChapterGroupTitle?,
    timeFormatter: DateTimeFormatter,
): String {
    val subtitle = when (val presentation = entryTypePresentation().historySubtitle) {
        EntryHistorySubtitlePresentation.NameTimestampAndDuration -> {
            val context = currentPlatformContext()
            buildString {
                append(childName)
                consumedAt?.toTimestampString(timeFormatter)?.takeIf(String::isNotBlank)?.let {
                    append(" • ")
                    append(it)
                }
                if (consumedDuration > 0L) {
                    append(" • ")
                    append(
                        consumedDuration.milliseconds.durationToString(
                            context = context,
                            fallback = stringResource(MR.strings.not_applicable),
                        ),
                    )
                }
            }
        }
        is EntryHistorySubtitlePresentation.NumberAndTimestamp -> {
            if (childNumber != null) {
                stringResource(
                    presentation.label,
                    childNumber,
                    consumedAt?.toTimestampString(timeFormatter) ?: "",
                )
            } else {
                consumedAt?.toTimestampString(timeFormatter) ?: ""
            }
        }
        EntryHistorySubtitlePresentation.NameAndTimestamp -> buildString {
            append(childName)
            consumedAt?.toTimestampString(timeFormatter)?.takeIf(String::isNotBlank)?.let {
                append(" • ")
                append(it)
            }
        }
    }
    return childGroupTitle?.let { "${chapterGroupTitle(it)} · $subtitle" } ?: subtitle
}

@Composable
fun EntryType.partialProgressLabel(position: Long): String? {
    if (position <= 0L) return null

    return when (val presentation = entryTypePresentation().partialProgress) {
        is EntryPartialProgressPresentation.NumberedPosition -> stringResource(presentation.label, position + 1)
        is EntryPartialProgressPresentation.Fixed -> stringResource(presentation.label)
    }
}
