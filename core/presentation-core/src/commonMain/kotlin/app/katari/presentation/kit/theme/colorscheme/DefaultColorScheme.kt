package app.katari.presentation.kit.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Colors for Default theme, from the app icon: indigo #18253F, clay #D8895F and cream #F4F1E8, the palette the
 * website uses. Dark puts cream text and a clay accent on indigo; light puts indigo text and accent on cream.
 */
internal object DefaultColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = Color(0xFFE8A27C),
        onPrimary = Color(0xFF4A2210),
        primaryContainer = Color(0xFF6A3A20),
        onPrimaryContainer = Color(0xFFFFDBC9),
        inversePrimary = Color(0xFF24407A),
        secondary = Color(0xFFE8A27C), // Unread badge
        onSecondary = Color(0xFF4A2210), // Unread badge text
        secondaryContainer = Color(0xFF3A5590),
        onSecondaryContainer = Color(0xFFDCE4F6),
        tertiary = Color(0xFFA6D49C), // Downloaded badge
        onTertiary = Color(0xFF133810), // Downloaded badge text
        tertiaryContainer = Color(0xFF2B5026),
        onTertiaryContainer = Color(0xFFC2F0B6),
        background = Color(0xFF111A2D),
        onBackground = Color(0xFFF1EEE6),
        surface = Color(0xFF111A2D),
        onSurface = Color(0xFFF1EEE6),
        surfaceVariant = Color(0xFF1D2A46), // Navigation bar background (ThemePrefWidget)
        onSurfaceVariant = Color(0xFFB3BDCD),
        surfaceTint = Color(0xFFE8A27C),
        inverseSurface = Color(0xFFF1EEE6),
        inverseOnSurface = Color(0xFF1A2640),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF7D879C),
        outlineVariant = Color(0xFF435275),
        surfaceContainerLowest = Color(0xFF0F1729),
        surfaceContainerLow = Color(0xFF152036),
        surfaceContainer = Color(0xFF1A2640), // Navigation bar background
        surfaceContainerHigh = Color(0xFF22314F),
        surfaceContainerHighest = Color(0xFF2A3A5C),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFF24407A),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD7E0F4),
        onPrimaryContainer = Color(0xFF0B1A38),
        inversePrimary = Color(0xFFE8A27C),
        secondary = Color(0xFF24407A), // Unread badge
        onSecondary = Color(0xFFFFFFFF), // Unread badge text
        secondaryContainer = Color(0xFFD7E0F4),
        onSecondaryContainer = Color(0xFF0B1A38),
        tertiary = Color(0xFF3D6B35), // Downloaded badge
        onTertiary = Color(0xFFFFFFFF), // Downloaded badge text
        tertiaryContainer = Color(0xFFC5EDB9),
        onTertiaryContainer = Color(0xFF0A2106),
        background = Color(0xFFF4F1E8),
        onBackground = Color(0xFF18253F),
        surface = Color(0xFFF4F1E8),
        onSurface = Color(0xFF18253F),
        surfaceVariant = Color(0xFFE9E4D7), // Navigation bar background (ThemePrefWidget)
        onSurfaceVariant = Color(0xFF4A5469),
        surfaceTint = Color(0xFF24407A),
        inverseSurface = Color(0xFF1A2640),
        inverseOnSurface = Color(0xFFF1EEE6),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF787F90),
        outlineVariant = Color(0xFFCCC6B6),
        surfaceContainerLowest = Color(0xFFEFEBE1),
        surfaceContainerLow = Color(0xFFF0ECE2),
        surfaceContainer = Color(0xFFE9E4D7), // Navigation bar background
        surfaceContainerHigh = Color(0xFFFBF9F4),
        // Darker than High, so row group cards and search fields stand out on a sheet, which is High
        surfaceContainerHighest = Color(0xFFE2DCCD),
    )
}
