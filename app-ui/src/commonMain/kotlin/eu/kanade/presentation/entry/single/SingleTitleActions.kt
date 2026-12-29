package eu.kanade.presentation.entry.single

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import app.katari.core.common.time.formatPlaybackTimestamp
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.presentation.kit.button.FloatingControl
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.ui.handoff.HandOffNote
import app.katari.sync.ui.handoff.ResumeHandOffNote
import eu.kanade.presentation.entry.chapterwork.EntryChapterWorkUi
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.entry.components.EntryChapterDownloadIndicator
import eu.kanade.presentation.entry.components.EntryMainActionButton
import eu.kanade.presentation.entry.entryChaptersElsewhere
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import eu.kanade.tachiyomi.ui.entry.mainaction.EntryMainAction
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What floats at the end of a single title's page: watching or reading it, and downloading it beside that. */
@Composable
internal fun SingleTitleActions(
    entry: Entry,
    chapter: EntryChapterList.Item?,
    progress: EntryChildProgressLabel?,
    action: EntryMainAction?,
    onAction: (EntryMainAction) -> Unit,
    handOffNote: HandOffNote?,
    /** Whether the source is still being asked what the title holds, which opening it waits for. */
    loading: Boolean,
    expanded: Boolean,
    onDownload: ((List<EntryChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    downloadFailureProvider: (chapterId: Long) -> String?,
    chapterWork: EntryChapterWorkUi,
) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
    ) {
        if (action != null && handOffNote != null) ResumeHandOffNote(handOffNote)
        Row(
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (chapter != null && onDownload != null) {
                FloatingControl {
                    EntryChapterDownloadIndicator(
                        enabled = true,
                        downloadStateProvider = { chapter.downloadState },
                        downloadProgressProvider = { downloadProgressProvider(chapter.id) },
                        downloadFailureProvider = { downloadFailureProvider(chapter.id) },
                        onClick = { onDownload(listOf(chapter), it) },
                        work = chapterWork.rowWork(chapter),
                        downloadElsewhere = entryChaptersElsewhere(listOf(chapter)),
                    )
                }
            }
            EntryMainActionButton(
                action = action,
                onClick = onAction,
                openLabel = { openLabel(it, entry.type, progress) },
                resumeProgress = progress?.fraction,
                expanded = expanded,
                loading = loading || handOffNote == HandOffNote.Checking,
            )
        }
    }
}

/** Resume says how much of a video is left, such as "Resume · 3:17 left". */
@Composable
private fun openLabel(action: EntryMainAction, type: EntryType, progress: EntryChildProgressLabel?): String {
    val presentation = type.entryTypePresentation()
    return when (action) {
        EntryMainAction.Again -> stringResource(presentation.openChildAgainLabel)
        EntryMainAction.Resume -> {
            val left = (progress as? EntryChildProgressLabel.Playback)
                ?.let { playback -> playback.durationMs?.minus(playback.positionMs) }
                ?.takeIf { it > 0L }
            if (left == null) {
                stringResource(MR.strings.action_resume)
            } else {
                stringResource(
                    MR.strings.action_resume_child,
                    stringResource(MR.strings.duration_left, formatPlaybackTimestamp(left)),
                )
            }
        }
        else -> stringResource(presentation.openChildLabel)
    }
}
