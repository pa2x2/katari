package app.katari.presentation.kit.list

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.KeyboardArrowDown
import app.katari.icons.materialsymbols.rounded.KeyboardArrowUp
import app.katari.icons.materialsymbols.rounded.Lock
import app.katari.icons.materialsymbols.rounded.LockClock
import app.katari.icons.materialsymbols.rounded.MusicNote
import app.katari.icons.materialsymbols.rounded.Warning
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.chip.AssistChip
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.LibraryMetrics
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.lineHeight
import app.katari.presentation.kit.feedback.HoverTooltip
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.focus.FocusPlaceKind
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.menu.DropdownMenuProblem
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.progress.LinearProgressIndicator
import app.katari.presentation.kit.selection.selectionWords
import app.katari.presentation.kit.surface.SelectionFill
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.DimmedContent
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.color
import tachiyomi.i18n.*
import tachiyomi.i18n.text.setApart
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A chapter, episode or table-of-contents entry: its title, marked when unread or bookmarked, over one line of details
 * joined by dots, with an optional [trailing] control such as a download button. Unread titles are heavier, and read
 * entries are dimmed with their still. The [RowGroupItem] around a read one is `done`.
 *
 * The [number] leads the details, bold until the chapter is read, for a [title] that doesn't say it itself.
 *
 * A source may describe a chapter further: a [preview] still leads the row, a [kind] tag such as "Filler" leads the
 * details, and two lines of its [summary] follow them. Tapping the still calls [onPreviewClick], such as to open the
 * chapter's [ChapterSheet][app.katari.presentation.kit.sheet.ChapterSheet]. A row with a summary but no still has nothing
 * to tap there, so it puts an info button before [trailing] that calls [onPreviewClick] instead: otherwise a summary
 * longer than two lines could never be read in full.
 *
 * The still is as tall as the row's lines, its width following [previewAspectRatio], the still's own shape. Every row of
 * a list takes [previewSlotAspectRatio], the shape most of the list's stills have, so their titles line up; a still of
 * another shape shows whole inside that frame. Null, where most stills' sources didn't say, frames them at 16:9.
 *
 * In a [SwipeActionsRow] worked with a mouse, the swipe actions show as buttons first among the trailing controls
 * while the pointer is over the row.
 *
 * A list holding several titles' copies of one chapter, such as a merge of translations, lists the chapter once: its
 * row ends in a chip counting the [copies] that unfold under it, each a row one [depth] in, and the details of a copy
 * from another title than expected end with its [origin].
 *
 * A chapter its source keeps locked has a [lock]: its details start with what the lock says, such as "Unlocks in 9
 * days", and a lock takes [trailing]'s place, since it can't be downloaded or played. A source's [note] on the chapter,
 * such as its price, gets a line of its own under the details.
 *
 * A list of chapters in several languages passes each one's [language] tag, whose code, such as "PT-BR", leads the
 * details; a list in one language leaves it out.
 *
 * [workMarks] follow the details, one for each kind of background work done or under way on the chapter, such as its
 * translation. A chapter that [hasMusic] plays music under its pages, which a note after the title tells, in view
 * however long the title runs.
 *
 * Chapter lists on screens run edge to edge, so the row takes the content inset there; inside a sheet it takes the
 * sheet's row inset. [depth] indents the nested entries of a table of contents. A row that isn't [enabled] is dimmed and
 * can't be tapped, such as the episodes in a player's list while another one opens.
 *
 * A table of contents shows the [wholeTitle], over up to three lines: long names in one often differ only in how they
 * end, such as "Part I" and "Part II".
 *
 * @param read null when the entry has no read state of its own, which shows neither the unread mark nor dimming.
 * @param progress where reading stopped, which makes an unread entry a started one.
 * @param progressFraction how much of it was watched or read (0..1), as a bar under the details, such as an episode
 * stopped part way; null shows no bar.
 * @param preview draws the still with the modifier it is given, which sizes and clips it.
 */
