package app.katari.entry.interactions.viewer.single

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.interactions.viewer.single.ViewedSingleTitle.Leaving
import app.katari.entry.interactions.viewer.single.ViewedSingleTitle.LibraryQuestion
import app.katari.entry.ui.library.ChangeCategoryDialog
import app.katari.entry.ui.library.RemoveFromLibraryDialog
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.core.common.preference.mapAsCheckboxState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Answers over a viewer what [single] asks for: what adding it to the library, or removing it, needs to know, and
 * leaving for its details page, where possible duplicates can be compared and merged, or for a title picked at its end.
 */
@Composable
fun ViewedSingleTitleRequests(
    single: ViewedSingleTitle,
    onOpenDetails: () -> Unit,
    onOpenRelated: (entryId: Long) -> Unit,
) {
    val openDetails by rememberUpdatedState(onOpenDetails)
    val openRelated by rememberUpdatedState(onOpenRelated)
    LaunchedEffect(single) {
        single.leaving.collect { leaving ->
            when (leaving) {
                Leaving.ForDetails -> openDetails()
                is Leaving.ForRelated -> openRelated(leaving.entryId)
            }
        }
    }
    val question by single.question.collectAsState()
    when (val asked = question) {
        null -> Unit
        is LibraryQuestion.Categories -> ChangeCategoryDialog(
            initialSelection = asked.categories.mapAsCheckboxState { it.id in asked.selectedIds },
            onDismissRequest = single::dismissQuestion,
            onEditCategories = null,
            onConfirm = { include, _ -> single.addToCategories(asked.entry, include) },
        )
        is LibraryQuestion.Duplicates -> DuplicatesDialog(
            titles = asked.titles,
            onDismissRequest = single::dismissQuestion,
            onAddAnyway = { single.addDespiteDuplicates(asked.entry) },
            onOpenDetails = onOpenDetails,
        )
        is LibraryQuestion.Remove -> RemoveFromLibraryDialog(
            names = listOf(asked.entry.displayTitle),
            mergedEntries = emptyList(),
            alsoDeleteLabel = single.alsoDeleteLabel(asked),
            removeDownloads = asked.removal.removeDownloads,
            stayingDownloads = single.stayingDownloads(asked),
            onDismissRequest = single::dismissQuestion,
            onConfirm = { removeDownloads -> single.remove(asked, removeDownloads) },
        )
    }
}

@Composable
private fun DuplicatesDialog(
    titles: List<String>,
    onDismissRequest: () -> Unit,
    onAddAnyway: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.possible_duplicates_title),
        confirm = DialogAction(
            label = stringResource(MR.strings.action_add_anyway),
            onClick = {
                onDismissRequest()
                onAddAnyway()
            },
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        neutral = DialogAction(
            label = stringResource(MR.strings.action_details),
            onClick = {
                onDismissRequest()
                onOpenDetails()
            },
        ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
            titles.take(MAX_SHOWN_DUPLICATES).forEach { title ->
                Text(text = title, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private const val MAX_SHOWN_DUPLICATES = 5
