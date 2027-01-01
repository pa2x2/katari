package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.child.resolvePlace
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.FactLines
import app.katari.presentation.kit.content.Figure
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.ChapterPreview
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.components.absoluteDateText
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.tachiyomi.ui.entry.chapters.selected.SelectedChapter
import eu.kanade.tachiyomi.util.lang.toLocalDate
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.shortFileSize
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What the app knows of the one selected chapter, over the actions on it: what its row shows, whole, and what the row
 * has no room for. Anything unknown is left out. Pressing its still or its summary, which is cut short here, opens all
 * of it with [onOpenSheet].
 */
@Composable
fun SelectedChapterDetails(
    selected: SelectedChapter,
    /** Whether the chapter is all there is of its title, which then names it. */
    isSingleTitle: Boolean,
    onOpenSheet: () -> Unit,
) {
    val (entry, owner, chapter) = selected
    val presentation = owner.type.entryTypePresentation()
    val spacing = KatariTheme.spacing
    val headline = entryChapterHeadline(entry, chapter)
    val preview = chapterPreview(owner.source, chapter.previewUrl).takeIf { entry.showsChapterPreviews }
    val summary = chapter.summary?.takeIf { entry.showsChapterPreviews && it.isNotBlank() }
    val openLabel = stringResource(MR.strings.action_details)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.m)) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.m), verticalAlignment = Alignment.CenterVertically) {
            if (preview != null) {
                ChapterPreview(
                    preview = preview,
                    onClick = onOpenSheet,
                    modifier = Modifier.width(SelectedChapterStillWidth),
                    contentDescription = openLabel,
                    aspectRatio = chapter.previewAspectRatio,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Text(
                    text = if (isSingleTitle) entry.displayTitle else headline.title,
                    role = TextRole.SheetTitle,
                    maxLines = MAX_TITLE_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
                entryChapterKindLabel(owner.type, chapter)?.let { Badge(it, tone = BadgeTone.Tertiary) }
                listOfNotNull(
                    headline.number?.let { stringResource(presentation.childNumberDisplayLabel, it) },
                    chapterCountsText(chapter.counts),
                ).joinToLine().takeIf(String::isNotEmpty)?.let {
                    Text(it, role = TextRole.Supporting, tone = ContentTone.Secondary)
                }
                entryChapterLock(chapter, selected.lockTime)?.let {
                    Text(it.state, role = TextRole.Supporting, tone = ContentTone.Warning)
                }
            }
        }
        chapter.note?.let { Text(it, role = TextRole.Supporting, tone = ContentTone.Secondary) }
        if (summary != null) {
            Text(
                text = summary,
                modifier = Modifier.pressable(onClick = onOpenSheet, onClickLabel = openLabel),
                role = TextRole.Body,
                tone = ContentTone.Secondary,
                maxLines = MAX_SUMMARY_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FactLines(selectedChapterFacts(selected))
    }
}

@Composable
private fun selectedChapterFacts(selected: SelectedChapter): List<Figure> {
    val (_, owner, chapter) = selected
    val context = currentPlatformContext()
    val presentation = owner.type.entryTypePresentation()
    val formatDuration = rememberStatisticsDurationFormatter()
    // The source's own wording where it gave no date, since the stored one is then a guess
    val released = chapter.dateText
        ?: chapter.dateUpload.takeIf { it > 0L }?.let { absoluteDateText(remember(it) { it.toLocalDate() }) }
    return listOfNotNull(
        released?.let { MR.strings.chapter_released to it },
        selected.estimatedMillis
            ?.let { presentation.childLengthLabel to stringResource(MR.strings.about_amount, formatDuration(it)) },
        selected.progress?.resolvePlace(context)?.let { MR.strings.chapter_stopped_at to it },
        selected.lastConsumedAt?.let { presentation.lastConsumedLabel to relativeDateText(it) },
        selected.spentMillis?.let { MR.strings.statistics_time_spent to formatDuration(it) },
        chapter.scanlator?.takeIf(String::isNotBlank)?.let { presentation.scanlatorLabel to it },
        chapter.language?.takeIf { selected.showLanguage }
            ?.let { MR.strings.language to LocaleHelper.getSourceDisplayName(it, context) },
        selected.downloadBytes?.let { MR.strings.download_size to shortFileSize(it) },
    ).map { (label, value) -> Figure(value = value, label = stringResource(label)) }
}

private const val MAX_TITLE_LINES = 2
private const val MAX_SUMMARY_LINES = 3
