package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

internal val LocalStillMotion = staticCompositionLocalOf { false }

/**
 * Holds [content] still while [still]: the kit's waits show a still indicator and [KatariTheme.reducedMotion] is true
 * inside, so content that moves, such as page turns and bars, jumps instead. For a screen that motion harms, such as a
 * reader on an e-ink panel, which leaves a ghost of every frame.
 */
@Composable
fun StillMotion(still: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStillMotion provides (still || LocalStillMotion.current), content = content)
}
