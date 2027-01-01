package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.interactions.migration.EntryMigrationAvailability
import app.katari.entry.interactions.migration.EntryMigrationFeature
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.content.TonedText
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.list.CoverChoiceDetail
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.coverChoiceItems
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.ui.di.LocalAppUiGraph
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.visualName
import tachiyomi.domain.entry.model.DuplicateEntryCandidate
import tachiyomi.domain.entry.model.DuplicateMatchReason
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.model.SourceDisplayInfo
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Warns that entries already in the library look like the one being added: each as a cover row with its source,
 * status and author, what else about it matched, and Open, Merge and Migrate. Add anyway is the sheet's main action.
 */
@Composable
fun DuplicateEntrySheet(
    duplicates: List<DuplicateEntryCandidate>,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
    onOpenEntry: (entry: Entry) -> Unit,
    onMigrate: (entry: Entry) -> Unit,
    /** Merges the title being added with this library entry, which becomes the merged entry's root. */
    onMerge: (entry: Entry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val graph = LocalAppUiGraph.current
    val sourceManager = remember { graph.sourceManager }
    val migration = remember { graph.entryMigrationFeature }

    Sheet(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
        frame = ScreenFrame.Wide,
        capHeight = true,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetHeader(title = stringResource(MR.strings.possible_duplicates_title))

            RowGroupNote(stringResource(MR.strings.possible_duplicates_summary))

            RowList(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) {
                coverChoiceItems(
                    items = duplicates,
                    key = { it.entry.id },
                    detail = CoverChoiceDetail.Full,
                    cover = { DuplicateEntryCover(it.entry) },
                ) { duplicate ->
                    DuplicateEntryLines(
                        duplicate = duplicate,
                        sourceInfo = sourceManager.getDisplayInfo(duplicate.entry.source),
                        onOpenEntry = {
                            onDismissRequest()
                            onOpenEntry(duplicate.entry)
                        },
                        onMerge = {
                            onDismissRequest()
                            onMerge(duplicate.entry)
                        },
                        onMigrate = if (migration.supportsDuplicateMigration(duplicate.entry)) {
                            {
                                onDismissRequest()
                                onMigrate(duplicate.entry)
                            }
                        } else {
                            null
                        },
                    )
                }
            }

            SheetActions(
                confirm = DialogAction(
                    label = stringResource(MR.strings.action_add_anyway),
                    onClick = {
                        onDismissRequest()
                        onConfirm()
                    },
                ),
                dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
            )
        }
    }
}

@Composable
private fun DuplicateEntryCover(entry: Entry) {
    EntryCover.Book(
        data = ImageRequest.Builder(LocalPlatformContext.current)
            .data(entry)
            .crossfade(true)
            .build(),
        title = entry.displayTitle,
        modifier = Modifier.fillMaxSize(),
        frame = CoverFrame.Thumbnail,
    )
}

@Composable
private fun ColumnScope.DuplicateEntryLines(
    duplicate: DuplicateEntryCandidate,
    sourceInfo: SourceDisplayInfo,
    onOpenEntry: () -> Unit,
    onMerge: () -> Unit,
    onMigrate: (() -> Unit)?,
) {
    val entry = duplicate.entry
    Text(
        text = entry.displayTitle,
        role = TextRole.ItemTitle,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    TonedText(
        spans = listOfNotNull(
            if (sourceInfo.isMissing) {
                TonedSpan(
                    stringResource(MR.strings.source_not_installed, sourceInfo.visualName()),
                    ContentTone.Error,
                )
            } else {
                TonedSpan(sourceInfo.name)
            },
            TonedSpan(entry.status.presentation().label),
            TonedSpan(duplicate.count.countLabel(entry.type)),
            entry.author?.takeIf { it.isNotBlank() }?.let(::TonedSpan),
        ),
        role = TextRole.Supporting,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    // The same title needs no telling: both are read right here
    if (duplicate.reasons != listOf(DuplicateMatchReason.Title)) {
        Text(
            text = duplicate.reasons.label(),
            role = TextRole.Supporting,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Row(
        modifier = Modifier.padding(top = KatariTheme.spacing.s),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
    ) {
        Button(
            label = stringResource(MR.strings.action_open),
            onClick = onOpenEntry,
            style = ButtonStyle.Tonal,
            size = ButtonSize.Small,
        )
        Button(
            label = stringResource(MR.strings.action_merge),
            onClick = onMerge,
            style = ButtonStyle.Tonal,
            size = ButtonSize.Small,
        )
        if (onMigrate != null) {
            Button(
                label = stringResource(MR.strings.action_migrate),
                onClick = onMigrate,
                size = ButtonSize.Small,
            )
        }
    }
}

internal fun EntryMigrationFeature.supportsDuplicateMigration(entry: Entry): Boolean {
    return availability(entry) is EntryMigrationAvailability.Available
}

@Composable
private fun Long.countLabel(entryType: EntryType): String {
    return pluralStringResource(entryType.entryTypePresentation().childCountPlural, toInt(), this)
}

@Composable
internal fun List<DuplicateMatchReason>.label(): String = map { it.label() }.joinToLine()

@Composable
private fun DuplicateMatchReason.label(): String {
    return when (this) {
        DuplicateMatchReason.Title -> stringResource(MR.strings.title)
        is DuplicateMatchReason.OtherName -> stringResource(MR.strings.possible_duplicates_reason_other_name, name)
        DuplicateMatchReason.SamePage -> stringResource(MR.strings.possible_duplicates_reason_same_page)
        DuplicateMatchReason.Description -> stringResource(MR.strings.possible_duplicates_reason_description)
        DuplicateMatchReason.Author -> stringResource(MR.strings.author)
    }
}
