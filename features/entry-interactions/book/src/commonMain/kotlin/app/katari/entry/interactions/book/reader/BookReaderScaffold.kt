package app.katari.entry.interactions.book.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import app.katari.core.platform.clipboard.TextClipboard
import app.katari.core.platform.power.PowerSource
import app.katari.core.platform.time.SystemClockFormat
import app.katari.entry.interactions.book.reader.layout.BookReaderRoundedCornerSafeArea
import app.katari.entry.interactions.book.reader.layout.bookReaderPageInsets
import app.katari.entry.interactions.book.reader.translation.BookSelectionTranslationController
import app.katari.presentation.kit.content.PagePaper
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.translation.ui.presentation.CoordinatedTranslationSessionHost
import app.katari.translation.ui.presentation.TranslationResultSpeechState
import app.katari.translation.ui.presentation.TranslationResultSpeechTarget

/**
 * Owns the safe reading viewport and progress placement for BOOK reader content.
 *
 * Processor chrome remains a full-screen overlay. Ambient progress is drawn inside the reading viewport. Under
 * scrolling text, the footer reserves its row below the viewport and shows in the chrome's overlay; while
 * [pagesCarryFooter], each page draws its own footer, which turns with it, and the viewport reaches the bottom of the
 * screen.
 */
@Composable
internal fun BookReaderScaffold(
    progress: BookReaderProgress?,
    pagesCarryFooter: Boolean,
    modifier: Modifier = Modifier,
    showTimeAndBattery: Boolean,
    powerSource: PowerSource,
    clockFormat: SystemClockFormat,
    translationController: BookSelectionTranslationController? = null,
    /** Takes what the translation popup copies. */
    textClipboard: TextClipboard,
    /** Opens the documentation links the translation popup offers. */
    openLink: (String) -> Unit,
    translationSpeechState: TranslationResultSpeechState = TranslationResultSpeechState(),
    onTranslationSpeechToggle: ((TranslationResultSpeechTarget) -> Unit)? = null,
    onTranslationPopupBoundsChanged: (Rect?) -> Unit = {},
    translationSnackbarHostState: SnackbarHostState? = null,
    translationTheme: @Composable (@Composable () -> Unit) -> Unit = { content -> content() },
    onRootPositionInWindow: (Offset) -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.(@Composable () -> Unit) -> Unit = {},
) {
    val showsFooter = !pagesCarryFooter && progress.showsFooter(showTimeAndBattery)

    // The reader's paper, which a turning leaf reaches across, the margin under the status bar included
    PagePaper(
        modifier = modifier.onGloballyPositioned { coordinates ->
            onRootPositionInWindow(coordinates.positionInWindow())
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                content()
                progress?.let {
                    BookReaderRoundedCornerSafeArea(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(bookReaderPageInsets),
                    ) { roundedCornerInsets ->
                        BookReaderAmbientProgressIndicator(
                            progress = it,
                            roundedCornerInsets = roundedCornerInsets,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
            if (!pagesCarryFooter) {
                BookReaderFooterRow(
                    progress = progress,
                    showsTimeAndBattery = showTimeAndBattery,
                    powerSource = powerSource,
                    clockFormat = clockFormat,
                    modifier = Modifier
                        .graphicsLayer { alpha = 0f }
                        .semantics {
                            hideFromAccessibility()
                        },
                )
            }
        }
        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            overlay {
                if (showsFooter) {
                    BookReaderFooterRow(
                        progress = progress,
                        showsTimeAndBattery = showTimeAndBattery,
                        powerSource = powerSource,
                        clockFormat = clockFormat,
                    )
                }
            }
        }
        if (translationController != null) {
            translationTheme {
                CoordinatedTranslationSessionHost(
                    coordinator = translationController.hostCoordinator,
                    openLink = openLink,
                    clipboard = textClipboard,
                    modifier = Modifier.fillMaxSize(),
                    onDismiss = translationController::dismissTranslation,
                    onPopupBoundsChanged = onTranslationPopupBoundsChanged,
                    speechState = translationSpeechState,
                    onSpeechToggle = onTranslationSpeechToggle,
                    snackbarHostState = translationSnackbarHostState,
                )
            }
        }
    }
}
