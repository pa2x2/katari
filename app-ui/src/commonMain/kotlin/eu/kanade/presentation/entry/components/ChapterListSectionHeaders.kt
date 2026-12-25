package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.viewer.chrome.ui.group.chapterGroupTitle
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.OpenInNew
import app.katari.icons.materialsymbols.rounded.SelectAll
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.list.CollapsibleRowGroupHeader
import app.katari.presentation.kit.list.CollapsibleRowGroupSubheader
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.theme.ContentTone
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entry.EntryMergeListActions
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.entry.chapters.EntryMergeVersionFailure
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Heads one title's chapters in a merge of parts; tapping it shows or hides them, a long press selects them, and its
 * open button, [onOpen], opens the title on its own. It says when the title last got a chapter, and while its last
 * refresh failed, the error with WebView and Retry.
 */
@Composable
internal fun MergedMemberHeader(
    memberId: Long,
    title: String,
    sourceName: String?,
    childCount: Int?,
    unreadCount: Int,
    lastNewAt: Long?,
    failure: EntryMergeVersionFailure?,
    expanded: Boolean,
    entryType: EntryType,
    actions: EntryMergeListActions,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val counts = when (childCount) {
        null -> null
        0 -> stringResource(entryType.entryTypePresentation().noChildrenYetLabel)
        else -> chapterCountSummary(sourceName = null, childCount, unreadCount, entryType)
    }
    // The summary keeps to two lines, so a failure comes right after the source, which tells titles apart: while a
    // title fails, its error matters more than its counts.
    val summary = listOfNotNull(
        sourceName?.let { TonedSpan(it) },
        failure?.let { TonedSpan(failureText(it), ContentTone.Error) },
        counts?.let { TonedSpan(it) },
        lastNewAt?.let { TonedSpan(stringResource(MR.strings.merge_version_new, relativeDateText(it))) },
    )
    ContextMenuBox(
        menu = { close -> SelectChildrenMenuItem(close, entryType) { actions.onSelectTitle(memberId) } },
        modifier = modifier,
    ) {
        CollapsibleRowGroupHeader(
            title = title,
            summary = summary,
            expanded = expanded,
            onClick = onClick,
            onLongClick = { actions.onSelectTitle(memberId) },
            error = failure != null,
            actions = {
                if (failure != null) TitleFailureActions(memberId, title, failure, actions)
                IconButton(
                    icon = MaterialSymbols.AutoMirroredRounded.OpenInNew,
                    contentDescription = stringResource(MR.strings.action_open_named, title),
                    onClick = onOpen,
                )
            },
        )
    }
}

/**
 * Heads one group of chapters, such as a volume; a null [title] stands for the chapters in no group. Tapping it shows or
 * hides them and a long press selects them. A [nested] header sits inside its merged member's card.
 */
@Composable
internal fun ChapterGroupHeader(
    title: ChapterGroupTitle?,
    childCount: Int,
    unreadCount: Int,
    expanded: Boolean,
    nested: Boolean,
    entryType: EntryType,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val presentation = entryType.entryTypePresentation()
    val shownTitle = title?.let { chapterGroupTitle(it) } ?: stringResource(presentation.otherChildrenLabel)
    val summary = if (childCount == 0) {
        stringResource(presentation.noChildrenYetLabel)
    } else {
        chapterCountSummary(sourceName = null, childCount, unreadCount, entryType)
    }
    ContextMenuBox(menu = { close -> SelectChildrenMenuItem(close, entryType, onLongClick) }, modifier = modifier) {
        if (nested) {
            CollapsibleRowGroupSubheader(
                title = shownTitle,
                summary = summary,
                expanded = expanded,
                onClick = onClick,
                onLongClick = onLongClick,
            )
        } else {
            CollapsibleRowGroupHeader(
                title = shownTitle,
                summary = summary,
                expanded = expanded,
                onClick = onClick,
                onLongClick = onLongClick,
            )
        }
    }
}

@Composable
private fun SelectChildrenMenuItem(close: () -> Unit, entryType: EntryType, onSelect: () -> Unit) {
    DropdownMenuItem(
        label = stringResource(entryType.entryTypePresentation().selectGroupChildrenLabel),
        onClick = {
            close()
            onSelect()
        },
        icon = MaterialSymbols.Rounded.SelectAll,
    )
}
