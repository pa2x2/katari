package app.katari.presentation.kit.theme.colorscheme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import app.katari.presentation.kit.theme.readableOn

/** This scheme with every content colour readable on the fills it is paired with; the fills stay as the theme has them. */
internal fun ColorScheme.withReadableContent(): ColorScheme {
    val surfaces = listOf(
        background,
        surface,
        surfaceContainerLowest,
        surfaceContainerLow,
        surfaceContainer,
        surfaceContainerHigh,
        surfaceContainerHighest,
    )
    fun Color.onSurfaces(): Color = surfaces.fold(this) { color, fill -> color.readableOn(fill) }
    return copy(
        onPrimary = onPrimary.readableOn(primary),
        onPrimaryContainer = onPrimaryContainer.readableOn(primaryContainer),
        onSecondary = onSecondary.readableOn(secondary),
        onSecondaryContainer = onSecondaryContainer.readableOn(secondaryContainer),
        onTertiary = onTertiary.readableOn(tertiary),
        onTertiaryContainer = onTertiaryContainer.readableOn(tertiaryContainer),
        onError = onError.readableOn(error),
        onErrorContainer = onErrorContainer.readableOn(errorContainer),
        inverseOnSurface = inverseOnSurface.readableOn(inverseSurface),
        onBackground = onBackground.readableOn(background),
        onSurface = onSurface.onSurfaces(),
        onSurfaceVariant = onSurfaceVariant.onSurfaces(),
    )
}
