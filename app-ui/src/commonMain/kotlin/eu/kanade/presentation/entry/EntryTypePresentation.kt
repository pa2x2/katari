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
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.DateTimeFormatter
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
        tone = ContentTone.Secondary,
    )
}

/** The chapter and when it was read; its group, such as a volume, leads the line when it belongs to one. */
@Composable
fun HistoryWithRelations.historySubtitle(timeFormatter: DateTimeFormatter): String {
    val name = chapterName.takeUnless { isSingleTitle }
    val time = readAt?.toTimestampString(timeFormatter)?.takeIf(String::isNotBlank)
    val subtitle = when (val presentation = entryType.entryTypePresentation().historySubtitle) {
        EntryHistorySubtitlePresentation.NameTimestampAndDuration -> {
            val duration = if (readDuration > 0L) {
                readDuration.milliseconds.durationToString(
                    context = currentPlatformContext(),
                    fallback = stringResource(MR.strings.not_applicable),
                )
            } else {
                null
            }
            listOfNotNull(name, time, duration).joinToLine(" • ")
        }
        is EntryHistorySubtitlePresentation.NumberAndTimestamp -> {
            chapterNumberLabel
                ?.takeUnless { isSingleTitle }
                ?.let { stringResource(presentation.label, it, time.orEmpty()) }
                ?: time.orEmpty()
        }
        EntryHistorySubtitlePresentation.NameAndTimestamp -> listOfNotNull(name, time).joinToLine(" • ")
    }
    return listOfNotNull(
        chapterGroupTitle?.takeUnless {
            isSingleTitle
        }?.let { chapterGroupTitle(it) },
        subtitle,
    ).joinToLine()
}

@Composable
fun EntryType.partialProgressLabel(position: Long): String? {
    if (position <= 0L) return null

    return when (val presentation = entryTypePresentation().partialProgress) {
        is EntryPartialProgressPresentation.NumberedPosition -> stringResource(presentation.label, position + 1)
        is EntryPartialProgressPresentation.Fixed -> stringResource(presentation.label)
    }
}
