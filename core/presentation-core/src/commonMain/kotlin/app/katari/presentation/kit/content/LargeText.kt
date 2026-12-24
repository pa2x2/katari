package app.katari.presentation.kit.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity

/**
 * Whether text is set so large that a line laid out for one size of text no longer holds what it was made for. What
 * gives way then is each component's to say, such as a row's details taking a second line.
 */
internal val isTextLarge: Boolean
    @Composable
    @ReadOnlyComposable
    get() = LocalDensity.current.fontScale >= LARGE_FONT_SCALE

private const val LARGE_FONT_SCALE = 1.3f
