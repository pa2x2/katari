package app.katari.entry.interactions.book.reader

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.katari.entry.interactions.book.preparation.BookOpeningProgress
import app.katari.entry.interactions.viewer.arrival.ChapterArrivalScreen
import app.katari.entry.interactions.viewer.arrival.text
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun BookReaderLoadingScreen(progress: BookOpeningProgress?, onClose: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        container = SurfaceContainer.Background,
    ) {
        if (progress is BookOpeningProgress.Arriving) {
            ChapterArrivalScreen(progress.arrival, onCancel = onClose)
        } else {
            BookOpeningLoadingScreen(progress, stringResource(MR.strings.book_reader_loading))
        }
    }
}

/**
 * The wait while a book opens, naming the step [progress] reports once one has. Until then only the indicator shows,
 * described to accessibility services by [description].
 */
@Composable
internal fun BookOpeningLoadingScreen(
    progress: BookOpeningProgress?,
    description: String,
    modifier: Modifier = Modifier,
) {
    LoadingScreen(
        modifier = if (progress == null) modifier.semantics { contentDescription = description } else modifier,
        message = progress?.message(),
        progress = progress?.barFraction?.let { fraction -> { fraction } },
    )
}

@Composable
private fun BookOpeningProgress.message(): String = when (this) {
    is BookOpeningProgress.Arriving -> arrival.text()
    is BookOpeningProgress.Downloading -> stringResource(MR.strings.book_opening_downloading)
    BookOpeningProgress.Requesting,
    is BookOpeningProgress.Restoring,
    -> stringResource(MR.strings.book_opening_restoring)
    is BookOpeningProgress.Preparing,
    BookOpeningProgress.Saving,
    -> stringResource(MR.strings.book_opening_preparing)
}

private val BookOpeningProgress.barFraction: Float?
    get() = when (this) {
        BookOpeningProgress.Requesting, BookOpeningProgress.Saving -> null
        is BookOpeningProgress.Arriving -> arrival.progress.fraction
        is BookOpeningProgress.Downloading -> fraction
        is BookOpeningProgress.Restoring -> fraction
        is BookOpeningProgress.Preparing -> fraction
    }

@Composable
internal fun BookReaderDialogBackground() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        container = SurfaceContainer.Background,
    ) {}
}
