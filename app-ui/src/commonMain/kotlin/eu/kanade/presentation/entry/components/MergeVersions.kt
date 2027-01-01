package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.entry.ui.source.icon
import app.katari.entry.ui.source.label
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.KeyboardArrowDown
import app.katari.icons.materialsymbols.rounded.KeyboardArrowUp
import app.katari.icons.materialsymbols.rounded.OpenInBrowser
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.roundedfilled.Error
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entry.EntryMergeListActions
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.ui.entry.chapters.EntryMergeVersion
import eu.kanade.tachiyomi.ui.entry.chapters.EntryMergeVersionFailure
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Says at the end of the chapters' heading how many titles a versions merge holds and, in red, that one of them couldn't
 * refresh; pressing it shows or hides [MergeVersionList] below.
 */
@Composable
internal fun MergeVersionsToggle(
    versions: List<EntryMergeVersion>,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val failed = versions.filter { it.failure != null }
    Row(
        modifier = modifier
            .heightIn(min = KatariTheme.sizes.touchTarget)
            .pressable(onClick = onClick, ripple = false),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (failed.isNotEmpty()) {
            Icon(
                imageVector = MaterialSymbols.RoundedFilled.Error,
                contentDescription = failed.singleOrNull()
                    ?.let { stringResource(MR.strings.merge_version_failed, it.name) }
                    ?: pluralStringResource(MR.plurals.merge_refresh_failures, failed.size, failed.size),
                modifier = Modifier.size(KatariTheme.sizes.iconSmall),
                tone = ContentTone.Error,
            )
        }
        Text(
            text = pluralStringResource(MR.plurals.merge_versions_count, versions.size, versions.size),
            role = TextRole.Label,
            tone = ContentTone.Secondary,
            maxLines = 1,
        )
        Icon(
            imageVector = if (expanded) {
                MaterialSymbols.Rounded.KeyboardArrowUp
            } else {
                MaterialSymbols.Rounded.KeyboardArrowDown
            },
            contentDescription = null,
            tone = ContentTone.Secondary,
        )
    }
}

/**
 * The titles of a versions merge, each with how far it reaches, when it last got a chapter and which one is being read,
 * and a failed title with its error, WebView and Retry.
 */
@Composable
internal fun MergeVersionList(
    entry: Entry,
    versions: List<EntryMergeVersion>,
    actions: EntryMergeListActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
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
            version.latest?.let { entryChapterShortNumber(entry.type, it) }
                ?.let { stringResource(MR.strings.merge_version_reaches, it) },
            version.lastNewAt?.let { stringResource(MR.strings.merge_version_new, relativeDateText(it)) },
        ).joinToLine()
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
        trailing = failure?.let { { TitleFailureActions(version.entryId, version.name, it, actions) } },
    )
}

/**
 * Retry for a title whose refresh failed, after what its source needs of the person, or WebView where the source asks
 * nothing and the app has one.
 */
@Composable
internal fun TitleFailureActions(
    memberId: Long,
    name: String,
    failure: EntryMergeVersionFailure,
    actions: EntryMergeListActions,
) {
    failure.fix?.let { fix ->
        IconButton(
            icon = fix.icon,
            contentDescription = stringResource(fix.label),
            onClick = { actions.onFixTitle(memberId) },
        )
    } ?: actions.onOpenTitleWebView?.let { open ->
        IconButton(
            icon = MaterialSymbols.Rounded.OpenInBrowser,
            contentDescription = stringResource(MR.strings.action_web_view),
            onClick = { open(memberId) },
        )
    }
    IconButton(
        icon = MaterialSymbols.Rounded.Refresh,
        contentDescription = joinToLine(stringResource(MR.strings.action_retry), name),
        onClick = { actions.onRetryTitle(memberId) },
    )
}

/** A failed refresh's error and when it happened. */
@Composable
internal fun failureText(failure: EntryMergeVersionFailure): String =
    listOfNotNull(failure.error, relativeDateText(failure.at)).joinToLine()
