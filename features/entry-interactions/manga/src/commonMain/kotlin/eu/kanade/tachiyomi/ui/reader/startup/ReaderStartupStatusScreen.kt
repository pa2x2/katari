package eu.kanade.tachiyomi.ui.reader.startup

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.runtime.usage.WaitsOnUser
import app.katari.entry.interactions.source.EntrySignInPage
import app.katari.entry.interactions.viewer.missingsource.missingSourceFix
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.AccountCircle
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemScreen
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun ReaderStartupLoadingScreen(step: ReaderStartupStep?) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        container = SurfaceContainer.Background,
    ) {
        LoadingScreen(message = step?.label())
    }
}

@Composable
private fun ReaderStartupStep.label(): String = when (this) {
    ReaderStartupStep.LoadingExtensions -> stringResource(MR.strings.reader_startup_loading_extensions)
    ReaderStartupStep.OpeningFile -> stringResource(MR.strings.reader_startup_opening_file)
    is ReaderStartupStep.AskingSource -> stringResource(MR.strings.reader_startup_asking_source, sourceName)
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
    onSignIn: ((EntrySignInPage) -> Unit)?,
) {
    WaitsOnUser()
    val signIn = failure.signIn
    val fix = failure.missingSource?.let { missingSourceFix(it, onFixed = onRetry) }
    ProblemScreen(
        heading = if (singleTitle != null) {
            stringResource(MR.strings.open_failed_named, singleTitle)
        } else {
            stringResource(MR.strings.transition_chapter_failed)
        },
        message =
        signIn?.let { stringResource(MR.strings.sign_in_to, it.sourceName) } ?: fix?.message ?: failure.message,
        navigateUp = onClose,
        actions = listOfNotNull(
            signIn?.let { page ->
                onSignIn?.let { open ->
                    ProblemAction(
                        stringResource(MR.strings.action_sign_in),
                        { open(page) },
                        MaterialSymbols.Rounded.AccountCircle,
                    )
                }
            },
            fix?.action,
            if (failure.canRetry && fix == null) {
                ProblemAction(stringResource(MR.strings.action_retry), onRetry, MaterialSymbols.Rounded.Refresh)
            } else {
                ProblemAction(stringResource(MR.strings.action_close), onClose)
            },
        ),
    )
}
