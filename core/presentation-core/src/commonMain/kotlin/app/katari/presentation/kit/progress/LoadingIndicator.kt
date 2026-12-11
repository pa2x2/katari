package app.katari.presentation.kit.progress

import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.color
import androidx.compose.material3.LoadingIndicator as MaterialLoadingIndicator

/**
 * The app's only indeterminate wait indicator: the Material 3 Expressive morphing shapes that
 * Android's own UI uses, holding one shape still where motion is reduced. Determinate progress keeps its ring or bar so
 * the amount stays readable.
 */
@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier,
    tone: ContentTone = ContentTone.Primary,
) {
    val color = tone.color(fallback = LocalContentColor.current)
    if (KatariTheme.reducedMotion) {
        MaterialLoadingIndicator(
            progress = { 0f },
            modifier = modifier,
            color = color,
            polygons = LoadingIndicatorDefaults.IndeterminateIndicatorPolygons,
        )
    } else {
        MaterialLoadingIndicator(modifier = modifier, color = color)
    }
}
