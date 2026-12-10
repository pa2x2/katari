package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf

// Whether motion is reduced here: KatariTheme sets it from the system, read once for the whole app, and StillMotion
// adds held-still content to it
internal val LocalReducedMotion = compositionLocalOf { false }

/**
 * Holds [content] still while [still]: the kit's waits show a still indicator and [KatariTheme.reducedMotion] is true
 * inside, so content that moves, such as page turns and bars, jumps instead. For a screen that motion harms, such as a
 * reader on an e-ink panel, which leaves a ghost of every frame.
 */
@Composable
fun StillMotion(still: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalReducedMotion provides (still || LocalReducedMotion.current), content = content)
}
