package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.OpenInBrowser
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.list.CollapsibleRowGroupHeader
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.theme.ContentTone
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entry.EntryMergeListActions
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.entry.chapters.EntryMergeVersion
import eu.kanade.tachiyomi.ui.entry.chapters.EntryMergeVersionFailure
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Heads a versions merge's chapters with the titles it holds. Folded, it names the title that reaches furthest, or the
 * titles whose refresh failed; unfolded, it lists each title with how far it reaches, when it last got a chapter and
 * which one is being read, and a failed title with its error, WebView and Retry.
 */
@Composable
internal fun MergeVersionsHeader(
    entry: Entry,
    versions: List<EntryMergeVersion>,
    expanded: Boolean,
    actions: EntryMergeListActions,
    modifier: Modifier = Modifier,
) {
    val failed = versions.filter { it.failure != null }
    val newest = versions.firstOrNull(EntryMergeVersion::newest)
    val summary = when {
        failed.size == 1 -> TonedSpan(
            stringResource(MR.strings.merge_version_failed, failed.single().name),
            ContentTone.Error,
        )
        failed.isNotEmpty() -> TonedSpan(
            pluralStringResource(MR.plurals.merge_refresh_failures, failed.size, failed.size),
            ContentTone.Error,
        )
        newest?.latest != null -> TonedSpan(
            stringResource(
                MR.strings.merge_versions_newest,
                newest.name,
                entryChapterShortNumber(entry, newest.latest),
            ),
        )
        else -> null
    }
    CollapsibleRowGroupHeader(
        title = pluralStringResource(MR.plurals.merge_versions_count, versions.size, versions.size),
        summary = listOfNotNull(summary),
        expanded = expanded,
        onClick = actions.onToggleVersions,
        modifier = modifier,
    )
    if (expanded) {
        RowGroup(
            rows = versions.map { version ->
                { MergeVersionRow(entry, version, actions) }
            },
        )
        RowGroupGap()
    }
}

@Composable
private fun MergeVersionRow(entry: Entry, version: EntryMergeVersion, actions: EntryMergeListActions) {
    val failure = version.failure
    val subtitle = if (failure != null) {
        failureText(failure)
    } else {
        listOfNotNull(
            version.latest?.let {
                stringResource(MR.strings.merge_version_reaches, entryChapterShortNumber(entry, it))
            },
            version.lastNewAt?.let { stringResource(MR.strings.merge_version_new, relativeDateText(it)) },
        ).joinToString(" · ")
    }
    SettingsRow(
        title = version.name,
        subtitle = subtitle,
        subtitleTone = if (failure != null) ContentTone.Error else ContentTone.Inherit,
        subtitleState = if (version.reading) {
            TonedSpan(stringResource(entry.type.entryTypePresentation().currentVersionLabel), ContentTone.Primary)
        } else {
            null
        },
        trailing = failure?.let { { TitleFailureActions(version.entryId, version.name, actions) } },
    )
}

/** WebView, where the app has one, and Retry for a title whose refresh failed. */
@Composable
internal fun TitleFailureActions(memberId: Long, name: String, actions: EntryMergeListActions) {
    actions.onOpenTitleWebView?.let { open ->
        IconButton(
            icon = MaterialSymbols.Rounded.OpenInBrowser,
            contentDescription = stringResource(MR.strings.action_web_view),
            onClick = { open(memberId) },
        )
    }
    IconButton(
        icon = MaterialSymbols.Rounded.Refresh,
        contentDescription = "${stringResource(MR.strings.action_retry)} · $name",
        onClick = { actions.onRetryTitle(memberId) },
    )
}

/** A failed refresh's error and when it happened. */
@Composable
internal fun failureText(failure: EntryMergeVersionFailure): String =
    listOfNotNull(failure.error, relativeDateText(failure.at)).joinToString(" · ")
