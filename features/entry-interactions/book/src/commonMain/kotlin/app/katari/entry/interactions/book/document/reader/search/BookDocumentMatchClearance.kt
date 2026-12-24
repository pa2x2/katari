package app.katari.entry.interactions.book.document.reader.search

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import app.katari.presentation.kit.theme.KatariTheme

/**
 * Keeps the match being shown clear of the on-screen keyboard in the paged modes, which can't scroll to it: the page
 * moves up by as much as the keyboard covers. Laying it out in the room left would cut the chapter into other pages.
 */
internal class BookDocumentMatchClearance {
    private var page: LayoutCoordinates? = null
    private var shownIn: Any? = null
    private var matchBottom by mutableStateOf<Float?>(null)

    /** The match shown starts at [character] of [text], which [owner] draws. */
    fun onMatchPlaced(owner: Any, text: LayoutCoordinates, character: Rect) {
        val page = page?.takeIf { it.isAttached } ?: return
        shownIn = owner
        // Vertical text is turned on its side, and either corner of it may be the lower one
        matchBottom = maxOf(
            page.localPositionOf(text, character.topLeft).y,
            page.localPositionOf(text, character.bottomRight).y,
        )
    }

    fun onMatchGone(owner: Any) {
        if (shownIn != owner) return
        shownIn = null
        matchBottom = null
    }

    @Composable
    fun pageModifier(): Modifier {
        val keyboard = WindowInsets.ime
        val gap = KatariTheme.spacing.xl
        return Modifier
            .graphicsLayer {
                val covered = keyboard.getBottom(this).toFloat()
                val bottom = matchBottom ?: return@graphicsLayer
                translationY = -(bottom + gap.toPx() - (size.height - covered)).coerceIn(0f, covered)
            }
            .onPlaced { page = it }
    }
}

/** Null where the reader scrolls to a match instead. */
internal val LocalBookDocumentMatchClearance = staticCompositionLocalOf<BookDocumentMatchClearance?> { null }