@Composable
fun ChapterRow(
    title: String,
    read: Boolean?,
    bookmark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    number: String? = null,
    date: String? = null,
    duration: String? = null,
    progress: String? = null,
    scanlator: String? = null,
    language: String? = null,
    kind: String? = null,
    summary: String? = null,
    preview: (@Composable (Modifier) -> Unit)? = null,
    previewAspectRatio: Float? = null,
    previewSlotAspectRatio: Float? = null,
    onPreviewClick: (() -> Unit)? = null,
    stateLabels: ChapterStateLabels = ChapterStateLabels.reading,
    selected: Boolean = false,
    depth: Int = 0,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    progressFraction: Float? = null,
    enabled: Boolean = true,
    origin: String? = null,
    copies: ChapterCopies? = null,
    workMarks: List<ChapterWorkMark> = emptyList(),
    hasMusic: Boolean = false,
    lock: ChapterLock? = null,
    note: String? = null,
    wholeTitle: Boolean = false,
) {
    val spacing = KatariTheme.spacing
    val inset = if (LocalRowDensity.current == RowDensity.Compact) LocalRowInset.current else spacing.contentInset
    val onInfoClick = onPreviewClick?.takeIf { summary != null && preview == null }
    SelectionFill(selected = selected, modifier = modifier) {
        DimmedContent(!enabled) {
            TrailingControlsLayout(
                modifier = Modifier
                    .selectionWords(selected)
                    .clickTarget(enabled, FocusPlaceKind.ListItem)
                    .combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick)
                    .padding(start = inset + spacing.l * depth, top = spacing.m, end = inset, bottom = spacing.m),
                leading = {
                    if (preview != null) {
                        ChapterPreview(
                            preview = preview,
                            onClick = onPreviewClick,
                            contentDescription = stringResource(MR.strings.action_details),
                            modifier = Modifier
                                .padding(end = spacing.xs)
                                .height(LibraryMetrics.rowStill.height)
                                .donePicture(read == true),
                            aspectRatio = previewAspectRatio,
                            frameAspectRatio = previewSlotAspectRatio,
                        )
                    }
                },
                words = {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        // The marks stay beside the title's first line when it takes more
                        val firstLine = Modifier.height(TextRole.Body.lineHeight)
                        // A locked chapter isn't counted as unread, so it isn't marked as one
                        val state = ChapterState(
                            read = read.takeIf { lock == null },
                            started = progress != null || progressFraction != null,
                            bookmark = bookmark,
                            labels = stateLabels,
                        )
                        if (state.read == false || bookmark) {
                            Row(
                                modifier = firstLine,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ChapterMarks(state)
                            }
                        }
                        Text(
                            text = chapterTitle(title, state.read, TextRole.Body),
                            modifier = Modifier.weight(1f, fill = false).saysChapterState(title, state),
                            role = TextRole.Body,
                            tone = if (read == true) ContentTone.Done else ContentTone.Inherit,
                            maxLines = if (wholeTitle) WHOLE_TITLE_MAX_LINES else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (hasMusic) {
                            Box(modifier = firstLine, contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.MusicNote,
                                    contentDescription = stringResource(MR.strings.pref_chapter_music),
                                    modifier = Modifier.size(TextRole.Body.lineHeight - spacing.xxs),
                                    tone = if (read == true) ContentTone.Done else ContentTone.Secondary,
                                )
                            }
                        }
                    }
                    ChapterDetails(
                        read = read == true,
                        number = number,
                        languageCode = language?.uppercase(),
                        kind = kind,
                        date = date,
                        duration = duration,
                        progress = progress,
                        scanlator = scanlator,
                        origin = origin,
                        workMarks = workMarks,
                        lock = lock,
                    )
                    if (note != null) {
                        Text(
                            text = note,
                            role = TextRole.Supporting,
                            tone = if (read == true) ContentTone.Done else ContentTone.Secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (progressFraction != null) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = spacing.xs),
                            progress = { progressFraction },
                            onContainer = selected,
                        )
                    }
                    if (summary != null) {
                        Text(
                            text = summary,
                            role = TextRole.Supporting,
                            tone = if (read == true) ContentTone.Done else ContentTone.Secondary,
                            maxLines = SUMMARY_MAX_LINES,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                trailing = {
                    if (
                        onInfoClick != null || trailing != null || lock != null || copies != null ||
                        LocalRowHoverActions.current?.shown == true
                    ) {
                        RowTrailing {
                            RowHoverActionButtons()
                            if (copies != null) ChapterCopiesChip(copies)
                            if (onInfoClick != null) {
                                IconButton(
                                    icon = MaterialSymbols.Rounded.Info,
                                    contentDescription = stringResource(MR.strings.action_details),
                                    onClick = onInfoClick,
                                )
                            }
                            if (lock != null) {
                                IconButton(
                                    icon = lock.icon,
                                    contentDescription = lock.state,
                                    onClick = onClick,
                                    enabled = enabled,
                                )
                            } else {
                                trailing?.invoke()
                            }
                        }
                    }
                },
                leadingGap = spacing.s,
                trailingGap = spacing.s,
                lineGap = spacing.xs,
            )
        }
    }
}

