package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf

// Whether motion is reduced here: KatariTheme sets it from the system, read once for the whole app, and EInkScreen
// adds content on an e-ink screen to it
internal val LocalReducedMotion = compositionLocalOf { false }

// Whether the content here shows on an e-ink screen
internal val LocalEInkScreen = compositionLocalOf { false }

/**
 * Marks [content] as showing on an e-ink screen while [on], such as a reader with its e-ink setting on. Such a screen
 * leaves a ghost of every frame of motion and shows a translucent fill as a dithered grey, so inside, motion is held
 * still (the kit's waits show a still indicator and [KatariTheme.reducedMotion] is true, so content that moves, such
 * as page turns and bars, jumps instead) and overlay pills and panels, such as a reader's, are drawn solid, edged with
 * a hairline.
 */
@Composable
fun EInkScreen(on: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalReducedMotion provides (on || LocalReducedMotion.current),
        LocalEInkScreen provides (on || LocalEInkScreen.current),
        content = content,
    )
}
