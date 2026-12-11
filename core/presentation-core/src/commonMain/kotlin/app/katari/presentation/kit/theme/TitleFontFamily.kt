package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.katari.presentation.kit.resources.Res
import app.katari.presentation.kit.resources.murecho
import org.jetbrains.compose.resources.Font

/**
 * Murecho, the family titles, headings and figures are set in on every platform. Its one file is a variable font whose
 * default instance is Thin, so each weight sets its own axis value. A letter Murecho lacks falls back to the platform's
 * fonts on its own, leaving the rest of the title in Murecho.
 */
@Composable
internal fun rememberTitleFontFamily(): FontFamily {
    val fonts = TITLE_WEIGHTS.map { weight ->
        Font(Res.font.murecho, weight, FontStyle.Normal, FontVariation.Settings(FontVariation.weight(weight.weight)))
    }
    return remember(fonts) { FontFamily(fonts) }
}

private val TITLE_WEIGHTS = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