/**
 * The details line of a chapter: its [number], then its [lock], [languageCode] and [kind] as tags, then the rest joined
 * by dots.
 */
@Composable
internal fun ChapterDetails(
    read: Boolean,
    kind: String?,
    date: String?,
    duration: String?,
    progress: String?,
    scanlator: String?,
    number: String? = null,
    origin: String? = null,
    workMarks: List<ChapterWorkMark> = emptyList(),
    lock: ChapterLock? = null,
    languageCode: String? = null,
    languageName: String? = null,
) {
    val parts = listOfNotNull(
        lock?.let { it.state to DetailEmphasis.Lock },
        languageName?.let { it to DetailEmphasis.None },
        date?.let { it to DetailEmphasis.None },
        duration?.let { it to DetailEmphasis.None },
        progress?.let { it to DetailEmphasis.None },
        scanlator?.let { it to DetailEmphasis.None },
        origin?.let { it to DetailEmphasis.None },
    )
    val hasTags = lock != null || languageCode != null || kind != null
    if (number == null && parts.isEmpty() && !hasTags && workMarks.isEmpty()) return
    val warning = ContentTone.Warning.color()
    val numberStyle = if (read) {
        SpanStyle(fontWeight = FontWeight.Light)
    } else {
        // As strong as the title, where the rest of the line is quieter
        SpanStyle(color = LocalContentColor.current, fontWeight = FontWeight.Bold)
    }
    val text = buildAnnotatedString {
        // Tags stand between the number and the rest, so there it is a text of its own
        if (number != null && !hasTags) {
            withStyle(numberStyle) { append(number.setApart()) }
            if (parts.isNotEmpty()) append(DETAIL_SEPARATOR)
        }
        parts.forEachIndexed { index, (part, emphasis) ->
            if (index > 0) append(DETAIL_SEPARATOR)
            when (emphasis) {
                DetailEmphasis.None -> append(part.setApart())
                DetailEmphasis.Lock -> withStyle(SpanStyle(color = warning)) { append(part.setApart()) }
            }
        }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (number != null && hasTags) {
            Text(
                text = buildAnnotatedString { withStyle(numberStyle) { append(number) } },
                role = TextRole.Supporting,
                tone = if (read) ContentTone.Done else ContentTone.Inherit,
                maxLines = 1,
            )
        }
        if (lock != null) {
            Icon(
                imageVector = lock.icon,
                contentDescription = null,
                modifier = Modifier.size(TextRole.Supporting.lineHeight - KatariTheme.spacing.xxs),
                tone = ContentTone.Warning,
            )
        }
        if (languageCode != null) Badge(text = languageCode, tone = BadgeTone.Muted)
        if (kind != null) Badge(text = kind, tone = BadgeTone.Tertiary)
        if (text.isNotEmpty()) {
            Text(
                text = text,
                // The marks after the details stay in view however long the details run.
                modifier = Modifier.weight(1f, fill = false),
                role = TextRole.Supporting,
                tone = if (read) ContentTone.Done else ContentTone.Inherit,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ChapterWorkMarks(workMarks)
    }
}

/** How a details line part stands out: not at all, or toned as a chapter's [Lock]. */
private enum class DetailEmphasis {
    None,
    Lock,
}

/**
 * A chapter's lock at its source: [state] says it, such as "Locked" or "Unlocks in 9 days", and a lock that opens at a
 * set time is [scheduled].
 */
@Immutable
data class ChapterLock(
    val state: String,
    val scheduled: Boolean,
) {
    val icon: ImageVector
        get() = if (scheduled) MaterialSymbols.Rounded.LockClock else MaterialSymbols.Rounded.Lock
}

/**
 * Background work done or under way on a chapter, such as its translation, as [ChapterWorkMarks] shows it. [progress] is
 * how far work under way has come, such as "7/24", which [description] says too. [failure] is what pressing the mark of
 * failed work opens.
 */
@Immutable
data class ChapterWorkMark(
    val icon: ImageVector,
    val state: ChapterWorkMarkState,
    val description: String,
    val progress: String? = null,
    val failure: ChapterWorkFailureMenu? = null,
)

/** Why a chapter's work failed, over the [actions] that deal with it. */
@Immutable
data class ChapterWorkFailureMenu(
    val reason: String,
    val actions: List<ProblemAction>,
)

enum class ChapterWorkMarkState {
    Waiting,
    Working,
    Done,
    Failed,
}

/**
 * A small icon for each kind of work done or under way on a chapter, such as its translation, toned by its state: lit
 * when done or working, with how far it has come beside it while it works, and grey while it waits. Failed work shows a red warning sign instead, which opens a menu with
 * the reason and what to do about it, as a failed download's icon does. Place them after the text they follow, such as a
 * chapter's details; [role] is that text's role, which they match in height. Each reads its [ChapterWorkMark.description]
 * to screen readers.
 */
@Composable
fun ChapterWorkMarks(
    marks: List<ChapterWorkMark>,
    role: TextRole = TextRole.Supporting,
) {
    val size = Modifier.size(role.lineHeight - KatariTheme.spacing.xxs)
    marks.forEach { mark ->
        val failure = mark.failure
        if (failure == null) {
            WorkMarkIcon(mark, size)
        } else {
            FailedWorkMark(mark, failure, size)
        }
        mark.progress?.let {
            Text(
                text = it,
                // The icon's description says it already
                modifier = Modifier.clearAndSetSemantics {},
                role = role,
                tone = ContentTone.Primary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WorkMarkIcon(mark: ChapterWorkMark, modifier: Modifier) {
    val failed = mark.state == ChapterWorkMarkState.Failed
    Icon(
        imageVector = if (failed) MaterialSymbols.Rounded.Warning else mark.icon,
        contentDescription = mark.description,
        modifier = modifier,
        tone = when (mark.state) {
            ChapterWorkMarkState.Waiting -> ContentTone.Secondary
            ChapterWorkMarkState.Working, ChapterWorkMarkState.Done -> ContentTone.Primary
            ChapterWorkMarkState.Failed -> ContentTone.Error
        },
    )
}

@Composable
private fun FailedWorkMark(mark: ChapterWorkMark, failure: ChapterWorkFailureMenu, modifier: Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        HoverTooltip(failure.reason) {
            WorkMarkIcon(mark, modifier.pressable(onClick = { expanded = true }, role = Role.Button))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuProblem(failure.reason)
            DropdownMenuDivider()
            failure.actions.forEach { action ->
                DropdownMenuItem(
                    label = action.label,
                    onClick = {
                        expanded = false
                        action.onClick()
                    },
                    icon = action.icon,
                )
            }
        }
    }
}

/**
 * The other titles' copies a [ChapterRow] unfolds under it: [count] of them, besides the row's own. [onToggle] unfolds
 * or folds them.
 */
@Immutable
data class ChapterCopies(
    val count: Int,
    val expanded: Boolean,
    val onToggle: () -> Unit,
)

/** Counts every copy of the chapter, the row's own included, and unfolds the others. */
@Composable
private fun ChapterCopiesChip(copies: ChapterCopies) {
    val versions = pluralStringResource(MR.plurals.merge_versions_count, copies.count + 1, copies.count + 1)
    AssistChip(
        onClick = copies.onToggle,
        trailingIcon = if (copies.expanded) {
            MaterialSymbols.Rounded.KeyboardArrowUp
        } else {
            MaterialSymbols.Rounded.KeyboardArrowDown
        },
        onClickLabel = pluralStringResource(MR.plurals.merge_other_versions, copies.count, copies.count),
    ) {
        Text(
            text = (copies.count + 1).toString(),
            modifier = Modifier.clearAndSetSemantics { contentDescription = versions },
        )
    }
}

private const val SUMMARY_MAX_LINES = 2
private const val WHOLE_TITLE_MAX_LINES = 3
private const val DETAIL_SEPARATOR = " • "
