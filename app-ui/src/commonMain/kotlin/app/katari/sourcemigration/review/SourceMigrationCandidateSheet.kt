package app.katari.sourcemigration.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Check
import app.katari.icons.materialsymbols.rounded.Search
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeGroup
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.coverChoiceItems
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.sourcemigration.review.components.SourceMigrationEntryCover
import app.katari.sourcemigration.review.components.SourceMigrationEntryDetailsButton
import app.katari.sourcemigration.review.components.SourceMigrationEntryLines
import app.katari.sourcemigration.review.components.sourceMigrationMatchKindLabel
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import app.katari.sourcemigration.session.model.SourceMigrationSessionItem
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun Screen.SourceMigrationCandidateSheet(
    sessionId: SourceMigrationSessionId,
    item: SourceMigrationSessionItem,
    onDismissRequest: () -> Unit,
) {
    val navigator = LocalNavigator.currentOrThrow
    val viewModel = assistedMetroViewModel<_, SourceMigrationCandidateSheetViewModel.Factory>(
        key = item.sourceEntryId.toString(),
    ) {
        create(sessionId, item.sourceEntryId)
    }
    val state by viewModel.state.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.events.collect {
            onDismissRequest()
        }
    }

    LaunchedEffect(state.detailsEntryId) {
        state.detailsEntryId?.let { entryId ->
            viewModel.consumeDetailsEntry()
            navigator.push(EntryScreen(entryId, fromSource = true))
        }
    }

    Sheet(onDismissRequest = onDismissRequest, frame = ScreenFrame.Wide) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetHeader(title = stringResource(MR.strings.sourceMigrationReview_chooseReplacement))
            when {
                !state.isLoaded -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(KatariTheme.spacing.l),
                        contentAlignment = Alignment.Center,
                    ) {
                        LoadingIndicator()
                    }
                }
                state.candidates.isNotEmpty() -> {
                    RowList(modifier = Modifier.weight(1f, fill = false)) {
                        coverChoiceItems(
                            items = state.candidates,
                            key = { "${it.candidate.targetSourceId}:${it.candidate.targetUrl}" },
                            selected = { it.isChosenFor(item) },
                            onClick = if (state.isWorking) {
                                null
                            } else {
                                { viewModel.select(it.candidate) }
                            },
                            cover = { SourceMigrationEntryCover(it.candidate.targetThumbnailUrl) },
                            trailing = { candidate ->
                                CandidateTrailing(
                                    selected = candidate.isChosenFor(item),
                                    enabled = !state.isWorking,
                                    onDetailsClick = { viewModel.openDetails(candidate.candidate) },
                                )
                            },
                        ) { candidate ->
                            SourceMigrationEntryLines(
                                title = candidate.candidate.targetTitle,
                                supportingText = candidate.sourceName,
                                supportingTrailing = {
                                    BadgeGroup {
                                        Badge(text = sourceMigrationMatchKindLabel(candidate.candidate.matchKind))
                                    }
                                },
                            )
                        }
                    }
                }
            }
            if (state.failed) {
                RowGroupNote(
                    text = stringResource(MR.strings.sourceMigrationReview_replacementRejected),
                    tone = ContentTone.Error,
                )
            }
            Column(
                modifier = Modifier.padding(KatariTheme.spacing.m),
                verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
            ) {
                if (item.selectedTargetEntryId != null) {
                    Button(
                        label = stringResource(MR.strings.sourceMigrationReview_clearReplacement),
                        onClick = viewModel::clearSelection,
                        modifier = Modifier.fillMaxWidth(),
                        style = ButtonStyle.Text,
                        enabled = !state.isWorking,
                    )
                }
                Button(
                    label = stringResource(MR.strings.sourceMigrationReview_searchAgain),
                    onClick = viewModel::searchAgain,
                    modifier = Modifier.fillMaxWidth(),
                    icon = MaterialSymbols.Rounded.Search,
                    enabled = !state.isWorking,
                    loading = state.isWorking,
                )
            }
        }
    }
}

private fun SourceMigrationCandidateItem.isChosenFor(item: SourceMigrationSessionItem): Boolean =
    candidate.targetSourceId == item.targetSourceId && candidate.targetUrl == item.targetUrl

@Composable
private fun CandidateTrailing(selected: Boolean, enabled: Boolean, onDetailsClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (selected) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Check,
                contentDescription = stringResource(MR.strings.selected),
                tone = ContentTone.Primary,
            )
        }
        SourceMigrationEntryDetailsButton(onClick = onDetailsClick, enabled = enabled)
    }
}
