package eu.kanade.tachiyomi.ui.reader.startup

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.runtime.usage.WaitsOnUser
import app.katari.entry.interactions.viewer.arrival.ChapterArrivalScreen
import app.katari.entry.interactions.viewer.missingsource.missingSourceFix
import app.katari.entry.ui.source.SourceFixer
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemScreen
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun ReaderStartupLoadingScreen(step: ReaderStartupStep?, onClose: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        container = SurfaceContainer.Background,
    ) {
        when (step) {
            null -> LoadingScreen()
            is ReaderStartupStep.Downloading -> ChapterArrivalScreen(step.arrival, onCancel = onClose)
            ReaderStartupStep.LoadingExtensions ->
                LoadingScreen(message = stringResource(MR.strings.reader_startup_loading_extensions))
            ReaderStartupStep.OpeningFile ->
                LoadingScreen(message = stringResource(MR.strings.reader_startup_opening_file))
            is ReaderStartupStep.AskingSource ->
                LoadingScreen(message = stringResource(MR.strings.reader_startup_asking_source, step.sourceName))
        }
    }
}

/**
 * The reader's chapter couldn't start: a problem screen like the book reader's. Its bar leads back, and Retry is offered
 * when trying again may help, or Close in its place. A missing source is brought back here, which opens the chapter. [singleTitle] is the title that is always one chapter, named instead
 * of speaking of a chapter; null for a series.
 */
@Composable
internal fun ReaderStartupErrorScreen(
    failure: ReaderStartupState.Failed,
    singleTitle: String?,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    sourceFixer: SourceFixer,
) {
    WaitsOnUser()
    val missing = failure.missingSource?.let { missingSourceFix(it, onFixed = onRetry) }
    ProblemScreen(
        heading = if (singleTitle != null) {
            stringResource(MR.strings.open_failed_named, singleTitle)
        } else {
            stringResource(MR.strings.transition_chapter_failed)
        },
        message = missing?.message ?: failure.message,
        navigateUp = onClose,
        actions = listOfNotNull(
            failure.fix?.let(sourceFixer::action),
            missing?.action,
            if (failure.canRetry && missing == null) {
                ProblemAction(stringResource(MR.strings.action_retry), onRetry, MaterialSymbols.Rounded.Refresh)
            } else {
                ProblemAction(stringResource(MR.strings.action_close), onClose)
            },
        ),
    )
}
